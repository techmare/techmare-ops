package ma.techmare.ops

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import ma.techmare.ops.data.Api
import ma.techmare.ops.data.Store
import ma.techmare.ops.ui.AppState
import ma.techmare.ops.ui.LocalApp
import ma.techmare.ops.ui.OpsTheme
import ma.techmare.ops.ui.Root
import ma.techmare.ops.ui.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders every screen against a local copy of the store (wrangler dev) and saves PNGs.
 * Only runs with -Dops.shots=<server>|<token file>|<out dir>; skipped in CI.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h880dp-xhdpi")
class ScreensShot {
    @get:Rule val rule = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test fun screens() {
        val cfg = System.getProperty("ops.shots").orEmpty()
        assumeTrue(cfg.isNotBlank())
        val (server, tokFile, outDir) = cfg.split("|")
        val out = File(outDir).apply { mkdirs() }
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val signedOut = System.getProperty("ops.signedout") == "1"
        val mode = if (System.getProperty("ops.theme") == "dark") ThemeMode.DARK else ThemeMode.LIGHT
        val store = Store(ctx).apply {
            baseUrl = server
            token = if (signedOut) null else File(tokFile).readText().trim()
            checksOn = false
            appearance = mode.name
        }
        lateinit var app: AppState
        rule.setContent {
            val scope = rememberCoroutineScope()
            app = androidx.compose.runtime.remember { AppState(ctx, Api(store), store, scope) }
            CompositionLocalProvider(LocalApp provides app) { OpsTheme(app.themeMode.useDarkColors()) { Root() } }
        }
        fun settle() {
            rule.waitForIdle()
            rule.waitUntil(20_000) { Thread.sleep(150); rule.onAllNodesWithText("Loading…").fetchSemanticsNodes().isEmpty() && (signedOut || app.me != null) }
            Thread.sleep(400); rule.waitForIdle()
        }
        fun shot(name: String) {
            settle()
            val v = rule.activity.window.decorView
            val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
            rule.runOnIdle { v.draw(android.graphics.Canvas(bmp)) }
            File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        if (signedOut) { shot("00-signin"); return }
        val plan = (System.getProperty("ops.plan") ?: File(outDir, "plan.txt").takeIf { it.exists() }?.readText()).orEmpty()
        plan.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("#") }.forEach { line ->
            // name tab screen arg   (tab: today|orders|stock|menu)
            val p = line.split(" ")
            val name = p[0]; val tab = p[1]; val screen = p.getOrNull(2); val arg = p.getOrNull(3).orEmpty()
            rule.runOnIdle {
                app.ask = null; app.sheet = null; app.callFor = null
                if (screen == "call") { app.open(tab, "order", arg); app.callFor = arg.toInt() }
                else app.open(tab, screen?.takeIf { it != "-" }, arg)
            }
            shot(name)
        }

        rule.runOnIdle { app.open("menu") }
        val selected = rule.onNodeWithContentDescription("Appearance : ${mode.label}")
        selected.performScrollTo().assertIsDisplayed()
        shot("23-appearance")
        selected.performClick()
        val other = if (mode == ThemeMode.DARK) ThemeMode.LIGHT else ThemeMode.DARK
        rule.onNodeWithText(other.label).performClick()
        rule.onNodeWithContentDescription("Appearance : ${other.label}").assertIsDisplayed()
        rule.runOnIdle { assertEquals(other.name, Store(ctx).appearance) }
    }
}
