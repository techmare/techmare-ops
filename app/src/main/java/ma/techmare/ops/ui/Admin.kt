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
    "revenue" to "Total des commandes livrées dans la période (date de livraison), frais de livraison compris.",
    "cash" to "Commandes marquées « espèces reçues » dans la période.",
    "aov" to "Chiffre livré ÷ nombre de commandes livrées.",
    "placed" to "Commandes passées dans la période, quel que soit leur statut aujourd’hui.",
    "confirmRate" to "Part des commandes passées qui ont été confirmées (et pas annulées avant).",
    "failRate" to "Échecs de livraison ÷ commandes remises au livreur dans la période.",
    "margin" to "Prix de vente − coût, pour les occasions vendues qui ont un coût enregistré.",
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
        MonoT("$fr → $t · dates en UTC")
        Seg(listOf("7" to "7 jours", "30" to "30 jours", "90" to "90 jours", "365" to "12 mois").map { Triple(it.first, it.second, null) }, if (from.isBlank()) days else "", { days = it; from = ""; to = "" })
        LinkBtn("Choisir des dates…", {
            app.ask = Ask("Période", ok = "Afficher", fields = listOf(AskField("from", "Du (AAAA-MM-JJ)", fr), AskField("to", "Au (AAAA-MM-JJ)", t))) { v ->
                val ok = runCatching { LocalDate.parse(v["from"]); LocalDate.parse(v["to"]) }.isSuccess
                if (!ok) "Dates au format 2026-12-01." else { from = v["from"]!!; to = v["to"]!!; null }
            }
        })
        Btn("Exporter les commandes", { exportSheet(app, "orders", "Commandes") }, small = true)
        Loaded(l) { r ->
            fun pct(x: Double?) = x?.let { "${Math.round(it * 100)} %" } ?: "—"
            @Composable fun K(label: String, value: String, def: String, sub: String? = null, m: Modifier) {
                Column(m.padding(2.dp).androidx_click { app.ask = Ask(label, def, "OK") { null } }) { Kpi(label, value, sub, Modifier.fillMaxWidth()) }
            }
            Small("Touchez un chiffre pour voir comment il est compté.")
            Gap(4)
            Row { K("Chiffre livré", Fr.dh(r.l("revenue")), DEFS["revenue"]!!, "${r.i("delivered")} livrée(s)", Modifier.weight(1f)); K("Espèces reçues", Fr.dh(r.o("cash").l("amount")), DEFS["cash"]!!, "${r.o("cash").i("n")} commande(s)", Modifier.weight(1f)) }
            Row { K("Panier moyen livré", r.d("aov")?.let { Fr.dh(it.toLong()) } ?: "—", DEFS["aov"]!!, null, Modifier.weight(1f)); K("Commandes passées", Fr.num(r.i("placed")), DEFS["placed"]!!, "${r.i("cancelled")} annulée(s)", Modifier.weight(1f)) }
            Row { K("Taux de confirmation", pct(r.d("confirmRate")), DEFS["confirmRate"]!!, null, Modifier.weight(1f)); K("Échecs de livraison", pct(r.d("failRate")), DEFS["failRate"]!!, "${r.i("failed")} sur ${r.i("shipped")} remises", Modifier.weight(1f)) }
            if (r.has("margin") && !r.isNull("margin") && app.may("costs")) r.o("margin").let { m ->
                K("Marge sur occasions", Fr.dh(m.l("margin")), DEFS["margin"]!!, "${m.i("withCost")} sur ${m.i("units")} unité(s) vendue(s) ont un coût", Modifier.fillMaxWidth())
            }
            val dl = r.a("days").objs()
            Sec("Chiffre livré par jour", "max ${Fr.dh(dl.maxOfOrNull { it.l("revenue") } ?: 0)}")
            Bars(dl.map { it.l("revenue") }, "Chiffre livré par jour, total ${Fr.dh(dl.sumOf { it.l("revenue") })}")
            Sec("Meilleurs produits", "commandes livrées")
            val top = r.a("top").objs()
            if (top.isEmpty()) Small("Rien de livré sur cette période.")
            top.forEach { x -> ListRow(minH = 48.dp) { Body(x.s("name"), Modifier.weight(1f)); MonoT("${x.i("qty")} ×", C.carbon); Text(Fr.dh(x.l("revenue")), style = T.num) } }
            Sec("Villes", "commandes livrées")
            val cities = r.a("cities").objs()
            if (cities.isEmpty()) Small("Rien de livré sur cette période.")
            cities.forEach { x -> ListRow(minH = 48.dp) { Body(x.s("city").replaceFirstChar { it.uppercase() }, Modifier.weight(1f)); MonoT("${x.i("n")}", C.carbon); Text(Fr.dh(x.l("revenue")), style = T.num) } }
            Sec("Commandes de la période, par statut aujourd’hui")
            val bs = r.o("byStatus")
            if (bs.length() == 0) Small("Aucune commande sur cette période.")
            Flow { Fr.ST.keys.filter { bs.i(it) > 0 }.forEach { k -> ChipT("${Fr.status(k)} · ${bs.i(k)}", statusTone(k)) } }
        }
    }
}

