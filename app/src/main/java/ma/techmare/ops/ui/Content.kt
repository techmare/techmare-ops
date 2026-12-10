package ma.techmare.ops.ui

import android.annotation.SuppressLint
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import ma.techmare.ops.data.Fr
import ma.techmare.ops.data.a
import ma.techmare.ops.data.b
import ma.techmare.ops.data.i
import ma.techmare.ops.data.jo
import ma.techmare.ops.data.keyList
import ma.techmare.ops.data.l
import ma.techmare.ops.data.label
import ma.techmare.ops.data.o
import ma.techmare.ops.data.objs
import ma.techmare.ops.data.s
import ma.techmare.ops.data.strs
import org.json.JSONArray
import org.json.JSONObject

// ---------- Inventory ----------
@Composable
fun InventoryScreen(arg: String) {
    val app = LocalApp.current
    var pick by rememberMem("invPick", arg)
    if (arg.isNotBlank() && pick != arg && app.mem["invArg"] != arg) { app.mem["invArg"] = arg; pick = arg }
    var q by rememberMem("invQ")
    val l = load(pick) { app.api.obj("/stock") to app.api.arr("/stock/moves" + if (pick.isNotBlank()) "?product=$pick" else "").objs() }
    Screen(onRefresh = { l.reload() }) {
        Gap(8)
        Small("Stock moves with orders, or with an adjustment and a reason. Every change is in the ledger.")
        Btn("Export stock moves", { exportSheet(app, "stock", "Stock moves") }, small = true)
        Loaded(l) { (st, moves) ->
            val products = st.a("products").objs()
            val reasons = st.o("reasons").let { r -> linkedMapOf<String, String>().apply { r.keyList().forEach { put(it, Fr.REASONS[it] ?: r.s(it)) } } }
            val sel = products.firstOrNull { it.i("id").toString() == pick }
            if (sel != null && sel.s("condition") != "occasion") {
                Sec("Adjust · ${sel.label()}")
                AdjustForm(sel, reasons)
            }
            Sec("Stock now", "available + in orders")
            SearchField(q, { q = it }, "Product, TM-U…")
            val words = norm(q).split(" ").filter { it.isNotBlank() }
            products.filter { p -> words.all { norm("${p.label()} ${pref(p)}").contains(it) } }.forEach { p ->
                val on = p.i("id").toString() == pick
                ListRow({ pick = if (on) "" else p.i("id").toString() }, selected = on, minH = 56.dp) {
                    Column(Modifier.weight(1f)) {
                        Body(p.label(), style = T.bold)
                        MonoT(listOf(pref(p), if (!p.b("active")) "hidden" else "", if (p.i("in_orders") > 0) "${p.i("in_orders")} in orders" else "", if (p.i("waiting") > 0) "${p.i("waiting")} waiting" else "").filter { it.isNotBlank() }.joinToString(" · ").ifBlank { " " })
                    }
                    Text(p.i("stock").toString(), style = T.big, color = when { p.i("stock") <= 0 -> C.red; p.i("stock") <= 2 && p.s("condition") != "occasion" -> C.amber; else -> C.carbon })
                }
            }
            Sec("Ledger" + (sel?.let { " · ${it.label()}" } ?: ""), right = { if (sel != null) LinkBtn("All →", { pick = "" }) })
            if (moves.isEmpty()) Small("No moves.")
            moves.forEach { mv ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        MonoT("${Fr.whenStr(mv.s("created_at"))} · ${mv.s("user_email").substringBefore("@").ifBlank { "boutique" }}")
                        Body("${listOf(mv.s("brand"), mv.s("name")).joinToString(" ").trim()} · ${Fr.LEDGER[mv.s("reason")] ?: mv.s("reason")}", style = T.body.copy(fontSize = 14.sp))
                        if (mv.s("ref").isNotBlank() || mv.s("note").isNotBlank()) Small(listOf(mv.s("ref"), mv.s("note")).filter { it.isNotBlank() }.joinToString(" · "))
                    }
                    Text((if (mv.i("change") > 0) "+" else "") + mv.i("change"), style = T.num, color = if (mv.i("change") > 0) C.green else C.carbon)
                }
                Hr()
            }
        }
    }
}

