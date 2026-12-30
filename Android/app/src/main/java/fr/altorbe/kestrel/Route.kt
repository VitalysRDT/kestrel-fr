package fr.altorbe.kestrel

// Only direct user input reaches this parser. Validate the entire sequence before launching.
sealed interface Step {
    data class Start(val app: String): Step
    data class Tab(val name: String): Step
    data class Move(val nav: Command.Nav): Step
    data class Clock(val tab: String): Step
    data class Review(val draft: Command.Message): Step
    data object Return: Step
}

object Routes {
    const val CLOCK = "com.google.android.deskclock"
    private val split = Regex("""\s*,?\s+(?:et puis|puis|ensuite|et ensuite)\s+""",RegexOption.IGNORE_CASE)
    private val tabs = mapOf("chronometre" to "stopwatch", "minuteurs" to "timer", "minuteur" to "timer",
        "alarmes" to "alarm", "alarme" to "alarm", "horloge mondiale" to "clock", "coucher" to "bedtime")
    fun parse(input: String): List<Step>? {
        val parts = split.split(input.trim())
        if (parts.size < 2) return null
        when (French.parse(input)) {
            is Command.Thread, is Command.Walk, is Command.Search, is Command.Info -> return null
            else -> Unit
        }
        // A compound Maps request must never be treated as two application names.
        if (Regex("""^(?:ouvre|lance|ouvrir) .{1,24} (?:cherche|recherche|trouve) """).containsMatchIn(key(parts.first())))
            return emptyList()
        val initial = French.parse(parts.first())
        if (initial !is Command.Open && initial != Command.Simple.SETTINGS) return null
        if (parts.size > 10) return emptyList()
        val steps = mutableListOf<Step>()
        for ((i, part) in parts.withIndex()) {
            val label = key(part)
            val tab = tabs[label.replaceFirst(Regex("^(?:ouvre|affiche|appuie sur|va dans|selectionne) (?:l onglet |le |les |l )?"),"")]
            val cmd = French.parse(part)
            val namedTab = Navigation.tab(part)
            val current = steps.filterIsInstance<Step.Start>().lastOrNull()
            val chat = current?.let { French.appKeys(it.app).firstNotNullOfOrNull(Chat::named) }
            steps += when {
                i > 0 && label in setOf("reviens dans kestrel","retour a kestrel","reviens sur kestrel","ouvre kestrel") ->
                    if (i == parts.lastIndex) Step.Return else return emptyList()
                cmd is Command.Message && !cmd.email && i == parts.lastIndex -> {
                    val implicit = if ("sms" in label.split(" ").take(3)) null else chat
                    Step.Review(cmd.copy(chat=cmd.chat ?: implicit))
                }
                i > 0 && tab != null -> Step.Clock(tab)
                i > 0 && namedTab != null && cmd != Command.Simple.SETTINGS -> Step.Tab(namedTab)
                cmd == Command.Simple.SETTINGS -> Step.Start("parametres")
                cmd is Command.Open && cmd.next == null -> Step.Start(cmd.app)
                cmd is Command.Nav && cmd !in listOf(Command.Nav.BACK,Command.Nav.HOME) &&
                    (cmd !in listOf(Command.Nav.READ,Command.Nav.SUMMARY) || i == parts.lastIndex) -> Step.Move(cmd)
                else -> return emptyList()
            }
        }
        return steps
    }
}
