package ma.techmare.ops.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ma.techmare.ops.R

/** TECHMARE « La planche contact » tokens (public/store.css §1). */
object C {
    val paper = Color(0xFFF2F0E9)
    val white = Color(0xFFFFFFFF)
    val mist = Color(0xFFE2E3DF)
    val carbon = Color(0xFF202326)
    val annot = Color(0xFF5E6569)
    val grey = Color(0xFF92999D)
    val rust = Color(0xFFA84B29)
    val signal = Color(0xFFD96B42)
    val orangeLight = Color(0xFFE8875F)
    val green = Color(0xFF2E6A4A)
    val red = Color(0xFFA3261B)
    val amber = Color(0xFF80520A)
    val wa = Color(0xFF0E6B3B)
    val okBg = Color(0xFFE1EAE3)
    val redBg = Color(0xFFF4E1DD)
    val amberBg = Color(0xFFF6EBD6)
    val rule = Color(0x29202326)
    val paneB = Color(0xFFF6F5F0)
    val invMuted = Color(0xFFB4BABD)   // secondary text on carbon
}

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun archivo(w: Int) = Font(R.font.archivo_var, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val Sans = FontFamily(archivo(400), archivo(500), archivo(600), archivo(650), archivo(700))
val Mono = FontFamily(Font(R.font.plexmono_regular, FontWeight.Normal), Font(R.font.plexmono_semibold, FontWeight.SemiBold))
val Serif = FontFamily(Font(R.font.instrumentserif_regular, FontWeight.Normal))

object T {
    val body = TextStyle(fontFamily = Sans, fontSize = 15.sp, lineHeight = 21.sp, color = C.carbon)
    val small = TextStyle(fontFamily = Sans, fontSize = 13.sp, lineHeight = 18.sp, color = C.annot)
    val label = TextStyle(fontFamily = Sans, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight(650), color = C.carbon)
    val bold = body.copy(fontWeight = FontWeight(650))
    val title = TextStyle(fontFamily = Sans, fontSize = 19.sp, lineHeight = 23.sp, fontWeight = FontWeight(650), color = C.carbon)
    val h3 = TextStyle(fontFamily = Sans, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight(650), color = C.carbon)
    val lead = TextStyle(fontFamily = Serif, fontSize = 30.sp, lineHeight = 32.sp, color = C.carbon)
    val mono = TextStyle(fontFamily = Mono, fontSize = 12.sp, lineHeight = 16.sp, color = C.annot)
    val monoCaps = TextStyle(fontFamily = Mono, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.7.sp, color = C.carbon)
    val ref = TextStyle(fontFamily = Mono, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, color = C.carbon)
    val num = TextStyle(fontFamily = Mono, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, color = C.carbon)
    val big = TextStyle(fontFamily = Mono, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, color = C.carbon)
}

@Composable
fun OpsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = C.rust, onPrimary = C.white, secondary = C.carbon, onSecondary = C.paper,
            background = C.paper, onBackground = C.carbon, surface = C.paper, onSurface = C.carbon,
            surfaceVariant = C.white, onSurfaceVariant = C.annot, outline = C.annot, error = C.red,
            surfaceContainer = C.paper, surfaceContainerHigh = C.paper, surfaceContainerLow = C.paper, surfaceContainerHighest = C.white, surfaceContainerLowest = C.white,
        ),
        content = content,
    )
}
