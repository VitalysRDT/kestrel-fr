import SwiftUI

/// Any model by name, and the settings sent with it. Everything left alone
/// stays the way we tested it.
struct AdvancedPage: View {
    @Binding var setup: RouterSetup

    var body: some View {
        ChoicePage(title: "Avancé") {
            OwnModel(setup: $setup)
            FlightSection(title: "Réglages") {
                Option(title: "Réflexion", choice: $setup.tuning.thinking, choices: [(.off, "Désactivé")] + [
                    (.minimal, "Minimale"), (.low, "Faible"), (.medium, "Moyenne"), (.high, "Élevée")])
                Option(title: "Taille de l’image", choice: $setup.tuning.side, choices: [(768, "Petite"), (1024, "Moyenne"), (1536, "Grande")])
                Option(title: "Coordonnées des appuis", choice: $setup.tuning.pixels, choices: [(true, "Pixels"), (false, "Millièmes")])
                Option(title: "Température", choice: $setup.tuning.temperature, choices: [0, 0.3, 0.7, 1].map { ($0, $0.formatted()) })
            }
            FlightSection(title: "Réactivité") {
                Switch(title: "Commencer avant la fin de ma phrase", note: "Ouvre les apps dès que vous les nommez", on: $setup.eager)
                Switch(title: "Commandes instantanées", note: "Par exemple « Ouvre Safari »", on: $setup.instant)
            }
            FlightSection(title: "Consignes supplémentaires") {
                Words(text: $setup.tuning.words.words, prompt: "Toujours utiliser les unités métriques.", id: "ai.words")
            }
            FlightSection(title: "Requête JSON", footer: trouble) {
                Words(text: $setup.tuning.json.words, prompt: #"{"top_p": 0.9}"#, code: true, id: "ai.json")
            }
            if setup.changes > 0 {
                Button("Réinitialiser les réglages") {
                    withAnimation { setup.tuning = .init(); setup.eager = true; setup.instant = true }
                }
                .buttonStyle(FlightButton(.quiet)).accessibilityIdentifier("ai.reset")
            }
        }
        .scrollDismissesKeyboard(.interactively)
    }
    private var trouble: LocalizedStringKey? {
        let json = setup.tuning.json?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        return json.isEmpty || RouterTuning.object(json) != nil ? nil : "Le JSON est invalide et sera ignoré."
    }
}

private extension Optional where Wrapped == String {
    /// A text field needs words, and none of them means nothing was set.
    var words: String {
        get { self ?? "" }
        set { self = newValue.isEmpty ? nil : newValue }
    }
}

private struct OwnModel: View {
    @Binding var setup: RouterSetup
    @State private var name = ""
    @State private var state = Note.none
    @State private var work: Task<Void, Never>?
    @FocusState private var writing: Bool
    private enum Note: Equatable { case none, looking, testing, unknown, said(LocalizedStringKey, good: Bool) }
    private var typed: String { name.trimmingCharacters(in: .whitespacesAndNewlines) }
    private var fresh: Bool { !typed.isEmpty && typed != setup.hands.id }

