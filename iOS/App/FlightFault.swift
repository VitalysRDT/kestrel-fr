import Foundation

/// A failure the owner can act on. The code is stable: it appears on screen, in
/// the copied report and in Docs/Troubleshooting.md. Never reuse a number.
struct FlightFault: Error, Equatable, Sendable {
    enum Fix: Equatable, Sendable { case retry, pair, prepare, appSettings, signIn, none }
    let code: Int
    let title: String
    /// What happened, in one or two sentences.
    let message: String
    /// What to do, in order. Shown as a numbered list.
    var steps: [String] = []
    var fix: Fix = .retry
    /// Fixed words and numbers for the report. Never device or account text.
    var trace: String? = nil

    var label: String { "MD-\(code)" }
    /// Often gone a moment later, so setup tries again by itself first. Nothing
    /// here needs the owner, repeats an input or writes to iOS without a check.
    var passes: Bool { [21, 22, 31, 35, 36, 37, 39, 42, 44, 45, 46, 49, 51, 60, 61, 64].contains(code) }
    /// Waits for something the owner does elsewhere. Coming back is the retry.
    var awaitsReturn: Bool { [24, 38, 40, 41, 52, 61].contains(code) }
    func traced(_ text: String) -> Self {
        var copy = self
        copy.trace = text
        return copy
    }
    static func == (a: Self, b: Self) -> Bool { a.code == b.code }
}
extension FlightFault: LocalizedError { var errorDescription: String? { message } }

extension FlightFault {
    // MARK: 10–19 Pairing
    static let localNetwork = Self(code: 10, title: "Autoriser le réseau local",
        message: "iOS empêche Kestrel de détecter cet iPhone.",
        steps: ["Touchez « Ouvrir les réglages » et activez Réseau local.",
                "Si cette option manque, ouvrez Réglages → Confidentialité et sécurité → Réseau local et activez Kestrel.",
                "Revenez ici et réessayez."], fix: .appSettings)
    static let pairWiFi = Self(code: 11, title: "Wi-Fi requis pour le jumelage",
        message: "Le jumelage iOS nécessite le Wi-Fi. Une connexion Internet n’est pas nécessaire.",
        steps: ["Désactivez le mode Avion et rejoignez un réseau Wi-Fi de confiance.",
                "Vous pouvez aussi utiliser le partage de connexion d’un autre téléphone.",
                "Touchez « Répéter le jumelage »."], fix: .pair)
    static let pairTimeout = Self(code: 12, title: "Délai de jumelage dépassé",
        message: "iOS n’a pas confirmé le jumelage dans le délai prévu.",
        steps: ["Touchez « Répéter le jumelage », puis ouvrez Réglages → Confidentialité et sécurité → Mode développeur.",
                "Si le mode développeur manque, attendez dix secondes, fermez Réglages depuis le sélecteur d’apps et rouvrez-le pendant le jumelage.",
                "Activez le mode développeur. Après le redémarrage, déverrouillez l’appareil, confirmez et recommencez le jumelage.",
                "Choisissez Kestrel et confirmez."], fix: .pair)
    static let pairDeclined = Self(code: 13, title: "Jumelage incomplet",
        message: "iOS a ouvert la connexion sans confirmer le jumelage.",
        steps: ["Touchez « Répéter le jumelage » et sélectionnez Kestrel dans Mode développeur.",
                "Après deux échecs, redémarrez votre iPhone."], fix: .pair)
    static let pairLocked = Self(code: 14, title: "Gardez votre iPhone déverrouillé",
        message: "Le téléphone s’est verrouillé avant la fin du jumelage.",
        steps: ["Déverrouillez votre iPhone et recommencez le jumelage."], fix: .pair)
    static let pairSaved = Self(code: 15, title: "Renouvelez le jumelage de cet iPhone",
        message: "Kestrel ne peut pas lire le jumelage enregistré.",
        steps: ["Déverrouillez votre iPhone et recommencez le jumelage."], fix: .pair)
    static let pairSetup = Self(code: 16, title: "Impossible de lancer le jumelage",
        message: "Kestrel ne peut pas ouvrir son service de jumelage.",
        steps: ["Fermez Kestrel depuis le sélecteur d’apps et rouvrez-le.",
                "Touchez « Répéter le jumelage ». En cas de nouvel échec, redémarrez votre iPhone."], fix: .pair)

