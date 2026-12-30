# Installer Kestrel FR

Chaque push de branche ou de tag lance la préparation d’une release GitHub. Les tags automatiques build-* sont exclus pour éviter les boucles. La publication exige la réussite de toutes les étapes et des ressources GitHub Actions disponibles. Privilégiez la dernière release de la branche main sur https://github.com/VitalysRDT/kestrel-fr/releases/latest. Les autres branches et les tags produisent des préversions distinctes. Le fichier SHA256SUMS.txt accompagne les téléchargements.

## Android 12 ou version ultérieure

Téléchargez Kestrel-FR-Android.apk depuis la release et ouvrez-le sur le téléphone. Le paquet principal conserve la signature Android de la version 0.1.0. Les préversions utilisent un identifiant et une clé de test distincts. La signature d’une préversion peut changer entre deux compilations.

## Mac Apple Silicon sous macOS 26 ou version ultérieure

Ouvrez Kestrel-FR-Mac.dmg, puis faites glisser Kestrel FR dans Applications. L’application s’affiche dans la barre des menus. La signature locale de la compilation publique ne vaut pas notarisation par Apple. Gatekeeper peut donc bloquer un téléchargement. Ne désactivez pas les protections de macOS. Vous pouvez compiler la version source dans votre environnement de développement avec la commande bash Mac/Tools/bundle.sh depuis la racine du projet.

## iPhone et iPad sous iOS ou iPadOS 27 ou version ultérieure

Kestrel-FR-iOS.ipa est destiné à une installation personnelle avec signature. Il ne s’installe pas par simple toucher dans Safari. Téléchargez-le sur un ordinateur et utilisez votre propre compte Apple avec un outil de signature compatible comme iloader. Ne transmettez vos identifiants à personne. Respectez les demandes d’autorisation d’iOS.

Kestrel-FR-iOS.ipa est la variante compatible avec les comptes gratuits. Il utilise le VPN local d’une application tierce compatible (Clash Mi). L’extension réseau intégrée à la version complète nécessite une équipe Apple disposant des droits correspondants. Pour la version complète, utilisez Kestrel-FR-iOS-VPN.ipa. Signez l’app et ses deux extensions avec les profils adaptés au VPN et aux groupes de trousseau partagés. Si votre outil ne gère pas ces droits, compilez cette variante dans Xcode en suivant Docs/Development.md et Docs/Setup.md. Aucun IPA n’est fourni déjà signé pour votre téléphone. Les liens vers les versions d’afreedy dans les anciens guides ne sont pas les téléchargements de Kestrel FR.

## Confidentialité

Les clients Apple peuvent transmettre l’écran entier à l’IA sélectionnée et agir sans nouvelle confirmation. Masquez les notifications confidentielles et surveillez chaque session. Consultez PRIVACY.md et SECURITY.md.

## Publication par push

Le workflow Releases Kestrel FR s’exécute sur le dépôt public. Les tests Android et les contrôles de compilation Apple précèdent la publication. Chaque release correspond à un numéro d’exécution et aux dix premiers caractères du commit. La relance du même workflow réutilise la release existante. Seule la branche main accède aux secrets de signature de l’environnement android-main. Les autres branches utilisent un paquet Android de test et une clé éphémère.

En cas d’indisponibilité de GitHub Actions, le mainteneur peut recompiler localement le commit vérifié avec les mêmes numéros de build. Depuis le dossier contenant les quatre fichiers signés ou préparés, Tools/publish-fr.sh publie la release avec les variables GH_REPO, GITHUB_REF, GITHUB_SHA et GITHUB_RUN_NUMBER du push concerné. N’incluez jamais de clé, de profil personnel ou de code de jumelage.
