package fr.altorbe.kestrel

import android.util.Log
import android.os.SystemClock
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mlkit.genai.texttospeech.*
import com.google.mlkit.genai.common.FeatureStatus
import kotlinx.coroutines.*
import java.util.Locale
import org.junit.*

class SynthesisTest {
    @Test fun backgroundAndStop() {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("playback")=="yes")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            lateinit var a:MainActivity
            scenario.onActivity { a=it }
            Thread.sleep(1800)
            scenario.onActivity {
                Assert.assertTrue(it.voice.synthesis.choices.contains("star16"))
                Assert.assertTrue(it.voice.say("Voici un essai de lecture en arrière-plan. Tu peux continuer à utiliser ton téléphone pendant que je parle."))
                Assert.assertTrue(it.moveTaskToBack(true))
            }
            runBlocking {
                withTimeout(22000) {
                    while (withContext(Dispatchers.Main) { a.voice.playing }) delay(200)
                }
                withContext(Dispatchers.Main) {
                    Assert.assertTrue(a.voice.completed)
                    Assert.assertEquals("ML Kit · star16",a.voice.synthesis.engine)
                }
            }
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            Thread.sleep(1500)
            scenario.onActivity { it.voice.say("Cette phrase doit être interrompue avant la fin de la lecture.") }
            Thread.sleep(1100)
            scenario.onActivity {
                it.stopAll()
                Assert.assertFalse(it.voice.playing)
                Assert.assertFalse(it.voice.completed)
                it.voice.synthesis.configure(false)
                Assert.assertTrue(it.voice.say("Voix de secours."))
                Assert.assertEquals("Android",it.voice.synthesis.engine)
            }
            Thread.sleep(3200)
            scenario.onActivity {
                Assert.assertTrue(it.voice.completed)
                it.voice.synthesis.configure(true)
            }
        }
    }

    @Test fun frenchPlayback() {
        val choice = InstrumentationRegistry.getArguments().getString("voice")
        Assume.assumeTrue(choice!=null)
        ActivityScenario.launch(MainActivity::class.java).use {
            runBlocking {
                val client=SpeechSynthesis.getClient(speechSynthesizerOptions(Locale.FRANCE) { setVoiceFallbackEnabled(false) })
                try {
                    val voices=client.getSupportedVoices(Locale.FRANCE)
                    Log.i("KestrelTTS","Voix : "+voices.map { it.name+" "+it.locale+" "+it.gender })
                    val voice=voices.first { it.name.contains(choice!!,true) }
                    val state=client.checkStatus(voice)
                    Log.i("KestrelTTS","État "+state.status+" raison "+state.unavailableReason)
                    if(state.status in listOf(FeatureStatus.DOWNLOADABLE,FeatureStatus.DOWNLOADING))
                        withTimeout(120000) { client.download(voice).collect {} }
                    Assert.assertEquals(FeatureStatus.AVAILABLE,client.checkStatus(voice).status)
                    val audio = java.io.ByteArrayOutputStream()
                    val start=SystemClock.elapsedRealtime()
                    var done=false
                    withTimeout(20000) {
                        client.synthesize(SpeechSynthesizerRequest(SpeechSynthesizerRequest.Input.Text(
                            "Bonjour, je suis Kestrel. À pied, le trajet dure quarante-six minutes.",voice),android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build(),SpeechSynthesizerRequest.QueueMode.QUEUE_FLUSH)).collect { event ->
                            when(event) {
                                is SpeechSynthesizerResponse.StatusUpdate -> {
                                    Log.i("KestrelTTS","État "+event.status+" après "+(SystemClock.elapsedRealtime()-start))
                                    done=event.status==SpeechSynthesizerResponse.Status.DONE
                                }
                                is SpeechSynthesizerResponse.AudioAvailable -> audio.write(event.audio)
                                is SpeechSynthesizerResponse.Error -> Assert.fail("Erreur "+event.errorCode)
                                else -> Unit
                            }
                        }
                    }
                    Assert.assertTrue(done)
                    if (InstrumentationRegistry.getArguments().getString("sample")=="yes") {
                        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
                        ctx.openFileOutput(voice.name+".pcm",0).use { audio.writeTo(it) }
                    }
                } finally { client.close() }
            }
        }
    }
}
