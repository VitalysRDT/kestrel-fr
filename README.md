# Kestrel FR

**Un assistant vocal en français pour Android, iPhone, iPad et Mac.** Cette adaptation communautaire d’[afreedy/kestrel-ios](https://github.com/afreedy/kestrel-ios) est développée par Vitalys RDT / Altorbe. Elle est basée sur la version [1.0-alpha.5](https://github.com/afreedy/kestrel-ios/tree/1d98500917889631c32df3e76a6df6c830bd9c5c). Le client iOS intègre les changements jusqu’à la [1.0-alpha.9, build 62](https://github.com/afreedy/kestrel-ios/tree/d5d033fa49c01c97113156179abbb479a1ce37ec). Le client Android en Kotlin et Jetpack Compose est nouveau.

[**Télécharger la dernière release**](https://github.com/VitalysRDT/kestrel-fr/releases/latest) · [Installation](Docs/Installation.md) · [Android](Android/README.md) · [Voix Apple](Docs/Francais.md) · [Confidentialité](PRIVACY.md) · [Sécurité](SECURITY.md)

<img align="right" width="212" src="Docs/Images/android-fr.png" alt="Accueil de Kestrel FR sur Android, avec commandes au clavier et au micro">

## Google Pixel 11 Pro XL · français et IA locale

[**Télécharger l’APK signé**](https://github.com/VitalysRDT/kestrel-fr/releases/latest/download/Kestrel-FR-Android.apk) · [Configurer le Pixel](Android/README.md#google-pixel-11-pro-xl)

Sur le Pixel 11 Pro XL testé, Android fournit **Gemini Nano 4 Full** avec une fenêtre de 32 768 jetons. Kestrel peut utiliser la reconnaissance vocale avancée de Google en français, répondre sur le téléphone et analyser l’écran avec le modèle local. Le mode ChatGPT reste disponible séparément.

- **Voix française** — [Choisis et écoute une voix générative locale](Android/README.md#voix-de-lassistant). Huit voix détectées sur le Pixel 11 Pro XL de test, avec une voix Android de secours.
- **Dictée en ligne facultative** — [GPT Live Transcribe](Android/README.md#gpt-live-transcribe) reçoit la voix et le contexte de l’application active. Clé API personnelle et facturation séparée.
- **Dictée** — Le moteur avancé est préféré sur les appareils compatibles. Le moteur Android standard reste disponible.
- **Raisonnement** — Choisis Gemini Nano et commence par « Réfléchis » pour les demandes complexes. Le mode approfondi peut être plus lent.
- **Pilotage visuel** — Essaie « Touche la rubrique du stockage puis indique la taille de l’application ». Les contrôles disponibles dépendent de l’interface Android.

Les modèles sont fournis par Android et peuvent nécessiter un téléchargement initial. La disponibilité varie selon l’appareil et la configuration. [Modèles locaux Google](https://developers.google.com/ml-kit/genai/prompt/android) · [Dictée avancée](https://developers.google.com/ml-kit/genai/speech-recognition/android)

## Essayer sur Android

Cette alpha fonctionne sur Android 12 ou plus récent. Une fois l’APK installé, écris « Quelle heure est-il ? » ou touche le micro. Pour une première commande, aucun compte IA n’est nécessaire.

- **Ouvrir une application** avec « Ouvre Spotify » ou en choisissant son nom dans la grille.
- **Chercher** avec « Cherche la côte bretonne sur YouTube » ou « Cherche Nantes sur Google Maps ».
- **Gérer le temps** avec « Mets un minuteur de cinq minutes ».
- **Préparer un message** avec « Message à Léa : j’arrive dans dix minutes ». Vérifie le destinataire et confirme chaque envoi.
- **Naviguer** avec « Descends », « Retour » ou « Ouvre Notes puis lis l’écran ». Ces commandes demandent le service d’accessibilité facultatif. La lecture est locale.
- **Interroger ChatGPT sans Mac** en touchant « Utiliser ChatGPT sans Mac » puis « Continuer avec ChatGPT ». Le traitement nécessite Internet et un compte éligible.
- **Utiliser Gemini Nano sur l’appareil** quand AICore est compatible. Le traitement des requêtes reste alors sur le téléphone. Aucune bascule automatique vers le cloud.
- **Analyser une fenêtre** après autorisation Android. Examine l’aperçu puis confirme l’envoi. Tu peux aussi partager une image vers Kestrel.
- **Poursuivre la conversation** avec des questions de suivi, ou activer le mode vocal dans les réglages.

La dictée et la synthèse utilisent les voix locales d’Android. Le moteur et les langues installées varient selon le téléphone. Le clavier reste utilisable sans microphone. L’APK est une préversion hors Play Store.

<br clear="right">

## Choisir sa plateforme

| Plateforme | Disponibilité | Particularités |
|---|---|---|
| [Android](Android/README.md) | APK et sources · Android 12+ | Gemini Nano, ChatGPT direct, clés API ou pont Mac facultatif |
| [iPhone et iPad](Docs/Setup.md) | IPA à signer et sources · iOS et iPadOS 27+ | Dictée française en deux passes, voix Siwis et planificateur d’origine |
| [Mac](Docs/Mac.md#build-it) | DMG et sources · Apple Silicon, macOS 26+ | Raccourci ⌃⌥K, voix Siwis et pont pour les appareils mobiles |

Pour les paquets Apple en français, consulte le [guide d’installation](Docs/Installation.md). Les liens de téléchargement et les instructions d’installation automatique du [README d’origine](README.upstream.md) concernent les versions d’afreedy. Consulte les [instructions de développement](Docs/Development.md) pour la signature et les identifiants de tes propres cibles. Le client Windows amont est conservé sans adaptation française.

## Ce qui sort de l’appareil

**Sur Android**, le pont est facultatif. Avec une IA distante, les demandes, leur contexte et les images jointes sont transmis au fournisseur sélectionné. Le mode Écran complet avec ChatGPT inclut aussi les captures sans masquage ni aperçu à chaque demande mains libres et lors des vérifications. Une recherche ouvre le service demandé. Les libellés de l’accessibilité peuvent être résumés par Gemini Nano uniquement sur le téléphone.

**Sur Mac et iOS**, le moteur amont peut partager des captures de l’écran entier, notifications comprises, avec le fournisseur choisi. Il peut exécuter des actions importantes sans nouvelle confirmation. Reste présent durant une session. Les restrictions du client Android ne s’appliquent pas aux clients Apple.

## Développement et attribution

Les sources françaises Apple, le client Android et les tests sont livrés ensemble. Les tests de dictée Apple utilisent des phrases synthétiques, ceux du pont Android utilisent un fournisseur fictif. Ces vérifications ne garantissent pas le fonctionnement de tous les modèles, téléphones et applications.

Merci à [afreedy](https://github.com/afreedy) pour Kestrel et aux auteurs de Mobile Dive. Cette adaptation est indépendante. Licence [Apache 2.0](LICENSE), sous réserve des licences propres aux composants et visuels indiquées dans [NOTICE](NOTICE). Photo du faucon adaptée de [American Kestrel](https://commons.wikimedia.org/wiki/File:American_Kestrel_(32312986168).jpg), Andy Reago et Chrissy McClarren, CC BY 2.0.
