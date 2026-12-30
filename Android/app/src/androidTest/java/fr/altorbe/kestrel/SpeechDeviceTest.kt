package fr.altorbe.kestrel

import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mlkit.genai.common.FeatureStatus
import kotlinx.coroutines.*
import org.junit.*

class SpeechDeviceTest {
    @Test fun frenchFromMic() {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("speech")=="yes")
        ActivityScenario.launch(MainActivity::class.java).use {
            runBlocking {
                val speech = FrenchSpeech()
                try {
                    val status = speech.prepare(true)
                    Assert.assertEquals("Modèle avancé local", FeatureStatus.AVAILABLE, status)
                    val result = withTimeoutOrNull(18000) { speech.recognize {} }
                    Assert.assertNotNull("Aucun résultat final",result)
                    Assert.assertTrue("Dictée française non reconnue",result!=null && key(result).contains("calculatrice"))
                } finally { speech.close() }
            }
        }
    }
}
