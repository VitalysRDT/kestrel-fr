import SwiftUI

/// The services Kestrel can plan with, each with its own sign-in. Setup and Settings both show them.
struct SignInRows: View {
    let desk: AccountDesk
    /// Settings also takes accounts off and adds more.
    var manages = false
    var changed: ([MacAccount]) -> Void = { _ in }

    static let services: [(maker: String, name: String, plan: String)] = [
        ("claude", "Claude Code", "Utilisez votre abonnement Claude."),
        ("codex", "Codex", "Utilisez votre abonnement ChatGPT."),
        ("antigravity", "Antigravity", "Utilisez votre compte Google."),
    ]

    @State private var accounts: [MacAccount]
    @State private var now: MacBrain.SignIn?
    @State private var working = false
    @State private var trouble = ""
    @Environment(\.openURL) private var open

    init(desk: AccountDesk, manages: Bool = false, now: MacBrain.SignIn? = nil, changed: @escaping ([MacAccount]) -> Void = { _ in }) {
        self.desk = desk
        self.manages = manages
        self.changed = changed
        _accounts = State(initialValue: desk.saved().known)
        _now = State(initialValue: now)
    }

    /// While a program is fetched or the browser is open.
    private var busy: Bool { now.map { ["installing", "browser"].contains($0.step) } ?? false }

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            ForEach(Array(Self.services.enumerated()), id: \.element.maker) { index, one in
                if index > 0 { line }
                let mine = accounts.filter { $0.maker == one.maker }
                row(one.name, Self.note(one.plan, maker: one.maker, signedIn: mine, now: now, listed: manages), bad: now?.maker == one.maker && ["noinstall", "nosignin"].contains(now?.step)) {
                    side(one.maker, one.name, mine)
                }
                if manages {
                    ForEach(mine) { account in
                        row(account.email.isEmpty ? account.name : account.email, account.plan.isEmpty ? "Connecté" : account.plan, small: true) {
                            Button("Se déconnecter") { run { try await desk.signOut(account); await look() } }
                                .buttonStyle(MacQuietButtonStyle()).accessibilityLabel("Déconnecter \(account.email.isEmpty ? one.name : account.email)")
                        }
                        .padding(.top, 8)
                    }
                }
            }
            if !trouble.isEmpty {
                Text(trouble).font(.system(size: 12)).foregroundStyle(MacFlightPalette.danger).padding(.top, 8).accessibilityIdentifier("signin.trouble")
            }
        }
        .disabled(working)
        .task { await catchUp() }
        // The window stays around when it is closed, and a sign-in can end meanwhile.
        .onReceive(NotificationCenter.default.publisher(for: NSWindow.didBecomeKeyNotification)) { _ in Task { await catchUp() } }
        // It goes on in the browser meanwhile.
        .task(id: busy) {
            while busy, !Task.isCancelled {
                try? await Task.sleep(for: .seconds(1))
                guard !Task.isCancelled else { return }
                let next: MacBrain.SignIn?
                do { next = try await desk.signIn(nil) } catch { continue }
                // Setting this ends the task it is in, so the rest can't be part of it.
                if next?.step == "done" { Task { _ = try? await desk.cancel(); await look() } }
                // Nil when the bridge was started again meanwhile.
                now = next?.step == "done" ? nil : next
            }
        }
    }

    @ViewBuilder private func side(_ maker: String, _ name: String, _ mine: [MacAccount]) -> some View {
        if let now, now.maker == maker, busy {
            HStack(spacing: 8) {
                if let page = now.url.flatMap(URL.init(string:)) {
                    Button("Ouvrir la page") { open(page) }.buttonStyle(MacQuietButtonStyle())
                }
                Button("Annuler") { run { try await desk.cancel(); self.now = nil } }.buttonStyle(MacQuietButtonStyle()).accessibilityLabel("Annuler la connexion à \(name)")
            }
        } else if mine.isEmpty {
            Button("Se connecter") { run { now = try await desk.signIn(maker) } }
                .buttonStyle(MacActionLinkButtonStyle()).disabled(busy).accessibilityLabel("Se connecter à \(name)").accessibilityIdentifier("signin.\(maker)")
        } else if manages {
            Button("Ajouter un compte") { run { now = try await desk.signIn(maker) } }
                .buttonStyle(MacQuietButtonStyle()).disabled(busy).accessibilityLabel("Ajouter un autre compte \(name)")
        } else {
            HStack(spacing: 5) { Image(systemName: "checkmark.circle.fill"); Text("Connecté") }
                .font(.system(size: 12.5, weight: .semibold)).foregroundStyle(MacFlightPalette.good)
        }
    }

    static func note(_ plan: String, maker: String, signedIn: [MacAccount], now: MacBrain.SignIn?, listed: Bool = false) -> String {
        if let now, now.maker == maker {
            switch now.step {
            case "installing": return "Téléchargement auprès de l’éditeur. Cette opération peut prendre une à deux minutes…"
            case "browser": return "Terminez la connexion dans votre navigateur."
            case "noinstall": return "Échec de l’installation. Vérifiez la connexion et réessayez."
            case "nosignin": return "Connexion interrompue. Réessayez."
            default: break
            }
        }
        // Settings lists each account below.
        if listed, signedIn.count == 1 { return "1 compte" }
        return signedIn.first.map { $0.email.isEmpty ? plan : signedIn.count > 1 ? "\(signedIn.count) comptes" : $0.email } ?? plan
    }

    private func catchUp() async {
        if !busy, let live = try? await desk.signIn(nil) {
            if live.step == "done" { _ = try? await desk.cancel() } else { now = live }
        }
        await look()
    }
    private func look() async {
        guard let list = await desk.fetch() else { return }
        accounts = list
        changed(list)
    }
    private func run(_ work: @escaping @MainActor () async throws -> Void) {
        working = true
        trouble = ""
        Task {
            do { try await work() } catch { trouble = "Opération impossible. Si une ancienne version du pont Kestrel fonctionne sur ce Mac, quittez-la et réessayez." }
            working = false
        }
    }
    private var line: some View {
        Rectangle().fill(MacFlightPalette.ink.opacity(0.10)).frame(height: 1).padding(.vertical, 10)
    }
    private func row(_ title: String, _ note: String, small: Bool = false, bad: Bool = false, @ViewBuilder side: () -> some View) -> some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.system(size: small ? 12.5 : 13.5, weight: small ? .regular : .semibold)).foregroundStyle(MacFlightPalette.ink).lineLimit(1).truncationMode(.middle)
                Text(note).font(.system(size: 12)).foregroundStyle(bad ? MacFlightPalette.danger : MacFlightPalette.detail).lineLimit(2).fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 10)
            side()
        }
    }
}
