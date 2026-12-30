package fr.altorbe.kestrel

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.imageResource
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*

private val Ink = Color(0xff13264A)
private val Blue = Color(0xff1954D9)
private val Paper = Color(0xffF4F7FC)
private val Muted = Color(0xff465B78)
private val Card = RoundedCornerShape(24.dp)
private val theme = lightColorScheme(primary = Blue, background = Paper, surface = Color.White,
    onBackground = Ink, onSurface = Ink, onSurfaceVariant = Muted, primaryContainer = Color(0xffDDE9FF))

@Composable fun Kestrel(a: MainActivity) {
    MaterialTheme(colorScheme = theme) {
        BackHandler(a.page != "home") { a.page = "home" }
        Surface(Modifier.fillMaxSize(), color = Paper) {
            when (a.page) {
                "apps" -> Apps(a)
                "settings" -> Options(a)
                else -> Home(a)
            }
        }
        if (a.askCapture) AlertDialog(
            onDismissRequest={a.askCapture=false}, title={Text("Analyser une fenêtre")},
            text={Text("Choisis une seule application dans le panneau Android. Kestrel prendra une image puis arrêtera le partage. Évite les informations sensibles. Reviens ici pour vérifier l’aperçu et choisir de l’envoyer ou de le supprimer.")},
            confirmButton={Button(onClick=a::captureScreen) {Text("Choisir la fenêtre")}},
            dismissButton={TextButton(onClick={a.askCapture=false}) {Text("Annuler")}})
        if (a.screenConsent) AlertDialog(
            onDismissRequest={a.screenConsent=false},
            title={Text("Partager l’écran complet avec ChatGPT ?")},
            text={Text("En mains libres, chaque demande à ChatGPT inclura une image complète de l’écran, y compris les messages et notifications visibles. Les demandes sur l’écran au clavier et les vérifications après une action incluent aussi une image. Aucune capture continue. Désactive cette option dans Réglages pour arrêter.")},
            confirmButton={Button(onClick={a.setScreenContext(true)}) { Text("Activer") }},
            dismissButton={TextButton(onClick={a.screenConsent=false}) { Text("Annuler") }})
        if (a.showConsent) AlertDialog(
            onDismissRequest = { a.showConsent = false },
            title = { Text("Navigation facultative") },
            text = { Text("Le service d’accessibilité peut lire le contenu de la fenêtre active. Sur ta demande, il fait défiler, enchaîne les étapes demandées, revient en arrière, lit les libellés, les résume localement ou sélectionne un onglet de navigation demandé (Historique, Favoris, Bibliothèque, Abonnements et onglets de Google Horloge). La navigation traite les libellés localement. Avec l’option Écran complet, les images de l’écran sont envoyées à ChatGPT sans masquage. Après ton accord, Kestrel peut rechercher le destinataire et saisir le texte confirmé dans la messagerie. Aucune surveillance continue. Tu peux le désactiver à tout moment dans Android. Les autres commandes fonctionnent sans lui.") },
            confirmButton = { TextButton(onClick = { a.showConsent = false; a.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Ouvrir les réglages") } },
            dismissButton = { TextButton(onClick = { a.showConsent = false }) { Text("Plus tard") } })
        a.pending?.let { d ->
            val number = if (d.email || d.chat != null) null else smsNumber(d.recipient)
            val direct = number != null && a.hasSms()
            AlertDialog(onDismissRequest = a::stopAll,
                title = { Text(when { d.chat != null -> "Message · " + d.chat.title; d.email -> "Préparer un mail ?"; direct -> "Envoyer ce SMS ?"; else -> "Préparer un SMS ?" }) },
                text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("À " + (number ?: d.recipient), fontWeight = FontWeight.Bold)
                    Text(d.body, Modifier.padding(vertical = 14.dp))
                    if (d.chat != null) {
                        Text("Choisis un contact dans la messagerie pour vérifier le destinataire et envoyer toi-même. Si la bonne discussion est déjà ouverte, tu peux autoriser Kestrel à envoyer ce seul message après vérification du nom exact et du texte.",style=MaterialTheme.typography.bodySmall)
                        if (d.chat==Chat.WA) TextButton(onClick={a.reviewByVoice(d)}) {
                            Text("Rechercher et confirmer à la voix")
                        }
                        TextButton(onClick={a.forwardChat(d,false)}) { Text("Choisir dans ${d.chat.title}") }
                    } else if (!d.email) {
                        Text(if (direct) "L’envoi peut être facturé par ton opérateur. Confirme ce message uniquement."
                            else if (number == null) "Sélectionne le numéro du destinataire avant de confirmer."
                            else "L’autorisation Android active l’envoi direct. Chaque SMS exige ensuite ta confirmation.",
                            style = MaterialTheme.typography.bodySmall)
                        if (number != null) TextButton(onClick={a.chooseNumber(d)}) { Text("Changer le numéro") }
                        TextButton(onClick={a.approve(d)}) { Text("Ouvrir le brouillon dans Messages") }
                    }
                } },
                confirmButton = {
                    when {
                        d.chat!=null -> Button(onClick={a.forwardChat(d,true)}) { Text("Envoyer dans la discussion ouverte") }
                        d.email -> Button(onClick={a.approve(d)}) { Text("Ouvrir le brouillon") }
                        number == null -> Button(onClick={a.chooseNumber(d)}) { Text("Choisir le numéro") }
                        !direct -> Button(onClick={a.requestSms(d)}) { Text("Autoriser les SMS") }
                        else -> Button(onClick={a.sendApproved(d)}) { Text("Envoyer ce SMS") }
                    }
                },
                dismissButton = { TextButton(onClick = a::stopAll) { Text("Annuler") } })
        }
    }
}

@Composable private fun Home(a: MainActivity) {
    val keyboard = LocalSoftwareKeyboardController.current
    val power = remember { a.getSystemService(android.os.PowerManager::class.java) }
    val resting = a.listening || a.busy || a.handsFree || a.awaitingSpeech || power.isPowerSaveMode ||
        power.currentThermalStatus >= android.os.PowerManager.THERMAL_STATUS_MODERATE
    val dy by if (resting) remember { mutableFloatStateOf(0f) } else
        rememberInfiniteTransition(label = "vol").animateFloat(-5f,5f,infiniteRepeatable(tween(2500,easing=FastOutSlowInEasing),RepeatMode.Reverse),label="altitude")
    var largeImage by remember { mutableStateOf(false) }
    val idle = a.result.isEmpty() && a.photo == null
    if (largeImage) a.photo?.let { image ->
        AlertDialog(onDismissRequest={largeImage=false},text={Image(image.asImageBitmap(),"Aperçu de la capture",Modifier.fillMaxWidth().heightIn(max=530.dp))},
            confirmButton={TextButton(onClick={largeImage=false}){ Text("Fermer") }},
            dismissButton={TextButton(onClick={largeImage=false; a.removePhoto();a.draft=""}){ Text("Supprimer") }})
    }
    Box(Modifier.fillMaxSize()) {
        Image(painterResource(R.drawable.sky),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xff14376A).copy(.44f),Color.Transparent,Color(0xff102856).copy(.1f)))))
        Image(painterResource(R.drawable.grass),null, Modifier.fillMaxWidth().align(Alignment.BottomCenter),contentScale=ContentScale.FillWidth)
        Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 9.dp),verticalAlignment = Alignment.CenterVertically) {
                Text("Kestrel",color=Color.White,fontSize=30.sp,fontWeight=FontWeight.Bold,letterSpacing=(-1).sp)
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { a.showApps() }) { Icon(Icons.Rounded.Apps,"Applications",tint=Color.White) }
                IconButton(onClick = { a.page="settings" },modifier=Modifier.background(Color.White.copy(.18f),CircleShape)) {
                    Icon(Icons.Rounded.Tune,"Réglages",tint=Color.White)
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f),contentAlignment=Alignment.Center) {
                // Kestrel atlas: upper half is the torso, lower half the whole bird.
                val atlas = ImageBitmap.imageResource(R.drawable.bird)
                val bird = remember(atlas) { BitmapPainter(atlas, IntOffset(0, atlas.height / 2), IntSize(atlas.width, atlas.height / 2)) }
                Image(bird,null,Modifier.fillMaxWidth(if(idle) .79f else .54f).fillMaxHeight(.96f)
                    .graphicsLayer { translationY=dy.dp.toPx(); rotationZ = dy * 0.45f },contentScale=ContentScale.Fit)
            }
            Surface(Modifier.fillMaxWidth().heightIn(max=510.dp),shape=RoundedCornerShape(topStart=32.dp,topEnd=32.dp),color=Color.White) {
                Column(Modifier.navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal=22.dp).padding(top=23.dp,bottom=17.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).background(if(a.listening) Color.Red else Color(0xff158765),CircleShape))
                        Text(if(a.listening) "Écoute · "+a.voice.activeEngine else if(a.awaitingSpeech) "Réponse vocale" else if(a.busy) "En cours" else if(a.engine==Engine.CHATGPT && a.screenEnabled) "ChatGPT · écran complet" else if(a.engine==Engine.NANO && a.localScreen) "Gemini Nano · écran local" else a.engine.title,Modifier.padding(start=8.dp).weight(1f).clickable { a.page="settings" },color=Muted,fontSize=13.sp)
                        IconButton(onClick={a.setAudio(!a.speaking)},modifier=Modifier.size(38.dp)) {
                            Icon(if(a.speaking) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,"Lecture audio",tint=Blue)
                        }
                    }
                    if(idle) {
                        Text("Que puis-je faire\npour toi ?",fontFamily=FontFamily.Serif,fontSize=35.sp,lineHeight=38.sp,letterSpacing=(-1).sp)
                    } else {
                        if(a.last.isNotBlank()) Text(a.last, color=Muted,fontSize=14.sp,maxLines=2)
                        if(a.photo!=null) Row(verticalAlignment=Alignment.CenterVertically) {
                            a.photo?.let { Image(it.asImageBitmap(),"Image choisie",Modifier.size(68.dp).clip(RoundedCornerShape(10.dp)).clickable { largeImage=true }) }
                            Text(if (a.engine==Engine.NANO) "Analyse locale par Gemini Nano." else if(a.engine==Engine.OFF) "Choisis une IA dans Réglages." else "Image à envoyer à ${a.engine.title}.",Modifier.padding(horizontal=8.dp).weight(1f),fontSize=13.sp)
                            IconButton(onClick=a::removePhoto) { Icon(Icons.Rounded.Close,"Retirer") }
                        }
                        if(a.result.isNotEmpty()) Text(a.result,Modifier.heightIn(max=155.dp).verticalScroll(rememberScrollState()),fontSize=19.sp,lineHeight=25.sp)
                        if(a.turns > 0 && !a.busy) TextButton(onClick=a::resetContext) { Text("Nouvelle conversation") }
                        if (a.busy) LinearProgressIndicator(modifier=Modifier.fillMaxWidth())
                    }
                    if (idle && !a.busy && a.engine!=Engine.CHATGPT) {
                        TextButton(onClick=a::configureChat, contentPadding=PaddingValues(0.dp)) {
                            Text("Utiliser ChatGPT sans Mac"); Icon(Icons.Rounded.NorthEast,null,Modifier.size(17.dp))
                        }
                    }
                    if (a.photo==null && !a.capturing && !a.busy && !a.listening) Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                        listOf("Analyser l’écran" to Icons.Rounded.CropFree,"Quelle heure est-il ?" to Icons.Rounded.Schedule,"Ouvre YouTube" to Icons.Rounded.PlayArrow,"Aide" to Icons.AutoMirrored.Rounded.HelpOutline).forEach { (title, icon) ->
                            Surface(onClick={a.removePhoto(); a.submit(if (title=="Analyser l’écran") "Analyse l’écran" else title)}, shape=CircleShape,color=Paper) {
                                Row(Modifier.padding(horizontal=14.dp,vertical=11.dp),verticalAlignment=Alignment.CenterVertically) {
                                    Icon(icon,null,Modifier.size(17.dp),tint=Blue)
                                    Text(title,Modifier.padding(start=6.dp),fontSize=13.sp)
                                }
                            }
                        }
                    }
                    val send = { keyboard?.hide(); a.submit(a.draft) }
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        TextField(value=a.draft,onValueChange={a.draft=it.take(2000)},enabled=!a.listening && !a.busy,
                            modifier=Modifier.weight(1f),shape=RoundedCornerShape(25.dp),maxLines=3,
                            colors=TextFieldDefaults.colors(unfocusedContainerColor=Paper,focusedContainerColor=Paper,
                                focusedIndicatorColor=Color.Transparent,unfocusedIndicatorColor=Color.Transparent),
                            placeholder={ Text("Écrire ici…") },
                            leadingIcon={IconButton(onClick=a::choosePhoto) { Icon(Icons.Rounded.AddPhotoAlternate,"Joindre une image") }},
                            keyboardOptions=KeyboardOptions(imeAction=ImeAction.Send),keyboardActions=KeyboardActions(onSend={ send() }))
                        val stop = a.handsFree || a.listening || a.busy || a.awaitingSpeech || a.capturing
                        val typed = a.draft.isNotBlank()
                        FilledIconButton(onClick={if(stop) a.stopAll() else if(typed) send() else a.startVoice()},
                            modifier=Modifier.size(60.dp),colors=IconButtonDefaults.filledIconButtonColors(containerColor=if(stop) Color(0xffB92A42) else Blue)) {
                            Icon(if(stop) Icons.Rounded.Stop else if(typed) Icons.Rounded.ArrowUpward else Icons.Rounded.Mic,
                                if(stop) "Arrêter" else if(typed) "Envoyer" else "Parler",Modifier.size(29.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun Header(label:String,a:MainActivity) {
    Row(Modifier.fillMaxWidth().padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically) {
        IconButton(onClick={a.page="home"}) { Icon(Icons.AutoMirrored.Rounded.ArrowBack,"Retour") }
        Text(label,fontSize=26.sp,fontWeight=FontWeight.Bold)
    }
}
@Composable private fun Apps(a:MainActivity) {
    Column(Modifier.safeDrawingPadding().imePadding().padding(horizontal=18.dp)) {
        Header("Applications",a)
        OutlinedTextField(a.filter,{a.filter=it},placeholder={Text("Filtrer les applications")},modifier=Modifier.fillMaxWidth(),shape=Card,singleLine=true,
            trailingIcon={IconButton(onClick={a.filter=""}){Icon(Icons.Rounded.Clear,"Effacer")}})
        val list = a.apps.filter { key(it.label).contains(key(a.filter)) }
        Text("${list.size} applications",Modifier.padding(12.dp),color=Muted)
        LazyColumn(Modifier.clip(Card).background(Color.White)) {
            items(list) { app ->
                ListItem(headlineContent={Text(app.label)},modifier=Modifier.clickable{a.open(app)},
                    trailingContent={Icon(Icons.Rounded.NorthEast,null,tint=Blue)})
            }
        }
    }
}
@Composable private fun Section(title:String,content:@Composable ColumnScope.()->Unit) {
    Surface(shape=Card,modifier=Modifier.fillMaxWidth()) {
        Column(Modifier.padding(19.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text(title,fontWeight=FontWeight.SemiBold,fontSize=19.sp)
            content()
        }
    }
}
@Composable private fun Options(a:MainActivity) {
    var link by remember { mutableStateOf("") }
    var expand by remember { mutableStateOf(false) }
    Column(Modifier.safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(horizontal=18.dp),
        verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Header("Réglages",a)
        LiveSettings(a)
        Permissions(a)
        SearchCorrections(a)
        if (a.engine==Engine.CHATGPT) Section("Contexte visuel") {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Écran complet avec ChatGPT",Modifier.weight(1f))
                Switch(a.screenEnabled,{ if(it) a.screenConsent=true else a.setScreenContext(false) })
            }
            Text("Une image sans masquage par demande mains libres et après les actions à vérifier. Messages et notifications visibles inclus.",color=Muted)
        }
        AiOptions(a)
        Section("Reconnaissance vocale") {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Gemini · dictée avancée",Modifier.weight(1f))
                Switch(a.voice.preferAdvanced,{ a.stopAll(); a.voice.configure(it) })
            }
            Text(a.voice.status,color=Muted)
            if (a.voice.activeEngine.isNotEmpty()) Text("Dernière écoute · "+a.voice.activeEngine,color=Muted)
            Text("En mode local, le son reste sur ce téléphone. La dictée Android prend le relais si le modèle local est indisponible.",color=Muted)
            if (a.voice.preferAdvanced) OutlinedButton(onClick={ a.stopAll(); a.voice.configure(true,true) }) {
                Text("Préparer ou réessayer")
            }
        }
        Section("Voix de l’assistant") {
            AssistantVoice(a)
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Lire les réponses",Modifier.weight(1f)); Switch(a.speaking,a::setAudio)
            }
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Conversation mains libres",Modifier.weight(1f)); Switch(a.conversation,a::talkMode)
            }
            Text("Active ce mode puis touche le micro. Parle directement, même dans une autre application. Aucun mot d’activation requis. La dictée locale reprend après chaque réponse. Tes demandes peuvent être transmises à l’IA choisie. Dis « arrêt » pendant l’écoute ou utilise la notification. Fin au verrouillage ou après 5 minutes sans demande.",color=Muted)
        }
        if (a.engine==Engine.MAC) Section("IA via ton Mac") {
            Text("Les questions, les consignes « Fais… » et les images que tu joins sont transmises au fournisseur choisi via Kestrel. Les commandes locales restent sur le téléphone.",color=Muted)
            if(!a.linked) {
                Text("Même Wi-Fi • Sur le Mac, ouvre Réglages → iPhone et iPad → Afficher le code → Copier le lien. Colle le lien à usage unique ici.")
                OutlinedTextField(link,{link=it.take(1000)},modifier=Modifier.fillMaxWidth(),singleLine=true,
                    visualTransformation=PasswordVisualTransformation(),label={Text("Lien Kestrel")},
                    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
                Button(onClick={a.connect(link);link=""},enabled=!a.busy && link.isNotBlank()){Text("Associer le Mac")}
            } else {
                OutlinedButton(onClick={expand=true},enabled=a.models.isNotEmpty()) { Text(a.model.ifBlank { "Choisir un modèle" }) }
                DropdownMenu(expanded=expand,onDismissRequest={expand=false}) {
                    a.models.forEach { id -> DropdownMenuItem(text={Text(id)},onClick={a.selectModel(id);expand=false}) }
                }
                Row { TextButton(onClick=a::refresh,enabled=!a.busy){ Text("Actualiser") }; TextButton(onClick=a::forget){ Text("Oublier ce Mac") } }
            }

            if(a.bridgeNote.isNotEmpty()) Text(a.bridgeNote,color=Blue)
        }
        Section("Navigation") {
            TextButton(onClick={a.startVoice(test=true)}) { Text("Tester le micro sans exécuter de commande (12 s)") }
            Text("« Ouvre Horloge puis affiche le chronomètre puis reviens dans Kestrel », « Lis l’écran », « descends », « retour » ou « ouvre Notes puis descends », « ouvre YouTube puis appuie sur Abonnements ». Avec Gemini Nano, essaie « résume cet écran ». La lecture des libellés visibles est locale et peut divulguer leur contenu à voix haute.", color=Muted)
            OutlinedButton(onClick={a.showConsent=true}) { Text(if(a.access) "Gérer l’accès activé" else "Configurer l’accessibilité") }
            Text("Ajoute la tuile Kestrel FR aux réglages rapides pour ouvrir l’assistant depuis une autre application.",color=Muted)
            if(!a.notificationsEnabled()) TextButton(onClick=a::notificationPermission) { Text("Autoriser la notification d’arrêt") }
        }
        Text("Kestrel FR ${BuildConfig.VERSION_NAME}  ·  Android\nAltorbe • D’après Kestrel d’afreedy • Apache 2.0", modifier=Modifier.padding(bottom=24.dp),color=Muted,fontSize=13.sp)
    }
}


@Composable private fun AiOptions(a: MainActivity) {
    var expanded by remember { mutableStateOf(false) }
    var modelsOpen by remember { mutableStateOf(false) }
    val provider = a.engine
    Section("Intelligence artificielle") {
        Box {
            OutlinedButton(onClick={expanded=true},modifier=Modifier.fillMaxWidth()) {
                Text(provider.title); Spacer(Modifier.weight(1f)); Icon(Icons.Rounded.ArrowDropDown,null)
            }
            DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                Engine.entries.forEach { e -> DropdownMenuItem(text={Text(e.title)},onClick={expanded=false;a.selectEngine(e)}) }
            }
        }
        if (provider==Engine.OFF) {
            Text("Ouvre des apps et lance des recherches sans compte. Pour discuter, choisis une IA ci-dessus.", color=Muted)
            Button(onClick={a.selectEngine(Engine.CHATGPT)}) { Text("Configurer ChatGPT") }
        } else if (provider==Engine.NANO) {
            LaunchedEffect(Unit) { a.nanoCheck() }
            Text("Le modèle fonctionne sur le téléphone. Un téléchargement initial peut être nécessaire. Aucune bascule automatique vers le cloud.",color=Muted)
            Text(a.nanoStatus)
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Raisonnement approfondi",Modifier.weight(1f))
                Switch(a.localThinking,{ a.configureLocal(it,a.localScreen) })
            }
            Text("Pour une question difficile, commence par « Réfléchis » ou active ce mode. Les réponses peuvent prendre plus de temps.",color=Muted)
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Écran complet en local",Modifier.weight(1f))
                Switch(a.localScreen,{ a.configureLocal(a.localThinking,it) })
            }
            Text("Kestrel revient au premier plan pendant le calcul local, puis retrouve ton application. Si le raisonnement est actif, mentionne l’écran pour inclure une image. Aucune image envoyée à ChatGPT en mode local.",color=Muted)
            OutlinedButton(enabled=!a.busy,onClick=a::prepareNano) { Text("Préparer le modèle local") }
        } else {
            Text("Les demandes non reconnues localement et les images jointes seront transmises au service choisi. Les trois derniers échanges de texte restent en mémoire pour les questions de suivi.",color=Muted)
        }
        if (provider==Engine.CHATGPT) {
            Text("Connexion directe à OpenAI, sans Mac. L’accès dépend de ton abonnement et de ses limites.",color=Muted)
            if (a.loginLabel.isBlank()) {
                Button(onClick={a.signIn()},enabled=!a.busy,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Color.Black)) {
                    Text("Continuer avec ChatGPT")
                }
            } else {
                Text(a.loginLabel, fontWeight=FontWeight.SemiBold)
                Box {
                    OutlinedButton(onClick={if(a.chatModels.isEmpty()) a.refreshChat() else modelsOpen=true}, enabled=!a.busy) {
                        Text(a.chatModels.find { it.first==a.chatModel }?.second ?: a.chatModel.ifBlank { "Charger les modèles" })
                    }
                    DropdownMenu(expanded=modelsOpen,onDismissRequest={modelsOpen=false}) {
                        a.chatModels.forEach { option -> DropdownMenuItem(text={Text(option.second)},onClick={a.selectChat(option.first);modelsOpen=false}) }
                    }
                }
                TextButton(onClick=a::refreshChat, enabled=!a.busy) { Text("Actualiser les modèles") }
                TextButton(onClick={a.signIn()}, enabled=!a.busy) { Text("Renouveler la connexion") }
                TextButton(onClick={a.signIn(true)},enabled=!a.busy) { Text("Changer de compte") }
                TextButton(onClick=a::signOut) { Text("Se déconnecter") }
            }
        }
        if (provider.api) {
            var token by remember(provider) { mutableStateOf("") }
            var model by remember(provider) { mutableStateOf(a.apiName(provider)) }
            Text("Facturation API distincte. La clé est chiffrée sur cet appareil.",color=Muted)
            OutlinedTextField(model,{model=it.take(140)},modifier=Modifier.fillMaxWidth(),singleLine=true,label={Text("Identifiant du modèle")})
            OutlinedTextField(token,{token=it.take(1024)},modifier=Modifier.fillMaxWidth(),singleLine=true,
                visualTransformation=PasswordVisualTransformation(),label={Text("Clé API")},
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
            Row {
                Button(onClick={a.saveApi(model,token);token=""},enabled=!a.busy){ Text("Enregistrer") }
                TextButton(onClick={a.deleteApi();token="";model=""}) { Text("Supprimer") }
            }
        }
        if (a.busy) TextButton(onClick={a.stopAll();a.bridgeNote="Opération interrompue."}) { Text("Arrêter") }
        if (provider!=Engine.MAC && a.bridgeNote.isNotBlank()) Text(a.bridgeNote,color=Blue)
    }
}