@Composable
private fun AdjustForm(p: JSONObject, reasons: Map<String, String>) {
    val app = LocalApp.current
    var ch by remember(p.i("id")) { mutableStateOf("") }
    var reason by remember(p.i("id")) { mutableStateOf("") }
    var note by remember(p.i("id")) { mutableStateOf("") }
    var err by remember(p.i("id")) { mutableStateOf<String?>(null) }
    val c = ch.replace(" ", "").replace("+", "").toIntOrNull()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Field("Change", ch, { ch = it.filter { x -> x.isDigit() || x == '-' || x == '+' }; err = null }, Modifier.weight(1f), placeholder = "+5 or -1", mono = true)
        Column(Modifier.padding(start = 16.dp)) { MonoT("New available"); Text(((p.i("stock") + (c ?: 0))).toString(), style = T.big, color = if (p.i("stock") + (c ?: 0) < 0) C.red else C.carbon) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(-5, -1, 1, 5).forEach { d -> Btn(if (d > 0) "+$d" else "−${-d}", { val n = (c ?: 0) + d; ch = if (n > 0) "+$n" else if (n == 0) "" else n.toString(); err = null }, Modifier.weight(1f), small = true, desc = "Change ${if (d > 0) "+" else ""}$d") }
    }
    Select("Reason", linkedMapOf("" to "— choose —") + reasons, reason, { reason = it; err = null })
    Field("Note or document (optional)", note, { note = it }, placeholder = "Supplier invoice, what happened…")
    err?.let { Err(it) }
    Btn("Save adjustment", {
        when {
            c == null || c == 0 -> err = "Enter a change, e.g. +5 or -1."
            reason.isBlank() -> err = "Choose a reason."
            else -> app.run(ok = "Stock saved") { app.api.post("/products/${p.i("id")}/stock", jo("change" to c, "reason" to reason, "note" to note)); ch = ""; note = "" }
        }
    }, kind = Kind.Primary, full = true)
    Small("Used units are single items: their stock only moves with orders.")
}

// ---------- Media ----------
@Composable
fun MediaScreen() {
    val app = LocalApp.current
    var kind by rememberMem("mKind")
    var q by rememberMem("mQ")
    var page by remember { mutableStateOf(0) }
    var moving by remember { mutableStateOf<String?>(null) }
    val l = load(kind, q, page) { app.api.obj("/media?" + listOfNotNull(kind.takeIf { it.isNotBlank() }?.let { "kind=$it" }, q.takeIf { it.isNotBlank() }?.let { "q=" + android.net.Uri.encode(it) }, "page=$page").joinToString("&")) }
    Screen(onRefresh = { l.reload() }) {
        Gap(8)
        Small("Every product photo, what kind it is and where it's stored. Photos are added and ordered in the product or unit page.")
        Loaded(l) { r ->
            val tot = r.a("totals").objs()
            val n = tot.sumOf { it.i("n") }; val inR2 = tot.sumOf { it.i("in_r2") }; val bytes = tot.sumOf { it.l("bytes") }
            Sec("Storage", right = { ChipT(if (r.b("r2")) "R2 connected" else "R2 not connected", if (r.b("r2")) Tone.ok else Tone.ne) })
            Body("$n photos · ${"%.1f".format(bytes / 1048576.0)} MB · $inR2 in R2, ${n - inR2} in the database.")
            if (r.b("r2") && n - inR2 > 0) Btn(moving ?: "Move ${n - inR2} photo(s) to R2", {
                app.run(refresh = true) {
                    for (i in 0 until 200) {
                        val x = app.api.post("/media/move") as JSONObject
                        moving = "${x.i("left")} left…"
                        if (x.i("left") == 0) break
                        if (x.i("moved") == 0) { app.toast("R2 refused the last photos: try again later."); break }
                    }
                    moving = null; app.toast("Photos moved to R2")
                }
            }, small = true, kind = Kind.Primary, busy = moving != null)
            else if (!r.b("r2")) Small("Photos are in the database, which works. An R2 bucket named PHOTOS keeps the database small.")
            tot.firstOrNull { it.s("kind") == "orphan" }?.let { o ->
                Btn("Delete ${o.i("n")} unused photo(s)", {
                    app.ask = Ask("Delete unused photos?", "Photos whose product no longer exists.", "Delete", danger = true) { val x = app.api.post("/media/cleanup") as JSONObject; app.toast("${x.i("rows")} photo(s) deleted"); null }
                }, small = true, kind = Kind.Danger)
            }
            Gap(8)
            Seg(listOf(Triple("", "All", n.toString())) + tot.map { Triple(it.s("kind"), Fr.KIND[it.s("kind")] ?: it.s("kind"), it.i("n").toString()) }, kind, { kind = it; page = 0 })
            SearchField(q, { q = it; page = 0 }, "Product or credit")
            val rows = r.a("rows").objs()
            if (rows.isEmpty()) Empty("No photos.")
            rows.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    pair.forEach { x ->
                        Column(Modifier.weight(1f)) {
                            Img(app.api.imageUrl(x.i("id"), "t"), Modifier.fillMaxWidth().aspectRatio(1f))
                            ChipT(Fr.KIND[x.s("kind")] ?: x.s("kind"), when (x.s("kind")) { "unit" -> Tone.ok; "product" -> Tone.ink; "credited" -> Tone.ac; "demo" -> Tone.wa; else -> Tone.ba }, Modifier.padding(top = 4.dp))
                            Body(if (x.s("name").isNotBlank()) x.label() else "Product deleted", style = T.bold.copy(fontSize = 14.sp), maxLines = 2)
                            MonoT("${if (x.i("position") == 0 && x.s("name").isNotBlank()) "Couverture · " else ""}${x.i("bytes") / 1024} KB · ${if (x.s("store") == "r2") "R2" else "base"}", size = 11)
                            Row {
                                if (x.i("product_id") > 0 && x.s("name").isNotBlank()) LinkBtn("Open", { app.go("product", x.i("product_id").toString()) })
                                LinkBtn("Delete…", { app.ask = Ask("Delete this photo?", "It disappears from the product page.", "Delete", danger = true) { app.api.delete("/media/${x.i("id")}"); app.toast("Photo deleted"); null } }, C.red)
                            }
                        }
                    }
                    if (pair.size == 1) Column(Modifier.weight(1f)) {}
                }
            }
            val pages = maxOf(1, (r.i("count") + r.i("per", 1) - 1) / r.i("per", 1))
            if (pages > 1) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn("← Prev", { page-- }, small = true, enabled = page > 0); MonoT("Page ${page + 1} / $pages", modifier = Modifier.weight(1f)); Btn("Next →", { page++ }, small = true, enabled = page < pages - 1)
            }
        }
    }
}