// ---------- Activity log ----------
private val KINDS_FR = mapOf("security" to "Connexions et sécurité", "orders" to "Commandes", "products" to "Produits et stock", "units" to "Occasions et rachats", "storefront" to "Vitrine", "team" to "Équipe", "settings" to "Réglages", "claude" to "Claude")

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
        Small("Qui a fait quoi, du plus récent au plus ancien. Gardé tant que la boutique existe.")
        SearchField(q, { q = it }, "Réf. commande, produit, IP…")
        Loaded(l) { r ->
            if (next == null && extra.isEmpty()) next = r.s("next").ifBlank { null }
            Select("Type", linkedMapOf("" to "Tout") + r.a("kinds").strs().associateWith { KINDS_FR[it] ?: it }, kind, { kind = it })
            Select("Personne", linkedMapOf("" to "Tout le monde") + r.a("people").strs().associateWith { it }, who, { who = it })
            val rows = r.a("rows").objs() + extra
            if (rows.isEmpty()) Empty("Rien ne correspond.")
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
            if (nx != null) Btn("Plus anciens →", { app.run(refresh = false) { val m = app.api.obj("/audit?" + listOf(qs, "before=$nx").filter { it.isNotBlank() }.joinToString("&")); extra.addAll(m.a("rows").objs()); next = m.s("next").ifBlank { null } } }, full = true)
        }
    }
}

private val STATUS_EN = mapOf("Out for delivery" to "En livraison", "Delivery failed" to "Échec de livraison", "New" to "Nouvelle", "Confirmed" to "Confirmée", "Delivered" to "Livrée", "Cancelled" to "Annulée", "Returned" to "Retournée")
private fun niceDetail(d: String): String {
    if (!d.startsWith("{")) return d.replace(Regex("→ (Out for delivery|Delivery failed|New|Confirmed|Delivered|Cancelled|Returned)\\b")) { "→ " + STATUS_EN.getValue(it.groupValues[1]) }
    val parts = Regex("\"(\\w+)\":\\s*(\"((?:[^\"\\\\]|\\\\.)*)\"?|[\\d.]+|true|false|null)").findAll(d).map { m ->
        val (k, raw, str) = Triple(m.groupValues[1], m.groupValues[2], m.groups[3]?.value)
        if (str != null) (if (str.length > 30) k else "$k : $str") else "$k : $raw"
    }.toList()
    return if (parts.isNotEmpty()) "modifié " + parts.joinToString(", ") else d.take(80)
}

// ---------- Commerce settings ----------
@Composable
fun SettingsScreen() {
    val app = LocalApp.current
    val l = load { Triple(app.api.obj("/settings"), app.api.obj("/commerce"), app.api.obj("/alert-kinds")) }
    Screen(onRefresh = { l.reload() }) {
        Gap(8)
        Small("Les règles que lisent les clients. Chaque changement s’affiche tout de suite sur toutes les pages qui l’utilisent.")
        Loaded(l) { (st, com, al) -> SettingsBody(st, com, al) }
    }
}

