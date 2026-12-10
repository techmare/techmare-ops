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
        toast("$ref → $label", if (undo) "Annuler" to { run(refresh = true) { api.patch("/orders/$id", jo("status" to from, "expect" to to)) } } else null)
        after?.invoke()
    }
    if (needsReason) {
        ask = Ask(
            when (to) { "annulée" -> "Annuler $ref ?"; "échec" -> "Échec de livraison · $ref"; else -> "Colis revenu · $ref" },
            when (to) { "annulée" -> "Le stock réservé est remis en vente. La raison est gardée dans l’historique."; "échec" -> "Une alerte Telegram part avec la raison."; else -> "Le stock revient en vente. Cette étape est définitive." },
            if (to == "annulée") "Annuler la commande" else "Enregistrer", danger = to == "annulée",
            fields = listOf(AskField("reason", if (to == "annulée") "Raison (obligatoire)" else "Raison", placeholder = when (to) { "annulée" -> "Client injoignable 3 fois, doublon…"; "échec" -> "Absent, refuse le colis, mauvaise adresse…"; else -> "Retour livreur le …" })),
        ) { v ->
            val r = v["reason"].orEmpty().trim()
            if (to == "annulée" && r.isEmpty()) "Donnez une raison pour l’annulation." else { send(r); null }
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
        SearchField(q, { q = it }, "Réf., nom, téléphone, ville")
        val all = l.data.orEmpty()
        val counts = all.groupingBy { it.s("status") }.eachCount()
        val active = setOf("nouvelle", "confirmée", "expédiée", "échec")
        Seg(
            listOf(Triple("active", "À traiter", all.count { it.s("status") in active }.toString())) +
                Fr.ST.map { (k, v) -> Triple(k, v, (counts[k] ?: 0).toString()) } + Triple("all", "Toutes", all.size.toString()),
            filter, { filter = it },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Small("Balayez une commande vers la gauche pour l’étape suivante.", Modifier.weight(1f))
            val sorts = linkedMapOf("old" to "Plus anciennes d’abord", "new" to "Plus récentes d’abord", "total" to "Montant le plus élevé")
            LinkBtn("Tri ▾", { app.sheet = Sheet("Trier les commandes", sorts.map { (k, v) -> Action((if (k == sort) "✓ " else "") + v) { sort = k } }) })
        }
        Loaded(l) { _ ->
            val rows = all.filter { filter == "all" || (filter == "active" && it.s("status") in active) || it.s("status") == filter }
                .let { r -> when (sort) { "new" -> r.sortedByDescending { it.i("id") }; "total" -> r.sortedByDescending { it.l("total") }; else -> r.sortedBy { it.i("id") } } }
            if (rows.isEmpty()) Empty(if (q.isNotBlank()) "Aucune commande ne correspond à « $q »." else "Aucune commande dans cette liste.")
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
                        .semantics { contentDescription = "Appeler ${o.s("customer_name")}" }, contentAlignment = Alignment.Center) { Icn(Ic.phone, null, size = 18.dp) }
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
            Btn("Appeler", { app.dial(o.s("phone"), id) }, Modifier.weight(1f), kind = Kind.Dark, trailing = { Icn(Ic.phone, null, C.paper, 18.dp) })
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
            Lead(o.s("customer_name"))
            Body("${o.s("city")} · ${o.s("address")}")
            Row(verticalAlignment = Alignment.Bottom) {
                MonoT(o.s("phone"), C.carbon, 15, true, Modifier.weight(1f))
                Column(horizontalAlignment = Alignment.End) { MonoT("À ENCAISSER"); Text(Fr.dh(o.l("total")), style = T.big) }
            }
            if (o.s("note").isNotBlank()) Banner("Note du client : ${o.s("note")}", Tone.wa, Modifier.padding(top = 8.dp))
            o.a("others").objs().takeIf { it.isNotEmpty() }?.let { others ->
                Banner("Même téléphone : ${others.joinToString(", ") { "${it.s("ref")} (${Fr.status(it.s("status"))})" }}", Tone.ne, Modifier.padding(top = 8.dp)) {
                    Flow { others.forEach { x -> LinkBtn(x.s("ref"), { app.go("order", x.i("id").toString()) }) } }
                }
            }

            Sec("Contacter")
            Btn(waLabel(st), { app.whatsapp(o.s("phone"), waText(o, app.api.base)) }, kind = Kind.Whats, full = true)
            if (edit) { Gap(6); LinkBtn("Noter le résultat d’un appel", { app.callFor = id }) }
            if (st == "livrée" && o.s("review_token").isNotBlank()) {
                Gap(4)
                Btn("Demander un avis (WhatsApp)", {
                    app.whatsapp(o.s("phone"), "Bonjour ${Fr.firstName(o.s("customer_name"))}, merci pour votre commande ${o.s("ref")} ! Votre avis nous aide beaucoup : ${app.api.base}/avis/${o.s("review_token")}")
                }, kind = Kind.Whats, small = true)
            }

            if (edit) {
                val moves = Fr.MOVES[st].orEmpty()
                Sec("Étape", if (moves.isEmpty()) "définitive" else null)
                if (moves.isEmpty()) Small("Une commande retournée ne change plus.")
                val inBar = Fr.NEXT[st]?.first
                moves.filter { it.first != inBar }.forEach { (to, lab) ->
                    Btn(lab, { app.move(o, to) }, Modifier.padding(vertical = 3.dp), kind = if (to == "annulée") Kind.Danger else Kind.Secondary, full = true)
                }
                if (inBar != null) Small("L’étape suivante (« ${Fr.NEXT[st]!!.second} ») est en bas de l’écran.")
                if (st == "nouvelle") Small("Confirmer est une action à part : appelez d’abord, notez l’appel, puis confirmez.")
            }

            Sec("Articles", "${items.sumOf { it.i("qty") }} article${if (items.sumOf { it.i("qty") } > 1) "s" else ""}")
            items.forEach { it2 ->
                ListRow(if (app.may("products")) ({ app.open("stock", "product", it2.i("product_id").toString()) }) else null, minH = 52.dp) {
                    Body("${it2.i("qty")} × ${it2.s("name")}", Modifier.weight(1f)); Text(Fr.dh(it2.l("price") * it2.i("qty")), style = T.num)
                }
            }
            KV("Livraison", if (o.l("delivery_fee") == 0L) "Offerte" else Fr.dh(o.l("delivery_fee")))
            KV("À encaisser à la livraison", Fr.dh(o.l("total")), vStyle = T.big)

            Sec("Paiement")
            if (edit && st == "livrée") Seg(Fr.PAY.map { (k, v) -> Triple(k, v, null) }, o.s("payment_status").ifBlank { "attente" }, { p ->
                app.run(ok = "Paiement : ${Fr.PAY[p]}") { app.api.patch("/orders/$id/payment", jo("payment" to p)) }
            }) else {
                Body(Fr.PAY[o.s("payment_status").ifBlank { "attente" }] ?: "—", style = T.bold)
                if (st != "livrée") Small("Les espèces s’enregistrent une fois la commande livrée.")
            }
            Small("Le chiffre d’affaires compte quand la commande est livrée et les espèces reçues.")

            Sec("Livraison")
            KV("Livreur", o.s("courier").ifBlank { "—" }, vStyle = T.body)
            KV("Suivi", o.s("tracking").ifBlank { "—" }, vStyle = T.mono.copy(color = C.carbon))
            if (edit) Btn("Modifier livreur et suivi", {
                app.ask = Ask("Livreur et suivi · ${o.s("ref")}", ok = "Enregistrer", fields = listOf(AskField("courier", "Livreur", o.s("courier"), placeholder = "Amana, Cathedis, coursier…"), AskField("tracking", "Numéro de suivi", o.s("tracking")))) { v ->
                    app.api.patch("/orders/$id/delivery", jo("courier" to v["courier"], "tracking" to v["tracking"])); app.toast("Livraison enregistrée"); null
                }
            }, small = true)

            Sec("Historique", right = { if (edit) LinkBtn("+ Note", {
                app.ask = Ask("Note interne · ${o.s("ref")}", "Visible seulement par l’équipe.", "Ajouter", fields = listOf(AskField("note", "Note", lines = 3))) { v ->
                    if (v["note"].isNullOrBlank()) "Écrivez quelque chose." else { app.api.post("/orders/$id/events", jo("kind" to "note", "note" to v["note"]!!.trim())); null }
                }
            }) })
            val ev = o.a("events").objs()
            if (ev.isEmpty()) Small("Aucun événement.")
            ev.sortedByDescending { it.s("created_at") }.forEach { e -> EventRow(e) }
        }
    }
}

