package fr.altorbe.kestrel

// Deliberately separate from the assistant and the LLM. Only a final, local
// recognition result from the current prompt may approve a single message.
internal class WhatsAppConsent(val first:Int, val second:Int) {
    private val words = listOf("zéro","un","deux","trois","quatre","cinq","six","sept","huit","neuf")
    private var consumed = false
    init { require(first in 1..9 && second in 1..9) }

    fun prompt(who:String, body:String) =
        "WhatsApp. Destinataire : $who. Message : $body. Fin du message. Pour envoyer, dis « je confirme » suivi des deux chiffres : ${words[first]}, ${words[second]}. Sinon, dis « annule »."

    fun accept(text:String): Boolean {
        if (consumed) return false
        consumed = true
        val phrase = text.lowercase().trim().trimEnd('.', '!').replace(Regex("[ ,\\-]+")," ")
        return listOf(first.toString(),words[first]).any { a ->
            listOf(second.toString(),words[second]).any { b -> phrase=="je confirme $a $b" }
        } || phrase=="je confirme $first$second"
    }
}

internal fun isSelfRequest(name:String) = key(name) in setOf("moi","moi meme","mon propre numero","mon propre contact")
internal fun selfTitle(name:String) = Regex("""(?i).+\s\((vous|you|moi)\)$""").matches(name.trim())
internal fun matchesRecipient(name:String, requested:String) = if (isSelfRequest(requested)) selfTitle(name)
    else name.trim().equals(requested.trim(),ignoreCase=true)
