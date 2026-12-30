import SwiftUI
import UIKit

/// The second way in: models its owner picks, paid for through OpenRouter.
struct RouterPage: View {
    let connect: () -> Void
    /// Says what was wrong with the key, or nothing once it is saved.
    let paste: (String) async -> String?
    let close: () -> Void
    @State private var trouble: String?
    @State private var checking = false

    var body: some View {
        FlightPage(title: "OpenRouter", id: "router.done", close: close) {
            VStack(alignment: .leading, spacing: 8) {
                Text("Choisir vos modèles").font(FlightFont.serif(32)).tracking(-0.4).accessibilityAddTraits(.isHeader)
                Text("Expérimental. Aucun abonnement ChatGPT requis.")
                    .foregroundStyle(FlightPalette.detail).lineSpacing(3)
            }
            .fixedSize(horizontal: false, vertical: true)
            FlightSection {
                FlightRow(title: "Paiement à l’usage", note: "Environ 7 ¢ par demande, 22 ¢ par heure. 1 $ pour commencer.")
                FlightRow(title: "Données partagées", note: "ElevenLabs reçoit votre voix. Votre modèle voit votre écran.")
            }
        } bottom: {
            VStack(spacing: 6) {
                if let trouble {
                    Text(trouble).font(.subheadline.weight(.medium)).multilineTextAlignment(.center).padding(.bottom, 4)
                        .accessibilityIdentifier("router.trouble")
                }
                Button("Connecter OpenRouter", action: connect).buttonStyle(FlightButton()).accessibilityIdentifier("router.connect")
                Button(checking ? "Vérification…" : "Coller une clé", action: add).buttonStyle(FlightTextButton()).disabled(checking)
                    .accessibilityIdentifier("router.paste")
            }
            .frame(maxWidth: 370).frame(maxWidth: .infinity).padding(.horizontal, 24).padding(.top, 8).padding(.bottom, 6)
        }
    }
    private func add() {
        guard let key = UIPasteboard.general.string?.trimmingCharacters(in: .whitespacesAndNewlines), key.hasPrefix("sk-or-") else {
            trouble = "Copier une clé"
            return
        }
        checking = true
        trouble = nil
        Task {
            trouble = await paste(key)
            checking = false
        }
    }
}
