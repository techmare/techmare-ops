package ma.techmare.ops.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ma.techmare.ops.data.ApiError
import ma.techmare.ops.data.Fr
import ma.techmare.ops.data.a
import ma.techmare.ops.data.b
import ma.techmare.ops.data.d
import ma.techmare.ops.data.i
import ma.techmare.ops.data.jo
import ma.techmare.ops.data.keyList
import ma.techmare.ops.data.l
import ma.techmare.ops.data.o
import ma.techmare.ops.data.objs
import ma.techmare.ops.data.s
import ma.techmare.ops.data.strs
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

// ---------- Reports ----------
private val DEFS = mapOf(
    "revenue" to "Total of orders delivered in the period (delivery date), delivery fees included.",
    "cash" to "Orders marked « cash received » in the period.",
    "aov" to "Delivered revenue ÷ number of delivered orders.",
    "placed" to "Orders placed in the period, whatever their status today.",
    "confirmRate" to "Share of placed orders that were confirmed (and not cancelled before).",
    "failRate" to "Failed deliveries ÷ orders handed to the courier in the period.",
    "margin" to "Sale price − cost, for sold used units that have a cost recorded.",
)

@Composable
fun ReportsScreen() {
    val app = LocalApp.current
    var days by rememberMem("rDays", "30")
    var from by rememberMem("rFrom")
    var to by rememberMem("rTo")
    val t = to.ifBlank { Fr.isoDay(0) }
    val fr = from.ifBlank { Fr.isoDay((days.toLongOrNull() ?: 30) - 1) }
    val l = load(fr, t) { app.api.obj("/reports?from=$fr&to=$t") }
    Screen(onRefresh = { l.reload() }) {
        Gap(8)
        MonoT("$fr → $t · dates in UTC")
        Seg(listOf("7" to "7 days", "30" to "30 days", "90" to "90 days", "365" to "12 months").map { Triple(it.first, it.second, null) }, if (from.isBlank()) days else "", { days = it; from = ""; to = "" })
        LinkBtn("Choose dates…", {
            app.ask = Ask("Period", ok = "Show", fields = listOf(AskField("from", "From (YYYY-MM-DD)", fr), AskField("to", "To (YYYY-MM-DD)", t))) { v ->
                val ok = runCatching { LocalDate.parse(v["from"]); LocalDate.parse(v["to"]) }.isSuccess
                if (!ok) "Dates like 2026-12-01." else { from = v["from"]!!; to = v["to"]!!; null }
            }
        })
        Btn("Export orders", { exportSheet(app, "orders", "Orders") }, small = true)
        Loaded(l) { r ->
            fun pct(x: Double?) = x?.let { "${Math.round(it * 100)} %" } ?: "—"
            @Composable fun K(label: String, value: String, def: String, sub: String? = null, m: Modifier) {
                Column(m.padding(2.dp).androidx_click { app.ask = Ask(label, def, "OK") { null } }) { Kpi(label, value, sub, Modifier.fillMaxWidth()) }
            }
            Small("Tap a figure to see how it's counted.")
            Gap(4)
            Row { K("Delivered revenue", Fr.dh(r.l("revenue")), DEFS["revenue"]!!, "${r.i("delivered")} delivered", Modifier.weight(1f)); K("Cash received", Fr.dh(r.o("cash").l("amount")), DEFS["cash"]!!, "${r.o("cash").i("n")} order(s)", Modifier.weight(1f)) }
            Row { K("Average delivered order", r.d("aov")?.let { Fr.dh(it.toLong()) } ?: "—", DEFS["aov"]!!, null, Modifier.weight(1f)); K("Orders placed", Fr.num(r.i("placed")), DEFS["placed"]!!, "${r.i("cancelled")} cancelled", Modifier.weight(1f)) }
            Row { K("Confirmation rate", pct(r.d("confirmRate")), DEFS["confirmRate"]!!, null, Modifier.weight(1f)); K("Failed deliveries", pct(r.d("failRate")), DEFS["failRate"]!!, "${r.i("failed")} of ${r.i("shipped")} handed over", Modifier.weight(1f)) }
            if (r.has("margin") && !r.isNull("margin") && app.may("costs")) r.o("margin").let { m ->
                K("Margin on used units", Fr.dh(m.l("margin")), DEFS["margin"]!!, "${m.i("withCost")} of ${m.i("units")} sold unit(s) have a cost", Modifier.fillMaxWidth())
            }
            val dl = r.a("days").objs()
            Sec("Delivered revenue per day", "max ${Fr.dh(dl.maxOfOrNull { it.l("revenue") } ?: 0)}")
            Bars(dl.map { it.l("revenue") }, "Delivered revenue per day, total ${Fr.dh(dl.sumOf { it.l("revenue") })}")
            Sec("Top products", "delivered orders")
            val top = r.a("top").objs()
            if (top.isEmpty()) Small("Nothing delivered in this period.")
            top.forEach { x -> ListRow(minH = 48.dp) { Body(x.s("name"), Modifier.weight(1f)); MonoT("${x.i("qty")} ×", C.carbon); Text(Fr.dh(x.l("revenue")), style = T.num) } }
            Sec("Cities", "delivered orders")
            val cities = r.a("cities").objs()
            if (cities.isEmpty()) Small("Nothing delivered in this period.")
            cities.forEach { x -> ListRow(minH = 48.dp) { Body(x.s("city").replaceFirstChar { it.uppercase() }, Modifier.weight(1f)); MonoT("${x.i("n")}", C.carbon); Text(Fr.dh(x.l("revenue")), style = T.num) } }
            Sec("Orders placed in the period, by status today")
            val bs = r.o("byStatus")
            if (bs.length() == 0) Small("No orders in this period.")
            Flow { Fr.ST.keys.filter { bs.i(it) > 0 }.forEach { k -> ChipT("${Fr.status(k)} · ${bs.i(k)}", statusTone(k)) } }
        }
    }
}

