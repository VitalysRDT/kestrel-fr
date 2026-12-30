package fr.altorbe.kestrel

import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.prompt.*
import kotlinx.coroutines.flow.collect

/** All Nano inference stays on this Android device. No remote fallback. */
class Nano {
    private val client by lazy { Generation.getClient() }
    suspend fun state(): Int = client.checkStatus()
    fun label(status: Int) = when(status) {
        FeatureStatus.AVAILABLE -> "Gemini Nano est prêt sur cet appareil."
        FeatureStatus.DOWNLOADABLE -> "Un téléchargement du modèle est nécessaire."
        FeatureStatus.DOWNLOADING -> "Le système télécharge le modèle."
        else -> "Gemini Nano n’est pas disponible sur cet appareil ou ce profil."
    }
    suspend fun prepare(progress: (String)->Unit): String {
        val status = state()
        if (status == FeatureStatus.DOWNLOADABLE || status == FeatureStatus.DOWNLOADING) {
            client.download().collect { event ->
                when (event) {
                    is DownloadStatus.DownloadFailed -> throw AIProblem("Téléchargement interrompu. Vérifie AICore et le Wi-Fi.")
                    is DownloadStatus.DownloadProgress -> progress("Téléchargement du modèle en cours…")
                    else -> Unit
                }
            }
        }
        return label(state())
    }
    suspend fun ask(text:String, image: ByteArray?, plan: Boolean): String {
        val status = state()
        if (status != FeatureStatus.AVAILABLE) throw AIProblem(label(status))
        val words = TextPart((if(plan) Instructions.plan else Instructions.answer) + "\nDemande : " + text)
        val req = if (image==null) generateContentRequest(words) {} else generateContentRequest(ImagePart(image),words) {}
        return client.generateContent(req).candidates.firstOrNull()?.text?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw AIProblem("Gemini Nano n’a fourni aucune réponse.")
    }
    fun close() { client.close() }
}
