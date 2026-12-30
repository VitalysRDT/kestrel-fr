package fr.altorbe.kestrel

import android.content.SharedPreferences
import android.media.AudioAttributes
import androidx.compose.runtime.*
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.texttospeech.*
import kotlinx.coroutines.*
import java.util.Locale

/** One synthesizer per activity. The SDK plays the stream, without writing audio to disk. */
class FrenchVoice(private val prefs:SharedPreferences, private val scope:CoroutineScope) {
    private val model = lazy {
        SpeechSynthesis.getClient(speechSynthesizerOptions(Locale.FRANCE) {
            setVoiceFallbackEnabled(false)
        })
    }
    private val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
    private var discovery:Job? = null
    private var installed:VoiceInfo? = null
    private var available = emptyList<VoiceInfo>()
    var choices by mutableStateOf(emptyList<String>())
        private set
    var selected by mutableStateOf(prefs.getString("voice_id","star16") ?: "star16")
        private set
    var enabled by mutableStateOf(prefs.getBoolean("voice_gen",true))
        private set
    var preparing by mutableStateOf(false)
        private set
    var status by mutableStateOf("")
        private set
    var engine by mutableStateOf("")
        internal set

    init { prepare() }

    fun configure(useGen:Boolean, name:String=selected) {
        enabled=useGen
        selected=name
        prefs.edit().putBoolean("voice_gen",useGen).putString("voice_id",name).apply()
        engine=""
        prepare(download=useGen)
    }

    fun prepare(download:Boolean=false) {
        discovery?.cancel()
        installed=null
        preparing=false
        if (!enabled) { status="Voix française Android hors connexion."; return }
        preparing=true
        status="Recherche des voix françaises…"
        discovery=scope.launch {
            try {
                val client=model.value
                if (available.isEmpty()) available=client.getSupportedVoices(Locale.FRANCE).filter { it.locale==Locale.FRANCE }
                choices=available.map { it.name.substringAfterLast('-') }.distinct().sorted()
                val info=available.firstOrNull { it.name.substringAfterLast('-')==selected }
                    ?: available.firstOrNull() ?: error("No French voice")
                selected=info.name.substringAfterLast('-')
                var feature=client.checkStatus(info).status
                if (download && feature in listOf(FeatureStatus.DOWNLOADABLE,FeatureStatus.DOWNLOADING)) {
                    status="Téléchargement de la voix française…"
                    client.download(info).collect { if (it is DownloadStatus.DownloadFailed) error("Download") }
                    feature=client.checkStatus(info).status
                }
                ensureActive()
                when (feature) {
                    FeatureStatus.AVAILABLE -> { installed=info; status="Voix prête sur ce téléphone · français (France)" }
                    FeatureStatus.DOWNLOADABLE,FeatureStatus.DOWNLOADING -> status="Voix à télécharger. Android assure la lecture en attendant."
                    else -> status="Voix indisponible. Android assure la lecture."
                }
            } catch (e:CancellationException) { throw e }
            catch (_:Exception) { status="Synthèse générative indisponible. Android assure la lecture." }
            finally { if (isActive) preparing=false }
        }
    }

    suspend fun speak(text:String, onStarted:()->Unit):Boolean {
        if (!enabled) return false
        if (installed==null) withTimeoutOrNull(1800) { discovery?.join() }
        val info=installed ?: return false
        val request=SpeechSynthesizerRequest(SpeechSynthesizerRequest.Input.Text(text,info),
            attributes,SpeechSynthesizerRequest.QueueMode.QUEUE_FLUSH)
        var done=false
        val finished=withTimeoutOrNull(15000L+text.length*175L) {
            model.value.synthesize(request).collect { event ->
                when(event) {
                    is SpeechSynthesizerResponse.StatusUpdate -> when(event.status) {
                        SpeechSynthesizerResponse.Status.START -> { engine="ML Kit · $selected"; onStarted() }
                        SpeechSynthesizerResponse.Status.DONE -> done=true
                        SpeechSynthesizerResponse.Status.STOP -> done=false
                    }
                    is SpeechSynthesizerResponse.Error -> error("Speech synthesis error")
                    else -> Unit
                }
            }
            done
        }
        if (finished!=true) stop()
        return finished==true
    }
    fun stop() { if (model.isInitialized()) runCatching { model.value.stop() } }
    fun close() { if (model.isInitialized()) model.value.close() }
}