// ---------- Activity log ----------
private val KINDS_FR = Fr.AKIND

@Composable
fun AuditScreen(arg: String) {
    val app = LocalApp.current
    var q by rememberMem("aQ")
    var kind by rememberMem("aKind")
    var who by rememberMem("aWho")
    val extra = remember(q, kind, who) { mutableStateListOf<JSONObject>() }
    var next by remember(q, kind, who) { mutableStateOf<String?>(null) }
    val qs = listOfNotNull(q.takeIf { it.isNotBlank() }?.let { "q=" + android.net.Uri.encode(it) }, kind.takeIf { it.isNotBlank() }?.let { "kind=$it" }, who.takeIf { it.isNotBlank() }?.let { "who=" + android.net.Uri.encode(it) }).joinToString("&")
    val l = load(qs) { app.api.obj("/audit?$qs") }
    Screen(onRefresh = { l.reload() }) {
        Gap(8)
        Small("Who did what, newest first. Kept as long as the store exists.")
        SearchField(q, { q = it }, "Order ref, product, IP…")
        Loaded(l) { r ->
            if (next == null && extra.isEmpty()) next = r.s("next").ifBlank { null }
            Select("Type", linkedMapOf("" to "Everything") + r.a("kinds").strs().associateWith { KINDS_FR[it] ?: it }, kind, { kind = it })
            Select("Person", linkedMapOf("" to "Everyone") + r.a("people").strs().associateWith { it }, who, { who = it })
            val rows = r.a("rows").objs() + extra
            if (rows.isEmpty()) Empty("Nothing matches.")
            rows.forEach { x ->
                val warn = x.s("action").startsWith("login.") && x.s("action") != "login.ok"
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                    MonoT("${Fr.whenStr(x.s("created_at"))} · ${x.s("user_email").substringBefore("@").ifBlank { "—" }}${if (x.s("ip").isNotBlank()) " · " + x.s("ip") else ""}")
                    Text(Fr.action(x.s("action")), style = T.bold, color = if (warn) C.red else C.carbon)
                    if (x.s("detail").isNotBlank()) Small(niceDetail(x.s("detail")).take(160))
                }
                Hr()
            }
            val nx = next
            if (nx != null) Btn("Older →", { app.run(refresh = false) { val m = app.api.obj("/audit?" + listOf(qs, "before=$nx").filter { it.isNotBlank() }.joinToString("&")); extra.addAll(m.a("rows").objs()); next = m.s("next").ifBlank { null } } }, full = true)
        }
    }
}

