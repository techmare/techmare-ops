package ma.techmare.ops

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import ma.techmare.ops.data.Api
import ma.techmare.ops.data.Store
import ma.techmare.ops.ui.AppState
import ma.techmare.ops.ui.LocalApp
import ma.techmare.ops.ui.OpsTheme
import ma.techmare.ops.ui.Root

class MainActivity : ComponentActivity() {
    private var app: AppState? = null
    private val askNotif = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = Store(applicationContext)
        val api = Api(store)
        setContent {
            val scope = rememberCoroutineScope()
            val state = remember { AppState(this, api, store, scope).also { app = it; openFrom(it, intent) } }
            val dark = state.themeMode.useDarkColors()
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            CompositionLocalProvider(LocalApp provides state) { OpsTheme(dark) { Root() } }
        }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        app?.let { openFrom(it, intent) }
    }

    /** Coming back from the dialer: ask how the call went. */
    override fun onResume() {
        super.onResume()
        app?.let { a -> a.pendingCall?.let { a.callFor = it; a.pendingCall = null }; a.badges["notifs"] = a.store.unreadNotifs() }
    }

    /** A tap on a notification opens its order or list. */
    private fun openFrom(a: AppState, intent: android.content.Intent?) {
        val t = intent?.getStringExtra("target") ?: return
        intent.removeExtra("target")
        when {
            t.startsWith("order:") -> a.open("orders", "order", t.removePrefix("order:"))
            t.startsWith("orders:") -> { a.mem["oFilter"] = t.removePrefix("orders:"); a.open("orders") }
            t == "buyins" -> a.open("menu", "buyins")
            t == "reviews" -> a.open("menu", "reviews")
        }
    }
}
