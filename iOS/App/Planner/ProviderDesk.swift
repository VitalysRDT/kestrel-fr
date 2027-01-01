import Foundation

/// What the settings page can do with a service. Interface tests replace this
/// file, so the page never touches a real key or network there.
@MainActor enum ProviderDesk {
    static func ready(_ kind: ProviderKind) -> Bool { ProviderVault.ready(kind) }
    /// Says what was wrong, or nothing once it is saved.
    static func save(_ text: String, for kind: ProviderKind, sharedMemory: Bool = false) async -> String? {
        do {
            if kind == .mac {
                let link = try MacPair(text)
                let pair: MacPair
                do { pair = try await link.traded(id: device, name: DeviceForm.name) } catch {
                    return switch (error as? ProviderFault)?.kind {
                    case .key: "Code expiré ou déjà utilisé. Affichez un nouveau code sur votre ordinateur."
                    case .busy: "L’ordinateur est occupé ou a atteint sa limite d’appareils. Vous pouvez en retirer un."
                    default: link.away == nil ? "Ordinateur inaccessible. Vérifiez que Kestrel est ouvert et connecté au même Wi-Fi." : "Ordinateur inaccessible. Vérifiez qu’il est allumé, connecté et que Kestrel est ouvert."
                    }
                }
                // The code is spent now, so this is kept whatever comes next.
                try ProviderVault.write(try JSONEncoder().encode(pair), kind.rawValue)
                if sharedMemory, (try? await SharedMemory.ask(.init(), through: pair))?.on != true {
                    return "Connexion établie. Activez la mémoire partagée dans les réglages de Kestrel sur l’ordinateur."
                }
            } else { try ProviderVault.save(text, for: kind) }
            return nil
        } catch { return (error as? GlideError)?.message ?? "Enregistrement impossible." }
    }
    /// So pairing again replaces this device on the computer's list instead of adding another.
    private static var device: String {
        if let id = UserDefaults.standard.string(forKey: "computer.device") { return id }
        let id = UUID().uuidString
        UserDefaults.standard.set(id, forKey: "computer.device")
        return id
    }
    /// Where a link leads, or nothing when it isn’t one of ours.
    static func address(of link: String) -> String? { (try? MacPair(link))?.host }
    static func remove(_ kind: ProviderKind) -> String? {
        do { try ProviderVault.remove(kind); return nil } catch { return (error as? GlideError)?.message ?? "Suppression impossible." }
    }
    /// The saved facts, or why there are none to show.
    static func memory() async -> (facts: [MemoryFact], note: String?) {
        let notes = SharedMemory.phone
        await notes.sync()
        let note: String? = switch notes.state {
        case .off: "Activez la mémoire partagée dans les réglages de Kestrel sur l’ordinateur."
        case .unreachable, .unknown: "Ordinateur inaccessible. Voici la copie sur cet \(DeviceForm.name)."
        case .on, .unpaired: nil
        }
        return (notes.facts, note)
    }
    static func forget(_ id: String) async { _ = await SharedMemory.phone.forget(id) }
    static func models(_ kind: ProviderKind) async -> [ModelChoice] {
        let list = (try? await ModelLine.choices(kind)) ?? []
        ModelChoice.keep(list, kind)
        return list.isEmpty ? ModelChoice.known(kind) : list
    }
    /// Who is signed in on the Mac. The last answer stays when it can't be reached.
    static func accounts() async -> MacAccounts {
        guard let pair = MacPair.saved else { return MacAccounts() }
        do {
            for try await answer in MacLink.ask(pair, kind: "accounts", nil, model: "", effort: nil) {
                if case .accounts(let list) = answer, !list.isEmpty { MacAccounts.saved.known = list }
            }
        } catch {}
        return .saved
    }
    /// One real question with a small picture, timed.
    static func test(_ kind: ProviderKind) async -> String {
        var book = ProviderBook.saved
        book.chosen = kind
        book.backup = nil
        let line = ModelLine(book), start = ContinuousClock.now
        defer { line.close() }
        var reader = PlanReader(), first: Duration?
        do {
            let turn = ModelTurn(rules: PlanPrompt.rules(), messages: [.init(owner: true, "The owner says: tap the 6\nThe screen now:", image: ProviderPicture.keypad())])
            for try await text in line.ask(turn) {
                for raw in reader.add(text) {
                    first = first ?? ContinuousClock.now - start
                    guard case .tap(let target) = try PlanStep.read(raw).act, let spot = target.spot else { return "Le modèle a répondu sans effectuer d’appui." }
                    return ProviderPicture.six.contains(spot) ? String(format: "Test réussi. Première étape après %.1f s.", first! / .seconds(1)) : "Le modèle a répondu mais a manqué la cible."
                }
            }
            return "Le modèle a répondu sans proposer de plan."
        } catch { return PlanCall.explain(error as? ProviderFault ?? ProviderFault(kind: .service, code: "test"), kind).message }
    }
}

extension SkillDesk {
    /// What a bridge that is too old for skills says is no answer.
    nonisolated static func exchange(_ words: String, through pair: MacPair) async throws -> String {
        let turn = ModelTurn(rules: "", messages: [.init(owner: true, words)])
        for try await answer in MacLink.ask(pair, kind: "skills", turn, model: "", effort: nil) { if case .text(let json) = answer { return json } }
        throw ProviderFault(kind: .service, code: "skills")
    }
    /// The one copy on this iPhone or iPad. iOS doesn't say which version an app has, so its own stands in.
    static let phone = SkillDesk(platform: DeviceForm.pad ? "ipad" : "iphone", file: .applicationSupportDirectory.appending(path: "skills.json"),
                                 version: { _ in "\(ProcessInfo.processInfo.operatingSystemVersion.majorVersion)" }) { words in
        guard let pair = MacPair.saved else { return nil }
        return try await exchange(words, through: pair)
    }
    /// On a line of its own, so it never waits for a call or ends with one.
    func reviewAll(_ book: ProviderBook = .saved) {
        guard waiting > 0 else { return }
        let line = ModelLine(book)
        review { line.ask($0) }
        Task { await reviewed(); line.retire() }
    }
}

extension SharedMemory {
    /// The one copy on this iPhone or iPad, for calls and for Settings.
    static let phone = SharedMemory(file: .applicationSupportDirectory.appending(path: "memory.json")) { ask in
        guard let pair = MacPair.saved else { return nil }
        return try await SharedMemory.ask(ask, through: pair)
    }
}
