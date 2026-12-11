package ma.techmare.ops.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ma.techmare.ops.R

enum class ThemeMode(val label: String) {
    SYSTEM("Follow device"),
    LIGHT("Light"),
    DARK("Dark");

    @Composable
    fun useDarkColors() = when (this) {
        SYSTEM -> isSystemInDarkTheme()
        LIGHT -> false
        DARK -> true
    }
}

/** TECHMARE “La planche contact” colors, adapted for light and dark surfaces. */
internal class OpsColors(
    val paper: Color,
    val surface: Color,
    val mist: Color,
    val carbon: Color,
    val annot: Color,
    val grey: Color,
    val rust: Color,
    val onRust: Color,
    val signal: Color,
    val inverseAccent: Color,
    val green: Color,
    val red: Color,
    val amber: Color,
    val warningText: Color,
    val wa: Color,
    val onStatus: Color,
    val okBg: Color,
    val redBg: Color,
    val amberBg: Color,
    val rule: Color,
)

private val lightColors = OpsColors(
    paper = Color(0xFFF2F0E9),
    surface = Color(0xFFFFFFFF),
    mist = Color(0xFFE2E3DF),
    carbon = Color(0xFF202326),
    annot = Color(0xFF5E6569),
    grey = Color(0xFF62696D),
    rust = Color(0xFFA84B29),
    onRust = Color.White,
    signal = Color(0xFFD96B42),
    inverseAccent = Color(0xFFE8875F),
    green = Color(0xFF2E6A4A),
    red = Color(0xFFA3261B),
    amber = Color(0xFF80520A),
    warningText = Color(0xFF6E4606),
    wa = Color(0xFF0E6B3B),
    onStatus = Color.White,
    okBg = Color(0xFFE1EAE3),
    redBg = Color(0xFFF4E1DD),
    amberBg = Color(0xFFF6EBD6),
    rule = Color(0x29202326),
)

private val darkColors = OpsColors(
    paper = Color(0xFF17191B),
    surface = Color(0xFF212427),
    mist = Color(0xFF2D3033),
    carbon = Color(0xFFF1EEE7),
    annot = Color(0xFFB9B8B3),
    grey = Color(0xFFA7A8A5),
    rust = Color(0xFFF89B75),
    onRust = Color(0xFF2D140A),
    signal = Color(0xFFF89B75),
    inverseAccent = Color(0xFF8E3A20),
    green = Color(0xFF93D5A7),
    red = Color(0xFFFFA398),
    amber = Color(0xFFF1C478),
    warningText = Color(0xFFF1C478),
    wa = Color(0xFF93D5A7),
    onStatus = Color(0xFF17191B),
    okBg = Color(0xFF24382D),
    redBg = Color(0xFF422B29),
    amberBg = Color(0xFF3D3123),
    rule = Color(0x38F1EEE7),
)

private val LocalOpsColors = staticCompositionLocalOf { lightColors }
internal val C: OpsColors
    @Composable get() = LocalOpsColors.current

@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
private fun archivo(w: Int) = Font(R.font.archivo_var, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val Sans = FontFamily(archivo(400), archivo(500), archivo(600), archivo(650), archivo(700))
val Mono = FontFamily(Font(R.font.plexmono_regular, FontWeight.Normal), Font(R.font.plexmono_semibold, FontWeight.SemiBold))
val Serif = FontFamily(Font(R.font.instrumentserif_regular, FontWeight.Normal))

internal class OpsType(colors: OpsColors) {
    val body = TextStyle(fontFamily = Sans, fontSize = 15.sp, lineHeight = 21.sp, color = colors.carbon)
    val small = TextStyle(fontFamily = Sans, fontSize = 13.sp, lineHeight = 18.sp, color = colors.annot)
    val label = TextStyle(fontFamily = Sans, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight(650), color = colors.carbon)
    val bold = body.copy(fontWeight = FontWeight(650))
    val title = TextStyle(fontFamily = Sans, fontSize = 19.sp, lineHeight = 23.sp, fontWeight = FontWeight(650), color = colors.carbon)
    val h3 = TextStyle(fontFamily = Sans, fontSize = 17.sp, lineHeight = 22.sp, fontWeight = FontWeight(650), color = colors.carbon)
    val lead = TextStyle(fontFamily = Serif, fontSize = 30.sp, lineHeight = 32.sp, color = colors.carbon)
    val mono = TextStyle(fontFamily = Mono, fontSize = 12.sp, lineHeight = 16.sp, color = colors.annot)
    val monoCaps = TextStyle(fontFamily = Mono, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.7.sp, color = colors.carbon)
    val ref = TextStyle(fontFamily = Mono, fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, color = colors.carbon)
    val num = TextStyle(fontFamily = Mono, fontSize = 15.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold, color = colors.carbon)
    val big = TextStyle(fontFamily = Mono, fontSize = 22.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, color = colors.carbon)
}

private val lightType = OpsType(lightColors)
private val darkType = OpsType(darkColors)
private val LocalOpsType = staticCompositionLocalOf { lightType }
internal val T: OpsType
    @Composable get() = LocalOpsType.current

@Composable
fun OpsTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (dark) darkColors else lightColors
    val scheme = (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = colors.rust,
        onPrimary = colors.onRust,
        primaryContainer = colors.rust,
        onPrimaryContainer = colors.onRust,
        secondary = colors.carbon,
        onSecondary = colors.paper,
        secondaryContainer = colors.mist,
        onSecondaryContainer = colors.carbon,
        tertiary = colors.green,
        onTertiary = colors.onStatus,
        tertiaryContainer = colors.okBg,
        onTertiaryContainer = colors.green,
        background = colors.paper,
        onBackground = colors.carbon,
        surface = colors.paper,
        onSurface = colors.carbon,
        surfaceVariant = colors.surface,
        onSurfaceVariant = colors.annot,
        surfaceTint = colors.rust,
        outline = colors.annot,
        outlineVariant = colors.rule,
        error = colors.red,
        onError = colors.onStatus,
        errorContainer = colors.redBg,
        onErrorContainer = colors.red,
        inverseSurface = colors.carbon,
        inverseOnSurface = colors.paper,
        inversePrimary = colors.inverseAccent,
        surfaceBright = colors.surface,
        surfaceDim = colors.paper,
        surfaceContainerLowest = colors.paper,
        surfaceContainerLow = colors.paper,
        surfaceContainer = colors.surface,
        surfaceContainerHigh = colors.surface,
        surfaceContainerHighest = colors.mist,
    )
    CompositionLocalProvider(LocalOpsColors provides colors, LocalOpsType provides if (dark) darkType else lightType) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
