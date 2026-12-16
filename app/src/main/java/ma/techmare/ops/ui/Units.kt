package ma.techmare.ops.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ma.techmare.ops.data.ApiError
import ma.techmare.ops.data.Fr
import ma.techmare.ops.data.a
import ma.techmare.ops.data.b
import ma.techmare.ops.data.i
import ma.techmare.ops.data.jo
import ma.techmare.ops.data.l
import ma.techmare.ops.data.n
import ma.techmare.ops.data.o
import ma.techmare.ops.data.objs
import ma.techmare.ops.data.s
import ma.techmare.ops.data.strs
import ma.techmare.ops.data.unitRef
import org.json.JSONObject

fun stageTone(s: String) = when (s) { "live" -> Tone.ok; "ready" -> Tone.ac; "repair" -> Tone.ba; "sold", "reserved" -> Tone.ne; else -> Tone.wa }

@Composable
fun UnitsScreen() {
    val app = LocalApp.current
    var f by rememberMem("uFilter", "")
    var q by rememberMem("uQ")
    val l = load { app.api.arr("/units").objs() }
    Screen(onRefresh = { l.reload() }) {
        Gap(8)
        Btn("+ Take in a used unit", { app.go("intake") }, kind = Kind.Primary, full = true)
        Small("One record per physical item. A used unit goes on the store only once inspected, graded, priced and photographed.")
        Loaded(l) { units ->
            Seg(listOf(Triple("", "All", units.count { it.s("stage") != "sold" }.toString())) + Fr.STAGE.map { (k, v) -> Triple(k, v, units.count { it.s("stage") == k }.toString()) }, f, { f = it })
            SearchField(q, { q = it }, "TM-U…, model, serial")
            val words = norm(q).split(" ").filter { it.isNotBlank() }
            val list = units.filter { if (f.isBlank()) it.s("stage") != "sold" else it.s("stage") == f }
                .filter { u -> words.all { w -> norm("${u.s("ref")} ${u.s("brand")} ${u.s("name")} ${u.s("serial")}").contains(w) } }
            if (list.isEmpty()) Empty(if (units.isEmpty()) "No used units yet. Take one in to start its record." else "No unit at this stage.")
            list.forEach { u ->
                val ins = u.o("insp")
                ListRow({ app.go("unit", u.i("id").toString()) }, desc = "${u.s("ref")}, ${u.s("brand")} ${u.s("name")}, ${Fr.STAGE[u.s("stage")]}") {
                    Thumb(u.opt("cover"))
                    Column(Modifier.weight(1f)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { Text(u.s("ref"), style = T.ref); ChipT(Fr.STAGE[u.s("stage")] ?: u.s("stage"), stageTone(u.s("stage"))) }
                        Body("${u.s("brand")} ${u.s("name")}".trim(), style = T.bold)
                        MonoT("Inspection ${ins.i("recorded")}/${ins.i("total")}" + (if (ins.i("defects") > 0) " · ${ins.i("defects")} defect(s)" else "") + " · photos ${if (u.b("demo")) 0 else u.i("own_photos")}/3" + (Fr.GRADES[u.s("grade")]?.takeIf { u.s("grade").isNotBlank() }?.let { " · $it" } ?: ""))
                    }
                    Text(Fr.dh(u.l("price")), style = T.num)
                }
            }
        }
    }
}

