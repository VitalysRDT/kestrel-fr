package fr.altorbe.kestrel

enum class Chat(val title: String, val pkg: String) {
    WA("WhatsApp","com.whatsapp"), META("Messenger","com.facebook.orca");
    companion object {
        fun named(value: String) = when (key(value)) {
            "whatsapp","whats app","what s app" -> WA
            "messenger","facebook messenger" -> META
            else -> null
        }
        private val request = Regex("""^(?:envoie(?:r)? |prépare |écris |ecris |rédige )?(?:(?:un )?message\s+)?(?:sur |via )?(whats\s?app|messenger)\s+[àa]\s+(.+?)$""",RegexOption.IGNORE_CASE)
        private val suffix = Regex("""^(.+?)\s+(?:sur|via)\s+(whats\s?app|messenger)$""", RegexOption.IGNORE_CASE)
        fun parse(raw: String): Command? {
            val m = request.matchEntire(raw)
            if (m != null) {
                val d = French.parse("Message à " + m.groupValues[2]) as? Command.Message
                    ?: return Command.Info("Indique un destinataire et le texte du message.")
                return d.copy(chat=named(m.groupValues[1]))
            }
            return null
        }
        fun addressed(to: String, body: String, email: Boolean): Command.Message {
            val match = if (email) null else suffix.matchEntire(to)
            return if (match==null) Command.Message(to,body,email)
            else Command.Message(match.groupValues[1].trim(),body,false,named(match.groupValues[2]))
        }
    }
}

object Navigation {
    val tabs = setOf("discussions","actus","communautes","appels","chats","contacts","stories","conversations",
        "accueil","recherche","rechercher","bibliotheque","favoris","historique","abonnements","notifications",
        "profil","parametres","reglages","explorer","albums","photos","videos","collections","recents","archives",
        "fichiers","dossiers","musique","podcasts","publications","messages","statut","groupes","chaines")
    fun tab(input: String): String? {
        val label = key(input)
        val short = label.replaceFirst(Regex("^(?:ouvre|affiche|appuie sur|va dans|selectionne) (?:l onglet |le |les |l )?"),"")
        return short.takeIf { it != label && it in tabs }
    }
}

// This local intent never needs the model or the contents of a conversation.
internal object OpenThread {
    private const val app = """whats\s?app"""
    private val request = Regex(
        """^(?:(?:ouvre|lance) $app[, ]+(?:et |puis |ensuite )?)?(?:ouvre|ouvrir|affiche|afficher|va dans|accède à|accede a|montre[- ]moi) (?:sur $app )?(?:la |le |une? |ma )?(?:conversation|discussion|chat|fil de discussion)(?: (?:sur )?$app)? (?:avec |de |d[’']|du )?(.+?)$""",
        RegexOption.IGNORE_CASE)
    private val end = Regex("""(?: (?:sur|dans|via) $app|,? s[’' ]il (?:te|vous) pla[iî]t)$""", RegexOption.IGNORE_CASE)
    fun parse(text:String): Command? {
        val raw = request.matchEntire(text)?.groupValues?.get(1) ?: return null
        val name = raw.replace(end,"").replace(end,"").trim().trimEnd(',')
        if (name.length !in 2..90 || name.contains(':') ||
            Regex("""\b(puis|ensuite|messenger|signal|telegram|envoie)\b""",RegexOption.IGNORE_CASE).containsMatchIn(name))
            return Command.Info("Précise le nom du contact WhatsApp à ouvrir.")
        return Command.Thread(name)
    }
}
