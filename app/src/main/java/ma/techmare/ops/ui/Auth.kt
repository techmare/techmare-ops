package ma.techmare.ops.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ma.techmare.ops.data.ApiError
import ma.techmare.ops.data.jo
import ma.techmare.ops.data.strs
import ma.techmare.ops.work.Checks

/** Decides what to show: sign-in, the forced first steps (new password, two-step sign-in), or the app. */
@Composable
fun Root() {
    val app = LocalApp.current
    var signedIn by remember { mutableStateOf(app.store.token != null) }
    var meError by remember { mutableStateOf<String?>(null) }
    var pendingPw by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { app.api.onSignedOut = { app.store.signOut(); app.me = null; signedIn = false } }
    if (!signedIn) { SignIn { pw -> pendingPw = pw; signedIn = true }; return }
    val me = app.me
    if (me == null) {
        LaunchedEffect(app.tick, signedIn) {
            try { app.me = app.api.obj("/me"); meError = null; Checks.schedule(app.ctx, app.store) } catch (e: ApiError) { meError = e.message }
        }
        Column(Modifier.fillMaxSize().background(C.paper).safeDrawingPadding().padding(24.dp)) {
            Brand()
            if (meError != null) Banner(meError!!, Tone.ba) { Gap(); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Btn("Réessayer", { app.refresh() }, small = true); Btn("Se déconnecter", { app.store.signOut(); signedIn = false }, small = true) } }
            else Skeleton(3)
        }
        return
    }
    when {
        me.optInt("must_change") == 1 -> ForcedPassword(pendingPw) { app.me = null; app.refresh() }
        me.optBoolean("need_2fa") -> Forced2fa { app.me = null; app.refresh() }
        else -> Shell()
    }
}

@Composable
fun Brand() {
    Text(buildAnnotatedString { append("TECHMARE"); withStyle(SpanStyle(color = C.signal)) { append(".") } }, style = T.bold.copy(fontSize = 16.sp, letterSpacing = 1.2.sp))
    MonoT("OPÉRATIONS")
}

@Composable
private fun AuthFrame(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().background(C.paper).safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp)) {
        Column(Modifier.widthIn(max = 520.dp)) { Brand(); content() }
    }
}