private fun niceDetail(d: String): String {
    if (!d.startsWith("{")) return d
    val parts = Regex("\"(\\w+)\":\\s*(\"((?:[^\"\\\\]|\\\\.)*)\"?|[\\d.]+|true|false|null)").findAll(d).map { m ->
        val (k, raw, str) = Triple(m.groupValues[1], m.groupValues[2], m.groups[3]?.value)
        if (str != null) (if (str.length > 30) k else "$k : $str") else "$k : $raw"
    }.toList()
    return if (parts.isNotEmpty()) "changed " + parts.joinToString(", ") else d.take(80)
}

// ---------- Commerce settings ----------
@Composable
fun SettingsScreen() {
    val app = LocalApp.current
    val l = load { Triple(app.api.obj("/settings"), app.api.obj("/commerce"), app.api.obj("/alert-kinds")) }
    Screen(onRefresh = { l.reload() }) {
        Gap(8)
        Small("The rules customers read (in French). Each change shows at once on every page that uses it.")
        Loaded(l) { (st, com, al) -> SettingsBody(st, com, al) }
    }
}

@Composable
private fun SettingsBody(st: JSONObject, com: JSONObject, al: JSONObject) {
    val app = LocalApp.current
    val labels = linkedMapOf("com_delay" to "Delivery time", "site_wa_hours" to "WhatsApp hours", "site_warranty_new" to "Warranty, new (months)", "site_warranty_used" to "Warranty, used (months)", "com_returns" to "Returns", "com_warranty_excl" to "Not covered by the warranty", "com_warranty_remedy" to "What a warranty claim gives the customer")
    val c = remember(com) { mutableStateMapOf<String, String>().apply { labels.keys.forEach { put(it, com.s(it)) } } }
    Sec("Delivery, returns, warranty, support")
    Field("Delivery time (French, e.g. 24 à 48 h)", c["com_delay"]!!, { c["com_delay"] = it.take(30) })
    Field("WhatsApp hours (optional)", c["site_wa_hours"]!!, { c["site_wa_hours"] = it.take(60) }, placeholder = "7j/7, 9h à 21h")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Field("Warranty, new (months)", c["site_warranty_new"]!!, { c["site_warranty_new"] = it.filter(Char::isDigit).take(2) }, Modifier.weight(1f), number = true)
        Field("Warranty, used (months)", c["site_warranty_used"]!!, { c["site_warranty_used"] = it.filter(Char::isDigit).take(2) }, Modifier.weight(1f), number = true)
    }
    Field("Returns (FAQ and « Livraison & retours »)", c["com_returns"]!!, { c["com_returns"] = it.take(600) }, lines = 3)
    Field("Not covered by the warranty (one per line)", c["com_warranty_excl"]!!, { c["com_warranty_excl"] = it.take(800) }, lines = 5)
    Field("What a warranty claim gives the customer", c["com_warranty_remedy"]!!, { c["com_warranty_remedy"] = it.take(600) }, lines = 3)
    Small("Empty = « On examine le problème et on vous répond avec la solution prévue par la garantie. » Check returns and warranty wording against Moroccan law 31-08 before changing it.")
    Btn("Review and save…", {
        val changed = labels.keys.filter { c[it].orEmpty().trim() != com.s(it).trim() }
        if (changed.isEmpty()) { app.toast("Nothing changed."); return@Btn }
        app.ask = Ask("Save and show on the store?", changed.joinToString("\n") { "• " + labels[it] }, "Save") { app.api.put("/commerce", JSONObject(c.toMap())); app.toast("Saved"); null }
    }, kind = Kind.Primary, full = true)

    Sec("Show in Google", right = { ChipT(if (st.b("indexing")) "On" else "Hidden", if (st.b("indexing")) Tone.ok else Tone.ne) })
    Small(if (st.b("indexing")) "Search engines can list the store." else "The store is hidden from Google (useful while there are demo products). The link still works.")
    Btn(if (st.b("indexing")) "Hide from Google" else "Show in Google", {
        app.ask = Ask(if (st.b("indexing")) "Hide the store from Google?" else "Let Google list the store?", if (st.b("indexing")) "" else "Remove demo products first if the store is going live for real.", "Confirm", danger = st.b("indexing")) {
            app.api.put("/settings", jo("indexing" to !st.b("indexing"))); app.toast(if (st.b("indexing")) "Hidden from Google" else "Show in Google"); null
        }
    }, kind = if (st.b("indexing")) Kind.Danger else Kind.Primary, small = true)

    Sec("Delivery fees")
    Small("Shown to customers as soon as they type their city, and added to the total. All empty = « fees given on the confirmation call ».")
    var dd by remember(st) { mutableStateOf(st.s("delivery_default")) }
    var free by remember(st) { mutableStateOf(st.s("delivery_free_over")) }
    var cities by remember(st) { mutableStateOf(st.s("delivery_cities")) }
    Field("Default fee (DH, other cities)", dd, { dd = it.filter(Char::isDigit) }, number = true, placeholder = "40")
    Field("Free delivery from (DH, optional)", free, { free = it.filter(Char::isDigit) }, number = true, placeholder = "3000")
    Field("Price per city (one per line: City = fee)", cities, { cities = it }, lines = 8, placeholder = "Agadir = 20\nMarrakech = 30", mono = true)
    val bad = cities.lines().map { it.trim() }.filter { it.isNotBlank() && !Regex("^[^=:]+[=:]\\s*\\d+\\s*(dh)?$", RegexOption.IGNORE_CASE).matches(it) }
    if (bad.isNotEmpty()) Banner("Lines ignored (use « City = fee »): " + bad.joinToString(", "), Tone.wa)
    Btn("Save fees", {
        app.run(refresh = true) { val r = app.api.put("/settings", jo("delivery_default" to dd, "delivery_free_over" to free, "delivery_cities" to cities)) as JSONObject; app.toast("Saved (${r.o("rules").a("cities").length()} cities)") }
    }, full = true)
    Gap(4)
    LinkBtn("Test a city's fee", {
        app.ask = Ask("Which fee for…", ok = "Work it out", fields = listOf(AskField("city", "City"), AskField("total", "Cart total (DH)", "1000", number = true))) { v ->
            val city = v["city"].orEmpty().trim().lowercase(); val total = v["total"]?.toLongOrNull() ?: 0
            val map = cities.lines().mapNotNull { Regex("^([^=:]+)[=:]\\s*(\\d+)").find(it.trim())?.let { m -> m.groupValues[1].trim().lowercase() to m.groupValues[2].toLong() } }.toMap()
            val fee = when { free.toLongOrNull()?.let { total >= it } == true -> 0L; map[city] != null -> map[city]!!; else -> dd.toLongOrNull() }
            app.toast(if (fee == null) "No fee: « fees given on the call »" else if (fee == 0L) "Free delivery" else "${Fr.dh(fee)}" + if (map[city] == null && fee > 0) " · default fee (city not listed)" else ""); null
        }
    })

    Sec("Telegram alerts")
    Small("What is sent to your Telegram. This app also checks for new orders on its own.")
    val off = remember(al) { mutableStateListOf<String>().apply { addAll(al.a("off").strs()) } }
    al.o("kinds").keyList().forEach { k ->
        CheckRow(Fr.ALERTS[k] ?: al.o("kinds").s(k), k !in off, { on ->
            if (on) off.remove(k) else off.add(k)
            app.run(refresh = false, onError = { e -> if (on) off.add(k) else off.remove(k); app.toast(e.message ?: "") }) { app.api.put("/alert-kinds", jo("off" to JSONArray(off.toList()))); app.toast("${Fr.ALERTS[k] ?: k}: ${if (on) "on" else "off"}") }
        })
    }
    var tg by remember { mutableStateOf<String?>(null) }
    var tgBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Btn("Send test alert", {
        tgBusy = true; tg = "Sending…"
        scope.launch {
            tg = try {
                val r = app.api.post("/telegram-test") as JSONObject
                val e = r.s("error")
                when {
                    r.b("ok") -> "Sent. Check your Telegram."
                    !r.b("has_token") || !r.b("has_chat") -> "Not set up: missing " + listOfNotNull("TELEGRAM_BOT_TOKEN".takeIf { !r.b("has_token") }, "TELEGRAM_CHAT_ID".takeIf { !r.b("has_chat") }).joinToString(" and ") + " in Cloudflare."
                    e.contains("unauthorized", true) -> "The bot token is wrong or was revoked. Copy the current token from @BotFather into TELEGRAM_BOT_TOKEN."
                    e.contains("chat not found", true) -> "Chat not found. Check TELEGRAM_CHAT_ID and press Start in your bot."
                    e.contains("blocked", true) -> "You blocked the bot. Unblock it in Telegram and press Start."
                    else -> "Telegram refused: $e"
                }
            } catch (x: ApiError) { x.message }
            tgBusy = false
        }
    }, kind = Kind.Primary, small = true, busy = tgBusy)
    tg?.let { Small(it) }
    Gap(24)
}