/** Take in a used unit: it gets its TM-U reference now and stays off the store until inspected, graded and photographed. */
@Composable
fun IntakeScreen(arg: String) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val l = load { app.api.arr("/sell").objs().filter { it.s("status") != "declined" } }
    val f = remember { mutableStateMapOf("brand" to "", "name" to "", "category" to "", "serial" to "", "source" to "Walk-in seller", "buyin_id" to "", "acquired_at" to Fr.isoDay(0), "cost" to "", "price" to "", "shutter_count" to "", "accessories" to "", "note" to "") }
    var errs by remember { mutableStateOf(mapOf<String, String>()) }
    var busy by remember { mutableStateOf(false) }
    var prefilled by remember { mutableStateOf(false) }
    val act = remember { arrayOfNulls<() -> Unit>(1) }
    val sources = linkedMapOf("Walk-in seller" to "Walk-in seller", "Buy-in request" to "Buy-in request (website)", "Supplier" to "Supplier", "Trade-in" to "Trade-in")
    Screen(bottom = { Btn("Create unit →", { act[0]?.invoke() }, Modifier.weight(1f), kind = Kind.Primary, busy = busy) }) {
        Gap(8)
        Small("It gets its TM-U reference now and stays off the store until it is inspected, graded and photographed.")
        Loaded(l) { buyins ->
            if (!prefilled && arg.startsWith("buyin:")) {
                buyins.firstOrNull { it.i("id").toString() == arg.removePrefix("buyin:") }?.let { b ->
                    f["buyin_id"] = b.i("id").toString(); f["source"] = "Buy-in request"; f["name"] = b.s("model"); f["category"] = b.s("category")
                    f["accessories"] = b.s("accessories"); b.n("shutter_count")?.let { f["shutter_count"] = it.toString() }
                }
                prefilled = true
            }
            Field("Brand", f["brand"]!!, { f["brand"] = it }, placeholder = "Canon")
            Field("Model", f["name"]!!, { f["name"] = it; errs = errs - "name" }, placeholder = "EOS R6", error = errs["name"])
            Select("Category", linkedMapOf("" to "— choisir —") + Fr.CAT, f["category"]!!, { f["category"] = it; errs = errs - "category" }, error = errs["category"])
            Field("Serial number", f["serial"]!!, { f["serial"] = it }, hint = "private · for warranty", mono = true)
            Select("Source", sources, f["source"]!!, { f["source"] = it })
            Select("Linked buy-in request", linkedMapOf("" to "—") + buyins.filter { it.s("status") != "bought" || it.i("id").toString() == f["buyin_id"] }.associate { it.i("id").toString() to "${it.s("ref")} · ${it.s("model")}" + if (it.l("asking_price") > 0) " · ${Fr.dh(it.l("asking_price"))}" else "" },
                f["buyin_id"]!!, { f["buyin_id"] = it; if (it.isNotBlank()) f["source"] = "Buy-in request" })
            DateField("Received on", f["acquired_at"]!!, { f["acquired_at"] = it })
            if (app.may("costs")) Field("Cost (DH)", f["cost"]!!, { f["cost"] = it.filter(Char::isDigit) }, hint = "private · never on the store", number = true)
            Field("Asking price (DH)", f["price"]!!, { f["price"] = it.filter(Char::isDigit); errs = errs - "price" }, hint = "can change after inspection", number = true, error = errs["price"])
            if (f["category"] == "boitier") { Field("Shutter count", f["shutter_count"]!!, { f["shutter_count"] = it.filter(Char::isDigit) }, number = true); WearMeter(f["shutter_count"]!!) }
            Field("Came with", f["accessories"]!!, { f["accessories"] = it }, placeholder = "Battery, charger, strap, body cap")
            Field("First look (internal)", f["note"]!!, { f["note"] = it }, lines = 3, placeholder = "Grip rubber slightly worn. Screen clean.")
            Gap(12)
            act[0] = ActLambda@{
                val e = mutableMapOf<String, String>()
                if (f["name"].isNullOrBlank()) e["name"] = "The model is required."
                if (f["category"].isNullOrBlank()) e["category"] = "Choose a category."
                if ((f["price"]?.toIntOrNull() ?: 0) < 1) e["price"] = "Enter a price."
                errs = e; if (e.isNotEmpty()) return@ActLambda
                busy = true
                scope.launch {
                    try {
                        val body = JSONObject(); f.forEach { (k, v) -> if (v.isNotBlank()) body.put(k, v) }
                        val r = app.api.post("/units", body) as JSONObject
                        app.toast("${unitRef(r.i("id"))} created"); app.replace("unit", r.i("id").toString())
                    } catch (x: ApiError) { app.toast(x.message ?: "") }
                    busy = false
                }
            }
        }
    }
}

@Composable
fun UnitScreen(id: Int) {
    val app = LocalApp.current
    val l = load(id) { app.api.obj("/units/$id") }
    val bar: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = l.data?.let { u -> { UnitActions(u) } }
    Screen(onRefresh = { l.reload() }, bottom = bar) { Loaded(l) { u -> UnitBody(u) } }
}

/** The unit's next step, fixed at the bottom: publish when it can be, otherwise what is missing. */
@Composable
private fun androidx.compose.foundation.layout.RowScope.UnitActions(u: JSONObject) {
    val app = LocalApp.current
    val id = u.i("id")
    val probs = u.a("problems").strs()
    when {
        u.s("stage") == "live" -> Btn("Take off the store", { app.run(ok = "Taken off the store") { app.api.post("/units/$id/publish", jo("on" to false)) } }, Modifier.weight(1f))
        u.i("stock") > 0 && probs.isEmpty() -> Btn("Publish at ${Fr.dh(u.l("price"))}", {
            app.ask = Ask("Put ${u.s("ref")} on the store?", "At ${Fr.dh(u.l("price"))}. It shows on the store right away.", "Publish") { app.api.post("/units/$id/publish", jo("on" to true)); app.toast("On the store"); null }
        }, Modifier.weight(1f), kind = Kind.Primary)
        u.i("stock") > 0 && (u.b("demo") || u.i("own_photos") < 3) -> Btn("Photos (${if (u.b("demo")) 0 else u.i("own_photos")}/3)", { app.go("product", id.toString()) }, Modifier.weight(1f), kind = Kind.Dark, trailing = { Icn(Ic.camera, null, C.paper, 18.dp) })
        else -> Column(Modifier.weight(1f)) { MonoT(if (u.i("stock") > 0) "TO DO" else "SOLD"); Small(if (u.i("stock") > 0) probs.joinToString(" · ") { Fr.problem(it) } else "No longer in stock.", maxLines = 2) }
    }
}

