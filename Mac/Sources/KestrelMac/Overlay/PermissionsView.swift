import AppKit
import ApplicationServices
import AVFoundation
import Speech
import SwiftUI

enum PermissionKind: String, CaseIterable, Identifiable {
    case microphone
    case speech
    case accessibility
    case screenRecording

    var id: String { rawValue }

    var title: String {
        switch self {
        case .microphone: "Microphone"
        case .speech: "Reconnaissance vocale"
        case .accessibility: "Accessibilité"
        case .screenRecording: "Enregistrement de l’écran"
        }
    }

    var note: String {
        switch self {
        case .microphone: "Écouter votre voix pendant un appel."
        case .speech: "Transcrire vos paroles."
        case .accessibility: "Cliquer, saisir du texte et détecter la reprise en main."
        case .screenRecording: "Lire l’écran pour savoir où cliquer."
        }
    }

    var needsRelaunchHint: Bool {
        self == .screenRecording || self == .accessibility
    }

    var settingsURL: URL {
        let pane: String = switch self {
        case .microphone: "Privacy_Microphone"
        case .speech: "Privacy_SpeechRecognition"
        case .accessibility: "Privacy_Accessibility"
        case .screenRecording: "Privacy_ScreenCapture"
        }
        return URL(string: "x-apple.systempreferences:com.apple.preference.security?\(pane)")!
    }
}

enum PermissionStatus: Equatable {
    case granted
    case notAsked
    case denied

    var label: String {
        switch self {
        case .granted: "Autorisé"
        case .notAsked: "Autoriser"
        case .denied: "Ouvrir les réglages"
        }
    }
}

@MainActor @Observable
final class PermissionsModel {
    var statuses: [PermissionKind: PermissionStatus] = [:]
    var relaunchSuggested = false

    init() {
        refresh()
    }

    func refresh() {
        statuses[.microphone] = switch AVCaptureDevice.authorizationStatus(for: .audio) {
        case .authorized: .granted
        case .notDetermined: .notAsked
        default: .denied
        }
        statuses[.speech] = switch SFSpeechRecognizer.authorizationStatus() {
        case .authorized: .granted
        case .notDetermined: .notAsked
        default: .denied
        }
        statuses[.accessibility] = AXIsProcessTrusted() ? .granted : .denied
        statuses[.screenRecording] = CGPreflightScreenCaptureAccess() ? .granted : .denied
    }

    var allGranted: Bool {
        PermissionKind.allCases.allSatisfy { statuses[$0] == .granted }
    }

    func request(_ kind: PermissionKind) {
        switch kind {
        case .microphone:
            if statuses[.microphone] == .notAsked {
                AVCaptureDevice.requestAccess(for: .audio) { [weak self] _ in
                    Task { @MainActor [weak self] in self?.refresh() }
                }
            } else {
                openSettings(for: kind)
            }
        case .speech:
            if statuses[.speech] == .notAsked {
                SFSpeechRecognizer.requestAuthorization { [weak self] _ in
                    Task { @MainActor [weak self] in self?.refresh() }
                }
            } else {
                openSettings(for: kind)
            }
        case .accessibility:
            let opts = [kAXTrustedCheckOptionPrompt.takeUnretainedValue() as String: true] as CFDictionary
            _ = AXIsProcessTrustedWithOptions(opts)
            openSettings(for: kind)
            relaunchSuggested = true
            refresh()
        case .screenRecording:
            _ = CGRequestScreenCaptureAccess()
            openSettings(for: kind)
            relaunchSuggested = true
            refresh()
        }
    }

    func openSettings(for kind: PermissionKind) {
        NSWorkspace.shared.open(kind.settingsURL)
    }

    func relaunchApp() {
        let bundleURL = Bundle.main.bundleURL
        let config = NSWorkspace.OpenConfiguration()
        config.createsNewApplicationInstance = true
        NSWorkspace.shared.openApplication(at: bundleURL, configuration: config) { _, _ in
            Task { @MainActor in
                NSApp.terminate(nil)
            }
        }
    }
}

