# Dépannage de Kestrel FR

Sur iPhone ou iPad, touchez **Détails** pour retrouver le code du problème. N’envoyez jamais de code de connexion, de lien de jumelage ou de capture privée.

## Conserver votre VPN

Si vous utilisez votre propre VPN, consultez les [instructions techniques du projet d’origine](https://github.com/afreedy/kestrel-ios/blob/main/Docs/Troubleshooting.md#keep-your-own-vpn). Le VPN local de Kestrel peut interrompre un autre VPN.

### MD-10

**Autoriser le réseau local**

iOS empêche Kestrel de détecter cet iPhone.

1. Touchez « Ouvrir les réglages » et activez Réseau local.
2. Si cette option manque, ouvrez Réglages → Confidentialité et sécurité → Réseau local et activez Kestrel.
3. Revenez ici et réessayez.

### MD-11

**Wi-Fi requis pour le jumelage**

Le jumelage iOS nécessite le Wi-Fi. Une connexion Internet n’est pas nécessaire.

1. Désactivez le mode Avion et rejoignez un réseau Wi-Fi de confiance.
2. Vous pouvez aussi utiliser le partage de connexion d’un autre téléphone.
3. Touchez « Répéter le jumelage ».

### MD-12

**Délai de jumelage dépassé**

iOS n’a pas confirmé le jumelage dans le délai prévu.

1. Touchez « Répéter le jumelage », puis ouvrez Réglages → Confidentialité et sécurité → Mode développeur.
2. Si le mode développeur manque, attendez dix secondes, fermez Réglages depuis le sélecteur d’apps et rouvrez-le pendant le jumelage.
3. Activez le mode développeur. Après le redémarrage, déverrouillez l’appareil, confirmez et recommencez le jumelage.
4. Choisissez Kestrel et confirmez.

### MD-13

**Jumelage incomplet**

iOS a ouvert la connexion sans confirmer le jumelage.

1. Touchez « Répéter le jumelage » et sélectionnez Kestrel dans Mode développeur.
2. Après deux échecs, redémarrez votre iPhone.

### MD-14

**Gardez votre iPhone déverrouillé**

Le téléphone s’est verrouillé avant la fin du jumelage.

1. Déverrouillez votre iPhone et recommencez le jumelage.

### MD-15

**Renouvelez le jumelage de cet iPhone**

Kestrel ne peut pas lire le jumelage enregistré.

1. Déverrouillez votre iPhone et recommencez le jumelage.

### MD-16

**Impossible de lancer le jumelage**

Kestrel ne peut pas ouvrir son service de jumelage.

1. Fermez Kestrel depuis le sélecteur d’apps et rouvrez-le.
2. Touchez « Répéter le jumelage ». En cas de nouvel échec, redémarrez votre iPhone.

### MD-20

**Autorisez le VPN local**

iOS demande votre accord pour ajouter Kestrel Local. Ce VPN relie cet iPhone à lui-même.

1. Touchez « Réessayer », puis « Autoriser », et saisissez votre code.
2. L’administrateur d’un iPhone professionnel ou scolaire peut bloquer les VPN.

### MD-21

**Échec du démarrage du VPN local**

Un autre VPN ou une règle de connexion peut bloquer le démarrage.

1. Dans Réglages → Général → VPN et gestion de l’appareil, déconnectez les autres VPN.
2. Si un VPN se reconnecte, désactivez sa connexion à la demande.
3. Touchez « Réessayer ».

### MD-22

**VPN local interrompu**

Kestrel Local a été désactivé pendant son utilisation. Un autre VPN s’est probablement reconnecté.

1. Désactivez la connexion à la demande de votre autre VPN ou déconnectez-le provisoirement.
2. Touchez « Réessayer ».

### MD-23

**Désactivez le VPN local**

Kestrel n’a pas pu confirmer l’arrêt de Kestrel Local.

1. Dans Réglages → Général → VPN et gestion de l’appareil → VPN, désactivez Kestrel Local.
2. Revenez ici et réessayez.

### MD-24

**Activez Clash Mi**

Un compte Apple gratuit ne permet pas de signer le VPN de Kestrel. Cette version utilise l’app gratuite Clash Mi pour se connecter à cet iPhone.

1. Téléchargez Clash Mi sur l’App Store.
2. Ajoutez le profil Kestrel et choisissez « Built-in - no Overwrite ».
3. Connectez-vous dans Clash Mi et autorisez le VPN.
4. Revenez ici. Kestrel reprendra automatiquement.

### MD-30

**Premier démarrage sans réseau mobile**

iOS refuse les nouvelles connexions de commande si seul le réseau mobile est disponible.

1. Rejoignez un réseau Wi-Fi ou activez le mode Avion dans le centre de contrôle.
2. Touchez « Réessayer » et attendez la connexion.
3. Réactivez les données cellulaires à la demande de Kestrel. La session continuera.

### MD-31

**Commandes indisponibles**

Le service de commande iOS est indisponible sur cet iPhone.

1. Vérifiez le mode développeur dans Réglages → Confidentialité et sécurité.
2. Connectez-vous au Wi-Fi.
3. Redémarrez votre iPhone pour relancer le service, déverrouillez-le et réessayez.

### MD-32

**Un autre VPN répond**

Un autre service a répondu à l’adresse utilisée par Kestrel pour joindre cet iPhone.

1. Déconnectez les autres VPN, les proxys et les bloqueurs de publicité.
2. Touchez « Réessayer ». Si le problème persiste, redémarrez votre iPhone.

### MD-33

**Renouvelez le jumelage de cet iPhone**

iOS ne reconnaît plus ce jumelage. Cela peut arriver après une modification du code, une réinitialisation ou la suppression de Kestrel dans le mode développeur.

1. Connectez-vous au Wi-Fi et touchez « Répéter le jumelage ».
2. Choisissez Kestrel dans Réglages → Confidentialité et sécurité → Mode développeur.

### MD-34

**Identité de l’iPhone non confirmée**

L’appareil qui a répondu n’a pas pu confirmer son identité. Kestrel s’est arrêté sans rien envoyer.

1. Déconnectez les autres VPN et réessayez.
2. Si vous avez restauré ou remplacé cet iPhone, recommencez le jumelage.

### MD-35

**Vérification du jumelage bloquée**

iOS a cessé de répondre avant de confirmer le jumelage.

1. Gardez le téléphone déverrouillé et touchez « Réessayer ».
2. Après deux échecs, redémarrez votre iPhone.
3. Si nécessaire, ouvrez les réglages de Kestrel et touchez « Répéter le jumelage ».

### MD-36

**Connexion de commande bloquée**

iOS a reconnu cet iPhone sans terminer la connexion sécurisée. Kestrel a déjà réessayé.

1. Redémarrez votre iPhone, déverrouillez-le et réessayez.
2. Déconnectez les autres VPN.
3. Si nécessaire, choisissez « Répéter le jumelage » dans les réglages de Kestrel.

### MD-37

**Les commandes iOS ne répondent pas**

La connexion sécurisée est ouverte, mais iOS n’a pas indiqué les services disponibles.

1. Patientez quelques secondes et touchez « Réessayer ».
2. Après deux échecs, redémarrez votre iPhone.

### MD-38

**Déverrouillez votre iPhone**

iOS autorise les commandes uniquement lorsque le téléphone est déverrouillé.

1. Déverrouillez votre iPhone et touchez « Réessayer ».

### MD-39

**Erreur dans Kestrel**

L’app n’a pas pu ouvrir la connexion.

1. Fermez Kestrel depuis le sélecteur d’apps et rouvrez-le.
2. Si le problème persiste, touchez « Détails » et envoyez le rapport.

### MD-40

**Activez le mode développeur**

iOS exige le mode développeur pour ces commandes.

1. Activez le mode développeur dans Réglages → Confidentialité et sécurité.
2. Redémarrez, déverrouillez l’appareil, touchez « Activer » et saisissez votre code.
3. Revenez ici et touchez « Réessayer ».

### MD-41

**Connectez-vous au Wi-Fi**

La configuration nécessite un téléchargement unique de 20,5 Mo en Wi-Fi. Vous pourrez ensuite utiliser les données cellulaires.

1. Choisissez un réseau Wi-Fi avec accès à Internet.
2. Touchez « Réessayer ».

### MD-42

**Téléchargement incomplet**

Impossible de récupérer les fichiers Apple sur GitHub ou son miroir jsDelivr. Les fichiers déjà téléchargés sont conservés.

1. Vérifiez que ce réseau Wi-Fi permet d’accéder à Internet.
2. Si les deux sites sont bloqués, activez votre VPN habituel. Le téléchargement précède le démarrage du VPN local.

### MD-43

**Libérez de l’espace**

Kestrel ne peut pas enregistrer les fichiers. Prévoyez environ 60 Mo.

1. Consultez Réglages → Général → Stockage iPhone.
2. Touchez « Réessayer ».

### MD-44

**Fichiers non conformes**

Un fichier ne correspond pas à celui attendu. Rien n’a été installé.

1. Touchez « Réessayer » pour télécharger une nouvelle copie.
2. Si le problème persiste, changez de réseau. Certains réseaux modifient les téléchargements.

### MD-45

**Demande de signature indisponible**

Le téléphone s’est arrêté avant la demande de validation des fichiers auprès d’Apple.

1. Gardez le téléphone déverrouillé et touchez « Réessayer ».
2. Après deux échecs, redémarrez votre iPhone.

### MD-46

**Apple est injoignable**

Le serveur de signature d’Apple n’a pas répondu. Son accord est requis pour cet iPhone.

1. Vérifiez que ce réseau Wi-Fi permet d’accéder à Internet.
2. Vérifiez si un filtre de contenu ou un bloqueur DNS bloque gs.apple.com.
3. Touchez « Réessayer ».

### MD-47

**Version refusée par Apple**

Le serveur de signature d’Apple a refusé ces fichiers pour cet iPhone.

1. Vérifiez si une mise à jour de Kestrel est disponible.
2. Si vous utilisez une bêta d’iOS, la prise en charge peut arriver avec la prochaine version d’Apple.

### MD-48

**Échec de l’installation des commandes**

Apple a validé les fichiers, mais iOS n’a pas confirmé leur installation. Kestrel vérifiera leur état avant de réessayer.

1. Touchez « Réessayer » pour vérifier l’installation.
2. Si nécessaire, redémarrez votre iPhone et vérifiez à nouveau.

### MD-49

**Préparation d’iOS en cours**

Les commandes sont installées, mais iOS ne les a pas encore démarrées.

1. Attendez 30 secondes, puis touchez « Réessayer ».
2. Si le délai se prolonge, redémarrez votre iPhone.

### MD-50

**Redémarrez votre iPhone**

Les fichiers Apple sont installés, mais les commandes ne sont pas actives.

1. Redémarrez votre iPhone et déverrouillez-le.
2. Touchez « Réessayer ».
3. Si vous utilisez Xcode, connecter cet iPhone à Xcode met aussi les fichiers à jour.

### MD-51

**Vérification impossible**

iOS n’a pas indiqué si les fichiers sont déjà installés. Kestrel n’a rien modifié.

1. Gardez le téléphone déverrouillé et connecté au Wi-Fi, puis touchez « Réessayer ».
2. Après deux échecs, redémarrez votre iPhone.

### MD-52

**Configuration en pause**

Kestrel a quitté le premier plan avant la fin de la configuration.

1. Gardez Kestrel ouvert et touchez « Réessayer ». Les téléchargements terminés sont conservés.

### MD-60

**Application active inconnue**

Les commandes sont ouvertes, mais iOS n’indique pas l’application active. Un seul appareil peut l’interroger à la fois.

1. Débranchez cet iPhone du Mac ou fermez Xcode, Device Hub et Accessibility Inspector.
2. Fermez les autres apps qui contrôlent cet iPhone.
3. Si le problème persiste, redémarrez votre iPhone.

### MD-61

**Revenez dans Kestrel**

Une fenêtre système est restée ouverte. La configuration s’est interrompue.

1. Fermez la fenêtre, gardez Kestrel visible et touchez « Réessayer ».

### MD-62

**Changement de réseau trop lent**

Kestrel attendait un changement du mode Avion ou des données cellulaires.

1. Réactivez les données cellulaires si nécessaire.
2. Touchez « Réessayer » lorsque vous êtes prêt.

### MD-63

**Écran d’accueil inaccessible**

Kestrel n’a pas pu confirmer un point de départ sûr.

1. Gardez le téléphone déverrouillé et à la verticale, puis recommencez.

### MD-64

**Configuration trop longue**

Kestrel s’est arrêté pour éviter de laisser le VPN local activé.

1. Touchez « Réessayer ».
2. Si le problème se reproduit, redémarrez votre iPhone.

### MD-65

**Réactivez les données cellulaires**

Kestrel s’est arrêté alors que cet iPhone était hors ligne.

1. Désactivez le mode Avion ou réactivez les données cellulaires dans le centre de contrôle.

### MD-70

**Session terminée**

Terminé.


### MD-71

**Micro désactivé**

Sans micro, Kestrel ne peut pas vous entendre.

1. Touchez « Ouvrir les réglages » et activez le micro.

### MD-72

**Partage d’écran interrompu**

Kestrel ne reçoit plus l’écran ou le son du micro.

1. Recommencez, activez le micro et choisissez « Partager tout l’écran ».
2. Vérifiez Internet. Pour garder votre VPN habituel, ouvrez le guide depuis « Détails ».

### MD-73

**Skydive est injoignable**

Indisponible.

1. Vérifiez votre connexion Internet et réessayez.
2. Kestrel Local a remplacé votre VPN pour cet appel. Consultez le guide depuis « Détails » pour utiliser un seul VPN.

### MD-74

**Vérifiez ChatGPT**

Expiré.


### MD-75

**Appel interrompu par Skydive**

Skydive a rencontré un problème. Votre configuration est correcte.

1. Touchez « Réessayer ».
2. Si le problème persiste, touchez « Détails » et envoyez le rapport.

### MD-76

**Skydive indisponible pour ce compte**

OpenAI a refusé ce compte ChatGPT. Kestrel est gratuit et ne propose aucun abonnement.

1. Vérifiez que votre abonnement ChatGPT inclut Skydive et que votre période d’essai est toujours active.
2. Les offres disponibles varient selon le pays. Consultez les conditions de votre abonnement.
3. Pour changer de compte, déconnectez-vous dans Kestrel et reconnectez ChatGPT.
