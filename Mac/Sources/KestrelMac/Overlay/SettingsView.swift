// Kestrel FR · français de France.
import AppKit
import Carbon
import ServiceManagement
import SwiftUI

/// Settings window: global shortcut recorder, AI model + effort, spoken replies, open at login.
struct SettingsView: View {
    let hotKeyManager: HotKeyManager
    let fetchModels: @Sendable () async -> [ModelChoice]
    let desk: AccountDesk
    let memoryHost: MacBrain?
    let onShortcutChanged: (HotKeySpec) -> Void
    let onOpenPermissions: () -> Void

    @AppStorage("model") private var selectedModel = ""
    @AppStorage("effort") private var selectedEffort = MacBrain.defaultEffort
    @AppStorage("speak") private var speakReplies = true

    @Bindable private var voices = VoiceStore.shared
    @State private var shortcut: HotKeySpec
    @State private var shortcutNotice = ""
    @State private var models: [ModelChoice] = []
    @State private var loadingModels = false
    @State private var accounts: MacAccounts
    @State private var switching: Task<Void, Never>?
    @State private var openAtLogin = false
    @State private var loginNotice = ""
    @State private var memoryEnabled: Bool
    @State private var updatingMemory = false
    @State private var memoryNotice = ""

    init(
        hotKeyManager: HotKeyManager,
        fetchModels: @escaping @Sendable () async -> [ModelChoice],
        desk: AccountDesk,
        memoryHost: MacBrain?,
        onShortcutChanged: @escaping (HotKeySpec) -> Void,
        onOpenPermissions: @escaping () -> Void
    ) {
        self.hotKeyManager = hotKeyManager
        self.fetchModels = fetchModels
        self.desk = desk
        self.memoryHost = memoryHost
        _memoryEnabled = State(initialValue: memoryHost?.sharedMemoryEnabled == true)
        _accounts = State(initialValue: desk.saved())
        self.onShortcutChanged = onShortcutChanged
        self.onOpenPermissions = onOpenPermissions
        _shortcut = State(initialValue: hotKeyManager.current)
    }

    private var currentChoice: ModelChoice? {
        models.first(where: { $0.id == selectedModel }) ?? models.first
    }

    var body: some View {
        // More than fits on a small screen once a code is shown.
        ScrollView {
        VStack(alignment: .leading, spacing: 18) {
                Text("Réglages")
                    .font(MacFlightFont.serif(28))
                    .foregroundStyle(MacFlightPalette.ink)

                settingsCard(title: "Raccourci") {
                    HStack(spacing: 12) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Démarrer ou terminer un appel")
                                .font(.system(size: 13.5, weight: .semibold))
                                .foregroundStyle(MacFlightPalette.ink)
                            Text("Appuyez une fois pour commencer, puis à nouveau pour terminer.")
                                .font(.system(size: 12))
                                .foregroundStyle(MacFlightPalette.detail)
                        }
                        Spacer()
                        HotKeyRecorderButton(
                            spec: shortcut,
                            onRecordingChange: { isRecording in
                                if isRecording { hotKeyManager.beginRecording() } else { hotKeyManager.endRecording() }
                            },
                            onCapture: { candidate in
                                switch hotKeyManager.update(to: candidate) {
                                case .applied(let saved):
                                    shortcut = saved
                                    shortcutNotice = ""
                                    onShortcutChanged(saved)
                                case .refused(let reason):
                                    shortcut = hotKeyManager.current
                                    shortcutNotice = reason
                                }
                            }
                        )
                        if shortcut != .default {
                            Button("Réinitialiser") {
                                if case .applied(let saved) = hotKeyManager.update(to: .default) {
                                    shortcut = saved
                                    shortcutNotice = ""
                                    onShortcutChanged(saved)
                                }
                            }
                            .buttonStyle(MacQuietButtonStyle())
                        }
                    }
                    if !shortcutNotice.isEmpty {
                        Text(shortcutNotice)
                            .font(.system(size: 12))
                            .foregroundStyle(MacFlightPalette.danger)
                            .padding(.top, 6)
                    }
                }

                settingsCard(title: "Comptes IA") {
                    SignInRows(desk: desk, manages: true) { list in
                        let before = accounts
                        accounts = AccountDesk.signed(accounts, list)
                        desk.keep(accounts)
                        guard accounts != before || models.isEmpty else { return }
                        switching?.cancel()
                        switching = Task { await desk.settle(list); await reloadModels() }
                    }
                }

                settingsCard(title: "Modèle d’IA") {
                    HStack(spacing: 12) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Modèle")
                                .font(.system(size: 13.5, weight: .semibold))
                                .foregroundStyle(MacFlightPalette.ink)
                            Text(models.isEmpty ? (loadingModels ? "Chargement des modèles…" : "Connectez d’abord un service ci-dessus.") : "Planifie les actions sur ce Mac.")
                                .font(.system(size: 12))
                                .foregroundStyle(MacFlightPalette.detail)
                        }
                        Spacer()
                        if !models.isEmpty {
                            Picker("Modèle", selection: $selectedModel) {
                                ForEach(models) { choice in
                                    let showsMaker = !choice.maker.isEmpty && !choice.name.localizedCaseInsensitiveContains(choice.maker)
                                    Text(showsMaker ? "\(choice.name) · \(choice.maker)" : choice.name)
                                        .tag(choice.id)
                                }
                            }
                            .labelsHidden()
                            .frame(maxWidth: 230, alignment: .trailing)
                        } else {
                            Button(loadingModels ? "Chargement…" : "Actualiser") {
                                Task { await reloadModels() }
                            }
                            .buttonStyle(MacQuietButtonStyle())
                            .disabled(loadingModels)
                        }
                    }

