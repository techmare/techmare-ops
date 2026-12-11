package ma.techmare.ops.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.ime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import ma.techmare.ops.data.Api
import ma.techmare.ops.data.ApiError
import ma.techmare.ops.data.Fr
import ma.techmare.ops.data.Store
import org.json.JSONObject

data class Route(val s: String, val arg: String = "")
data class Snack(val text: String, val action: Pair<String, () -> Unit>? = null, val id: Long = System.nanoTime())
data class AskField(val key: String, val label: String, val initial: String = "", val password: Boolean = false, val number: Boolean = false, val placeholder: String = "", val lines: Int = 1)
data class Ask(val title: String, val text: String = "", val ok: String = "Confirm", val danger: Boolean = false, val fields: List<AskField> = emptyList(), val onOk: suspend (Map<String, String>) -> String?)
data class Action(val label: String, val danger: Boolean = false, val run: () -> Unit)
data class Sheet(val title: String, val actions: List<Action>)

/** Everything the screens share: the API, who is signed in, navigation with one back stack per tab, and feedback. */
class AppState(val ctx: Context, val api: Api, val store: Store, val scope: CoroutineScope) {
    var themeMode by mutableStateOf(ThemeMode.entries.firstOrNull { it.name == store.appearance } ?: ThemeMode.SYSTEM)
        private set
    var me by mutableStateOf<JSONObject?>(null)
    var tab by mutableStateOf("today")
    val stacks = mapOf(
        "today" to mutableStateListOf(Route("today")), "orders" to mutableStateListOf(Route("orders")),
        "stock" to mutableStateListOf(Route("stock")), "menu" to mutableStateListOf(Route("menu")),
    )
    var snack by mutableStateOf<Snack?>(null)
    var ask by mutableStateOf<Ask?>(null)
    var sheet by mutableStateOf<Sheet?>(null)
    var tick by mutableIntStateOf(0)
    var pendingCall by mutableStateOf<Int?>(null)
    var callFor by mutableStateOf<Int?>(null)
    var badges = mutableStateMapOf<String, Int>()
    /** Per-screen UI memory (filters, drafts) that survives going back and forth. */
    val mem = mutableStateMapOf<String, Any?>()
    var dirtyGuard: (() -> Boolean)? = null

    val perms: Set<String> get() = me?.optJSONArray("perms")?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet()
    fun may(p: String) = p in perms
    val role get() = me?.optString("role").orEmpty()

    val top: Route get() = stacks.getValue(tab).last()
    fun go(s: String, arg: String = "") {
        val st = stacks.getValue(tab)
        if (st.last() == Route(s, arg)) return
        st.add(Route(s, arg)); snack = null
    }
    fun replace(s: String, arg: String = "") { val st = stacks.getValue(tab); st.removeAt(st.lastIndex); st.add(Route(s, arg)) }
    fun tabTo(t: String) { if (tab == t) { val st = stacks.getValue(t); while (st.size > 1) st.removeAt(st.lastIndex) }; tab = t; snack = null }
    fun open(t: String, s: String? = null, arg: String = "") {
        tab = t; val st = stacks.getValue(t); while (st.size > 1) st.removeAt(st.lastIndex)
        if (s != null && s != st[0].s) st.add(Route(s, arg))
        snack = null
    }
    /** Android back: sheets first, then the tab's stack, then Aujourd'hui. Returns false to leave the app. */
    fun back(): Boolean {
        if (ask != null) { ask = null; return true }
        if (sheet != null) { sheet = null; return true }
        dirtyGuard?.let { g -> if (g()) return true }
        val st = stacks.getValue(tab)
        if (st.size > 1) { st.removeAt(st.lastIndex); snack = null; return true }
        if (tab != "today") { tab = "today"; return true }
        return false
    }
    fun changeTheme(mode: ThemeMode) {
        store.appearance = mode.name
        themeMode = mode
    }

    fun refresh() { tick++ }
    fun toast(t: String, action: Pair<String, () -> Unit>? = null) { snack = Snack(t, action) }

    /** Run a server call: errors become a snackbar, success optionally refreshes and says something. */
    fun run(ok: String? = null, refresh: Boolean = true, onError: ((ApiError) -> Unit)? = null, block: suspend () -> Unit) {
        scope.launch {
            try { block(); if (refresh) tick++; if (ok != null) toast(ok) }
            catch (e: ApiError) { if (onError != null) onError(e) else toast(e.message ?: "Error") }
            catch (e: Exception) { toast(e.message ?: "Error") }
        }
    }

