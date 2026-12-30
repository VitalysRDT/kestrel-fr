# Publication depuis le Mac de maintenance

Kestrel FR utilise un LaunchAgent de la session macOS du mainteneur. GitHub héberge les sources et les fichiers de téléchargement. Aucune machine GitHub Actions, aucun serveur HTTP local et aucun tunnel ne sont nécessaires.

## Déclenchement

- Toutes les 60 secondes environ, le Mac interroge l’activité du dépôt public avec GitHub CLI. Une entrée est identifiée par son numéro d’activité GitHub et son commit exact. Deux pushs rapprochés sont distincts, même si la tête de branche a encore avancé. Un push de plusieurs commits donne une release.
- Les pushs, changements forcés, créations de branches et fusions du propriétaire du dépôt sont traités. Les autres acteurs, les suppressions et les références de pull requests ne déclenchent aucune compilation de leur code sur le Mac. Ne fusionnez que du code de confiance.
- Chaque nouveau tag ou déplacement de tag observé sur un commit déjà approuvé donne une préversion. Les tags de publication `build-*` sont ignorés. Les tags qui apparaissent et disparaissent entre deux relevés peuvent échapper à la détection.
- Seule la branche `main` utilise le certificat Android de production. Les autres branches et les tags produisent un APK distinct signé par une clé de test éphémère. Une version dépassée pendant sa compilation ne remplace pas la dernière release principale.
- Le Mac doit être allumé, connecté et la session du mainteneur ouverte. Après une veille, le prochain relevé rattrape les activités de branche encore disponibles sur GitHub. La première installation pose un point de départ sans rééditer l’historique.

## Installation sur le Mac autorisé

Le dépôt et le compte éditeur sont fixés dans `agent.py`. Ce programme est destiné au mainteneur. Il n’est requis pour aucune des applications clientes.

Prérequis : compte GitHub CLI connecté avec droits sur les releases, Xcode et ses outils Metal, XcodeGen, Rust 1.95.0 avec la cible aarch64-apple-ios, Node, JDK 21, SDK Android 36, Build Tools 36.0.0 et clé Android existante dans le trousseau et le dossier protégé du mainteneur. La clé n’est ni copiée dans le dépôt, ni remplacée automatiquement.

Depuis la racine d’une copie vérifiée du dépôt :

```sh
/usr/bin/python3 Tools/local-release/test_agent.py
bash Tools/local-release/install.sh
```

L’installation conserve la file existante. Le programme actif est une copie locale versionnée manuellement. Un push ne peut pas remplacer directement le programme de surveillance. Après modification du service, relire les changements et relancer l’installation lorsque le service est au repos.

## Exploitation

```sh
agent="$HOME/Library/Application Support/Altorbe/Kestrel-Releases/agent.py"
/usr/bin/python3 "$agent" status
tail -n 30 "$HOME/Library/Logs/Kestrel-Releases/agent.log"
launchctl print "gui/$(id -u)/fr.altorbe.kestrel.releases"
```

La file SQLite reste dans Application Support. Les compilations s’exécutent dans une copie dédiée de Library/Caches, jamais dans un dossier de travail personnel. Les tests du projet, les paquets Mac et iOS, le build Gradle, la vérification de la signature Android et le contrôle des empreintes précèdent la publication. Les fichiers sont chargés dans un brouillon et les cinq empreintes sont vérifiées après mise en ligne. Les détails d’une compilation figurent dans les journaux locaux numérotés.

Une erreur entraîne une nouvelle tentative après une minute, puis un délai croissant jusqu’à une heure. Les autres pushs peuvent avancer entre deux tentatives. En cas d’interruption du transfert, les paquets déjà compilés sont réutilisés et les fichiers manquants sont renvoyés. Le numéro reste stable. Pour forcer une nouvelle tentative après correction, utilisez `/usr/bin/python3 "$agent" retry` avec les variables d’environnement de compilation du fichier plist.

Pour suspendre et reprendre la surveillance sans effacer les travaux :

```sh
launchctl bootout "gui/$(id -u)/fr.altorbe.kestrel.releases"
launchctl bootstrap "gui/$(id -u)" "$HOME/Library/LaunchAgents/fr.altorbe.kestrel.releases.plist"
```
