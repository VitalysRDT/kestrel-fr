package fr.altorbe.kestrel

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.os.Handler
import android.os.Looper
import java.util.Locale
import kotlinx.coroutines.*
import com.google.mlkit.genai.common.FeatureStatus
import androidx.compose.runtime.*

class Voice(private val context: Context, private val playback: (Boolean) -> Unit) {
    private val live=LiveTranscription(context)
    private val vault=Vault(context)
    private var cooldown=0L
    var liveEnabled by mutableStateOf(false)
        private set
    var hasKey by mutableStateOf(false)
        private set
    var liveNote by mutableStateOf("")
        private set
    private val advanced = FrenchSpeech()
    private val scope = CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var session:Job? = null
    private var setup:Job? = null
    private var fallback = false
    private val prefs = context.getSharedPreferences("local",Context.MODE_PRIVATE)
    val synthesis = FrenchVoice(prefs,scope)
    private var output: Job? = null
    var androidRate by mutableFloatStateOf(prefs.getFloat("speech_rate",1f))
        private set
    fun setRate(value:Float) {
        androidRate=value.coerceIn(0.7f,1.4f)
        prefs.edit().putFloat("speech_rate",androidRate).apply()
        tts?.setSpeechRate(androidRate)
    }
    var preferAdvanced by mutableStateOf(prefs.getBoolean("advancedSpeech",true))
        private set
    var status by mutableStateOf("Vérification de la dictée locale…")
        private set
    var activeEngine by mutableStateOf("")
        private set

    fun configure(enabled:Boolean, download:Boolean=false) {
        preferAdvanced = enabled
        if (prefs.getBoolean("advancedSpeech",true)!=enabled) prefs.edit().putBoolean("advancedSpeech",enabled).apply()
        setup?.cancel()
        fallback = false
        if (!enabled) { status = "Dictée Android standard · français"; return }
        status = if (download) "Préparation du modèle français…" else "Vérification du modèle…"
        setup = scope.launch {
            try {
                status = when (advanced.prepare(download)) {
                    FeatureStatus.AVAILABLE -> "Reconnaissance avancée disponible · français (France)"
                    FeatureStatus.DOWNLOADABLE -> "Téléchargement nécessaire. Dictée standard en attendant."
                    FeatureStatus.DOWNLOADING -> "Téléchargement en cours. Dictée standard en attendant."
                    else -> "Mode avancé indisponible sur cet appareil. Dictée Android standard."
                }
            } catch (e:CancellationException) { throw e }
            catch (_:Exception) { status = "Modèle indisponible. Dictée Android standard." }
        }
    }

