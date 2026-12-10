package ma.techmare.ops.data

import org.json.JSONArray
import org.json.JSONObject

/** Small, forgiving readers for the store's JSON (null, missing and "null" all read as empty). */
fun JSONObject.s(k: String): String = if (isNull(k)) "" else optString(k, "").let { if (it == "null") "" else it }
fun JSONObject.i(k: String, def: Int = 0): Int = if (isNull(k)) def else optInt(k, def)
fun JSONObject.l(k: String): Long = if (isNull(k)) 0 else optLong(k, 0)
fun JSONObject.d(k: String): Double? = if (isNull(k) || !has(k)) null else optDouble(k).takeIf { !it.isNaN() }
fun JSONObject.n(k: String): Int? = if (isNull(k) || !has(k)) null else optInt(k)
fun JSONObject.b(k: String): Boolean = when (val v = opt(k)) { is Boolean -> v; is Number -> v.toInt() != 0; is String -> v == "1" || v == "true"; else -> false }
fun JSONObject.o(k: String): JSONObject = optJSONObject(k) ?: JSONObject()
fun JSONObject.a(k: String): JSONArray = optJSONArray(k) ?: JSONArray()
fun JSONArray.objs(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }
fun JSONArray.strs(): List<String> = (0 until length()).map { optString(it) }
fun JSONArray.ints(): List<Int> = (0 until length()).map { optInt(it) }
fun JSONObject.keyList(): List<String> = keys().asSequence().toList()
fun jo(vararg pairs: Pair<String, Any?>): JSONObject = JSONObject().apply { pairs.forEach { (k, v) -> put(k, v ?: JSONObject.NULL) } }

fun Any.asObj() = this as JSONObject
fun Any.asArr() = this as JSONArray

/** "TM-U0008" for a used unit's id. */
fun unitRef(id: Int) = "TM-U" + id.toString().padStart(4, '0')
fun JSONObject.label() = listOf(s("brand"), s("name")).filter { it.isNotBlank() }.joinToString(" ")
