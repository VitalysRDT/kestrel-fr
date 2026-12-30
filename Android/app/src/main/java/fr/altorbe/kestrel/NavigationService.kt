package fr.altorbe.kestrel

import android.app.KeyguardManager
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo as Node
import kotlinx.coroutines.delay

private fun Hands.window(pkg: String): Node? {
    if (getSystemService(KeyguardManager::class.java).isDeviceLocked || pkg in setOf(packageName,
        "com.android.systemui","com.google.android.permissioncontroller","com.android.permissioncontroller")) return null
    return rootInActiveWindow?.takeIf { it.packageName?.toString()==pkg && it.refresh() }
}

private fun Node.inApp(pkg: String) = isVisibleToUser && isEnabled && !isPassword && packageName?.toString()==pkg
private fun Node.byId(pkg: String, id: String) = findAccessibilityNodeInfosByViewId("$pkg:id/$id")
    .filter { it.inApp(pkg) && it.refresh() && it.inApp(pkg) }

private fun Hands.findTab(pkg: String, label: String): Node? {
    val root = window(pkg) ?: return null
    val queue = ArrayDeque<Node>()
    val bar = root.byId(pkg,"bottom_nav").singleOrNull()
    if (pkg==Chat.WA.pkg && bar==null) return null
    queue.add(bar ?: root)
    val choices = mutableSetOf<Node>()
    var budget = 650
    while (queue.isNotEmpty()) {
        val n = queue.removeFirst()
        if (--budget<0 || n.isPassword) return null
        if (n.inApp(pkg) && !n.isEditable && listOf(n.text,n.contentDescription).any { key(it?.toString().orEmpty())==label }) {
            val path = generateSequence(n) { it.parent }.take(7).toList()
            val nav = path.any {
                val id = it.viewIdResourceName.orEmpty().substringAfter(":id/")
                id.contains("bottom_nav") || id.contains("navigation_bar") || id.contains("tab_layout") ||
                    id.startsWith("tab_") || it.className?.toString()?.endsWith("TabWidget")==true
            }
            if (nav) {
                val controls = path.takeWhile { it != bar }.filter { it.inApp(pkg) && !it.isEditable && !it.isCheckable }
                val control = controls.lastOrNull { it.isSelected } ?: controls.firstOrNull { it.isClickable }
                control?.let(choices::add)
            }
        }
        if (queue.size+n.childCount>650) return null
        for (i in 0 until n.childCount) n.getChild(i)?.let(queue::addLast)
    }
    return choices.singleOrNull()
}

suspend fun Hands.selectTab(pkg: String, label: String): Boolean {
    if (label !in Navigation.tabs) return false
    val tab = findTab(pkg,label) ?: return false
    if (tab.isSelected) return true
    if (!tab.isClickable || !tab.refresh() || !tab.inApp(pkg) || foreground()!=pkg || !tab.performAction(Node.ACTION_CLICK)) return false
    repeat(5) {
        delay(180)
        if (findTab(pkg,label)?.isSelected==true) return true
    }
    return false
}

private fun Node.fill(text:String) = performAction(Node.ACTION_SET_TEXT,Bundle().apply {
    putCharSequence(Node.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,text)
})

// The recipient picker is a separate screen. Never click a row or a send button here.
suspend fun Hands.filterRecipients(chat: Chat, recipient: String): String {
    val pkg = chat.pkg
    val manual = "Sélectionne le destinataire et confirme dans ${chat.title}."
    repeat(12) {
        delay(150)
        val root = window(pkg) ?: return@repeat
        if (chat==Chat.WA && root.byId(pkg,"contact_picker_layout").isEmpty() && root.byId(pkg,"contact_list").isEmpty()) return@repeat
        val search = root.byId(pkg,"menuitem_search").singleOrNull() ?: return@repeat
        if (search.isClickable && search.performAction(Node.ACTION_CLICK)) {
            delay(450)
            val field = window(pkg)?.byId(pkg,"search_src_text")?.singleOrNull() ?: return manual
            if (field.isEditable && (field.text.isNullOrBlank() || field.isShowingHintText) && field.fill(recipient)) {
                delay(700)
                val page = window(pkg) ?: return manual
                if (chat==Chat.WA) {
                    val matches = page.byId(pkg,"contactpicker_row_name").count { it.text?.toString()==recipient }
                    if (matches!=1) return "Destinataire absent ou ambigu. Aucun envoi."
                }
                return "Recherche effectuée. Vérifie le destinataire dans ${chat.title}."
            }
        }
        return manual
    }
    return manual
}

