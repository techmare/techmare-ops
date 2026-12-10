package ma.techmare.ops.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ma.techmare.ops.data.ApiError
import ma.techmare.ops.data.Fr
import ma.techmare.ops.data.Photos
import ma.techmare.ops.data.a
import ma.techmare.ops.data.b
import ma.techmare.ops.data.i
import ma.techmare.ops.data.ints
import ma.techmare.ops.data.jo
import ma.techmare.ops.data.l
import ma.techmare.ops.data.label
import ma.techmare.ops.data.o
import ma.techmare.ops.data.objs
import ma.techmare.ops.data.s
import ma.techmare.ops.data.unitRef
import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer

fun norm(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()
fun pref(p: JSONObject) = if (p.s("condition") == "occasion") unitRef(p.i("id")) else ""

private val PVIEWS = linkedMapOf<String, Pair<String, (JSONObject) -> Boolean>>(
    "all" to ("Tous" to { _ -> true }),
    "stock" to ("En stock" to { p -> p.b("active") && p.i("stock") > 0 }),
    "sold" to ("Épuisés" to { p -> p.b("active") && p.i("stock") <= 0 }),
    "hidden" to ("Masqués" to { p -> !p.b("active") }),
    "photos" to ("Sans photos d’unité" to { p -> p.i("stock") > 0 && p.s("condition") == "occasion" && !p.b("own_photos") }),
    "uninspected" to ("Non inspectés" to { p -> p.s("condition") == "occasion" && p.i("stock") > 0 && p.s("inspection").isBlank() }),
    "waiting" to ("Clients en attente" to { p -> p.i("waiting") > 0 }),
)

@Composable
fun ProductsScreen() {
    val app = LocalApp.current
    var view by rememberMem("pView", "all")
    var q by rememberMem("pQ")
    val picked = remember { app.mem.getOrPut("pPicked") { mutableStateListOf<Int>() } as SnapshotStateList<Int> }
    val l = load { app.api.arr("/products").objs() to (runCatching { app.api.obj("/products-bulk").a("history").objs() }.getOrDefault(emptyList())) }
    Screen(onRefresh = { l.reload() }) {
        Gap(8)
        Flow {
            Btn("+ Nouveau produit", { app.go("product", "new") }, kind = Kind.Primary, small = true)
            Btn("Importer un CSV", { app.go("import") }, small = true)
            Btn("Exporter", { exportSheet(app, "products", "Produits") }, small = true)
            if (app.may("delete")) Btn("Archivés", { app.go("archived") }, small = true)
        }
        Field("Rechercher", q, { q = it }, placeholder = "Marque, nom, rayon, TM-U…")
        Loaded(l) { (all, hist) ->
            Seg(PVIEWS.mapNotNull { (k, v) -> val c = all.count(v.second); if (k != "all" && c == 0 && k != view) null else Triple(k, v.first, c.toString()) }, view, { view = it })
            val words = norm(q).split(" ").filter { it.isNotBlank() }
            val rows = all.filter(PVIEWS[view]?.second ?: { true }).filter { p -> words.all { w -> norm("${p.s("brand")} ${p.s("name")} ${Fr.CAT[p.s("category")]} ${pref(p)}").contains(w) } }
            if (picked.isNotEmpty()) {
                Banner("${picked.size} sélectionné${if (picked.size > 1) "s" else ""}", Tone.ac, Modifier.padding(vertical = 8.dp)) {
                    Flow {
                        Btn("Modifier…", { app.mem["bulkIds"] = picked.toList(); app.go("bulk") }, kind = Kind.Primary, small = true)
                        Btn("Tout désélectionner", { picked.clear() }, small = true)
                    }
                }
            } else Small("Appui long sur un produit pour le sélectionner (modification groupée).")
            if (rows.isEmpty()) Empty(if (all.isEmpty()) "Aucun produit. Ajoutez le premier !" else "Aucun produit ne correspond.")
            rows.take(200).forEach { p ->
                val id = p.i("id"); val on = id in picked
                Row(
                    Modifier.fillMaxWidth().background(if (on) C.white else C.paper)
                        .androidx_combined({ if (picked.isNotEmpty()) { if (on) picked.remove(id) else picked.add(id) } else app.go("product", id.toString()) }, { if (on) picked.remove(id) else picked.add(id) })
                        .padding(vertical = 10.dp, horizontal = 6.dp)
                        .semantics(mergeDescendants = true) { contentDescription = "${p.label()}, ${Fr.dh(p.l("price"))}, stock ${p.i("stock")}" + if (on) ", sélectionné" else "" },
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (picked.isNotEmpty()) Text(if (on) "☑" else "☐", style = T.h3)
                    Thumb(p.opt("cover"))
                    Column(Modifier.weight(1f)) {
                        Body(p.label(), style = T.bold, maxLines = 2)
                        MonoT(listOf(if (p.s("condition") == "occasion") "Occasion" else "Neuf", pref(p), Fr.CAT[p.s("category")] ?: "").filter { it.isNotBlank() }.joinToString(" · "))
                        Flow(gap = 4.dp) {
                            ChipT(if (p.b("active")) "En ligne" else "Masqué", if (p.b("active")) Tone.ok else Tone.ne)
                            if (p.b("demo")) ChipT("démo", Tone.wa)
                            if (p.s("condition") == "occasion" && !p.b("own_photos")) ChipT("Sans photos", Tone.wa)
                            if (p.s("condition") == "occasion" && p.s("inspection").isBlank()) ChipT("Non inspecté", Tone.wa)
                            if (p.i("waiting") > 0) ChipT("${p.i("waiting")} en attente", Tone.ac)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(Fr.dh(p.l("price")), style = T.num)
                        if (p.l("old_price") > 0) MonoT(Fr.dh(p.l("old_price")))
                        Text(if (p.i("stock") > 0) "Stock ${p.i("stock")}" else "Épuisé", style = T.small, color = if (p.i("stock") > 0) C.annot else C.red)
                    }
                }
                Hr()
            }
            if (rows.size > 200) Small("200 premiers sur ${rows.size} : affinez la recherche.")
            if (hist.isNotEmpty()) {
                Sec("Modifications groupées récentes", "annulables 7 jours")
                hist.forEach { h ->
                    ListRow(minH = 52.dp) {
                        Column(Modifier.weight(1f)) {
                            MonoT("${Fr.whenStr(h.s("created_at"))} · ${h.s("user_email").substringBefore("@")}")
                            Body("${Fr.BULK[h.s("action")] ?: h.s("action")}${if (h.s("value").isNotBlank()) " (${h.s("value")})" else ""} · ${h.i("n")} produit(s)", style = T.body.copy(fontSize = 14.sp))
                        }
                        if (h.b("can_undo") || !h.has("can_undo")) LinkBtn("Annuler", { undoBulk(app, h.i("id")) })
                    }
                }
            }
        }
    }
}

fun undoBulk(app: AppState, op: Int) {
    app.ask = Ask("Annuler cette modification groupée ?", "Les produits modifiés depuis par quelqu’un sont laissés tels quels.", "Annuler la modification") {
        val r = app.api.post("/products-bulk/$op/undo") as JSONObject
        val kept = r.a("kept").length()
        app.toast("Annulé : ${r.i("restored")} rétabli(s)" + if (kept > 0) " · $kept gardé(s), modifiés depuis" else ""); null
    }
}

/** Long press without pulling in the experimental combinedClickable at every call site. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun Modifier.androidx_combined(onClick: () -> Unit, onLong: () -> Unit) = this.combinedClickable(onClick = onClick, onLongClick = onLong, onLongClickLabel = "Sélectionner", role = Role.Button)

fun exportSheet(app: AppState, what: String, label: String, dates: Boolean = what != "products") {
    val doIt = { from: String, to: String ->
        app.run(refresh = false) {
            val qs = if (dates) "?from=$from&to=$to" else ""
            val f = app.api.download("/export/$what.csv$qs", java.io.File(app.ctx.cacheDir, "exports"))
            share(app.ctx, f)
        }
    }
    if (!dates) { doIt("", ""); return }
    app.ask = Ask("Exporter : $label", "Un fichier CSV pour Excel ou Google Sheets, à partager.", "Exporter", fields = listOf(
        AskField("from", "Du (AAAA-MM-JJ)", Fr.isoDay(30)), AskField("to", "Au (AAAA-MM-JJ)", Fr.isoDay(0)),
    )) { v ->
        val ok = Regex("\\d{4}-\\d{2}-\\d{2}")
        if (!ok.matches(v["from"].orEmpty()) || !ok.matches(v["to"].orEmpty())) "Dates au format 2026-12-01." else { doIt(v["from"]!!, v["to"]!!); null }
    }
}

// ---------- product form ----------
private class Pic(val id: Int? = null, val data: JSONObject? = null, val uri: Uri? = null)

@Composable
fun ProductScreen(arg: String) {
    val app = LocalApp.current
    val isNew = arg == "new"
    val l = load(arg) { if (isNew) JSONObject().put("category", "boitier").put("condition", "neuf").put("stock", 1).put("active", 1) else app.api.obj("/products/${arg.toInt()}") }
    Loaded(l) { p -> ProductForm(p, isNew) }
}

@Composable
private fun ProductForm(p: JSONObject, isNew: Boolean) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val f = remember(p) {
        mutableStateMapOf<String, String>().apply {
            listOf("name", "brand", "category", "type", "mount", "sensor", "compat", "condition", "grade", "notes", "description", "specs").forEach { put(it, p.s(it)) }
            listOf("price", "old_price", "new_price", "shutter_count", "stock").forEach { k -> put(k, if (p.isNull(k) || !p.has(k)) "" else p.l(k).toString()) }
            put("active", if (p.b("active")) "1" else "0")
        }
    }
    val pics = remember(p) { mutableStateListOf<Pic>().apply { p.a("images").ints().forEach { add(Pic(it)) } } }
    val credited = remember(p) { p.a("credits").objs().map { it.i("id") }.toSet() }
    val insp = remember(p) { mutableStateMapOf<String, Pair<String, String>>().apply { readInsp(p.s("inspection"), this) } }
    var inspDate by remember(p) { mutableStateOf(runCatching { JSONObject(p.s("inspection")).optString("date") }.getOrDefault("")) }
    var dirty by remember(p) { mutableStateOf(false) }
    var conflict by remember(p) { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var errs by remember { mutableStateOf(mapOf<String, String>()) }
    var adding by remember { mutableStateOf(0) }
    fun set(k: String, v: String) { f[k] = v; dirty = true; errs = errs - k }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(8)) { uris ->
        uris.take(8 - pics.size).forEach { u ->
            adding++
            scope.launch {
                try { pics.add(Pic(data = Photos.prepare(app.ctx, u), uri = u)); dirty = true } catch (e: Exception) { app.toast("Impossible de lire cette photo.") }
                adding--
            }
        }
        if (uris.size > 8 - pics.size) app.toast("8 photos maximum.")
    }
    var shot by remember { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = shot
        if (ok && u != null && pics.size < 8) {
            adding++
            scope.launch {
                try { pics.add(Pic(data = Photos.prepare(app.ctx, u), uri = u)); dirty = true } catch (e: Exception) { app.toast("Impossible de lire cette photo.") }
                adding--
            }
        }
    }
    DisposableEffect(dirty) {
        app.dirtyGuard = if (dirty) ({ app.ask = Ask("Quitter sans enregistrer ?", "Vos modifications sur cet écran seront perdues.", "Quitter", danger = true) { app.dirtyGuard = null; dirty = false; app.back(); null }; true }) else null
        onDispose { app.dirtyGuard = null }
    }
    val used = f["condition"] == "occasion"
    val cat = f["category"].orEmpty()
    Screen {
        Gap(8)
        if (!isNew) {
            MonoT(listOf(if (used) "Occasion" else "Neuf", pref(p), if (p.b("active")) "en ligne" else "masqué").filter { it.isNotBlank() }.joinToString(" · ").uppercase())
            Lead(p.label())
        } else Lead("Nouveau produit")
        if (conflict) Banner("Quelqu’un a enregistré ce produit pendant que vous le modifiiez. Enregistrer maintenant écraserait sa modification.", Tone.wa, Modifier.padding(vertical = 8.dp)) {
            Btn("Charger sa version", { dirty = false; app.dirtyGuard = null; app.refresh() }, small = true)
        }
        if (used && isNew) Banner("Les occasions arrivent normalement par « Réceptionner une occasion » (référence, inspection, photos).", Tone.ne, Modifier.padding(top = 8.dp)) {
            Btn("Réceptionner une occasion", { app.replace("intake") }, small = true)
        }

        Sec("01 — Photos", "${pics.size}/8")
        if (used && pics.none { it.id == null || it.id !in credited }) Banner("Aucune photo de cette unité : les clients voient « Photo d’illustration ». Ajoutez vos propres photos de cet article.", Tone.wa)
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pics.forEachIndexed { i, pic ->
                Column(Modifier.size(width = 112.dp, height = 168.dp)) {
                    Box(Modifier.size(112.dp).border(if (i == 0) 3.dp else 1.dp, if (i == 0) C.rust else C.carbon)) {
                        if (pic.id != null) Img(app.api.imageUrl(pic.id, "t"), Modifier.size(112.dp), "Photo ${i + 1}") else Img(pic.uri.toString(), Modifier.size(112.dp), "Nouvelle photo ${i + 1}")
                        if (i == 0) Text("COUVERTURE", Modifier.background(C.rust).padding(horizontal = 4.dp), style = T.mono.copy(fontSize = 10.sp), color = C.white)
                        if (pic.id != null && pic.id in credited) Text("Commons", Modifier.align(Alignment.BottomStart).background(C.carbon).padding(horizontal = 4.dp), style = T.mono.copy(fontSize = 10.sp), color = C.paper)
                    }
                    Row {
                        if (i > 0) LinkBtn("★ Couv.", { pics.add(0, pics.removeAt(i)); dirty = true })
                        LinkBtn("Retirer", { pics.removeAt(i); dirty = true }, C.red)
                    }
                }
            }
        }
        Flow {
            Btn("Prendre une photo", {
                val dir = java.io.File(app.ctx.cacheDir, "photos").apply { mkdirs() }
                val f = java.io.File(dir, "unit-${System.currentTimeMillis()}.jpg")
                val u = androidx.core.content.FileProvider.getUriForFile(app.ctx, app.ctx.packageName + ".files", f)
                shot = u; camera.launch(u)
            }, small = true, kind = Kind.Dark, enabled = pics.size < 8 && adding == 0, trailing = { Icn(Ic.camera, null, C.paper, 18.dp) })
            Btn(if (adding > 0) "Préparation…" else "+ Galerie", { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, small = true, busy = adding > 0, enabled = pics.size < 8)
            if (!isNew) Btn("Photos libres (Commons)", { app.go("commons", p.i("id").toString()) }, small = true)
        }
        Small("Réduites sur le téléphone avant l’envoi (1 400 px WebP), comme dans le back-office.")

        Sec("02 — Ce que c’est")
        Field("Nom", f["name"].orEmpty(), { set("name", it) }, placeholder = "A7 III + 28-70mm", error = errs["name"])
        Field("Marque", f["brand"].orEmpty(), { set("brand", it) }, placeholder = "Sony")
        Select("Rayon", Fr.CAT, cat, { set("category", it); f["type"] = "" })
        Select("Sous-rayon (menu de la boutique)", linkedMapOf("" to "Automatique" + (p.o("auto").s("type").let { t -> Fr.TYPES[cat]?.get(t)?.let { " ($it)" } ?: "" })) + Fr.TYPES[cat].orEmpty(), f["type"].orEmpty(), { set("type", it) })
        if (cat == "boitier" || cat == "objectif") {
            Select("Monture", linkedMapOf("" to "Automatique" + (Fr.MOUNTS[p.o("auto").s("mount")]?.let { " ($it)" } ?: "")) + Fr.MOUNTS, f["mount"].orEmpty(), { set("mount", it) })
            Select("Capteur", linkedMapOf("" to "Automatique" + (Fr.SENSORS[p.o("auto").s("sensor")]?.let { " ($it)" } ?: "")) + Fr.SENSORS, f["sensor"].orEmpty(), { set("sensor", it) })
        }
        if (cat == "accessoire") Field("Compatible avec", f["compat"].orEmpty(), { set("compat", it) }, placeholder = "A7 III, A7 IV, FX3")

        Sec("03 — État")
        Select("État", linkedMapOf("neuf" to "Neuf", "occasion" to "Occasion"), f["condition"].orEmpty(), { set("condition", it) })
        if (used) {
            Field("Déclenchements", f["shutter_count"].orEmpty(), { set("shutter_count", it.filter(Char::isDigit)) }, number = true)
            Select("Grade esthétique (montré aux clients)", Fr.GRADES, f["grade"].orEmpty(), { set("grade", it) })
            Field("Prix neuf (DH, pour « vous économisez »)", f["new_price"].orEmpty(), { set("new_price", it.filter(Char::isDigit)) }, number = true)
            Field("Notes sur cette unité (en français)", f["notes"].orEmpty(), { set("notes", it) }, lines = 2, placeholder = "Petite rayure sur le capot…")
            InspectionEditor(cat, insp, inspDate, { inspDate = it; dirty = true }) { dirty = true }
        }

        Sec("04 — Prix et stock")
        Field("Prix (DH)", f["price"].orEmpty(), { set("price", it.filter(Char::isDigit)) }, number = true, error = errs["price"])
        Field("Ancien prix (barré)", f["old_price"].orEmpty(), { set("old_price", it.filter(Char::isDigit)) }, number = true)
        if (isNew) Field("Stock", f["stock"].orEmpty(), { set("stock", it.filter(Char::isDigit)) }, number = true)
        else {
            KV("Stock", p.i("stock").toString(), vStyle = T.big)
            if (!used) LinkBtn("Ajuster le stock avec une raison →", { app.go("inventory", p.i("id").toString()) }) else Small("Une unité unique : son stock bouge avec les commandes.")
        }
        Select("Visibilité", linkedMapOf("1" to "En ligne", "0" to "Masqué"), f["active"].orEmpty(), { set("active", it) })

        Sec("05 — Texte boutique", "français")
        Field("Description", f["description"].orEmpty(), { set("description", it) }, lines = 6)
        Field("Fiche technique (« Libellé : valeur », une par ligne)", f["specs"].orEmpty(), { set("specs", it) }, lines = 5, placeholder = "Capteur : plein format 33 Mpx")

        Gap(16)
        Btn(if (isNew) "Créer le produit" else "Enregistrer", {
            val e = mutableMapOf<String, String>()
            if (f["name"].isNullOrBlank()) e["name"] = "Le nom est obligatoire."
            if (f["price"].isNullOrBlank()) e["price"] = "Le prix est obligatoire."
            val missing = insp.entries.firstOrNull { (_, v) -> (v.first == "defect" || v.first == "nt") && v.second.isBlank() }
            if (used && missing != null) e["insp"] = "Décrivez chaque défaut (et pourquoi un contrôle n’a pas été testé)."
            errs = e
            if (e.isNotEmpty()) { app.toast(e.values.first()); return@Btn }
            busy = true
            scope.launch {
                try {
                    val body = JSONObject()
                    f.forEach { (k, v) -> if (k != "active" && !(k == "stock" && !isNew)) body.put(k, v) }
                    body.put("active", f["active"] == "1")
                    if (!isNew) body.put("version", p.i("version"))
                    body.put("inspection", if (used) inspJson(inspDate, insp) else "")
                    body.put("images", JSONArray().apply { pics.forEach { put(if (it.id != null) jo("id" to it.id) else it.data) } })
                    val saved = (if (isNew) app.api.post("/products", body) else app.api.put("/products/${p.i("id")}", body)) as JSONObject
                    dirty = false; app.dirtyGuard = null
                    app.toast(if (used && f["active"] == "1" && !saved.b("active")) "Enregistré masqué : terminez inspection, grade et 3 photos, puis publiez depuis Occasions." else if (isNew) "Produit créé" else "Enregistré")
                    if (isNew) app.replace("product", saved.i("id").toString()) else app.refresh()
                } catch (x: ApiError) {
                    if (x.status == 409) conflict = true
                    app.toast(x.message ?: "Erreur")
                }
                busy = false
            }
        }, kind = Kind.Primary, full = true, busy = busy)
        if (!isNew) {
            Gap(8)
            Flow {
                Btn("Voir la page", { app.go("preview", "/p/${p.s("slug")}") }, small = true)
                if (app.may("delete")) Btn("Archiver…", {
                    app.ask = Ask("Archiver ce produit ?", "Il quitte la boutique et la liste. Vous pouvez le restaurer depuis Produits → Archivés.", "Archiver", danger = true) {
                        app.api.delete("/products/${p.i("id")}"); app.dirtyGuard = null; app.toast("Archivé"); app.back(); null
                    }
                }, small = true, kind = Kind.Danger)
            }
            MonoT("Enregistré ${Fr.whenStr(p.s("updated_at").ifBlank { p.s("created_at") })}")
            Waiting(p)
        }
    }
}

fun readInsp(json: String, into: MutableMap<String, Pair<String, String>>) {
    runCatching {
        val c = JSONObject(json).optJSONObject("checks") ?: return
        c.keys().forEach { k -> val a = c.optJSONArray(k); if (a != null) into[k] = a.optString(0) to a.optString(1) }
    }
}
fun inspJson(date: String, m: Map<String, Pair<String, String>>): String = JSONObject().put("date", date).put("checks", JSONObject().apply {
    m.forEach { (k, v) -> if (v.first.isNotBlank()) put(k, JSONArray().put(v.first).put(if (v.first == "na") "" else v.second.trim())) }
}).toString()

/** One block per check of the category (src/inspection.js). What is recorded is shown to customers, in French. */
@Composable
fun InspectionEditor(cat: String, m: MutableMap<String, Pair<String, String>>, date: String, onDate: (String) -> Unit, onChange: () -> Unit) {
    val list = Fr.CHECKS[cat].orEmpty()
    val done = list.count { (k, _) -> m[k]?.first?.isNotBlank() == true }
    Sec("Inspection", "$done / ${list.size}")
    Field("Inspecté le (AAAA-MM-JJ)", date, onDate, placeholder = Fr.isoDay(0), mono = true)
    if (date.isBlank()) LinkBtn("Aujourd’hui", { onDate(Fr.isoDay(0)) })
    list.forEach { (k, lab) ->
        val (r, note) = m[k] ?: ("" to "")
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Row { Text(lab, style = T.label, modifier = Modifier.weight(1f)); if (r.isBlank()) MonoT("non vérifié") }
            ResultSeg(r, { m[k] = it to note; onChange() }, lab)
            if (r == "defect" || r == "nt" || r == "ok") Field(
                when (r) { "defect" -> "Décrivez le défaut (obligatoire)"; "nt" -> "Pourquoi non testé (obligatoire)"; else -> "Note (facultatif)" },
                note, { m[k] = r to it; onChange() }, error = if (r != "ok" && note.isBlank()) "Obligatoire" else null,
            )
        }
        Hr()
    }
    Small("Seul ce que vous notez ici est montré aux clients, en français.")
}

/** Customers who asked « Prévenez-moi » for this product. */
@Composable
fun Waiting(p: JSONObject) {
    val app = LocalApp.current
    val l = load(p.i("id"), "wait") { app.api.arr("/alerts?product=${p.i("id")}").objs() }
    val list = l.data.orEmpty()
    if (list.isEmpty()) return
    Sec("Clients en attente", "${list.count { it.s("notified_at").isBlank() }} à prévenir")
    Small(if (p.i("stock") > 0) "Le produit est en stock : envoyez-leur le message." else "Remettez du stock, puis prévenez-les.")
    list.forEach { a ->
        ListRow(minH = 56.dp) {
            Column(Modifier.weight(1f)) { Body("${a.s("name").ifBlank { "—" }} · ${a.s("phone")}", style = T.bold); MonoT(if (a.s("notified_at").isNotBlank()) "Prévenu ${Fr.whenStr(a.s("notified_at"))}" else Fr.whenStr(a.s("created_at"))) }
            if (a.s("notified_at").isBlank()) Column(horizontalAlignment = Alignment.End) {
                Btn("WhatsApp", {
                    app.whatsapp(a.s("phone"), "Bonjour${if (a.s("name").isNotBlank()) " " + a.s("name") else ""}, bonne nouvelle ! ${p.label()} est disponible chez TECHMARE : ${app.api.base}/p/${p.s("slug")}\nPaiement à la livraison, vous testez avant de payer.")
                    app.run(refresh = true) { app.api.post("/alerts/${a.i("id")}/notified") }
                }, small = true, kind = Kind.Whats)
                LinkBtn("Marquer prévenu", { app.run(ok = "Marqué comme prévenu") { app.api.post("/alerts/${a.i("id")}/notified") } })
            }
        }
    }
}

@Composable
fun ArchivedScreen() {
    val app = LocalApp.current
    val l = load { app.api.arr("/products?archived=1").objs() }
    Screen(onRefresh = { l.reload() }) {
        Gap(8); Small("Hors de la boutique. Un produit restauré reste masqué jusqu’à ce que vous le remettiez en ligne.")
        Loaded(l) { list ->
            if (list.isEmpty()) Empty("Rien d’archivé.")
            list.forEach { p ->
                ListRow {
                    Column(Modifier.weight(1f)) { Body(p.label(), style = T.bold); MonoT("${pref(p).ifBlank { "—" }} · ${Fr.dh(p.l("price"))} · archivé ${Fr.whenStr(p.s("archived_at"))}") }
                    Column(horizontalAlignment = Alignment.End) {
                        Btn("Restaurer", { app.run(ok = "Restauré (masqué)") { app.api.post("/products/${p.i("id")}/restore") } }, small = true)
                        LinkBtn("Supprimer…", {
                            app.ask = Ask("Supprimer définitivement ?", "Le produit et ses photos sont supprimés. Impossible à annuler. Un produit déjà commandé ne peut pas être supprimé.", "Supprimer", danger = true) {
                                app.api.delete("/products/${p.i("id")}?hard=1"); app.toast("Supprimé"); null
                            }
                        }, C.red)
                    }
                }
            }
        }
    }
}

@Composable
fun BulkScreen() {
    val app = LocalApp.current
    @Suppress("UNCHECKED_CAST") val ids = (app.mem["bulkIds"] as? List<Int>).orEmpty()
    var action by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    var plan by remember { mutableStateOf<List<JSONObject>?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Screen {
        Gap(8)
        Lead("${ids.size} produit${if (ids.size > 1) "s" else ""}")
        if (ids.isEmpty()) { Empty("Aucun produit sélectionné."); return@Screen }
        Select("Changement", linkedMapOf("" to "— choisir —") + Fr.BULK.filterKeys { it != "import" && (it != "archive" || app.may("delete")) }, action, { action = it; value = ""; plan = null })
        when (action) {
            "price_pct" -> Field("Pourcentage (−90 à 90)", value, { value = it; plan = null }, placeholder = "-10 ou 5")
            "price_set" -> Field("Prix (DH)", value, { value = it.filter(Char::isDigit); plan = null }, number = true)
            "category" -> Select("Rayon", linkedMapOf("" to "— choisir —") + Fr.CAT, value, { value = it; plan = null })
        }
        Btn("Aperçu (rien n’est enregistré)", {
            busy = true
            scope.launch {
                try { plan = (app.api.post("/products-bulk", jo("ids" to JSONArray(ids), "action" to action, "value" to value, "preview" to true)) as JSONObject).a("rows").objs() } catch (e: ApiError) { app.toast(e.message ?: "") }
                busy = false
            }
        }, full = true, enabled = action.isNotBlank() && (action !in setOf("price_pct", "price_set", "category") || value.isNotBlank()), busy = busy && plan == null)
        val pl = plan
        if (pl != null) {
            val ok = pl.filter { it.s("skip").isBlank() }; val skip = pl.filter { it.s("skip").isNotBlank() }
            Sec("Va changer", ok.size.toString())
            ok.forEach { r ->
                ListRow(minH = 52.dp) { Column(Modifier.weight(1f)) { Body(r.s("name"), style = T.bold); Small(bulkDiff(r)) } }
            }
            if (skip.isNotEmpty()) {
                Sec("Laissés tels quels", skip.size.toString())
                skip.forEach { r -> ListRow(minH = 52.dp) { Column(Modifier.weight(1f)) { Body(r.s("name")); MonoT(r.s("skip")) } } }
            }
            Gap(12)
            if (ok.isNotEmpty()) Btn("Appliquer à ${ok.size}", {
                busy = true
                scope.launch {
                    try {
                        val r = app.api.post("/products-bulk", jo("ids" to JSONArray(ok.map { it.i("id") }), "action" to action, "value" to value)) as JSONObject
                        (app.mem["pPicked"] as? SnapshotStateList<*>)?.clear()
                        app.back()
                        app.toast("${r.i("changed")} produit(s) modifié(s)", "Annuler" to { undoBulk(app, r.i("op")) })
                    } catch (e: ApiError) { app.toast(e.message ?: "") }
                    busy = false
                }
            }, kind = Kind.Primary, full = true, busy = busy)
            Small("Annulable 7 jours depuis Produits.")
        }
    }
}

private fun bulkDiff(r: JSONObject): String {
    val b = r.o("before"); val a = r.o("after")
    fun fmt(k: String, v: Any?): String = when (k) {
        "active" -> if (v == true || v == 1) "En ligne" else "Masqué"
        "price", "old_price" -> if (v == null || v == JSONObject.NULL || v.toString() == "0") "—" else Fr.dh(v.toString().toDoubleOrNull()?.toLong())
        "category" -> Fr.CAT[v.toString()] ?: v.toString()
        "archived_at" -> if (v == null || v == JSONObject.NULL) "—" else "Archivé"
        else -> v.toString()
    }
    return listOf("active", "price", "old_price", "category", "archived_at").filter { k -> b.opt(k)?.toString() != a.opt(k)?.toString() && !(k == "archived_at" && b.isNull(k) && a.isNull(k)) }
        .joinToString("\n") { k -> "${fmt(k, b.opt(k))} → ${fmt(k, a.opt(k))}" }
}

@Composable
fun ImportScreen() {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var plan by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            try {
                val bytes = app.ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
                if (bytes.size > 1_000_000) { app.toast("Fichier trop gros (1 Mo maximum)."); return@launch }
                text = String(bytes); name = uri.lastPathSegment?.substringAfterLast('/') ?: "fichier.csv"; busy = true
                plan = app.api.post("/import/products", jo("csv" to text)) as JSONObject
            } catch (e: ApiError) { app.toast(e.message ?: "") } catch (e: Exception) { app.toast("Fichier illisible.") }
            busy = false
        }
    }
    Screen {
        Gap(8)
        Small("Partez de Produits → Exporter, changez les cellules dans Excel ou Google Sheets, puis revenez ici. Vous voyez chaque changement avant que rien ne soit enregistré.")
        Body("• Une ligne avec un ID met à jour ce produit. Les cellules vides ne changent rien.\n• Une ligne sans ID crée un produit neuf (les occasions passent par Réceptionner).\n• Les changements de stock vont au registre « Correction · import CSV ».\n• Annulable 7 jours depuis Produits.", style = T.body.copy(fontSize = 14.sp))
        Gap(8)
        Btn(if (name.isBlank()) "Choisir un fichier CSV" else "Choisir un autre fichier", { pick.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "application/vnd.ms-excel")) }, full = true, busy = busy && plan == null)
        if (name.isNotBlank()) MonoT(name)
        val pl = plan ?: return@Screen
        val c = pl.o("counts")
        Sec("Simulation · rien n’est enregistré")
        Flow { ChipT("${c.i("create")} nouveaux", Tone.ac); ChipT("${c.i("update")} à modifier", Tone.ink); ChipT("${c.i("same")} inchangés"); if (c.i("error") > 0) ChipT("${c.i("error")} en erreur", Tone.ba) }
        if (c.i("error") > 0) Banner("Corrigez les lignes en erreur dans votre fichier et choisissez-le à nouveau. Rien n’est importé tant qu’il y a des erreurs.", Tone.wa, Modifier.padding(vertical = 8.dp))
        if (pl.a("unknown").length() > 0) Small("Colonnes ignorées : ${(0 until pl.a("unknown").length()).joinToString(", ") { pl.a("unknown").getString(it) }}")
        val names = mapOf("name" to "Nom", "brand" to "Marque", "category" to "Rayon", "price" to "Prix", "old_price" to "Prix barré", "new_price" to "Prix neuf", "stock" to "Stock", "active" to "En ligne", "description" to "Description")
        pl.a("rows").objs().filter { it.s("action") != "same" }.forEach { r ->
            ListRow(minH = 52.dp) {
                MonoT(r.i("line").toString())
                Column(Modifier.weight(1f)) {
                    Body(r.s("name"), style = T.bold)
                    val e = r.a("errors")
                    if (e.length() > 0) (0 until e.length()).forEach { Text("× " + Fr.error(e.getString(it)), style = T.small, color = C.red) }
                    else r.a("changes").let { ch -> (0 until ch.length()).forEach { i -> val x = ch.getJSONArray(i); Small(if (x.getString(0) == "new product") "Nouveau · ${x.opt(2)}" else "${names[x.getString(0)] ?: x.getString(0)} : ${x.opt(1).let { if (it == null || it == JSONObject.NULL) "—" else it }} → ${x.opt(2)}") } }
                }
            }
        }
        Gap(12)
        if (c.i("error") == 0 && c.i("create") + c.i("update") > 0) Btn("Importer : ${c.i("create")} nouveaux, ${c.i("update")} modifiés", {
            app.ask = Ask("Importer maintenant ?", "${c.i("create")} nouveau(x) produit(s), ${c.i("update")} modifié(s).", "Importer") {
                val r = app.api.post("/import/products", jo("csv" to text, "apply" to true)) as JSONObject
                app.back()
                app.toast("Importé : ${r.i("created")} nouveaux, ${r.i("updated")} modifiés" + if (r.a("conflicts").length() > 0) " · ${r.a("conflicts").length()} ignorés (modifiés entre-temps)" else "", "Annuler" to { undoBulk(app, r.i("op")) }); null
            }
        }, kind = Kind.Primary, full = true)
    }
}

