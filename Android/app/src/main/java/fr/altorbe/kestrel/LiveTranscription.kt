package fr.altorbe.kestrel

import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.Context
import android.media.*
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Base64
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import okhttp3.*
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

data class SpeechContext(val app:String, val terms:List<String>) {
    companion object {
        fun forApp(pkg:String?, label:String?):SpeechContext {
            val common = listOf("Kestrel","Reddit","Google Maps","WhatsApp","Messenger")
            val extra = when (pkg) {
                AppSearch.REDDIT -> listOf("subreddit","communauté","publication","commentaires")
                "com.google.android.apps.maps" -> listOf("itinéraire","à pied","durée","trajet","destination")
                "com.whatsapp","com.facebook.orca" -> listOf("conversation","envoie un message","pour lui dire")
                "com.google.android.apps.weather" -> listOf("météo","lis-la","prévisions")
                "com.google.android.youtube" -> listOf("YouTube","abonnements","playlist")
                else -> emptyList()
            }
            val app = label?.replace(Regex("[^\\p{L}\\p{N} .'-]")," ")?.trim()?.take(60).orEmpty()
            return SpeechContext(app,(common+extra+app).filter { it.isNotBlank() }.distinct())
        }
    }
    fun configuration():String {
        val transcription = JSONObject().put("model","gpt-live-transcribe")
            .put("languages",JSONArray().put("fr")).put("keywords",JSONArray(terms))
            .put("prompt","Commandes vocales en français de France sur Android. Application affichée : "+app+
                ". Respecter les noms propres et les marques. Transcrire les enchaînements comme « puis » et « lis-moi la durée ».")
            .put("delay","low")
        val input=JSONObject().put("format",JSONObject().put("type","audio/pcm").put("rate",24000))
            .put("transcription",transcription).put("turn_detection",JSONObject.NULL)
        return JSONObject().put("type","session.update").put("session",JSONObject().put("type","transcription")
            .put("audio",JSONObject().put("input",input))).toString()
    }
}

// 40 ms frames. Keep a short lead-in, and require a pause before committing.
internal class SpeechGate {
    private var noise=80.0
    private var voiced=0
    private var quiet=0
    var started=false
        private set
    fun feed(level:Double):Boolean {
        val loud=level>maxOf(190.0,noise*2.8)
        if (!started) {
            if (!loud) noise=noise*.94+level*.06
            voiced=if(loud) voiced+1 else 0
            started=voiced>=3
        } else {
            quiet=if(loud) 0 else quiet+1
        }
        return started && quiet>=23
    }
}

internal class LiveFailure(val reason:String):Exception()
internal class TranscriptionEvents {
    var committed:String?=null
        private set
    fun final(event:JSONObject):String? {
        when (event.optString("type")) {
            "input_audio_buffer.committed" -> {
                val item=event.optString("item_id")
                if (item.isBlank() || committed!=null) throw LiveFailure("Tour audio invalide.")
                committed=item
            }
            "conversation.item.input_audio_transcription.completed" -> {
                if (committed==null || event.optString("item_id")!=committed || event.optInt("content_index",-1)!=0)
                    throw LiveFailure("Réponse vocale non associée à la demande.")
                return event.getString("transcript").trim()
            }
            "error","conversation.item.input_audio_transcription.failed" ->
                throw LiveFailure("OpenAI a refusé la transcription. Vérifie l’accès au modèle et les crédits.")
        }
        return null
    }
}