// For an explicitly approved message in an already open chat, require a unique
// conversation header and the exact message in a previously empty composer.
suspend fun Hands.sendInOpenChat(d: Command.Message): String {
    val chat = requireNotNull(d.chat)
    val pkg = chat.pkg
    val no = "Conversation ou texte non confirmé. Aucun envoi."
    val header = if (chat==Chat.WA) "conversation_contact_name" else "thread_name"
    val editor = if (chat==Chat.WA) "entry" else "composer_edit_text"
    val send = if (chat==Chat.WA) "send" else "send_button"
    fun verified(): Node? {
        val root = window(pkg) ?: return null
        if (root.byId(pkg,header).singleOrNull()?.text?.toString()!=d.recipient) return null
        return root
    }
    val start = verified() ?: return no
    val field = start.byId(pkg,editor).singleOrNull() ?: return no
    if (!field.isEditable || (!field.text.isNullOrBlank() && !field.isShowingHintText)) return no
    if (!field.fill(d.body)) return no
    delay(450)
    val check = verified() ?: return no
    val button = check.byId(pkg,send).singleOrNull() ?: return no
    if (!button.isClickable || key(button.contentDescription?.toString().orEmpty()) !in setOf("envoyer","send","envoyer le message")) return no
    val current = verified() ?: return no
    if (current.windowId!=start.windowId || current.byId(pkg,editor).singleOrNull()?.text?.toString()!=d.body ||
        !button.refresh() || !button.inApp(pkg) || foreground()!=pkg) return no
    return if (button.performAction(Node.ACTION_CLICK)) "Envoi demandé à ${chat.title}." else no
}

internal data class WhatsAppTarget(val title:String, val windowId:Int)

internal fun Hands.sameConversation(target: WhatsAppTarget): Boolean {
    val pkg = Chat.WA.pkg
    val root = window(pkg) ?: return false
    return root.windowId==target.windowId &&
        root.byId(pkg,"conversation_contact_name").singleOrNull()?.text?.toString()==target.title
}

internal suspend fun Hands.openWhatsApp(name:String): WhatsAppTarget? {
    val pkg = Chat.WA.pkg
    fun page() = window(pkg)
    fun conversation(): WhatsAppTarget? {
        val root = page() ?: return null
        val title = root.byId(pkg,"conversation_contact_name").singleOrNull()?.text?.toString() ?: return null
        if (!matchesRecipient(title,name)) return null
        return WhatsAppTarget(title,root.windowId)
    }
    suspend fun waitNode(id:String): Node? {
        repeat(15) {
            delay(140)
            if (foreground()!=pkg) return null
            page()?.byId(pkg,id)?.singleOrNull()?.let { return it }
        }
        return null
    }
    val start = contextLaunch(pkg) ?: return null
    startActivity(start)
    delay(650)
    conversation()?.let { return it }
    if (page()?.byId(pkg,"conversation_contact_name")?.singleOrNull()!=null) {
        // Leave the conversation via its own toolbar, never dismiss a system prompt.
        val home = page()?.byId(pkg,"whatsapp_toolbar_home")?.singleOrNull() ?: return null
        if (!home.performAction(Node.ACTION_CLICK)) return null
        delay(500)
    }
    val fab = waitNode("fab") ?: return null
    if (key(fab.contentDescription?.toString().orEmpty()) !in
        setOf("nouv discussion","nouvelle discussion","nouvelle conversation","new chat")) return null
    if (!fab.isClickable || !fab.performAction(Node.ACTION_CLICK)) return null
    val search = waitNode("menuitem_search") ?: return null
    if (page()?.byId(pkg,"contact_picker_layout")?.size!=1) return null
    if (!isSelfRequest(name)) {
        if (!search.performAction(Node.ACTION_CLICK)) return null
        val field = waitNode("search_src_text") ?: return null
        if (!field.isEditable || !field.fill(name)) return null
        delay(850)
    }
    fun match(): Node? {
        val root = page() ?: return null
        if (!isSelfRequest(name) && root.byId(pkg,"search_src_text").singleOrNull()?.text?.toString()!=name) return null
        val rows = root.byId(pkg,"contactpicker_row_name")
        val item = rows.singleOrNull { matchesRecipient(it.text?.toString().orEmpty(),name) } ?: return null
        if (isSelfRequest(name) && rows.firstOrNull()!=item) return null
        return item
    }
    val item = match() ?: return null
    val label = item.text.toString()
    val row = generateSequence(item) { it.parent }.take(8).firstOrNull {
        it.viewIdResourceName=="$pkg:id/contactpicker_row_container" && it.inApp(pkg) && it.isClickable
    } ?: return null
    delay(300)
    val current = match() ?: return null
    if (current!=item || current.text.toString()!=label || !row.refresh() || !row.inApp(pkg) ||
        !row.performAction(Node.ACTION_CLICK)) return null
    waitNode("conversation_contact_name") ?: return null
    return conversation()?.takeIf { it.title==label }
}

private fun Hands.contextLaunch(pkg:String) = packageManager.getLaunchIntentForPackage(pkg)
    ?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