                    ForEach(AccountDesk.offered(accounts), id: \.self) { maker in accountRow(maker) }

                    if let choice = currentChoice, !choice.efforts.isEmpty {
                        Rectangle()
                            .fill(MacFlightPalette.ink.opacity(0.10))
                            .frame(height: 1)
                            .padding(.vertical, 10)
                        HStack(spacing: 12) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Effort de réflexion")
                                    .font(.system(size: 13.5, weight: .semibold))
                                    .foregroundStyle(MacFlightPalette.ink)
                                Text("Un effort réduit accélère les tâches simples.")
                                    .font(.system(size: 12))
                                    .foregroundStyle(MacFlightPalette.detail)
                            }
                            Spacer()
                            Picker("Effort de réflexion", selection: $selectedEffort) {
                                Text(ModelChoice.level(nil)).tag("")
                                ForEach(choice.efforts, id: \.self) { level in
                                    Text(ModelChoice.level(level)).tag(level)
                                }
                            }
                            .labelsHidden()
                            .frame(maxWidth: 160, alignment: .trailing)
                        }
                    }
                }

                if let memoryHost {
                    settingsCard(title: "iPhone et iPad") { DevicesCard(brain: memoryHost) }
                    settingsCard(title: "Mémoire partagée") {
                        HStack(spacing: 12) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Mémoire partagée")
                                    .font(.system(size: 13.5, weight: .semibold))
                                    .foregroundStyle(MacFlightPalette.ink)
                                Text("Les informations confiées à Kestrel sont transmises à votre IA avec chaque demande. Vos iPhone et iPad partagent aussi leurs apprentissages avec ce Mac.")
                                    .font(.system(size: 12))
                                    .foregroundStyle(MacFlightPalette.detail)
                                    .fixedSize(horizontal: false, vertical: true)
                            }
                            Spacer()
                            Toggle("Mémoire partagée", isOn: Binding(get: { memoryEnabled }, set: { enable in
                                changeMemory(memoryHost) { try await memoryHost.setSharedMemory(enable) }
                            }))
                            .labelsHidden()
                            .toggleStyle(.switch)
                            .tint(MacFlightPalette.good)
                            .accessibilityIdentifier("memory.enabled")
                        }
                        if !memoryNotice.isEmpty {
                            Text(memoryNotice)
                                .font(.system(size: 12))
                                .foregroundStyle(MacFlightPalette.detail)
                                .padding(.top, 8)
                                .accessibilityIdentifier("memory.status")
                        }
                    }
                    .disabled(updatingMemory)
                }

                settingsCard(title: "Voix et démarrage") {
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Lire les réponses")
                                .font(.system(size: 13.5, weight: .semibold))
                                .foregroundStyle(MacFlightPalette.ink)
                            Text("Réponses en français avec la voix locale Siwis.")
                                .font(.system(size: 12))
                                .foregroundStyle(MacFlightPalette.detail)
                        }
                        Spacer()
                        Toggle("Lire les réponses", isOn: $speakReplies)
                            .labelsHidden()
                            .toggleStyle(.switch)
                            .tint(MacFlightPalette.good)
                    }

                    if speakReplies {
                        Rectangle()
                            .fill(MacFlightPalette.ink.opacity(0.10))
                            .frame(height: 1)
                            .padding(.vertical, 10)
                        HStack(spacing: 12) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Voix française")
                                    .font(.system(size: 13.5, weight: .semibold))
                                    .foregroundStyle(MacFlightPalette.ink)
                                Text(voices.note)
                                    .font(.system(size: 12))
                                    .monospacedDigit()
                                    .foregroundStyle(MacFlightPalette.detail)
                            }
                            Spacer()
                            switch voices.state {
                            case .ready:
                                Picker("Voix française", selection: $voices.speaker) {
                                    ForEach(VoiceStore.speakers) { one in
                                        Text("\(one.name) · \(one.about)").tag(one.id)
                                    }
                                }
                                .labelsHidden()
                                .frame(maxWidth: 230, alignment: .trailing)
                            case .failed:
                                Button("Réessayer") { voices.get() }
                                    .buttonStyle(MacQuietButtonStyle())
                            case .none, .loading:
                                EmptyView()
                            }
                        }
                        .task { voices.get() }
                    }

                    Rectangle()
                        .fill(MacFlightPalette.ink.opacity(0.10))
                        .frame(height: 1)
                        .padding(.vertical, 10)

                    ContactNamesRow()

                    Rectangle()
                        .fill(MacFlightPalette.ink.opacity(0.10))
                        .frame(height: 1)
                        .padding(.vertical, 10)

                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text("Ouvrir à la connexion")
                                .font(.system(size: 13.5, weight: .semibold))
                                .foregroundStyle(MacFlightPalette.ink)
                            Text(loginNotice.isEmpty ? "Garder Kestrel dans la barre des menus." : loginNotice)
                                .font(.system(size: 12))
                                .foregroundStyle(MacFlightPalette.detail)
                        }
                        Spacer()
                        Toggle("Ouvrir à la connexion", isOn: Binding(
                            get: { openAtLogin },
                            set: { setOpenAtLogin($0) }
                        ))
                        .labelsHidden()
                        .toggleStyle(.switch)
                        .tint(MacFlightPalette.good)
                    }
                }

                settingsCard(title: "Mises à jour") { UpdatesCard() }

                HStack {
                    Button("Vérifier les autorisations…", action: onOpenPermissions)
                        .buttonStyle(MacQuietButtonStyle())
                    Spacer()
                    Text("Photo : American Kestrel, CC BY 2.0")
                        .font(.system(size: 11))
                        .foregroundStyle(MacFlightPalette.detail)
                }
            }
            .padding(24)
        }
        .frame(width: 500)
        .frame(minHeight: 420, idealHeight: 760, maxHeight: .infinity)
        .background(MacFlightPalette.paper)
        .task {
            syncLoginStatus()
            await reloadModels()
        }
        .onChange(of: selectedModel) { _, _ in
            if let choice = currentChoice, !selectedEffort.isEmpty, !choice.efforts.contains(selectedEffort) {
                selectedEffort = ""
            }
        }
    }

    private func changeMemory(_ brain: MacBrain, work: @escaping @MainActor () async throws -> Void) {
        updatingMemory = true
        memoryNotice = ""
        Task {
            do { try await work() }
            catch {
                memoryNotice = error is MacBrainFault ? brain.explain(error)
                    : "Impossible d’activer la mémoire partagée. Si une ancienne version du pont fonctionne, mettez-la à jour ou quittez-la, puis réessayez."
            }
            memoryEnabled = brain.sharedMemoryEnabled
            updatingMemory = false
        }
    }

    private func settingsCard<Content: View>(title: String, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(title)
                .font(MacFlightFont.serif(18))
                .foregroundStyle(MacFlightPalette.ink)
            VStack(alignment: .leading, spacing: 0) {
                content()
            }
            .padding(14)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(Color.white.opacity(0.62), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .strokeBorder(MacFlightPalette.ink.opacity(0.10), lineWidth: 1)
            }
        }
    }

    private func accountRow(_ maker: String) -> some View {
        let all = accounts.of(maker), one = accounts.use(maker)?.one
        let service = all.first?.service ?? maker
        return VStack(spacing: 0) {
            Rectangle()
                .fill(MacFlightPalette.ink.opacity(0.10))
                .frame(height: 1)
                .padding(.vertical, 10)
            HStack(spacing: 12) {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Compte \(service)")
                        .font(.system(size: 13.5, weight: .semibold))
                        .foregroundStyle(MacFlightPalette.ink)
                    Text(one.map { $0.email.isEmpty ? "Utilisé pour les modèles \(service)." : $0.email } ?? "Le compte choisi est déconnecté.")
                        .font(.system(size: 12))
                        .foregroundStyle(one == nil ? MacFlightPalette.danger : MacFlightPalette.detail)
                        .lineLimit(1)
                        .truncationMode(.middle)
                }
                Spacer()
                Picker("Compte \(service)", selection: Binding(get: { one?.account ?? "" }, set: { use($0, for: maker) })) {
                    if one == nil { Text("Choisir un compte").tag("") }
                    ForEach(all) { Text([$0.name, $0.plan].filter { !$0.isEmpty }.joined(separator: " · ")).tag($0.account) }
                }
                .labelsHidden()
                .frame(maxWidth: 230, alignment: .trailing)
            }
        }
    }

    private func use(_ account: String, for maker: String) {
        guard !account.isEmpty else { return }
        accounts.chosen[maker] = account
        desk.keep(accounts)
        // Another plan can come with other models.
        switching?.cancel()
        switching = Task {
            await reloadModels()
            guard !Task.isCancelled else { return }
            selectedModel = AccountDesk.model(selectedModel, for: maker, in: models)
        }
    }

    private func reloadModels() async {
        loadingModels = true
        let list = await fetchModels()
        guard !Task.isCancelled else { return }
        models = list
        loadingModels = false
        if selectedModel.isEmpty, let first = list.first {
            selectedModel = first.id
        }
    }

    private func syncLoginStatus() {
        switch SMAppService.mainApp.status {
        case .enabled:
            openAtLogin = true
            loginNotice = ""
        case .requiresApproval:
            openAtLogin = true
            loginNotice = "Autorisez Kestrel dans Réglages Système → Ouverture et extensions."
        case .notRegistered, .notFound:
            openAtLogin = false
            loginNotice = ""
        @unknown default:
            openAtLogin = false
            loginNotice = ""
        }
    }

    private func setOpenAtLogin(_ enable: Bool) {
        do {
            if enable {
                try SMAppService.mainApp.register()
            } else {
                try SMAppService.mainApp.unregister()
            }
            syncLoginStatus()
        } catch {
            openAtLogin = SMAppService.mainApp.status == .enabled
            loginNotice = "Placez Kestrel dans Applications pour l’ouvrir à la connexion."
        }
    }
}