// ---------- Team & roles ----------
@Composable
fun TeamScreen() {
    val app = LocalApp.current
    val l = load { app.api.arr("/users").objs() to app.api.obj("/roles") }
    Screen(onRefresh = { l.reload() }) {
        Gap(8)
        Small("Roles are checked by the server on every action, including through Claude; the screens only hide what a role can't use.")
        Loaded(l) { (users, rr) ->
            val roles = rr.o("roles"); val perms = rr.o("perms")
            val pick = roles.keyList().filter { !roles.o(it).b("legacy") }
            val myId = app.me?.i("id")
            users.forEach { u ->
                val me = u.i("id") == myId
                val needs2fa = u.s("role") == "owner" || u.s("role") == "admin"
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Body(u.s("name") + if (me) " (you)" else "", style = T.bold); MonoT(u.s("email")) }
                        ChipT(Fr.ROLE[u.s("role")] ?: u.s("role"), Tone.ink)
                    }
                    Flow(gap = 4.dp) {
                        ChipT(if (u.b("totp_enabled")) "2FA on" else if (needs2fa) "2FA required, off" else "2FA off", if (u.b("totp_enabled")) Tone.ok else if (needs2fa) Tone.ba else Tone.wa)
                        if (u.b("must_change")) ChipT("temporary password")
                        if (u.s("locked_until").isNotBlank() && u.s("locked_until") != "null") ChipT("locked", Tone.ba)
                    }
                    MonoT("Last sign-in: ${if (u.s("last_login").isBlank()) "never" else Fr.whenStr(u.s("last_login"))}")
                    if (!me) Flow {
                        Btn("Role…", {
                            app.sheet = Sheet("Role of ${u.s("name")}", pick.map { k -> Action((if (k == u.s("role")) "✓ " else "") + (Fr.ROLE[k] ?: k)) {
                                if (k != u.s("role")) app.ask = Ask("${u.s("name")} becomes ${Fr.ROLE[k]}?", "They will be signed out everywhere, Claude included.", "Change role") { app.api.patch("/users/${u.i("id")}", jo("role" to k)); app.toast("Role changed"); null }
                            } })
                        }, small = true)
                        Btn("Reset password", {
                            app.ask = Ask("New temporary password", "10 characters minimum. Their two-step sign-in is turned off too.", "Reset", fields = listOf(AskField("pw", "Temporary password"))) { v ->
                                if (v["pw"].orEmpty().length < 10) "At least 10 characters." else { app.api.post("/users/${u.i("id")}/reset", jo("password" to v["pw"])); app.toast("Password reset"); null }
                            }
                        }, small = true)
                        Btn("Remove…", { app.ask = Ask("Remove ${u.s("name")} ?", "The account is deleted and signed out everywhere.", "Remove", danger = true) { app.api.delete("/users/${u.i("id")}"); app.toast("Account removed"); null } }, small = true, kind = Kind.Danger)
                    }
                }
                Hr()
            }
            Sec("Add a team member")
            Small("They get a temporary password and choose their own at first sign-in.")
            val f = remember { mutableStateMapOf("name" to "", "email" to "", "role" to "orders", "password" to "") }
            Field("Name", f["name"]!!, { f["name"] = it.take(60) })
            Field("E-mail", f["email"]!!, { f["email"] = it }, email = true)
            Select("Role", pick.associateWith { Fr.ROLE[it] ?: it }, f["role"]!!, { f["role"] = it })
            Field("Temporary password (10 characters min.)", f["password"]!!, { f["password"] = it })
            Btn("Create account", {
                when {
                    f["name"].isNullOrBlank() || !f["email"]!!.contains("@") -> app.toast("Name and email are required.")
                    f["password"]!!.length < 10 -> app.toast("Password: 10 characters minimum.")
                    else -> app.run(ok = "Account created") { app.api.post("/users", JSONObject(f.toMap())); f["name"] = ""; f["email"] = ""; f["password"] = "" }
                }
            }, kind = Kind.Primary, full = true)
            Sec("What each role can do")
            perms.keyList().forEach { p ->
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Body(Fr.PERM[p] ?: perms.s(p), style = T.body.copy(fontSize = 14.sp))
                    MonoT(roles.keyList().filter { (0 until roles.o(it).a("perms").length()).any { i -> roles.o(it).a("perms").getString(i) == p } }.joinToString(" · ") { Fr.ROLE[it] ?: it }.ifBlank { "—" }, C.carbon)
                }
                Hr()
            }
            Small("Owner and Admin must use two-step sign-in. Changing someone's role signs them out everywhere.")
        }
    }
}