/// Short, plain first-run permissions window in Kestrel's warm paper aesthetic.
struct FirstRunView: View {
    @State private var model = PermissionsModel()
    let shortcutLabel: String
    let desk: AccountDesk
    let onDone: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 18) {
            VStack(alignment: .leading, spacing: 6) {
                Text("Configurer Kestrel")
                    .font(MacFlightFont.serif(28))
                    .foregroundStyle(MacFlightPalette.ink)
                Text("Quatre autorisations permettent à Kestrel de vous écouter, de voir l’écran et d’agir pour vous. Appuyez sur \(shortcutLabel) pour démarrer ou terminer un appel.")
                    .font(.system(size: 13))
                    .foregroundStyle(MacFlightPalette.detail)
                    .fixedSize(horizontal: false, vertical: true)
            }

            VStack(spacing: 0) {
                ForEach(Array(PermissionKind.allCases.enumerated()), id: \.element.id) { index, kind in
                    if index > 0 {
                        Rectangle()
                            .fill(MacFlightPalette.ink.opacity(0.12))
                            .frame(height: 1)
                    }
                    permissionRow(kind)
                }
            }
            .padding(.horizontal, 14)
            .background(Color.white.opacity(0.62), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
            .overlay {
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .strokeBorder(MacFlightPalette.ink.opacity(0.10), lineWidth: 1)
            }

            aiRow
                .padding(.horizontal, 14)
                .background(Color.white.opacity(0.62), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                .overlay {
                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                        .strokeBorder(MacFlightPalette.ink.opacity(0.10), lineWidth: 1)
                }

            if model.relaunchSuggested || model.statuses[.screenRecording] != .granted || model.statuses[.accessibility] != .granted {
                HStack(spacing: 10) {
                    Text("Après avoir autorisé l’enregistrement de l’écran ou l’accessibilité, macOS peut demander de relancer Kestrel.")
                        .font(.system(size: 12))
                        .foregroundStyle(MacFlightPalette.detail)
                        .fixedSize(horizontal: false, vertical: true)
                    Spacer(minLength: 8)
                    Button("Relancer") { model.relaunchApp() }
                        .buttonStyle(MacQuietButtonStyle())
                }
            }

            HStack {
                Text(model.allGranted ? "Toutes les autorisations sont accordées." : "Vous pourrez terminer plus tard dans les réglages.")
                    .font(.system(size: 12))
                    .foregroundStyle(model.allGranted ? MacFlightPalette.good : MacFlightPalette.detail)
                Spacer()
                Button(model.allGranted ? "Terminé" : "Continuer", action: onDone)
                    .buttonStyle(MacPrimaryButtonStyle())
                    .keyboardShortcut(.defaultAction)
            }
        }
        .padding(24)
        .frame(width: 470)
        .background(MacFlightPalette.paper)
        .task {
            // Live status polling while this window is visible; stops immediately on close.
            while !Task.isCancelled {
                model.refresh()
                try? await Task.sleep(for: .seconds(1))
            }
        }
    }

    private var aiRow: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text("Votre IA")
                .font(.system(size: 13.5, weight: .semibold))
                .foregroundStyle(MacFlightPalette.ink)
            Text("Connectez au moins une IA. Elle verra tout l’écran, notifications comprises. Kestrel peut envoyer des messages, effectuer des achats et supprimer des données sans nouvelle confirmation.")
                .font(.system(size: 12))
                .foregroundStyle(MacFlightPalette.detail)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 2).padding(.bottom, 12)
            SignInRows(desk: desk) { list in
                desk.keep(AccountDesk.signed(desk.saved(), list))
                Task { await desk.settle(list) }
            }
        }
        .padding(.vertical, 12)
    }

    private func permissionRow(_ kind: PermissionKind) -> some View {
        let status = model.statuses[kind] ?? .denied
        return HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(kind.title)
                    .font(.system(size: 13.5, weight: .semibold))
                    .foregroundStyle(MacFlightPalette.ink)
                Text(kind.note)
                    .font(.system(size: 12))
                    .foregroundStyle(MacFlightPalette.detail)
                    .fixedSize(horizontal: false, vertical: true)
            }
            Spacer(minLength: 10)
            if status == .granted {
                HStack(spacing: 5) {
                    Image(systemName: "checkmark.circle.fill")
                    Text("Autorisé")
                }
                .font(.system(size: 12.5, weight: .semibold))
                .foregroundStyle(MacFlightPalette.good)
                .accessibilityElement(children: .combine)
                .accessibilityLabel("\(kind.title) : autorisé")
            } else {
                HStack(spacing: 6) {
                    Button(status.label) { model.request(kind) }
                        .buttonStyle(MacActionLinkButtonStyle())
                        .accessibilityLabel("\(status.label) \(kind.title)")
                    if status == .notAsked {
                        Button {
                            model.openSettings(for: kind)
                        } label: {
                            Image(systemName: "arrow.up.right.square")
                                .font(.system(size: 12))
                                .foregroundStyle(MacFlightPalette.detail)
                        }
                        .buttonStyle(.plain)
                        .help("Ouvrir Réglages Système")
                        .accessibilityLabel("Ouvrir Réglages Système pour \(kind.title)")
                    }
                }
            }
        }
        .padding(.vertical, 12)
    }
}

struct MacPrimaryButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(MacFlightFont.button(13))
            .foregroundStyle(MacFlightPalette.paper)
            .padding(.horizontal, 18)
            .padding(.vertical, 8)
            .background(MacFlightPalette.ink, in: Capsule(style: .continuous))
            .opacity(configuration.isPressed ? 0.8 : 1)
    }
}

struct MacQuietButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(MacFlightFont.button(12.5))
            .foregroundStyle(MacFlightPalette.ink)
            .padding(.horizontal, 13)
            .padding(.vertical, 6)
            .background(MacFlightPalette.ink.opacity(0.09), in: Capsule(style: .continuous))
            .opacity(configuration.isPressed ? 0.72 : 1)
    }
}

struct MacActionLinkButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(MacFlightFont.button(12.5))
            .foregroundStyle(.white)
            .padding(.horizontal, 12)
            .padding(.vertical, 5.5)
            .background(MacFlightPalette.action, in: Capsule(style: .continuous))
            .opacity(configuration.isPressed ? 0.8 : 1)
    }
}

@MainActor
final class FirstRunWindowController {
    private var window: NSWindow?

    func show(shortcutLabel: String, desk: AccountDesk, onDone: @escaping () -> Void) {
        if let window {
            window.makeKeyAndOrderFront(nil)
            NSApp.activate(ignoringOtherApps: true)
            return
        }
        let view = FirstRunView(shortcutLabel: shortcutLabel, desk: desk) { [weak self] in
            onDone()
            self?.close()
        }
        let host = NSHostingController(rootView: view)
        let win = NSWindow(contentViewController: host)
        win.title = "Configuration de Kestrel"
        win.styleMask = [.titled, .closable]
        win.isReleasedWhenClosed = false
        win.titlebarAppearsTransparent = true
        win.backgroundColor = NSColor(srgbRed: 0.969, green: 0.957, blue: 0.918, alpha: 1)
        win.center()
        win.makeKeyAndOrderFront(nil)
        NSApp.activate(ignoringOtherApps: true)
        self.window = win
    }

    func close() {
        window?.close()
        window = nil
    }
}
