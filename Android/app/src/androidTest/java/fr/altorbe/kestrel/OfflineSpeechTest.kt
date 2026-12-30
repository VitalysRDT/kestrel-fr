package fr.altorbe.kestrel

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import org.junit.*

class OfflineSpeechTest {
    // Only in the isolated debug application. Leave connectivity on the device untouched.
    @Test fun localWhenNetworkServiceIsMissing() {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("offlineSpeech")=="yes")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val transcript = CompletableDeferred<Pair<String,String?>>()
            lateinit var voice:Voice
            scenario.onActivity { activity ->
                val offline=object:ContextWrapper(activity) {
                    override fun getSystemService(name:String):Any? =
                        if (name==Context.CONNECTIVITY_SERVICE) null else super.getSystemService(name)
                }
                voice=Voice(offline) {}
                voice.enableLive(true,"sk-"+java.util.UUID.randomUUID())
                Assert.assertTrue(voice.liveEnabled)
                voice.listen({}, { error("Aucun contexte en mode hors ligne") }) { words,_ ->
                    transcript.complete(voice.activeEngine to words)
                }
            }
            try {
                val (model,words)=runBlocking { withTimeout(23000) { transcript.await() } }
                Assert.assertEquals("Gemini local",model)
                Assert.assertTrue(words!=null && key(words).contains("calculatrice"))
            } finally {
                scenario.onActivity { voice.removeLiveKey(); voice.release() }
            }
        }
    }
}