    // MARK: 20–29 Local VPN
    static let vpnPermission = Self(code: 20, title: "Autorisez le VPN local",
        message: "iOS demande votre accord pour ajouter Kestrel Local. Ce VPN relie cet iPhone à lui-même.",
        steps: ["Touchez « Réessayer », puis « Autoriser », et saisissez votre code.",
                "L’administrateur d’un iPhone professionnel ou scolaire peut bloquer les VPN."])
    static let vpnStart = Self(code: 21, title: "Échec du démarrage du VPN local",
        message: "Un autre VPN ou une règle de connexion peut bloquer le démarrage.",
        steps: ["Dans Réglages → Général → VPN et gestion de l’appareil, déconnectez les autres VPN.",
                "Si un VPN se reconnecte, désactivez sa connexion à la demande.",
                "Touchez « Réessayer »."])
    static let vpnLost = Self(code: 22, title: "VPN local interrompu",
        message: "Kestrel Local a été désactivé pendant son utilisation. Un autre VPN s’est probablement reconnecté.",
        steps: ["Désactivez la connexion à la demande de votre autre VPN ou déconnectez-le provisoirement.",
                "Touchez « Réessayer »."])
    static let vpnStop = Self(code: 23, title: "Désactivez le VPN local",
        message: "Kestrel n’a pas pu confirmer l’arrêt de Kestrel Local.",
        steps: ["Dans Réglages → Général → VPN et gestion de l’appareil → VPN, désactivez Kestrel Local.",
                "Revenez ici et réessayez."])

    /// Only in builds signed with a free Apple account, which have no VPN of their own.
    static let borrowedVPN = Self(code: 24, title: "Activez Clash Mi",
        message: "Un compte Apple gratuit ne permet pas de signer le VPN de Kestrel. Cette version utilise l’app gratuite Clash Mi pour se connecter à cet iPhone.",
        steps: ["Téléchargez Clash Mi sur l’App Store.",
                "Ajoutez le profil Kestrel et choisissez « Built-in - no Overwrite ».",
                "Connectez-vous dans Clash Mi et autorisez le VPN.",
                "Revenez ici. Kestrel reprendra automatiquement."])

