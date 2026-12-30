# Kestrel FR pour Android

Alpha • Kotlin et Jetpack Compose • Android 12 minimum • paquet fr.altorbe.kestrel.

## Google Pixel 11 Pro XL

1. Dans **Réglages → Reconnaissance vocale**, active **Gemini · dictée avancée**. Si Android demande des ressources, touche **Préparer ou réessayer**. Le modèle français fonctionne sur le téléphone. Si le service est indisponible, la reconnaissance standard Android prend le relais.
2. Dans **Intelligence artificielle**, sélectionne **Gemini Nano**. Le nom du modèle, sa capacité et la disponibilité du raisonnement viennent du téléphone. Sur le Pixel 11 Pro XL de test, AICore signale `nano-v4-full` et 32 768 jetons. Aucun changement automatique vers un fournisseur distant.
3. Active **Raisonnement approfondi** pour les questions difficiles, ou commence une demande par « Réfléchis ». Pour les horaires simples, Kestrel peut additionner localement les durées. Vérifie les résultats importants.
4. Active **Écran complet en local** pour joindre une capture à la demande. En mode raisonnement, mentionne explicitement l’écran. Le mode de capture ChatGPT a un réglage indépendant.

Sur le Pixel testé, AICore demande une application visible. Kestrel revient donc au premier plan pendant le calcul local puis retourne à la fenêtre d’origine. La copie et la compression des captures en pleine résolution ont lieu hors du fil d’interface. L’animation de l’accueil est suspendue pendant l’écoute et les tâches, en mode économie d’énergie ou en cas d’échauffement détecté. Le matériel, la disponibilité des modèles et les restrictions en arrière-plan varient suivant les versions Android.

## GPT Live Transcribe

Dans Réglages, touche **Ajouter ma clé API**, saisis ta clé personnelle OpenAI puis **Enregistrer et activer**. La facturation API est distincte de la connexion ChatGPT. **Tester sans exécuter** transcrit une phrase sans lancer de commande. Le bouton **Supprimer la clé de transcription** désactive la fonction et retire la clé locale.

Le micro déclenche le flux à la détection de parole. Kestrel envoie à OpenAI le son, le nom de l’application active si disponible et quelques termes associés. Les mots-clés sont des indices. Les corrections personnelles de recherche restent appliquées sur l’appareil après réception du texte. Les résultats partiels ne sont jamais exécutés. Les confirmations vocales WhatsApp et le test local du micro restent locaux.

En l’absence de réseau validé, la dictée utilise Gemini local, puis Android si nécessaire. Si la connexion échoue pendant une phrase, répète-la. La dictée passe en secours pendant une minute avant de réessayer. Ce choix ne change pas le fournisseur de réponses. Un fournisseur distant exige toujours Internet.

## Voix de l’assistant

Dans **Réglages → Voix de l’assistant**, active **Synthèse générative locale**, choisis une voix, puis touche **Écouter un aperçu**. La voix préférée est `star16` (français de France, féminine médium grave). Le sélecteur n’affiche que les voix annoncées par le téléphone. Un téléchargement peut être nécessaire. Les huit voix ont été détectées sur le Pixel 11 Pro XL de test.

