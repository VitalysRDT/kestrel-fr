import SwiftUI
import UIKit

/// Which service plans the steps.
struct ProviderSections: View {
    /// Leaves this page to sign in with ChatGPT.
    let signIn: () -> Void
    let changed: () -> Void
    @State private var book = ProviderBook.saved
    @State private var accounts = MacAccounts.saved

    var body: some View {
        if ProviderDesk.ready(book.chosen) {
            FlightSection(title: "Modèle", footer: "Moins de réflexion accélère les actions.") {
                ModelRows(kind: book.chosen, setup: $book[book.chosen]).padding(.vertical, 6)
            }
            .id("\(book.chosen) \(accounts.chosen)")
        }
        if book.chosen == .mac, ProviderDesk.ready(.mac) { MacAccountRows(accounts: $accounts, model: book[.mac].model) }
        FlightSection(title: "IA de planification", footer: "\(book.chosen.maker) reçoit une image de votre écran et vos paroles transcrites. Votre voix reste sur cet \(DeviceForm.name).") {
            ForEach(ProviderKind.allCases, id: \.self) { kind in
                NavigationLink { ProviderDetail(kind: kind, book: $book, signIn: signIn, changed: changed) } label: {
                    FlightRow(title: LocalizedStringKey(kind.name), note: LocalizedStringKey(kind.note)) {
                        Text(book.chosen == kind ? "En cours d’utilisation" : ProviderDesk.ready(kind) ? "Connecté" : "").font(.subheadline.weight(.medium)).foregroundStyle(FlightPalette.good)
                        RowArrow()
                    }
                }
                .buttonStyle(RowButton()).accessibilityIdentifier("provider." + kind.rawValue)
            }
        }
        FlightSection(footer: "Prend le relais si le premier service est inaccessible ou si son quota est épuisé. Il reçoit alors aussi votre écran.") {
            LabeledContent("IA de secours") {
                Picker("IA de secours", selection: $book.backup) {
                    Text("Aucun").tag(ProviderKind?.none)
                    ForEach(ProviderKind.allCases.filter { $0 != book.chosen && ProviderDesk.ready($0) }, id: \.self) { Text($0.name).tag(ProviderKind?.some($0)) }
                }
                .labelsHidden().accessibilityIdentifier("provider.backup")
            }
            .padding(.vertical, 6)
        }
        .onChange(of: book) { _, next in ProviderBook.saved = next; changed() }
    }
}

/// Which sign-in on the Mac answers, for each service there.
private struct MacAccountRows: View {
    @Binding var accounts: MacAccounts
    /// Such as "codex:gpt-6.3-astra".
    let model: String
    var body: some View {
        FlightSection(title: "Comptes sur votre ordinateur", footer: "Ces comptes sont connectés sur votre ordinateur. Pour en ajouter un, ouvrez les réglages de Kestrel sur votre ordinateur.") {
            if accounts.known.isEmpty { Text("Recherche sur votre ordinateur…").font(.subheadline).foregroundStyle(FlightPalette.detail).padding(.vertical, 14) }
            ForEach(accounts.makers, id: \.self) { maker in row(maker) }
        }
        .task { accounts = await ProviderDesk.accounts() }
    }
    private func row(_ maker: String) -> some View {
        let all = accounts.of(maker), use = accounts.use(maker)
        return FlightRow(title: LocalizedStringKey(all[0].service), note: "\(use.map { [$0.one.note, model.hasPrefix(maker + ":") ? "En cours d’utilisation" : ""].filter { !$0.isEmpty }.joined(separator: " · ") } ?? "Compte déconnecté sur votre ordinateur. Choisissez-en un autre.")") {
            if all.count < 2, let use { Text(use.one.name).font(.subheadline).foregroundStyle(FlightPalette.detail) } else { Menu {
                Picker(all[0].service, selection: Binding(get: { use?.one.account ?? "" }, set: { accounts.chosen[maker] = $0; MacAccounts.saved = accounts })) {
                    ForEach(all) { one in Text([one.name, one.note].filter { !$0.isEmpty }.joined(separator: " · ")).tag(one.account) }
                }
            } label: {
                HStack(spacing: 5) {
                    Text(use?.one.name ?? "Choisir").lineLimit(1)
                    Image(systemName: "chevron.up.chevron.down").font(.caption2).accessibilityHidden(true)
                }
                .foregroundStyle(FlightPalette.ink)
            }
            .accessibilityIdentifier("account." + maker) }
        }
    }
}