// ---------- Storefront: homepage and pages share one draft ----------
@Composable
fun DraftBar(sf: JSONObject, previewPath: String) {
    val app = LocalApp.current
    val changes = sf.a("changes").strs()
    val n = changes.size
    Banner(if (n > 0) "Draft · $n change${if (n > 1) "s" else ""} not published" else "Everything is published", if (n > 0) Tone.ac else Tone.ok, Modifier.padding(vertical = 8.dp)) {
        if (n > 0) Small("Changed: " + changes.joinToString(", ") { Fr.SF_KEYS[it] ?: it } + "." + if (!sf.b("can_publish")) " Someone with the Owner, Admin or Content role publishes it." else "", color = C.carbon)
        else Small("Saving puts your changes in a draft. Nothing changes on the store until it is published.", color = C.carbon)
        Gap(6)
        Flow {
            Btn("Preview", { app.go("preview", previewPath) }, small = true)
            if (n > 0) Btn("Discard draft", { app.ask = Ask("Discard the draft?", "The store keeps what is published.", "Discard", danger = true) { app.api.delete("/storefront/draft"); app.toast("Draft discarded"); null } }, small = true)
            if (n > 0 && sf.b("can_publish") && app.may("publish")) Btn("Publish $n change${if (n > 1) "s" else ""}…", {
                app.ask = Ask("Publish to the store now?", changes.joinToString("\n") { "• " + (Fr.SF_KEYS[it] ?: it) }, "Publish") {
                    app.api.post("/storefront/publish"); app.toast("Published · shown in the activity log"); null
                }
            }, small = true, kind = Kind.Primary)
        }
    }
    val hist = sf.a("history").objs()
    if (hist.size > 1) {
        var open by remember { mutableStateOf(false) }
        LinkBtn(if (open) "Hide published versions" else "Published versions (${hist.size})", { open = !open }, C.annot)
        if (open) hist.forEachIndexed { i, h ->
            ListRow(minH = 48.dp) {
                Column(Modifier.weight(1f)) { MonoT(Fr.whenStr(h.s("created_at"))); Body(h.s("user_email").substringBefore("@"), style = T.body.copy(fontSize = 14.sp)) }
                if (i == 0) MonoT("current") else LinkBtn("Put back in the draft", {
                    app.ask = Ask("Put this version back in the draft?", "Check it with Preview, then publish.", "Put back") { app.api.post("/storefront/restore/${h.i("id")}"); app.toast("The older version is now the draft"); null }
                })
            }
        }
    }
}

