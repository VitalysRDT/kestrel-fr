import SwiftUI
import UIKit

/// Each screen follows a real setup milestone. Only the owner can approve
/// pairing, the local VPN, installation or account access.
struct FlightGuide: View {
    @ObservedObject var model: FlightLive
    @ObservedObject var device: FlightModel
    let finish: () -> Void
    let test: () -> Void
    /// Opens the page about OpenRouter, the other account that works.
    let router: () -> Void
    let providers: () -> Void
    /// Shows how to connect the AI on the owner's computer.
    let computer: () -> Void
    @Environment(\.accessibilityReduceMotion) private var reduced
    @Environment(\.dynamicTypeSize) private var type
    @Environment(\.scenePhase) private var scene
    @State private var showingDetails = false
    @State private var recheck = false
    private var busy: Bool { device.pairing || device.busy || model.phase != .idle || model.signingIn }
    private var repair: Bool { model.needsPairing || device.repairSuggested }
    /// The latest failure from pairing, the tap test or the connection check.
    private var fault: FlightFault? { busy ? nil : device.fault ?? model.fault }
    private var report: String { device.fault != nil ? device.report : model.report }
    private var error: Bool { fault != nil }
    private var offer: Bool { model.supportStep == .offer && !busy && !error }
    private var verified: Bool { !repair && model.readyForLogin && !busy && !error }
    private var complete: Bool { verified && model.signedIn }
    private var step: Int { !device.paired || device.pairing || repair ? 1 : (verified ? 3 : 2) }
    private var title: String {
        if device.pairing || device.busy { return device.title }
        if let fault { return fault.title.here }
        if repair && !busy { return "Jumeler à nouveau cet \(DeviceForm.name)" }
        if model.signingIn { return "Terminez la connexion" }
        if let t = model.supportStep.title { return t }
        if model.phase == .stopping { return model.status.isEmpty ? "Finalisation" : "Vérification des commandes" }
        if model.phase != .idle { return "Vérification des commandes" }
        if !device.paired { return device.title.isEmpty ? "Votre \(DeviceForm.name) à la voix" : device.title }
        if verified { return "Commandes vérifiées" }
        return "Vérifier cet \(DeviceForm.name)"
    }
    private var subtitle: String {
        if device.pairing || device.busy { return device.info }
        if let fault { return fault.message.here }
        if repair && !busy {
            return
                "\(DeviceForm.os) a refusé le jumelage enregistré. Votre IA reste connectée."
        }
        if model.signingIn { return "Revenez ici après validation dans Safari." }
        if offer { return "Un petit téléchargement permet à \(helper) de toucher l’écran, de saisir du texte et de changer d’app." }
        if busy { return model.status.isEmpty ? "Gardez Kestrel ouvert." : model.status }
        if !device.paired {
            return device.info.isEmpty
                ? "Connectez-vous au Wi-Fi pour commencer le jumelage."
                : device.info
        }
        if complete {
            return ""
        }
        if verified {
            return model.brain == .plan ? "Connectez un abonnement IA existant." : model.brain.routed ? "Connectez OpenRouter pour utiliser vos propres modèles." : "Connectez ChatGPT pour utiliser Skydive."
        }
        return "Vérifiez que \(helper) peut contrôler l’appareil."
    }
    private var helper: String { model.brain == .skydive ? "Skydive" : "Kestrel" }
    private var note: String {
        if busy { return "" }
        if fault != nil { return "" }
        if repair { return "Autorisez Kestrel dans Réglages → Confidentialité et sécurité → Mode développeur." }
        let files = "La configuration peut télécharger 20,5 Mo et transmettre des informations sur l’appareil à Apple."
        if !device.paired { return "Le jumelage reste sur cet \(DeviceForm.name). " + files }
        if offer { return "20,5 Mo depuis GitHub ou jsDelivr. Apple reçoit les informations de l’appareil pour autoriser l’installation." }
        if verified && !model.signedIn {
            return model.brain == .skydive ? "Application indépendante. Codex peut apparaître lors de la connexion." : model.brain == .plan ? "Kestrel peut utiliser Claude Code, Codex ou Antigravity si vous êtes déjà connecté sur votre Mac ou PC. Application indépendante." : "Application indépendante."
        }
        if complete { return "Pendant un appel, votre IA voit tout l’écran, notifications comprises. Kestrel peut envoyer des messages, effectuer des achats et supprimer des données sans nouvelle confirmation. Surveillez ses actions.\n\n\(DeviceForm.os) vous demande de partager votre écran à chaque démarrage. Activez le micro et choisissez « Partager tout l’écran »." }
        return "Utilise un VPN local qui peut déconnecter le vôtre. " + files
    }
    private var mood: BirdMood { busy ? .working : complete ? .done : .low }
    var body: some View {
        SkyScreen(mood: mood, steps: step, paused: showingDetails || scene != .active, reading: true, under: false) {
            if !complete, !error {
                Text("Étape \(step) sur 3").font(.subheadline.weight(.medium)).opacity(0.85).accessibilityLabel("Configuration, étape \(step) sur 3")
            }
            BigWords(title, size: 36).accessibilityAddTraits(.isHeader)
            if model.supportStep.progress == nil, !subtitle.isEmpty {
                Text(subtitle).font(.body).lineSpacing(2).fixedSize(horizontal: false, vertical: true)
            }
            if let progress = model.supportStep.progress {
                let value = model.checked ? 1 : progress
                ProgressView(value: value).tint(FlightPalette.paper)
                    .accessibilityLabel("Progression de la configuration")
                    .accessibilityIdentifier("flight.preparation.progress")
                    .frame(maxWidth: 230)
                    .animation(reduced ? nil : .easeOut(duration: 0.23), value: value)
            } else if let fault {
                FaultSteps(fault: fault)
            } else if device.pairing {
                Text("Si \(DeviceForm.os) demande un redémarrage, confirmez le mode développeur après déverrouillage et recommencez le jumelage.").font(.subheadline)
            }
            if !note.isEmpty {
                Text(note).font(.footnote).opacity(0.85).lineSpacing(2).fixedSize(horizontal: false, vertical: true)
            }
        } floor: {
            Group {
                if let fault {
                    HStack(spacing: 28) {
                        FaultDetailsButton(fault: fault, report: report)
                        if fault == .borrowedVPN {
                            Button("Vérifier à nouveau", action: check).accessibilityIdentifier("flight.recheck")
                        } else if fault.fix == .appSettings {
                            Button("Réessayer") { device.paired ? check() : device.pair() }
                                .accessibilityIdentifier("flight.recheck")
                        } else if device.paired && fault.fix != .retry && fault.fix != .prepare {
                            Button("Vérifier à nouveau", action: check)
                                .accessibilityIdentifier("flight.recheck")
                        }
                    }
                } else if repair && !busy {
                    Button("Vérifier à nouveau", action: check)
                        .accessibilityIdentifier("flight.recheck")
                } else if complete {
                    Button("Tester un appui", action: test).accessibilityIdentifier("flight.guide.tap")
                } else if offer {
                    Button("Détails de la configuration") { showingDetails = true }
                        .accessibilityIdentifier("flight.details")
                }
            }.buttonStyle(FlightTextButton())
            mainButton
        }
        .animation(reduced ? nil : .easeInOut(duration: 0.36), value: step)
        .sheet(
            isPresented: $showingDetails,
            onDismiss: {
                defer { recheck = false }
                if recheck && offer && scene == .active { model.checkConnection() }
            }
        ) {
            FlightPage(title: "Détails de la configuration", id: "flight.details.done", close: { showingDetails = false }) {
                FlightSection {
                    info("À quoi sert ce téléchargement ?",
                        "L’image disque de développement Apple fournit les commandes nécessaires à Kestrel. Utilisez-la uniquement si vous êtes autorisé à utiliser les outils de développement Apple.")
                    info("Origine des fichiers",
                        "Kestrel télécharge 20,5 Mo en Wi-Fi depuis le miroir DeveloperDiskImage de doronz88 sur GitHub ou sa copie sur jsDelivr. Chaque fichier est vérifié par rapport à Xcode 27C47. Le téléchargement précède le démarrage du VPN local. Votre VPN reste donc actif jusque-là.")
                    info("Données reçues par Apple",
                        "Pour la signature, Kestrel transmet directement les identifiants de l’appareil à Apple. L’écran et le micro restent privés pendant la configuration.")
                }
                Button("Vérifier à nouveau") {
                    recheck = true
                    showingDetails = false
                }
                .buttonStyle(FlightButton(.quiet)).accessibilityIdentifier("flight.recheck")
            }
            .presentationDetents(type.isAccessibilitySize ? [.large] : [.fraction(0.62), .large])
        }
    }