    private var speech: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ready = false
    private var run = 0
    private val handler = Handler(Looper.getMainLooper())
    private var currentId: String? = null
    var completed = false
        private set
    val playing get() = currentId != null
    companion object {
        const val SILENCE = "Aucune phrase détectée."
        const val TRANSIENT = "La dictée a été interrompue. Réessaie."
    }
    private fun finishAudio() {
        if (playing) { currentId = null; playback(false) }
    }
    fun enableLive(value:Boolean,secret:String?=null) {
        stop()
        if (secret!=null) {
            if (!secret.startsWith("sk-") || secret.any { it.isWhitespace() } || secret.length<20) {
                liveNote="Format de clé API incorrect."
                return
            }
            vault.storeSecret("speech_live",secret)
            hasKey=true
        }
        liveEnabled=value && hasKey
        prefs.edit().putBoolean("live_transcription",liveEnabled).apply()
        if (liveEnabled && !preferAdvanced) configure(true)
        cooldown=0L
        liveNote=if (liveEnabled) "GPT Live Transcribe activé. Prêt pour le test." else "Dictée locale active."
    }
    fun removeLiveKey() {
        enableLive(false)
        vault.storeSecret("speech_live",null)
        hasKey=false
        liveNote="Clé de transcription supprimée."
    }
    init {
        hasKey=vault.secret("speech_live")!=null
        liveEnabled=hasKey && prefs.getBoolean("live_transcription",false)
        tts = TextToSpeech(context) { status ->
            val engine = tts ?: return@TextToSpeech
            if (status == TextToSpeech.SUCCESS) {
                val best = engine.voices.orEmpty().filter { !it.isNetworkConnectionRequired && it.locale.language == "fr"
                    && !it.features.orEmpty().contains("notInstalled") }
                    .maxByOrNull { it.quality + (if (it.locale.country == "FR") 1000 else 0) }
                if (best != null) ready = engine.setVoice(best) == TextToSpeech.SUCCESS
                engine.setSpeechRate(androidRate)
                engine.setOnUtteranceProgressListener(object: UtteranceProgressListener() {
                    override fun onStart(id: String?) = Unit
                    override fun onError(id: String?) { handler.post { if (id==currentId) finishAudio() } }
                    override fun onDone(id: String?) {
                        handler.postDelayed({
                            if (id == currentId && id != null) { completed = true; finishAudio() }
                        }, 450)
                    }
                })
            }
        }
    }
    fun say(text: String): Boolean {
        stop()
        completed = false
        val words = text.take(2000).trim()
        if (words.isEmpty()) return false
        val id = java.util.UUID.randomUUID().toString()
        currentId = id
        playback(true)
        output = scope.launch {
            var started = false
            val done = try { synthesis.speak(words) { started=true } }
                catch (e:CancellationException) { throw e }
                catch (_:Exception) { synthesis.stop(); false }
            if (currentId!=id) return@launch
            if (done) {
                delay(450)
                if (currentId==id) { completed=true; finishAudio() }
            } else if (!started) {
                synthesis.engine = if (synthesis.enabled) "Android · secours" else "Android"
                val ok = ready && tts?.speak(words,TextToSpeech.QUEUE_FLUSH,null,id)==TextToSpeech.SUCCESS
                if (!ok) { synthesis.engine="Lecture indisponible"; finishAudio() }
            } else {
                // Never repeat a partial message or validate an interrupted confirmation.
                synthesis.engine="Lecture interrompue"
                finishAudio()
            }
        }
        return playing
    }
    fun stop() {
        run++
        session?.cancel(); session=null
        speech?.destroy(); speech=null
        output?.cancel(); output=null
        if (playing) { synthesis.stop(); tts?.stop(); finishAudio() }
    }
    fun release() { stop(); scope.cancel(); synthesis.close(); advanced.close(); tts?.shutdown(); tts = null }
    fun listen(partial:(String)->Unit, info:(()->SpeechContext)?=null, end:(String?,String?)->Unit) {
        stop()
        if (info!=null && liveEnabled) {
            val now=android.os.SystemClock.elapsedRealtime()
            val token=vault.secret("speech_live")
            if (token!=null && now>=cooldown && runCatching { live.online() }.getOrDefault(false)) {
                activeEngine="GPT Live"
                val ticket=run
                session=scope.launch {
                    val result=try {
                        live.listen(token,{
                            val app=info()
                            liveNote="GPT Live · "+app.app.ifBlank { "Application inconnue" }
                            app
                        }) { if (ticket==run) partial(it) }
                    } catch (e:CancellationException) { throw e }
                    catch (e:Exception) {
                        if (ticket!=run) return@launch
                        cooldown=android.os.SystemClock.elapsedRealtime()+60000
                        liveNote=((e as? LiveFailure)?.reason ?: "Transcription distante indisponible.")+" Secours local pendant une minute."
                        session=null
                        end(null,TRANSIENT)
                        return@launch
                    }
                    if (ticket==run) {
                        session=null
                        end(result,if(result.isNullOrBlank()) SILENCE else null)
                    }
                }
                return
            }
            if (now>=cooldown) liveNote="Hors ligne · dictée locale"
        }
        localListen(partial,end)
    }
    private fun localListen(partial:(String)->Unit,end:(String?,String?)->Unit) {
        activeEngine = "Android"
        if (!preferAdvanced || fallback) { standard(partial,end); return }
        val ticket = run
        session = scope.launch {
            var heard = false
            try {
                val state = withTimeoutOrNull(2200) {
                    setup?.join()
                    advanced.prepare(false)
                }
                if (ticket!=run) return@launch
                if (state!=FeatureStatus.AVAILABLE) { standard(partial,end); return@launch }
                activeEngine = "Gemini local"
                val text = advanced.recognize {
                    if (ticket==run) { if (it.isNotBlank()) heard=true; partial(it) }
                }
                if (ticket!=run) return@launch
                session = null
                end(text,if(text==null) SILENCE else null)
            } catch (e:CancellationException) { throw e }
            catch (_:Exception) {
                if (ticket!=run) return@launch
                fallback = true
                status = "Dictée avancée interrompue. Android standard actif, réessaie dans les réglages."
                session = null
                if (heard) end(null, TRANSIENT)
                else runCatching { standard(partial,end) }.onFailure { end(null, TRANSIENT) }
            }
        }
    }
    private fun standard(partial:(String)->Unit,end:(String?,String?)->Unit) {
        activeEngine = "Android"
        if (!SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
            end(null, "Dictée locale indisponible. Installe le français hors connexion ou utilise le clavier.")
            return
        }
        val ticket = run
        fun finish(text: String?, error: String?) {
            if (ticket != run) return
            stop()
            end(text, error)
        }
        val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        speech = recognizer
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
            override fun onError(error: Int) = finish(null, when (error) {
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> "Télécharge la dictée hors connexion en français (France) dans les réglages Android."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Autorise le micro pour dicter."
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> SILENCE
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_AUDIO, SpeechRecognizer.ERROR_CLIENT, SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> TRANSIENT
                else -> "Je n’ai pas entendu de phrase. Réessaie ou écris ta demande."
            })
            private fun words(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            override fun onResults(results: Bundle?) {
                val text = words(results)
                finish(text, if (text.isNullOrBlank()) SILENCE else null)
            }
            override fun onPartialResults(partialResults: Bundle?) {
                if (ticket == run) words(partialResults)?.let { if (French.parse(it) == Command.Simple.STOP) finish("arrête", null) else partial(it) }
            }
        })
        recognizer.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            if (android.os.Build.VERSION.SDK_INT >= 33)
                putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, arrayListOf("Kestrel", "Assistant", "WhatsApp", "Messenger", "ouvre la calculatrice"))
        })
    }
}