@Composable
fun HomepageScreen() {
    val app = LocalApp.current
    val l = load { app.api.obj("/storefront") to app.api.arr("/products").objs() }
    val act = remember { arrayOfNulls<() -> Unit>(1) }
    Screen(onRefresh = { l.reload() }, bottom = { Btn("Save draft", { act[0]?.invoke() }, Modifier.weight(1f), kind = Kind.Primary) }) {
        Gap(8)
        Small("Sections, hero, featured products and banner. Founder and About texts are in Pages.")
        Loaded(l) { (sf, products) -> HomepageForm(sf, products, act) }
    }
}

@Composable
private fun HomepageForm(sf: JSONObject, products: List<JSONObject>, act: Array<(() -> Unit)?>) {
    val app = LocalApp.current
    val v = sf.o("values")
    val sections = sf.o("sections")
    val keys = listOf("site_announce", "site_hero_title", "site_hero_text", "site_hero_product", "site_promo_title", "site_promo_text", "site_promo_cta", "site_promo_url", "site_promo_product", "site_promo_from", "site_promo_to", "site_instagram", "site_tiktok", "site_new_note")
    val f = remember(sf) { mutableStateMapOf<String, String>().apply { keys.forEach { put(it, v.s(it)) }; put("site_brands", v.s("site_brands").split(",").filter { it.isNotBlank() }.joinToString("\n")) } }
    var promoOn by remember(sf) { mutableStateOf(v.s("site_promo_on") == "1") }
    val online = products.filter { it.b("active") }
    val withPhoto = online.filter { it.opt("cover") != null && it.s("cover").isNotBlank() }
    val order = remember(sf) {
        val on = v.s("site_sections").split(",").filter { sections.has(it) }
        mutableStateListOf<Pair<String, Boolean>>().apply { (on + sections.keyList().filter { it !in on }).forEach { add(it to (it in on)) } }
    }
    val featured = remember(sf) { mutableStateListOf<Int>().apply { v.s("site_featured").split(",").mapNotNull { it.toIntOrNull() }.filter { id -> online.any { it.i("id") == id } }.forEach { add(it) } } }
    var fq by remember { mutableStateOf("") }
    fun lab(p: JSONObject) = "${p.label()} · ${Fr.dh(p.l("price"))}" + if (p.i("stock") > 0) "" else " (sold out)"
    val photoOpts = { none: String -> linkedMapOf("" to none) + withPhoto.associate { it.i("id").toString() to lab(it) } }

    DraftBar(sf, "/")
    Sec("Announcement bar")
    Small("One short line at the top of every page (in French). Only write what you really offer. Empty = no bar.")
    Field("Text", f["site_announce"]!!, { f["site_announce"] = it.take(140) })
    Sec("Hero (top of the homepage)")
    Field("Title", f["site_hero_title"]!!, { f["site_hero_title"] = it.take(120) })
    Field("Text", f["site_hero_text"]!!, { f["site_hero_text"] = it.take(240) }, lines = 2)
    Select("Photo (from one of your products)", photoOpts("Automatic: one of your products"), f["site_hero_product"]!!, { f["site_hero_product"] = it })
    Sec("Homepage sections")
    Small("Tick what to show and change the order with the arrows. An empty section hides itself.")
    order.forEachIndexed { i, (k, on) ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            CheckRow(Fr.SECTIONS[k] ?: sections.s(k), on, { order[i] = k to it }, Modifier.weight(1f))
            Btn("↑", { order.add(i - 1, order.removeAt(i)) }, Modifier.size(48.dp), small = true, enabled = i > 0, desc = "Move up ${Fr.SECTIONS[k]}")
            Btn("↓", { order.add(i + 1, order.removeAt(i)) }, Modifier.size(48.dp), small = true, enabled = i < order.size - 1, desc = "Move down ${Fr.SECTIONS[k]}")
        }
    }
    Sec("Featured products", "${featured.size} chosen")
    Small("Shown as « Meilleures ventes » when there are real sales in 90 days, otherwise as « Notre sélection », in the order you tick them.")
    SearchField(fq, { fq = it }, "Filter products")
    online.filter { fq.isBlank() || norm(lab(it)).contains(norm(fq)) }.take(60).forEach { p ->
        val n = featured.indexOf(p.i("id"))
        CheckRow((if (n >= 0) "${n + 1}. " else "") + lab(p), n >= 0, { c -> featured.remove(p.i("id")); if (c) featured.add(p.i("id")) })
    }
    Sec("Promo banner")
    Small("Only for a real offer. It shows between the dates you choose (empty = no limit).")
    CheckRow("Show the banner", promoOn, { promoOn = it })
    Field("Title", f["site_promo_title"]!!, { f["site_promo_title"] = it.take(120) }, error = if (promoOn && f["site_promo_title"].isNullOrBlank()) "Required to show the banner" else null)
    Field("Text", f["site_promo_text"]!!, { f["site_promo_text"] = it.take(240) }, lines = 2)
    Field("Button text", f["site_promo_cta"]!!, { f["site_promo_cta"] = it.take(40) }, placeholder = "Voir les offres")
    Field("Button link (/page or https://…)", f["site_promo_url"]!!, { f["site_promo_url"] = it.take(200) }, placeholder = "/bonnes-affaires", mono = true)
    Select("Photo", photoOpts("No photo"), f["site_promo_product"]!!, { f["site_promo_product"] = it })
    DateField("From", f["site_promo_from"]!!, { f["site_promo_from"] = it }, clearable = true)
    DateField("Until", f["site_promo_to"]!!, { f["site_promo_to"] = it }, clearable = true)
    Sec("Brand order")
    Small("One brand per line, in the order you want. Others follow, sorted by stock.")
    Field("Brands", f["site_brands"]!!, { f["site_brands"] = it }, lines = 4, placeholder = "Sony\nCanon\nNikon")
    Sec("Links and contact")
    Field("Instagram profile", f["site_instagram"]!!, { f["site_instagram"] = it }, placeholder = "https://www.instagram.com/…", mono = true)
    Field("TikTok profile", f["site_tiktok"]!!, { f["site_tiktok"] = it }, placeholder = "https://www.tiktok.com/@…", mono = true)
    Sec("New gear note")
    Field("Note on new products (French)", f["site_new_note"]!!, { f["site_new_note"] = it.take(120) }, placeholder = "Neuf, original, dans son emballage d’origine.")
    Gap(16)
    act[0] = ActLambda@{
        if (promoOn && f["site_promo_title"].isNullOrBlank()) { app.toast("Add a heading to show the banner."); return@ActLambda }
        val body = JSONObject()
        f.forEach { (k, x) -> body.put(k, if (k == "site_brands") x.lines().map { it.trim() }.filter { it.isNotBlank() }.joinToString(",") else x) }
        body.put("site_promo_on", if (promoOn) "1" else "")
        body.put("site_sections", order.filter { it.second }.joinToString(",") { it.first })
        body.put("site_featured", featured.joinToString(","))
        app.run(ok = "Draft saved. Check the preview, then publish.") { app.api.put("/storefront", body) }
    }
    Gap(24)
}

