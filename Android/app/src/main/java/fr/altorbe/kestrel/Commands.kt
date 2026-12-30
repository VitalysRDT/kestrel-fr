package fr.altorbe.kestrel

import java.text.Normalizer
import java.util.Locale

/** Texte normalisé pour comparer, jamais pour dicter le contenu d'un message. */
fun key(text: String): String = Normalizer.normalize(text.lowercase(Locale.FRENCH), Normalizer.Form.NFD)
    .replace(Regex("\\p{Mn}"), "").replace(Regex("[^a-z0-9]+"), " ").trim()

sealed interface Command {
    data class Thread(val name:String) : Command
    data class Walk(val origin:String,val destination:String):Command
    data class Weather(val city:String, val other:String?=null, val ambiguous:Boolean=false):Command
    data class Open(val app: String, val next: Nav? = null) : Command
    data class Search(val text: String, val site: Site) : Command
    data class Message(val recipient: String, val body: String, val email: Boolean, val chat: Chat? = null) : Command
    data class Timer(val seconds: Int) : Command
    data class Ask(val text: String, val plan: Boolean = false) : Command
    data class Info(val text: String) : Command
    enum class Nav : Command { DOWN, UP, BACK, HOME, READ, SUMMARY, LIBRARY, SUBSCRIPTIONS, FAVORITES, HISTORY }
    enum class Simple : Command { STOP, PAUSE, RESUME, TIME, DATE, HELP, SETTINGS, APPS, SCREEN, UNKNOWN }
    enum class Site { AUTO, WEB, YOUTUBE, MAPS, REDDIT }
}

