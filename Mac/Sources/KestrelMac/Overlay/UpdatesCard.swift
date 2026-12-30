import SwiftUI

/// A title, a line about it, and what can be done.
struct SettingRow<Side: View>: View {
    let title: String, note: String
    @ViewBuilder var side: Side
    var body: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 13.5, weight: .semibold))
                    .foregroundStyle(MacFlightPalette.ink)
                Text(note)
                    .font(.system(size: 12))
                    .monospacedDigit()
                    .foregroundStyle(MacFlightPalette.detail)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer()
            side
        }
    }
}

struct UpdatesCard: View {
    @Bindable private var updates = Updates.shared

    private var version: String {
        "Kestrel \(Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "") (\(NewRelease.own))"
    }
    private var note: String {
        guard updates.possible else { return "Cette édition se met à jour manuellement depuis les releases GitHub de Kestrel FR." }
        return switch updates.state {
        case .resting: "Installé sur ce Mac."
        case .checking: "Recherche d’une mise à jour…"
        case .newest: "Vous avez la dernière version."
        case .offered(let new): "Kestrel \(new.version) est disponible."
        case .getting(let version, let share): "Téléchargement de Kestrel \(version)… \(Int(share * 100)) %"
        case .ready(let version): updates.automatic ? "Kestrel \(version) démarrera dès que vous aurez terminé." : "Kestrel \(version) est prêt."
        case .stuck(let why): why
        }
    }

    var body: some View {
        SettingRow(title: version, note: note) {
            switch updates.state {
            case _ where !updates.possible: EmptyView()
            case .checking, .getting: ProgressView().controlSize(.small)
            case .ready: Button("Redémarrer pour mettre à jour") { updates.restart(asked: true) }.buttonStyle(MacQuietButtonStyle())
            case .offered(let new): Button("Mettre à jour") { Task { await updates.take(new) } }.buttonStyle(MacQuietButtonStyle())
            case .stuck: HStack(spacing: 8) {
                Link("Télécharger", destination: NewRelease.page).font(.system(size: 12))
                Button("Réessayer") { Task { await updates.check() } }.buttonStyle(MacQuietButtonStyle())
            }
            case .resting, .newest: Button("Vérifier") { Task { await updates.check() } }.buttonStyle(MacQuietButtonStyle())
            }
        }
        if updates.possible {
            Rectangle()
                .fill(MacFlightPalette.ink.opacity(0.10))
                .frame(height: 1)
                .padding(.vertical, 10)
            SettingRow(title: "Mises à jour automatiques", note: "Télécharge les versions depuis GitHub et relance Kestrel en dehors des appels.") {
                Toggle("Mises à jour automatiques", isOn: $updates.automatic)
                    .labelsHidden()
                    .toggleStyle(.switch)
                    .tint(MacFlightPalette.good)
            }
        }
    }
}

struct ContactNamesRow: View {
    @AppStorage(PeopleNames.key) private var on = false
    @State private var refused = false
    var body: some View {
        SettingRow(title: "Utiliser les noms des contacts", note: refused
            ? "Autorisez Kestrel dans Réglages Système → Confidentialité et sécurité → Contacts."
            : "Aide Kestrel à orthographier les noms. Vos contacts restent sur ce Mac.") {
            Toggle("Utiliser les noms des contacts", isOn: Binding(get: { on }, set: { want in
                refused = false
                guard want else { on = false; return }
                Task { on = await PeopleNames.allow(); refused = !on }
            }))
            .labelsHidden()
            .toggleStyle(.switch)
            .tint(MacFlightPalette.good)
        }
    }
}