@Composable
fun SignIn(onDone: (password: String) -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var server by remember { mutableStateOf(app.store.baseUrl) }
    var email by remember { mutableStateOf(app.store.email) }
    var pw by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var challenge by remember { mutableStateOf<String?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showServer by remember { mutableStateOf(false) }
    fun submit() {
        if (challenge == null && (!email.contains("@") || pw.isEmpty())) { err = "Saisissez votre e-mail et votre mot de passe."; return }
        if (challenge != null && code.isBlank()) { err = "Saisissez le code."; return }
        busy = true; err = null
        scope.launch {
            val r = app.api.login(server, email.trim(), pw, if (challenge != null) code.trim() else null, challenge)
            busy = false
            when {
                r.token != null -> { app.store.baseUrl = server; app.store.token = r.token; app.store.email = email.trim(); onDone(pw) }
                r.challenge != null -> { challenge = r.challenge; err = r.error; code = "" }
                else -> { err = r.error; if (r.error?.contains("expiré") == true) challenge = null }
            }
        }
    }
    AuthFrame {
        if (challenge == null) {
            Lead("Connexion", size = 40)
            Small("Avec le compte que le propriétaire vous a créé dans le back-office.")
            Field("E-mail", email, { email = it; err = null }, email = true, placeholder = "prenom@techmare.ma")
            Field("Mot de passe", pw, { pw = it; err = null }, password = true)
            err?.let { Err(it) }
            Gap(8); Btn("Continuer", { submit() }, kind = Kind.Primary, full = true, busy = busy)
            Gap(12); MonoT("Après 5 essais incorrects, le compte est bloqué 15 minutes.")
            Gap(16)
            if (!showServer) LinkBtn("Adresse de la boutique…", { showServer = true }, C.annot)
            else Field("Adresse de la boutique", server, { server = it }, hint = "https://…", mono = true)
        } else {
            Lead("Code de vérification", size = 36)
            Small("Ouvrez votre application d’authentification et saisissez le code à 6 chiffres pour $email.")
            Field("Code", code, { code = it; err = null }, number = false, mono = true, placeholder = "123 456")
            err?.let { Err(it) }
            Gap(8); Btn("Se connecter", { submit() }, kind = Kind.Primary, full = true, busy = busy)
            Gap(12); MonoT("Téléphone perdu ? Saisissez un code de secours (xxxx-xxxx) à la place.")
            Gap(12); Btn("Recommencer", { challenge = null; pw = ""; err = null }, full = true)
        }
    }
}

/** Accounts made with a temporary password change it before anything else (the server enforces this too). */
@Composable
fun ForcedPassword(known: String?, onDone: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var cur by remember { mutableStateOf(known ?: "") }
    var n1 by remember { mutableStateOf("") }
    var n2 by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    AuthFrame {
        MonoT("PREMIÈRE CONNEXION · ${app.me?.optString("email")}", C.rust); Lead("Choisissez votre mot de passe", size = 34)
        Small("Le mot de passe temporaire ne sert qu’une fois.")
        if (known == null) Field("Mot de passe temporaire", cur, { cur = it }, password = true)
        Field("Nouveau mot de passe", n1, { n1 = it; err = null }, hint = "10 caractères minimum", password = true)
        Field("Confirmer", n2, { n2 = it; err = null }, password = true)
        err?.let { Err(it) }
        Gap(8)
        Btn("Continuer", {
            if (n1.length < 10) { err = "Au moins 10 caractères."; return@Btn }
            if (n1 != n2) { err = "Les deux mots de passe ne correspondent pas."; return@Btn }
            busy = true
            scope.launch {
                try { app.api.post("/me/password", jo("current" to cur, "password" to n1)); onDone() } catch (e: ApiError) { err = e.message }
                busy = false
            }
        }, kind = Kind.Primary, full = true, busy = busy)
        Gap(12); Btn("Se déconnecter", { scope.launch { app.api.logout(); app.store.signOut(); app.api.onSignedOut?.invoke() } }, full = true)
    }
}

/** Owner and Admin must turn on two-step sign-in before using the app (src/roles.js needs2fa). */
@Composable
fun Forced2fa(onDone: () -> Unit) {
    AuthFrame {
        MonoT("OBLIGATOIRE POUR VOTRE RÔLE", C.rust); Lead("Activez la double authentification", size = 34)
        Small("Votre rôle peut changer les réglages et publier sur la boutique : un mot de passe seul ne suffit pas.")
        TwoFaSetup(onDone)
    }
}

/** Shared by the forced step and My security: start, add to the authenticator app, verify, show recovery codes once. */
@Composable
fun TwoFaSetup(onDone: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var secret by remember { mutableStateOf<String?>(null) }
    var uri by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var codes by remember { mutableStateOf<List<String>?>(null) }
    var busy by remember { mutableStateOf(false) }
    val c = codes
    if (c != null) { RecoveryCodes(c, onDone); return }
    if (secret == null) {
        Gap(8)
        Btn("Commencer", { busy = true; scope.launch { try { val d = app.api.post("/me/2fa/start") as org.json.JSONObject; secret = d.getString("secret"); uri = d.getString("uri") } catch (e: ApiError) { err = e.message }; busy = false } }, kind = Kind.Primary, full = true, busy = busy)
        err?.let { Err(it) }
        return
    }
    Gap(8)
    Body("1. Installez Google Authenticator, Authy ou 2FAS.")
    Body("2. Ajoutez TECHMARE :")
    Gap(4)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Btn("Ouvrir dans l’app", { runCatching { app.ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { app.toast("Aucune application d’authentification trouvée.") } }, small = true)
        Btn("Copier la clé", { copy(app.ctx, secret!!); app.toast("Clé copiée") }, small = true)
    }
    Gap(4); MonoT(secret!!.chunked(4).joinToString(" "), C.carbon, 14, true)
    Gap(8); Body("3. Saisissez le code à 6 chiffres affiché :")
    Field("Code", code, { code = it; err = null }, mono = true, placeholder = "123456")
    err?.let { Err(it) }
    Btn("Vérifier et activer", {
        busy = true
        scope.launch {
            try { val d = app.api.post("/me/2fa/enable", jo("code" to code.trim())) as org.json.JSONObject; codes = d.getJSONArray("recovery").strs() } catch (e: ApiError) { err = e.message }
            busy = false
        }
    }, kind = Kind.Primary, full = true, busy = busy)
}

@Composable
fun RecoveryCodes(codes: List<String>, onDone: () -> Unit) {
    val app = LocalApp.current
    Card {
        Text("Vos codes de secours", style = T.h3)
        Small("Si vous perdez votre téléphone, saisissez un de ces codes à la place du code à 6 chiffres. Chacun fonctionne une fois. Ils ne seront plus affichés : gardez-les hors ligne.")
        Gap(8)
        codes.chunked(2).forEach { pair -> Row { pair.forEach { MonoT(it, C.carbon, 15, true, Modifier.weight(1f).padding(vertical = 4.dp)) } } }
        Gap(8)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Copier", { copy(app.ctx, codes.joinToString("\n")); app.toast("Codes copiés") }, small = true)
            Btn("Je les ai enregistrés", onDone, kind = Kind.Primary, small = true)
        }
    }
}

fun copy(ctx: Context, t: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("TECHMARE", t))
}