/// Which model, and how hard it thinks. Only levels that model has.
private struct ModelRows: View {
    let kind: ProviderKind
    @Binding var setup: ProviderSetup
    @State private var list = [ModelChoice]()
    @State private var asking = false
    private var chosen: ModelChoice? { list.first { $0.id == setup.model } }
    private var makers: [String] { list.reduce(into: []) { if !$0.contains($1.maker) { $0.append($1.maker) } } }
    private var efforts: [String] { chosen?.efforts ?? ["low", "medium", "high"] }

    var body: some View {
        LabeledContent("Modèle") {
            Menu {
                if setup.model.isEmpty { Text("Les plus rapides") }
                if makers.count > 1 {
                    // One list of everything would bury the last service.
                    ForEach(makers, id: \.self) { maker in Menu(maker.isEmpty ? "Autres" : maker) { picker(list.filter { $0.maker == maker }) } }
                } else { picker(list) }
            } label: { value(chosen.map { $0.maker.isEmpty ? $0.name : "\($0.name) · \($0.maker)" } ?? (setup.model.isEmpty ? "Les plus rapides" : setup.model)) }
                .disabled(list.isEmpty).accessibilityIdentifier("model.pick")
        }
        .frame(minHeight: 44)
        LabeledContent("Réflexion") {
            Menu {
                Picker("Réflexion", selection: $setup.effort) {
                    Text(ModelChoice.level(nil)).tag(String?.none)
                    ForEach(efforts, id: \.self) { Text(ModelChoice.level($0)).tag(String?.some($0)) }
                }
            } label: { value(ModelChoice.level(setup.effort)) }
                .disabled(efforts.isEmpty).accessibilityIdentifier("model.effort")
        }
        .frame(minHeight: 44)
        .onChange(of: setup.model) {
            // A level the new model doesn't have would be refused.
            if let efforts = chosen?.efforts, let effort = setup.effort, !efforts.contains(effort) { setup.effort = efforts.first }
        }
        .task {
            list = ModelChoice.known(kind)
            asking = true
            list = await ProviderDesk.models(kind)
            asking = false
        }
        if asking, list.isEmpty { ProgressView().frame(maxWidth: .infinity) }
    }
    private func picker(_ models: [ModelChoice]) -> some View {
        Picker("Modèle", selection: $setup.model) { ForEach(models) { Text($0.name).tag($0.id) } }.pickerStyle(.inline).labelsHidden()
    }
    private func value(_ words: String) -> some View {
        HStack(spacing: 5) {
            Text(words).lineLimit(1).truncationMode(.middle)
            Image(systemName: "chevron.up.chevron.down").font(.caption2).accessibilityHidden(true)
        }
        .foregroundStyle(FlightPalette.ink)
    }
}

private let cellularGuide = URL(string: "https://github.com/VitalysRDT/kestrel-fr/blob/main/Docs/CellularShortcut.md")!

private struct ProviderDetail: View {
    let kind: ProviderKind
    @Binding var book: ProviderBook
    let signIn: () -> Void
    let changed: () -> Void
    @State private var secret = ""
    @State private var note: String?
    @State private var working = false
    @State private var ready = false
    @State private var leaving = false

