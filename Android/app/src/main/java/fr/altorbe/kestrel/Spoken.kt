package fr.altorbe.kestrel

// French speech engines often split the foreign brand into several words.
object Spoken {
    private val wake = Regex("""^(?:(?:ok|hey|hé|dis|salut)[ ,]+)?(?:[kc][eéè]s[ -]?tr[eèê]l(?:le)?|assistant|assistance vocale)[ ,:!.\-]+""",RegexOption.IGNORE_CASE)
    fun command(input: String): String = input.trim().replaceFirst(wake, "").trim()
}
