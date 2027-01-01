// Kestrel FR · français de France.
import AVFAudio
import SwiftUI
import UserNotifications

/// What to do once the page has closed. Setup needs the screen to itself.
enum SettingsStep { case signIn, plan, router, pair, test, check, guide, forget }

enum ActionButton {
    static let steps = "Dans Réglages, ouvrez Bouton Action, balayez jusqu’à Commandes et choisissez Kestrel. Appuyez une fois pour démarrer un appel et à nouveau pour le terminer. Vous pouvez aussi dire « Dis Siri, démarre Kestrel »."
}

enum ControlButton {
    static let steps = "Ouvrez le centre de contrôle, touchez +, puis « Ajouter une commande » et choisissez Kestrel. Appuyez pour parler depuis n’importe quelle app. Appuyez de nouveau pour terminer."
}

/// How answers sound. Kept on this phone.
enum SpeechChoice {
    static let speaks = "flight.speaks", speaker = "flight.speaker", strikes = "flight.voiceStrikes", listens = "flight.listensWhileSpeaking"
    static var aloud: Bool { UserDefaults.standard.object(forKey: speaks) as? Bool ?? true }
    /// The microphone stays open while Kestrel speaks.
    static var open: Bool { UserDefaults.standard.object(forKey: listens) as? Bool ?? true }
}

struct SettingsPage: View {
    let paired: Bool
    let signedIn: Bool
    let canSignIn: Bool
    let brain: Brain
    let changed: () -> Void
    let go: (SettingsStep) -> Void
    let signOut: () -> Void
    let close: () -> Void
    @Environment(\.scenePhase) private var scene
    @State private var microphone = AVAudioApplication.shared.recordPermission
    @State private var alerts: UNAuthorizationStatus?
    @State private var choosing = false
    @State private var helping = false
    @State private var updating = false
    @State private var mix = RouterSetup.saved
    @AppStorage(SharePanel.key) private var presses = true
    @AppStorage(ControlVPN.key) private var switchVPN = ControlVPN.defaultValue
    @AppStorage(CellularHandoff.preference) private var cellularShortcut = false
    /// iOS hasn't asked yet, or hasn't said.
    private var unknown: Bool { alerts == nil || alerts == .notDetermined }