@Composable
fun EventRow(e: JSONObject) {
    val text = when (e.s("kind")) {
        "status" -> "${e.s("from_status").takeIf { it.isNotBlank() }?.let { Fr.status(it) + " → " } ?: ""}${Fr.status(e.s("to_status"))}" + (e.s("note").takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
        "call" -> "📞 " + e.s("note")
        "payment" -> "Paiement · " + (Fr.PAY[e.s("from_status")] ?: e.s("from_status")) + " → " + (Fr.PAY[e.s("to_status")] ?: e.s("to_status"))
        "delivery" -> e.s("note").replace("Courier: ", "Livreur : ").replace("Tracking: ", "Suivi : ").replace("Courier cleared", "Livreur effacé")
        else -> e.s("note")
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        MonoT("${Fr.whenStr(e.s("created_at"))} · ${e.s("user_email").substringBefore("@").ifBlank { "client" }}")
        Body(text, style = T.body.copy(fontSize = 14.sp))
    }
    Hr()
}

fun waLabel(st: String) = when (st) { "nouvelle" -> "WhatsApp : confirmer"; "confirmée" -> "WhatsApp : confirmée"; "expédiée" -> "WhatsApp : en route"; "échec" -> "WhatsApp : livraison manquée"; else -> "WhatsApp" }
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
        "ok" to "Joint · commande confirmée par le client", "later" to "Joint · rappeler plus tard", "noanswer" to "Pas de réponse",
        "off" to "Téléphone éteint ou numéro erroné", "cancel" to "Le client annule",
    )
    if (!app.may("orders.edit")) { app.callFor = null; return }
    OpsSheet({ app.callFor = null }) {
        Text("Résultat de l’appel", style = T.title.copy(fontSize = 20.sp))
        Small("Enregistré dans l’historique de la commande. Le statut ne change pas tout seul.")
        Gap()
        outcomes.forEach { (k, v) -> RadioRow(v, pick == k) { pick = k } }
        Field("Note (facultatif)", note, { note = it }, placeholder = "Adresse précisée, créneau…")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Plus tard", { app.callFor = null })
            Btn("Enregistrer", {
                busy = true
                app.run(refresh = true, onError = { busy = false; app.toast(it.message ?: "Erreur") }) {
                    app.api.post("/orders/$id/events", jo("kind" to "call", "note" to (outcomes[pick] + if (note.isNotBlank()) " · ${note.trim()}" else "")))
                    app.callFor = null
                    when (pick) {
                        "ok" -> app.toast("Appel noté. Vous pouvez maintenant confirmer la commande.")
                        "cancel" -> { app.toast("Appel noté."); val o = app.api.obj("/orders/$id"); app.move(o, "annulée") }
                        else -> app.toast("Appel noté.")
                    }
                }
            }, Modifier.weight(1f), kind = Kind.Primary, enabled = pick.isNotEmpty(), busy = busy)
        }
    }
}
