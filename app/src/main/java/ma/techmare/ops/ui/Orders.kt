package ma.techmare.ops.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ma.techmare.ops.data.Fr
import ma.techmare.ops.data.a
import ma.techmare.ops.data.i
import ma.techmare.ops.data.jo
import ma.techmare.ops.data.l
import ma.techmare.ops.data.objs
import ma.techmare.ops.data.s
import org.json.JSONObject

fun statusTone(s: String) = when (s) { "nouvelle" -> Tone.ac; "échec" -> Tone.ba; "livrée" -> Tone.ok; "expédiée", "confirmée" -> Tone.wa; else -> Tone.ne }

/** Status change with the reasons the server needs. Shared by the list swipe and the order screen. */
fun AppState.move(o: JSONObject, to: String, after: (() -> Unit)? = null) {
    val id = o.i("id"); val from = o.s("status"); val ref = o.s("ref")
    val needsReason = to == "annulée" || to == "échec" || to == "retournée"
    val label = Fr.status(to)
    suspend fun send(reason: String) {
        api.patch("/orders/$id", jo("status" to to, "expect" to from, "reason" to reason.ifBlank { null }))
        val undo = Fr.MOVES[to].orEmpty().any { it.first == from }
        toast("$ref → $label", if (undo) "Undo" to { run(refresh = true) { api.patch("/orders/$id", jo("status" to from, "expect" to to)) } } else null)
        after?.invoke()
    }
    if (needsReason) {
        ask = Ask(
            when (to) { "annulée" -> "Cancel $ref?"; "échec" -> "Delivery failed · $ref"; else -> "Parcel came back · $ref" },
            when (to) { "annulée" -> "The reserved stock goes back on sale. The reason is kept in the history."; "échec" -> "A Telegram alert is sent with the reason."; else -> "The stock goes back on sale. This step is final." },
            if (to == "annulée") "Cancel the order" else "Save", danger = to == "annulée",
            fields = listOf(AskField("reason", if (to == "annulée") "Reason (required)" else "Reason", placeholder = when (to) { "annulée" -> "Customer unreachable 3 times, duplicate…"; "échec" -> "Not home, refused the parcel, wrong address…"; else -> "Returned by the courier on …" })),
        ) { v ->
            val r = v["reason"].orEmpty().trim()
            if (to == "annulée" && r.isEmpty()) "Give a reason for the cancellation." else { send(r); null }
        }
    } else run(refresh = true) { send("") }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen() {
    val app = LocalApp.current
    var filter by rememberMem("oFilter", "active")
    var q by rememberMem("oQ")
    var sort by rememberMem("oSort", "old")
    val l = load(q.trim()) { app.api.arr("/orders" + if (q.isNotBlank()) "?q=" + android.net.Uri.encode(q.trim().take(40)) else "").objs() }
    Screen(refreshing = false, onRefresh = { l.reload() }) {
        SearchField(q, { q = it }, "Ref., name, phone, city")
        val all = l.data.orEmpty()
        val counts = all.groupingBy { it.s("status") }.eachCount()
        val active = setOf("nouvelle", "confirmée", "expédiée", "échec")
        Seg(
            listOf(Triple("active", "To do", all.count { it.s("status") in active }.toString())) +
                Fr.ST.map { (k, v) -> Triple(k, v, (counts[k] ?: 0).toString()) } + Triple("all", "All", all.size.toString()),
            filter, { filter = it },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Small("Swipe an order left for its next step.", Modifier.weight(1f))
            val sorts = linkedMapOf("old" to "Oldest first", "new" to "Newest first", "total" to "Highest amount")
            LinkBtn("Sort ▾", { app.sheet = Sheet("Sort orders", sorts.map { (k, v) -> Action((if (k == sort) "✓ " else "") + v) { sort = k } }) })
        }
        Loaded(l) { _ ->
            val rows = all.filter { filter == "all" || (filter == "active" && it.s("status") in active) || it.s("status") == filter }
                .let { r -> when (sort) { "new" -> r.sortedByDescending { it.i("id") }; "total" -> r.sortedByDescending { it.l("total") }; else -> r.sortedBy { it.i("id") } } }
            if (rows.isEmpty()) Empty(if (q.isNotBlank()) "No order matches « $q »." else "No orders in this list.")
            rows.forEach { o -> key(o.i("id")) { OrderRow(o) } }
        }
    }
}

@Composable
private fun <T> key(k: Any, content: @Composable () -> T) = androidx.compose.runtime.key(k) { content() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrderRow(o: JSONObject) {
    val app = LocalApp.current
    val st = o.s("status")
    val next = if (app.may("orders.edit")) Fr.NEXT[st] else null
    val state = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
        if (v == SwipeToDismissBoxValue.EndToStart && next != null) app.move(o, next.first)
        false
    })
    val items = o.a("items").objs()
    val desc = "${o.s("ref")}, ${Fr.status(st)}, ${o.s("customer_name")}, ${o.s("city")}, ${Fr.dh(o.l("total"))}"
    SwipeToDismissBox(
        state, enableDismissFromStartToEnd = false, enableDismissFromEndToStart = next != null,
        backgroundContent = {
            Box(Modifier.fillMaxSize().background(C.rust).padding(horizontal = 16.dp), contentAlignment = Alignment.CenterEnd) {
                Text("${next?.second ?: ""} →", style = T.bold, color = C.white)
            }
        },
        modifier = Modifier.semantics { if (next != null) customActions = listOf(CustomAccessibilityAction(next.second) { app.move(o, next.first); true }) },
    ) {
        Box(Modifier.background(C.paper)) {
            ListRow({ app.go("order", o.i("id").toString()) }, desc = desc) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(o.s("ref"), style = T.ref); ChipT(Fr.status(st), statusTone(st))
                        if (st == "nouvelle") MonoT(Fr.ago(o.s("created_at")), if (Fr.minutesSince(o.s("created_at")) > 120) C.red else C.annot)
                    }
                    Body("${o.s("customer_name")} · ${o.s("city")}", style = T.bold)
                    Small(items.joinToString(", ") { (if (it.i("qty") > 1) "${it.i("qty")}× " else "") + it.s("name") }, maxLines = 2)
                    if (st == "livrée" && o.s("payment_status") != "reçu") MonoT(Fr.PAY[o.s("payment_status")] ?: "", C.amber)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(Fr.dh(o.l("total")), style = T.num)
                    if (st == "nouvelle" || st == "échec") Box(Modifier.padding(top = 4.dp).size(44.dp).border(1.dp, C.carbon).clickable(role = androidx.compose.ui.semantics.Role.Button) { app.dial(o.s("phone"), o.i("id")) }
                        .semantics { contentDescription = "Call ${o.s("customer_name")}" }, contentAlignment = Alignment.Center) { Icn(Ic.phone, null, size = 18.dp) }
                }
            }
        }
    }
}

