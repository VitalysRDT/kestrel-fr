import AppIntents
import Observation

/// One press of the Action button, or a word to Siri. A second one ends the call.
/// It starts whichever AI its owner picked. Saved shortcuts keep the type's name.
struct StartSkydive: AppIntent {
    static let title: LocalizedStringResource = "Démarrer un appel"
    static let description = IntentDescription("Démarre un appel depuis l’app actuelle ou termine l’appel en cours.")
    /// Setup and cellular recovery can bring the app to the front.
    static var supportedModes: IntentModes { [.background, .foreground(.dynamic)] }
    static var allowedExecutionTargets: IntentExecutionTargets { .main }
    static let authenticationPolicy: IntentAuthenticationPolicy = .requiresAuthentication

    @MainActor func perform() async throws -> some IntentResult {
        guard try await !ControlHost.toggle() else { return .result() }
        if systemContext.currentMode.canContinueInForeground { try await continueInForeground(alwaysConfirm: false) }
        CallRequest.shared.ask(.start)
        return .result()
    }
}

#if os(iOS)
// The same start as the button in Control Center.
extension StartSkydive: AudioRecordingIntent, AudioPlaybackIntent, LiveActivityIntent {}
#endif

struct DiveShortcuts: AppShortcutsProvider {
    static var appShortcuts: [AppShortcut] {
        AppShortcut(
            intent: StartSkydive(),
            phrases: ["Démarre \(.applicationName)", "Démarre un appel avec \(.applicationName)", "Parler à \(.applicationName)"],
            shortTitle: "Démarrer un appel",
            systemImageName: "mic.fill")
    }
    static let shortcutTileColor: ShortcutTileColor = .navy
}

/// Carries a press to the home screen, which may still be opening.
@MainActor @Observable final class CallRequest {
    enum Action { case toggle, start }
    static let shared = CallRequest()
    private(set) var asked: ContinuousClock.Instant?
    private var action: Action = .toggle
    func ask(_ action: Action = .toggle) {
        self.action = action
        asked = .now
    }
    /// Consume each request once, ignoring stale presses.
    func take() -> Action? {
        defer { asked = nil }
        guard let asked, .now - asked < .seconds(10) else { return nil }
        return action
    }
}