    // MARK: 30–39 Opening controls
    static let cellular = Self(code: 30, title: "Premier démarrage sans réseau mobile",
        message: "iOS refuse les nouvelles connexions de commande si seul le réseau mobile est disponible.",
        steps: ["Rejoignez un réseau Wi-Fi ou activez le mode Avion dans le centre de contrôle.",
                "Touchez « Réessayer » et attendez la connexion.",
                "Réactivez les données cellulaires à la demande de Kestrel. La session continuera."])
    static let notFound = Self(code: 31, title: "Commandes indisponibles",
        message: "Le service de commande iOS est indisponible sur cet iPhone.",
        steps: ["Vérifiez le mode développeur dans Réglages → Confidentialité et sécurité.",
                "Connectez-vous au Wi-Fi.",
                "Redémarrez votre iPhone pour relancer le service, déverrouillez-le et réessayez."])
    static let occupied = Self(code: 32, title: "Un autre VPN répond",
        message: "Un autre service a répondu à l’adresse utilisée par Kestrel pour joindre cet iPhone.",
        steps: ["Déconnectez les autres VPN, les proxys et les bloqueurs de publicité.",
                "Touchez « Réessayer ». Si le problème persiste, redémarrez votre iPhone."])
    static let pairingRejected = Self(code: 33, title: "Renouvelez le jumelage de cet iPhone",
        message: "iOS ne reconnaît plus ce jumelage. Cela peut arriver après une modification du code, une réinitialisation ou la suppression de Kestrel dans le mode développeur.",
        steps: ["Connectez-vous au Wi-Fi et touchez « Répéter le jumelage ».",
                "Choisissez Kestrel dans Réglages → Confidentialité et sécurité → Mode développeur."], fix: .pair)
    static let identity = Self(code: 34, title: "Identité de l’iPhone non confirmée",
        message: "L’appareil qui a répondu n’a pas pu confirmer son identité. Kestrel s’est arrêté sans rien envoyer.",
        steps: ["Déconnectez les autres VPN et réessayez.",
                "Si vous avez restauré ou remplacé cet iPhone, recommencez le jumelage."], fix: .pair)
    static let verification = Self(code: 35, title: "Vérification du jumelage bloquée",
        message: "iOS a cessé de répondre avant de confirmer le jumelage.",
        steps: ["Gardez le téléphone déverrouillé et touchez « Réessayer ».",
                "Après deux échecs, redémarrez votre iPhone.",
                "Si nécessaire, ouvrez les réglages de Kestrel et touchez « Répéter le jumelage »."])
    static let tunnel = Self(code: 36, title: "Connexion de commande bloquée",
        message: "iOS a reconnu cet iPhone sans terminer la connexion sécurisée. Kestrel a déjà réessayé.",
        steps: ["Redémarrez votre iPhone, déverrouillez-le et réessayez.",
                "Déconnectez les autres VPN.",
                "Si nécessaire, choisissez « Répéter le jumelage » dans les réglages de Kestrel."])
    static let services = Self(code: 37, title: "Les commandes iOS ne répondent pas",
        message: "La connexion sécurisée est ouverte, mais iOS n’a pas indiqué les services disponibles.",
        steps: ["Patientez quelques secondes et touchez « Réessayer ».", "Après deux échecs, redémarrez votre iPhone."])
    static let locked = Self(code: 38, title: "Déverrouillez votre iPhone",
        message: "iOS autorise les commandes uniquement lorsque le téléphone est déverrouillé.",
        steps: ["Déverrouillez votre iPhone et touchez « Réessayer »."])
    static let internalProblem = Self(code: 39, title: "Erreur dans Kestrel",
        message: "L’app n’a pas pu ouvrir la connexion.",
        steps: ["Fermez Kestrel depuis le sélecteur d’apps et rouvrez-le.",
                "Si le problème persiste, touchez « Détails » et envoyez le rapport."])

