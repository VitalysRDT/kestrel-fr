import Foundation

private final class MockSpeech: URLProtocol {
    static var status = 200
    static var type = "audio/pcm"
    static var data = Data()
    override class func canInit(with request: URLRequest) -> Bool { true }
    override class func canonicalRequest(for request: URLRequest) -> URLRequest { request }
    override func startLoading() {
        let response = HTTPURLResponse(url: request.url!, statusCode: Self.status, httpVersion: nil,
                                      headerFields: ["Content-Type": Self.type])!
        client?.urlProtocol(self, didReceive: response, cacheStoragePolicy: .notAllowed)
        client?.urlProtocol(self, didLoad: Self.data.prefix(1))
        client?.urlProtocol(self, didLoad: Self.data.dropFirst())
        client?.urlProtocolDidFinishLoading(self)
    }
    override func stopLoading() {}
}

@main struct SpeechChecks {
    static func audio() async throws -> [Float] {
        let config = URLSessionConfiguration.ephemeral
        config.protocolClasses = [MockSpeech.self]
        var result = [Float]()
        for try await part in VoiceGemini.stream(text: "Bonjour", voice: "Kore", key: "fake", configuration: config) {
            result += part
        }
        return result
    }

    static func main() async throws {
        precondition(Set(VoiceGemini.voices).count == 30)
        for name in VoiceGemini.voices {
            let req = try VoiceGemini.request(text: "Ça va ?", voice: name, key: "fake")
            precondition(req.url?.absoluteString == "https://openrouter.ai/api/v1/audio/speech")
            precondition(req.httpMethod == "POST" && req.value(forHTTPHeaderField: "Authorization") == "Bearer fake")
            let body = try JSONDecoder().decode([String:String].self, from: req.httpBody!)
            precondition(body["model"] == "google/gemini-3.8-flash-tts" && body["input"] == "Ça va ?")
            precondition(body["voice"] == name && body["response_format"] == "pcm" && !body.values.contains("fake"))
        }
        do { _ = try VoiceGemini.request(text: "x", voice: "Kore", key: ""); fatalError() }
        catch VoiceGemini.Failure.key {}
        MockSpeech.data = Data(Array(repeating: [UInt8(0),128,0,64], count: 2048).joined())
        let result = try await audio()
        precondition(result.count == 4096 && result.first == -1 && result.last == 0.5)
        for status in [401, 402, 403, 429, 500] {
            MockSpeech.status = status
            do { _ = try await audio(); fatalError() } catch is VoiceGemini.Failure {}
        }
        MockSpeech.status = 200
        MockSpeech.type = "application/json"
        do { _ = try await audio(); fatalError() } catch VoiceGemini.Failure.audio {}
        MockSpeech.type = "audio/pcm"
        for data in [Data(), Data(count: 96000), Data([0, 1, 2])] {
            MockSpeech.data = data
            do { _ = try await audio(); fatalError() } catch VoiceGemini.Failure.audio {}
        }
        print("Passed Gemini speech catalog, payload, PCM streaming, HTTP and invalid audio checks")
    }
}
