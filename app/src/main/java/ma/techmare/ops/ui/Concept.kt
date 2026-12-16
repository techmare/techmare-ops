package ma.techmare.ops.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ma.techmare.ops.data.Fr
import ma.techmare.ops.data.a
import ma.techmare.ops.data.i
import ma.techmare.ops.data.l
import ma.techmare.ops.data.objs
import ma.techmare.ops.data.s
import org.json.JSONObject

// Pieces from the « TECHMARE Ops » concept (Dec 2026): big-number tiles, new-order cards with their two
// decisions, the order's progress track and the shutter wear meter. Same tokens as the rest of the app (Theme.kt).

/** A big-number tile. The dark one is the number that needs you first. */
@Composable
fun BigTile(label: String, value: String, modifier: Modifier = Modifier, dark: Boolean = false, small: Boolean = false, onClick: (() -> Unit)? = null) {
    val fg = if (dark) C.paper else C.carbon
    Column(
        modifier.heightIn(min = 84.dp).background(if (dark) C.carbon else C.white)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(12.dp).semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label.uppercase(), style = T.mono.copy(fontSize = 11.sp, letterSpacing = 0.5.sp), color = if (dark) C.invMuted else C.annot, maxLines = 1)
        Text(value, style = if (small) T.num.copy(fontSize = 17.sp, lineHeight = 21.sp) else T.big.copy(fontSize = 30.sp, lineHeight = 34.sp), color = fg, maxLines = 1)
    }
}

/** A new order waiting for its phone call: who, what, where, how much, then Cancel or Confirm (with Undo). */
@Composable
fun NewOrderCard(o: JSONObject) {
    val app = LocalApp.current
    val id = o.i("id")
    val items = o.a("items").objs()
    val late = Fr.minutesSince(o.s("created_at")) > 120
    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).background(C.white).border(1.dp, C.carbon)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("${o.s("ref")} · NEW ORDER", Modifier.weight(1f), style = T.monoCaps.copy(fontSize = 11.sp))
            MonoT(Fr.ago(o.s("created_at")).uppercase(), if (late) C.red else C.annot, 11)
        }
        Box(Modifier.fillMaxWidth().height(0.5.dp).background(C.rule))
        Column(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { app.go("order", id.toString()) }.padding(12.dp)
                .semantics(mergeDescendants = true) { contentDescription = "Open order ${o.s("ref")}" },
        ) {
            Body(items.joinToString(", ") { (if (it.i("qty") > 1) "${it.i("qty")}× " else "") + it.s("name") }, style = T.bold.copy(fontSize = 16.sp), maxLines = 2)
            Small("${o.s("customer_name")} · ${o.s("city")} · ${Fr.dh(o.l("total"))} on delivery")
        }
        Row(Modifier.fillMaxWidth().height(48.dp)) {
            val edge = Modifier.fillMaxHeight().border(0.5.dp, C.carbon)
            Box(edge.width(56.dp).clickable(role = Role.Button) { app.dial(o.s("phone"), id) }.semantics { contentDescription = "Call ${o.s("customer_name")}" }, contentAlignment = Alignment.Center) { Icn(Ic.phone, null, size = 18.dp) }
            if (app.may("orders.edit")) {
                Box(edge.weight(1f).clickable(role = Role.Button) { app.move(o, "annulée") }, contentAlignment = Alignment.Center) {
                    Text("Cancel", style = T.bold, color = C.red)
                }
                Box(edge.weight(1f).background(C.carbon).clickable(role = Role.Button) { app.move(o, "confirmée") }, contentAlignment = Alignment.Center) {
                    Text("Confirm", style = T.bold, color = C.paper)
                }
            } else Box(edge.weight(1f).clickable(role = Role.Button) { app.go("order", id.toString()) }, contentAlignment = Alignment.Center) { Text("Open →", style = T.bold) }
        }
    }
}

/** Where an order is: New → Confirmed → Out for delivery → Delivered. A failed delivery shows red at « out for
 *  delivery »; a cancelled or returned order shows grey with its status. */
@Composable
fun StepTrack(status: String) {
    val steps = listOf("nouvelle" to "New", "confirmée" to "Confirmed", "expédiée" to "Shipped", "livrée" to "Delivered")
    val at = when (status) { "échec" -> 2; else -> steps.indexOfFirst { it.first == status } }
    val off = at < 0
    val frac by animateFloatAsState(if (off) 1f else at / 3f, tween(400), label = "track")
    val color by animateColorAsState(when { off -> C.grey; status == "échec" -> C.red; status == "livrée" -> C.green; else -> C.carbon }, label = "trackColor")
    Column(Modifier.fillMaxWidth().padding(top = 12.dp).semantics(mergeDescendants = true) { contentDescription = "Order step: ${Fr.status(status)}" }) {
        Box(Modifier.fillMaxWidth().height(6.dp).background(C.mist)) { Box(Modifier.fillMaxWidth(frac.coerceAtLeast(0.02f)).fillMaxHeight().background(color)) }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            if (off) MonoT(Fr.status(status).uppercase(), C.annot, 11)
            else steps.forEachIndexed { k, (key, lab) ->
                val label = if (k == 2 && status == "échec") "FAILED" else lab.uppercase()
                Text(
                    label, Modifier.weight(1f),
                    style = T.mono.copy(fontSize = 11.sp, fontWeight = if (k == at) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal),
                    color = when { k == at && status == "échec" -> C.red; k <= at -> C.carbon; else -> C.annot },
                    textAlign = when (k) { 0 -> TextAlign.Start; 3 -> TextAlign.End; else -> TextAlign.Center },
                    maxLines = 1,
                )
            }
        }
    }
}

/** Shutter wear, the same four levels as the store (views.js shutterWear). */
fun wearOf(n: Long): Triple<String, Int, Color> = when {
    n < 10_000 -> Triple("Very low wear", 1, C.green)
    n < 50_000 -> Triple("Low wear", 2, C.green)
    n < 100_000 -> Triple("Medium wear", 3, C.amber)
    else -> Triple("High wear", 4, C.red)
}

/** Live meter under a shutter count field. Shown on the product page and the condition report. */
@Composable
fun WearMeter(raw: String) {
    val n = raw.toLongOrNull() ?: return
    val (label, level, color) = wearOf(n)
    val frac by animateFloatAsState(floatArrayOf(0.12f, 0.34f, 0.6f, 0.88f)[level - 1], tween(300), label = "wear")
    val tint by animateColorAsState(color, label = "wearColor")
    Column(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp).semantics(mergeDescendants = true) { contentDescription = "${Fr.num(n)} shutter actuations, ${label.lowercase()}" }) {
        Row(Modifier.fillMaxWidth()) {
            MonoT("${Fr.num(n)} ACTUATIONS", C.carbon, 11, modifier = Modifier.weight(1f))
            MonoT(label.uppercase(), tint, 11, true)
        }
        Box(Modifier.fillMaxWidth().padding(top = 6.dp).height(10.dp).background(C.mist)) { Box(Modifier.fillMaxWidth(frac).fillMaxHeight().background(tint)) }
        Small("Shown on the product page and in the condition report.", Modifier.padding(top = 4.dp))
    }
}
