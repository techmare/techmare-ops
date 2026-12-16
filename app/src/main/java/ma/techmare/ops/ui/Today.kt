package ma.techmare.ops.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ma.techmare.ops.BuildConfig
import ma.techmare.ops.data.Fr
import ma.techmare.ops.data.a
import ma.techmare.ops.data.b
import ma.techmare.ops.data.i
import ma.techmare.ops.data.l
import ma.techmare.ops.data.o
import ma.techmare.ops.data.objs
import ma.techmare.ops.data.s
import ma.techmare.ops.data.unitRef
import ma.techmare.ops.work.Checks
import org.json.JSONObject
import java.time.LocalDate

/** Badges on the bottom bar, refreshed every two minutes while the app is open. */
@Composable
fun BadgeLoop() {
    val app = LocalApp.current
    LaunchedEffect(app.tick, app.me) {
        while (true) {
            app.badges["notifs"] = app.store.unreadNotifs()
            if (app.may("orders") || app.may("products") || app.may("units")) runCatching {
                val t = app.api.obj("/today?days=7")
                val bs = t.o("byStatus")
                app.badges["orders"] = bs.i("nouvelle") + bs.i("échec")
                app.badges["stock"] = if (app.may("units")) t.i("usedNoPhotos") + t.i("notInspected") else 0
            }
            delay(120_000)
        }
    }
}