@Composable
fun CommonsScreen(id: Int) {
    val app = LocalApp.current
    val done = remember { mutableStateListOf<String>() }
    val l = load(id) { app.api.obj("/commons/candidates?product=$id") }
    Screen {
        Gap(8)
        Small("Photos sous licence libre de Wikimedia Commons. L’auteur et la licence viennent de Wikimedia, et le crédit s’affiche sous la photo, comme la licence l’exige. Touchez une photo pour l’utiliser.")
        Loaded(l) { r ->
            Lead(r.o("product").label().ifBlank { "Produit" }, size = 24)
            val cands = r.a("candidates").objs()
            if (cands.isEmpty()) Empty("Aucune photo libre trouvée.")
            cands.forEach { c ->
                val isDone = c.s("title") in done
                Row(Modifier.fillMaxWidth().clickable(enabled = !isDone, role = Role.Button) {
                    app.run(refresh = false) { app.api.post("/commons/import", jo("product_id" to id, "title" to c.s("title"))); done.add(c.s("title")); app.toast("Photo ajoutée") }
                }.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Img(c.s("thumb"), Modifier.size(96.dp), c.s("title"))
                    Column(Modifier.weight(1f)) { Small(c.s("title"), maxLines = 2); MonoT("${c.s("author")} · ${c.s("license")}") }
                    if (isDone) ChipT("Ajoutée", Tone.ok)
                }
                Hr()
            }
        }
    }
}

@Composable
fun rememberLaunch(): (suspend () -> Unit) -> Unit { val s = rememberCoroutineScope(); return { b -> s.launch { b() } } }
@Composable
fun OnceEffect(key: Any?, block: suspend () -> Unit) = LaunchedEffect(key) { block() }