@Composable
fun Small(t: String, maxLines: Int) = Text(t, style = T.small, maxLines = maxLines, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)

@Composable
fun OrderScreen(id: Int) {
    val app = LocalApp.current
    val l = load(id) { app.api.obj("/orders/$id") }
    val od = l.data
    val bar: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = od?.let { o ->
        {
            val next = if (app.may("orders.edit")) Fr.NEXT[o.s("status")] else null
            Btn("Call", { app.dial(o.s("phone"), id) }, Modifier.weight(1f), kind = Kind.Dark, trailing = { Icn(Ic.phone, null, C.paper, 18.dp) })
            if (next != null) Btn(next.second, { app.move(o, next.first) }, Modifier.weight(1f), kind = Kind.Primary)
            else Btn("WhatsApp", { app.whatsapp(o.s("phone"), waText(o, app.api.base)) }, Modifier.weight(1f), kind = Kind.Whats)
        }
    }
    Screen(onRefresh = { l.reload() }, bottom = bar) {
        Loaded(l) { o ->
            val st = o.s("status")
            val edit = app.may("orders.edit")
            val items = o.a("items").objs()
            Gap(12)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(o.s("ref"), style = T.ref.copy(fontSize = 16.sp)); ChipT(Fr.status(st), statusTone(st)); MonoT(Fr.whenStr(o.s("created_at")))
            }
            StepTrack(st)
            Gap(4)
            Lead(o.s("customer_name"))
            Body("${o.s("city")} · ${o.s("address")}")
            Row(verticalAlignment = Alignment.Bottom) {
                MonoT(o.s("phone"), C.carbon, 15, true, Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) { MonoT("TO COLLECT"); Text(Fr.dh(o.l("total")), style = T.big) }
            }
            if (o.s("note").isNotBlank()) Banner("Customer note: ${o.s("note")}", Tone.wa, Modifier.padding(top = 8.dp))
            o.a("others").objs().takeIf { it.isNotEmpty() }?.let { others ->
                Banner("Same phone: ${others.joinToString(", ") { "${it.s("ref")} (${Fr.status(it.s("status"))})" }}", Tone.ne, Modifier.padding(top = 8.dp)) {
                    Flow { others.forEach { x -> LinkBtn(x.s("ref"), { app.go("order", x.i("id").toString()) }) } }
                }
            }

            Sec("Contact")
            Btn(waLabel(st), { app.whatsapp(o.s("phone"), waText(o, app.api.base)) }, kind = Kind.Whats, full = true)
            if (edit) { Gap(6); LinkBtn("Log a call result", { app.callFor = id }) }
            if (st == "livrée" && o.s("review_token").isNotBlank()) {
                Gap(4)
                Btn("Ask for a review (WhatsApp)", {
                    app.whatsapp(o.s("phone"), "Bonjour ${Fr.firstName(o.s("customer_name"))}, merci pour votre commande ${o.s("ref")} ! Votre avis nous aide beaucoup : ${app.api.base}/avis/${o.s("review_token")}")
                }, kind = Kind.Whats, small = true)
            }

            if (edit) {
                val moves = Fr.MOVES[st].orEmpty()
                Sec("Step", if (moves.isEmpty()) "final" else null)
                if (moves.isEmpty()) Small("A returned order can't change any more.")
                val inBar = Fr.NEXT[st]?.first
                moves.filter { it.first != inBar }.forEach { (to, lab) ->
                    Btn(lab, { app.move(o, to) }, Modifier.padding(vertical = 3.dp), kind = if (to == "annulée") Kind.Danger else Kind.Secondary, full = true)
                }
                if (inBar != null) Small("The next step (« ${Fr.NEXT[st]!!.second} ») is at the bottom of the screen.")
                if (st == "nouvelle") Small("Confirming is a separate step: call first, log the call, then confirm.")
            }

            Sec("Items", "${items.sumOf { it.i("qty") }} item${if (items.sumOf { it.i("qty") } > 1) "s" else ""}")
            items.forEach { it2 ->
                ListRow(if (app.may("products")) ({ app.open("stock", "product", it2.i("product_id").toString()) }) else null, minH = 52.dp) {
                    Body("${it2.i("qty")} × ${it2.s("name")}", Modifier.weight(1f)); Text(Fr.dh(it2.l("price") * it2.i("qty")), style = T.num)
                }
            }
            KV("Delivery", if (o.l("delivery_fee") == 0L) "Free" else Fr.dh(o.l("delivery_fee")))
            KV("To collect on delivery", Fr.dh(o.l("total")), vStyle = T.big)

            Sec("Payment")
            if (edit && st == "livrée") Seg(Fr.PAY.map { (k, v) -> Triple(k, v, null) }, o.s("payment_status").ifBlank { "attente" }, { p ->
                app.run(ok = "Payment: ${Fr.PAY[p]}") { app.api.patch("/orders/$id/payment", jo("payment" to p)) }
            }) else {
                Body(Fr.PAY[o.s("payment_status").ifBlank { "attente" }] ?: "—", style = T.bold)
                if (st != "livrée") Small("Cash is recorded once the order is delivered.")
            }
            Small("Revenue counts when the order is delivered and the cash received.")

            Sec("Delivery")
            KV("Courier", o.s("courier").ifBlank { "—" }, vStyle = T.body)
            KV("Tracking", o.s("tracking").ifBlank { "—" }, vStyle = T.mono.copy(color = C.carbon))
            if (edit) Btn("Edit courier and tracking", {
                app.ask = Ask("Courier and tracking · ${o.s("ref")}", ok = "Save", fields = listOf(AskField("courier", "Courier", o.s("courier"), placeholder = "Amana, Cathedis, courier…"), AskField("tracking", "Tracking number", o.s("tracking")))) { v ->
                    app.api.patch("/orders/$id/delivery", jo("courier" to v["courier"], "tracking" to v["tracking"])); app.toast("Delivery saved"); null
                }
            }, small = true)

            Sec("History", right = { if (edit) LinkBtn("+ Note", {
                app.ask = Ask("Internal note · ${o.s("ref")}", "Only the team sees it.", "Add", fields = listOf(AskField("note", "Note", lines = 3))) { v ->
                    if (v["note"].isNullOrBlank()) "Write something." else { app.api.post("/orders/$id/events", jo("kind" to "note", "note" to v["note"]!!.trim())); null }
                }
            }) })
            val ev = o.a("events").objs()
            if (ev.isEmpty()) Small("No events.")
            ev.sortedByDescending { it.s("created_at") }.forEach { e -> EventRow(e) }
        }
    }
}