object French {
    const val help = "« Ouvre Spotify », « cherche des trains pour Nantes », « minuteur de 5 minutes », « lis l’écran », « message à Léa : j’arrive ». Pour l’IA, commence par « Question »."
    private val options = setOf(RegexOption.IGNORE_CASE)
    private val opening = Regex("""^(?:ouvre|lance|affiche|démarre|demarre|ouvrir|lancer|open|va dans)\s+(?:l[’']application\s+|l[’']appli\s+)?(.+)$""", options)
    private val sequence = Regex("""\s*,?\s+(?:et puis|ensuite|puis|et)\s+""", options)
    private val search = Regex("""^(?:cherche|recherche|trouve|rechercher)(?:\s+(?:sur|dans)\s+(reddit|youtube|google maps|maps|google|internet))?\s+(.+?)(?:\s+sur\s+(reddit|youtube|google maps|maps|google|internet))?$""", options)
    private val message = Regex("""^(?:(?:envoie|rédige|prépare|ecris|écris)\s+(?:un\s+)?)?(sms|message|mail|e-mail)\s+[àa]\s+([^:]{1,100}?)(?:\s*[:,]\s*|\s+(?:pour lui dire|pour dire|qui dit|disant)\s+)(.+)$""", options)
    private val duration = Regex("""(?:mets |lance |demarre |cree )?(?:un )?(?:minuteur|timer) (?:de |pour )?(\d+|une?|deux|trois|quatre|cinq|dix|quinze|vingt|trente) (s|seconde[s]?|min|minute[s]?|heure[s]?|h)""")
    private val numbers = mapOf("un" to 1, "une" to 1, "deux" to 2, "trois" to 3, "quatre" to 4,
        "cinq" to 5, "dix" to 10, "quinze" to 15, "vingt" to 20, "trente" to 30)
    private fun nav(text: String) = when (key(text)) {
        "descends", "descend", "defile vers le bas", "fais defiler vers le bas", "fais defiler" -> Command.Nav.DOWN
        "monte", "remonte", "defile vers le haut", "fais defiler vers le haut" -> Command.Nav.UP
        "resume l ecran", "resume cette page", "resume cet ecran" -> Command.Nav.SUMMARY
        "ouvre la bibliotheque", "appuie sur bibliotheque" -> Command.Nav.LIBRARY
        "appuie sur abonnements", "va dans abonnements" -> Command.Nav.SUBSCRIPTIONS
        "appuie sur favoris", "va dans favoris" -> Command.Nav.FAVORITES
        "appuie sur historique", "va dans historique" -> Command.Nav.HISTORY
        "retour", "reviens en arriere", "page precedente" -> Command.Nav.BACK
        "accueil", "ecran d accueil", "retour a l accueil", "reviens a l accueil" -> Command.Nav.HOME
        "lis l ecran", "lis la page", "lis cet ecran", "que vois tu" -> Command.Nav.READ
        else -> null
    }
    // Only an explicit « Fais » request can reach this limited interpreter.
    // Screen content and answers to questions are never executable.
    fun planned(line: String, owner: String): Command? {
        if (line.length > 500 || line.contains('\n') || line.contains('\r')) return null
        val cmd = parse(line)
        return when (cmd) {
            is Command.Open -> if (cmd.next in listOf(null,Command.Nav.DOWN,Command.Nav.UP) && key(cmd.app).length >= 2 &&
                (" " + key(owner) + " ").contains(" " + key(cmd.app) + " ")) cmd else null
            is Command.Search -> if (key(cmd.text).length >= 2 && key(owner).contains(key(cmd.text))) cmd else null
            Command.Simple.TIME, Command.Simple.DATE -> cmd
            else -> null
        }
    }
    /** Respecte le nom complet (ex. Le Monde), puis retire les articles dictés. */
    fun appKeys(name: String): List<String> {
        val full = key(name)
        val short = full.removePrefix("l application ").removePrefix("l appli ")
            .replaceFirst(Regex("^(?:l|la|le|les) "), "")
            .replaceFirst(Regex(" (?:s il te plait|s il vous plait|stp)$"), "")
        return listOf(full, short).filter { it.isNotBlank() }.distinct()
    }
    fun parse(input: String): Command {
        val raw = input.trim().replace(Regex("""^(?:kestrel[, ]+|peux[- ]tu |pourrais[- ]tu |est-ce que tu peux )""", options), "")
        val text = raw.trimEnd('.', '!', '?', ' ')
        val normal = key(text)
        nav(text)?.let { return it }
        when (normal) {
            "stop", "arrete", "arret", "annule", "arrete tout", "tais toi", "arret d urgence" -> return Command.Simple.STOP
            "attends", "pause", "patiente", "mets en pause" -> return Command.Simple.PAUSE
            "reprends", "continue", "vas y", "reprise" -> return Command.Simple.RESUME
            "heure", "quelle heure est il", "il est quelle heure", "donne moi l heure" -> return Command.Simple.TIME
            "date", "quel jour sommes nous", "on est quel jour", "quelle est la date" -> return Command.Simple.DATE
            "aide", "commandes", "que sais tu faire" -> return Command.Simple.HELP
            "ouvre les parametres", "ouvre les reglages", "parametres", "reglages" -> return Command.Simple.SETTINGS
            "analyse l ecran", "analyse cet ecran", "regarde mon ecran", "capture l ecran" -> return Command.Simple.SCREEN
            "applications", "mes applications", "mes applis", "liste des applications" -> return Command.Simple.APPS
        }
        if (normal.startsWith("fais ouvrir ") || normal.startsWith("fais lancer ")) {
            val command = text.replaceFirst(Regex("^fais +",options), "")
            if (command != text) return parse(command)
        }
        if (normal.startsWith("fais ") || normal.startsWith("demande a l ia "))
            return Command.Ask(raw, plan = true)
        AppSearch.combined(text)?.let { return it }
        Walking.parse(text)?.let { return it }
        OpenThread.parse(text)?.let { return it }
        Chat.parse(raw)?.let { return it }
        message.matchEntire(raw)?.destructured?.let { (kind, to, body) ->
            return Chat.addressed(to.trim(), body.trim(), kind.endsWith("mail", true))
        }
        if (normal.startsWith("envoie ") || normal.startsWith("sms ") || normal.startsWith("message a ") || normal.startsWith("mail a "))
            return Command.Info("Indique le destinataire et le texte. Exemple : « Message à Léa : j’arrive. »")
        duration.matchEntire(normal)?.destructured?.let { (value, unit) ->
            val seconds = (numbers[value] ?: value.toIntOrNull() ?: 0).toLong() * when (unit.first()) { 'h' -> 3600; 'm' -> 60; else -> 1 }
            return if (seconds in 1..86400) Command.Timer(seconds.toInt()) else Command.Info("Choisis une durée entre une seconde et 24 heures.")
        }
        fr.altorbe.kestrel.Weather.parse(text)?.let { return it }
        search.matchEntire(text)?.destructured?.let { (prefix, query, suffix) ->
            val site = when (key(prefix.ifBlank { suffix })) {
                "" -> Command.Site.AUTO
                "reddit" -> Command.Site.REDDIT
                "youtube" -> Command.Site.YOUTUBE
                "maps", "google maps" -> Command.Site.MAPS
                else -> Command.Site.WEB
            }
            return Command.Search(query, site)
        }
        opening.matchEntire(text)?.groupValues?.get(1)?.let { name ->
            val parts = sequence.split(name, 2)
            val next = parts.getOrNull(1)?.let { nav(it) }
            if (next == null || next == Command.Nav.BACK || next == Command.Nav.HOME) return Command.Open(name)
            return Command.Open(parts.first().trimEnd(','), next)
        }
        if (normal.substringBefore(' ') in setOf("achete","supprime","paie","vire","transfere","efface","valide","autorise","confirme"))
            return Command.Info("Cette action sensible doit être réalisée manuellement.")
        val question = raw.replace(Regex("""^(?:question|demande à l[’']ia)\s*[: ,]\s*""", options), "")
        if (raw.startsWith("question", true) || raw.endsWith("?") || normal.substringBefore(' ') in
            setOf("comment", "explique", "pourquoi", "quelle", "quelles", "quel", "quels", "quand", "qui", "combien", "ou", "resume", "traduis", "donne"))
            return Command.Ask(question)
        return Command.Simple.UNKNOWN
    }
}

fun smsNumber(value: String): String? {
    val digits = value.replace(Regex("""[ .()\-]"""),"")
    return digits.takeIf { it.matches(Regex("""(?:\+[1-9][0-9]{7,14}|[0-9]{10,15})""")) }
}
