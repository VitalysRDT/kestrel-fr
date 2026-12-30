package fr.altorbe.kestrel

import java.time.LocalTime
import java.util.Locale

/** Ground simple elapsed-time questions in local arithmetic. Ambiguous timelines stay with the model. */
internal object TimeContext {
    private val interval = Regex("""\b(\d{1,2})\s*(?:heures?|h|:)\s*([0-5]?\d)?(?:\s*(?:min|minutes?))?\b|\b(\d{1,3})\s*(?:min|minutes?)\b""")
    fun arrival(text:String):String? {
        val q = text.lowercase(Locale.FRANCE)
        if (!Regex("""\b(?:part|départ|démarre|commence|quitte)\b""").containsMatchIn(q) ||
            !Regex("""\b(?:arrive|arrivée|fin|termine|finit)\b""").containsMatchIn(q) ||
            Regex("""\b(?:moins|avance|inclus|dont|fuseau|décalage|hier|demain|sauf|retire|déjà|précédente|plus tôt|si|ou|sans|pas)\b""").containsMatchIn(q)) return null
        val spans = interval.findAll(q).toList()
        if (spans.size !in 2..6 || spans.drop(1).any { it.value.contains(':') }) return null
        if (interval.replace(q," ").any { it.isDigit() }) return null
        val start = spans.first()
        if (!q.take(start.range.first).trimEnd().endsWith("à")) return null
        val hour = start.groupValues[1].toIntOrNull() ?: return null
        if (hour>23) return null
        val durations = spans.drop(1).map { span ->
            if (q.take(span.range.first).trimEnd().endsWith("à")) return null
            val v=span.groupValues
            (v[1].toIntOrNull() ?: 0)*60 + (v[2].toIntOrNull() ?: 0) + (v[3].toIntOrNull() ?: 0)
        }
        val minutes=hour*60+(start.groupValues[2].toIntOrNull() ?: 0)+durations.sum()
        return LocalTime.ofSecondOfDay(minutes%1440*60L).toString()
    }
}