    // MARK: 40–59 Developer support
    static let developerMode = Self(code: 40, title: "Activez le mode développeur",
        message: "iOS exige le mode développeur pour ces commandes.",
        steps: ["Activez le mode développeur dans Réglages → Confidentialité et sécurité.",
                "Redémarrez, déverrouillez l’appareil, touchez « Activer » et saisissez votre code.",
                "Revenez ici et touchez « Réessayer »."])
    static let supportWiFi = Self(code: 41, title: "Connectez-vous au Wi-Fi",
        message: "La configuration nécessite un téléchargement unique de 20,5 Mo en Wi-Fi. Vous pourrez ensuite utiliser les données cellulaires.",
        steps: ["Choisissez un réseau Wi-Fi avec accès à Internet.", "Touchez « Réessayer »."], fix: .prepare)
    static let download = Self(code: 42, title: "Téléchargement incomplet",
        message: "Impossible de récupérer les fichiers Apple sur GitHub ou son miroir jsDelivr. Les fichiers déjà téléchargés sont conservés.",
        steps: ["Vérifiez que ce réseau Wi-Fi permet d’accéder à Internet.",
                "Si les deux sites sont bloqués, activez votre VPN habituel. Le téléchargement précède le démarrage du VPN local."],
        fix: .prepare)
    static let storage = Self(code: 43, title: "Libérez de l’espace",
        message: "Kestrel ne peut pas enregistrer les fichiers. Prévoyez environ 60 Mo.",
        steps: ["Consultez Réglages → Général → Stockage iPhone.", "Touchez « Réessayer »."], fix: .prepare)
    static let integrity = Self(code: 44, title: "Fichiers non conformes",
        message: "Un fichier ne correspond pas à celui attendu. Rien n’a été installé.",
        steps: ["Touchez « Réessayer » pour télécharger une nouvelle copie.",
                "Si le problème persiste, changez de réseau. Certains réseaux modifient les téléchargements."], fix: .prepare)
    static let request = Self(code: 45, title: "Demande de signature indisponible",
        message: "Le téléphone s’est arrêté avant la demande de validation des fichiers auprès d’Apple.",
        steps: ["Gardez le téléphone déverrouillé et touchez « Réessayer ».", "Après deux échecs, redémarrez votre iPhone."], fix: .prepare)
    static let apple = Self(code: 46, title: "Apple est injoignable",
        message: "Le serveur de signature d’Apple n’a pas répondu. Son accord est requis pour cet iPhone.",
        steps: ["Vérifiez que ce réseau Wi-Fi permet d’accéder à Internet.",
                "Vérifiez si un filtre de contenu ou un bloqueur DNS bloque gs.apple.com.",
                "Touchez « Réessayer »."], fix: .prepare)
    static let denied = Self(code: 47, title: "Version refusée par Apple",
        message: "Le serveur de signature d’Apple a refusé ces fichiers pour cet iPhone.",
        steps: ["Vérifiez si une mise à jour de Kestrel est disponible.",
                "Si vous utilisez une bêta d’iOS, la prise en charge peut arriver avec la prochaine version d’Apple."], fix: .prepare)
    static let install = Self(code: 48, title: "Échec de l’installation des commandes",
        message: "Apple a validé les fichiers, mais iOS n’a pas confirmé leur installation. Kestrel vérifiera leur état avant de réessayer.",
        steps: ["Touchez « Réessayer » pour vérifier l’installation.", "Si nécessaire, redémarrez votre iPhone et vérifiez à nouveau."])
    static let settling = Self(code: 49, title: "Préparation d’iOS en cours",
        message: "Les commandes sont installées, mais iOS ne les a pas encore démarrées.",
        steps: ["Attendez 30 secondes, puis touchez « Réessayer ».", "Si le délai se prolonge, redémarrez votre iPhone."])
    static let existing = Self(code: 50, title: "Redémarrez votre iPhone",
        message: "Les fichiers Apple sont installés, mais les commandes ne sont pas actives.",
        steps: ["Redémarrez votre iPhone et déverrouillez-le.", "Touchez « Réessayer ».",
                "Si vous utilisez Xcode, connecter cet iPhone à Xcode met aussi les fichiers à jour."])
    static let inventory = Self(code: 51, title: "Vérification impossible",
        message: "iOS n’a pas indiqué si les fichiers sont déjà installés. Kestrel n’a rien modifié.",
        steps: ["Gardez le téléphone déverrouillé et connecté au Wi-Fi, puis touchez « Réessayer ».", "Après deux échecs, redémarrez votre iPhone."])
    static let paused = Self(code: 52, title: "Configuration en pause",
        message: "Kestrel a quitté le premier plan avant la fin de la configuration.",
        steps: ["Gardez Kestrel ouvert et touchez « Réessayer ». Les téléchargements terminés sont conservés."], fix: .prepare)

    // MARK: 60–69 Screen and input
    static let foreground = Self(code: 60, title: "Application active inconnue",
        message: "Les commandes sont ouvertes, mais iOS n’indique pas l’application active. Un seul appareil peut l’interroger à la fois.",
        steps: ["Débranchez cet iPhone du Mac ou fermez Xcode, Device Hub et Accessibility Inspector.",
                "Fermez les autres apps qui contrôlent cet iPhone.",
                "Si le problème persiste, redémarrez votre iPhone."])
    static let panelOpen = Self(code: 61, title: "Revenez dans Kestrel",
        message: "Une fenêtre système est restée ouverte. La configuration s’est interrompue.",
        steps: ["Fermez la fenêtre, gardez Kestrel visible et touchez « Réessayer »."])
    static let networkChange = Self(code: 62, title: "Changement de réseau trop lent",
        message: "Kestrel attendait un changement du mode Avion ou des données cellulaires.",
        steps: ["Réactivez les données cellulaires si nécessaire.", "Touchez « Réessayer » lorsque vous êtes prêt."])
    static let home = Self(code: 63, title: "Écran d’accueil inaccessible",
        message: "Kestrel n’a pas pu confirmer un point de départ sûr.",
        steps: ["Gardez le téléphone déverrouillé et à la verticale, puis recommencez."])
    static let setupTimeout = Self(code: 64, title: "Configuration trop longue",
        message: "Kestrel s’est arrêté pour éviter de laisser le VPN local activé.",
        steps: ["Touchez « Réessayer ».", "Si le problème se reproduit, redémarrez votre iPhone."])