@Composable private fun Permissions(a: MainActivity) {
    var expanded by remember { mutableStateOf(false) }
    var revision by remember { mutableIntStateOf(0) }
    val request = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { revision++ }
    DisposableEffect(a) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) revision++
        }
        a.lifecycle.addObserver(observer)
        onDispose { a.lifecycle.removeObserver(observer) }
    }
    val details = {
        a.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            android.net.Uri.fromParts("package",a.packageName,null)))
    }
    val grants = remember(revision,expanded) {
        buildList {
            add("Microphone" to android.Manifest.permission.RECORD_AUDIO)
            add("Notifications" to android.Manifest.permission.POST_NOTIFICATIONS)
            add("Envoi de SMS" to android.Manifest.permission.SEND_SMS)
            val lan = "android.permission.ACCESS_LOCAL_NETWORK"
            if (a.packageManager.getPackageInfo(a.packageName,android.content.pm.PackageManager.GET_PERMISSIONS)
                    .requestedPermissions?.contains(lan)==true) add("Réseau local" to lan)
        }.map { (title,id) ->
            Triple(title,id,if (id==android.Manifest.permission.POST_NOTIFICATIONS) a.notificationsEnabled()
                else a.checkSelfPermission(id)==android.content.pm.PackageManager.PERMISSION_GRANTED)
        }
    }
    val access = Hands.active != null
    val enabled = grants.count { it.third } + if (access) 1 else 0
    Section("Autorisations") {
        Row(Modifier.fillMaxWidth().clickable { expanded = !expanded },verticalAlignment=Alignment.CenterVertically) {
            Text("$enabled sur ${grants.size+1} activées", Modifier.weight(1f),color=Muted)
            TextButton(onClick={expanded = !expanded}) { Text(if(expanded) "Réduire" else "Gérer") }
        }
        if (expanded) {
            for ((title,id,ok) in grants) {
                HorizontalDivider()
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text(title, Modifier.weight(1f))
                    TextButton(onClick={
                        if (ok || (id==android.Manifest.permission.POST_NOTIFICATIONS && android.os.Build.VERSION.SDK_INT<33))
                            details() else request.launch(id)
                    }) { Text(if(ok) "Autorisé" else "Autoriser") }
                }
            }
            HorizontalDivider()
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Navigation par accessibilité", Modifier.weight(1f))
                TextButton(onClick={a.showConsent=true}) { Text(if(access) "Activée" else "Configurer") }
            }
            Text("Le micro démarre à ta demande. Chaque SMS exige ta confirmation. Pour une capture manuelle, Android te demande de choisir la fenêtre. Le mode Écran complet avec ChatGPT fonctionne sans aperçu.",color=Muted)
            OutlinedButton(onClick=details,modifier=Modifier.fillMaxWidth()) { Text("Réglages Android de Kestrel") }
        }
    }
}