@Composable
fun TodayScreen() {
    val app = LocalApp.current
    var days by remember { mutableIntStateOf(30) }
    val ops = app.may("orders") || app.may("products") || app.may("units")
    val l = load(days) {
        val t = if (ops) app.api.obj("/today?days=$days") else JSONObject()
        val rv = if (app.may("reviews") && !ops) app.api.arr("/reviews?status=pending").length() else t.i("reviews")
        val drafts = if (app.may("content")) app.api.obj("/notes").a("notes").objs().count { it.b("draft") } else 0
        // The new orders themselves (oldest first), for the cards with their two decisions.
        val fresh = if (app.may("orders")) app.api.arr("/orders").objs().filter { it.s("status") == "nouvelle" }.sortedBy { it.i("id") }.take(5) else emptyList()
        Triple(t, rv, drafts) to fresh
    }
    BadgeLoop()
    Screen(refreshing = l.loading && l.data != null, onRefresh = { l.reload() }) {
        val today = LocalDate.now()
        val jours = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
        val mois = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
        Row(verticalAlignment = Alignment.Bottom) {
            Lead("${jours[today.dayOfWeek.value - 1]} ${today.dayOfMonth} ${mois[today.monthValue - 1]}", Modifier.weight(1f))
            Box(Modifier.size(48.dp).clickable(role = Role.Button) { l.reload() }.semantics { contentDescription = "Refresh" }, contentAlignment = Alignment.Center) { Icn(Ic.refresh, null) }
        }
        Small("What needs you first, then how the store is doing. Pull down to refresh.")
        Loaded(l) { (trio, fresh) ->
            val (t, reviews, drafts) = trio
            val bs = t.o("byStatus")
            fun n(k: String) = bs.i(k)
            if (app.may("orders")) {
                Gap(12)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BigTile("To confirm", n("nouvelle").toString(), Modifier.weight(1f), dark = true) { app.mem["oFilter"] = "nouvelle"; app.open("orders") }
                    BigTile("To ship", n("confirmée").toString(), Modifier.weight(1f)) { app.mem["oFilter"] = "confirmée"; app.open("orders") }
                    BigTile("Cash · $days d", Fr.dh(t.o("sales").l("cash")), Modifier.weight(1f), small = true)
                }
                if (fresh.isNotEmpty()) {
                    Sec("01 — Needs you", "${n("nouvelle")} open")
                    fresh.forEach { o -> androidx.compose.runtime.key(o.i("id")) { NewOrderCard(o) } }
                    if (n("nouvelle") > fresh.size) LinkBtn("All ${n("nouvelle")} new orders →", { app.mem["oFilter"] = "nouvelle"; app.open("orders") })
                }
            }
            data class Need(val tone: Tone, val chip: String, val title: String, val sub: String, val act: String, val run: () -> Unit)
            fun pl(n: Int, one: String, many: String) = "$n " + if (n == 1) one else many
            val needs = buildList {
                if (app.may("orders")) {
                    if (n("nouvelle") > 0 && fresh.isEmpty()) {
                        val w = t.a("waiting").objs()
                        add(Need(Tone.ac, "Now", pl(n("nouvelle"), "order", "orders") + " to confirm by phone",
                            if (w.isNotEmpty()) "Oldest waiting: ${Fr.ago(w.first().s("created_at"))} · ${w.joinToString(", ") { it.s("ref") }}" else "", "Open") { app.mem["oFilter"] = "nouvelle"; app.open("orders") })
                    }
                    if (n("échec") > 0) add(Need(Tone.ba, "Problem", pl(n("échec"), "failed delivery", "failed deliveries"), "Retry the delivery or record the parcel's return", "Decide") { app.mem["oFilter"] = "échec"; app.open("orders") })
                    if (n("confirmée") > 0) add(Need(Tone.ac, "Now", pl(n("confirmée"), "order", "orders") + " to hand to the courier", "", "Open") { app.mem["oFilter"] = "confirmée"; app.open("orders") })
                }
                if (app.may("units")) {
                    if (t.i("notInspected") > 0) add(Need(Tone.wa, "Blocked", pl(t.i("notInspected"), "used unit", "used units") + " not inspected", "Can't be sold until the inspection is complete", "Inspect") { app.mem["uFilter"] = "awaiting"; app.open("stock", "units") })
                    if (t.i("usedNoPhotos") > 0) add(Need(Tone.wa, "Blocked", pl(t.i("usedNoPhotos"), "used unit", "used units") + " without their own photos", "No photos of the unit itself: hidden from the homepage, can't be ordered", "Open") { app.mem["uFilter"] = "photos"; app.open("stock", "units") })
                }
                if (app.may("products") && t.i("alerts") > 0) add(Need(Tone.ne, "Later", pl(t.i("alerts"), "customer waits", "customers wait") + " for a restock", "The product is back: send them the WhatsApp message", "Open") { app.open("stock", "inventory") })
                if (app.may("buyins") && t.i("buyins") > 0) add(Need(Tone.ne, "Later", pl(t.i("buyins"), "buy-in request", "buy-in requests"), "Reply with an offer or decline", "View") { app.open("menu", "buyins") })
                if (app.may("reviews") && reviews > 0) add(Need(Tone.ne, "Later", pl(reviews, "review", "reviews") + " to moderate", "", "Moderate") { app.open("menu", "reviews") })
                if (app.may("content") && drafts > 0) add(Need(Tone.ne, "Later", pl(drafts, "note has", "notes have") + " an unpublished draft", "", "Open") { app.open("menu", "notes") })
            }
            Sec("02 — To do", pl(needs.size, "item", "items"))
            if (needs.isEmpty() && fresh.isEmpty()) Empty("Nothing waiting. New orders show up here and on Telegram.") else if (needs.isEmpty()) Small("Nothing else waiting.")
            needs.forEachIndexed { i, nd ->
                ListRow(nd.run, desc = "${nd.chip} : ${nd.title}. ${nd.sub}") {
                    MonoT((i + 1).toString().padStart(2, '0'), modifier = Modifier.padding(top = 2.dp))
                    Column(Modifier.weight(1f)) { ChipT(nd.chip, nd.tone); Gap(4); Body(nd.title, style = T.bold); if (nd.sub.isNotBlank()) Small(nd.sub) }
                    Text("${nd.act} →", style = T.bold.copy(fontSize = 14.sp), color = C.rust)
                }
            }
            if (app.may("orders")) {
                Sec("03 — Orders in progress", "live")
                listOf(listOf("nouvelle" to "New", "confirmée" to "Confirmed", "expédiée" to "Out for delivery"), listOf("échec" to "Failed", "livrée" to "Delivered · 7 days")).forEach { line ->
                Row(Modifier.fillMaxWidth()) {
                    line.forEach { (k, lab) ->
                        val v = if (k == "livrée") t.i("delivered7") else n(k)
                        Column(Modifier.weight(1f).heightIn(min = 72.dp).border(0.5.dp, C.carbon).clickable(role = Role.Button) { app.mem["oFilter"] = k; app.open("orders") }.padding(10.dp).semantics(mergeDescendants = true) {}) {
                            Text(lab, style = T.small.copy(fontSize = 13.sp), color = C.carbon)
                            Text(v.toString(), style = T.big, color = if (v == 0) C.carbon else when (k) { "nouvelle" -> C.rust; "échec" -> C.red; "livrée" -> C.green; else -> C.carbon })
                        }
                    }
                }
                }
                Sec("04 — Sales")
                Seg(listOf(Triple("7", "7 days", null), Triple("30", "30 days", null), Triple("90", "90 days", null)), days.toString(), { days = it.toInt() })
                val s = t.o("sales")
                val avg = if (s.i("delivered") > 0) s.l("cash") / s.i("delivered") else null
                Row { Kpi("Cash collected", Fr.dh(s.l("cash")), modifier = Modifier.weight(1f)); Kpi("Orders placed", s.i("placed").toString(), modifier = Modifier.weight(1f)) }
                Row { Kpi("Average order", avg?.let { Fr.dh(it) } ?: "—", modifier = Modifier.weight(1f)); Kpi("Cancelled", "${s.i("cancelled")}${if (s.i("placed") > 0) " · ${s.i("cancelled") * 100 / s.i("placed")} %" else ""}", modifier = Modifier.weight(1f)) }
                Gap(8); MonoT("Cash received per day · 30 days")
                val per = t.a("perDay").objs().associate { it.s("day") to it.l("cash") }
                val vals = (29 downTo 0).map { per[Fr.isoDay(it.toLong())] ?: 0L }
                Bars(vals, "Cash received per day over 30 days, total ${Fr.dh(vals.sum())}")
                Gap(6); MonoT("Cash on delivery counts once the store has the money (delivered + « cash received »).")
            }
            if (app.may("products") && t.a("lowStock").length() > 0) {
                Sec("05 — Stock to watch", "new, 2 or fewer")
                t.a("lowStock").objs().forEach { p ->
                    ListRow({ app.open("stock", "product", p.i("id").toString()) }, minH = 52.dp) {
                        Body(listOf(p.s("brand"), p.s("name")).joinToString(" ").trim(), Modifier.weight(1f))
                        Text(p.i("stock").toString(), style = T.num, color = if (p.i("stock") == 0) C.red else C.amber)
                    }
                }
            }
            if (t.a("recent").length() > 0) {
                Sec("06 — Recent activity", right = { if (app.may("audit")) LinkBtn("Log →", { app.open("menu", "audit") }) })
                t.a("recent").objs().forEach { r ->
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        MonoT("${Fr.whenStr(r.s("created_at"))} · ${r.s("user_email").substringBefore("@").ifBlank { "boutique" }}")
                        Body(Fr.action(r.s("action")) + (if (r.s("detail").isNotBlank()) " · " + r.s("detail").take(90) else ""), style = T.body.copy(fontSize = 14.sp))
                    }
                    Hr()
                }
            }
        }
    }
}

