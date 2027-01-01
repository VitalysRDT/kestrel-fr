# Guide des versions Apple

Ce guide concerne les versions iPhone, iPad et Mac. Pour le Pixel et les autres téléphones Android, consulte le [guide Android](../Android/README.md).

# Parler à Kestrel en français

Cette branche utilise le français de France pour les deux passes de reconnaissance sur Mac et iPhone. Le planificateur reçoit les phrases entières. Il doit répondre en français et conserver les noms visibles à l’écran, les citations et la langue demandée pour les textes à rédiger.

Les commandes « arrête », « attends » et « reprends » interrompent, suspendent ou poursuivent la tâche. « Ouvre Safari », « fais défiler vers le bas » et, sur Mac, « nouvel onglet » disposent aussi de raccourcis locaux. Une demande composée telle que « Ouvre Safari et cherche les horaires des trains pour Nantes demain matin » reste destinée au planificateur.

## iPhone et iPad · build 62

Le détecteur Silero filtre les bruits avant la dictée. OpenCode Go est disponible dans le choix de l’IA avec une clé personnelle.

- **« Explore Safari »** lance la découverte de l’application. Reste présent pendant la session. Dans les réglages, ouvre **Compétences acquises** et balaie une ligne vers la gauche pour la supprimer.
- **« Continue sur mon Mac »** demande le transfert de la tâche. Le transfert et la synchronisation des compétences nécessitent un ordinateur associé avec une version compatible du pont et les fonctions correspondantes activées. Le client Mac de cette branche reste sur sa version précédente.

## Réponses vocales

Sur iPhone et iPad à partir du build 63, ouvre **Réglages → Voix → Lire les réponses**. Si le modèle est absent, touche **Télécharger Pocket TTS** en Wi-Fi (1,49 Go). Les fichiers déjà reçus sont conservés en cas d’interruption. Le premier chargement peut prendre quelques dizaines de secondes.

Dans **Voix française**, choisis Estelle, Azelma, Cosette, Éponine, Fantine, Javert, Jean ou Marius. Touche **Écouter un extrait** hors appel. Le choix est conservé. Les huit profils utilisent le modèle français 24 couches de Kyutai, converti pour Core ML par FluidInference. Estelle est sélectionnée à la première activation.

Si la génération échoue avant le début de la lecture ou ne produit que du silence, Kestrel essaie Siwis. Cette voix légère reste disponible aux débits Naturelle, Posée et Rapide. Si les deux moteurs sont indisponibles pendant un appel, la synthèse système reste le dernier recours. Le Mac conserve Paradee 1.3 et Siwis.

La synthèse et la dictée locales ne changent pas les données transmises au fournisseur choisi pour planifier la tâche. Voir [Confidentialité](../PRIVACY.md).

## Vérifications

Depuis la racine du dépôt, lancer `make test`. Sur Mac, lancer `cd Mac && swift test -c release --filter 'FrenchTests|SpeakerTests|voiceSettingAndLanguageDetection'`. Avec les ressources françaises installées, définir KESTREL_FR_SAMPLE sur un chemin absolu de fichier WAV de test pour exécuter aussi le trajet synthèse → dictée sans microphone. Utiliser un fichier de sortie neuf.
