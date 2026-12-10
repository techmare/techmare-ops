package ma.techmare.ops.data

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** An error from the store, with a French message for the screen. */
class ApiError(val status: Int, message: String) : Exception(message) {
    val offline get() = status == 0
}

/**
 * The store's backoffice API (techmare-shop, src/index.js).
 * Sign-in: POST /api/app/login → token. Everything else: /api/admin/... with "Authorization: Bearer <token>".
 * The server checks the role on every call; the app only hides what a role can't use.
 */
class Api(private val store: Store) {
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()

    /** Called when the token is refused (signed out on another device, revoked in My security). */
    var onSignedOut: (() -> Unit)? = null

    val base get() = store.baseUrl.trimEnd('/')
    fun imageUrl(id: Any?, size: String = "t") = "$base/img/$id/$size"
    fun authHeader() = "Bearer ${store.token ?: ""}"

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun get(path: String): Any = call("GET", path, null)
    suspend fun post(path: String, body: JSONObject = JSONObject()): Any = call("POST", path, body)
    suspend fun put(path: String, body: JSONObject): Any = call("PUT", path, body)
    suspend fun patch(path: String, body: JSONObject): Any = call("PATCH", path, body)
    suspend fun delete(path: String): Any = call("DELETE", path, null)

    suspend fun obj(path: String) = get(path) as JSONObject
    suspend fun arr(path: String) = get(path) as JSONArray

    private suspend fun call(method: String, path: String, body: JSONObject?): Any = withContext(Dispatchers.IO) {
        val b = Request.Builder().url("$base/api/admin$path")
            .header("Authorization", authHeader())
            .header("Accept", "application/json")
        val rb = body?.toString()?.toRequestBody(jsonType)
        when (method) {
            "GET" -> b.get()
            "DELETE" -> b.delete()
            else -> b.method(method, rb ?: "{}".toRequestBody(jsonType))
        }
        val res = try { http.newCall(b.build()).execute() } catch (e: IOException) {
            throw ApiError(0, "Pas de réseau. Vérifiez la connexion et réessayez.")
        }
        res.use {
            val text = it.body?.string().orEmpty()
            val parsed = runCatching { JSONTokener(text).nextValue() }.getOrNull()
            if (!it.isSuccessful) {
                if (it.code == 401) onSignedOut?.invoke()
                val msg = (parsed as? JSONObject)?.optString("error").orEmpty().ifBlank { "Erreur ${it.code}" }
                throw ApiError(it.code, Fr.error(msg, it.code))
            }
            parsed ?: JSONObject()
        }
    }

    /** CSV exports: saved to the app's cache so they can be shared (never written anywhere else). */
    suspend fun download(path: String, dir: File): File = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("$base/api/admin$path").header("Authorization", authHeader()).build()
        val res = try { http.newCall(req).execute() } catch (e: IOException) { throw ApiError(0, "Pas de réseau.") }
        res.use {
            if (!it.isSuccessful) {
                val msg = runCatching { JSONObject(it.body!!.string()).optString("error") }.getOrNull().orEmpty()
                throw ApiError(it.code, Fr.error(msg.ifBlank { "Export impossible" }, it.code))
            }
            val name = Regex("filename=\"([^\"]+)\"").find(it.header("content-disposition").orEmpty())?.groupValues?.get(1) ?: "export.csv"
            dir.mkdirs()
            val f = File(dir, name)
            f.outputStream().use { out -> it.body!!.byteStream().copyTo(out) }
            f
        }
    }

    // ---------- sign-in (/api/app) ----------
    data class Login(val token: String? = null, val challenge: String? = null, val error: String? = null)

    suspend fun login(server: String, email: String, password: String, code: String? = null, challenge: String? = null): Login = withContext(Dispatchers.IO) {
        val body = JSONObject().put("email", email).put("password", password)
        if (code != null) body.put("code", code)
        if (challenge != null) body.put("challenge", challenge)
        val req = Request.Builder().url("${server.trimEnd('/')}/api/app/login")
            .header("X-Techmare-App", "1")
            .header("X-App-Device", "${Build.MANUFACTURER} ${Build.MODEL}".trim())
            .post(body.toString().toRequestBody(jsonType)).build()
        val res = try { http.newCall(req).execute() } catch (e: IOException) {
            return@withContext Login(error = "Impossible de joindre la boutique. Vérifiez la connexion et l’adresse.")
        }
        res.use {
            val d = runCatching { JSONObject(it.body!!.string()) }.getOrElse { JSONObject() }
            val err = d.optString("error").takeIf { s -> s.isNotBlank() && s != "null" }
            Login(
                token = d.optString("token").takeIf { s -> s.isNotBlank() },
                challenge = d.optString("challenge").takeIf { s -> s.isNotBlank() && s != "null" },
                error = err?.let { e -> Fr.error(e, it.code) } ?: if (!it.isSuccessful && d.optString("token").isBlank()) "Erreur ${it.code}" else null,
            )
        }
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url("$base/api/app/logout").header("X-Techmare-App", "1")
                .header("Authorization", authHeader()).post("{}".toRequestBody(jsonType)).build()
            http.newCall(req).execute().close()
        }
    }
}