    fun dial(phone: String, orderId: Int? = null) {
        pendingCall = orderId
        ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + phone.filter { it.isDigit() || it == '+' })).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    fun whatsapp(phone: String, text: String) {
        val uri = Uri.parse("https://wa.me/${Fr.intl(phone)}?text=" + Uri.encode(text))
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure { toast("WhatsApp isn't installed.") }
    }
    fun browse(url: String) = runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

val LocalApp = staticCompositionLocalOf<AppState> { error("no app") }

/** Loading a screen's data: shows a skeleton, an error with « Réessayer », or the content; reloads on app.refresh(). */
class Load<T>(val data: T?, val error: String?, val loading: Boolean, val reload: () -> Unit)

@Composable
fun <T> load(vararg keys: Any?, block: suspend () -> T): Load<T> {
    val app = LocalApp.current
    var data by remember(*keys) { mutableStateOf<T?>(null) }
    var error by remember(*keys) { mutableStateOf<String?>(null) }
    var loading by remember(*keys) { mutableStateOf(true) }
    var v by remember(*keys) { mutableIntStateOf(0) }
    LaunchedEffect(*keys, v, app.tick) {
        loading = true
        try { data = block(); error = null } catch (e: ApiError) { error = e.message } catch (e: Exception) { error = e.message ?: "Error" }
        loading = false
    }
    return Load(data, error, loading && data == null) { v++ }
}

/** Standard body of a screen that loads data. */
@Composable
fun <T> Loaded(l: Load<T>, content: @Composable (T) -> Unit) {
    when {
        l.data != null -> content(l.data)
        l.error != null -> Column(Modifier.padding(16.dp)) {
            Banner(l.error, Tone.ba) { Spacer(Modifier.height(8.dp)); Btn("Try again", l.reload, small = true) }
        }
        else -> Column(Modifier.padding(horizontal = 16.dp)) { Skeleton() }
    }
}

