package ma.techmare.ops.data

import java.text.NumberFormat
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Labels and formats for the app, in English. Customer-facing text (WhatsApp messages, store pages) stays French. */
object Fr {
    /** The server already speaks English: its messages are shown as they are, with a few made clearer. */
    fun problem(p: String): String = p.replaceFirstChar { it.lowercase() }

    fun error(msg: String, code: Int = 400): String {
        Regex("An order can't go from « (.+) » to « (.+) »\\.").find(msg)?.let { return "An order can't go from « ${status(it.groupValues[1])} » to « ${status(it.groupValues[2])} »." }
        Regex("This order is already « (.+) »").find(msg)?.let { return "This order is already « ${status(it.groupValues[1])} » (someone changed it). Pull to refresh." }
        if (msg == "Not signed in") return "Signed out. Please sign in again."
        if (code == 403 && msg.isBlank()) return "Your role can't do this."
        return msg
    }

    // ---------- labels ----------
    val ST = linkedMapOf("nouvelle" to "New", "confirmée" to "Confirmed", "expédiée" to "Out for delivery", "livrée" to "Delivered", "échec" to "Delivery failed", "retournée" to "Returned", "annulée" to "Cancelled")
    fun status(s: String) = ST[s] ?: s
    /** Allowed status moves (same as ORDER_MOVES in src/db.js). The first one is the normal next step. */
    val MOVES = mapOf(
        "nouvelle" to listOf("confirmée" to "Mark confirmed", "annulée" to "Cancel…"),
        "confirmée" to listOf("expédiée" to "Hand to courier", "annulée" to "Cancel…", "nouvelle" to "Back to « New »"),
        "expédiée" to listOf("livrée" to "Mark delivered", "échec" to "Delivery failed…", "confirmée" to "Back to « Confirmed »"),
        "échec" to listOf("expédiée" to "Retry delivery", "retournée" to "Parcel came back…"),
        "livrée" to listOf("expédiée" to "Not delivered after all"),
        "annulée" to listOf("nouvelle" to "Reopen"),
        "retournée" to emptyList(),
    )
    val NEXT = mapOf("nouvelle" to ("confirmée" to "Confirm"), "confirmée" to ("expédiée" to "Hand to courier"), "expédiée" to ("livrée" to "Delivered"), "échec" to ("expédiée" to "Retry"))
    val PAY = linkedMapOf("attente" to "Cash pending", "coursier" to "With the courier", "reçu" to "Cash received")
    val CAT = linkedMapOf("boitier" to "Cameras", "objectif" to "Lenses", "audio" to "Audio", "eclairage" to "Lighting", "support" to "Tripods & gimbals", "accessoire" to "Accessories")
    val TYPES = mapOf(
        "boitier" to linkedMapOf("hybride" to "Mirrorless", "reflex" to "DSLR", "action" to "Action / vlog camera"),
        "objectif" to linkedMapOf("zoom" to "Zoom", "fixe" to "Prime"),
        "audio" to linkedMapOf("micro" to "Microphone"),
        "eclairage" to linkedMapOf("led" to "LED", "flash" to "Flash"),
        "support" to linkedMapOf("trepied" to "Tripod", "stabilisateur" to "Gimbal"),
        "accessoire" to linkedMapOf("batterie" to "Battery", "carte" to "Memory card", "sac" to "Bag", "filtre" to "Filter"),
    )
    val MOUNTS = linkedMapOf("sony-e" to "Sony E", "canon-rf" to "Canon RF", "canon-ef" to "Canon EF", "nikon-z" to "Nikon Z", "nikon-f" to "Nikon F", "fujifilm-x" to "Fujifilm X")
    val SENSORS = linkedMapOf("ff" to "Full frame", "apsc" to "APS-C")
    val GRADES = linkedMapOf("" to "— choose —", "comme-neuf" to "Like new", "excellent" to "Excellent", "bon" to "Good", "use" to "Well used")
    val STAGE = linkedMapOf("awaiting" to "Awaiting inspection", "inspecting" to "Under inspection", "repair" to "Needs repair", "photos" to "Ready for photos", "ready" to "Ready to publish", "live" to "On the store", "reserved" to "Reserved", "sold" to "Sold")
    val BUY = linkedMapOf("new" to "New", "contacted" to "Contacted", "bought" to "Bought", "declined" to "Declined")
    val REASONS = linkedMapOf("received" to "Received", "correction" to "Count correction", "damaged" to "Damaged or lost", "return" to "Back in stock")
    val LEDGER = mapOf("order" to "Order", "cancelled" to "Order cancelled", "returned" to "Parcel returned", "reopened" to "Order reopened", "edit" to "Changed in product form") + REASONS
    val KIND = linkedMapOf("unit" to "Unit photo", "product" to "Product photo", "credited" to "Credited (Commons)", "demo" to "Demo drawing", "orphan" to "Unused")
    val ROLE = linkedMapOf("owner" to "Owner", "admin" to "Admin", "inventory" to "Inventory", "orders" to "Orders", "content" to "Content", "staff" to "Staff (before roles)")
    val PERM = linkedMapOf(
        "orders" to "See orders and customers", "orders.edit" to "Change orders (status, payment, delivery, calls)",
        "products" to "Edit products and stock", "costs" to "See costs, serials and margins", "units" to "Take in, inspect and publish used units",
        "buyins" to "Handle buy-in requests", "reviews" to "Moderate reviews", "content" to "Edit homepage, notes and pages", "publish" to "Publish homepage, notes and pages",
        "commerce" to "Change commerce settings", "delete" to "Archive or delete products", "audit" to "See the activity log", "team" to "Manage the team",
    )
    val BULK = linkedMapOf("show" to "Put on the store", "hide" to "Hide from the store", "price_pct" to "Change price by %", "price_set" to "Set price", "old_price_clear" to "Remove struck-out price", "category" to "Move to category", "archive" to "Archive", "import" to "CSV import")
    val SECTIONS = mapOf("categories" to "Categories", "best" to "Selection / best sellers", "used" to "Verified used", "new" to "New arrivals", "promo" to "Promo banner", "brands" to "Brands", "trust" to "Buy without risk", "guides" to "Notes (buying guides)", "reviews" to "Customer reviews", "faq" to "FAQ (4 questions)")
    val SF_KEYS = mapOf("site_announce" to "announcement", "site_hero_title" to "hero title", "site_hero_text" to "hero text", "site_hero_product" to "hero photo", "site_featured" to "featured products", "site_sections" to "sections", "site_brands" to "brand order", "site_promo_on" to "promo banner", "site_promo_title" to "promo heading", "site_promo_text" to "promo text", "site_promo_cta" to "promo button", "site_promo_url" to "promo link", "site_promo_product" to "promo photo", "site_promo_from" to "promo start", "site_promo_to" to "promo end", "site_instagram" to "Instagram", "site_tiktok" to "TikTok", "site_new_note" to "new gear note", "site_founder_quote" to "founder quote", "site_founder_text" to "founder text", "site_founder_short" to "founder text (phones)", "site_about_title" to "About title", "site_about_intro" to "About intro", "site_about_offer" to "About offer")
    val ALERTS = mapOf("order" to "New order", "failed" to "Delivery failed", "soldout" to "A new product sells out", "buyin" to "Buy-in request", "review" to "New review", "restock" to "Customer asks for a restock", "backinstock" to "Back in stock with customers waiting")
    val AKIND = linkedMapOf("security" to "Sign-ins & security", "orders" to "Orders", "products" to "Products & stock", "units" to "Used units & buy-ins", "storefront" to "Storefront", "team" to "Team", "settings" to "Settings", "claude" to "Claude")
    val ACTIONS = mapOf(
        "login.ok" to "Signed in", "login.failed" to "Failed sign-in", "login.locked" to "Account locked", "login.bad2fa" to "Wrong 2FA code", "logout" to "Signed out",
        "setup.owner_created" to "Owner account created", "password.changed" to "Password changed", "2fa.enabled" to "2FA turned on", "2fa.disabled" to "2FA turned off",
        "session.revoked" to "Device signed out", "2fa.recovery_used" to "Recovery code used", "2fa.recovery_new" to "New recovery codes", "user.role" to "Role changed",
        "storefront.published" to "Homepage published", "storefront.discarded" to "Homepage draft discarded", "storefront.restored" to "Older homepage put in the draft",
        "note.created" to "Note created", "note.publish" to "Note published", "note.hide" to "Note hidden", "note.show" to "Note shown", "note.discard" to "Note draft discarded", "note.restore" to "Older note put in the draft", "note.order" to "Notes reordered", "note.saved" to "Note draft saved",
        "commerce.updated" to "Commerce rules changed", "bulk.applied" to "Bulk change", "bulk.undone" to "Bulk change undone", "export.csv" to "CSV exported", "alerts.updated" to "Telegram alerts changed",
        "order.payment" to "Payment updated", "order.event" to "Order note or call", "order.delivery" to "Delivery details", "stock.adjusted" to "Stock adjusted",
        "product.archived" to "Product archived", "product.restored" to "Product restored", "unit.intake" to "Unit taken in", "unit.updated" to "Unit updated", "unit.published" to "Unit published", "unit.unpublished" to "Unit taken off the store",
        "import.applied" to "CSV import", "media.deleted" to "Photo deleted", "media.moved" to "Photos moved to R2", "product.created" to "Product added", "product.updated" to "Product edited", "product.deleted" to "Product deleted",
        "order.status" to "Order status changed", "user.created" to "Team member added", "user.deleted" to "Team member removed", "user.reset" to "Password reset",
        "review.status" to "Review moderated", "demo.loaded" to "Demo products added", "settings.updated" to "Settings changed", "photo.imported" to "Photo imported", "buyin.status" to "Buy-in request updated",
        "demo.removed" to "Demo products removed", "app.connected" to "App connected", "app.revoked" to "App disconnected",
    )
    fun action(a: String) = ACTIONS[a] ?: if (a.startsWith("mcp.")) "Claude: " + a.removePrefix("mcp.").replace('_', ' ') else a