/// Interactive shortcut recorder that listens for a single key combination and cancels on Esc.
private struct HotKeyRecorderButton: View {
    let spec: HotKeySpec
    let onRecordingChange: (Bool) -> Void
    let onCapture: (HotKeySpec) -> Void

    @State private var recording = false
    @State private var monitor: Any?

    var body: some View {
        Button {
            if recording { stopRecording() } else { startRecording() }
        } label: {
            Text(recording ? "Appuyez sur les touches…" : spec.displayString)
                .font(MacFlightFont.button(13))
                .monospaced()
                .foregroundStyle(recording ? .white : MacFlightPalette.ink)
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(
                    recording ? MacFlightPalette.action : MacFlightPalette.ink.opacity(0.09),
                    in: RoundedRectangle(cornerRadius: 8, style: .continuous)
                )
        }
        .buttonStyle(.plain)
        .accessibilityLabel(recording ? "Enregistrement du raccourci. Appuyez sur une combinaison de touches ou sur Échap pour annuler." : "Raccourci \(spec.displayString). Appuyez pour le modifier.")
        .onDisappear { stopRecording() }
    }

    private func startRecording() {
        recording = true
        onRecordingChange(true)
        monitor = NSEvent.addLocalMonitorForEvents(matching: .keyDown) { event in
            if event.keyCode == UInt16(kVK_Escape) && event.modifierFlags.intersection([.command, .option, .control, .shift]).isEmpty {
                stopRecording()
                return nil
            }
            let captured = HotKeySpec.from(
                keyCode: event.keyCode,
                modifiers: event.modifierFlags.intersection([.command, .option, .control, .shift])
            )
            stopRecording(restoreShortcut: false)
            onCapture(captured)
            return nil
        }
    }