@Composable
fun EventRow(e: JSONObject) {
    val text = when (e.s("kind")) {
        "status" -> "${e.s("from_status").takeIf { it.isNotBlank() }?.let { Fr.status(it) + " → " } ?: ""}${Fr.status(e.s("to_status"))}" + (e.s("note").takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
        "call" -> "📞 " + e.s("note")
        "payment" -> "Payment · " + (Fr.PAY[e.s("from_status")] ?: e.s("from_status")) + " → " + (Fr.PAY[e.s("to_status")] ?: e.s("to_status"))
        "delivery" -> e.s("note").replace("Courier: ", "Courier: ").replace("Tracking: ", "Tracking: ").replace("Courier cleared", "Courier cleared")
        else -> e.s("note")
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        MonoT("${Fr.whenStr(e.s("created_at"))} · ${e.s("user_email").substringBefore("@").ifBlank { "client" }}")
        Body(text, style = T.body.copy(fontSize = 14.sp))
    }
    Hr()
}

fun waLabel(st: String) = when (st) { "nouvelle" -> "WhatsApp: confirm"; "confirmée" -> "WhatsApp: confirmed"; "expédiée" -> "WhatsApp: on its way"; "échec" -> "WhatsApp: missed delivery"; else -> "WhatsApp" }
fun waText(o: JSONObject, base: String): String {
    val first = Fr.firstName(o.s("customer_name")); val ref = o.s("ref"); val total = Fr.num(o.l("total"))
    val items = o.a("items").objs().joinToString(", ") { (if (it.i("qty") > 1) "${it.i("qty")}× " else "") + it.s("name") }
    val fee = if (o.l("delivery_fee") > 0) " (dont ${Fr.num(o.l("delivery_fee"))} DH de livraison)" else ""
    return when (o.s("status")) {
        "nouvelle" -> "Bonjour $first, ici TECHMARE 👋\nNous avons bien reçu votre commande $ref : $items.\nTotal à payer à la livraison : $total DH$fee.\nLivraison à ${o.s("city")}.\n\nPouvez-vous confirmer votre commande et votre adresse ? Merci !"
        "confirmée" -> "Bonjour $first, votre commande $ref est confirmée ✅\nOn vous prévient dès qu'elle part. Merci pour votre confiance !"
        "expédiée" -> "Bonjour $first, votre commande $ref est en route 🚚\nLe livreur vous appellera avant de passer. Vous pourrez ouvrir le colis et tester le matériel avant de payer $total DH.\nSuivi : $base/suivi"
        "échec" -> "Bonjour $first, le livreur n'a pas pu vous remettre votre commande $ref. Quand pouvons-nous repasser ? Merci de confirmer votre adresse."
        else -> "Bonjour $first, au sujet de votre commande $ref :"
    }
}

/** After a call from the app, the outcome is asked when you come back (the call itself is never logged automatically). */
@Composable
fun CallSheet() {
    val app = LocalApp.current
    val id = app.callFor ?: return
    var pick by remember(id) { mutableStateOf("") }
    var note by remember(id) { mutableStateOf("") }
    var busy by remember(id) { mutableStateOf(false) }
    val outcomes = linkedMapOf(
        "ok" to "Reached · customer confirmed the order", "later" to "Reached · call back later", "noanswer" to "No answer",
        "off" to "Phone off or wrong number", "cancel" to "Customer cancels",
    )
    if (!app.may("orders.edit")) { app.callFor = null; return }
    OpsSheet({ app.callFor = null }) {
        Text("Call result", style = T.title.copy(fontSize = 20.sp))
        Small("Saved in the order history. The status doesn't change by itself.")
        Gap()
        outcomes.forEach { (k, v) -> RadioRow(v, pick == k) { pick = k } }
        Field("Note (optional)", note, { note = it }, placeholder = "Address details, time slot…")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Later", { app.callFor = null })
            Btn("Save", {
                busy = true
                app.run(refresh = true, onError = { busy = false; app.toast(it.message ?: "Error") }) {
                    app.api.post("/orders/$id/events", jo("kind" to "call", "note" to (outcomes[pick] + if (note.isNotBlank()) " · ${note.trim()}" else "")))
                    app.callFor = null
                    when (pick) {
                        "ok" -> app.toast("Call logged. You can now confirm the order.")
                        "cancel" -> { app.toast("Call logged."); val o = app.api.obj("/orders/$id"); app.move(o, "annulée") }
                        else -> app.toast("Call logged.")
                    }
                }
            }, Modifier.weight(1f), kind = Kind.Primary, enabled = pick.isNotEmpty(), busy = busy)
        }
    }
}
