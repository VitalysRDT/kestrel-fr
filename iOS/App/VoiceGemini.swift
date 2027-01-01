import Foundation

/// OpenRouter speech returns mono signed little-endian PCM at the player's 24 kHz.
enum VoiceGemini {
    static let voices = [
        "Zephyr", "Puck", "Charon", "Kore", "Fenrir", "Leda", "Orus", "Aoede",
        "Callirrhoe", "Autonoe", "Enceladus", "Iapetus", "Umbriel", "Algieba",
        "Despina", "Erinome", "Algenib", "Rasalgethi", "Laomedeia", "Achernar",
        "Alnilam", "Schedar", "Gacrux", "Pulcherrima", "Achird", "Zubenelgenubi",
        "Vindemiatrix", "Sadachbia", "Sadaltager", "Sulafat"
    ]
    enum Failure: Error {
        case key, credit, limit, service, audio
        var note: String {
            switch self {
            case .key: "Vérifiez votre clé OpenRouter."
            case .credit: "Crédit OpenRouter insuffisant."
            case .limit: "Limite OpenRouter atteinte."
            case .service: "Gemini TTS indisponible."
            case .audio: "Extrait Gemini inutilisable."
            }
        }
    }

    static func request(text: String, voice: String, key: String) throws -> URLRequest {
        guard !key.isEmpty else { throw Failure.key }
        guard voices.contains(voice), !text.isEmpty else { throw Failure.service }
        var request = URLRequest(url: URL(string: "https://openrouter.ai/api/v1/audio/speech")!, timeoutInterval: 15)
        request.httpMethod = "POST"
        request.setValue("Bearer " + key, forHTTPHeaderField: "Authorization")
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.setValue("Kestrel FR", forHTTPHeaderField: "X-Title")
        request.httpBody = try JSONEncoder().encode([
            "model": "google/gemini-3.8-flash-tts", "voice": voice, "input": text,
            "response_format": "pcm",
            "instructions": "Lis fidèlement le texte en français de France, d’une voix naturelle et chaleureuse, sans ajouter de commentaire."
        ])
        return request
    }

    static func validate(_ response: URLResponse) throws {
        switch (response as? HTTPURLResponse)?.statusCode {
        case 200: break
        case 401, 403: throw Failure.key
        case 402: throw Failure.credit
        case 429: throw Failure.limit
        default: throw Failure.service
        }
        let type = response.mimeType ?? ""
        guard ["audio/pcm", "audio/l16", "audio/raw", "audio/x-pcm", "application/octet-stream"].contains(type.lowercased()) else {
            throw Failure.audio
        }
    }

    static func stream(text: String, voice: String, key: String,
                       configuration: URLSessionConfiguration = .ephemeral) -> AsyncThrowingStream<[Float], Error> {
        AsyncThrowingStream { output in
            let task = Task.detached(priority: .userInitiated) {
                let session = URLSession(configuration: configuration)
                defer { session.invalidateAndCancel() }
                do {
                    try Task.checkCancellation()
                    let request = try request(text: text, voice: voice, key: key)
                    let (bytes, response) = try await session.bytes(for: request)
                    try validate(response)
                    var low: UInt8?, buffer = [Float](), audible = false, count = 0
                    for try await byte in bytes {
                        if let first = low {
                            low = nil
                            let value = Float(Int16(bitPattern: UInt16(first) | UInt16(byte) << 8)) / 32768
                            buffer.append(value)
                            count += 1
                            if abs(value) > 0.001 { audible = true }
                            if buffer.count >= 3840 {
                                try Task.checkCancellation()
                                if audible { output.yield(buffer); buffer.removeAll(keepingCapacity: true) }
                                else if count >= 48_000 { throw Failure.audio }
                            }
                        } else { low = byte }
                    }
                    guard low == nil, audible, count >= 240 else { throw Failure.audio }
                    if !buffer.isEmpty { output.yield(buffer) }
                    output.finish()
                } catch { output.finish(throwing: error) }
            }
            output.onTermination = { _ in task.cancel() }
        }
    }
}