    var body: some View {
        FlightPage(title: "Réglages", close: close) {
            SettingsSummary(paired: paired, signedIn: signedIn, muted: microphone == .denied, brain: brain)
            FlightSection {
                Status(title: "Cet \(DeviceForm.name)", state: paired ? "Jumelé" : "Jumeler", good: paired,
                    id: "settings.pair") { go(.pair) }
                Button { choosing = true } label: {
                    FlightRow(title: "Votre IA", note: "\(brain == .plan ? "Planification avec \(brain.account)" : brain.routed ? "Configuration personnalisée avec \(mix.hands.name)" : "Skydive d’OpenAI")") { RowArrow() }
                }
                .buttonStyle(RowButton()).accessibilityIdentifier("settings.brain")
                if brain == .plan {
                    NavigationLink { MacMemoryPage(changed: changed) } label: {
                        FlightRow(title: "Mémoire partagée", note: "Retenir des informations sur tous vos appareils") { RowArrow() }
                    }
                    .buttonStyle(RowButton()).accessibilityIdentifier("settings.memory")
                    NavigationLink { SkillsPage() } label: {
                        FlightRow(title: "Compétences acquises", note: "Ce que Kestrel a appris en réalisant vos tâches") { RowArrow() }
                    }
                    .buttonStyle(RowButton()).accessibilityIdentifier("settings.skills")
                }
                Status(title: LocalizedStringKey(brain.account), state: signedIn ? "Connecté" : "Se connecter", good: signedIn,
                    id: "account") { go(canSignIn ? .signIn : paired ? .guide : .pair) }
                Status(title: "Microphone", note: microphone == .undetermined ? "\(DeviceForm.os) vous demandera l’autorisation au premier appel" : nil, state: microphone == .granted ? "Activé" : microphone == .denied ? "Activer" : nil,
                    good: microphone == .granted ? true : microphone == .denied ? false : nil, leaves: true, id: "settings.mic",
                    action: AppSettings.open)
                Status(title: "Notifications", note: "Permet à \(brain.name) de vous poser des questions dans d’autres apps",
                    state: alerts == .authorized ? "Activé" : unknown ? nil : "Activer",
                    good: alerts == .authorized ? true : unknown ? nil : false, leaves: true, id: "notifications",
                    action: AppSettings.notifications)
            }
            SettingsVoice()
            FlightSection(title: "Démarrage et arrêt") {
                Switch(title: "Partager mon écran automatiquement", note: "Kestrel touche « Partager tout l’écran » au début de chaque appel", on: $presses)
                    .accessibilityIdentifier("flight.press")
                StayChoice(brain: brain)
                Switch(title: "Démarrer sur réseau mobile via Raccourcis", note: "Lance « Kestrel Cellular Start » si le mode Avion est nécessaire", on: $cellularShortcut)
                    .accessibilityIdentifier("flight.cellularShortcut")
                DisclosureGroup {
                    Text("Dans Raccourcis, créez « Kestrel Cellular Start ». Ajoutez « Confirmer le lancement de Kestrel sur réseau mobile » avec l’entrée du raccourci. Si le résultat est vrai, activez le mode Avion, lancez « Attendre les commandes Kestrel » avec la même entrée, désactivez le mode Avion puis lancez « Terminer le lancement de Kestrel sur réseau mobile » avec cette entrée.")
                } label: {
                    FlightRow(title: "Configurer le raccourci mobile")
                }
                .disclosureGroupStyle(FlightDisclosure())
                Outside(title: "Guide du réseau mobile", note: "Toutes les étapes et la procédure de test",
                    link: URL(string: "https://github.com/VitalysRDT/kestrel-fr/blob/main/Docs/CellularShortcut.md")!)
                if !DeviceForm.pad {
                    DisclosureGroup { Text(ActionButton.steps) } label: {
                        FlightRow(title: "Bouton Action", note: "Démarrer un appel en un appui")
                    }
                    .disclosureGroupStyle(FlightDisclosure()).accessibilityIdentifier("flight.action")
                }
                DisclosureGroup { Text(ControlButton.steps) } label: {
                    FlightRow(title: "Centre de contrôle", note: "Démarrer un appel sans quitter l’app")
                }
                .disclosureGroupStyle(FlightDisclosure()).accessibilityIdentifier("flight.control")
                Switch(title: "Remplacer un autre VPN", note: "Pour les appels depuis le centre de contrôle", on: $switchVPN)
                KeyboardChoice()
            }
            if paired {
                FlightSection(title: "Besoin d’aide ?",
                    footer: "Les tests utilisent un VPN local qui peut déconnecter un autre VPN. Aucun appel ni partage d’écran.") {
                    Step(title: "Vérifier la connexion", note: "Vérifier les commandes de cet \(DeviceForm.name)", id: "check") { go(.check) }
                    Step(title: "Tester un appui", note: "Voir Kestrel toucher une cible", id: "test") { go(.test) }
                    Step(title: "Répéter le jumelage", note: "Si \(DeviceForm.os) ne reconnaît plus le jumelage", id: "settings.repair") { go(.pair) }
                    Step(title: "Guide de configuration", note: "Reprendre la configuration depuis le début", id: "guide") { go(.guide) }
                    Outside(title: "Dépannage", note: "Rechercher un code comme MD-31",
                        link: FlightFault.guide)
                }
            } else {
                FlightSection(title: "Besoin d’aide ?") {
                    Step(title: "Guide de configuration", note: "Reprendre la configuration depuis le début", id: "guide") { go(.guide) }
                    Outside(title: "Dépannage", note: "Rechercher un code comme MD-31",
                        link: FlightFault.guide)
                }
            }
            SettingsPrivacy(paired: paired, signedIn: signedIn, brain: brain, forget: { go(.forget) }, signOut: signOut)
            FlightSection(title: "À propos") {
                if let new = UpdateNews.shared.new {
                    Button { updating = true } label: { FlightRow(title: "Kestrel \(new.version) est disponible", note: "Consulter les instructions d’installation") { RowArrow() } }
                        .buttonStyle(RowButton()).accessibilityIdentifier("flight.settings.update")
                }
                Button { helping = true } label: { FlightRow(title: "Mode d’emploi") { RowArrow() } }
                    .buttonStyle(RowButton()).accessibilityIdentifier("flight.help")
                Outside(title: "Le faucon", note: "« American Kestrel » par Andy Reago et Chrissy McClarren, CC BY 2.0. Détourage et animation.",
                    link: URL(string: "https://commons.wikimedia.org/wiki/File:American_Kestrel_(32312986168).jpg")!)
            }
            if let over = Expiry.own {
                Text("Signature avec un compte Apple gratuit. Réinstallez l’app avant le \(over.formatted(date: .abbreviated, time: .shortened)) pour continuer à l’utiliser.").font(.footnote).foregroundStyle(FlightPalette.detail)
                    .frame(maxWidth: .infinity).multilineTextAlignment(.center)
            }
            Text("Kestrel \(Bundle.main.version)").font(.footnote).foregroundStyle(FlightPalette.detail)
                .frame(maxWidth: .infinity).textSelection(.enabled)
        }
        .sheet(isPresented: $updating) { if let new = UpdateNews.shared.new { UpdatePage(release: new) { updating = false } } }
        .sheet(isPresented: $helping) { HelpPage { helping = false } }
        .sheet(isPresented: $choosing, onDismiss: { mix = .saved }) {
            YourAIPage(brain: brain, signIn: { choosing = false; go(.plan) }, changed: changed) { choosing = false }
        }
        .task(id: scene) {
            guard scene == .active else { return }
            microphone = AVAudioApplication.shared.recordPermission
            alerts = await UNUserNotificationCenter.current().notificationSettings().authorizationStatus
        }
    }
}

