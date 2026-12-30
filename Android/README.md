# Kestrel FR pour Android

Alpha 0.1.0 • Kotlin et Jetpack Compose • Android 12 minimum • paquet fr.altorbe.kestrel.

## Installation

Télécharge l’APK depuis la [publication GitHub](https://github.com/VitalysRDT/kestrel-fr/releases/latest). Compare sa somme SHA-256 avec le fichier SHA256SUMS.txt. L’application ne nécessite ni root ni ordinateur pour les commandes locales. Tu peux utiliser le clavier dès le lancement et ajouter la tuile Kestrel FR dans les réglages rapides d’Android.

| Fonction | Utilisation |
|---|---|
| Dictée | Appuie sur le micro et prononce une phrase. Il faut que le moteur de reconnaissance local prenne en charge fr-FR. |
| Voix | Le haut-parleur active ou coupe la lecture. La voix française hors connexion de meilleure qualité disponible est privilégiée. |
| Lancement | « Ouvre Firefox ». En cas d’ambiguïté, choisis une application. |
| Recherche | « Cherche un café sur Google Maps », « Cherche les marées sur YouTube ». |
| Navigation facultative | « Retour », « Accueil », « Remonte », « Descends », « Lis l’écran ». La commande vise la fenêtre qui revient au premier plan. |
| Séquence | « Ouvre Firefox puis descends ». La seconde étape exige que le paquet visible corresponde à la cible. |
| Brouillon | « SMS à Léa : à demain ». Le brouillon expire après 30 secondes. Les noms doivent être choisis dans la messagerie. Aucun accès aux contacts. |
| Interruption | Bouton carré pendant une demande ou notification d’arrêt si autorisée. Une action déjà transmise à Android ne peut pas être annulée par Kestrel. |

## IA via le Mac

1. Sur le Mac, ouvre Kestrel et connecte un fournisseur, par exemple Codex, Claude Code ou Antigravity.
2. Active **Réglages → iPhone et iPad**. Choisis **Afficher le code → Copier le lien**. Le lien est un secret à usage unique, valable quelques minutes.
3. Relie les deux appareils au même réseau de confiance. Dans les réglages Android, colle le lien et touche **Associer le Mac**. Le pont local doit être joignable à son adresse privée. Choisis un modèle dans la liste.
4. Essaie « Question : comment se forment les marées ? ». Pour une image, utilise le sélecteur puis vérifie le texte avant envoi. Choisis un modèle compatible avec les images. « Fais ouvrir Firefox » peut demander au modèle de reformuler une action autorisée. Les réponses aux questions et les analyses d’image sont toujours du texte, jamais des commandes.

Le protocole utilise les trames authentifiées de Bridge/mac.mjs, avec une clé par appareil protégée par Android Keystore. L’adresse réseau est fixe. Si elle change, refais l’association. Pour révoquer l’accès, retire le téléphone sur le Mac et oublie le Mac sur Android. Le mode distant Tailscale et les clés API directes ne sont pas pris en charge dans cette alpha.

## Permissions et limites

Le microphone ne sert que pour une phrase demandée. La navigation facultative requiert un service d’accessibilité qui peut lire les éléments de la fenêtre active. Il ne traite pas les événements en continu. Il n’appuie sur aucun bouton et ne saisit pas de texte. N’emploie pas la lecture sur un écran sensible. Les filtres sur les mots de passe et les groupes de chiffres restent imparfaits. Certaines applications ne fournissent aucun libellé utilisable. Android peut restreindre cette autorisation pour les APK hors magasin. L’application reste utilisable sans ce service.

Aucune capture automatique. Les images choisies et les questions sont adressées au fournisseur sélectionné. Il n’y a pas de conversation persistante ni de collecte analytique dans ce client. Les applications appelées et le fournisseur ont leurs propres règles. La commande de minuteur dépend de l’application Horloge.

## Compilation

Avec JDK 21 et Android SDK 36, depuis ce dossier, définir ANDROID_HOME et utiliser le wrapper Gradle fourni.

```sh
./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest
./gradlew assembleRelease
```

La compilation release locale produit un APK non signé. Pour distribuer ta propre version utilise ta clé de signature et un identifiant d’application distinct.

Sur un téléphone de développement connecté à ADB, `bash tools/test-device.sh` installe les cibles debug et test, puis vérifie l’interface et le pont local fictif avec Node.js. Ce test réserve temporairement les ports de boucle locale 18914 et 18915. Il ne nécessite aucun compte IA et ne touche pas à l’association de la version release.