@Composable
fun Bars(vals: List<Long>, desc: String) {
    val max = (vals.maxOrNull() ?: 0L).coerceAtLeast(1L)
    Row(Modifier.fillMaxWidth().height(72.dp).padding(top = 8.dp).semantics { contentDescription = desc }, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        vals.forEachIndexed { i, v -> Box(Modifier.weight(1f).height((2 + 62 * v / max).toInt().dp).background(if (i == vals.lastIndex) C.rust else C.carbon)) }
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(C.carbon))
}

@Composable
fun StockHub() {
    val app = LocalApp.current
    val l = load { if (app.may("units")) app.api.arr("/units").objs() else emptyList() }
    Screen(onRefresh = { l.reload() }) {
        Lead("Stock")
        if (app.may("units")) { Gap(8); Btn("+ Take in a used unit", { app.go("intake") }, kind = Kind.Primary, full = true) }
        if (app.may("units")) Loaded(l) { units ->
            Sec("Used units · where each one is")
            val st = listOf("awaiting", "inspecting", "repair", "photos", "ready", "live")
            st.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth()) {
                    row.forEach { k ->
                        val c = units.count { it.s("stage") == k }
                        Column(Modifier.weight(1f).heightIn(min = 64.dp).border(0.5.dp, C.carbon).clickable(role = Role.Button) { app.mem["uFilter"] = k; app.go("units") }.padding(8.dp)) {
                            Text(Fr.STAGE[k]!!, style = T.small.copy(fontSize = 12.sp), color = C.carbon)
                            Text(c.toString(), style = T.big, color = if (c == 0) C.carbon else when (k) { "repair" -> C.red; "live" -> C.green; "ready" -> C.rust; else -> C.amber })
                        }
                    }
                }
            }
        }
        Sec("Sections")
        listOf(Triple("products", "Products", "products"), Triple("units", "Used units", "units"), Triple("inventory", "Inventory", "products"), Triple("buyins", "Buy-ins", "buyins"), Triple("media", "Media", "products"))
            .filter { app.may(it.third) }.forEach { (k, l2, _) ->
                ListRow({ app.go(k) }, minH = 56.dp) { Body(l2, Modifier.weight(1f), style = T.bold); Icn(Ic.chevron, null, size = 18.dp) }
            }
    }
}

