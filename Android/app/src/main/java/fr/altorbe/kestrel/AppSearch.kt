package fr.altorbe.kestrel

object AppSearch {
    const val REDDIT = "com.reddit.frontpage"
    private val redditLaunch = Regex("""^(?:ouvre|lance|ouvrir)\s+reddit[\s,;:.]+(?:(?:et|puis|ensuite)\s+)?((?:cherche|recherche|trouve)\s+.+)$""",RegexOption.IGNORE_CASE)
    private val article = Regex("""^(?:les|des|un|une|le|la)\s+""",RegexOption.IGNORE_CASE)

    fun combined(text:String):Command.Search? {
        val request = redditLaunch.matchEntire(text)?.groupValues?.get(1) ?: return null
        val search = French.parse(request) as? Command.Search ?: return null
        return if (search.site==Command.Site.AUTO) search.copy(site=Command.Site.REDDIT) else search
    }

    // Keep corrections scoped to a complete dictated query. Never reinterpret it as a command.
    fun corrected(text:String, dictionary:Map<String,String>):String {
        val term=text.trim()
        return dictionary[key(term)] ?: dictionary[key(term.replaceFirst(article,""))] ?: term
    }

    fun resolve(command:Command, voice:Boolean, active:String?, apps:List<Pair<String,String>>,
                dictionary:Map<String,String>):Command {
        if (voice && command is Command.Open && French.appKeys(command.app).any { it in setOf("edit","red it","redd it","redit") }) {
            val names = French.appKeys(command.app)
            if (apps.any { key(it.first) in names }) return command
            val reddit = apps.singleOrNull { it.second==REDDIT } ?: return command
            if (apps.count { key(it.first)==key(reddit.first) }==1) return command.copy(app=reddit.first)
        }
        if (command !is Command.Search) return command
        val site = when {
            command.site!=Command.Site.AUTO -> command.site
            active==REDDIT -> Command.Site.REDDIT
            active=="com.google.android.youtube" -> Command.Site.YOUTUBE
            active=="com.google.android.apps.maps" -> Command.Site.MAPS
            else -> Command.Site.WEB
        }
        val query = if (voice) corrected(command.text,dictionary) else command.text
        return Command.Search(query,site)
    }
}
