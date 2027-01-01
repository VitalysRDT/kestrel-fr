// Kestrel FR · français de France.
import AVFAudio
import Foundation
import Observation
#if canImport(DiveVoice)
import DiveVoice
#endif

/// The voice for spoken replies. It's fetched once, when they are turned on, and
/// then works on the phone alone. Until then the phone's own voice speaks.
@MainActor @Observable final class BetterVoice {
    static let shared = BetterVoice()
    enum State: Equatable { case none, loading(Double), ready, failed }
    private(set) var state = State.none
    /// Voix française et débit.
    var speaker = BetterVoice.speakers.first { $0.id == UserDefaults.standard.string(forKey: SpeechChoice.speaker) }?.id ?? BetterVoice.speakers[0].id {
        didSet {
            UserDefaults.standard.set(speaker, forKey: SpeechChoice.speaker)
            stopPreview()
            message = nil
        }
    }
    @ObservationIgnored private var sample: Task<Void, Never>?

    private(set) var previewing = false
    private(set) var message: String?
    private(set) var installed = false
    private(set) var progress: Double?
    private var transfer: Task<Void, Never>?
    var online = UserDefaults.standard.bool(forKey: "flight.geminiSpeech") {
        didSet {
            UserDefaults.standard.set(online, forKey: "flight.geminiSpeech")
            stopPreview()
            message = nil
        }
    }
    var studio = UserDefaults.standard.string(forKey: "flight.geminiVoice") ?? "Kore" {
        didSet {
            UserDefaults.standard.set(studio, forKey: "flight.geminiVoice")
            stopPreview()
            message = nil
        }
    }
    var usesPocket: Bool { speaker.hasPrefix("pocket_") }
    func stopPreview() {
        sample?.cancel()
        sample = nil
        previewing = false
    }

    #if canImport(DiveVoice)
    static let speakers = (PocketFrench.speakers + ReplyVoice.frenchSpeakers).map { (id: $0.id, name: $0.name, about: $0.about) }
    @ObservationIgnored private let folder = URL.applicationSupportDirectory.appending(path: "BetterVoice")
    @ObservationIgnored private lazy var pocket = PocketFrench(folder)
    private var models: URL { folder.appending(path: "Models") }

    func downloadPocket() {
        if let transfer { transfer.cancel(); return }
        progress = 0
        message = nil
        transfer = Task {
            defer { transfer = nil; progress = nil }
            do {
                try await VoiceFiles.download(.pocketFrench, to: models) { value in
                    Task { @MainActor in
                        if let old = BetterVoice.shared.progress { BetterVoice.shared.progress = max(old, value) }
                    }
                }
                try Task.checkCancellation()
                installed = VoiceFiles.complete(.pocketFrench, in: models)
                if installed {
                    UserDefaults.standard.set(true, forKey: "flight.pocket63")
                    speaker = "pocket_estelle"
                }
            } catch {
                message = Task.isCancelled ? "Téléchargement interrompu." : "Téléchargement incomplet. Réessayez en Wi-Fi."
            }
        }
    }
    /// There while the voice gets ready. Still there at launch, the app ended meanwhile.
    @ObservationIgnored private lazy var trying = folder.appending(path: "trying")
    @ObservationIgnored private lazy var voice = ReplyVoice(folder)
    /// Closing the app or installing a new one ends it too, so once says nothing.
    @ObservationIgnored private var strikes = UserDefaults.standard.integer(forKey: SpeechChoice.strikes) {
        didSet {
            UserDefaults.standard.set(strikes, forKey: SpeechChoice.strikes) }
    }
    private var trusted: Bool { strikes < 3 }