@Composable
fun MenuScreen() {
    val app = LocalApp.current
    var q by rememberMem("menuQ")
    val groups = listOf(
        "" to listOf("today" to "Today", "notifs" to "Notifications"),
        "Sell" to listOf("orders" to "Orders", "reviews" to "Reviews"),
        "Stock" to listOf("products" to "Products", "units" to "Used units", "inventory" to "Inventory", "buyins" to "Buy-ins", "media" to "Media"),
        "Storefront" to listOf("homepage" to "Homepage", "notes" to "Notes", "pages" to "Pages"),
        "Insight" to listOf("reports" to "Reports", "audit" to "Activity log"),
        "Settings" to listOf("settings" to "Commerce settings", "team" to "Team & roles", "security" to "My security"),
    )
    val kw = mapOf("orders" to "delivery call customer", "units" to "used inspection grade repair", "inventory" to "stock adjust ledger", "buyins" to "sell buy-in", "homepage" to "homepage selection hero banner", "notes" to "guides", "settings" to "delivery fees warranty telegram google", "security" to "2fa password devices", "team" to "members roles", "reports" to "revenue sales", "audit" to "historique")
    val ql = q.trim().lowercase()
    val records = load(ql) {
        if (ql.length < 2) emptyList<Triple<String, String, () -> Unit>>() else buildList {
            if (app.may("orders")) app.api.arr("/orders?q=" + android.net.Uri.encode(ql.take(40))).objs().take(5).forEach { o -> add(Triple(o.s("ref"), "${o.s("customer_name")} · ${o.s("city")}") { app.open("orders", "order", o.i("id").toString()) }) }
            if (app.may("products")) app.api.arr("/products").objs().filter { p -> val ref = if (p.s("condition") == "occasion") unitRef(p.i("id")) else ""; "$ref ${p.s("brand")} ${p.s("name")}".lowercase().contains(ql.replace("tm-u", "tm-u")) }.take(6).forEach { p ->
                val used = p.s("condition") == "occasion"
                add(Triple(if (used) unitRef(p.i("id")) else "Product", "${p.s("brand")} ${p.s("name")}") { if (used && app.may("units")) app.open("stock", "unit", p.i("id").toString()) else app.open("stock", "product", p.i("id").toString()) })
            }
        }
    }
    Screen {
        Gap(12)
        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Body(app.me?.s("name").orEmpty(), style = T.bold); MonoT("${Fr.ROLE[app.role]} · ${app.me?.s("email")}") }
                Btn("My security", { app.go("security") }, small = true)
            }
        }
        SearchField(q, { q = it }, "Section, order, TM-U…, customer")
        val recs = records.data.orEmpty()
        if (recs.isNotEmpty()) {
            Sec("Results")
            recs.forEach { (ref, l2, run) -> ListRow(run, minH = 52.dp) { Text(ref, Modifier.padding(end = 4.dp), style = T.ref); Body(l2, Modifier.weight(1f)); Icn(Ic.chevron, null, size = 18.dp) } }
        }
        var any = false
        groups.forEach { (g, items) ->
            val vis = items.filter { (k, l2) -> app.allowed(k) && (ql.isEmpty() || "$l2 ${kw[k].orEmpty()}".lowercase().contains(ql)) }
            if (vis.isEmpty()) return@forEach
            any = true
            if (g.isNotBlank()) Sec(g)
            vis.forEach { (k, l2) ->
                ListRow({ if (k == "today") app.tabTo("today") else app.go(k) }, minH = 52.dp) {
                    Body(l2, Modifier.weight(1f), style = T.bold)
                    val n = when (k) { "orders" -> app.badges["orders"] ?: 0; "notifs" -> app.badges["notifs"] ?: 0; else -> 0 }
                    if (n > 0) ChipT(n.toString(), Tone.ac)
                    Icn(Ic.chevron, null, size = 18.dp)
                }
            }
        }
        if (!any && recs.isEmpty()) Empty("Nothing matches. Try a reference (TM-…), a customer name or a city.")
        Sec("This phone")
        var on by remember { mutableStateOf(app.store.checksOn) }
        CheckRow("Check for new orders in the background", on, { on = it; app.store.checksOn = it; Checks.schedule(app.ctx, app.store) }, sub = "About every 15 minutes, even with the app closed. Telegram alerts keep working.")
        Gap(8)
        Btn("Sign out", {
            app.ask = Ask("Sign out?", "This phone's session is closed on the server.", "Sign out", danger = true) {
                app.api.logout(); app.store.signOut(); Checks.cancel(app.ctx); app.api.onSignedOut?.invoke(); null
            }
        }, kind = Kind.Danger, full = true)
        Gap(12); MonoT("TECHMARE Ops ${BuildConfig.VERSION_NAME} · ${app.store.baseUrl.removePrefix("https://")}")
    }
}

