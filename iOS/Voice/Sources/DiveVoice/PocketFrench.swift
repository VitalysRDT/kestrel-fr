import FluidAudio
import Foundation

/// One model for every French voice. Voice conditioning changes between utterances.
public actor PocketFrench {
    public static let speakers = [
        ("estelle", "Estelle"), ("azelma", "Azelma"), ("cosette", "Cosette"),
        ("eponine", "Éponine"), ("fantine", "Fantine"), ("javert", "Javert"),
        ("jean", "Jean"), ("marius", "Marius")
    ].map { ReplyVoice.Speaker(id: "pocket_" + $0.0, name: $0.1, about: "Pocket TTS") }

    private let folder: URL
    private var loading: Task<PocketTtsManager, Error>?

    public init(_ folder: URL) { self.folder = folder }

    private func manager() async throws -> PocketTtsManager {
        if let loading { return try await loading.value }
        guard VoiceFiles.complete(.pocketFrench, in: folder.appending(path: "Models")) else {
            throw VoiceFiles.Problem.damaged
        }
        let task = Task { [folder] in
            let manager = PocketTtsManager(defaultVoice: "estelle", language: .french24L,
                directory: folder, placement: .ane,
                computeUnits: .init(conditioner: .cpuAndNeuralEngine, flowDecoder: .cpuAndNeuralEngine))
            try await manager.initialize()
            return manager
        }
        loading = task
        do { return try await task.value }
        catch { loading = nil; throw error }
    }

    public func warm() async throws { _ = try await manager() }

    public func sound(_ text: String, speaker: String) async throws -> AsyncThrowingStream<[Float], Error> {
        guard Self.speakers.contains(where: { $0.id == speaker }) else { throw VoiceFiles.Problem.damaged }
        let model = try await manager()
        try Task.checkCancellation()
        let frames = try await model.synthesizeStreaming(text: SpokenText.plain(text),
                                                         voice: String(speaker.dropFirst("pocket_".count)))
        return AsyncThrowingStream { feed in
            let work = Task {
                do {
                    var onset = VoiceOnset()
                    for try await frame in frames {
                        try Task.checkCancellation()
                        if let samples = try onset.accept(frame.samples) { feed.yield(samples) }
                    }
                    guard onset.started else { throw VoiceFiles.Problem.damaged }
                    feed.finish()
                } catch { feed.finish(throwing: error) }
            }
            feed.onTermination = { _ in work.cancel() }
        }
    }
}
