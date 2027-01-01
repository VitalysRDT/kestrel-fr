# Confidentialité de Kestrel FR

## Android

La lecture vocale utilise les services locaux disponibles. La lecture continue en arrière-plan. Le mode mains libres, facultatif, réactive le micro entre les commandes, même dans une autre application. Il démarre par un appui sur le micro et affiche une notification. La dictée est locale par défaut. Kestrel ne sauvegarde pas l’audio sur disque. Même en arrière-plan, les phrases peuvent déclencher une commande sans mot d’activation. Les personnes à proximité peuvent être entendues. Les questions peuvent être transmises au fournisseur choisi. Le bouton carré, la notification, « arrêt » pendant l’écoute, le verrouillage ou cinq minutes sans demande mettent fin à la session. Les trois derniers échanges textuels peuvent servir de contexte aux questions suivantes. Ils restent en mémoire jusqu’au changement de service, à une nouvelle conversation ou à la fermeture de l’activité.

- **Recherches vocales** — Les corrections personnalisées restent dans les préférences privées de Kestrel jusqu’à leur suppression. Une recherche transmet le texte corrigé au service demandé ou à l’application active compatible.
- **GPT Live Transcribe** — Si tu actives cette option, les passages détectés comme de la parole, y compris les bruits ou voix alentour reconnus par erreur, sont envoyés à OpenAI avec un court début de son précédent, le nom de l’application active et des mots-clés. Ce traitement est indépendant du fournisseur de réponses et du partage d’écran. La clé personnelle de transcription est chiffrée via Android Keystore. Désactive la transcription en ligne pour rester en dictée locale.
- **Commandes locales** : les commandes reconnues sont exécutées sans demander de réponse à un modèle. Le choix de la transcription est indépendant. Les applications lancées et les recherches peuvent utiliser Internet.
- **Gemini Nano** : traitement par le modèle du téléphone. Avec Écran complet en local, les images sont traitées par AICore sur le téléphone. La dictée avancée et la dictée Android de secours utilisent le micro local, indépendamment du fournisseur de réponses. Android peut télécharger des ressources. Les bibliothèques Google peuvent transmettre des données techniques selon leurs règles. Aucun remplacement silencieux par un service distant.
- **ChatGPT et API** : la demande et son contexte sont transmis directement au fournisseur choisi. Les images jointes manuellement ne partent qu’après validation du message. Les captures en mode écran complet sont décrites séparément ci-dessous. Les limites et politiques du fournisseur s’appliquent. L’option store est désactivée pour les requêtes Responses, sans garantie d’absence de journaux.
- **Pont Mac** : les demandes passent par le Mac appairé avant de rejoindre le service sélectionné.
- **WhatsApp et Messenger** — En mode vocal WhatsApp, le nom est recherché dans l’application et la conversation est ouverte avant confirmation. Cela peut marquer des messages comme lus. Kestrel lit le nom et le texte à voix haute. La confirmation est reconnue localement. En mode manuel, après confirmation, le sélecteur reçoit le texte et la recherche du destinataire ou la conversation ouverte reçoit le texte validé. Kestrel vérifie les contrôles de la fenêtre localement.
- **SMS** — Kestrel lit uniquement le numéro que tu choisis dans le sélecteur Android. L’autorisation SMS ne vaut jamais confirmation du message. Le bouton « Envoyer ce SMS » transmet le numéro et le contenu au service SMS du téléphone. L’opérateur peut facturer plusieurs segments. L’option brouillon ouvre la messagerie pour un envoi manuel.
- **Accessibilité** : les séquences vérifient localement la fenêtre et les onglets demandés. La lecture locale des libellés reste disponible. La capture manuelle avec aperçu utilise la sélection Android.
- **Écran complet avec ChatGPT** — Option désactivée par défaut, activable dans les réglages. Le service d’accessibilité prend une image complète à chaque demande mains libres adressée à ChatGPT et pour une demande explicite sur l’écran au clavier. Une action peut entraîner d’autres captures de vérification, avec neuf images au maximum par demande. Ces images sont transmises à OpenAI en JPEG sans recadrage, masquage ni aperçu préalable. Les messages, notifications, codes, photos et autres informations visibles peuvent donc être transmis. Pas d’enregistrement continu ni de fichier image créé par Kestrel. Les réponses textuelles peuvent être reprises dans le contexte des demandes suivantes. Arrête la session avant de consulter des données confidentielles. Les protections système Android restent applicables.

Les jetons de connexion, les clés API et le jumelage sont chiffrés avec une clé Android Keystore. Déconnectez ChatGPT dans l’app pour effacer les jetons locaux. Révoquez également l’autorisation du côté du fournisseur si nécessaire. [Guide Android](Android/README.md).

Les informations qui suivent concernent les clients amont.

# Privacy

Kestrel for iPhone has no server of its own, no analytics and no accounts. What you share goes to the AI you choose.

## Voix françaises sur iPhone et iPad