internal class LiveTranscription(private val context:Context) {
    private val http=OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .retryOnConnectionFailure(false).connectTimeout(6,TimeUnit.SECONDS).build()
    fun online():Boolean {
        val cm=context.getSystemService(ConnectivityManager::class.java)
        return cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)==true
    }
    @SuppressLint("MissingPermission")
    suspend fun listen(token:String, info:()->SpeechContext, partial:(String)->Unit):String? = coroutineScope {
        val frames=Channel<ByteArray>(200)
        val detected=CompletableDeferred<Boolean>()
        val capture=launch(Dispatchers.IO) {
            val mask=AudioFormat.CHANNEL_IN_MONO
            val pcm=AudioFormat.ENCODING_PCM_16BIT
            val size=AudioRecord.getMinBufferSize(24000,mask,pcm)
            if (size<=0) throw LiveFailure("Format du micro indisponible.")
            val recorder=AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                .setAudioFormat(AudioFormat.Builder().setSampleRate(24000).setChannelMask(mask).setEncoding(pcm).build())
                .setBufferSizeInBytes(maxOf(size*2,19200)).build()
            try {
                recorder.startRecording()
                val gate=SpeechGate()
                val lead=ArrayDeque<ByteArray>()
                repeat(450) {
                    ensureActive()
                    if (context.getSystemService(KeyguardManager::class.java).isDeviceLocked) throw LiveFailure("Téléphone verrouillé.")
                    val data=ByteArray(1920)
                    if (recorder.read(data,0,data.size)!=data.size) throw LiveFailure("Micro interrompu.")
                    var power=0.0
                    for(i in data.indices step 2) {
                        val sample=((data[i].toInt() and 255) or (data[i+1].toInt() shl 8)).toDouble()
                        power+=sample*sample
                    }
                    val complete=gate.feed(kotlin.math.sqrt(power/960))
                    if (!gate.started) {
                        if (lead.size>=10) lead.removeFirst().fill(0)
                        lead.addLast(data)
                    } else {
                        if (!detected.isCompleted) {
                            detected.complete(true)
                            lead.forEach { frame -> frames.send(frame) }
                            lead.clear()
                        }
                        frames.send(data)
                        if (complete) return@launch
                    }
                }
                if (gate.started) throw LiveFailure("Demande trop longue. Répète-la en deux phrases.")
                detected.complete(false)
            } finally {
                runCatching { recorder.stop() }
                recorder.release()
                frames.close()
            }
        }
        try {
            if (!detected.await()) return@coroutineScope null
            val config=info().configuration()
            withTimeoutOrNull(22000) { exchange(token,config,frames,partial) }
                ?: throw LiveFailure("Délai de transcription dépassé.")
        } finally { capture.cancel(); frames.cancel() }
    }

    private suspend fun exchange(token:String,config:String,frames:Channel<ByteArray>,partial:(String)->Unit):String = coroutineScope {
        val events=Channel<String>(256)
        val request=Request.Builder().url("wss://api.openai.com/v1/realtime?intent=transcription")
            .header("Authorization","Bearer $token").build()
        val ws=http.newWebSocket(request,object:WebSocketListener() {
            override fun onOpen(webSocket:WebSocket,response:Response) { webSocket.send(config) }
            override fun onMessage(webSocket:WebSocket,text:String) {
                if (!events.trySend(text).isSuccess) events.close(LiveFailure("Flux vocal saturé."))
            }
            override fun onFailure(webSocket:WebSocket,t:Throwable,response:Response?) {
                events.close(LiveFailure(when(response?.code) {
                    401,403 -> "Clé refusée ou accès Realtime absent."
                    429 -> "Quota ou crédits OpenAI insuffisants."
                    else -> "Connexion à OpenAI interrompue."
                }))
            }
            override fun onClosing(webSocket:WebSocket,code:Int,reason:String) { events.close(LiveFailure("Connexion fermée.")) }
        })
        try {
            val state=TranscriptionEvents()
            var sender:Job?=null
            val draft=StringBuilder()
            while (true) {
                val event=JSONObject(events.receive())
                when(event.optString("type")) {
                    "session.updated" -> {
                        val input=event.getJSONObject("session").getJSONObject("audio").getJSONObject("input")
                        if (sender!=null || input.getJSONObject("transcription").getString("model")!="gpt-live-transcribe" ||
                            !input.isNull("turn_detection")) throw LiveFailure("Configuration vocale refusée.")
                        sender=launch(Dispatchers.IO) {
                            for(data in frames) {
                                ensureActive()
                                val encoded=Base64.encodeToString(data,Base64.NO_WRAP)
                                data.fill(0)
                                if (!ws.send(JSONObject().put("type","input_audio_buffer.append").put("audio",encoded).toString()))
                                    throw LiveFailure("Connexion interrompue.")
                            }
                            if (!ws.send("""{"type":"input_audio_buffer.commit"}""")) throw LiveFailure("Fin de phrase non transmise.")
                        }
                    }
                    "conversation.item.input_audio_transcription.delta" -> {
                        if (draft.length<2000) partial(draft.append(event.optString("delta")).toString())
                    }
                }
                val transcript=state.final(event)
                if (transcript!=null) {
                    if (sender==null) throw LiveFailure("Tour audio incomplet.")
                    sender.join()
                    return@coroutineScope transcript
                }
            }
            @Suppress("UNREACHABLE_CODE")
            ""
        } finally { ws.cancel(); events.cancel() }
    }
}
