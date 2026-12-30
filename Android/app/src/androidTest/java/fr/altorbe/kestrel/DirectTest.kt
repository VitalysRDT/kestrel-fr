package fr.altorbe.kestrel

import android.net.Uri
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.mlkit.genai.common.FeatureStatus
import kotlinx.coroutines.*
import org.junit.*
import org.junit.runner.RunWith
import java.net.HttpURLConnection
import java.net.URL
import org.json.*
import java.security.*
import java.security.interfaces.RSAPublicKey

@RunWith(AndroidJUnit4::class)
class DirectTest {
    private val ctx get() = InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun callbackBinding() {
        val cb = Uri.parse("http://127.0.0.1:9999/auth/callback?state=s&client_id=sample&code=example")
        Assert.assertEquals("sample",Identity.callback(cb,"s",null).first)
        Assert.assertTrue(runCatching { Identity.callback(cb,"different",null) }.isFailure)
        Assert.assertTrue(runCatching { Identity.callback(cb,"s","other") }.isFailure)
        Assert.assertTrue(runCatching { Identity.callback(cb.buildUpon().appendQueryParameter("error","access_denied").build(),"s",null) }.isFailure)
    }
    @Test fun encryptedSeparation() {
        val v=Vault(ctx)
        v.storeSecret("sample","Donnée de test")
        try {
            Assert.assertEquals("Donnée de test",v.secret("sample"))
            Assert.assertFalse(ctx.getSharedPreferences("direct",0).getString("sample","")!!.contains("Donnée"))
            Assert.assertNull(v.secret("absent"))
        } finally { v.storeSecret("sample",null) }
        Assert.assertNull(v.secret("sample"))
    }
    @Test fun officialFlowCancellation() = runBlocking {
        val direct=Direct(ctx)
        var browser: Uri?=null
        val task = async(SupervisorJob()) { direct.login(false) { browser=it } }
        withTimeout(5000) { while(browser==null) delay(10) }
        val request=browser!!
        Assert.assertEquals("auth.openai.com",request.host)
        Assert.assertEquals("https",request.scheme)
        Assert.assertEquals("S256",request.getQueryParameter("code_challenge_method"))
        Assert.assertEquals(Identity.resource,request.getQueryParameter("resource"))
        val callback = Uri.parse(request.getQueryParameter("redirect_uri"))
        Assert.assertEquals("127.0.0.1",callback.host)
        Assert.assertEquals("/auth/callback",callback.path)
        java.net.Socket("127.0.0.1",callback.port).use {
            delay(2200)
            Assert.assertTrue("Une préconnexion sans requête doit être ignorée",task.isActive)
        }
        val socket=java.net.Socket("127.0.0.1",callback.port)
        socket.use {
            val response = "GET /auth/callback?error=access_denied&state="+request.getQueryParameter("state")+" HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n"
            it.getOutputStream().write(response.toByteArray())
            it.getInputStream().read()
        }
        Assert.assertTrue(runCatching { task.await() }.isFailure)
        Assert.assertNull(direct.account())
    }
    @Test fun idTokenValidation() {
        val kp = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val pub = kp.public as RSAPublicKey
        val jwk=JSONObject().put("kid","sample").put("kty","RSA")
            .put("n",Identity.b64(pub.modulus.toByteArray())).put("e",Identity.b64(pub.publicExponent.toByteArray()))
        val keys=JSONObject().put("keys",JSONArray().put(jwk))
        val header=Identity.b64(JSONObject().put("alg","RS256").put("kid","sample").toString().toByteArray())
        val claims=JSONObject().put("iss",Identity.issuer).put("exp",System.currentTimeMillis()/1000+120)
            .put("aud","client").put("nonce","unique").put("sub","subject")
        val content=header+"."+Identity.b64(claims.toString().toByteArray())
        val sign=Signature.getInstance("SHA256withRSA").apply { initSign(kp.private); update(content.toByteArray()) }
        val jwt=content+"."+Identity.b64(sign.sign())
        Assert.assertEquals("subject",Identity.verified(jwt,keys,"client","unique",null).getString("sub"))
        Assert.assertTrue(runCatching { Identity.verified(jwt,keys,"client","different",null) }.isFailure)
        Assert.assertTrue(runCatching { Identity.verified(jwt,keys,"wrong","unique",null) }.isFailure)
    }
    @Test fun nanoOnDevice() {
        ActivityScenario.launch(MainActivity::class.java).use {
            runBlocking {
                val nano=Nano()
                try {
                    val state = withTimeout(25000) { nano.state() }
                    val message = nano.label(state)
                    ctx.openFileOutput("nano.txt",0).bufferedWriter().use { out -> out.write(message) }
                    if (state == FeatureStatus.AVAILABLE) {
                        val words=withTimeout(60000) { nano.ask("Quelle est la capitale de la France ? Réponds en un mot.",null,false) }
                        ctx.openFileOutput("nano-answer.txt",0).bufferedWriter().use { out -> out.write(words.take(140)) }
                        Assert.assertTrue(words.contains("Paris",true))
                    }
                } finally { nano.close() }
            }
        }
    }
}