/** A scrolling screen with the standard margins, and pull to refresh. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Screen(refreshing: Boolean = false, onRefresh: (() -> Unit)? = null, bottom: (@Composable androidx.compose.foundation.layout.RowScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val body = @Composable {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = if (bottom != null) 24.dp else 40.dp)) {
            Column(Modifier.widthIn(max = 760.dp), content = content)
        }
    }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) {
            if (onRefresh != null) PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) { body() } else body()
        }
        if (bottom != null) ActionBar(bottom)
    }
}

// ---------- screens and permissions ----------
val TITLES = mapOf(
    "today" to "Today", "menu" to "Menu", "stock" to "Stock", "notifs" to "Notifications", "orders" to "Orders", "order" to "Order",
    "reviews" to "Reviews", "products" to "Products", "product" to "Product", "archived" to "Archived products", "bulk" to "Bulk change", "import" to "Import a CSV",
    "commons" to "Free photos", "units" to "Used units", "unit" to "Unit", "intake" to "Take in a unit", "inventory" to "Inventory", "buyins" to "Buy-ins",
    "media" to "Media", "homepage" to "Homepage", "pages" to "Pages", "notes" to "Notes", "note" to "Note", "preview" to "Preview", "reports" to "Reports",
    "audit" to "Activity log", "settings" to "Commerce settings", "team" to "Team & roles", "security" to "My security",
)
val CRUMBS = mapOf(
    "orders" to "Sell", "order" to "Sell / Orders", "reviews" to "Sell", "products" to "Stock", "product" to "Stock / Products", "archived" to "Stock / Products",
    "bulk" to "Stock / Products", "import" to "Stock / Products", "commons" to "Stock / Products", "units" to "Stock", "unit" to "Stock / Used units", "intake" to "Stock / Used units",
    "inventory" to "Stock", "buyins" to "Stock", "media" to "Stock", "homepage" to "Storefront", "pages" to "Storefront", "notes" to "Storefront", "note" to "Storefront / Notes", "preview" to "Storefront",
    "reports" to "Insight", "audit" to "Insight", "settings" to "Settings", "team" to "Settings", "security" to "Settings", "today" to "Overview", "stock" to "Overview", "notifs" to "Overview", "menu" to "TECHMARE Operations",
)
val NEED = mapOf(
    "orders" to listOf("orders"), "order" to listOf("orders"), "reviews" to listOf("reviews"), "products" to listOf("products"), "product" to listOf("products"),
    "archived" to listOf("delete"), "bulk" to listOf("products"), "import" to listOf("products"), "commons" to listOf("products"), "units" to listOf("units"), "unit" to listOf("units"),
    "intake" to listOf("units"), "inventory" to listOf("products"), "buyins" to listOf("buyins"), "media" to listOf("products"), "homepage" to listOf("content"), "pages" to listOf("content"),
    "notes" to listOf("content"), "note" to listOf("content"), "preview" to listOf("content", "units", "products"), "reports" to listOf("orders"), "audit" to listOf("audit"), "settings" to listOf("commerce"),
    "team" to listOf("team"), "stock" to listOf("products", "units", "buyins"), "today" to listOf(), "menu" to listOf(), "notifs" to listOf(), "security" to listOf(),
)
fun AppState.allowed(s: String) = NEED[s].isNullOrEmpty() || NEED.getValue(s).any { may(it) }

@Composable
fun Router(r: Route) {
    val app = LocalApp.current
    if (!app.allowed(r.s)) { Denied(r.s); return }
    when (r.s) {
        "today" -> TodayScreen()
        "menu" -> MenuScreen()
        "stock" -> StockHub()
        "notifs" -> NotifsScreen()
        "orders" -> OrdersScreen()
        "order" -> OrderScreen(r.arg.toInt())
        "reviews" -> ReviewsScreen()
        "products" -> ProductsScreen()
        "product" -> ProductScreen(r.arg)
        "archived" -> ArchivedScreen()
        "bulk" -> BulkScreen()
        "import" -> ImportScreen()
        "commons" -> CommonsScreen(r.arg.toInt())
        "units" -> UnitsScreen()
        "unit" -> UnitScreen(r.arg.toInt())
        "intake" -> IntakeScreen(r.arg)
        "inventory" -> InventoryScreen(r.arg)
        "buyins" -> BuyinsScreen()
        "media" -> MediaScreen()
        "homepage" -> HomepageScreen()
        "pages" -> PagesScreen()
        "notes" -> NotesScreen()
        "note" -> NoteScreen(r.arg)
        "preview" -> PreviewScreen(r.arg)
        "reports" -> ReportsScreen()
        "audit" -> AuditScreen(r.arg)
        "settings" -> SettingsScreen()
        "team" -> TeamScreen()
        "security" -> SecurityScreen()
        else -> Screen { Empty("Unknown screen: ${r.s}") }
    }
}

@Composable
fun Denied(s: String) {
    val app = LocalApp.current
    Screen {
        Spacer(Modifier.height(24.dp))
        Icn(Ic.lock, null, C.red, 44.dp)
        Lead("Access denied")
        Body("${TITLES[s] ?: s} needs the « ${NEED[s].orEmpty().joinToString(" ou ") { Fr.PERM[it] ?: it }} » permission.")
        Spacer(Modifier.height(6.dp))
        Small("Your role: ${Fr.ROLE[app.role] ?: app.role}. The server refuses these actions too; the screen only hides them. Ask the owner to change your role in Team & roles.")
        Spacer(Modifier.height(16.dp))
        Btn("Back to Today", { app.open("today") }, kind = Kind.Primary)
    }
}

// ---------- the shell ----------
@Composable
fun Shell() {
    val app = LocalApp.current
    BackHandler(enabled = true) { if (!app.back()) (app.ctx as? android.app.Activity)?.moveTaskToBack(true) }
    Box(Modifier.fillMaxSize().background(C.paper)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            TopBar()
            Box(Modifier.weight(1f).fillMaxWidth().imePadding()) {
                val r = app.top
                androidx.compose.runtime.key(app.tab, app.stacks.getValue(app.tab).size, r) { Router(r) }
            }
            // The keyboard takes the space of the tab bar while typing.
            if (!androidx.compose.foundation.layout.WindowInsets.isImeVisibleCompat()) BottomBar()
        }
        SnackHost(Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 80.dp))
        AskSheet(); ActionSheet(); CallSheet()
    }
}

@Composable
fun TopBar() {
    val app = LocalApp.current
    val r = app.top
    val canBack = app.stacks.getValue(app.tab).size > 1
    Column {
        Row(Modifier.fillMaxWidth().height(60.dp).padding(start = 4.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (canBack) Box(Modifier.size(48.dp).clickable(role = Role.Button) { app.back() }.semantics { contentDescription = "Back" }, contentAlignment = Alignment.Center) { Icn(Ic.back, null) }
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text((CRUMBS[r.s] ?: "").uppercase(), style = T.mono.copy(fontSize = 11.sp, letterSpacing = 0.5.sp), maxLines = 1)
                Text(TITLES[r.s] ?: r.s, style = T.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val unread = app.badges["notifs"] ?: 0
            Box(Modifier.size(48.dp).clickable(role = Role.Button) { app.go("notifs") }.semantics { contentDescription = "Notifications" + if (unread > 0) ", $unread unread" else "" }, contentAlignment = Alignment.Center) {
                Icn(Ic.bell, null)
                if (unread > 0) Badge(unread, Modifier.align(Alignment.TopEnd).offset((-4).dp, 6.dp))
            }
            val name = app.me?.optString("name").orEmpty().ifBlank { app.store.email }
            val init = name.split(" ", ".", "@").filter { it.isNotBlank() }.let { w -> (w.firstOrNull()?.take(1).orEmpty() + (if (w.size > 1) w[1].take(1) else "")).uppercase() }
            Box(Modifier.size(44.dp).clip(CircleShape).background(C.carbon).clickable(role = Role.Button) { app.open("menu", "security") }.semantics { contentDescription = "Profile: $name, ${Fr.ROLE[app.role]}" }, contentAlignment = Alignment.Center) {
                Text(init, style = T.mono.copy(fontSize = 13.sp), color = C.paper)
            }
        }
        Box(Modifier.fillMaxWidth().height(2.dp).background(C.carbon))
    }
}

@Composable
fun Badge(n: Int, modifier: Modifier = Modifier) {
    Box(modifier.heightIn(min = 18.dp).widthIn(min = 18.dp).clip(CircleShape).background(C.rust).padding(horizontal = 5.dp), contentAlignment = Alignment.Center) {
        Text(n.toString(), style = T.mono.copy(fontSize = 11.sp, lineHeight = 14.sp), color = C.onRust)
    }
}

@Composable
fun BottomBar() {
    val app = LocalApp.current
    Column {
        Box(Modifier.fillMaxWidth().height(2.dp).background(C.carbon))
        Row(Modifier.fillMaxWidth().height(68.dp)) {
            listOf(Triple("today", "Today", Ic.today), Triple("orders", "Orders", Ic.orders), Triple("stock", "Stock", Ic.stock), Triple("menu", "Menu", Ic.menu)).forEach { (k, l, ic) ->
                val on = app.tab == k
                val locked = !app.allowed(k)
                val n = if (locked) 0 else app.badges[k] ?: 0
                Box(
                    Modifier.weight(1f).fillMaxSize().clickable(role = Role.Tab) { app.tabTo(k) }
                        .semantics { selected = on; contentDescription = l + (if (locked) " (not allowed for your role)" else "") + (if (n > 0) ", $n to do" else "") },
                    contentAlignment = Alignment.Center,
                ) {
                    if (on) Box(Modifier.align(Alignment.TopCenter).fillMaxWidth(0.6f).height(3.dp).background(C.rust))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box { Icn(ic, null, if (on) C.carbon else C.annot); if (n > 0) Badge(n, Modifier.offset(16.dp, (-6).dp)); if (locked) Box(Modifier.offset(16.dp, (-6).dp).size(18.dp).clip(CircleShape).background(C.mist), contentAlignment = Alignment.Center) { Icn(Ic.lock, null, size = 11.dp) } }
                        Text(l, style = T.body.copy(fontSize = 12.sp, fontWeight = if (on) androidx.compose.ui.text.font.FontWeight(700) else androidx.compose.ui.text.font.FontWeight.Normal), color = if (on) C.carbon else C.annot)
                    }
                }
            }
        }
    }
}

@Composable
fun SnackHost(modifier: Modifier) {
    val app = LocalApp.current
    val s = app.snack ?: return
    LaunchedEffect(s.id) { delay(if (s.action != null) 6000 else 4200); if (app.snack?.id == s.id) app.snack = null }
    Row(
        modifier.padding(horizontal = 12.dp).widthIn(max = 560.dp).fillMaxWidth().heightIn(min = 52.dp).background(C.carbon)
            .padding(start = 16.dp, end = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(s.text, Modifier.weight(1f).padding(vertical = 10.dp), style = T.body.copy(fontSize = 14.sp), color = C.paper)
        s.action?.let { (l, run) -> Box(Modifier.heightIn(min = 44.dp).clickable(role = Role.Button) { app.snack = null; run() }.padding(horizontal = 8.dp), contentAlignment = Alignment.Center) { Text(l, style = T.bold, color = C.inverseAccent) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OpsSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), shape = ZeroShape, containerColor = C.paper, dragHandle = null) {
        Box(Modifier.fillMaxWidth().height(3.dp).background(C.carbon))
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp).padding(bottom = 12.dp).imePadding(), content = content)
    }
}

@Composable
fun AskSheet() {
    val app = LocalApp.current
    val a = app.ask ?: return
    val vals = remember(a) { mutableStateMapOf<String, String>().apply { a.fields.forEach { put(it.key, it.initial) } } }
    var err by remember(a) { mutableStateOf<String?>(null) }
    var busy by remember(a) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    OpsSheet({ if (!busy) app.ask = null }) {
        Text(a.title, style = T.title.copy(fontSize = 20.sp))
        if (a.text.isNotBlank()) { Spacer(Modifier.height(6.dp)); Small(a.text) }
        a.fields.forEach { f -> Field(f.label, vals[f.key].orEmpty(), { vals[f.key] = it; err = null }, password = f.password, number = f.number, placeholder = f.placeholder, lines = f.lines) }
        err?.let { Err(it) }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Cancel", { app.ask = null }, enabled = !busy)
            Btn(a.ok, {
                busy = true
                scope.launch {
                    val e = try { a.onOk(vals.toMap()) } catch (x: ApiError) { x.message } catch (x: Exception) { x.message ?: "Error" }
                    busy = false
                    if (e != null) err = e else { if (app.ask == a) app.ask = null; app.refresh() }
                }
            }, Modifier.weight(1f), kind = if (a.danger) Kind.Danger else Kind.Primary, busy = busy)
        }
    }
}

@Composable
fun ActionSheet() {
    val app = LocalApp.current
    val s = app.sheet ?: return
    OpsSheet({ app.sheet = null }) {
        Text(s.title, style = T.title.copy(fontSize = 20.sp))
        Spacer(Modifier.height(8.dp))
        s.actions.forEach { a ->
            Box(Modifier.fillMaxWidth().padding(vertical = 3.dp).heightIn(min = 52.dp).background(C.surface).border(1.dp, if (a.danger) C.red else C.carbon)
                .clickable(role = Role.Button) { app.sheet = null; a.run() }.padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
                Text(a.label, style = T.body, color = if (a.danger) C.red else C.carbon)
            }
        }
        Spacer(Modifier.height(8.dp)); Btn("Close", { app.sheet = null }, full = true)
    }
}

/** Inline helper to remember a text state in the app's per-screen memory. */
@Composable
fun rememberMem(key: String, init: String = ""): MutableState<String> {
    val app = LocalApp.current
    return remember(key) {
        object : MutableState<String> {
            override var value: String
                get() = (app.mem[key] as? String) ?: init
                set(v) { app.mem[key] = v }
            override fun component1() = value
            override fun component2(): (String) -> Unit = { value = it }
        }
    }
}

fun share(ctx: Context, file: java.io.File, mime: String = "text/csv") {
    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", file)
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Partager ${file.name}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
fun Hr() = Box(Modifier.fillMaxWidth().height(1.dp).background(C.rule))
@Composable
fun Gap(h: Int = 8) = Spacer(Modifier.height(h.dp))
@Composable
fun WGap(w: Int = 8) = Spacer(Modifier.width(w.dp))
val Transparent = Color.Transparent

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun androidx.compose.foundation.layout.WindowInsets.Companion.isImeVisibleCompat(): Boolean =
    androidx.compose.foundation.layout.WindowInsets.ime.getBottom(androidx.compose.ui.platform.LocalDensity.current) > 0
