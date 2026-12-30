package fr.altorbe.kestrel

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo as Node
import org.json.JSONObject

/** The planner proposes actions. Only the local executor can authorize them. */
internal object VisualPolicy {
    private val sensitive = Regex("""(?:^| )(?:send|submit|envoyer|envoi|expedier|publier|poster|post|partager|share|forward|transferer|transmettre|confirmer|confirm|valider|accepter|accept|autoriser|allow|permission|supprimer|effacer|delete|remove|vider|desinstaller|annuler abonnement|uninstall|buy|purchase|payer|pay|payment|paiement|commander|acheter|checkout|reserver|s abonner|subscribe|virement|virer|donner|signer|appel|appeler|call|dial|installer|password|passcode|code secret|mot de passe|connexion|log in|sign in|otp|pin|biometrie|empreinte|fingerprint|unlock|deverrouiller|emergency|urgence)(?: |$)""")
    fun protected(label:String) = sensitive.containsMatchIn(key(label.replace(Regex("([a-z])([A-Z])"),"$1 $2")))
    fun actionRequest(words:String):Boolean {
        val phrase = key(words).removePrefix("peux tu ").removePrefix("pourrais tu ").removePrefix("est ce que tu peux ")
        if (Regex("""\b(ne|pas|jamais|sans toucher|sans cliquer|n appuie|n ouvre)\b""").containsMatchIn(phrase)) return false
        return !Regex("""^(?:que vois|qu est ce|qui|quelle|quel|quelles|quels|pourquoi|comment|lis|decris|resume|explique|traduis|raconte|question|combien|donne moi le nom)\b""").containsMatchIn(phrase)
    }
    fun textRequested(words:String,text:String) = text.isNotBlank() && text.length<=300 &&
        text.none { it.isISOControl() } && words.contains(text,true) &&
        Regex("""\b(cherche|recherche|trouve|tape|saisis|ecris|insere|remplis)\b""").containsMatchIn(key(words))
}

private fun Node.rect() = Rect().also { getBoundsInScreen(it) }
private fun Node.info() = listOf(text,contentDescription,hintText,viewIdResourceName?.substringAfter(":id/"))
    .filterNotNull().joinToString(" ")
private fun Node.names() = listOf(text,contentDescription,hintText).filterNotNull().map { it.toString().trim() }.filter { it.isNotBlank() }

