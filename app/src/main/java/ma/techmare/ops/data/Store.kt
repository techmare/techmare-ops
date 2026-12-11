package ma.techmare.ops.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject

/** What the app keeps on the phone. The token is encrypted with a key from the Android Keystore. */
class Store(ctx: Context) {
    private val plain: SharedPreferences = ctx.getSharedPreferences("ops", Context.MODE_PRIVATE)
    private val secret: SharedPreferences = runCatching {
        EncryptedSharedPreferences.create(
            ctx, "ops_secret",
            MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }.getOrElse { ctx.getSharedPreferences("ops_secret_fallback", Context.MODE_PRIVATE) }

    var baseUrl: String
        get() = plain.getString("base", DEFAULT_BASE) ?: DEFAULT_BASE
        set(v) = plain.edit().putString("base", v.trim().trimEnd('/')).apply()
    var token: String?
        get() = secret.getString("token", null)
        set(v) = secret.edit().apply { if (v == null) remove("token") else putString("token", v) }.apply()
    var appearance: String
        get() = plain.getString("appearance", "").orEmpty()
        set(v) = plain.edit().putString("appearance", v).apply()
    var email: String
        get() = plain.getString("email", "") ?: ""
        set(v) = plain.edit().putString("email", v).apply()

    /** Background check: highest order id already announced, and the alerts history shown in Notifications. */
    var lastOrderId: Int
        get() = plain.getInt("last_order", -1)
        set(v) = plain.edit().putInt("last_order", v).apply()
    var lastFailed: Int
        get() = plain.getInt("last_failed", -1)
        set(v) = plain.edit().putInt("last_failed", v).apply()
    var lastBuyins: Int
        get() = plain.getInt("last_buyins", -1)
        set(v) = plain.edit().putInt("last_buyins", v).apply()
    var lastReviews: Int
        get() = plain.getInt("last_reviews", -1)
        set(v) = plain.edit().putInt("last_reviews", v).apply()
    var checkMinutes: Int
        get() = plain.getInt("check_minutes", 15)
        set(v) = plain.edit().putInt("check_minutes", v).apply()
    var checksOn: Boolean
        get() = plain.getBoolean("checks_on", true)
        set(v) = plain.edit().putBoolean("checks_on", v).apply()

    fun notifs(): JSONArray = runCatching { JSONArray(plain.getString("notifs", "[]")) }.getOrElse { JSONArray() }
    fun addNotif(kind: String, title: String, body: String, target: String) {
        val a = notifs()
        val out = JSONArray().put(JSONObject().put("kind", kind).put("title", title).put("body", body).put("target", target).put("at", System.currentTimeMillis()).put("read", false))
        for (i in 0 until minOf(a.length(), 49)) out.put(a.get(i))
        plain.edit().putString("notifs", out.toString()).apply()
    }
    fun markNotifsRead() {
        val a = notifs(); for (i in 0 until a.length()) a.getJSONObject(i).put("read", true)
        plain.edit().putString("notifs", a.toString()).apply()
    }
    fun unreadNotifs(): Int { val a = notifs(); return (0 until a.length()).count { !a.getJSONObject(it).optBoolean("read") } }

    fun signOut() { token = null; plain.edit().remove("notifs").remove("last_order").remove("last_failed").remove("last_buyins").remove("last_reviews").apply() }

    companion object { const val DEFAULT_BASE = "https://techmare-shop.ychkar.workers.dev" }
}