    static let restoreCellular = Self(code: 65, title: "Réactivez les données cellulaires",
        message: "Kestrel s’est arrêté alors que cet iPhone était hors ligne.",
        steps: [restoreStep], fix: .retry)
    static let restoreStep = "Désactivez le mode Avion ou réactivez les données cellulaires dans le centre de contrôle."

    // MARK: 70–79 Session
    static func session(_ message: String) -> Self {
        Self(code: 70, title: "Session terminée", message: message)
    }
    static let microphone = Self(code: 71, title: "Micro désactivé",
        message: "Sans micro, Kestrel ne peut pas vous entendre.",
        steps: ["Touchez « Ouvrir les réglages » et activez le micro."], fix: .appSettings)
    static let noMedia = Self(code: 72, title: "Partage d’écran interrompu",
        message: "Kestrel ne reçoit plus l’écran ou le son du micro.",
        steps: ["Recommencez, activez le micro et choisissez « Partager tout l’écran ».",
                "Vérifiez Internet. Pour garder votre VPN habituel, ouvrez le guide depuis « Détails »."])
    static func service(_ message: String, by name: String = "Skydive") -> Self {
        Self(code: 73, title: "\(name) est injoignable", message: message,
             steps: ["Vérifiez votre connexion Internet et réessayez.",
                     "Kestrel Local a remplacé votre VPN pour cet appel. Consultez le guide depuis « Détails » pour utiliser un seul VPN."])
    }
    static func account(_ message: String, at name: String = "ChatGPT") -> Self {
        Self(code: 74, title: "Vérifiez \(name)", message: message, fix: .signIn)
    }
    static func refused(_ trouble: ServiceTrouble) -> Self {
        let message: String, steps: [String]
        switch trouble.kind {
        case .usage:
            message = "Vous avez atteint la limite Skydive de votre compte."
            steps = ["Vérifiez votre utilisation de Skydive dans ChatGPT.", "Réessayez après la réinitialisation du quota."]
        case .access:
            return Self(code: 76, title: "Skydive indisponible pour ce compte",
                message: "OpenAI a refusé ce compte ChatGPT. Kestrel est gratuit et ne propose aucun abonnement.",
                steps: ["Vérifiez que votre abonnement ChatGPT inclut Skydive et que votre période d’essai est toujours active.",
                        "Les offres disponibles varient selon le pays. Consultez les conditions de votre abonnement.",
                        "Pour changer de compte, déconnectez-vous dans Kestrel et reconnectez ChatGPT."]).traced(trouble.note)
        case .setup:
            message = "Skydive a refusé le démarrage de l’appel."
            steps = ["Mettez Kestrel à jour, puis réessayez.",
                     "Si la version est à jour, touchez « Détails » et envoyez le rapport."]
        case .expired:
            message = "Durée maximale d’appel Skydive atteinte."
            steps = ["Touchez « Réessayer » pour lancer un nouvel appel."]
        case .backlog, .unacknowledged, .rejected, .other:
            message = "Skydive a rencontré un problème. Votre configuration est correcte."
            steps = ["Touchez « Réessayer ».", "Si le problème persiste, touchez « Détails » et envoyez le rapport."]
        }
        return Self(code: 75, title: "Appel interrompu par Skydive", message: message, steps: steps).traced(trouble.note)
    }

    /// OpenAI answered the request to start a call with something else.
    static func declined(_ status: Int, _ reply: Data) -> Self {
        let event = (try? JSONSerialization.jsonObject(with: reply)) as? [String: Any] ?? [:]
        guard !(500...599).contains(status) else {
            return Self.service("Skydive est indisponible. OpenAI n’a pas pu lancer l’appel.").traced("HTTP \(status)")
        }
        let trouble = ServiceTrouble(event, status: status)
        return Self.refused(trouble).traced("HTTP \(status) \(trouble.note)")
    }

    static let guide = URL(string: "https://github.com/VitalysRDT/kestrel-fr/blob/main/Docs/Troubleshooting.md")!
    var link: URL { URL(string: Self.guide.absoluteString + "#" + label.lowercased()) ?? Self.guide }