    /** Inspection checklists per category (src/inspection.js). Notes typed for each check are shown to customers, so they stay French. */
    val CHECKS = mapOf(
        "boitier" to listOf("sensor" to "Sensor", "shutter" to "Shutter", "screen" to "Screen and viewfinder", "buttons" to "Buttons, dials and ports", "autofocus" to "Autofocus", "battery" to "Battery and charging"),
        "objectif" to listOf("glass" to "Glass", "fungus" to "Fungus", "haze" to "Haze", "scratches" to "Scratches", "aperture" to "Aperture", "autofocus" to "Autofocus", "stabilization" to "Stabilisation"),
        "audio" to listOf("sound" to "Sound, no hiss or crackle", "connectors" to "Connectors", "power" to "Power", "controls" to "Controls"),
        "eclairage" to listOf("output" to "Turns on, full output", "color" to "Colour temperature", "fan" to "Fan", "controls" to "Controls and remote"),
        "support" to listOf("locks" to "Locks", "movement" to "Movement", "motors" to "Motors and calibration", "parts" to "Feet, plate and screws"),
        "accessoire" to listOf("works" to "Works", "body" to "Body and contacts"),
    )
    val RESULTS = linkedMapOf("ok" to "OK", "defect" to "Defect", "na" to "N/A", "nt" to "Not tested")