    var body: some View {
        Form {
            Section {
                if ready {
                    Button(book.chosen == kind ? "En cours d’utilisation" : "Utiliser ce modèle") { book.chosen = kind; if book.backup == kind { book.backup = nil } }
                        .disabled(book.chosen == kind).accessibilityIdentifier("provider.use")
                    Button(working ? "En cours…" : "Tester") { run { await ProviderDesk.test(kind) } }.disabled(working).accessibilityIdentifier("provider.test")
                }
                if let note { Text(note).accessibilityIdentifier("provider.note") }
            }
            if kind == .mac, ready {
                let far = MacPair.saved?.away != nil
                Section {
                    LabeledContent("Accès à distance", value: far ? "Prêt" : "Désactivé").accessibilityIdentifier("provider.away")
                    if far { Link("Configurer les appels sur réseau mobile", destination: cellularGuide).accessibilityIdentifier("provider.cellular") }
                } footer: {
                    Text(far ? "Kestrel peut joindre votre ordinateur depuis n’importe quel réseau tant qu’il est allumé et connecté."
                         : "Sur votre ordinateur, activez « Accès à distance » dans les réglages de Kestrel. Sur le même Wi-Fi, touchez « Tester » ici.")
                }
            }
            if kind == .chatGPT {
                if !ready { Button("Continuer avec ChatGPT") { book.chosen = .chatGPT; ProviderBook.saved = book; signIn() }.accessibilityIdentifier("provider.signin") }
            } else {
                Section {
                    if kind.needsAddress {
                        TextField("http://my-mac.local:11434/v1", text: $book[kind].base).textInputAutocapitalization(.never).autocorrectionDisabled().keyboardType(.URL)
                            .accessibilityIdentifier("provider.address")
                    }
                    SecureField(kind == .mac ? "Lien de votre ordinateur" : kind.needsAddress ? "Clé, si nécessaire" : "Clé API", text: $secret).accessibilityIdentifier("provider.key")
                    Button("Coller") { secret = UIPasteboard.general.string ?? "" }
                    Button("Enregistrer") { run { let trouble = await ProviderDesk.save(secret, for: kind); if trouble == nil { secret = "" }; return trouble ?? "Enregistré." } }
                        .disabled(secret.isEmpty || working).accessibilityIdentifier("provider.save")
                } footer: {
                    if kind == .mac { Text("Dans les réglages de Kestrel sur votre ordinateur, choisissez « Afficher le code » sous « iPhone et iPad ». Scannez-le avec cet \(DeviceForm.name), ou copiez le lien et collez-le ici.") }
                    if kind == .openCodeGo { Text("Dans la console OpenCode, ouvrez votre abonnement Go et copiez sa clé API.") }
                }
            }
            Section("Modèle") {
                TextField(kind == .chatGPT ? "Le plus rapide de votre abonnement" : "Modèle", text: $book[kind].model).textInputAutocapitalization(.never).autocorrectionDisabled()
                    .accessibilityIdentifier("provider.model")
                if ready { ModelRows(kind: kind, setup: $book[kind]) }
            }
            if ready, kind != .compatible {
                Button("Déconnecter", role: .destructive) { leaving = true }.accessibilityIdentifier("provider.remove")
                    .confirmationDialog("Déconnecter \(kind.name) ?", isPresented: $leaving, titleVisibility: .visible) {
                        Button("Déconnecter", role: .destructive) { note = ProviderDesk.remove(kind); refresh() }.accessibilityIdentifier("provider.remove.sure")
                    } message: {
                        Text(kind == .mac ? "Un nouveau lien de votre ordinateur sera nécessaire pour vous reconnecter." : "Vous devrez rétablir la connexion pour utiliser ce service.")
                    }
            }
        }
        .scrollContentBackground(.hidden).background { FlightPalette.paper.ignoresSafeArea() }
        .navigationTitle(kind.name).navigationBarTitleDisplayMode(.inline)
        .onChange(of: book) { refresh() }
        .task { refresh() }
    }
    private func refresh() { ProviderBook.saved = book; ready = ProviderDesk.ready(kind); changed() }
    private func run(_ work: @escaping () async -> String) {
        working = true
        note = nil
        Task { note = await work(); working = false; refresh() }
    }
}

struct MacMemoryPage: View {
    let changed: () -> Void
    @State private var paired = ProviderDesk.ready(.mac)
    @State private var pairing = false
    @State private var note = ""
    @State private var facts = [MemoryFact]()

