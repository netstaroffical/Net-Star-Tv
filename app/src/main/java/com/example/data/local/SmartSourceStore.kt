package com.example.data.local

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class SmartWebSource(
    val id: String,
    val name: String,
    val url: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

class SmartSourceStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSources(): List<SmartWebSource> {
        val raw = prefs.getString(KEY_SOURCES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    val name = obj.optString("name").trim()
                    val url = normalizeUrl(obj.optString("url")) ?: continue
                    if (id.isNotEmpty()) {
                        add(
                            SmartWebSource(
                                id = id,
                                name = name.ifBlank { extractHostLabel(url) },
                                url = url,
                                addedAtMs = obj.optLong("addedAtMs", 0L)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    fun addSource(rawName: String, rawUrl: String): Result<SmartWebSource> {
        val normalized = normalizeUrl(rawUrl)
            ?: return Result.failure(IllegalArgumentException("Enter a valid http:// or https:// website URL"))
        val cleanName = rawName.trim().ifBlank { extractHostLabel(normalized) }.take(48)
        val current = loadSources().toMutableList()
        val existingIdx = current.indexOfFirst { it.url.equals(normalized, ignoreCase = true) }
        val entry = SmartWebSource(
            id = if (existingIdx >= 0) current[existingIdx].id else "ws_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            url = normalized,
            addedAtMs = System.currentTimeMillis()
        )
        if (existingIdx >= 0) {
            current[existingIdx] = entry
        } else {
            current.add(0, entry)
        }
        saveSources(current)
        return Result.success(entry)
    }

    fun getActiveSourceUrl(): String? {
        val saved = normalizeUrl(prefs.getString(KEY_ACTIVE_URL, null))
        return saved ?: loadSources().firstOrNull()?.url
    }

    fun setActiveSourceUrl(rawUrl: String): Result<String> {
        val normalized = normalizeUrl(rawUrl)
            ?: return Result.failure(IllegalArgumentException("Enter a valid http:// or https:// domain URL"))
        prefs.edit().putString(KEY_ACTIVE_URL, normalized).apply()
        return Result.success(normalized)
    }

    fun removeSource(id: String): List<SmartWebSource> {
        val existing = loadSources()
        val removed = existing.firstOrNull { it.id == id }
        val updated = existing.filterNot { it.id == id }
        saveSources(updated)
        if (removed != null && removed.url.equals(prefs.getString(KEY_ACTIVE_URL, null), ignoreCase = true)) {
            prefs.edit().putString(KEY_ACTIVE_URL, updated.firstOrNull()?.url).apply()
        }
        return updated
    }

    private fun saveSources(list: List<SmartWebSource>) {
        val arr = JSONArray()
        list.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("name", item.name)
                    put("url", item.url)
                    put("addedAtMs", item.addedAtMs)
                }
            )
        }
        prefs.edit().putString(KEY_SOURCES, arr.toString()).apply()
    }

    companion object {
        const val PREFS_NAME = "netstar_smart_sources"
        private const val KEY_SOURCES = "saved_sources_json"
        private const val KEY_ACTIVE_URL = "active_source_url"

        fun normalizeUrl(raw: String?): String? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.isEmpty() || trimmed.length > 2048) return null
            val candidate = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
                trimmed
            } else {
                "https://$trimmed"
            }
            val parsed = runCatching { Uri.parse(candidate) }.getOrNull() ?: return null
            val scheme = parsed.scheme?.lowercase() ?: return null
            val host = parsed.host?.lowercase() ?: return null
            if (scheme != "http" && scheme != "https") return null
            if (!host.contains('.')) return null
            return parsed.toString()
        }

        fun extractHostLabel(url: String): String {
            val host = runCatching { Uri.parse(url).host.orEmpty() }.getOrDefault("")
            return host.removePrefix("www.").ifBlank { "Website Source" }
        }
    }
}
