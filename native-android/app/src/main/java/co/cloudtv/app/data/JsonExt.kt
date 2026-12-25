package co.cloudtv.app.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

val AppJson: Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
    isLenient = true
    encodeDefaults = true
}

fun JsonElement?.asObj(): JsonObject? = this as? JsonObject

fun JsonElement?.asArr(): JsonArray? = this as? JsonArray

/** Xtream panels are inconsistent: numbers, strings, booleans and null all appear for the same field. */
fun JsonElement?.text(): String = when (this) {
    null -> ""
    JsonNull -> ""
    is JsonPrimitive -> content
    else -> this.toString()
}

fun JsonElement?.textOrNull(): String? {
    val value = text()
    return value.takeIf { it.isNotEmpty() && it != "null" }
}

fun JsonObject.str(key: String): String = this[key].text()

fun JsonObject.strOrNull(key: String): String? = this[key].textOrNull()

fun JsonObject.strAny(vararg keys: String): String {
    for (key in keys) {
        val value = this[key].textOrNull()
        if (value != null) return value
    }
    return ""
}

fun JsonObject.int(key: String, default: Int = 0): Int {
    val raw = this[key].text().trim()
    if (raw.isEmpty()) return default
    return raw.toDoubleOrNull()?.toInt() ?: raw.toIntOrNull() ?: default
}

fun JsonObject.intOrNull(key: String): Int? {
    val raw = this[key].text().trim()
    if (raw.isEmpty()) return null
    return raw.toDoubleOrNull()?.toInt() ?: raw.toIntOrNull()
}

fun JsonObject.long(key: String, default: Long = 0L): Long {
    val raw = this[key].text().trim()
    if (raw.isEmpty()) return default
    return raw.toDoubleOrNull()?.toLong() ?: raw.toLongOrNull() ?: default
}

fun JsonObject.bool(key: String, default: Boolean = false): Boolean {
    val raw = this[key].text().trim().lowercase()
    if (raw.isEmpty() || raw == "null") return default
    return raw == "true" || raw == "1" || raw == "yes"
}

fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

fun JsonObject.arr(key: String): JsonArray? = this[key] as? JsonArray

fun JsonObject.objects(key: String): List<JsonObject> = arr(key)?.mapNotNull { it as? JsonObject } ?: emptyList()