    var body: some View {
        Form {
            if paired {
                Section {
                    ForEach(facts) { Text($0.text) }
                        .onDelete { places in
                            let gone = places.map { facts[$0].id }
                            facts.remove(atOffsets: places)
                            Task { for id in gone { await ProviderDesk.forget(id) } }
                        }
                    if facts.isEmpty { Text("Rien pour le moment. Pendant un appel, dites à Kestrel ce qu’il doit retenir.").foregroundStyle(.secondary) }
                } header: { Text("Ce que Kestrel mémorise") }
                    footer: { Text("Balayez vers la gauche pour effacer un souvenir sur tous vos appareils.") }
                .accessibilityIdentifier("memory.facts")
            }
            Section {
                Text(paired
                     ? "Connexion à l’ordinateur établie."
                     : "Sur votre ordinateur, activez « Mémoire partagée » dans les réglages de Kestrel. Affichez un code, copiez le lien et collez-le ici.")
                PasteButton(payloadType: String.self) { links in
                    guard let link = links.first else { return }
                    pairing = true
                    note = ""
                    Task {
                        let error = await ProviderDesk.save(link, for: .mac, sharedMemory: true)
                        paired = ProviderDesk.ready(.mac)
                        note = error ?? "Connexion établie. Demandez à Kestrel ce qu’il a retenu."
                        pairing = false
                        if error == nil { changed(); await load() }
                    }
                }
                .disabled(pairing)
                .accessibilityLabel(paired ? "Remplacer le lien de jumelage" : "Coller le lien")
                .accessibilityIdentifier("memory.paste")
                if pairing { ProgressView("Connexion…") }
                if !note.isEmpty { Text(note) }
            } footer: {
                Text("Cet \(DeviceForm.name) conserve une copie et la synchronise dès que votre ordinateur est joignable.")
            }
        }
        .scrollContentBackground(.hidden).background { FlightPalette.paper.ignoresSafeArea() }
        .navigationTitle("Mémoire partagée").navigationBarTitleDisplayMode(.inline)
        .task { await load() }
        .refreshable { await load() }
    }
    private func load() async {
        guard paired else { return }
        let found = await ProviderDesk.memory()
        facts = found.facts
        note = found.note ?? ""
    }
}

/// What Kestrel learned to do, with a way to forget any of it.
struct SkillsPage: View {
    @State private var skills = SkillDesk.phone.skills
    @State private var note = SkillDesk.phone.summary

    var body: some View {
        Form {
            Section {
                ForEach(skills) { skill in
                    VStack(alignment: .leading, spacing: 2) {
                        Text(skill.shown)
                        Text(skill.about).font(.footnote).foregroundStyle(.secondary)
                    }
                    .accessibilityElement(children: .combine)
                }
                .onDelete { places in
                    for id in places.map({ skills[$0].id }) { SkillDesk.phone.forget(id) }
                    skills = SkillDesk.phone.skills
                }
                if skills.isEmpty { Text("Les compétences apparaîtront ici après votre première tâche.").foregroundStyle(.secondary) }
            } footer: { Text("\(note) Balayez une compétence vers la gauche pour la supprimer sur tous vos appareils.") }
            .accessibilityIdentifier("skills.list")
            Section {
                Text(shared)
            } footer: { Text("Pendant un appel, dites « Explore » suivi du nom d’une app pour que Kestrel la découvre.") }
        }
        .scrollContentBackground(.hidden).background { FlightPalette.paper.ignoresSafeArea() }
        .navigationTitle("Compétences acquises").navigationBarTitleDisplayMode(.inline)
        .task { await load() }
        .refreshable { await load() }
    }
    private var shared: String {
        switch SkillDesk.phone.state {
        case .on: "Partage avec vos autres appareils via votre ordinateur."
        case .off: "Le partage est désactivé. Activez-le dans les réglages de Kestrel sur votre ordinateur."
        case .unpaired: "Associez un ordinateur pour partager ces compétences avec vos autres appareils."
        case .unreachable, .unknown: "Ordinateur inaccessible. Les nouvelles compétences restent ici en attendant la prochaine synchronisation."
        }
    }
    private func load() async {
        SkillDesk.phone.sync()
        await SkillDesk.phone.synced()
        skills = SkillDesk.phone.skills
        note = SkillDesk.phone.summary
    }
}

