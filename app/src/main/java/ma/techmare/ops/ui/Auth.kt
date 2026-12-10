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
            if (meError != null) Banner(meError!!, Tone.ba) { Gap(); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Btn("Try again", { app.refresh() }, small = true); Btn("Sign out", { app.store.signOut(); signedIn = false }, small = true) } }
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
    MonoT("OPERATIONS")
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
        if (challenge == null && (!email.contains("@") || pw.isEmpty())) { err = "Enter your email and password."; return }
        if (challenge != null && code.isBlank()) { err = "Enter the code."; return }
        busy = true; err = null
        scope.launch {
            val r = app.api.login(server, email.trim(), pw, if (challenge != null) code.trim() else null, challenge)
            busy = false
            when {
                r.token != null -> { app.store.baseUrl = server; app.store.token = r.token; app.store.email = email.trim(); onDone(pw) }
                r.challenge != null -> { challenge = r.challenge; err = r.error; code = "" }
                else -> { err = r.error; if (r.error?.contains("expired") == true) challenge = null }
            }
        }
    }
    AuthFrame {
        if (challenge == null) {
            Lead("Sign in", size = 40)
            Small("With the account the owner made for you in the backoffice.")
            Field("E-mail", email, { email = it; err = null }, email = true, placeholder = "name@techmare.ma")
            Field("Password", pw, { pw = it; err = null }, password = true)
            err?.let { Err(it) }
            Gap(8); Btn("Continue", { submit() }, kind = Kind.Primary, full = true, busy = busy)
            Gap(12); MonoT("After 5 wrong attempts, the account is locked for 15 minutes.")
            Gap(16)
            if (!showServer) LinkBtn("Store address…", { showServer = true }, C.annot)
            else Field("Store address", server, { server = it }, hint = "https://…", mono = true)
        } else {
            Lead("Verification code", size = 36)
            Small("Open your authenticator app and enter the 6-digit code for $email.")
            Field("Code", code, { code = it; err = null }, number = false, mono = true, placeholder = "123 456")
            err?.let { Err(it) }
            Gap(8); Btn("Sign in", { submit() }, kind = Kind.Primary, full = true, busy = busy)
            Gap(12); MonoT("Lost your phone? Enter a recovery code (xxxx-xxxx) instead.")
            Gap(12); Btn("Start again", { challenge = null; pw = ""; err = null }, full = true)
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
        MonoT("FIRST SIGN-IN · ${app.me?.optString("email")}", C.rust); Lead("Choose your password", size = 34)
        Small("The temporary password only works once.")
        if (known == null) Field("Temporary password", cur, { cur = it }, password = true)
        Field("New password", n1, { n1 = it; err = null }, hint = "10 characters minimum", password = true)
        Field("Confirm", n2, { n2 = it; err = null }, password = true)
        err?.let { Err(it) }
        Gap(8)
        Btn("Continue", {
            if (n1.length < 10) { err = "At least 10 characters."; return@Btn }
            if (n1 != n2) { err = "The two passwords don't match."; return@Btn }
            busy = true
            scope.launch {
                try { app.api.post("/me/password", jo("current" to cur, "password" to n1)); onDone() } catch (e: ApiError) { err = e.message }
                busy = false
            }
        }, kind = Kind.Primary, full = true, busy = busy)
        Gap(12); Btn("Sign out", { scope.launch { app.api.logout(); app.store.signOut(); app.api.onSignedOut?.invoke() } }, full = true)
    }
}

/** Owner and Admin must turn on two-step sign-in before using the app (src/roles.js needs2fa). */
@Composable
fun Forced2fa(onDone: () -> Unit) {
    AuthFrame {
        MonoT("REQUIRED FOR YOUR ROLE", C.rust); Lead("Turn on two-step sign-in", size = 34)
        Small("Your role can change settings and publish to the store, so a password alone isn't enough.")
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
        Btn("Start", { busy = true; scope.launch { try { val d = app.api.post("/me/2fa/start") as org.json.JSONObject; secret = d.getString("secret"); uri = d.getString("uri") } catch (e: ApiError) { err = e.message }; busy = false } }, kind = Kind.Primary, full = true, busy = busy)
        err?.let { Err(it) }
        return
    }
    Gap(8)
    Body("1. Install Google Authenticator, Authy or 2FAS.")
    Body("2. Add TECHMARE:")
    Gap(4)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Btn("Open in the app", { runCatching { app.ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { app.toast("No authenticator app found.") } }, small = true)
        Btn("Copy the key", { copy(app.ctx, secret!!); app.toast("Key copied") }, small = true)
    }
    Gap(4); MonoT(secret!!.chunked(4).joinToString(" "), C.carbon, 14, true)
    Gap(8); Body("3. Enter the 6-digit code it shows:")
    Field("Code", code, { code = it; err = null }, mono = true, placeholder = "123456")
    err?.let { Err(it) }
    Btn("Verify and turn on", {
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
        Text("Your recovery codes", style = T.h3)
        Small("If you lose your phone, enter one of these instead of the 6-digit code. Each works once. They won't be shown again: keep them offline.")
        Gap(8)
        codes.chunked(2).forEach { pair -> Row { pair.forEach { MonoT(it, C.carbon, 15, true, Modifier.weight(1f).padding(vertical = 4.dp)) } } }
        Gap(8)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Copy", { copy(app.ctx, codes.joinToString("\n")); app.toast("Codes copied") }, small = true)
            Btn("I've saved them", onDone, kind = Kind.Primary, small = true)
        }
    }
}

fun copy(ctx: Context, t: String) {
    (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("TECHMARE", t))
}