@Composable
private fun SettingsBody(st: JSONObject, com: JSONObject, al: JSONObject) {
    val app = LocalApp.current
    val labels = linkedMapOf("com_delay" to "Délai de livraison", "site_wa_hours" to "Horaires WhatsApp", "site_warranty_new" to "Garantie neuf (mois)", "site_warranty_used" to "Garantie occasion (mois)", "com_returns" to "Retours", "com_warranty_excl" to "Non couvert par la garantie", "com_warranty_remedy" to "Ce que donne une demande de garantie")
    val c = remember(com) { mutableStateMapOf<String, String>().apply { labels.keys.forEach { put(it, com.s(it)) } } }
    Sec("Livraison, retours, garantie, assistance")
    Field("Délai de livraison (ex. 24 à 48 h)", c["com_delay"]!!, { c["com_delay"] = it.take(30) })
    Field("Horaires WhatsApp (facultatif)", c["site_wa_hours"]!!, { c["site_wa_hours"] = it.take(60) }, placeholder = "7j/7, 9h à 21h")
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Field("Garantie neuf (mois)", c["site_warranty_new"]!!, { c["site_warranty_new"] = it.filter(Char::isDigit).take(2) }, Modifier.weight(1f), number = true)
        Field("Garantie occasion (mois)", c["site_warranty_used"]!!, { c["site_warranty_used"] = it.filter(Char::isDigit).take(2) }, Modifier.weight(1f), number = true)
    }
    Field("Retours (FAQ et « Livraison & retours »)", c["com_returns"]!!, { c["com_returns"] = it.take(600) }, lines = 3)
    Field("Non couvert par la garantie (un par ligne)", c["com_warranty_excl"]!!, { c["com_warranty_excl"] = it.take(800) }, lines = 5)
    Field("Ce que donne une demande de garantie", c["com_warranty_remedy"]!!, { c["com_warranty_remedy"] = it.take(600) }, lines = 3)
    Small("Vide = « On examine le problème et on vous répond avec la solution prévue par la garantie. » Vérifiez les textes de retours et garantie avec la loi 31-08 avant de les changer.")
    Btn("Vérifier et enregistrer…", {
        val changed = labels.keys.filter { c[it].orEmpty().trim() != com.s(it).trim() }
        if (changed.isEmpty()) { app.toast("Rien n’a changé."); return@Btn }
        app.ask = Ask("Enregistrer et afficher sur la boutique ?", changed.joinToString("\n") { "• " + labels[it] }, "Enregistrer") { app.api.put("/commerce", JSONObject(c.toMap())); app.toast("Enregistré"); null }
    }, kind = Kind.Primary, full = true)

    Sec("Visible dans Google", right = { ChipT(if (st.b("indexing")) "Activé" else "Masqué", if (st.b("indexing")) Tone.ok else Tone.ne) })
    Small(if (st.b("indexing")) "Les moteurs de recherche peuvent lister la boutique." else "La boutique est masquée de Google (utile tant qu’il y a des produits démo). Le lien fonctionne toujours.")
    Btn(if (st.b("indexing")) "Masquer de Google" else "Montrer dans Google", {
        app.ask = Ask(if (st.b("indexing")) "Masquer la boutique de Google ?" else "Laisser Google lister la boutique ?", if (st.b("indexing")) "" else "Retirez d’abord les produits démo si la boutique ouvre pour de vrai.", "Confirmer", danger = st.b("indexing")) {
            app.api.put("/settings", jo("indexing" to !st.b("indexing"))); app.toast(if (st.b("indexing")) "Masquée de Google" else "Visible dans Google"); null
        }
    }, kind = if (st.b("indexing")) Kind.Danger else Kind.Primary, small = true)

    Sec("Frais de livraison")
    Small("Montrés au client dès qu’il tape sa ville, et ajoutés au total. Tout vide = « frais donnés à l’appel de confirmation ».")
    var dd by remember(st) { mutableStateOf(st.s("delivery_default")) }
    var free by remember(st) { mutableStateOf(st.s("delivery_free_over")) }
    var cities by remember(st) { mutableStateOf(st.s("delivery_cities")) }
    Field("Tarif par défaut (DH, autres villes)", dd, { dd = it.filter(Char::isDigit) }, number = true, placeholder = "40")
    Field("Livraison offerte dès (DH, facultatif)", free, { free = it.filter(Char::isDigit) }, number = true, placeholder = "3000")
    Field("Prix par ville (une par ligne : Ville = prix)", cities, { cities = it }, lines = 8, placeholder = "Agadir = 20\nMarrakech = 30", mono = true)
    val bad = cities.lines().map { it.trim() }.filter { it.isNotBlank() && !Regex("^[^=:]+[=:]\\s*\\d+\\s*(dh)?$", RegexOption.IGNORE_CASE).matches(it) }
    if (bad.isNotEmpty()) Banner("Lignes ignorées (utilisez « Ville = prix ») : " + bad.joinToString(", "), Tone.wa)
    Btn("Enregistrer les frais", {
        app.run(refresh = true) { val r = app.api.put("/settings", jo("delivery_default" to dd, "delivery_free_over" to free, "delivery_cities" to cities)) as JSONObject; app.toast("Enregistré (${r.o("rules").a("cities").length()} villes)") }
    }, full = true)
    Gap(4)
    LinkBtn("Tester le tarif d’une ville", {
        app.ask = Ask("Quel tarif pour…", ok = "Calculer", fields = listOf(AskField("city", "Ville"), AskField("total", "Montant du panier (DH)", "1000", number = true))) { v ->
            val city = v["city"].orEmpty().trim().lowercase(); val total = v["total"]?.toLongOrNull() ?: 0
            val map = cities.lines().mapNotNull { Regex("^([^=:]+)[=:]\\s*(\\d+)").find(it.trim())?.let { m -> m.groupValues[1].trim().lowercase() to m.groupValues[2].toLong() } }.toMap()
            val fee = when { free.toLongOrNull()?.let { total >= it } == true -> 0L; map[city] != null -> map[city]!!; else -> dd.toLongOrNull() }
            app.toast(if (fee == null) "Pas de tarif : « frais donnés à l’appel »" else if (fee == 0L) "Livraison offerte" else "${Fr.dh(fee)}" + if (map[city] == null && fee > 0) " · tarif par défaut (ville non listée)" else ""); null
        }
    })

    Sec("Alertes Telegram")
    Small("Ce qui est envoyé sur votre Telegram. Cette application vérifie aussi les nouvelles commandes de son côté.")
    val off = remember(al) { mutableStateListOf<String>().apply { addAll(al.a("off").strs()) } }
    al.o("kinds").keyList().forEach { k ->
        CheckRow(Fr.ALERTS[k] ?: al.o("kinds").s(k), k !in off, { on ->
            if (on) off.remove(k) else off.add(k)
            app.run(refresh = false, onError = { e -> if (on) off.add(k) else off.remove(k); app.toast(e.message ?: "") }) { app.api.put("/alert-kinds", jo("off" to JSONArray(off.toList()))); app.toast("${Fr.ALERTS[k] ?: k} : ${if (on) "activé" else "désactivé"}") }
        })
    }
    var tg by remember { mutableStateOf<String?>(null) }
    var tgBusy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Btn("Envoyer une alerte test", {
        tgBusy = true; tg = "Envoi…"
        scope.launch {
            tg = try {
                val r = app.api.post("/telegram-test") as JSONObject
                val e = r.s("error")
                when {
                    r.b("ok") -> "Envoyée. Regardez votre Telegram."
                    !r.b("has_token") || !r.b("has_chat") -> "Pas configuré : il manque " + listOfNotNull("TELEGRAM_BOT_TOKEN".takeIf { !r.b("has_token") }, "TELEGRAM_CHAT_ID".takeIf { !r.b("has_chat") }).joinToString(" et ") + " dans Cloudflare."
                    e.contains("unauthorized", true) -> "Le jeton du bot est faux ou révoqué. Copiez le jeton actuel de @BotFather dans TELEGRAM_BOT_TOKEN."
                    e.contains("chat not found", true) -> "Discussion introuvable. Vérifiez TELEGRAM_CHAT_ID et appuyez sur Démarrer dans votre bot."
                    e.contains("blocked", true) -> "Vous avez bloqué le bot. Débloquez-le dans Telegram et appuyez sur Démarrer."
                    else -> "Telegram a refusé : $e"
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
        Small("Le serveur vérifie les rôles à chaque action, y compris via Claude ; les écrans cachent seulement ce qu’un rôle ne peut pas utiliser.")
        Loaded(l) { (users, rr) ->
            val roles = rr.o("roles"); val perms = rr.o("perms")
            val pick = roles.keyList().filter { !roles.o(it).b("legacy") }
            val myId = app.me?.i("id")
            users.forEach { u ->
                val me = u.i("id") == myId
                val needs2fa = u.s("role") == "owner" || u.s("role") == "admin"
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) { Body(u.s("name") + if (me) " (vous)" else "", style = T.bold); MonoT(u.s("email")) }
                        ChipT(Fr.ROLE[u.s("role")] ?: u.s("role"), Tone.ink)
                    }
                    Flow(gap = 4.dp) {
                        ChipT(if (u.b("totp_enabled")) "2FA activée" else if (needs2fa) "2FA obligatoire, désactivée" else "2FA désactivée", if (u.b("totp_enabled")) Tone.ok else if (needs2fa) Tone.ba else Tone.wa)
                        if (u.b("must_change")) ChipT("mot de passe temporaire")
                        if (u.s("locked_until").isNotBlank() && u.s("locked_until") != "null") ChipT("bloqué", Tone.ba)
                    }
                    MonoT("Dernière connexion : ${if (u.s("last_login").isBlank()) "jamais" else Fr.whenStr(u.s("last_login"))}")
                    if (!me) Flow {
                        Btn("Rôle…", {
                            app.sheet = Sheet("Rôle de ${u.s("name")}", pick.map { k -> Action((if (k == u.s("role")) "✓ " else "") + (Fr.ROLE[k] ?: k)) {
                                if (k != u.s("role")) app.ask = Ask("${u.s("name")} devient ${Fr.ROLE[k]} ?", "Il ou elle sera déconnecté(e) partout, Claude compris.", "Changer le rôle") { app.api.patch("/users/${u.i("id")}", jo("role" to k)); app.toast("Rôle changé"); null }
                            } })
                        }, small = true)
                        Btn("Réinitialiser le mot de passe", {
                            app.ask = Ask("Nouveau mot de passe temporaire", "10 caractères minimum. Sa double authentification est aussi désactivée.", "Réinitialiser", fields = listOf(AskField("pw", "Mot de passe temporaire"))) { v ->
                                if (v["pw"].orEmpty().length < 10) "Au moins 10 caractères." else { app.api.post("/users/${u.i("id")}/reset", jo("password" to v["pw"])); app.toast("Mot de passe réinitialisé"); null }
                            }
                        }, small = true)
                        Btn("Retirer…", { app.ask = Ask("Retirer ${u.s("name")} ?", "Le compte est supprimé et déconnecté partout.", "Retirer", danger = true) { app.api.delete("/users/${u.i("id")}"); app.toast("Compte retiré"); null } }, small = true, kind = Kind.Danger)
                    }
                }
                Hr()
            }
            Sec("Ajouter un membre")
            Small("Il ou elle reçoit un mot de passe temporaire et choisit le sien à la première connexion.")
            val f = remember { mutableStateMapOf("name" to "", "email" to "", "role" to "orders", "password" to "") }
            Field("Nom", f["name"]!!, { f["name"] = it.take(60) })
            Field("E-mail", f["email"]!!, { f["email"] = it }, email = true)
            Select("Rôle", pick.associateWith { Fr.ROLE[it] ?: it }, f["role"]!!, { f["role"] = it })
            Field("Mot de passe temporaire (10 caractères min.)", f["password"]!!, { f["password"] = it })
            Btn("Créer le compte", {
                when {
                    f["name"].isNullOrBlank() || !f["email"]!!.contains("@") -> app.toast("Nom et e-mail obligatoires.")
                    f["password"]!!.length < 10 -> app.toast("Mot de passe : 10 caractères minimum.")
                    else -> app.run(ok = "Compte créé") { app.api.post("/users", JSONObject(f.toMap())); f["name"] = ""; f["email"] = ""; f["password"] = "" }
                }
            }, kind = Kind.Primary, full = true)
            Sec("Ce que chaque rôle peut faire")
            perms.keyList().forEach { p ->
                Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Body(Fr.PERM[p] ?: perms.s(p), style = T.body.copy(fontSize = 14.sp))
                    MonoT(roles.keyList().filter { (0 until roles.o(it).a("perms").length()).any { i -> roles.o(it).a("perms").getString(i) == p } }.joinToString(" · ") { Fr.ROLE[it] ?: it }.ifBlank { "—" }, C.carbon)
                }
                Hr()
            }
            Small("Propriétaire et Admin doivent utiliser la double authentification. Changer le rôle de quelqu’un le déconnecte partout.")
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
        Sec("Double authentification", right = { ChipT(if (on) "Activée" else "Désactivée", if (on) Tone.ok else Tone.wa) })
        Small(if (on) "Un code de votre application est demandé à chaque connexion. Téléphone perdu : utilisez un code de secours." else "Même si quelqu’un vole votre mot de passe, il ne peut pas entrer sans votre téléphone.")
        val pwCode = listOf(AskField("password", "Mot de passe", password = true), AskField("code", "Code actuel (6 chiffres)"))
        if (on) Flow {
            Btn("Nouveaux codes de secours", { app.ask = Ask("Nouveaux codes de secours", "Les anciens codes ne marcheront plus.", "Générer", fields = pwCode) { v -> val r = app.api.post("/me/2fa/recovery", JSONObject(v)) as JSONObject; codes = r.a("recovery").strs(); null } }, small = true)
            if (me.s("role") != "owner" && me.s("role") != "admin") Btn("Désactiver", { app.ask = Ask("Désactiver la double authentification ?", ok = "Désactiver", danger = true, fields = pwCode) { v -> app.api.post("/me/2fa/disable", JSONObject(v)); app.toast("Double authentification désactivée"); refreshMe(); null } }, small = true, kind = Kind.Danger)
        } else if (!setup) Btn("Activer", { setup = true }, kind = Kind.Primary, small = true)
        else TwoFaSetup { setup = false; refreshMe() }

        Sec("Changer mon mot de passe")
        Small("Vos autres appareils seront déconnectés.")
        Btn("Changer le mot de passe…", {
            app.ask = Ask("Changer mon mot de passe", ok = "Changer", fields = listOfNotNull(
                AskField("current", "Mot de passe actuel", password = true), if (on) AskField("code", "Code (6 chiffres)") else null,
                AskField("password", "Nouveau (10 caractères min.)", password = true), AskField("confirm", "Confirmer", password = true),
            )) { v ->
                when {
                    v["password"].orEmpty().length < 10 -> "Au moins 10 caractères."
                    v["password"] != v["confirm"] -> "Les deux mots de passe ne correspondent pas."
                    else -> { app.api.post("/me/password", JSONObject(v - "confirm")); app.toast("Mot de passe changé"); null }
                }
            }
        }, small = true)

        Loaded(l) { (sessions, apps) ->
            Sec("Appareils connectés", sessions.size.toString(), right = { if (sessions.size > 1) LinkBtn("Déconnecter les autres", {
                app.ask = Ask("Déconnecter tous les autres appareils ?", "Vous restez connecté ici.", "Déconnecter", danger = true) { val r = app.api.delete("/me/sessions") as JSONObject; app.toast("${r.i("removed")} appareil(s) déconnecté(s)"); null }
            }, C.red) })
            sessions.forEach { s ->
                ListRow(minH = 56.dp) {
                    Column(Modifier.weight(1f)) { Body(device(s.s("user_agent")), style = T.bold); MonoT("${s.s("ip")} · depuis ${Fr.whenStr(s.s("created_at"))}") }
                    if (s.b("current")) ChipT("Cet appareil", Tone.ok) else LinkBtn("Déconnecter", { app.run(ok = "Appareil déconnecté") { app.api.delete("/me/sessions/${s.i("id")}") } }, C.red)
                }
            }
            Sec("Applications connectées")
            Small("Les applications comme Claude autorisées à gérer la boutique via le serveur MCP (${app.api.base}/mcp).")
            if (apps.isEmpty()) Small("Aucune application connectée.")
            apps.forEach { a ->
                ListRow(minH = 56.dp) {
                    Column(Modifier.weight(1f)) { Body(a.s("name").ifBlank { "Application" }, style = T.bold); MonoT("Connectée ${Fr.whenStr(a.s("created_at"))} · utilisée ${Fr.whenStr(a.s("last_used"))}") }
                    LinkBtn("Déconnecter", { app.ask = Ask("Déconnecter cette application ?", "Elle perd l’accès immédiatement.", "Déconnecter", danger = true) { app.api.delete("/apps/${a.i("id")}"); app.toast("Application déconnectée"); null } }, C.red)
                }
            }
        }
    }
}

fun device(ua: String): String {
    if (ua.startsWith("TECHMARE Ops Android")) return "Application TECHMARE Ops · " + ua.substringAfter("· ", "Android")
    val os = when { "Android" in ua -> "Android"; "iPhone" in ua || "iPad" in ua -> "iPhone"; "Mac OS" in ua -> "Mac"; "Windows" in ua -> "Windows"; "Linux" in ua -> "Linux"; else -> "Appareil" }
    val br = when { "Edg/" in ua -> "Edge"; "Chrome/" in ua -> "Chrome"; "Firefox/" in ua -> "Firefox"; "Safari/" in ua -> "Safari"; else -> "" }
    return if (br.isNotBlank()) "$br · $os" else os
}

fun Modifier.androidx_click(onClick: () -> Unit) = this.then(Modifier.clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onClick))
