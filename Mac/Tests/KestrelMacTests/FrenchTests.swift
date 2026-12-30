import Foundation
import AVFoundation
import Testing
@testable import KestrelMac

@MainActor struct FrenchTests {
    @Test func frenchCommands() {
        #expect(MacEarsEnd.hanging("Ouvre Safari et"))
        #expect(!MacEarsEnd.hanging("Ouvre Safari"))
        #expect(MacVoice.language(of: "OK") == "fr")
        if case .browserKeys(let chord) = MacCommand.read("Nouvel onglet") {
            #expect(chord == "cmd+t")
        } else { Issue.record("Commande de navigateur absente") }
    }

    // Optional on-device round trip. No microphone, playback or app control.
    @Test func frenchAudio() async throws {
        guard let output = ProcessInfo.processInfo.environment["KESTREL_FR_SAMPLE"] else { return }
        let folder = URL.applicationSupportDirectory.appending(path: "Kestrel/Voices")
        let store = VoiceStore(defaults: UserDefaults(suiteName: "Sample.\(UUID())")!, folder: folder)
        let phrase = "Ouvre Safari et cherche les horaires des trains pour Nantes demain matin."
        let stream = await store.synthesize(phrase, language: "fr")
        var data = [Float]()
        for try await piece in try #require(stream) { data.append(contentsOf: piece) }
        #expect(data.count > 24000 && data.allSatisfy(\.isFinite))
        let url = URL(fileURLWithPath: output)
        do {
            let format = AVAudioFormat(standardFormatWithSampleRate: store.sampleRate, channels: 1)!
            let audio = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: AVAudioFrameCount(data.count))!
            audio.frameLength = audio.frameCapacity
            data.withUnsafeBufferPointer { audio.floatChannelData![0].update(from: $0.baseAddress!, count: data.count) }
            let file = try AVAudioFile(forWriting: url, settings: format.settings)
            try file.write(from: audio)
        }
        print("Siwis · \(data.count) échantillons")
        let ears = MacEars()
        defer { ears.close() }
        let transcript = try await ears.openWithoutMicrophone()
        let input = Task { try await ears.feed(audioFile: url) }
        let timeout = Task { try await Task.sleep(for: .seconds(18)); ears.close() }
        defer { input.cancel(); timeout.cancel() }
        var text = ""
        for try await part in transcript where part.final {
            text = part.text.lowercased()
            print("Dictée : " + text)
            if !text.isEmpty { break }
        }
        #expect(text.contains("safari") && text.contains("train") && text.contains("demain"))
    }
}
