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
        if (a.showConsent) AlertDialog(
            onDismissRequest = { a.showConsent = false },
            title = { Text("Navigation facultative") },
            text = { Text("Le service d’accessibilité peut lire le contenu de la fenêtre active. Sur ta demande, il fait défiler, revient en arrière ou lit les libellés à voix haute. Le texte reste sur ce téléphone. Aucun clic, aucune saisie, aucune surveillance continue. Tu peux le désactiver à tout moment dans Android. Les autres commandes fonctionnent sans lui.") },
            confirmButton = { TextButton(onClick = { a.showConsent = false; a.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Ouvrir les réglages") } },
            dismissButton = { TextButton(onClick = { a.showConsent = false }) { Text("Plus tard") } })
        a.pending?.let { d ->
            AlertDialog(onDismissRequest = a::stopAll, title = { Text(if (d.email) "Préparer un mail ?" else "Préparer un SMS ?") },
                text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text("À " + d.recipient, fontWeight = FontWeight.Bold)
                    Text(d.body, Modifier.padding(vertical = 14.dp))
                    Text("Vérifie ou sélectionne le destinataire dans l’application de messagerie. L’envoi reste manuel.", style = MaterialTheme.typography.bodySmall)
                } },
                confirmButton = { Button(onClick = { a.approve(d) }) { Text("Ouvrir le brouillon") } },
                dismissButton = { TextButton(onClick = a::stopAll) { Text("Annuler") } })
        }
    }
}

@Composable private fun Home(a: MainActivity) {
    val keyboard = LocalSoftwareKeyboardController.current
    val moving = rememberInfiniteTransition(label = "vol")
    val dy by moving.animateFloat(-5f,5f,infiniteRepeatable(tween(2500,easing=FastOutSlowInEasing),RepeatMode.Reverse),label="altitude")
    val idle = a.result.isEmpty() && a.photo == null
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
                        Text(if(a.listening) "Écoute en cours" else if(a.busy) "En cours" else if(a.linked && a.model.isNotBlank()) "Français  ·  Mac associé" else "Français  ·  Mode local",Modifier.padding(start=8.dp).weight(1f),color=Muted,fontSize=13.sp)
                        IconButton(onClick={a.setAudio(!a.speaking)},modifier=Modifier.size(38.dp)) {
                            Icon(if(a.speaking) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,"Lecture audio",tint=Blue)
                        }
                    }
                    if(idle) {
                        Text("Que puis-je faire\npour toi ?",fontFamily=FontFamily.Serif,fontSize=35.sp,lineHeight=38.sp,letterSpacing=(-1).sp)
                    } else {
                        if(a.last.isNotBlank()) Text(a.last, color=Muted,fontSize=14.sp,maxLines=2)
                        if(a.photo!=null) Row(verticalAlignment=Alignment.CenterVertically) {
                            a.photo?.let { Image(it.asImageBitmap(),"Image choisie",Modifier.size(54.dp).clip(RoundedCornerShape(10.dp))) }
                            Text("L’image sera transmise à ton IA via le Mac.",Modifier.padding(horizontal=8.dp).weight(1f),fontSize=13.sp)
                            IconButton(onClick=a::removePhoto) { Icon(Icons.Rounded.Close,"Retirer") }
                        }
                        if(a.result.isNotEmpty()) Text(a.result,Modifier.heightIn(max=155.dp).verticalScroll(rememberScrollState()),fontSize=19.sp,lineHeight=25.sp)
                        if (a.busy) LinearProgressIndicator(modifier=Modifier.fillMaxWidth())
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                        listOf("Quelle heure est-il ?" to Icons.Rounded.Schedule,"Ouvre YouTube" to Icons.Rounded.PlayArrow,"Aide" to Icons.AutoMirrored.Rounded.HelpOutline).forEach { (title, icon) ->
                            Surface(onClick={a.removePhoto(); a.submit(title)}, shape=CircleShape,color=Paper) {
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
                        val stop = a.listening || a.busy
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
        Section("Voix française") {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Text("Lire les réponses",Modifier.weight(1f)); Switch(a.speaking,a::setAudio)
            }
            Text("Dictée et voix Android hors connexion. Le micro s’arrête après une phrase.",color=Muted)
        }
        Section("IA via ton Mac") {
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
            if(a.busy) TextButton(onClick={a.stopAll();a.bridgeNote="Opération interrompue."}) { Text("Arrêter") }
            if(a.bridgeNote.isNotEmpty()) Text(a.bridgeNote,color=Blue)
        }
        Section("Navigation") {
            Text("« Lis l’écran », « descends », « retour » ou « ouvre Notes puis descends ». La lecture des libellés visibles est locale et peut divulguer leur contenu à voix haute.", color=Muted)
            OutlinedButton(onClick={a.showConsent=true}) { Text(if(a.access) "Gérer l’accès activé" else "Configurer l’accessibilité") }
            Text("Ajoute la tuile Kestrel FR aux réglages rapides pour ouvrir l’assistant depuis une autre application.",color=Muted)
            if(!a.notificationsEnabled()) TextButton(onClick=a::notificationPermission) { Text("Autoriser la notification d’arrêt") }
        }
        Text("Kestrel FR ${BuildConfig.VERSION_NAME}  ·  Android\nAltorbe • D’après Kestrel d’afreedy • Apache 2.0", modifier=Modifier.padding(bottom=24.dp),color=Muted,fontSize=13.sp)
    }
}