@Composable
fun PagesScreen() {
    val app = LocalApp.current
    val l = load { app.api.obj("/storefront") }
    val act = remember { arrayOfNulls<() -> Unit>(1) }
    Screen(onRefresh = { l.reload() }, bottom = { Btn("Save draft", { act[0]?.invoke() }, Modifier.weight(1f), kind = Kind.Primary) }) {
        Gap(8)
        Small("Texts in French. Delivery, returns and warranty wording comes from Commerce settings, so every page says the same thing.")
        Loaded(l) { sf ->
            val v = sf.o("values")
            val keys = listOf("site_founder_quote", "site_founder_text", "site_founder_short", "site_about_title", "site_about_intro", "site_about_offer")
            val f = remember(sf) { mutableStateMapOf<String, String>().apply { keys.forEach { put(it, v.s(it)) } } }
            DraftBar(sf, "/a-propos")
            Sec("The founder (homepage)")
            Field("Quote (no quotation marks, they are added)", f["site_founder_quote"]!!, { f["site_founder_quote"] = it.take(160) })
            Field("Text on computers (blank line = new paragraph)", f["site_founder_text"]!!, { f["site_founder_text"] = it.take(900) }, lines = 5)
            Field("Text on phones (one short paragraph)", f["site_founder_short"]!!, { f["site_founder_short"] = it.take(300) }, lines = 3)
            Small("The founder stays anonymous: no name or photo is shown.")
            Sec("About", right = { LinkBtn("Preview", { app.go("preview", "/a-propos") }) })
            Field("Title", f["site_about_title"]!!, { f["site_about_title"] = it.take(90) })
            Field("Introduction", f["site_about_intro"]!!, { f["site_about_intro"] = it.take(500) }, lines = 3)
            Field("« Ce que nous proposons » (what we offer)", f["site_about_offer"]!!, { f["site_about_offer"] = it.take(500) }, lines = 3)
            Small("« Pourquoi nous faire confiance » and « Comment ça marche » come from the commerce settings.")
            Gap(16)
            act[0] = { app.run(ok = "Draft saved. Check the preview, then publish.") { app.api.put("/storefront", JSONObject(f.toMap())) } }
        }
    }
}