@Composable
fun NotifsScreen() {
    val app = LocalApp.current
    var v by remember { mutableIntStateOf(0) }
    val list = remember(v) { app.store.notifs() }
    LaunchedEffect(Unit) { app.badges["notifs"] = 0 }
    Screen {
        Gap(8)
        Small("New orders, failed deliveries, buy-ins and reviews found by the background check. Telegram alerts keep working as before.")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
            Btn("Check now", { Checks.runNow(app.ctx); app.toast("Check started") }, small = true)
            if (list.length() > 0) Btn("Mark all as read", { app.store.markNotifsRead(); v++ }, small = true)
        }
        if (list.length() == 0) Empty("No notifications yet.")
        (0 until list.length()).map { list.getJSONObject(it) }.forEach { n ->
            val unread = !n.optBoolean("read")
            ListRow({
                app.store.markNotifsRead(); v++
                val t = n.optString("target")
                when {
                    t.startsWith("order:") -> app.open("orders", "order", t.removePrefix("order:"))
                    t.startsWith("orders:") -> { app.mem["oFilter"] = t.removePrefix("orders:"); app.open("orders") }
                    t == "buyins" -> app.open("menu", "buyins")
                    t == "reviews" -> app.open("menu", "reviews")
                }
            }, selected = unread) {
                if (unread) Box(Modifier.padding(top = 6.dp).size(10.dp).background(C.rust, androidx.compose.foundation.shape.CircleShape))
                Column(Modifier.weight(1f)) {
                    MonoT(Fr.whenStr(java.time.Instant.ofEpochMilli(n.optLong("at")).atOffset(java.time.ZoneOffset.UTC).toLocalDateTime().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))))
                    Body(n.optString("title"), style = T.bold); Small(n.optString("body"))
                }
            }
        }
    }
}
