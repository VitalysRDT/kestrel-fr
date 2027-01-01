/// Don't commit to a stream until we have audible speech. A failed generation
/// can produce seconds of near-zero frames, preventing the backup from starting.
struct VoiceOnset {
    private var beginning: [Float] = []
    private(set) var started = false
    enum Failure: Error { case silent, invalid }

    mutating func accept(_ samples: [Float]) throws -> [Float]? {
        guard samples.allSatisfy({ $0.isFinite }) else { throw Failure.invalid }
        guard !samples.isEmpty else { return nil }
        if started { return samples }
        beginning += samples
        if samples.contains(where: { abs($0) >= 0.01 }) {
            started = true
            defer { beginning = [] }
            return beginning
        }
        guard beginning.count < 24_000 else { throw Failure.silent }
        return nil
    }
}
