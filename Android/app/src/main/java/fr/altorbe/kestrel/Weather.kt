package fr.altorbe.kestrel

object Weather {
    private val options = setOf(RegexOption.IGNORE_CASE)
    private val request = Regex("""^(?:(?:cherche|recherche|trouve|donne[- ]moi|lis[- ]moi|affiche|quelle est)\s+)?(?:la\s+)?m[ée]t[ée]o\s+(?:[àa]|pour|de|sur)\s+(.+)$""", options)
    private val reading = Regex("""(?:\s*,?\s+(?:et(?: puis)?|puis|ensuite)\s+|,\s*)(?:lis|lit|lire)[ -](?:la|les)(?:\s+[àa] voix haute)?$""",options)
    private val pair = Regex("""\s*,?\s+et\s+([àa]\s+)?""",options)
    private val city = Regex("""[\p{L}][\p{L} ’'.-]{0,64}""")
    fun parse(text:String):Command? {
        val input = request.matchEntire(text)?.groupValues?.get(1) ?: return null
        if (Regex("""\b(?:google|youtube|maps|internet|web)\b""",options).containsMatchIn(input)) return null
        val places = input.replace(reading,"").trimEnd(',', ' ')
        if (Regex("""\b(?:demain|semaine|hier|vendredi|samedi|dimanche|lundi|mardi|mercredi|jeudi|puis|ensuite)\b""",options).containsMatchIn(places)) return null
        val names = pair.split(places)
        if (names.size !in 1..2 || names.any { !city.matches(it) }) return null
        val ambiguous = places==input && names.size==2 && pair.find(places)?.groups?.get(1)==null &&
            key(names[1]) in setOf("lille","lila","lilas","lilla","lil a","li la","l il a","l ile","lille la","l i la")
        return Command.Weather(names.first(),names.getOrNull(1),ambiguous)
    }

    fun forInput(action:Command, fromVoice:Boolean):Command =
        if (fromVoice && action is Command.Weather && action.ambiguous) action.copy(other=null)
        else action

    private val degree = Regex("""[−-]?\d{1,2}\s*°(?:\s*[CF])?""")
    private val time = Regex("""(?:[01]?\d|2[0-3])[:h][0-5]\d""")
    private fun spoken(temp:String) = temp.replace("−","moins ").replace("-","moins ").replace("°"," degrés")
    fun describe(city:String, labels:List<String>):String? {
        val rows = labels.map { it.replace('\u00a0',' ').trim() }.filter { it.isNotBlank() }
        val update = rows.indexOfFirst { key(it).startsWith("mise a jour") }
        if (update !in 1..6 || key(rows[update-1])!=key(city)) return null
        val temperature = rows.indices.firstOrNull { it>update && degree.matches(rows[it]) } ?: return null
        if (temperature !in (update+2)..(update+6)) return null
        val condition = rows[temperature-1]
        if (condition.length>65 || condition.none { it.isLetter() } || key(condition)=="enregistrer") return null
        val now = "À $city, ${condition.lowercase()}, ${spoken(rows[temperature])}."
        val hours = rows.indexOfFirst { key(it)=="previsions par heure" }
        if (hours<0) return null
        val forecasts = mutableListOf<String>()
        for (i in hours+1 until rows.size) {
            if (!time.matches(rows[i])) continue
            val group = rows.subList(maxOf(i-4,hours+1),i)
            val start = group.indexOfLast { degree.matches(it) }
            if (start<0 || start+1>=group.size) continue
            val sky = group[start+1]
            if (sky.none { it.isLetter() } || sky.length>65 || key(sky)=="maintenant") continue
            val hour = rows[i].replace(":00"," heures").replace(":"," heures ")
            forecasts.add("À $hour, ${sky.lowercase()}, ${spoken(group[start])}.")
            if (forecasts.size==2) break
        }
        return if (forecasts.isEmpty()) null else now+" "+forecasts.joinToString(" ")
    }
}