@Composable
fun NotesScreen() {
    val app = LocalApp.current
    val l = load { app.api.obj("/notes") }
    Screen(onRefresh = { l.reload() }) {
        Gap(8)
        Small("The store's buying guides (« Notes » on the homepage). Each note is edited as a draft, then published.")
        Btn("+ New note", { app.go("note", "") }, kind = Kind.Primary, small = true)
        Loaded(l) { d ->
            val notes = d.a("notes").objs()
            if (notes.isEmpty()) Empty("No notes.")
            notes.forEachIndexed { i, n ->
                ListRow({ app.go("note", n.s("slug")) }) {
                    MonoT((i + 1).toString().padStart(2, '0'))
                    Column(Modifier.weight(1f)) {
                        Body(n.s("title"), style = T.bold)
                        MonoT("/guides/${n.s("slug")}")
                        Flow(gap = 4.dp) {
                            if (n.b("live")) ChipT("Published", Tone.ok) else if (n.b("hidden")) ChipT("Hidden") else ChipT("Not published", Tone.wa)
                            if (n.b("draft")) ChipT("Changes waiting", Tone.ac)
                        }
                    }
                    Column {
                        fun reorder(j: Int) { val o = notes.map { it.s("slug") }.toMutableList(); o.add(j, o.removeAt(i)); app.run { app.api.put("/notes/order", jo("order" to JSONArray(o))) } }
                        Btn("↑", { reorder(i - 1) }, Modifier.size(48.dp), small = true, enabled = i > 0, desc = "Move up ${n.s("title")}")
                        Btn("↓", { reorder(i + 1) }, Modifier.size(48.dp), small = true, enabled = i < notes.size - 1, desc = "Move down ${n.s("title")}")
                    }
                }
            }
            Small("The first published note leads the « Notes » section of the homepage.")
        }
    }
}