    private init() {
        if FileManager.default.fileExists(atPath: trying.path) {
            try? FileManager.default.removeItem(at: trying)
            strikes += 1
        }
        installed = VoiceFiles.complete(.pocketFrench, in: models)
        if installed {
            var directory = models
            var values = URLResourceValues()
            values.isExcludedFromBackup = true
            try? directory.setResourceValues(values)
            if !UserDefaults.standard.bool(forKey: "flight.pocket63") {
                speaker = "pocket_estelle"
                UserDefaults.standard.set(speaker, forKey: SpeechChoice.speaker)
                UserDefaults.standard.set(true, forKey: "flight.pocket63")
            }
        } else if usesPocket { speaker = "ff_siwis" }
        try? VoiceFiles.installFrench(in: folder)
        if VoiceFiles.complete(.french, in: folder) { state = .ready }
    }
    private func fetch(_ progress: @escaping @Sendable (Double) -> Void) async throws {
        try await VoiceFiles.download(.french, to: folder, progress: progress)
    }
    func reads(_ language: String) -> Bool {
        if language == "fr", online || (usesPocket && installed) { return true }
        return siwisOrOtherPack(language)
    }
    private func siwisOrOtherPack(_ language: String) -> Bool {
        guard trusted, let pack = ReplyVoice.pack(for: language) else { return false }
        return pack == .french ? state == .ready : VoiceFiles.complete(pack, in: folder)
    }
    /// Load it before the first answer needs it.
    func warm() {
        guard reads("fr") else { get(); return }
        stopPreview()
        guard !online else { return }
        Task {
            if usesPocket && installed { try? await pocket.warm() }
            else { await ready() }
        }
    }
    @discardableResult private func ready() async -> Bool {
        FileManager.default.createFile(atPath: trying.path, contents: nil)
        defer { try? FileManager.default.removeItem(at: trying) }
        do { try await voice.prepareFrench() } catch { return false }
        if strikes > 0 { strikes = 0 }
        return true
    }
    /// The sound as it is made. Nil when it can't, and the phone's own voice should.
    func sound(for text: String, language: String) async -> AsyncThrowingStream<[Float], Error>? {
        guard online && language == "fr" else { return await localSound(for: text, language: language) }
        let selected = studio
        message = nil
        return AsyncThrowingStream { feed in
            let work = Task { @MainActor in
                var started = false
                do {
                    try Task.checkCancellation()
                    guard online, let key = RouterVault.read() else { throw VoiceGemini.Failure.key }
                    for try await samples in VoiceGemini.stream(text: text, voice: selected, key: key) {
                        try Task.checkCancellation()
                        guard online else { throw CancellationError() }
                        started = true
                        feed.yield(samples)
                    }
                    feed.finish()
                } catch {
                    guard !Task.isCancelled else { feed.finish(); return }
                    let reason = (error as? VoiceGemini.Failure)?.note ?? "Connexion à OpenRouter interrompue."
                    guard !started else {
                        message = reason
                        feed.finish(throwing: error)
                        return
                    }
                    message = reason + " Lecture locale."
                    do {
                        guard let backup = await localSound(for: text, language: language) else { throw error }
                        for try await samples in backup {
                            try Task.checkCancellation()
                            feed.yield(samples)
                        }
                        feed.finish()
                    } catch { feed.finish(throwing: error) }
                }
            }
            feed.onTermination = { _ in work.cancel() }
        }
    }