    var body: some View {
        FlightSection(title: "Modèle", footer: "Le modèle doit analyser les images et utiliser des outils.") {
            HStack(spacing: 10) {
                TextField("maker/model", text: $name).font(.body.monospaced()).focused($writing)
                    .textInputAutocapitalization(.never).autocorrectionDisabled().keyboardType(.URL).submitLabel(.done)
                    .onSubmit { if fresh { look() } }
                    .accessibilityLabel("Nom du modèle").accessibilityIdentifier("ai.model")
                if fresh {
                    Button("Utiliser", action: look).font(.body.weight(.semibold)).foregroundStyle(FlightPalette.action)
                        .disabled(state == .looking).accessibilityIdentifier("ai.model.use")
                }
            }
            .frame(minHeight: 54)
            HStack(spacing: 10) {
                note.font(.subheadline).fixedSize(horizontal: false, vertical: true).frame(maxWidth: .infinity, alignment: .leading)
                if state == .looking || state == .testing { ProgressView() }
                else if state == .unknown { action("Utiliser quand même") { take(.named(typed)) } }
                else if !fresh { action("Tester", test).accessibilityIdentifier("ai.model.test") }
            }
            .padding(.vertical, 8).frame(minHeight: 54)
        }
        .onAppear { name = setup.hands.id }
        .onDisappear { work?.cancel() }
        .onChange(of: name) { if state != .looking { state = .none } }
    }
    private func action(_ title: LocalizedStringKey, _ run: @escaping () -> Void) -> some View {
        Button(title, action: run).font(.body.weight(.semibold)).foregroundStyle(FlightPalette.action).frame(minHeight: 44)
    }
    private var note: Text {
        switch state {
        case .looking: Text("Recherche…").foregroundStyle(FlightPalette.detail)
        case .testing: Text("Test d’un appui…").foregroundStyle(FlightPalette.detail)
        case .unknown: Text("Aucun modèle OpenRouter de ce nom ne prend en charge les images et les outils.").foregroundStyle(FlightPalette.detail)
        case .said(let words, let good): Text(words).foregroundStyle(good ? FlightPalette.good : FlightPalette.ink)
        case .none: Text(fresh ? "Pas encore utilisé" : "Modèle actif : \(setup.hands.name)").foregroundStyle(FlightPalette.detail)
        }
    }
    private func look() {
        writing = false
        state = .looking
        let wanted = typed
        work = Task {
            do {
                let list = try await RouterCatalog.models()
                guard !Task.isCancelled, wanted == typed else { state = .none; return }
                if let found = RouterCatalog.find(wanted, in: list) { take(found) } else { state = .unknown }
            } catch { state = .said("OpenRouter est injoignable. Réessayez.", good: false) }
        }
    }
    private func take(_ model: RouterModel) {
        setup.hands = model
        name = model.id
        state = .none
    }
    private func test() {
        writing = false
        state = .testing
        work = Task {
            let outcome = await RouterProbe.run(setup)
            guard !Task.isCancelled else { return }
            switch outcome {
            case .hit(let seconds): state = .said("Cible atteinte en \(ModelPrice.seconds(seconds)).", good: true)
            case .turned(let pixels):
                setup.tuning.pixels = pixels
                state = .said("La cible a été atteinte en \(pixels ? "pixels" : "millièmes"). Cette unité sera utilisée pour les appuis.", good: true)
            case .missed: state = .said("Cible manquée. Ce modèle est peut-être inadapté.", good: false)
            case .failed(let why): state = .said("\(why)", good: false)
            }
        }
    }
}

/// A setting that is ours until its owner picks another.
private struct Option<Value: Hashable>: View {
    let title: LocalizedStringKey
    @Binding var choice: Value?
    let choices: [(value: Value, name: String)]
    var body: some View {
        HStack {
            Text(title).font(.body.weight(.medium)).frame(maxWidth: .infinity, alignment: .leading).accessibilityHidden(true)
            Picker(title, selection: $choice) {
                Text("Automatique").tag(Value?.none)
                ForEach(choices, id: \.value) { Text($0.name).tag(Value?.some($0.value)) }
            }
            .labelsHidden().pickerStyle(.menu).tint(choice == nil ? FlightPalette.detail : FlightPalette.action)
        }
        .frame(minHeight: 54)
    }
}

private struct Words: View {
    @Binding var text: String
    let prompt: String
    var code = false
    let id: String
    var body: some View {
        TextField(prompt, text: $text, axis: .vertical).lineLimit(2...8)
            .font(code ? .callout.monospaced() : .body)
            .textInputAutocapitalization(code ? .never : .sentences).autocorrectionDisabled(code)
            .keyboardType(code ? .asciiCapable : .default)
            .padding(.vertical, 14).accessibilityIdentifier(id)
    }
}
