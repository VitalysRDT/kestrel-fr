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
        didSet { UserDefaults.standard.set(speaker, forKey: SpeechChoice.speaker); preview() }
    }
    @ObservationIgnored private var sample: Task<Void, Never>?

    #if canImport(DiveVoice)
    static let speakers = ReplyVoice.frenchSpeakers.map { (id: $0.id, name: $0.name, about: $0.about) }
    @ObservationIgnored private let folder = URL.applicationSupportDirectory.appending(path: "BetterVoice")
    /// There while the voice gets ready. Still there at launch, the app ended meanwhile.
    @ObservationIgnored private lazy var trying = folder.appending(path: "trying")
    @ObservationIgnored private lazy var voice = ReplyVoice(folder)
    /// Closing the app or installing a new one ends it too, so once says nothing.
    @ObservationIgnored private var strikes = UserDefaults.standard.integer(forKey: SpeechChoice.strikes) {
        didSet { UserDefaults.standard.set(strikes, forKey: SpeechChoice.strikes) }
    }
    private var trusted: Bool { strikes < 3 }

    private init() {
        if FileManager.default.fileExists(atPath: trying.path) {
            try? FileManager.default.removeItem(at: trying)
            strikes += 1
        }
        try? VoiceFiles.installFrench(in: folder)
        if VoiceFiles.complete(.french, in: folder) { state = .ready }
    }
    private func fetch(_ progress: @escaping @Sendable (Double) -> Void) async throws {
        try await VoiceFiles.download(.french, to: folder, progress: progress)
    }
    func reads(_ language: String) -> Bool {
        guard trusted, let pack = ReplyVoice.pack(for: language) else { return false }
        return pack == .french ? state == .ready : VoiceFiles.complete(pack, in: folder)
    }
    /// Load it before the first answer needs it.
    func warm() {
        guard reads("fr") else { get(); return }
        Task { await ready() }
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
        guard reads(language) else { return nil }
        if language == "fr" { guard await ready() else { return nil } }
        return try? await voice.sound(for: text, language: language, speaker: speaker)
    }
    /// Turned on again, it gets another chance.
    func forgive() { if strikes > 0 { strikes = 0 } }
    /// Lets its owner hear the one they picked. Never during a call.
    private func preview() {
        sample?.cancel()
        guard ControlHost.live.phase == .idle, reads("fr") else { return }
        sample = Task {
            guard let pieces = await sound(for: "Bonjour, je suis Kestrel. Comment puis-je vous aider aujourd’hui ?", language: "fr"),
                  let format = AVAudioFormat(standardFormatWithSampleRate: ReplyVoice.sampleRate, channels: 1) else { return }
            var all = [Float]()
            do { for try await piece in pieces { all += piece } } catch { return }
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
            } catch { engine.stop(); return }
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
    private func preview() {}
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
        switch state {
        case .loading(let part): "Chargement de la voix… \(Int(part * 100)) %"
        case .failed: "Voix système française en attendant Siwis."
        default: "Voix française locale"
        }
    }
}
