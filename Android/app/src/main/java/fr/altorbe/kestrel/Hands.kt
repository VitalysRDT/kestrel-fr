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
    suspend fun clockTab(tab: String): Boolean {
        fun find(): AccessibilityNodeInfo? {
            if (getSystemService(KeyguardManager::class.java).isDeviceLocked) return null
            val root = rootInActiveWindow ?: return null
            if (!root.refresh() || root.packageName?.toString()!=Routes.CLOCK) return null
            return root.findAccessibilityNodeInfosByViewId(Routes.CLOCK + ":id/tab_menu_" + tab)
                .singleOrNull()?.takeIf { it.refresh() && it.isVisibleToUser && it.isEnabled && (it.isSelected || it.isClickable) &&
                    it.packageName?.toString()==Routes.CLOCK && !it.isEditable && !it.isPassword }
        }
        val item = find() ?: return false
        if (!item.isSelected && !item.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return false
        repeat(8) {
            kotlinx.coroutines.delay(120)
            if (find()?.isSelected == true) return true
        }
        return false
    }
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
        val wanted = when(nav) {
            Command.Nav.SUBSCRIPTIONS -> setOf("abonnements","subscriptions")
            Command.Nav.LIBRARY -> setOf("bibliotheque","library")
            Command.Nav.FAVORITES -> setOf("favoris","favorites")
            Command.Nav.HISTORY -> setOf("historique","history")
            else -> emptySet()
        }
        val choices = mutableListOf<AccessibilityNodeInfo>()
        val labels = linkedSetOf<String>()
        val scrolls = mutableListOf<AccessibilityNodeInfo>()
        var budget = 280
        while (queue.isNotEmpty() && budget-- > 0) {
            val node = queue.removeFirst()
            if (node.isPassword) return "Écran protégé. Lecture interrompue."
            if (node.isVisibleToUser && node.isScrollable) scrolls.add(node)
            if (wanted.isNotEmpty() && node.isVisibleToUser && node.isEnabled && node.isClickable &&
                !node.isEditable && !node.isCheckable && node.packageName?.toString() == expected &&
                key((node.text ?: node.contentDescription)?.toString().orEmpty()) in wanted) choices.add(node)
            if ((nav == Command.Nav.READ || nav == Command.Nav.SUMMARY) && node.isVisibleToUser && !node.isEditable && labels.size < 20) {
                val label = (node.text ?: node.contentDescription)?.toString()?.trim().orEmpty()
                if (label.isNotBlank() && !Regex("\\d{4,}").containsMatchIn(label)) labels.add(label.take(100))
            }
            for (i in 0 until minOf(node.childCount, 60)) {
                if (queue.size >= 280) break
                node.getChild(i)?.let(queue::addLast)
            }
        }
        if (foreground() != expected) return "Lecture interrompue, l’application a changé."
        if (wanted.isNotEmpty()) {
            val node = choices.singleOrNull() ?: return "Onglet absent ou ambigu."
            if (queue.isNotEmpty() || !node.refresh() || !node.isVisibleToUser || node.isPassword || node.isCheckable ||
                !node.isClickable || node.isEditable || node.packageName?.toString()!=expected ||
                key((node.text ?: node.contentDescription)?.toString().orEmpty()) !in wanted) return "Onglet non confirmé."
            return if (node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) "Onglet sélectionné." else "Onglet inaccessible."
        }
        return when (nav) {
            Command.Nav.SUMMARY -> if(labels.isEmpty()) "Aucun texte." else "LOCAL:" + labels.joinToString(". ").take(1200)
            Command.Nav.READ -> labels.joinToString(". ").take(600).ifBlank { "Aucun texte accessible." }
            else -> {
                val action = if (nav == Command.Nav.DOWN) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                if (scrolls.any { it.performAction(action) }) "Défilement effectué." else "Impossible de défiler ici."
            }
        }
    }
}