@Composable
private fun UnitBody(u: JSONObject) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    val id = u.i("id")
    val ins = u.o("insp")
    fun patch(body: JSONObject, msg: String = "Saved") = app.run(ok = msg) { app.api.patch("/units/$id", body.put("version", u.i("version"))) }
    val probs = u.a("problems").strs()
    Gap(8)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { Text(u.s("ref"), style = T.ref.copy(fontSize = 16.sp)); ChipT(Fr.STAGE[u.s("stage")] ?: u.s("stage"), stageTone(u.s("stage"))) }
    Lead("${u.s("brand")} ${u.s("name")}".trim())
    MonoT(listOfNotNull(Fr.GRADES[u.s("grade")]?.takeIf { u.s("grade").isNotBlank() }, Fr.dh(u.l("price"))).joinToString(" · "), C.carbon, 14, true)

    // Life of the unit
    val life = listOf("Taken in", "Inspected", "Graded and priced", "Unit photos", "On the store", "Sold", "Under warranty")
    val done = listOf(true, ins.b("complete"), u.s("grade").isNotBlank() && u.l("price") > 0, !u.b("demo") && u.i("own_photos") >= 3, u.s("stage") in setOf("live", "reserved", "sold"), u.s("stage") == "sold", u.s("warranty_until").isNotBlank())
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        life.forEachIndexed { i, s -> Box(Modifier.background(if (done[i]) C.carbon else C.white).border(1.dp, C.carbon).padding(horizontal = 8.dp, vertical = 6.dp)) { Text((if (done[i]) "✓ " else "") + s, style = T.small.copy(fontSize = 12.sp), color = if (done[i]) C.paper else C.carbon) } }
    }
    if (probs.isNotEmpty() && u.i("stock") > 0 && u.s("stage") != "live") Banner("Can't be published yet: " + probs.joinToString(" · ") { Fr.problem(it) } + ".", Tone.wa)
    Gap(8)
    Flow {
        if (u.s("slug").isNotBlank()) Btn(if (u.b("active")) "View on the store" else "Preview", { app.go("preview", "/p/${u.s("slug")}") }, small = true)
    }

    // Inspection
    val m = remember(u) { mutableStateMapOf<String, Pair<String, String>>().apply { readInsp(u.s("inspection"), this) } }
    var date by remember(u) { mutableStateOf(runCatching { JSONObject(u.s("inspection")).optString("date") }.getOrDefault("").ifBlank { Fr.isoDay(0) }) }
    var inspDirty by remember(u) { mutableStateOf(false) }
    InspectionEditor(u.s("category"), m, date, { date = it; inspDirty = true }) { inspDirty = true }
    Small("« Not tested » keeps the unit off the store and is never shown as checked.")
    Btn("Save inspection", {
        val list = Fr.CHECKS[u.s("category")].orEmpty()
        val bad = list.firstOrNull { (k, _) -> m[k]?.let { (it.first == "defect" || it.first == "nt") && it.second.isBlank() } == true }
        if (bad != null) { app.toast("${bad.second}: ${if (m[bad.first]!!.first == "defect") "describe the defect" else "say why it was not tested"}"); return@Btn }
        patch(JSONObject().put("inspection", inspJson(date, m)), "Inspection saved"); inspDirty = false
    }, kind = if (inspDirty) Kind.Primary else Kind.Secondary, full = true)

    // Photos
    Sec("Photos of this unit", "${if (u.b("demo")) 0 else u.i("own_photos")} of 3")
    val imgs = u.a("images").objs()
    if (imgs.isEmpty()) Small("No photos yet.")
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        imgs.forEach { im -> Column(Modifier.width(96.dp)) { Img(app.api.imageUrl(im.i("id"), "t"), Modifier.size(96.dp)); MonoT(if (im.s("credit").isNotBlank()) "Credited · not this unit" else if (u.b("demo")) "Demo drawing" else "Unit photo", size = 10) } }
    }
    Small("Photograph this exact item: front, back, top, mount or sensor, screen, what's included. Credited photos and drawings don't count.")
    Btn("Add or manage photos", { app.go("product", id.toString()) }, small = true)

    // Grade and price
    Sec("Grade and price")
    val g = remember(u) { mutableStateMapOf("grade" to u.s("grade"), "grade_reason" to u.s("grade_reason"), "price" to u.n("price")?.toString().orEmpty(), "new_price" to u.n("new_price")?.toString().orEmpty(), "cost" to u.n("cost")?.toString().orEmpty(), "shutter_count" to u.n("shutter_count")?.toString().orEmpty(), "notes" to u.s("notes")) }
    Select("Grade (shown to customers)", Fr.GRADES, g["grade"]!!, { g["grade"] = it })
    Field("Why this grade (internal)", g["grade_reason"]!!, { g["grade_reason"] = it })
    Field("Price (DH)", g["price"]!!, { g["price"] = it.filter(Char::isDigit) }, number = true)
    Field("New price (DH)", g["new_price"]!!, { g["new_price"] = it.filter(Char::isDigit) }, number = true)
    if (app.may("costs")) {
        Field("Cost (DH) · private", g["cost"]!!, { g["cost"] = it.filter(Char::isDigit) }, number = true)
        val c = g["cost"]!!.toLongOrNull(); val pr = g["price"]!!.toLongOrNull()
        KV("Margin · private", if (c != null && pr != null && pr > 0) "${Fr.dh(pr - c)} · ${(pr - c) * 100 / pr} %" else "—")
    }
    if (u.s("category") == "boitier") { Field("Shutter count", g["shutter_count"]!!, { g["shutter_count"] = it.filter(Char::isDigit) }, number = true); WearMeter(g["shutter_count"]!!) }
    Field("Notes on this unit (in French, shown to customers)", g["notes"]!!, { g["notes"] = it }, lines = 2)
    Btn("Save grade and price", { patch(JSONObject().apply { g.forEach { (k, v) -> if (k != "cost" || app.may("costs")) put(k, v) } }) }, full = true)

    // Intake record
    Sec("Intake record")
    val r = remember(u) { mutableStateMapOf("serial" to u.s("serial"), "source" to u.s("source"), "acquired_at" to u.s("acquired_at"), "accessories" to u.s("accessories")) }
    if (app.may("costs")) Field("Serial number · private", r["serial"]!!, { r["serial"] = it }, mono = true)
    Field("Source", r["source"]!!, { r["source"] = it })
    DateField("Received on", r["acquired_at"]!!, { r["acquired_at"] = it })
    Field("Came with", r["accessories"]!!, { r["accessories"] = it })
    if (u.has("buyin") && !u.isNull("buyin")) u.o("buyin").let { b -> Small("Buy-in ${b.s("ref")} · ${b.s("model")}" + if (b.l("asking_price") > 0) " · asked ${Fr.dh(b.l("asking_price"))}" else "") }
    Btn("Save intake", { patch(JSONObject().apply { r.forEach { (k, v) -> if (k != "serial" || app.may("costs")) put(k, v) } }) }, full = true)

    // Repair
    Sec("Repair")
    Small("A unit that needs repair leaves the store until it is fixed and re-inspected.")
    val inRepair = u.s("unit_status") == "repair"
    Btn(if (inRepair) "Repaired: back to inspection" else "Mark « needs repair »", { patch(JSONObject().put("repair", !inRepair), if (inRepair) "Back to inspection" else "Needs repair · off the store") }, kind = if (inRepair) Kind.Dark else Kind.Secondary, full = true)

    // Orders and warranty
    val orders = u.a("orders").objs()
    if (orders.isNotEmpty()) {
        Sec("Orders")
        orders.forEach { o -> ListRow({ app.open("orders", "order", o.i("id").toString()) }, minH = 52.dp) { Text(o.s("ref"), style = T.ref); Body("${o.s("customer_name")} · ${o.s("city")}", Modifier.weight(1f)); ChipT(Fr.status(o.s("status")), statusTone(o.s("status"))) } }
    }
    if (u.s("warranty_until").isNotBlank()) {
        val active = u.s("warranty_until") > Fr.isoDay(0)
        Sec("Warranty", right = { ChipT(if (active) "Active" else "Ended", if (active) Tone.ok else Tone.ne) })
        Body("Sold in ${u.s("sold_ref")}, delivered ${Fr.day(u.s("delivered_at"))}. Covered until ${Fr.dateLabel(u.s("warranty_until"))}.")
    }
    Gap(24)
}