    private func info(_ title: LocalizedStringKey, _ copy: LocalizedStringKey) -> some View { FlightRow(title: title, note: copy) }
    @ViewBuilder private var mainButton: some View {
        if busy {
            if model.supportStep == .installing || model.phase == .stopping {
                Color.clear.frame(height: 60).accessibilityHidden(true)
            } else {
                button("Annuler", "stop", secondary: true) {
                    if device.pairing || device.busy {
                        device.stop()
                    } else if model.signingIn {
                        model.cancelSignIn()
                    } else {
                        model.stop()
                    }
                }
            }
        } else if fault == .borrowedVPN {
            // Whichever comes next is the big one.
            if LoopbackApp.installed {
                button("Ajouter le profil Kestrel", "loopback.profile") { UIApplication.shared.open(LoopbackApp.profile) }
                other("Obtenir Clash Mi", "flight.loopback.store") { UIApplication.shared.open(LoopbackApp.store) }
            } else {
                button("Obtenir Clash Mi", "loopback.store") { UIApplication.shared.open(LoopbackApp.store) }
            }
        } else if let fault, fault.fix != .none {
            switch fault.fix {
            case .pair: button("Répéter le jumelage", "repair", action: device.pair)
            case .appSettings: button("Ouvrir les réglages", "settings.open", action: AppSettings.open)
            case .signIn: accounts
            case .prepare where model.supportStep == .offer:
                button("Réessayer", "prepare", action: model.prepareControls)
            default:
                if device.paired { button("Réessayer", "verify", action: check) }
                else { button("Jumeler cet \(DeviceForm.name)", "pair", action: device.pair) }
            }
        } else if repair {
            button("Répéter le jumelage", "repair", action: device.pair)
        } else if !device.paired {
            button("Jumeler cet \(DeviceForm.name)", "pair", action: device.pair)
        } else if offer {
            button("Télécharger et installer", "prepare", action: model.prepareControls)
        } else if !verified {
            button("Vérifier la connexion", "verify", action: check)
        } else if !model.signedIn {
            accounts
        } else {
            button("Terminer la configuration", "finish", action: finish)
        }
    }
    /// Either account is enough.
    @ViewBuilder private var accounts: some View {
        if model.brain == .plan {
            button("Utiliser l’IA de mon ordinateur", "connect", action: computer)
            other("Utiliser une autre IA", action: providers)
        } else if model.brain.routed {
            button("Connecter OpenRouter", "connect", action: router)
            other("Utiliser ChatGPT") { model.signIn(.skydive) }
        } else {
            button("Connecter ChatGPT", "connect") { model.signIn() }
            other("Utiliser OpenRouter", action: router)
        }
    }
    private func other(_ label: LocalizedStringKey, _ id: String = "flight.connect.other", action: @escaping () -> Void) -> some View {
        Button(label, action: action).font(.subheadline.weight(.medium)).foregroundStyle(.white)
            .buttonStyle(.plain).frame(minHeight: 44).contentShape(Rectangle())
            .accessibilityIdentifier(id)
    }
    private func check() {
        device.repairSuggested = false
        device.dismissFault()
        model.checkConnection()
    }
    private func button(_ label: String, _ id: String, secondary: Bool = false, action: @escaping () -> Void)
        -> some View
    {
        Button(action: action) {
            Text(label)
        }.buttonStyle(FlightButton(secondary ? .quiet : .primary))
            .accessibilityIdentifier("flight." + id)
    }
}