/// Opened by a link or a scanned code. Anyone can make one, and whoever answers it
/// gets pictures of the screen, so nothing is saved before the owner agrees.
struct ComputerLinkPage: View {
    /// Empty when setup opens this to say where to find the code.
    @State var link: String
    let changed: () -> Void
    let close: () -> Void
    @State private var working = false
    @State private var connected = false
    @State private var trouble: String?

    var body: some View {
        FlightPage(title: connected ? "Connecté" : link.isEmpty ? "Votre ordinateur" : "Se connecter à cet ordinateur ?", id: "link.close", close: close) {
            if link.isEmpty {
                FlightSection(footer: "Laissez l’ordinateur allumé et connecté à Internet pendant l’utilisation. Kestrel utilise l’IA connectée sur cet ordinateur.") {
                    FlightRow(title: "1. Ouvrez Kestrel sur votre Mac ou PC", note: "Connectez votre IA sur l’ordinateur. Inutile de vous connecter sur cet \(DeviceForm.name).")
                    FlightRow(title: "2. Choisissez « Afficher le code »", note: "Dans les réglages de Kestrel, sous « iPhone et iPad ».")
                    FlightRow(title: "3. Scannez-le avec l’appareil photo de cet \(DeviceForm.name)", note: "Touchez le lien proposé. Restez sur le même réseau Wi-Fi.")
                }
                PasteButton(payloadType: String.self) { links in link = links.first?.trimmingCharacters(in: .whitespacesAndNewlines) ?? "" }
                    .accessibilityLabel("Coller le lien").accessibilityIdentifier("link.paste")
            } else if let address = ProviderDesk.address(of: link) {
                FlightSection(footer: connected ? nil : "Acceptez uniquement si vous venez d’ouvrir ce lien depuis Kestrel sur votre ordinateur. Pendant l’appel, il recevra des images de votre écran et vos paroles transcrites.") {
                    LabeledContent("Adresse", value: address).padding(.vertical, 14)
                }
                if let trouble { Text(trouble).foregroundStyle(FlightPalette.ink).accessibilityIdentifier("link.trouble") }
                if connected {
                    Text("Kestrel utilise maintenant l’IA de cet ordinateur. Vous pouvez en changer dans « Votre IA ».\n\nPour synchroniser les souvenirs, activez « Mémoire partagée » dans les réglages de Kestrel sur l’ordinateur. Pour utiliser un autre réseau, activez « Accès à distance ». Ces deux options sont désactivées par défaut.").foregroundStyle(FlightPalette.ink).accessibilityIdentifier("link.connected")
                } else {
                    Button(working ? "Connexion…" : "Se connecter") {
                        working = true
                        trouble = nil
                        Task {
                            trouble = await ProviderDesk.save(link, for: .mac)
                            working = false
                            guard trouble == nil else { return }
                            var book = ProviderBook.saved
                            book.chosen = .mac
                            if book.backup == .mac { book.backup = nil }
                            ProviderBook.saved = book
                            connected = true
                            changed()
                        }
                    }
                    .buttonStyle(FlightButton()).disabled(working).accessibilityIdentifier("link.connect")
                }
            } else {
                Text("Lien incomplet. Affichez à nouveau le code sur votre ordinateur.").foregroundStyle(FlightPalette.ink).accessibilityIdentifier("link.trouble")
            }
        }
    }
}

/// The same choices from setup, before anything else is connected.
struct ProviderPage: View {
    let signIn: () -> Void
    let changed: () -> Void
    let close: () -> Void
    var body: some View {
        FlightPage(title: "Votre IA", id: "providers.done", close: close) { ProviderSections(signIn: signIn, changed: changed) }
    }
}