**Gemini 3.8 Flash TTS** est désactivé par défaut. Si tu l’actives, Kestrel transmet à OpenRouter le texte de chaque réponse à lire ou de l’extrait demandé, le nom de la voix et une consigne de prononciation. OpenRouter achemine la synthèse vers Google. Le texte peut contenir des informations privées. Cette requête de synthèse n’inclut ni enregistrement du micro ni capture d’écran. La clé est commune au fournisseur OpenRouter de Kestrel et enregistrée dans le trousseau iOS. Désactiver Gemini TTS arrête les nouvelles demandes de synthèse en ligne et conserve la clé.

Pocket TTS et Siwis synthétisent les réponses et les extraits sur l’appareil. Si le modèle Pocket TTS est absent, le bouton de téléchargement contacte Hugging Face pour récupérer les fichiers de FluidInference. Le texte à prononcer ne fait pas partie de cette requête.

## Apprentissage et transfert sur iPhone et iPad

À partir du build 62, Kestrel peut conserver localement des demandes, des étapes et leurs résultats pour apprendre à refaire une tâche. Après une tâche, il peut envoyer ces informations au modèle choisi pour les analyser. Cela peut entraîner des appels API supplémentaires. Les filtres de données sensibles sont imparfaits. Évite de dicter des secrets.

Les compétences peuvent être synchronisées via un ordinateur associé compatible. Pour en supprimer une, balaie sa ligne vers la gauche dans **Réglages → Compétences acquises**. Un transfert vers le Mac peut inclure la demande, le travail effectué, les étapes restantes et du texte visible à l’écran.

## During a call

| What | Where it goes |
| --- | --- |
| Your voice | Turned into text on the iPhone. The sound isn't sent. |
| Your words, as text | The AI you chose |
| Pictures of the whole screen, including notifications | The AI you chose |
| What was done so far in the request | The AI you chose |

If you set a backup, it gets the same when it takes over. With **Your computer**, everything goes sealed to your own Mac or PC first, then to the service that Claude Code, Codex or Antigravity uses. Each service has its own rules on keeping and training on data.

The code also contains two older ways to run a call, Skydive and an OpenRouter mix. They are hidden in the app. With those, your voice leaves the iPhone too, to OpenAI or ElevenLabs.

## On the iPhone and iPad

- The pairing, keys and sign-ins are in the Keychain.
- Workflow memory holds app names, UI labels, action types and checks from completed requests. Kestrel keeps it on the device, or between your iPhone and iPad with [Shared memory](#shared-memory) on, and uses it as context for the chosen AI when a matching request needs planning. It omits screenshots, coordinates, typed text, URLs and final replies.
- With **Use names from Contacts** on, which it isn't at first, Kestrel reads the names in Contacts to write them right when you say them. It keeps no copy and sends the list nowhere. A name you say is part of your words.
- Reports you copy from **Details** hold fixed words and numbers, not names, screen contents or what you typed.

## Other connections

- **Anthropic, OpenAI or Google** serve their own program to your Mac or PC if you choose **Sign in** and it isn't there, and run the sign-in in your browser. Kestrel never sees your password. The sign-in stays on the computer, in Kestrel's folder or, on a Mac, the Keychain.
- **Apple** gets device details if its control files have to be approved for your iPhone. The files come from a community mirror on GitHub, or jsDelivr if GitHub is blocked.
- **GitHub** is asked a few times a day whether there is a new version, and serves it. It sees your internet address, and Kestrel sends nothing about you. On a Mac or PC you can turn that off under **Settings → Updates**.
- **Hugging Face** serves the voice for spoken replies, once, and on a PC the speech files.
- **Tailscale** carries sealed traffic if you turn on [access from anywhere](Docs/Planner.md#from-anywhere). The address appears in public certificate logs.
- **Your VPN app**, with a free Apple account. The supplied profile sends name lookups to Cloudflare or Google while it is connected.

## On the Mac

The Mac app keeps learned workflows in `~/Library/Application Support/Kestrel/routes.json`. Each device indexes routes by a fingerprint of your normalized request. It saves the same workflow details as the iPhone and iPad and supplies them to the chosen AI when needed. Mac workflows stay on the Mac. iPhone and iPad share theirs only while Shared memory is on.

The bridge keeps its key, and one key for each paired device with its name, in `~/Library/Application Support/Mobile Dive`. On a PC that is `%LOCALAPPDATA%\Kestrel\Phone`. The iPhone gets the names, email addresses and plans of your signed-in accounts so you can pick one. It never gets their tokens.

### Shared memory

[Shared memory](Docs/Planner.md#shared-memory) is off by default. When it is on, facts you tell Kestrel are kept in `memory.json` in that same folder on the computer, readable by your user there, with a copy on each paired iPhone and iPad. They travel over the sealed pairing connection. **The AI you chose gets the saved facts with your requests**, so it can use them, and it decides what is worth saving. It is told never to save passwords, card numbers or codes. No pictures or sound are saved.

The same file holds workflows learned on your iPhone and iPad, in the form described above, so that one can use what the other learned.

Every device paired to that computer can read, add and remove facts. Remove one under **Settings → Shared memory** on an iPhone or iPad, or tell Kestrel to forget it. “Forget everything about me” clears the facts.

To remove everything, see [Remove](Docs/Setup.md#remove).
