package fr.altorbe.kestrel

/** Parse the whole utterance before generic app opening and sequence splitting. */
object Walking {
    private const val separator = """[\s,;:.]+(?:(?:et puis|puis|ensuite|et)\s+)?"""
    private val maps = Regex("""^(?:ouvre|ouvrir|lance|va dans)\s+(?:google\s+)?(maps?|ma[ ’'-]?apps?|m[’']apps?|mapse|mappes?|max)$separator(?:cherche|recherche|trouve)\s+(.+)$""",RegexOption.IGNORE_CASE)
    private val transition = Regex("""[\s,;:.]+(?:(?:et puis|puis|ensuite|et)\s+)?(?:(?:affiche|montre|calcule|donne)(?:[- ]moi)?\s+)?(?:l[’' ]|un |le )?(?:itin[ée]raire|trajet|chemin)\b""",RegexOption.IGNORE_CASE)
    private val originMarker = Regex("""\b(?:depuis|[àa] partir de|au d[ée]part de)\s+""",RegexOption.IGNORE_CASE)
    private val read = Regex("""[\s,;:.]+(?:(?:et|puis|ensuite)\s+)?(?:lis|lit|lire|dis|donne|indique|li|lise)(?:[- ]moi)?\s+(?:la dur[ée]e|le temps(?: de trajet)?)(?:\s+[àa] voix haute)?$""",RegexOption.IGNORE_CASE)
    private val spokenDuration = Regex("""[\s,;:.]+(?:et|puis|ensuite)\s+[^,;:.]{1,23}\s+(?:la |sa )?dur[ée]e$""",RegexOption.IGNORE_CASE)
    private val extra = Regex("""\b(puis|ensuite|et (?:envoie|ouvre|appuie|partage|lance|supprime|lis|dis|affiche))\b""",RegexOption.IGNORE_CASE)

    fun parse(text:String):Command? {
        val (app,request) = maps.matchEntire(text)?.destructured ?: return null
        val simple = request.trimEnd('.','?','!')
        val step = transition.find(simple)
        if (step==null) {
            if (key(app) !in setOf("map","maps")) return null
            if (extra.containsMatchIn(simple) || key(simple).contains("itineraire")) return null
            return Command.Search(simple,Command.Site.MAPS)
        }
        val destination = simple.take(step.range.first).trimEnd(',', ' ')
        val directions = simple.drop(step.range.last+1)
        val from = originMarker.find(directions) ?: return null
        if (key(directions.take(from.range.first)) !in setOf("a pied","a pieds","en marchant")) return null
        val rest = directions.drop(from.range.last+1)
        val origin = rest.replace(read,"").replace(spokenDuration,"").trimEnd(',', ' ')
        if (listOf(origin,destination).any { it.length !in 2..150 || extra.containsMatchIn(it) || it.any(Char::isISOControl) })
            return Command.Info("Précise uniquement le départ et la destination du trajet à pied.")
        return Command.Walk(origin.trim(),destination.trim())
    }

    private fun place(value:String) = key(value).split(' ')
        .filterNot { it in setOf("le","la","l","les","au","aux","du","de","des","d") }
    private fun matches(expected:String, actual:String):Boolean {
        val terms = place(expected)
        return terms.isNotEmpty() && place(actual).windowed(terms.size).any { it==terms }
    }
    private val minutes = Regex("""^a pied (?:([0-9]+) (?:h|heure|heures)(?: et )? ?)?(?:([0-9]+) (?:min|minute|minutes))?$""")
    fun report(route:Command.Walk, descriptions:List<Pair<String,Boolean>>):String? {
        fun endpoint(prefix:String) = descriptions.map { it.first }.singleOrNull {
            it.startsWith(prefix,ignoreCase=true)
        }?.substring(prefix.length)?.trim()?.takeIf { it.length in 1..150 }
        val from = endpoint("Lieu de départ,") ?: return null
        val to = endpoint("Destination,") ?: return null
        if (!matches(route.origin,from) || !matches(route.destination,to)) return null
        val active = descriptions.filter { it.second }.map { key(it.first) }.singleOrNull { it.startsWith("a pied ") } ?: return null
        val (h,m) = minutes.matchEntire(active)?.destructured ?: return null
        val hours = h.toIntOrNull() ?: 0
        val mins = m.toIntOrNull() ?: 0
        if (hours==0 && mins==0) return null
        val duration = listOfNotNull(
            if (hours>0) "$hours heure"+if (hours>1) "s" else "" else null,
            if (mins>0) "$mins minute"+if (mins>1) "s" else "" else null
        ).joinToString(" et ")
        return "À pied, le trajet entre $from et $to est estimé à $duration."
    }
}
