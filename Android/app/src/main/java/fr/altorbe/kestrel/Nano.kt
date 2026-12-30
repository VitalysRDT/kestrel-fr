package fr.altorbe.kestrel

import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.prompt.*
import kotlinx.coroutines.flow.collect

/** All Nano inference stays on this Android device. No remote fallback. */
class Nano {
    private val client by lazy { Generation.getClient(generationConfig {
        modelConfig = modelConfig { preference = ModelPreference.FULL }
    }) }
    private var features:List<Int>? = null
    private suspend fun capabilities() = features ?: client.getAvailableFeatures().also { features=it }
    suspend fun description():String {
        val state = state()
        if (state!=FeatureStatus.AVAILABLE) return label(state)
        val name = when (val id=client.getBaseModelName()) {
            "nano-v4-full" -> "Gemini Nano 4 Full"
            "nano-v4-fast" -> "Gemini Nano 4 Fast"
            else -> id
        }
        val thinking = if (Feature.THINKING_MODE in capabilities()) " · raisonnement disponible" else ""
        return "$name · ${client.getTokenLimit()} jetons$thinking"
    }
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
    suspend fun ask(text:String, image: ByteArray?, plan: Boolean, think:Boolean=false, live:Boolean=false): String {
        val status = state()
        if (status != FeatureStatus.AVAILABLE) throw AIProblem(label(status))
        val options = capabilities()
        val reason = think && !plan && !live && Feature.THINKING_MODE in options
        val rules = when {
            live -> BuildConfig.IOS_LIVE_RULES
            plan -> Instructions.plan
            reason -> Instructions.answer + " Vérifie les calculs avant de répondre. Pour une durée, convertis en minutes, additionne toutes les étapes et reconvertis le total en heures et minutes. Respecte le format demandé."
            else -> Instructions.answer
        }
        val system = Feature.SYSTEM_PROMPT in options
        val arrival = if (reason && image==null) TimeContext.arrival(text) else null
        // A model can turn even a verified time into an incorrect answer. Keep
        // clock arithmetic deterministic whenever the inputs fully specify it.
        if (arrival!=null) return if (text.contains("HH:mm",true)) arrival else "Heure de fin calculée : $arrival."
        val words = TextPart(if (system) text else rules + "\nDemande : " + text)
        val config: GenerateContentRequest.Builder.() -> Unit = {
            if (system) systemInstruction = SystemInstruction(rules)
            enableThinking = reason
            if (reason || live || plan) temperature = 0.1f
        }
        val req = if (image==null) generateContentRequest(words,config) else generateContentRequest(ImagePart(image),words,config)
        return client.generateContent(req).candidates.firstOrNull()?.text?.trim()?.takeIf { it.isNotEmpty() }
            ?: throw AIProblem("Gemini Nano n’a fourni aucune réponse.")
    }
    fun close() { client.close() }
}
