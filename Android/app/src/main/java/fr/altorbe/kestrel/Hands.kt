package fr.altorbe.kestrel

import android.accessibilityservice.AccessibilityService
import android.app.KeyguardManager
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/** Aucun traitement des événements spontanés. Un appel explicite par geste demandé. */
class Hands : AccessibilityService() {
    companion object { var active: Hands? = null; private set }
    override fun onServiceConnected() { active = this }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() { MainActivity.current?.stopAll() }
    override fun onUnbind(intent: Intent?): Boolean {
        if (active === this) active = null
        return super.onUnbind(intent)
    }
    fun foreground(): String? = rootInActiveWindow?.packageName?.toString()
    fun run(nav: Command.Nav, expected: String): String {
        if (getSystemService(KeyguardManager::class.java).isDeviceLocked) return "Téléphone verrouillé."
        val root = rootInActiveWindow ?: return "Écran inaccessible."
        if (root.packageName?.toString() != expected || expected in setOf(packageName,
                "com.android.systemui", "com.android.permissioncontroller", "com.google.android.permissioncontroller"))
            return "La fenêtre a changé ou est protégée."
        if (nav == Command.Nav.BACK || nav == Command.Nav.HOME) {
            val ok = performGlobalAction(if (nav == Command.Nav.BACK) GLOBAL_ACTION_BACK else GLOBAL_ACTION_HOME)
            return if (ok) "Navigation effectuée." else "Navigation indisponible."
        }
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        val labels = linkedSetOf<String>()
        val scrolls = mutableListOf<AccessibilityNodeInfo>()
        var budget = 280
        while (queue.isNotEmpty() && budget-- > 0) {
            val node = queue.removeFirst()
            if (node.isPassword) return "Écran protégé. Lecture interrompue."
            if (node.isVisibleToUser && node.isScrollable) scrolls.add(node)
            if (nav == Command.Nav.READ && node.isVisibleToUser && !node.isEditable && labels.size < 12) {
                val label = (node.text ?: node.contentDescription)?.toString()?.trim().orEmpty()
                if (label.isNotBlank() && !Regex("\\d{4,}").containsMatchIn(label)) labels.add(label.take(100))
            }
            for (i in 0 until minOf(node.childCount, 60)) {
                if (queue.size >= 280) break
                node.getChild(i)?.let(queue::addLast)
            }
        }
        if (foreground() != expected) return "Lecture interrompue, l’application a changé."
        return when (nav) {
            Command.Nav.READ -> labels.joinToString(". ").take(600).ifBlank { "Aucun texte accessible." }
            else -> {
                val action = if (nav == Command.Nav.DOWN) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                if (scrolls.any { it.performAction(action) }) "Défilement effectué." else "Impossible de défiler ici."
            }
        }
    }
}