/// The one answer most people open this page for.
private struct SettingsSummary: View {
    let paired: Bool
    let signedIn: Bool
    let muted: Bool
    let brain: Brain
    private var words: LocalizedStringKey {
        if !paired { return "Jumelez d’abord cet \(DeviceForm.name)" }
        if !signedIn { return "Connectez \(brain.account) pour commencer à parler" }
        return muted ? "Micro désactivé" : "Tout est prêt"
    }
    var body: some View {
        Text(words).font(FlightFont.serif(32)).tracking(-0.4).fixedSize(horizontal: false, vertical: true).accessibilityAddTraits(.isHeader)
    }
}

/// How long the screen stays shared once nothing is asked. iOS wants a yes for
/// every new session, so a longer one means fewer of those.
private struct StayChoice: View {
    let brain: Brain
    @AppStorage(QuietLimit.key) private var minutes = -1
    var body: some View {
        FlightRow(title: "Rester actif entre les demandes", note: "Le redémarrage prend quelques secondes") {
            Picker("Rester actif entre les demandes", selection: Binding(get: { QuietLimit.minutes(minutes, brain) }, set: { minutes = $0 })) {
                ForEach([2, 5, 15, 30, 60], id: \.self) { Text("\($0) min").tag($0) }
                Text("Jusqu’à l’arrêt manuel").tag(0)
            }
            .labelsHidden().tint(FlightPalette.action).accessibilityIdentifier("flight.stay")
        }
    }
}

/// Something that is either in order or one tap from it.
private struct Status: View {
    let title: LocalizedStringKey
    var note: LocalizedStringKey?
    let state: LocalizedStringKey?
    /// Nil while there is nothing to say yet.
    let good: Bool?
    var leaves = false
    let id: String
    let action: () -> Void

    private var row: some View {
        FlightRow(title: title, note: good == true ? nil : note) {
            if let state {
                HStack(spacing: 6) {
                    if good == true { Image(systemName: "checkmark.circle.fill").accessibilityHidden(true) }
                    Text(state)
                    if good == false { RowArrow(leaves: leaves) }
                }
                .font(.subheadline.weight(.medium)).foregroundStyle(good == true ? FlightPalette.good : FlightPalette.action)
            }
        }
    }
    var body: some View {
        if good == false {
            Button(action: action) { row }.buttonStyle(RowButton()).accessibilityIdentifier("flight." + id)
        } else {
            row.accessibilityElement(children: .combine)
        }
    }
}

private struct KeyboardChoice: View {
    @AppStorage(TypingLayout.preference) private var selected = TypingLayout.defaultID
    @State private var choosing = false
    @State private var query = ""

    var body: some View {
        Button { choosing = true } label: {
            FlightRow(title: "Clavier", note: LocalizedStringKey(TypingLayout.selected(selected).name)) { RowArrow() }
        }
        .buttonStyle(RowButton()).accessibilityIdentifier("flight.keyboard")
        .sheet(isPresented: $choosing, onDismiss: { query = "" }) {
            NavigationStack {
                List {
                    Section {
                        choice(.screen)
                    } footer: {
                        Text("Utilise les touches visibles. Plus lent, mais compatible avec toutes les langues.")
                    }
                    Section("Choisissez le clavier de votre \(DeviceForm.name)") {
                        ForEach(TypingLayout.layouts.filter {
                            query.isEmpty || $0.name.localizedStandardContains(query) || $0.id.hasPrefix(query.lowercased())
                        }) { choice($0) }
                    }
                }
                .navigationTitle("Clavier")
                .searchable(text: $query, prompt: "Rechercher une disposition")
                .toolbar { ToolbarItem(placement: .cancellationAction) { Button("Annuler") { choosing = false } } }
            }
        }
    }

