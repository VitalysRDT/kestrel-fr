import SwiftUI

struct HelpPage: View {
    let close: () -> Void
    var body: some View {
        FlightPage(title: "Mode d’emploi", id: "help.done", close: close) {
            FlightSection(title: "En trois étapes") {
                HelpStep(title: "Démarrer", words: "Touchez « Parler », activez le micro et partagez tout l’écran.")
                HelpStep(title: "Parler", words: DeviceForm.pad
                    ? "Dans n’importe quelle app, dites ce que vous voulez faire. Suivez la progression dans Kestrel ou dans l’activité en direct sur l’écran verrouillé."
                    : "Dans n’importe quelle app, dites ce que vous voulez faire. Dans la Dynamic Island, le faucon plane quand il écoute et plonge quand il agit.")
                HelpStep(title: "Guider Kestrel", words: "Dites « attends » pour suspendre la tâche, « reprends » pour continuer ou « arrête » pour l’interrompre. Vous pouvez aussi préciser votre demande.")
            }
            FlightSection(title: "Exemples de demandes") {
                ForEach(["Lance une vidéo de cuisine sur YouTube", "Envoie un message à Sam pour dire que j’ai dix minutes de retard", "Trouve un café ouvert près de moi", "Multiplie 47 par 29 dans Calculatrice"], id: \.self) { FlightRow(title: "“\($0)”") }
            }
            FlightSection(title: "Bon à savoir") {
                if !DeviceForm.pad {
                    HelpTopic(title: "Bouton Action", words: "\(ActionButton.steps)")
                }
                HelpTopic(title: "Centre de contrôle", words: "\(ControlButton.steps)")
                HelpTopic(title: "Ce que reçoit votre IA",
                    words: "Votre IA reçoit vos paroles transcrites et des images de tout l’écran, notifications comprises. Votre voix reste sur cet \(DeviceForm.name). L’IA peut contrôler cet \(DeviceForm.name) jusqu’à la fin de l’appel. Masquez les informations sensibles.")
                HelpTopic(title: "Jumelage",
                    words: "Sur un réseau Wi-Fi de confiance, touchez « Jumeler cet \(DeviceForm.name) » et autorisez le réseau local. Choisissez Kestrel dans Réglages → Confidentialité et sécurité → Mode développeur. Si l’option manque, attendez dix secondes pendant le jumelage et rouvrez Réglages. Après activation, redémarrez, déverrouillez, confirmez et recommencez le jumelage.")
                HelpTopic(title: "Téléchargement initial",
                    words: "Si \(DeviceForm.os) a besoin des fichiers Apple, Kestrel télécharge et installe 20,5 Mo. Gardez l’app ouverte jusqu’à la fin. La voix française est incluse ou téléchargée à la première utilisation.")
                HelpTopic(title: "Votre IA",
                    words: "Utilisez Claude Code, Codex ou Antigravity sur votre Mac ou PC, votre abonnement ChatGPT ou une clé API OpenAI, Claude, Gemini, OpenRouter ou OpenCode Go. Vous pouvez changer d’IA dans les réglages.")
                HelpTopic(title: "Votre VPN habituel",
                    words: "\(DeviceForm.os) ne gère qu’un VPN à la fois. Kestrel Local remplace donc le vôtre pendant l’appel. Reconnectez-le ensuite si nécessaire. Si votre VPN peut rediriger 10.7.0.1 vers cet \(DeviceForm.name), Kestrel l’utilise sans le déconnecter. Cette option existe dans Clash, sing-box et Surge. Consultez le dépannage.")
                HelpTopic(title: "Données cellulaires",
                    words: "\(DeviceForm.os) active les commandes en Wi-Fi ou en mode Avion. Si nécessaire, activez le mode Avion un instant puis désactivez-le. L’appel se poursuivra sur le réseau mobile.")
            }
            FlightSection(footer: "Chaque erreur possède un code, par exemple MD-31. Touchez « Détails » pour consulter les étapes et le rapport à partager.") {
                Link(destination: FlightFault.guide) {
                    FlightRow(title: "Dépannage", note: "Ouvrir le guide de dépannage") {
                        RowArrow(leaves: true)
                    }
                }
                .buttonStyle(RowButton())
            }
        }
    }
}

private struct HelpStep: View {
    let title: LocalizedStringKey
    let words: LocalizedStringKey
    var body: some View { FlightRow(title: title, note: words).accessibilityElement(children: .combine) }
}

private struct HelpTopic: View {
    let title: LocalizedStringKey
    let words: LocalizedStringKey
    var body: some View {
        DisclosureGroup { Text(words) } label: { FlightRow(title: title) }
            .disclosureGroupStyle(FlightDisclosure())
    }
}