    // ---------- formats ----------
    private val nf = NumberFormat.getIntegerInstance(Locale.US)
    fun num(n: Number?) = if (n == null) "—" else nf.format(n).replace(' ', ' ').replace(' ', ' ')
    fun dh(n: Number?) = if (n == null) "—" else "${num(n)} DH"

    private val zone: ZoneId = ZoneId.systemDefault()
    private val sqlFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
    /** Server times are UTC « yyyy-MM-dd HH:mm:ss ». */
    fun parse(s: String?): LocalDateTime? = runCatching { LocalDateTime.parse(s!!.take(19), sqlFmt).atOffset(ZoneOffset.UTC).atZoneSameInstant(zone).toLocalDateTime() }.getOrNull()
    fun whenStr(s: String?): String {
        val t = parse(s) ?: return "—"
        val today = LocalDate.now(zone)
        val hm = "%02d:%02d".format(t.hour, t.minute)
        return when (t.toLocalDate()) {
            today -> "Today $hm"
            today.minusDays(1) -> "Yesterday $hm"
            else -> "${t.dayOfMonth} ${MONTHS[t.monthValue - 1]}${if (t.year != today.year) " " + t.year else ""} $hm"
        }
    }
    fun day(s: String?): String { val t = parse(s) ?: return "—"; return "${t.dayOfMonth} ${MONTHS[t.monthValue - 1]}" }
    fun dateLabel(iso: String?): String = runCatching { val d = LocalDate.parse(iso!!.take(10)); "${d.dayOfMonth} ${MONTHS[d.monthValue - 1]} ${d.year}" }.getOrDefault(iso ?: "—")
    fun minutesSince(s: String?): Long { val t = parse(s) ?: return 0; return Duration.between(t, LocalDateTime.now(zone)).toMinutes() }
    fun ago(s: String?): String { val m = minutesSince(s); return if (m < 60) "$m min" else if (m < 1440) "${m / 60} h ${"%02d".format(m % 60)} min" else "${m / 1440} d" }
    fun isoDay(daysAgo: Long = 0): String = LocalDate.now(zone).minusDays(daysAgo).toString()

    fun intl(phone: String): String { val d = phone.filter { it.isDigit() }.removePrefix("00"); return if (d.startsWith("0")) "212" + d.drop(1) else d }
    fun firstName(n: String) = n.trim().split(" ").firstOrNull().orEmpty()
}
