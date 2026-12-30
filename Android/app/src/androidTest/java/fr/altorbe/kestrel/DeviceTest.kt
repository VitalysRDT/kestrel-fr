package fr.altorbe.kestrel

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.*
import org.junit.runner.RunWith
import java.net.Socket

@RunWith(AndroidJUnit4::class)
class DeviceTest {
    @Test fun bridge() {
        Assume.assumeTrue(InstrumentationRegistry.getArguments().getString("fixture") == "yes")
        val link = Socket("127.0.0.1",18915).use { it.getInputStream().bufferedReader().readLine() }
        val invitation = Pairing.parse(link)
        val own = Bridge(invitation).pair()
        val vault = Vault(InstrumentationRegistry.getInstrumentation().targetContext)
        try {
            vault.save(own)
            val client = Bridge(vault.load()!!)
            Assert.assertTrue(client.models().contains("codex:fiction"))
            Assert.assertEquals("Bonjour Nantes !",client.ask("codex:fiction","Bonjour"))
            Assert.assertTrue(runCatching { Bridge(invitation).pair() }.isFailure)
        } finally { vault.clear() }
    }
    @Test fun assistant() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val inst = InstrumentationRegistry.getInstrumentation()
            inst.waitForIdleSync()
            Thread.sleep(1400)
            scenario.onActivity { a ->
                Assert.assertTrue(a.apps.isNotEmpty())
                val view = a.window.decorView
                val bitmap = Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
                view.draw(Canvas(bitmap))
                a.openFileOutput("home.png",0).use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
                a.submit("Quelle heure est-il ?")
                Assert.assertTrue(a.result.startsWith("Il est"))
                a.submit("Message à Léa : merci")
                Assert.assertNotNull(a.pending)
                a.stopAll()
                Assert.assertNull(a.pending)
                a.submit("Ouvre une application fictive inconnue")
                Assert.assertEquals("apps",a.page)
            }
        }
    }
}