internal class VisualWindow(private val service:Hands,private val pkg:String) {
    private val initial = service.rootInActiveWindow ?: throw AIProblem("Fenêtre inaccessible.")
    private val id = initial.windowId
    private val size = service.resources.displayMetrics
    private val blocked = pkg==service.packageName || pkg=="com.android.systemui" ||
        pkg.contains("permissioncontroller") || pkg.contains("packageinstaller") || pkg.contains("inputmethod")
    private fun nodes():List<Node> {
        service.checkScreen(pkg)
        val root = service.rootInActiveWindow ?: throw AIProblem("Fenêtre inaccessible.")
        if (blocked || root.windowId!=id || root.packageName?.toString()!=pkg)
            throw AIProblem("Fenêtre protégée ou remplacée.")
        val queue = ArrayDeque<Node>()
        val visible = mutableListOf<Node>()
        var count = 0
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (++count + queue.size + node.childCount>1200) throw AIProblem("Trop de contrôles pour vérifier cette page.")
            if (node.packageName?.toString()!=pkg) continue
            if (node.isVisibleToUser) {
                if (node.isPassword) throw AIProblem("Saisie protégée. Reprends la main.")
                visible.add(node)
            }
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::addLast)
        }
        return visible
    }
    // Preserve identities and bounds before the network call. Never tap a replacement window.
    private val before by lazy { nodes().associate { it to (it.rect() to it.info()) } }
    fun mark() { if (!blocked) before.size }
    private fun stable(node:Node) = node.refresh() && node.isVisibleToUser && node.isEnabled &&
        node.packageName?.toString()==pkg && node.windowId==id && !node.isPassword &&
        before[node]==(node.rect() to node.info())
    private fun point(step:JSONObject):Pair<Int,Int>? {
        val a = step.optJSONArray("at") ?: return null
        val x = a.optInt(0,-1)
        val y = a.optInt(1,-1)
        if (a.length()!=2 || x !in 0..1000 || y !in 0..1000) throw AIProblem("Coordonnées invalides.")
        return (x*size.widthPixels/1000) to (y*size.heightPixels/1000)
    }
    fun perform(step:JSONObject,words:String):Boolean {
        val op = step.getString("do")
        val label = step.optString(if (op=="type") "into" else "on").trim()
        val point = point(step)
        val all = nodes()
        if (VisualPolicy.protected(label)) throw AIProblem("Action sensible. Utilise la commande dédiée ou confirme toi-même.")
        if (op=="press") {
            val action = when(step.optString("key")) {
                "back" -> AccessibilityService.GLOBAL_ACTION_BACK
                "home" -> AccessibilityService.GLOBAL_ACTION_HOME
                else -> return false
            }
            return service.performGlobalAction(action)
        }
        if (op=="scroll" || op=="swipe") {
            val direction = step.optString("way")
            val forward = if (op=="scroll") direction in setOf("down","right") else direction in setOf("up","left")
            if (direction !in setOf("up","down","left","right")) return false
            val action = if(forward) Node.ACTION_SCROLL_FORWARD else Node.ACTION_SCROLL_BACKWARD
            return all.filter { it.isScrollable && (point==null || it.rect().contains(point.first,point.second)) }
                .any { stable(it) && it.performAction(action) }
        }
        val candidates = all.filter { n -> n.isEnabled && when(op) {
            "hold" -> n.isLongClickable
            "type" -> n.isEditable
            "tap" -> n.isClickable
            else -> false
        } }
        fun matches(n:Node) = label.isNotEmpty() && n.names().any { it.equals(label,true) }
        val named = all.filter(::matches).mapNotNull { n ->
            generateSequence(n) { it.parent }.take(5).firstOrNull { it in candidates }
        }.distinct()
        val target = when {
            named.size==1 -> named.single()
            point!=null -> (named.ifEmpty { candidates }).filter { it.rect().contains(point.first,point.second) }
                .minByOrNull { it.rect().run { width().toLong()*height() } }
            op=="type" && label.isBlank() -> candidates.singleOrNull { it.isFocused }
            else -> null
        } ?: return false
        val related = all.filter { n -> n==target || generateSequence(n.parent) { it.parent }.take(5).any { it==target } }
        if (related.any { VisualPolicy.protected(it.info()) } || !stable(target) ||
            related.none { it.names().isNotEmpty() } && op!="type") throw AIProblem("Contrôle sensible, modifié ou non identifié. Reprends la main.")
        if (op=="type") {
            val text = step.optString("text")
            if (!VisualPolicy.textRequested(words,text) || (!target.text.isNullOrBlank() && !target.isShowingHintText)) return false
            val success = target.performAction(Node.ACTION_SET_TEXT,Bundle().apply {
                putCharSequence(Node.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,text)
            })
            if (success && step.optBoolean("submit") && Regex("""\b(search|recherche|rechercher)\b""").containsMatchIn(key(target.info())) &&
                target.refresh() && target.text?.toString()==text) {
                val ime = target.actionList.singleOrNull { it.id==Node.AccessibilityAction.ACTION_IME_ENTER.id &&
                    key(it.label?.toString().orEmpty()) in setOf("rechercher","search") }
                if (ime!=null) target.performAction(ime.id)
            }
            return success
        }
        if (target.isCheckable) {
            val setting = step.optString("set")
            if (setting !in setOf("on","off") || !Regex("""\b(active|desactive|allume|eteins)\b""").containsMatchIn(key(words))) return false
            if (target.isChecked==(setting=="on")) return true
        }
        return target.performAction(if(op=="hold") Node.ACTION_LONG_CLICK else Node.ACTION_CLICK)
    }
    fun check(expect:Any?):Boolean {
        if (expect==null) return true
        val all = nodes()
        fun found(s:String) = all.filter { n -> n.names().any { it.equals(s,true) } }
        return when(expect) {
            is String -> found(expect).isNotEmpty()
            is JSONObject -> when {
                expect.has("gone") -> found(expect.getString("gone")).isEmpty()
                expect.has("on") -> found(expect.getString("on")).any { it.isChecked || it.isSelected }
                expect.has("off") -> found(expect.getString("off")).any { it.isCheckable && !it.isChecked }
                else -> false
            }
            else -> false
        }
    }
}