private fun frenchTone(id:String) = when(id) {
    "star16" -> "Féminine · médium grave"
    "star02" -> "Féminine · médium"
    "star08" -> "Féminine · grave"
    "star12" -> "Féminine · médium aigu"
    "star04" -> "Masculine · médium aigu"
    "star05" -> "Masculine · grave"
    "star11" -> "Masculine · jeune"
    "star13" -> "Masculine · médium"
    else -> "Français"
}

@Composable private fun AssistantVoice(a: MainActivity) {
    val synth=a.voice.synthesis
    var expanded by remember { mutableStateOf(false) }
    val idle = !a.busy && !a.handsFree && !a.listening
    Row(verticalAlignment=Alignment.CenterVertically) {
        Text("Synthèse générative locale",Modifier.weight(1f))
        Switch(synth.enabled,{ a.stopAll(); synth.configure(it) },enabled=idle)
    }
    if (synth.enabled) {
        Box {
            OutlinedButton(onClick={expanded=true},enabled=idle && synth.choices.isNotEmpty(),
                modifier=Modifier.fillMaxWidth()) {
                Text(frenchTone(synth.selected)+" · "+synth.selected,Modifier.weight(1f))
                Icon(Icons.Rounded.ArrowDropDown,"Choisir une voix")
            }
            DropdownMenu(expanded=expanded,onDismissRequest={expanded=false}) {
                synth.choices.forEach { name ->
                    DropdownMenuItem(text={ Text(frenchTone(name)+" · "+name) },onClick={
                        expanded=false
                        a.stopAll()
                        synth.configure(true,name)
                    })
                }
            }
        }
    } else {
        Text("Vitesse Android · "+String.format(java.util.Locale.FRANCE,"%.2f ×",a.voice.androidRate))
        Slider(value=a.voice.androidRate,onValueChange={a.voice.setRate(it)},valueRange=0.7f..1.4f,steps=13,enabled=idle)
    }
    Text(synth.status,color=Muted)
    if (synth.enabled && !synth.preparing && !synth.status.startsWith("Voix prête")) {
        TextButton(onClick={synth.prepare(true)},enabled=idle) { Text("Télécharger ou réessayer") }
    }
    Button(onClick={
        if (a.awaitingSpeech) a.stopAll()
        else a.voice.say("Bonjour, je suis Kestrel. À pied, le trajet dure quarante-six minutes.")
    },enabled=idle && !synth.preparing,modifier=Modifier.fillMaxWidth()) {
        Text(if(a.awaitingSpeech) "Arrêter la lecture" else "Écouter un aperçu")
    }
    if (synth.engine.isNotEmpty()) Text("Dernière lecture · "+synth.engine,color=Muted)
}