Le moteur de [synthèse générative ML Kit](https://developers.google.com/ml-kit/genai/text-to-speech/android) lit le texte progressivement à sa vitesse native, indépendamment du modèle qui a répondu. Si la lecture générative ne démarre pas, Kestrel tente une voix Android française hors connexion. Une interruption après le début de la lecture ne déclenche pas de répétition. Désactive la synthèse générative pour choisir la voix système et ajuster sa vitesse. Le champ **Dernière lecture** indique le moteur utilisé.

## Installation

Télécharge l’APK depuis la [publication GitHub](https://github.com/VitalysRDT/kestrel-fr/releases/latest). Compare sa somme SHA-256 avec le fichier SHA256SUMS.txt. L’application ne nécessite ni root ni ordinateur pour les commandes locales. Tu peux utiliser le clavier dès le lancement et ajouter la tuile Kestrel FR dans les réglages rapides d’Android.

| Fonction | Utilisation |
|---|---|
| Itinéraire à pied | « Ouvre Maps, cherche le Louvre, puis affiche l’itinéraire à pied depuis la tour Eiffel et lis-moi la durée ». Avec la navigation activée, Kestrel ouvre directement l’aperçu dans Google Maps en français et vérifie les deux lieux et le mode à pied avant de lire la durée. Le guidage ne démarre pas. |
| Météo Pixel | « Cherche la météo à Paris et lis-la ». Avec la navigation activée, Kestrel cherche le lieu dans Météo Pixel en français et lit les conditions et les prochaines heures. Pour deux villes, précise « à Paris et à Lille ». À l’oral, « Paris et Lille » peut être entendu comme « Paris et lis-la » et privilégie la lecture de Paris. Pour le Web, précise « sur Google ». |
| Dictée | Appuie sur le micro et prononce une phrase. Il faut que le moteur de reconnaissance local prenne en charge fr-FR. |
| Voix | Le haut-parleur active ou coupe la lecture. La voix générative sélectionnée est privilégiée. Android assure le secours. |
| Lancement | « Ouvre Firefox ». En cas d’ambiguïté, choisis une application. |
| Recherche dans l’application | Depuis Reddit, YouTube ou Maps, « cherche Nantes » utilise l’application active si le service de navigation est activé. « Cherche Nantes sur Reddit » fonctionne aussi depuis Kestrel. « Cherche Nantes sur Google » demande explicitement une recherche web. |
| Correction de la dictée | Dans Réglages → Corriger mes recherches vocales, indique la requête mal reconnue et sa correction. La correspondance porte sur la requête entière, avec ou sans article initial. Ces règles locales ne changent pas les messages ni les commandes au clavier. |
| Recherche | « Cherche un café sur Google Maps », « Cherche les marées sur YouTube ». |
| Navigation facultative | « Retour », « Accueil », « Remonte », « Descends », « Lis l’écran ». La commande vise la fenêtre qui revient au premier plan. |
| Séquence | « Ouvre Horloge puis affiche le chronomètre puis affiche les minuteurs puis ouvre la calculatrice puis reviens dans Kestrel ». Jusqu’à dix étapes explicites séparées par « puis » ou « ensuite ». Les applications sont résolues avant le départ. Une fenêtre inattendue interrompt la suite. |
| Brouillon | « Ouvre Horloge puis envoie un SMS à Léa : à demain ». Le SMS doit être la dernière étape. Choisis un numéro via Android ou indique-le dans ta demande. Si Android permet l’envoi direct, accorde la permission SMS puis confirme chaque message avec « Envoyer ce SMS » dans les 30 secondes. Sinon ouvre le brouillon dans Messages. Des frais opérateur sont possibles. |
| Interruption | Bouton carré pendant une demande ou notification d’arrêt si autorisée. Une action déjà transmise à Android ne peut pas être annulée par Kestrel. |

## Voir l’écran avec ChatGPT

Dans Réglages, choisis ChatGPT puis active **Écran complet avec ChatGPT**. Le service de navigation doit être actif. Pendant une session mains libres, une question adressée au modèle inclut une image de la fenêtre et du reste de l’écran, même si tu ne dis pas « écran ». Les notifications visibles sont incluses. Au clavier, demande « Que vois-tu sur mon écran ? » pour revenir à la dernière application. Un fichier joint reste prioritaire. Les commandes locales et la confirmation de messages restent indépendantes du modèle.

En pilotage visuel en direct avec ChatGPT, Android utilise le prompt iPhone complet de `PlanPrompt.rules()` avec les paramètres par défaut. La vérification `python3 Android/tools/check-ios-prompt.py` compare le rendu Swift à la chaîne de compilation Android après assemblage sur Mac. Les images jointes manuellement restent en lecture seule.

Exemple à la voix dans une autre application : « Touche le bouton orange puis dis-moi quel nombre apparaît ». Kestrel contrôle l’identité de la fenêtre et retrouve les éléments par leur libellé ou leurs coordonnées à l’écran. Après une action il demande un nouveau plan sur une image actualisée. Le pilote accepte les contrôles exposés par Android, notamment les boutons, champs vides, listes et onglets. Un changement de fenêtre imprévu ou un contrôle introuvable peut interrompre le plan. Les autorisations, les envois et les commandes sensibles restent gérés en dehors du prompt. Les commandes de mémoire partagée et certains gestes iOS ne sont pas exécutés.

## WhatsApp en mains libres

Pour ouvrir une discussion sans préparer de message, dis « Ouvre la conversation avec Léa Martin ». Kestrel utilise le sélecteur WhatsApp et vérifie le titre localement, quel que soit le fournisseur IA sélectionné. Cela peut marquer des messages comme lus.

Active « Conversation mains libres », démarre le micro et dis « Envoie un message WhatsApp à Léa pour dire je serai là à midi ». Kestrel recherche un nom complet identique, ouvre la conversation et contrôle son titre. « À moi » désigne ton chat personnel. Un nom ambigu, un écran non reconnu ou un brouillon existant bloque l’envoi. En cas d’homonymes utilise des noms distincts.

Écoute le nom et le message, puis dis « Je confirme » suivi des deux chiffres annoncés, dans l’ordre. Une seule réponse est acceptée. Une erreur de reconnaissance, un refus, le silence ou le changement de discussion annulent la demande. Le code expire au bout de 20 secondes et ne vérifie pas l’identité de la voix. La lecture peut être entendue autour de toi. Depuis une commande écrite, choisis « Rechercher et confirmer à la voix ».

## WhatsApp et Messenger

« Envoie un message WhatsApp à Léa : J’arrive » ou « Ouvre Messenger puis envoie un message à Léa : Bonjour ». Vérifie le canal, le destinataire et le texte dans la fenêtre valable 30 secondes.

- **Choisir dans la messagerie** transmet le brouillon à cette application. Sur les sélecteurs compatibles Kestrel renseigne la recherche. Choisis le contact puis valide dans la messagerie.
- **Envoyer dans la discussion ouverte** autorise une tentative unique. Ouvre au préalable la bonne conversation et vérifie le nom, notamment en cas d’homonymes. Kestrel recherche un titre identique, un champ vide puis le texte exact et le bouton d’envoi. Un contrôle manquant interrompt la tâche. Un brouillon peut rester sur place. Les versions des applications diffèrent et Messenger reste expérimental.

## Autorisations

Dans Réglages, touche **Gérer** sous **Autorisations** pour vérifier le microphone, les notifications, les SMS, la navigation et, selon Android, le réseau local. Le bouton **Réglages Android de Kestrel** permet de revoir les choix refusés. Les captures et le choix d’un contact restent ponctuels.

## Choisir une IA sans Mac

Dans les réglages, ouvre **Intelligence artificielle**. Le mode choisi est indiqué au-dessus du champ de saisie.

- **Gemini Nano** utilise le téléphone. Il est proposé par défaut sur les appareils compatibles lorsqu’aucun choix n’est enregistré. Tu peux préparer le modèle depuis les réglages. Le traitement local dépend d’AICore et des ressources disponibles. Un échec ne provoque aucun envoi à un autre fournisseur.
- **ChatGPT** utilise ton abonnement directement via Internet. Touche « Utiliser ChatGPT sans Mac » puis « Continuer avec ChatGPT ». Valide sur la page officielle d’OpenAI et reviens dans Kestrel. Choisis un modèle dans la liste renvoyée par ton compte. Certaines offres ou régions peuvent ne pas être éligibles. La connexion suit [le parcours public OpenAI](https://developers.openai.com/siwc/token-sharing-open-source/sign-in) avec PKCE et validation du jeton d’identité. Aucune clé de développeur OpenAI n’est intégrée.
- **API OpenAI, Claude, Gemini ou OpenRouter** nécessitent une clé personnelle et l’identifiant du modèle choisi. La facturation est distincte des abonnements grand public.
- **Commandes locales** conserve le lancement d’applications, les recherches et les minuteurs sans utiliser de modèle.

Une fois l’IA choisie, pose ta question librement. Les trois derniers échanges textuels servent de contexte. Touche « Nouvelle conversation » pour repartir à zéro. Les réponses vocales continuent quand une autre application passe au premier plan. « Fais une recherche sur Nantes » demande un plan limité aux opérations autorisées. Les réponses aux questions et aux images ne sont pas exécutées comme des commandes.

Pour une image, utilise le sélecteur, la fonction Partager d’Android ou « Analyser l’écran ». Pour la capture, sélectionne uniquement l’application utile dans la boîte Android. Reviens dans Kestrel pour vérifier l’image en touchant sa miniature. Elle reste sur le téléphone jusqu’à l’envoi. Avec Gemini Nano, l’inférence elle-même reste locale.

## IA via le Mac

1. Sur le Mac, ouvre Kestrel et connecte un fournisseur, par exemple Codex, Claude Code ou Antigravity.
2. Active **Réglages → iPhone et iPad**. Choisis **Afficher le code → Copier le lien**. Le lien est un secret à usage unique, valable quelques minutes.
3. Relie les deux appareils au même réseau de confiance. Dans les réglages Android, colle le lien et touche **Associer le Mac**. Le pont local doit être joignable à son adresse privée. Choisis un modèle dans la liste.
4. Essaie « Question : comment se forment les marées ? ». Pour une image, utilise le sélecteur puis vérifie le texte avant envoi. Choisis un modèle compatible avec les images. « Fais ouvrir Firefox » peut demander au modèle de reformuler une action autorisée. Les réponses aux questions et les analyses d’image sont toujours du texte, jamais des commandes.

Le protocole utilise les trames authentifiées de Bridge/mac.mjs, avec une clé par appareil protégée par Android Keystore. L’adresse réseau est fixe. Si elle change, refais l’association. Pour révoquer l’accès, retire le téléphone sur le Mac et oublie le Mac sur Android. Le mode distant Tailscale du pont ne fait pas partie de cette alpha.

## Permissions et limites

Le microphone écoute une phrase à la fois. Dans Réglages, active **Conversation mains libres** puis touche le micro depuis l’accueil. Accepte les notifications et le micro. La session démarre uniquement à ta demande. La dictée reprend entre les réponses et les tâches. Parle directement, même en arrière-plan. Aucun mot d’activation n’est obligatoire. Les phrases environnantes peuvent être interprétées comme des commandes ou envoyées au fournisseur choisi. Dis « arrêt » pendant l’écoute ou touche Arrêter dans la notification. Le verrouillage, cinq minutes sans demande ou la fermeture de l’application arrêtent la session. Le test du micro dans Navigation est limité à douze secondes et ne lance aucune action.

La navigation facultative requiert un service d’accessibilité qui peut lire les éléments de la fenêtre active. Il ne traite pas les événements en continu. Il peut activer un onglet explicitement nommé et reconnu sans ambiguïté (Bibliothèque, Abonnements, Favoris, Historique et onglets de Google Horloge). Il reconnaît aussi les barres de navigation compatibles, par exemple « Ouvre WhatsApp puis affiche les communautés puis affiche les discussions ». Les clics arbitraires et les achats autonomes ne sont pas pris en charge. N’emploie pas la lecture sur un écran sensible. Les filtres sur les mots de passe et les groupes de chiffres restent imparfaits. Certaines applications ne fournissent aucun libellé utilisable. Android peut restreindre cette autorisation pour les APK hors magasin. L’application reste utilisable sans ce service.

« Résume cet écran » lit les libellés accessibles via Gemini Nano uniquement. Un partage ponctuel de l’écran utilise une autorisation système séparée et ne déclenche aucun envoi automatique. Les demandes et les images validées vont au modèle sélectionné. Kestrel ne conserve pas de conversation sur disque. Les applications appelées et le fournisseur ont leurs propres règles. La commande de minuteur dépend de l’application Horloge.

## Compilation

Avec JDK 21 et Android SDK 36, depuis ce dossier, définir ANDROID_HOME et utiliser le wrapper Gradle fourni.

```sh
./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest
./gradlew assembleRelease
```

La compilation release locale produit un APK non signé. Pour distribuer ta propre version utilise ta clé de signature et un identifiant d’application distinct.

Sur un téléphone de développement connecté à ADB, `bash tools/test-device.sh` installe les cibles debug et test, puis vérifie l’interface et le pont local fictif avec Node.js. Ce test réserve temporairement les ports de boucle locale 18914 et 18915. Il ne nécessite aucun compte IA et ne touche pas à l’association de la version release.
