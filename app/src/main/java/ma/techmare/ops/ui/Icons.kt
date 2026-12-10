package ma.techmare.ops.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Line icons drawn from the prototype's SVG paths (24 × 24, 1.8 stroke). */
object Ic {
    private fun make(name: String, vararg paths: String, w: Float = 1.8f): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        paths.forEach { b.addPath(PathParser().parsePathString(it).toNodes(), fill = null, stroke = SolidColor(Color.Black), strokeLineWidth = w, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round) }
        return b.build()
    }
    val today = make("today", "M12 8a4 4 0 1 0 0 8a4 4 0 1 0 0-8z", "M12 2v3M12 19v3M2 12h3M19 12h3M4.9 4.9l2.1 2.1M17 17l2.1 2.1M4.9 19.1L7 17M17 7l2.1-2.1")
    val orders = make("orders", "M3 7l9-4 9 4v10l-9 4-9-4z", "M3 7l9 4 9-4M12 11v10")
    val stock = make("stock", "M3 7h18v13H3z", "M8 7l1.5-3h5L16 7", "M12 10a3.5 3.5 0 1 0 0 7a3.5 3.5 0 1 0 0-7z")
    val menu = make("menu", "M4 6h16M4 12h16M4 18h10", "M18 15.5a2.5 2.5 0 1 0 0 5a2.5 2.5 0 1 0 0-5z")
    val back = make("back", "M15 5l-7 7 7 7", w = 2f)
    val bell = make("bell", "M6 16V11a6 6 0 0 1 12 0v5l2 2H4z", "M10 20a2 2 0 0 0 4 0")
    val phone = make("phone", "M5 3h4l2 5-2.5 1.5a11 11 0 0 0 6 6L16 13l5 2v4a2 2 0 0 1-2 2A16 16 0 0 1 3 5a2 2 0 0 1 2-2")
    val refresh = make("refresh", "M20 12a8 8 0 1 1-2.3-5.7M20 4v5h-5", w = 2f)
    val lock = make("lock", "M5 11h14v10H5z", "M8 11V8a4 4 0 0 1 8 0v3", w = 2.2f)
    val close = make("close", "M6 6l12 12M18 6L6 18", w = 2f)
    val more = make("more", "M5 12h.01M12 12h.01M19 12h.01", w = 3f)
    val camera = make("camera", "M3 7h18v13H3z", "M8 7l1.5-3h5L16 7", "M12 10a3.5 3.5 0 1 0 0 7a3.5 3.5 0 1 0 0-7z")
    val search = make("search", "M11 4a7 7 0 1 0 0 14a7 7 0 1 0 0-14z", "M20 20l-4-4")
    val share = make("share", "M12 3v12M7 8l5-5 5 5M5 15v5h14v-5")
    val chevron = make("chev", "M9 6l6 6-6 6", w = 2f)
    val up = make("up", "M6 15l6-6 6 6", w = 2f)
    val down = make("down", "M6 9l6 6 6-6", w = 2f)
    val offline = make("off", "M2 8a15 15 0 0 1 20 0M5 12a10 10 0 0 1 14 0M8.5 15.5a5 5 0 0 1 7 0M3 3l18 18", w = 2f)
}

@Composable
fun Icn(v: ImageVector, desc: String?, tint: Color = C.carbon, size: Dp = 24.dp, modifier: Modifier = Modifier) =
    Icon(v, desc, modifier.size(size), tint = tint)
