package io.github.xororz.localdream.data.catalog.parse

import org.json.JSONObject

internal fun JSONObject.optStringOrNull(key: String): String? = if (has(key) && !isNull(key)) {
    optString(key).trim().takeIf { it.isNotEmpty() }
} else {
    null
}

// Allows intentional empty string (e.g. negativePrompt = "" for DiT models).
internal fun JSONObject.optStringOrNullRaw(key: String): String? = if (has(key) && !isNull(key)) {
    optString(key)
} else {
    null
}

internal fun JSONObject.optFloatOrNull(key: String): Float? {
    if (!has(key) || isNull(key)) return null
    val value = optDouble(key)
    return if (value.isNaN()) null else value.toFloat()
}