@Composable
fun NoteScreen(slug: String) {
    val app = LocalApp.current
    val l = load(slug) { if (slug.isBlank()) JSONObject().put("can_publish", app.may("publish")) else app.api.obj("/notes/$slug") }
    val act = remember { arrayOfNulls<() -> Unit>(1) }
    Screen(onRefresh = if (slug.isNotBlank()) ({ l.reload() }) else null, bottom = { Btn("Save draft", { act[0]?.invoke() }, Modifier.weight(1f), kind = Kind.Primary) }) {
        Loaded(l) { n ->
            val f = remember(n) { mutableStateMapOf("title" to n.s("title"), "teaser" to n.s("teaser"), "description" to n.s("description"), "body" to n.s("body"), "links" to n.s("links")) }
            Gap(8)
            if (slug.isNotBlank()) {
                MonoT("/guides/$slug")
                Lead(n.s("title"), size = 26)
                Flow(gap = 4.dp) { ChipT(if (n.b("live")) "On the store" else "Not on the store", if (n.b("live")) Tone.ok else Tone.ne); if (n.b("draft")) ChipT("Draft waiting", Tone.ac) }
                Gap(8)
                fun act(a: String, msg: String, q: String?) {
                    if (q == null) app.run(ok = msg) { app.api.post("/notes/$slug/$a") } else app.ask = Ask(q, ok = "Confirm") { app.api.post("/notes/$slug/$a"); app.toast(msg); null }
                }
                Flow {
                    Btn("Preview", { app.go("preview", "/guides/$slug") }, small = true)
                    if (n.b("draft")) Btn("Discard draft", { act("discard", "Draft discarded", "Discard the draft? The published note stays as it is.") }, small = true)
                    if (n.b("can_publish") && n.b("draft")) Btn("Publish", { act("publish", "Note published", "Publish this note to the store now?") }, small = true, kind = Kind.Primary)
                    if (n.b("can_publish") && !n.b("draft")) {
                        if (n.b("live")) Btn("Hide from the store", { act("hide", "Hidden from the store", "Hide this note? You can show it again later.") }, small = true)
                        else Btn("Show on the store", { act("show", "On the store", null) }, small = true, kind = Kind.Primary)
                    }
                }
            } else { Lead("New note", size = 26); Small("Saved as a draft. It appears on the store once published.") }
            Field("Title (French)", f["title"]!!, { f["title"] = it.take(90) })
            Field("Teaser (one line under the title)", f["teaser"]!!, { f["teaser"] = it.take(160) })
            Field("Description for Google (optional)", f["description"]!!, { f["description"] = it.take(200) })
            Field("Text", f["body"]!!, { f["body"] = it.take(20000) }, lines = 14)
            Small("Format: « ## Titre » for a section · blank line between paragraphs · « - » for a list · **bold** · [texte](/occasion) for a link · « | Modèle | Capteur | » lines for a table. No HTML.")
            Field("« Voir le matériel » links (Label | /page, one per line)", f["links"]!!, { f["links"] = it.take(1000) }, lines = 4, mono = true)
            Gap(12)
            act[0] = ActLambda@{
                if (f["title"].isNullOrBlank() || f["body"].isNullOrBlank()) { app.toast("The title and text are required."); return@ActLambda }
                app.run(refresh = true) {
                    if (slug.isNotBlank()) { app.api.put("/notes/$slug", JSONObject(f.toMap())); app.toast("Draft saved") }
                    else { val r = app.api.post("/notes", JSONObject(f.toMap())) as JSONObject; app.toast("Draft saved"); app.replace("note", r.s("slug")) }
                }
            }
            val hist = n.a("history").objs()
            if (hist.isNotEmpty()) {
                Sec("Published versions")
                hist.forEachIndexed { i, h ->
                    ListRow(minH = 48.dp) {
                        Column(Modifier.weight(1f)) { MonoT(Fr.whenStr(h.s("created_at"))); Body(h.s("user_email").substringBefore("@"), style = T.body.copy(fontSize = 14.sp)) }
                        if (i == 0) MonoT("current") else LinkBtn("Put back in the draft", { app.ask = Ask("Put this version back in the draft?", ok = "Put back") { app.api.post("/notes/$slug/restore/${h.i("id")}"); app.toast("The older version is now the draft"); null } })
                    }
                }
            }
        }
    }
}

/** The real store page, with the draft shown to signed-in staff (?apercu=1 + the app's token). */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PreviewScreen(arg: String) {
    val app = LocalApp.current
    val path = arg.ifBlank { "/" }
    val url = app.api.base + path + (if ("?" in path) "&" else "?") + "apercu=1"
    var loading by remember { mutableStateOf(true) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            MonoT(if (loading) "Loading… $path" else "Preview · $path", modifier = Modifier.weight(1f))
            LinkBtn("Open in the browser", { app.browse(app.api.base + path) })
        }
        AndroidView(factory = { ctx ->
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, u: String?) { loading = false }
                    // Stay on the store; anything else (WhatsApp, Instagram) opens outside.
                    override fun shouldOverrideUrlLoading(view: WebView?, req: android.webkit.WebResourceRequest?): Boolean {
                        val u = req?.url?.toString() ?: return false
                        if (u.startsWith(app.api.base)) { view?.loadUrl(u, mapOf("Authorization" to app.api.authHeader())); return true }
                        app.browse(u); return true
                    }
                }
                loadUrl(url, mapOf("Authorization" to app.api.authHeader()))
            }
        }, modifier = Modifier.fillMaxSize())
    }
}
