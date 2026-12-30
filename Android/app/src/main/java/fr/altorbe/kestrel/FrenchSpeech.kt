package fr.altorbe.kestrel

import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.audio.AudioSource
import com.google.mlkit.genai.speechrecognition.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.firstOrNull
import java.util.Locale

/** Streaming on-device ASR. One owner per microphone, no PCM files or transcript logs. */
internal class FrenchSpeech {
    private val recognizer = lazy {
        SpeechRecognition.getClient(speechRecognizerOptions {
            locale = Locale.FRANCE
            preferredMode = SpeechRecognizerOptions.Mode.MODE_ADVANCED
        })
    }
    private val gate = kotlinx.coroutines.sync.Mutex()
    private var ready = false

    suspend fun prepare(download:Boolean):Int {
        if (ready) return FeatureStatus.AVAILABLE
        val client = recognizer.value
        var state = client.checkStatus()
        if (download && state in setOf(FeatureStatus.DOWNLOADABLE,FeatureStatus.DOWNLOADING)) {
            client.download().collect {
                if (it is DownloadStatus.DownloadFailed) throw IllegalStateException()
            }
            state = client.checkStatus()
        }
        ready = state==FeatureStatus.AVAILABLE
        return state
    }

    suspend fun recognize(partial:(String)->Unit):String? {
        gate.lock()
        try {
            val client = recognizer.value
            val mic = AudioSource.fromMic()
            try {
                val request = speechRecognizerRequest { audioSource = mic }
                var final:String? = null
                client.startRecognition(request).firstOrNull { event ->
                    when(event) {
                        is SpeechRecognizerResponse.PartialTextResponse -> {
                            partial(event.text)
                            if (French.parse(event.text)==Command.Simple.STOP) final="arrêt"
                        }
                        is SpeechRecognizerResponse.FinalTextResponse -> if (event.text.isNotBlank()) final=event.text.trim()
                        is SpeechRecognizerResponse.ErrorResponse -> throw event.e
                        else -> Unit
                    }
                    final!=null
                }
                return final?.takeIf { it.isNotBlank() }
            } finally {
                mic.close()
                withContext(NonCancellable) {
                    withTimeoutOrNull(900) { runCatching { client.stopRecognition() } }
                }
            }
        } finally { gate.unlock() }
    }

    fun close() { if (recognizer.isInitialized()) recognizer.value.close() }
}
