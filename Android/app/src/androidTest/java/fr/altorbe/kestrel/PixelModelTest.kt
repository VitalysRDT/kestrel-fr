package fr.altorbe.kestrel

import android.util.Log
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.*
import kotlinx.coroutines.*
import org.junit.*

class PixelModelTest {
    @Test fun capabilities() {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("pixel")=="yes")
        ActivityScenario.launch(MainActivity::class.java).use {
            runBlocking {
                val model=Generation.getClient(generationConfig {
                    modelConfig=modelConfig { preference=ModelPreference.FULL }
                })
                try {
                    Assert.assertEquals(FeatureStatus.AVAILABLE,model.checkStatus())
                    val features = model.getAvailableFeatures()
                    Log.i("KestrelModel","Modèle local "+model.getBaseModelName()+" fonctions "+features+" jetons "+model.getTokenLimit())
                    Assert.assertTrue(Feature.THINKING_MODE in features)
                    val local = Nano()
                    val inference = try { withTimeout(90000) {
                        local.ask("Alice est arrivée avant Bruno. Chloé est arrivée après Bruno. Qui est arrivé en premier ? Réponds avec le prénom uniquement.",null,false,think=true)
                    } } catch (e:Exception) { local.close(); throw e }
                    Assert.assertEquals("Alice",inference.trimEnd('.'))
                    val result = try { withTimeout(90000) { local.ask("Un train part à 14 h 35 et roule 2 h 47. Il s’arrête encore 18 minutes avant d’arriver. À quelle heure arrive-t-il ? Réponds uniquement au format HH:mm.",null,false,think=true) } }
                        finally { local.close() }
                    Assert.assertEquals("17:40",result)
                } finally { model.close() }
            }
        }
    }
}
