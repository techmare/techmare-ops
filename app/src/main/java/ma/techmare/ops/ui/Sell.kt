package ma.techmare.ops.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import ma.techmare.ops.data.Fr
import ma.techmare.ops.data.b
import ma.techmare.ops.data.i
import ma.techmare.ops.data.jo
import ma.techmare.ops.data.l
import ma.techmare.ops.data.n
import ma.techmare.ops.data.objs
import ma.techmare.ops.data.s

/** A photo from the store. Admin-only photos (review photos) are fetched with the app's token. */
@Composable
fun Img(url: String, modifier: Modifier = Modifier, desc: String? = null, auth: Boolean = false, crop: Boolean = true) {
    val app = LocalApp.current
    val req = ImageRequest.Builder(LocalContext.current).data(url).crossfade(true).apply { if (auth) addHeader("Authorization", app.api.authHeader()) }.build()
    AsyncImage(req, desc, modifier.background(C.mist), contentScale = if (crop) ContentScale.Crop else ContentScale.Fit)
}
@Composable
fun Thumb(id: Any?, size: Dp = 56.dp) {
    val app = LocalApp.current
    if (id == null || id.toString().isBlank() || id.toString() == "0") androidx.compose.foundation.layout.Box(Modifier.size(size).background(C.mist))
    else Img(app.api.imageUrl(id, "t"), Modifier.size(size))
}

@Composable
fun ReviewsScreen() {
    val app = LocalApp.current
    var f by rememberMem("rvF", "pending")
    val l = load(f) { app.api.arr("/reviews?status=$f").objs() }
    Screen(onRefresh = { l.reload() }) {
        Gap(8)
        Seg(listOf(Triple("pending", "To moderate", null), Triple("approved", "Published", null), Triple("hidden", "Hidden", null)), f, { f = it })
        Small("Only customers with a delivered order can leave a review (private link). Publish honest reviews, including negative ones: hide only abuse, spam or personal data.")
        Loaded(l) { list ->
            if (list.isEmpty()) Empty(if (f == "pending") "No reviews to moderate." else "Nothing here.")
            list.forEach { r ->
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("★".repeat(r.i("rating")) + "☆".repeat(5 - r.i("rating")), style = T.num, color = C.rust, modifier = Modifier.weight(1f))
                        MonoT(Fr.whenStr(r.s("created_at")))
                    }
                    if (r.s("text").isNotBlank()) Body("« ${r.s("text")} »") else Small("(no comment)")
                    if (r.b("has_photo")) { Gap(6); Img("${app.api.base}/api/admin/reviews/${r.i("id")}/photo", Modifier.fillMaxWidth().aspectRatio(4f / 3f), "Customer photo", auth = true, crop = false) }
                    MonoT("${r.s("name")} · ${r.s("city")} · ${r.s("ref")} · ${r.s("product_name")}")
                    Gap(6)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (r.s("status") != "approved") Btn("Publish", { app.run(ok = "Review published") { app.api.patch("/reviews/${r.i("id")}", jo("status" to "approved")) } }, small = true, kind = Kind.Primary)
                        if (r.s("status") != "hidden") Btn("Hide", { app.run(ok = "Review hidden") { app.api.patch("/reviews/${r.i("id")}", jo("status" to "hidden")) } }, small = true, kind = Kind.Danger)
                    }
                }
                Hr()
            }
        }
    }
}

@Composable
fun BuyinsScreen() {
    val app = LocalApp.current
    var f by rememberMem("buyF", "new")
    val l = load(f) { app.api.arr("/sell" + if (f.isNotBlank()) "?status=$f" else "").objs() }
    Screen(onRefresh = { l.reload() }) {
        Gap(8)
        Small("People who want to sell you their gear (« Vendez votre matériel » page). Ask for photos on WhatsApp, then make an offer.")
        Seg(listOf(Triple("", "All", null)) + Fr.BUY.map { (k, v) -> Triple(k, v, null) }, f, { f = it })
        Loaded(l) { list ->
            if (list.isEmpty()) Empty("No requests.")
            list.forEach { r ->
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                    Row { Text(r.s("model"), style = T.h3, modifier = Modifier.weight(1f)); ChipT(Fr.BUY[r.s("status")] ?: r.s("status"), if (r.s("status") == "new") Tone.ac else Tone.ne) }
                    Small(listOfNotNull(Fr.CAT[r.s("category")] ?: r.s("category"), r.s("condition").ifBlank { null }, r.n("shutter_count")?.let { "${Fr.num(it)} shutter count" }).joinToString(" · "))
                    if (r.l("asking_price") > 0) Body("Asks ${Fr.dh(r.l("asking_price"))}", style = T.bold)
                    if (r.s("accessories").isNotBlank()) Small("Includes: ${r.s("accessories")}")
                    if (r.s("note").isNotBlank()) Small("Note: ${r.s("note")}")
                    MonoT("${r.s("name")} · ${r.s("city")} · ${r.s("ref")} · ${Fr.whenStr(r.s("created_at"))}")
                    Gap(6)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Btn("Call", { app.dial(r.s("phone")) }, small = true, kind = Kind.Dark)
                        Btn("WhatsApp", { app.whatsapp(r.s("phone"), "Bonjour ${Fr.firstName(r.s("name"))}, merci pour votre demande ${r.s("ref")} (${r.s("model")}). Pouvez-vous nous envoyer quelques photos ?") }, small = true, kind = Kind.Whats)
                        Btn("Status…", {
                            app.sheet = Sheet("Request ${r.s("ref")}", Fr.BUY.map { (k, v) -> Action((if (k == r.s("status")) "✓ " else "") + v) { app.run(ok = "Request: $v") { app.api.patch("/sell/${r.i("id")}", jo("status" to k)) } } } +
                                if (app.may("units") && r.s("status") == "bought") listOf(Action("Take in this unit →") { app.open("stock", "intake", "buyin:${r.i("id")}") }) else emptyList())
                        }, small = true)
                    }
                }
                Hr()
            }
        }
    }
}

@Composable
fun StarsInline(n: Int) = Text("★".repeat(n), style = T.body.copy(fontSize = 13.sp), color = C.rust)

fun Modifier.tap(onClick: () -> Unit) = this.clickable(onClick = onClick)