    private func choice(_ layout: TypingLayout) -> some View {
        Button {
            selected = layout.id
            choosing = false
        } label: {
            HStack {
                Text(verbatim: layout.name).foregroundStyle(.primary)
                Spacer()
                if layout.id == selected { Image(systemName: "checkmark") }
            }
        }
        .accessibilityAddTraits(layout.id == selected ? .isSelected : [])
    }
}

private struct SettingsVoice: View {
    @AppStorage(SpeechChoice.speaks) private var speaks = true
    @AppStorage(SpeechChoice.listens) private var listens = true
    var body: some View {
        FlightSection(title: "Voix") {
            SpeakSwitch()
            if speaks {
                SpeakerChoice()
                Switch(title: "Écouter pendant la réponse", note: "Vous pouvez interrompre la réponse à tout moment", on: $listens)
            }
            ContactNamesSwitch()
        }
    }
}

/// Asks for Contacts when it is turned on.
private struct ContactNamesSwitch: View {
    @AppStorage(PeopleNames.key) private var on = false
    @State private var refused = false
    var body: some View {
        Switch(title: "Utiliser les noms des contacts", note: refused ? "Autorisez d’abord l’accès aux contacts dans les réglages de \(DeviceForm.os)" : "Aide Kestrel à orthographier les noms. Vos contacts restent sur cet \(DeviceForm.name).",
            on: Binding(get: { on }, set: { want in
                refused = false
                guard want else { on = false; return }
                Task { on = await PeopleNames.allow(); refused = !on }
            }))
            .accessibilityIdentifier("flight.contacts")
    }
}

private struct SpeakerChoice: View {
    @Bindable private var voice = BetterVoice.shared
    @State private var keyNeeded = false
    @State private var secret = ""
    @State private var keyError = false
    private var available: [(id: String, name: String, about: String)] {
        BetterVoice.speakers.filter { voice.installed || !$0.id.hasPrefix("pocket_") }
    }
    var body: some View {
        Switch(title: "Gemini 3.8 Flash TTS", note: "OpenRouter · Texte des réponses et extraits envoyé à Google via OpenRouter. Usage facturé.", on: Binding(
            get: { voice.online },
            set: { enabled in
                if enabled && RouterVault.read() == nil { keyNeeded = true }
                else { voice.online = enabled }
            }
        ))
        .accessibilityIdentifier("flight.gemini.tts")
        .alert("Clé OpenRouter", isPresented: $keyNeeded) {
            SecureField("sk-or-…", text: $secret).textInputAutocapitalization(.never).autocorrectionDisabled()
            Button("Annuler", role: .cancel) { secret = "" }
            Button("Enregistrer et activer") {
                defer { secret = "" }
                #if canImport(DiveVoice)
                do { try RouterVault.write(secret); voice.online = true }
                catch { keyError = true }
                #endif
            }
        } message: {
            Text("Clé partagée avec le fournisseur OpenRouter de Kestrel et conservée dans le trousseau de cet appareil.")
        }
        .alert("Impossible d’enregistrer la clé", isPresented: $keyError) {
            Button("OK", role: .cancel) {}
        } message: { Text("Vérifiez la clé OpenRouter et déverrouillez l’appareil.") }
        if voice.online {
            FlightRow(title: "Voix Gemini", note: "Français · 30 voix") {
                Menu {
                    Picker("Voix Gemini", selection: $voice.studio) {
                        ForEach(VoiceGemini.voices, id: \.self) { name in Text(name).tag(name) }
                    }
                } label: {
                    Label(voice.studio, systemImage: "chevron.up.chevron.down").foregroundStyle(FlightPalette.action)
                }
                .accessibilityIdentifier("flight.gemini.voice")
            }
        }
        if voice.state == .ready || voice.installed {
            let chosen = available.first { $0.id == voice.speaker }
            FlightRow(title: voice.online ? "Voix de secours" : "Voix française", note: LocalizedStringKey(chosen?.about ?? "")) {
                Menu {
                    Picker("Voix française", selection: $voice.speaker) {
                        ForEach(available, id: \.id) { one in Text("\(one.name) · \(one.about)").tag(one.id) }
                    }
                } label: {
                    HStack(spacing: 5) {
                        Text(chosen?.name ?? "Siwis")
                        Image(systemName: "chevron.up.chevron.down").font(.caption2).accessibilityHidden(true)
                    }
                    .foregroundStyle(FlightPalette.action)
                }
                .accessibilityIdentifier("flight.speaker")
            }
        }
        if voice.online || voice.state == .ready || voice.installed {
            Button { voice.preview() } label: {
                FlightRow(title: voice.previewing ? "Arrêter la préécoute" : "Écouter un extrait",
                          note: voice.message.map { LocalizedStringKey($0) } ?? (voice.online ? "Extrait facturé par OpenRouter" : nil)) {
                    Image(systemName: voice.previewing ? "stop.fill" : "play.fill").foregroundStyle(FlightPalette.action)
                }
            }
            .buttonStyle(RowButton()).accessibilityIdentifier("flight.preview")
            .onDisappear { voice.stopPreview() }
        }
        if !voice.installed {
            Button { voice.downloadPocket() } label: {
                FlightRow(title: voice.progress == nil ? "Télécharger Pocket TTS" : "Interrompre le téléchargement",
                          note: voice.progress.map { LocalizedStringKey("\(Int($0 * 100)) %") } ?? "8 voix · 1,49 Go · Wi-Fi conseillé") {
                    Image(systemName: voice.progress == nil ? "arrow.down.circle" : "pause.circle")
                        .foregroundStyle(FlightPalette.action)
                }
            }
            .buttonStyle(RowButton()).accessibilityIdentifier("flight.pocket.download")
        }
    }
}

