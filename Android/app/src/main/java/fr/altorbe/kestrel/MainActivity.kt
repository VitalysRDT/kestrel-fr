package fr.altorbe.kestrel

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.graphics.*
import android.net.Uri
import android.os.*
import android.provider.AlarmClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.lang.ref.WeakReference
import java.text.DateFormat
import java.util.*

data class Launcher(val label: String, val component: ComponentName)
class MainActivity : ComponentActivity() {
    companion object {
        private var owner = WeakReference<MainActivity>(null)
        val current get() = owner.get()
    }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var voice: Voice
    private val settings by lazy { getSharedPreferences("local", MODE_PRIVATE) }
    private val vault by lazy { Vault(this) }
    private var work: Job? = null
    private var client: Bridge? = null
    private var timeout: Job? = null
    private var pair: Pairing? = null
    private var lastReply = ""
    private var inputPhoto: ByteArray? = null
    private var messageAt = 0L
    private var foreground = true
    var page by mutableStateOf("home")
    var draft by mutableStateOf("")
    var last by mutableStateOf("")
    var result by mutableStateOf("")
    var listening by mutableStateOf(false)
    var busy by mutableStateOf(false)
    var paused by mutableStateOf(false)
    var speaking by mutableStateOf(false)
    var apps by mutableStateOf(emptyList<Launcher>())
    var filter by mutableStateOf("")
    var pending by mutableStateOf<Command.Message?>(null)
    var linked by mutableStateOf(false)
    var models by mutableStateOf(listOf<String>())
    var model by mutableStateOf("")
    var bridgeNote by mutableStateOf("")
    var access by mutableStateOf(false)
    var photo by mutableStateOf<Bitmap?>(null)
    var showConsent by mutableStateOf(false)
    private val mic = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) startVoice() else result = "Micro refusé. Le clavier reste disponible."
    }
    private val notify = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    private val picker = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) { runCatching {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { decoder, info, _ ->
                        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                        val ratio = maxOf(info.size.width, info.size.height) / 1200.0
                        if (ratio > 1) decoder.setTargetSize(maxOf(1,(info.size.width/ratio).toInt()), maxOf(1,(info.size.height/ratio).toInt()))
                    }
                }.getOrNull() }
                if (bmp == null) result = "Image illisible."
                else {
                    photo = bmp
                    inputPhoto = ByteArrayOutputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 75, it); it.toByteArray() }
                    draft = "Décris cette image en français."
                }
            }
        }
    }
    fun choosePhoto() { if (linked && model.isNotBlank()) picker.launch("image/*") else page = "settings" }
    fun removePhoto() { photo = null; inputPhoto = null }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        owner = WeakReference(this)
        enableEdgeToEdge()
        voice = Voice(this)
        speaking = settings.getBoolean("voice", true)
        model = vault.model
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("control", "Commandes en cours", NotificationManager.IMPORTANCE_LOW))
        scope.launch {
            pair = withContext(Dispatchers.IO) { vault.load() }
            linked = pair != null
        }
        setContent { Kestrel(this) }
    }
    override fun onResume() {
        super.onResume()
        foreground = true
        access = Hands.active != null
        scope.launch {
            apps = withContext(Dispatchers.IO) {
                packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                    .filter { it.activityInfo.exported && it.activityInfo.packageName != packageName }
                    .map { Launcher(it.loadLabel(packageManager).toString(), ComponentName(it.activityInfo.packageName, it.activityInfo.name)) }
                    .distinctBy { it.component }.sortedBy { key(it.label) }
            }
        }
    }
    override fun onStop() {
        foreground = false
        if (listening) stopAll()
        pending = null
        super.onStop()
    }
    override fun onDestroy() {
        if (current === this) owner.clear()
        stopAll()
        voice.release()
        scope.cancel()
        super.onDestroy()
    }
    fun setAudio(value: Boolean) {
        speaking = value
        settings.edit().putBoolean("voice", value).apply()
        if (!value) { voice.stop(); listening = false; timeout?.cancel(); pending = null }
        else if (!voice.say("Bonjour, je suis Kestrel. Comment puis-je t’aider ?"))
            bridgeNote = "Installe une voix française hors connexion dans les réglages Android."
    }
    fun notificationPermission() {
        if (Build.VERSION.SDK_INT >= 33) notify.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    fun notificationsEnabled() = getSystemService(NotificationManager::class.java).areNotificationsEnabled()
    private fun progress() {
        if (!notificationsEnabled()) return
        val cancel = PendingIntent.getBroadcast(this, 0, Intent(this, Stop::class.java), PendingIntent.FLAG_IMMUTABLE)
        val note = NotificationCompat.Builder(this, "control").setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true).setContentTitle("Kestrel FR").setContentText("Commande en cours")
            .addAction(0, "Arrêter", cancel).build()
        runCatching { getSystemService(NotificationManager::class.java).notify(11, note) }
    }
    private fun clearNotification() = getSystemService(NotificationManager::class.java).cancel(11)
    fun stopAll() {
        timeout?.cancel(); work?.cancel(); client?.cancel(); client = null
        voice.stop(); clearNotification()
        busy = false; listening = false; paused = false; pending = null
        result = "Commande arrêtée."
    }
    fun startVoice() {
        if (listening || busy) { stopAll(); return }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            mic.launch(Manifest.permission.RECORD_AUDIO); return
        }
        if (photo != null) { result = "Vérifie le texte avant de transmettre l’image."; return }
        stopAll(); listening = true; last = ""; result = "Je t’écoute…"; draft = ""
        timeout = scope.launch { delay(25000); if (listening) stopAll() }
        runCatching {
            voice.listen({ draft = it }) { text, error ->
                timeout?.cancel(); listening = false
                if (error != null) result = error else submit(text.orEmpty())
            }
        }.onFailure { stopAll(); result = "La dictée locale n’est pas disponible." }
    }
    private fun answer(text: String, aloud: Boolean = true) {
        result = text; lastReply = text
        if (speaking && aloud) voice.say(text)
    }
    fun showApps(name: String = "") { filter = name; page = "apps" }
    fun selectModel(id: String) { model = id; vault.model = id }
    fun forget() { stopAll(); pair = null; vault.clear(); linked = false; models = emptyList(); model = ""; removePhoto(); bridgeNote = "Mac oublié. Retire aussi le téléphone dans Kestrel sur le Mac." }
    fun connect(link: String) {
        val target = runCatching { Pairing.parse(link) }.getOrNull() ?: run { bridgeNote = "Lien incorrect. Copie le lien complet depuis Kestrel."; return }
        bridgeNote = "Association en cours…"
        task {
            val channel = bridge(target)
            val paired = withContext(Dispatchers.IO) { channel.pair() }
            vault.save(paired)
            pair = paired; linked = true; selectModel(""); models = emptyList()
            bridgeNote = "Mac associé."
            loadModels(paired)
        }
    }
    private fun bridge(target: Pairing) = Bridge(target).also { client = it }
    fun refresh() { pair?.let { target -> task { loadModels(target) } } }
    private suspend fun loadModels(target: Pairing) {
        val channel = bridge(target)
        models = withContext(Dispatchers.IO) { channel.models() }
        if (model !in models) selectModel(models.firstOrNull { it.startsWith("codex:") } ?: models.firstOrNull().orEmpty())
        bridgeNote = if (models.isEmpty()) "Connecte un compte IA sur le Mac, puis actualise." else "Modèles disponibles sur ton Mac."
    }
    private fun task(job: suspend () -> Unit) {
        work?.cancel(); client?.cancel(); busy = true; progress()
        work = scope.launch {
            try { job() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                val why = when (e.message) {
                    "bridge:key" -> "Lien expiré ou accès révoqué. Génère un nouveau code sur le Mac."
                    "bridge:account", "bridge:model" -> "Vérifie le compte IA sur le Mac et actualise les modèles."
                    else -> "Connexion impossible. Vérifie le Wi-Fi, le pont Kestrel et le modèle sur le Mac."
                }
                if (page == "settings") bridgeNote = why else result = why
            } finally { if (isActive) { busy = false; client = null; clearNotification() } }
        }
    }
    fun submit(text: String) {
        val raw = text.trim()
        if (raw.isEmpty()) return
        if (photo != null && French.parse(raw) == Command.Simple.STOP) { removePhoto(); stopAll(); draft = ""; return }
        val action = if (photo != null) Command.Ask(raw) else French.parse(raw)
        stopAll(); draft = ""; page = "home"
        last = if (action is Command.Message) "Brouillon" else raw.take(160)
        execute(action)
    }
    private fun execute(action: Command) {
        when (action) {
            Command.Simple.STOP -> Unit
            Command.Simple.PAUSE -> { paused = true; result = "Lecture interrompue." }
            Command.Simple.RESUME -> if (lastReply.isBlank()) result = "Aucune réponse à relire." else answer(lastReply)
            Command.Simple.HELP -> answer(French.help)
            Command.Simple.TIME -> answer("Il est " + DateFormat.getTimeInstance(DateFormat.SHORT, Locale.FRANCE).format(Date()) + ".")
            Command.Simple.DATE -> answer("Nous sommes le " + DateFormat.getDateInstance(DateFormat.FULL, Locale.FRANCE).format(Date()) + ".")
            Command.Simple.SETTINGS -> launch(Intent(Settings.ACTION_SETTINGS), "Réglages ouverts.")
            Command.Simple.APPS -> showApps()
            is Command.Info -> answer(action.text, false)
            is Command.Open -> {
                val found = apps.filter { key(it.label) == key(action.app) }
                val choices = found.ifEmpty { apps.filter { key(it.label).startsWith(key(action.app) + " ") } }
                if (choices.size == 1) open(choices.single(), action.next)
                else { result = "Choisis l’application à ouvrir."; showApps(if (choices.isEmpty()) "" else action.app) }
            }
            is Command.Nav -> navigate(action)
            is Command.Search -> {
                val base = when (action.site) {
                    Command.Site.WEB -> "https://www.google.com/search?q="
                    Command.Site.YOUTUBE -> "https://www.youtube.com/results?search_query="
                    Command.Site.MAPS -> "https://www.google.com/maps/search/?api=1&query="
                }
                launch(Intent(Intent.ACTION_VIEW, Uri.parse(base + Uri.encode(action.text))), "Recherche ouverte.")
            }
            is Command.Timer -> launch(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH,action.seconds)
                .putExtra(AlarmClock.EXTRA_SKIP_UI,true), "Minuteur demandé à l’horloge.")
            is Command.Message -> {
                result = "Vérifie ton brouillon."
                pending = action; messageAt = SystemClock.elapsedRealtime()
                timeout = scope.launch { delay(30000); pending = null; result = "Brouillon expiré." }
            }
            is Command.Ask -> {
                val target = pair
                if (target == null || model.isBlank()) {
                    draft = action.text; result = "Associe ton Mac dans les réglages pour interroger une IA."; return
                }
                val photoBytes = inputPhoto
                removePhoto()
                result = "Réponse en cours…"
                val engine = model
                val channel = Bridge(target)
                task {
                    client = channel
                    val reply = withContext(Dispatchers.IO) { channel.ask(engine, action.text, photoBytes, action.plan) }
                    if (!action.plan) answer(reply, foreground)
                    else {
                        val cmd = French.planned(reply, action.text)
                        if (cmd == null || !foreground) answer("Aucune action effectuée. Précise le nom de l’application ou ta recherche.", false)
                        else execute(cmd)
                    }
                }
            }
        }
    }
    fun approve(d: Command.Message) {
        if (d !== pending || !foreground || SystemClock.elapsedRealtime() - messageAt >= 30000) return
        pending = null; timeout?.cancel()
        val scheme = if (d.email) "mailto" else "smsto"
        val valid = if (d.email) android.util.Patterns.EMAIL_ADDRESS.matcher(d.recipient).matches()
                    else d.recipient.matches(Regex("""\+?[0-9][0-9 .()\-]{2,23}"""))
        val uri = Uri.parse(scheme + ":" + if (valid) Uri.encode(d.recipient) else "")
        val intent = Intent(Intent.ACTION_SENDTO,uri).putExtra(if (d.email) Intent.EXTRA_TEXT else "sms_body",d.body)
        launch(intent, "Brouillon ouvert. Vérifie le destinataire avant l’envoi.")
    }
    private fun launch(intent: Intent, success: String): Boolean = try {
        startActivity(intent); result = success; true
    } catch (_: Exception) { result = "Aucune application compatible disponible."; false }
    fun open(app: Launcher, next: Command.Nav? = null) {
        stopAll(); page = "home"; last = "Ouvrir " + app.label
        if (next != null && Hands.active == null) { showConsent = true; return }
        if (launch(Intent.makeMainActivity(app.component).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED), "Ouverture de " + app.label) && next != null)
            navigate(next, app.component.packageName)
    }
    private fun navigate(nav: Command.Nav, expected: String? = null) {
        val service = Hands.active ?: run { showConsent = true; return }
        if (expected == null && !moveTaskToBack(true)) { result = "Retour à l’écran précédent impossible."; return }
        task {
            delay(650)
            var actual = service.foreground()
            for (i in 0 until 8) {
                if (actual != null && actual != packageName && (expected == null || actual == expected)) break
                delay(150); actual = service.foreground()
            }
            val target = actual
            if (target == null || target == packageName || (expected != null && expected != target) || Hands.active !== service) {
                answer("Application cible non confirmée."); return@task
            }
            val response = service.run(nav,target)
            if (nav == Command.Nav.READ) {
                last = "Lecture locale"
                result = "Lecture terminée. Le texte de l’écran n’est pas conservé."
                if (!voice.say(response)) result = "Voix française locale indisponible."
            } else answer(response)
        }
    }
}

class Stop : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) { MainActivity.current?.stopAll() }
}
