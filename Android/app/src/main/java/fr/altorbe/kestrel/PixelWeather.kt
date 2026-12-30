package fr.altorbe.kestrel

import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo as Node
import kotlinx.coroutines.delay

private const val WEATHER = "com.google.android.apps.weather"
private fun Node.label() = (text ?: contentDescription)?.toString().orEmpty().trim()
private fun Hands.weatherNodes(): List<Node> {
    checkScreen(WEATHER)
    val root = rootInActiveWindow ?: return emptyList()
    val nodes = mutableListOf<Node>()
    val stack = ArrayDeque<Node>()
    stack.add(root)
    var budget = 650
    while (stack.isNotEmpty() && budget-- > 0) {
        val n = stack.removeLast()
        if (n.packageName?.toString()!=WEATHER) continue
        if (n.isPassword) throw AIProblem("Écran protégé. Lecture arrêtée.")
        if (n.isVisibleToUser) nodes.add(n)
        for (i in minOf(100,n.childCount)-1 downTo 0) n.getChild(i)?.let(stack::addLast)
    }
    return nodes
}

internal suspend fun Hands.forecast(city:String):String {
    fun click(node:Node) {
        checkScreen(WEATHER)
        if (!node.refresh() || !node.isVisibleToUser || node.packageName?.toString()!=WEATHER ||
            !node.isEnabled || !node.isClickable || key(node.label()).startsWith("enregistrer") ||
            !node.performAction(Node.ACTION_CLICK)) throw AIProblem("Navigation impossible dans Météo.")
    }
    if (foreground()!=WEATHER) {
        val intent = packageManager.getLaunchIntentForPackage(WEATHER)
            ?: throw AIProblem("Météo Pixel n’est pas installée.")
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        delay(500)
        var tries=15
        while (foreground()!=WEATHER && tries-->0) delay(120)
    }
    var entered = false
    var retries = 0
    var waiting = 0
    var selected = false
    var navigations = 0
    repeat(50) {
        val nodes = weatherNodes()
        val labels = nodes.map { it.label() }
        if (selected) {
            Weather.describe(city,labels)?.let { checkScreen(WEATHER); return it }
        } else {
            val search = nodes.singleOrNull { it.isEditable && it.isEnabled }
            val add = nodes.singleOrNull { key(it.label())=="ajouter un lieu prefere" }
            val back = nodes.singleOrNull { key(it.label())=="remonter" }
            when {
                search!=null && (!entered || (waiting>=10 && retries<2)) -> {
                    // Wait for the search UI to bind. A field can accept text before its
                    // results listener is attached. Re-enter only our own unchanged query.
                    if (entered && key(search.label())!=key(city)) throw AIProblem("Recherche modifiée. Je m’arrête.")
                    if (!search.isFocused) search.performAction(Node.ACTION_FOCUS)
                    delay(350)
                    fun write(value:String) {
                        checkScreen(WEATHER)
                        if (!search.refresh() || !search.isEditable || search.isPassword ||
                            !search.performAction(Node.ACTION_SET_TEXT,Bundle().apply {
                                putCharSequence(Node.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value)
                            })) throw AIProblem("Recherche impossible dans Météo.")
                    }
                    if (entered || key(search.label())==key(city)) {
                        retries++
                        write("")
                        delay(400)
                    }
                    if (city.length>2) {
                        write(city.dropLast(1))
                        delay(170)
                    }
                    write(city)
                    entered=true
                    waiting=0
                    delay(650)
                }
                search!=null && entered && key(search.label())==key(city) -> {
                    waiting++
                    if (labels.none { key(it)=="resultats associes au lieu" }) {
                        delay(160)
                        return@repeat
                    }
                    val matches = nodes.filter { !it.isEditable && key(it.label())==key(city) }
                    if (matches.size>1) throw AIProblem("Plusieurs lieux portent ce nom. Précise la ville.")
                    val match=matches.singleOrNull()
                    if (match!=null) {
                        val row = generateSequence(match) { it.parent }.take(4).firstOrNull {
                            it.isClickable && !it.isEditable && !it.className.toString().endsWith("Button")
                        } ?: throw AIProblem("Impossible de sélectionner la ville sans l’enregistrer.")
                        if (!match.refresh() || key(match.label())!=key(city)) throw AIProblem("Le résultat a changé.")
                        click(row)
                        selected=true
                        delay(450)
                    }
                }
                !entered && navigations<3 && (add!=null || back!=null) -> {
                    click(add ?: requireNotNull(back))
                    navigations++
                    delay(450)
                }
            }
        }
        delay(160)
    }
    throw AIProblem(when {
        selected -> "Prévisions horaires non vérifiées pour $city."
        !entered -> "Champ de recherche indisponible dans Météo."
        else -> "Je n’ai pas trouvé $city dans Météo."
    })
}
