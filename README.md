# Kestrel FR

**Un assistant vocal en français pour Android, iPhone, iPad et Mac.** Cette adaptation communautaire d’[afreedy/kestrel-ios](https://github.com/afreedy/kestrel-ios) est développée par Vitalys RDT / Altorbe. Elle est basée sur la version [1.0-alpha.5](https://github.com/afreedy/kestrel-ios/tree/1d98500917889631c32df3e76a6df6c830bd9c5c). Le client Android en Kotlin et Jetpack Compose est nouveau.

[**Télécharger la dernière release**](https://github.com/VitalysRDT/kestrel-fr/releases/latest) · [Installation](Docs/Installation.md) · [Android](Android/README.md) · [Voix Apple](Docs/Francais.md) · [Confidentialité](PRIVACY.md) · [Sécurité](SECURITY.md)

<img align="right" width="212" src="Docs/Images/android-fr.png" alt="Accueil de Kestrel FR sur Android, avec commandes au clavier et au micro">

## Essayer sur Android

La première alpha fonctionne sur Android 12 ou plus récent. Une fois l’APK installé, écris « Quelle heure est-il ? » ou touche le micro. Pour une première commande, aucun compte IA n’est nécessaire.

- **Ouvrir une application** avec « Ouvre Spotify » ou en choisissant son nom dans la grille.
- **Chercher** avec « Cherche la côte bretonne sur YouTube » ou « Cherche Nantes sur Google Maps ».
- **Gérer le temps** avec « Mets un minuteur de cinq minutes ».
- **Préparer un message** avec « Message à Léa : j’arrive dans dix minutes ». Vérifie le destinataire dans la messagerie. L’envoi est manuel.
- **Naviguer** avec « Descends », « Retour » ou « Ouvre Notes puis lis l’écran ». Ces commandes demandent le service d’accessibilité facultatif. La lecture est locale.
- **Poser une question à l’IA** après association au Mac. Une photo ou une capture peut être choisie explicitement avant l’envoi.

La dictée et la synthèse utilisent les voix locales d’Android. Le moteur et les langues installées varient selon le téléphone. Le clavier reste utilisable sans microphone. L’APK est une préversion hors Play Store.

<br clear="right">

## Choisir sa plateforme

| Plateforme | Disponibilité | Particularités |
|---|---|---|
| [Android](Android/README.md) | APK et sources · Android 12+ | Commandes locales, navigation limitée, IA via le Mac sur le réseau local |
| [iPhone et iPad](Docs/Setup.md) | IPA à signer et sources · iOS et iPadOS 27+ | Dictée française en deux passes, voix Siwis et planificateur d’origine |
| [Mac](Docs/Mac.md#build-it) | DMG et sources · Apple Silicon, macOS 26+ | Raccourci ⌃⌥K, voix Siwis et pont pour les appareils mobiles |

Pour les paquets Apple en français, consulte le [guide d’installation](Docs/Installation.md). Les liens de téléchargement et les instructions d’installation automatique du [README d’origine](README.upstream.md) concernent les versions d’afreedy. Consulte les [instructions de développement](Docs/Development.md) pour la signature et les identifiants de tes propres cibles. Le client Windows amont est conservé sans adaptation française.

## Ce qui sort de l’appareil

**Sur Android**, le pont est facultatif. Les questions, les consignes précédées de « Fais » qui ne sont pas des commandes locales et les images que tu joins peuvent être envoyées à l’IA choisie via ton Mac. Une recherche ouvre le service demandé. Le texte lu par l’accessibilité n’est pas envoyé au modèle.

**Sur Mac et iOS**, le moteur amont peut partager des captures de l’écran entier, notifications comprises, avec le fournisseur choisi. Il peut exécuter des actions importantes sans nouvelle confirmation. Reste présent durant une session. Les restrictions du client Android ne s’appliquent pas aux clients Apple.

## Développement et attribution

Les sources françaises Apple, le client Android et les tests sont livrés ensemble. Les tests de dictée Apple utilisent des phrases synthétiques, ceux du pont Android utilisent un fournisseur fictif. Ces vérifications ne garantissent pas le fonctionnement de tous les modèles, téléphones et applications.

Merci à [afreedy](https://github.com/afreedy) pour Kestrel et aux auteurs de Mobile Dive. Cette adaptation est indépendante. Licence [Apache 2.0](LICENSE), sous réserve des licences propres aux composants et visuels indiquées dans [NOTICE](NOTICE). Photo du faucon adaptée de [American Kestrel](https://commons.wikimedia.org/wiki/File:American_Kestrel_(32312986168).jpg), Andy Reago et Chrissy McClarren, CC BY 2.0.
