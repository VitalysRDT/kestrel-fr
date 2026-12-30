# Guide des versions Apple

Ce guide concerne les versions iPhone, iPad et Mac. Pour le Pixel et les autres téléphones Android, consulte le [guide Android](../Android/README.md).

# Parler à Kestrel en français

Cette branche utilise le français de France pour les deux passes de reconnaissance sur Mac et iPhone. Le planificateur reçoit les phrases entières. Il doit répondre en français et conserver les noms visibles à l’écran, les citations et la langue demandée pour les textes à rédiger.

Les commandes « arrête », « attends » et « reprends » interrompent, suspendent ou poursuivent la tâche. « Ouvre Safari », « fais défiler vers le bas » et, sur Mac, « nouvel onglet » disposent aussi de raccourcis locaux. Une demande composée telle que « Ouvre Safari et cherche les horaires des trains pour Nantes demain matin » reste destinée au planificateur.

## Réponses vocales

Dans les réglages, activer **Lire les réponses**. La voix française Siwis est proposée à trois débits, Naturelle, Posée et Rapide. Le changement de débit fait entendre une phrase de démonstration hors appel. Si le moteur neuronal est indisponible, Kestrel utilise une voix française du système. L’interface et certains diagnostics restent en anglais.

La synthèse utilise le modèle local Paradee 1.3 et la voix ff_siwis. Sur Mac, les fichiers manquants sont téléchargés depuis les versions référencées dans VoiceFiles.swift. La préparation iOS récupère ces fichiers depuis le cache local du Mac, vérifie leur empreinte et crée une ressource dans le projet généré. Sans cache complet, le téléphone télécharge les fichiers à la première utilisation. Aucun modèle n’est stocké dans Git.

La synthèse et la dictée locales ne changent pas les données transmises au fournisseur choisi pour planifier la tâche. Voir [Confidentialité](../PRIVACY.md).

## Vérifications

Depuis la racine du dépôt, lancer `make test`. Sur Mac, lancer `cd Mac && swift test -c release --filter 'FrenchTests|SpeakerTests|voiceSettingAndLanguageDetection'`. Avec les ressources françaises installées, définir KESTREL_FR_SAMPLE sur un chemin absolu de fichier WAV de test pour exécuter aussi le trajet synthèse → dictée sans microphone. Utiliser un fichier de sortie neuf.
