import Foundation

@main struct VoiceOnsetChecks {
    static func main() throws {
        var voice = VoiceOnset()
        let quiet = try voice.accept([0, 0.002])
        precondition(quiet == nil && !voice.started)
        let first = try voice.accept([-0.3])
        precondition(first == [0, 0.002, -0.3] && voice.started)
        let pause = try voice.accept([0, 0])
        precondition(pause == [0, 0])
        var silent = VoiceOnset()
        do {
            _ = try silent.accept(Array(repeating: 0.0066, count: 24_000))
            fatalError("near-silent stream was accepted")
        } catch VoiceOnset.Failure.silent {}
        do {
            _ = try voice.accept([.nan])
            fatalError("non-finite sample was accepted")
        } catch VoiceOnset.Failure.invalid {}
        print("Passed voice onset, pauses, near-silence and invalid samples")
    }
}
