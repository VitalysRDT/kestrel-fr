package fr.altorbe.kestrel

import android.content.Intent
import android.net.Uri
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.delay

private const val MAPS = "com.google.android.apps.maps"

internal suspend fun Hands.walkingDirections(route:Command.Walk):String {
    val url = Uri.parse("https://www.google.com/maps/dir/").buildUpon()
        .appendQueryParameter("api","1")
        .appendQueryParameter("origin",route.origin)
        .appendQueryParameter("destination",route.destination)
        .appendQueryParameter("travelmode","walking").build()
    // Keep the preview open. Never start guidance or substitute the phone's location.
    if (getSystemService(android.app.KeyguardManager::class.java).isDeviceLocked)
        throw AIProblem("Déverrouille le téléphone pour ouvrir Maps.")
    try {
        startActivity(Intent(Intent.ACTION_VIEW,url).setPackage(MAPS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_:android.content.ActivityNotFoundException) { throw AIProblem("Google Maps est indisponible.") }
    delay(600)
    var remaining = 20
    while (foreground()!=MAPS && remaining-- > 0) delay(150)
    var previous:String? = null
    repeat(40) {
        checkScreen(MAPS)
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        rootInActiveWindow?.let(queue::addLast)
        val descriptions = mutableListOf<Pair<String,Boolean>>()
        var budget = 800
        while (queue.isNotEmpty() && budget-- > 0) {
            val node = queue.removeFirst()
            if (node.packageName?.toString()!=MAPS) continue
            if (node.isPassword) throw AIProblem("Écran protégé. Lecture interrompue.")
            if (node.isVisibleToUser) node.contentDescription?.let { descriptions.add(it.toString() to node.isSelected) }
            for (index in 0 until minOf(node.childCount,100)) node.getChild(index)?.let(queue::addLast)
        }
        val report = Walking.report(route,descriptions)
        if (report!=null && report==previous) {
            checkScreen(MAPS)
            return report
        }
        previous=report
        delay(300)
    }
    throw AIProblem("Je n’ai pas pu vérifier le départ, la destination et la durée à pied dans Maps.")
}