/// Turning it on gets the voice ready. Nobody has to decide about that.
struct SpeakSwitch: View {
    @AppStorage(SpeechChoice.speaks) private var speaks = true
    private let voice = BetterVoice.shared
    var body: some View {
        Switch(title: "Lire les réponses", note: speaks ? LocalizedStringKey(voice.note) : "Écouter les réponses", on: $speaks)
            .monospacedDigit()
            .accessibilityIdentifier("flight.speak")
            .onChange(of: speaks) { if speaks { voice.forgive() } }
            .task(id: speaks) { if speaks { voice.get() } }
    }
}

struct Switch: View {
    let title: LocalizedStringKey
    let note: LocalizedStringKey
    @Binding var on: Bool
    var body: some View {
        FlightRow(title: title, note: note) {
            Toggle(title, isOn: $on).labelsHidden().tint(FlightPalette.good)
        }
    }
}

private struct Step: View {
    let title: LocalizedStringKey
    let note: LocalizedStringKey
    let id: String
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            FlightRow(title: title, note: note) { RowArrow() }
        }
        .buttonStyle(RowButton()).accessibilityIdentifier("flight." + id)
    }
}

private struct Outside: View {
    let title: LocalizedStringKey
    var note: LocalizedStringKey?
    let link: URL
    var body: some View {
        Link(destination: link) {
            FlightRow(title: title, note: note) { RowArrow(leaves: true) }
        }
        .buttonStyle(RowButton())
    }
}

private struct SettingsPrivacy: View {
    let paired: Bool
    let signedIn: Bool
    let brain: Brain
    let forget: () -> Void
    let signOut: () -> Void
    @State private var leaving = false
    @State private var removing = false
    var body: some View {
        FlightSection(title: "Compte et confidentialité",
            footer: brain != .skydive
                ? "Consultez « Votre IA » pour connaître les données transmises et les coûts. Kestrel est une app indépendante."
                : "Les appels utilisent votre quota ChatGPT. Kestrel est une app indépendante. Sa connexion expérimentale peut apparaître sous le nom Codex.") {
            Outside(title: "Confidentialité", note: "Données transmises et destinataires",
                link: URL(string: "https://github.com/VitalysRDT/kestrel-fr/blob/main/PRIVACY.md")!)
            if signedIn {
                Button { leaving = true } label: {
                    FlightRow(title: "Se déconnecter de \(brain.account)")
                }
                .buttonStyle(RowButton()).accessibilityIdentifier("flight.logout")
                .confirmationDialog("Se déconnecter de Kestrel ?", isPresented: $leaving, titleVisibility: .visible) {
                    Button("Se déconnecter", role: .destructive, action: signOut)
                }
            }
            if paired {
                Button { removing = true } label: {
                    FlightRow(title: "Supprimer le jumelage")
                }
                .buttonStyle(RowButton()).accessibilityIdentifier("flight.forget")
                .confirmationDialog("Supprimer le jumelage et le VPN local ?", isPresented: $removing, titleVisibility: .visible) {
                    Button("Supprimer le jumelage", role: .destructive, action: forget)
                } message: {
                    Text("Kestrel ne pourra plus contrôler cet \(DeviceForm.name) avant un nouveau jumelage.")
                }
            }
        }
    }
}

private extension Bundle {
    var version: String {
        let read = { (key: String) in self.object(forInfoDictionaryKey: key) as? String ?? "" }
        return "\(read("CFBundleShortVersionString")) (\(read("CFBundleVersion")))"
    }
}