    private func localSound(for text: String, language: String) async -> AsyncThrowingStream<[Float], Error>? {
        if language == "fr", usesPocket, installed {
            let selected = speaker
            return AsyncThrowingStream { feed in
                let work = Task { @MainActor in
                    var started = false
                    do {
                        for try await piece in try await pocket.sound(text, speaker: selected) {
                            try Task.checkCancellation()
                            started = true
                            feed.yield(piece)
                        }
                        feed.finish()
                    } catch {
                        guard !Task.isCancelled else { feed.finish(); return }
                        // Don't repeat a phrase that has already started playing.
                        guard !started else { feed.finish(throwing: error); return }
                        message = "Pocket TTS indisponible. Siwis prend le relais."
                        do {
                            guard siwisOrOtherPack("fr"), await ready() else { throw VoiceFiles.Problem.damaged }
                            for try await piece in try await voice.sound(for: text, language: "fr", speaker: "ff_siwis") {
                                try Task.checkCancellation()
                                feed.yield(piece)
                            }
                            feed.finish()
                        } catch { feed.finish(throwing: error) }
                    }
                }
                feed.onTermination = { _ in work.cancel() }
            }
        }
        guard reads(language) else { return nil }
        if language == "fr" { guard await ready() else { return nil } }
        return try? await voice.sound(for: text, language: language, speaker: language == "en" ? "en_us_Zoey" : speaker)
    }
    /// Turned on again, it gets another chance.
    func forgive() { if strikes > 0 { strikes = 0 } }
    /// Lets its owner hear the one they picked. Never during a call.
    func preview() {
        if previewing { stopPreview(); return }
        guard ControlHost.live.phase == .idle else { message = "Préécoute disponible hors appel."; return }
        message = nil
        previewing = true
        sample = Task {
            defer { if !Task.isCancelled { previewing = false; sample = nil } }
            guard let pieces = await sound(for: "Bonjour, je suis Kestrel. Comment allez-vous ?", language: "fr"),
                  let format = AVAudioFormat(standardFormatWithSampleRate: ReplyVoice.sampleRate, channels: 1) else { message = "Préécoute indisponible."; return }
            var all = [Float]()
            do { for try await piece in pieces { all += piece } }
            catch { if !Task.isCancelled { message = "Préécoute indisponible." }; return }
            guard !Task.isCancelled, !all.isEmpty, ControlHost.live.phase == .idle,
                  let buffer = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: AVAudioFrameCount(all.count)) else { return }
            buffer.frameLength = buffer.frameCapacity
            all.withUnsafeBufferPointer { buffer.floatChannelData![0].update(from: $0.baseAddress!, count: all.count) }
            let session = AVAudioSession.sharedInstance(), engine = AVAudioEngine(), player = AVAudioPlayerNode()
            do {
                try session.setCategory(.playback, mode: .default, options: [.mixWithOthers])
                try session.setActive(true)
                engine.attach(player)
                try engine.connectNode(player, to: engine.mainMixerNode, format: format)
                try engine.start()
                try player.playAudio()
            } catch { engine.stop(); message = "Lecture impossible."; return }
            player.scheduleBuffer(buffer, completionHandler: nil)
            try? await Task.sleep(for: .seconds(Double(all.count) / ReplyVoice.sampleRate + 0.2))
            engine.stop()
        }
    }
    #else
    static let speakers = [(id: "a", name: "Zoey", about: "Américain, enjoué"), (id: "b", name: "Hugh", about: "Britannique, doux")]
    private var trusted: Bool { true }
    private init() {}
    func forgive() {}
    private func warm() {}
    func preview() {}
    func downloadPocket() {}
    private func fetch(_ progress: @escaping @Sendable (Double) -> Void) async throws {
        for step in 1...10 { try await Task.sleep(for: .milliseconds(150)); progress(Double(step) / 10) }
    }
    #endif

    /// Safe to call any time. It picks up where an earlier try stopped.
    func get() {
        guard trusted, state == .none || state == .failed else { return }
        state = .loading(0)
        Task {
            do {
                try await fetch { part in
                    Task { @MainActor in if case .loading = BetterVoice.shared.state { BetterVoice.shared.state = part < 1 ? .loading(part) : .ready } }
                }
                state = .ready
                warm()
            } catch { state = .failed }
        }
    }
    var note: String {
        if online { return "Gemini 3.8 Flash TTS · OpenRouter" }
        return switch state {
        case .loading(let part): "Chargement de la voix… \(Int(part * 100)) %"
        case .failed: "Voix système française en attendant Siwis."
        default: "Voix française locale"
        }
    }
}