@Composable private fun SearchCorrections(a:MainActivity) {
    var expanded by remember { mutableStateOf(false) }
    var heard by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    TextButton(onClick={expanded=!expanded}) {
        Text(if (expanded) "Fermer les corrections" else "Corriger mes recherches vocales")
    }
    if (expanded) Section("Recherches vocales") {
        Text("Après « cherche », remplace une expression complète mal comprise. Les corrections restent sur ce téléphone et ne modifient ni les messages ni les saisies au clavier.",color=Muted)
        OutlinedTextField(heard,{heard=it.take(160)},label={Text("Expression entendue")},singleLine=true)
        OutlinedTextField(query,{query=it.take(160)},label={Text("Recherche souhaitée")},singleLine=true)
        Button(enabled=key(heard).isNotBlank() && query.isNotBlank(),onClick={
            a.saveCorrection(heard,query)
            heard=""; query=""
        }) { Text("Enregistrer la correction") }
        a.corrections.forEach { (name,value) ->
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("$name → $value",Modifier.weight(1f))
                IconButton(onClick={a.removeCorrection(name)}) { Icon(Icons.Rounded.Delete,"Supprimer la correction") }
            }
        }
    }
}

@Composable private fun LiveSettings(a:MainActivity) {
    val voice=a.voice
    var editing by remember { mutableStateOf(false) }
    var secret by remember { mutableStateOf("") }
    Section("GPT Live Transcribe") {
        Text("OpenAI reçoit les passages audio détectés, le nom de l’application active et des mots-clés associés. Les voix alentour peuvent être captées. API facturée séparément. Secours local hors ligne.",color=Muted)
        if (voice.hasKey) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Transcription en ligne",Modifier.weight(1f))
                Switch(voice.liveEnabled,{a.stopAll();voice.enableLive(it)})
            }
        }
        if (editing) {
            DisposableEffect(Unit) {
                val flag=android.view.WindowManager.LayoutParams.FLAG_SECURE
                val protected=a.window.attributes.flags and flag!=0
                a.window.addFlags(flag)
                onDispose { if (!protected) a.window.clearFlags(flag) }
            }
            OutlinedTextField(value=secret,onValueChange={secret=it.trim()},modifier=Modifier.fillMaxWidth(),
                label={ Text("Clé API OpenAI") },singleLine=true,visualTransformation=PasswordVisualTransformation(),
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password,autoCorrectEnabled=false))
            Button(enabled=secret.isNotBlank(),onClick={
                a.stopAll()
                voice.enableLive(true,secret)
                secret=""
                editing=false
            }) { Text("Enregistrer et activer") }
            TextButton(onClick={secret="";editing=false}) { Text("Annuler") }
        } else {
            TextButton(onClick={a.stopAll();editing=true}) { Text(if(voice.hasKey) "Changer la clé" else "Ajouter ma clé API") }
            if (voice.hasKey) TextButton(onClick={ a.stopAll(); voice.removeLiveKey() }) { Text("Supprimer la clé de transcription") }
        }
        if (voice.liveNote.isNotBlank()) Text(voice.liveNote,color=Muted)
        if (!editing && voice.hasKey) {
            Button(onClick={if(a.listening) a.stopAll() else a.testTranscription()}) {
                Text(if(a.listening) "Arrêter" else "Tester sans exécuter")
            }
            if(a.liveTestResult.isNotBlank()) Text(a.liveTestResult)
        }
    }
}