    /// Every fixed entry, for tests and for checking the guide.
    static let all: [Self] = [.localNetwork, .pairWiFi, .pairTimeout, .pairDeclined, .pairLocked, .pairSaved, .pairSetup,
        .vpnPermission, .vpnStart, .vpnLost, .vpnStop, .borrowedVPN,
        .cellular, .notFound, .occupied, .pairingRejected, .identity, .verification, .tunnel, .services, .locked, .internalProblem,
        .developerMode, .supportWiFi, .download, .storage, .integrity, .request, .apple, .denied, .install, .settling, .existing, .inventory, .paused,
        .foreground, .panelOpen, .networkChange, .home, .setupTimeout, .restoreCellular,
        .session("Terminé."), .microphone, .noMedia, .service("Indisponible."), .account("Expiré."),
        .refused(ServiceTrouble([:])), .refused(ServiceTrouble([:], status: 403))]
}

/// An error from Skydive, reduced to fixed words. Its own text can quote what
/// was typed or shown, so that text is never kept, displayed or reported.
struct ServiceTrouble: Equatable, Sendable {
    enum Kind: String, Sendable {
        case backlog, unacknowledged, rejected, usage, access, expired, setup, other
    }
    let kind: Kind
    /// Skydive's short name for the error, only if it looks like a name.
    let code: String

    /// `status` is the answer to starting a call. It says more than the text.
    init(_ event: [String: Any], status: Int? = nil) {
        let body = event["error"] as? [String: Any]
        func field(_ name: String) -> String { body?[name] as? String ?? event[name] as? String ?? "" }
        let named = [field("code"), body?["type"] as? String ?? ""].first { !$0.isEmpty } ?? ""
        let plain = !named.isEmpty && named.utf8.count <= 40 &&
            named.utf8.allSatisfy { (97...122).contains($0) || (48...57).contains($0) || $0 == 95 }
        code = plain ? named : "unnamed"
        let text = (event["error"] as? String ?? field("message")).lowercased()
        func says(_ words: String...) -> Bool { words.contains { text.contains($0) } }
        if let status {
            kind = [401, 403].contains(status) ? .access : status == 429 ? .usage : .setup
            return
        }
        switch code {
        case "usage_limit_reached", "insufficient_quota": kind = .usage
        case "session_expired": kind = .expired
        case "invalid_session": kind = .setup
        case "forbidden", "unauthorized", "access_denied", "permission_denied", "not_entitled": kind = .access
        default:
            if says("awaiting results") { kind = .backlog }
            else if says("outstanding input") { kind = .unacknowledged }
            else if says("computer-profile event") { kind = .rejected }
            else if says("not entitled", "access denied", "permission denied", "not have access") { kind = .access }
            else { kind = .other }
        }
    }
    var note: String { "\(code) \(kind.rawValue)" }
    /// During a call an error turns down one message or drops what was planned,
    /// and Skydive looks again. It closes the call itself when it is over.
    /// Only these can't get better by carrying on.
    var ends: Bool { kind == .usage || kind == .expired }
}

/// What the search for the pairing service established, apart from any one try.
struct FlightFinding: Equatable, Sendable {
    var last = FlightAttempt.at(.dial, .timeout)
    var cellularOnly = false
    var searched = false
    var answeredForAll = false
    var localNetworkDenied = false
    var developerMode: Bool? = nil
}

extension FlightFault {
    /// Name the most useful cause. Developer Mode comes first because every
    /// later symptom can follow from it.
    static func opening(_ finding: FlightFinding) -> Self {
        let opening = finding.last.opening
        if finding.developerMode == false || opening == .developerMode { return .developerMode }
        switch opening {
        case .pairing: return .pairingRejected
        case .identity: return .identity
        case .locked: return .locked
        case .verification: return .verification
        case .listener, .transport: return .tunnel
        case .discovery: return .services
        case .refused, .unreachable, .timeout, .silent:
            if finding.cellularOnly { return .cellular }
            if finding.answeredForAll { return .occupied }
            if finding.localNetworkDenied && !finding.searched { return .localNetwork }
            return .notFound
        case .developerMode: return .developerMode
        case .ready, .local, .stopped: return .internalProblem
        }
    }
}