    private func stopRecording(restoreShortcut: Bool = true) {
        let wasRecording = recording
        recording = false
        if let monitor {
            NSEvent.removeMonitor(monitor)
            self.monitor = nil
        }
        if wasRecording && restoreShortcut {
            onRecordingChange(false)
        }
    }
}

@MainActor
final class SettingsWindowController {
    private var window: NSWindow?

    func show(
        hotKeyManager: HotKeyManager,
        defaults: UserDefaults = .standard,
        fetchModels: @escaping @Sendable () async -> [ModelChoice],
        desk: AccountDesk,
        memoryHost: MacBrain?,
        onShortcutChanged: @escaping (HotKeySpec) -> Void,
        onOpenPermissions: @escaping () -> Void
    ) {
        if let window {
            window.makeKeyAndOrderFront(nil)
            NSApp.activate(ignoringOtherApps: true)
            return
        }
        let view = SettingsView(
            hotKeyManager: hotKeyManager,
            fetchModels: fetchModels,
            desk: desk,
            memoryHost: memoryHost,
            onShortcutChanged: onShortcutChanged,
            onOpenPermissions: onOpenPermissions
        )
        .defaultAppStorage(defaults)
        let host = NSHostingController(rootView: view)
        let win = NSWindow(contentViewController: host)
        win.title = "Réglages de Kestrel"
        win.styleMask = [.titled, .closable, .resizable]
        win.isReleasedWhenClosed = false
        win.titlebarAppearsTransparent = true
        win.backgroundColor = NSColor(srgbRed: 0.969, green: 0.957, blue: 0.918, alpha: 1)
        win.center()
        win.makeKeyAndOrderFront(nil)
        NSApp.activate(ignoringOtherApps: true)
        self.window = win
    }
}