// ---------- My security ----------
@Composable
fun SecurityScreen() {
    val app = LocalApp.current
    val me = app.me ?: return
    var setup by remember { mutableStateOf(false) }
    var codes by remember { mutableStateOf<List<String>?>(null) }
    val l = load { app.api.arr("/me/sessions").objs() to runCatching { app.api.arr("/apps").objs() }.getOrDefault(emptyList()) }
    val refreshMe = { app.run(refresh = false) { app.me = app.api.obj("/me") } }
    Screen(onRefresh = { l.reload() }) {
        Gap(8)
        Body("${me.s("name")} · ${Fr.ROLE[me.s("role")]}", style = T.bold); MonoT(me.s("email"))
        val c = codes
        if (c != null) { Gap(8); RecoveryCodes(c) { codes = null } ; return@Screen }
        val on = me.b("totp_enabled")
        Sec("Two-step sign-in", right = { ChipT(if (on) "On" else "Off", if (on) Tone.ok else Tone.wa) })
        Small(if (on) "A code from your app is needed at every sign-in. Lost your phone? Use a recovery code." else "Even if someone steals your password, they can't get in without your phone.")
        val pwCode = listOf(AskField("password", "Password", password = true), AskField("code", "Current code (6 digits)"))
        if (on) Flow {
            Btn("New recovery codes", { app.ask = Ask("New recovery codes", "The old codes will stop working.", "Generate", fields = pwCode) { v -> val r = app.api.post("/me/2fa/recovery", JSONObject(v)) as JSONObject; codes = r.a("recovery").strs(); null } }, small = true)
            if (me.s("role") != "owner" && me.s("role") != "admin") Btn("Turn off", { app.ask = Ask("Turn off two-step sign-in?", ok = "Turn off", danger = true, fields = pwCode) { v -> app.api.post("/me/2fa/disable", JSONObject(v)); app.toast("Two-step sign-in turned off"); refreshMe(); null } }, small = true, kind = Kind.Danger)
        } else if (!setup) Btn("Turn on", { setup = true }, kind = Kind.Primary, small = true)
        else TwoFaSetup { setup = false; refreshMe() }

        Sec("Change my password")
        Small("Your other devices will be signed out.")
        Btn("Change password…", {
            app.ask = Ask("Change my password", ok = "Change", fields = listOfNotNull(
                AskField("current", "Current password", password = true), if (on) AskField("code", "Code (6 digits)") else null,
                AskField("password", "New (10 characters min.)", password = true), AskField("confirm", "Confirm", password = true),
            )) { v ->
                when {
                    v["password"].orEmpty().length < 10 -> "At least 10 characters."
                    v["password"] != v["confirm"] -> "The two passwords don't match."
                    else -> { app.api.post("/me/password", JSONObject(v - "confirm")); app.toast("Password changed"); null }
                }
            }
        }, small = true)

        Loaded(l) { (sessions, apps) ->
            Sec("Signed-in devices", sessions.size.toString(), right = { if (sessions.size > 1) LinkBtn("Sign out all others", {
                app.ask = Ask("Sign out every other device?", "You stay signed in here.", "Sign out", danger = true) { val r = app.api.delete("/me/sessions") as JSONObject; app.toast("${r.i("removed")} device(s) signed out"); null }
            }, C.red) })
            sessions.forEach { s ->
                ListRow(minH = 56.dp) {
                    Column(Modifier.weight(1f)) { Body(device(s.s("user_agent")), style = T.bold); MonoT("${s.s("ip")} · since ${Fr.whenStr(s.s("created_at"))}") }
                    if (s.b("current")) ChipT("This device", Tone.ok) else LinkBtn("Sign out", { app.run(ok = "Device signed out") { app.api.delete("/me/sessions/${s.i("id")}") } }, C.red)
                }
            }
            Sec("Connected apps")
            Small("Apps like Claude that you allowed to manage the store through the MCP server (${app.api.base}/mcp).")
            if (apps.isEmpty()) Small("No connected apps.")
            apps.forEach { a ->
                ListRow(minH = 56.dp) {
                    Column(Modifier.weight(1f)) { Body(a.s("name").ifBlank { "App" }, style = T.bold); MonoT("Connected ${Fr.whenStr(a.s("created_at"))} · last used ${Fr.whenStr(a.s("last_used"))}") }
                    LinkBtn("Sign out", { app.ask = Ask("Disconnect this app?", "It loses access immediately.", "Sign out", danger = true) { app.api.delete("/apps/${a.i("id")}"); app.toast("App disconnected"); null } }, C.red)
                }
            }
        }
    }
}

fun device(ua: String): String {
    if (ua.startsWith("TECHMARE Ops Android")) return "TECHMARE Ops app · " + ua.substringAfter("· ", "Android")
    val os = when { "Android" in ua -> "Android"; "iPhone" in ua || "iPad" in ua -> "iPhone"; "Mac OS" in ua -> "Mac"; "Windows" in ua -> "Windows"; "Linux" in ua -> "Linux"; else -> "Device" }
    val br = when { "Edg/" in ua -> "Edge"; "Chrome/" in ua -> "Chrome"; "Firefox/" in ua -> "Firefox"; "Safari/" in ua -> "Safari"; else -> "" }
    return if (br.isNotBlank()) "$br · $os" else os
}

fun Modifier.androidx_click(onClick: () -> Unit) = this.then(Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick))
