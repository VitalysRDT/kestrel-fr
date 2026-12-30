import AppKit
import CoreImage.CIFilterBuiltins
import SwiftUI

/// Getting Kestrel onto an iPhone or iPad, connecting it to this Mac, and taking it off again.
struct DevicesCard: View {
    let brain: MacBrain
    @State private var on: Bool
    @State private var devices = [MacBrain.Device]()
    @State private var link: String?
    @State private var working = false
    @State private var trouble = ""
    @State private var copied: String?
    @State private var away = MacBrain.Away()
    @Environment(\.openURL) private var open

    init(brain: MacBrain, link: String? = nil) {
        self.brain = brain
        _on = State(initialValue: brain.phonesEnabled)
        _link = State(initialValue: link)
    }

    /// What an agent on this Mac is told. The steps are in the guide, so they can change without a new Kestrel.
    static let agentPrompt = "Installe Kestrel FR sur mon iPhone ou mon iPad depuis ce Mac. Suis le guide https://github.com/VitalysRDT/kestrel-fr/blob/main/Docs/Installation.md en utilisant uniquement la version française. Réalise les étapes possibles et indique-moi quand intervenir. Ne me demande jamais mon mot de passe Apple."

    var body: some View {
        row("Utiliser l’IA de ce Mac sur vos appareils", on ? "Gardez Kestrel ouvert et ce Mac en éveil." : "Les tâches utilisent l’IA connectée sur ce Mac.") {
            Toggle("iPhone et iPad", isOn: Binding(get: { on }, set: { next in
                run { try await brain.setPhones(next); link = nil }
            }))
            .labelsHidden().toggleStyle(.switch).tint(MacFlightPalette.good).accessibilityIdentifier("devices.enabled")
        }
        .disabled(working)
        if on {
            line
            row("1. Installer Kestrel", "Collez ce texte dans Claude Code ou Codex sur ce Mac. L’assistant installe l’app et vous indique où appuyer.") {
                copy("Copier la consigne", Self.agentPrompt)
            }
            line
            row("2. Associer l’appareil", link == nil ? "Affiche un code à usage unique à scanner avec votre appareil." : "Scannez ce code et ouvrez le lien dans Kestrel. Le code est à usage unique et expire après quelques minutes.") {
                HStack(spacing: 8) {
                    Button(link == nil ? "Afficher le code" : "Masquer le code") {
                        if link != nil { link = nil } else { run { link = try await brain.pairingLink() } }
                    }
                    .buttonStyle(MacQuietButtonStyle()).accessibilityIdentifier("devices.code")
                    if let link { copy("Copier le lien", link) }
                }
            }
            .disabled(working)
            if let link, let picture = Self.code(link) {
                Image(nsImage: picture).interpolation(.none).resizable().frame(width: 220, height: 220).padding(12)
                    .background(.white, in: RoundedRectangle(cornerRadius: 10, style: .continuous))
                    .frame(maxWidth: .infinity).padding(.top, 12).accessibilityLabel("Code de jumelage")
            }
            line
            row("3. Utiliser Kestrel à distance", Self.words(away)) {
                HStack(spacing: 8) {
                    if let page = away.url.flatMap(URL.init(string:)) {
                        Button(away.state == "allow" ? "Autoriser" : "Se connecter") { open(page) }
                            .buttonStyle(MacQuietButtonStyle()).accessibilityIdentifier("devices.away.open")
                    }
                    Toggle("Accès à distance", isOn: Binding(get: { away.on }, set: { next in run { away = try await brain.away(next) } }))
                        .labelsHidden().toggleStyle(.switch).tint(MacFlightPalette.good).disabled(away.fixed == true).accessibilityIdentifier("devices.away")
                }
            }
            .disabled(working)
            // It changes while the owner signs in, in the browser.
            .task {
                while !Task.isCancelled {
                    if !working, let now = try? await brain.away(), !working { away = now }
                    try? await Task.sleep(for: .seconds(2))
                }
            }
            ForEach(devices) { one in
                line
                row(one.name, "Peut utiliser l’IA de ce Mac.") {
                    Button("Retirer") { run { devices = try await brain.remove(one) } }
                        .buttonStyle(MacQuietButtonStyle()).accessibilityLabel("Retirer \(one.name)")
                }
            }
        }
        if !trouble.isEmpty {
            Text(trouble).font(.system(size: 12)).foregroundStyle(MacFlightPalette.danger).padding(.top, 8).accessibilityIdentifier("devices.trouble")
        }
        // The list changes when a device hands in the code, which also spends it.
        Color.clear.frame(height: 0).task(id: "\(on) \(link ?? "")") {
            guard on else { return }
            let since = ContinuousClock.now
            var before = try? await brain.devices()
            devices = before ?? []
            while !Task.isCancelled, link != nil {
                try? await Task.sleep(for: .seconds(2))
                guard !Task.isCancelled else { return }
                if since.duration(to: .now) > .seconds(300) { link = nil; return }
                guard let now = try? await brain.devices() else { continue }
                if let before, now != before { devices = now; link = nil; return }
                before = now
                devices = now
            }
        }
    }

    private func run(_ work: @escaping @MainActor () async throws -> Void) {
        working = true
        trouble = ""
        Task {
            do { try await work() } catch {
                trouble = (error as? ProviderFault)?.code == "mac-network" ? "Connectez ce Mac au Wi-Fi ou à Ethernet, puis affichez à nouveau le code."
                    : error is MacBrainFault ? brain.explain(error)
                    : "Opération impossible. Si une ancienne version du pont Kestrel fonctionne sur ce Mac, quittez-la et réessayez."
            }
            on = brain.phonesEnabled
            working = false
        }
    }

    static func words(_ away: MacBrain.Away) -> String {
        switch away.state {
        case "starting": "Démarrage…"
        case "signin": "Connectez-vous à Tailscale ou créez un compte gratuit, puis revenez ici."
        case "allow": "Autorisez Funnel sur la page suivante pour attribuer une adresse à ce Mac."
        case "approve": "L’administrateur du réseau Tailscale doit autoriser ce Mac."
        case "on": "Accès activé. Ouvrez une fois Kestrel sur l’iPhone ou l’iPad depuis ce Wi-Fi. Vous pourrez ensuite changer de réseau."
        case "failed": "Tailscale est injoignable. Nouvelle tentative…"
        case "missing": "Un composant de Kestrel manque. Téléchargez à nouveau l’app."
        default: "Facultatif. Un compte Tailscale gratuit permet d’attribuer une adresse Internet à ce Mac. Seuls les appareils associés obtiennent une réponse."
        }
    }

    /// Medium correction, so a finger on the screen or a reflection doesn't spoil it.
    static func code(_ link: String) -> NSImage? {
        let filter = CIFilter.qrCodeGenerator()
        filter.message = Data(link.utf8)
        filter.correctionLevel = "M"
        guard let image = filter.outputImage, let drawn = CIContext().createCGImage(image, from: image.extent) else { return nil }
        return NSImage(cgImage: drawn, size: image.extent.size)
    }

    private var line: some View {
        Rectangle().fill(MacFlightPalette.ink.opacity(0.10)).frame(height: 1).padding(.vertical, 10)
    }
    private func copy(_ title: String, _ text: String) -> some View {
        Button(copied == title ? "Copié" : title) {
            NSPasteboard.general.clearContents()
            if NSPasteboard.general.setString(text, forType: .string) { copied = title }
        }
        .buttonStyle(MacQuietButtonStyle())
    }
    private func row(_ title: String, _ note: String, @ViewBuilder side: () -> some View) -> some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.system(size: 13.5, weight: .semibold)).foregroundStyle(MacFlightPalette.ink)
                Text(note).font(.system(size: 12)).foregroundStyle(MacFlightPalette.detail).fixedSize(horizontal: false, vertical: true)
            }
            Spacer()
            side()
        }
    }
}
