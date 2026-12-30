package com.example.data.local

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class SpeedDialShortcut(
    val id: String,
    val title: String,
    val url: String,
    val isPinned: Boolean = false,
    val visitCount: Int = 0,
    val lastVisitedAt: Long = 0L
)

class WebBridgeShortcutStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _shortcuts = MutableStateFlow(loadShortcuts())
    val shortcuts: StateFlow<List<SpeedDialShortcut>> = _shortcuts.asStateFlow()

    fun addShortcut(title: String, rawUrl: String, pinned: Boolean = true): SpeedDialShortcut? {
        val normalizedUrl = normalizeUrl(rawUrl) ?: return null
        val hostTitle = runCatching {
            Uri.parse(normalizedUrl).host?.removePrefix("www.")?.substringBefore(".")
                ?.replaceFirstChar { it.uppercaseChar() }
        }.getOrNull()
        val finalTitle = title.trim().ifBlank { hostTitle ?: "Site" }

        val current = _shortcuts.value.toMutableList()
        val existingIdx = current.indexOfFirst { sameSite(it.url, normalizedUrl) }
        val result = if (existingIdx >= 0) {
            val updated = current[existingIdx].copy(
                title = finalTitle,
                url = normalizedUrl,
                isPinned = pinned || current[existingIdx].isPinned,
                lastVisitedAt = System.currentTimeMillis()
            )
            current[existingIdx] = updated
            updated
        } else {
            val created = SpeedDialShortcut(
                id = UUID.randomUUID().toString(),
                title = finalTitle,
                url = normalizedUrl,
                isPinned = pinned,
                visitCount = 0,
                lastVisitedAt = System.currentTimeMillis()
            )
            current.add(created)
            created
        }
        saveShortcuts(current)
        return result
    }

    fun recordVisit(rawUrl: String, pageTitle: String?) {
        val normalizedUrl = normalizeUrl(rawUrl) ?: return
        val lower = normalizedUrl.lowercase()
        if (lower.startsWith("about:") ||
            lower.contains("duckduckgo.com") ||
            lower.startsWith("data:") ||
            lower.startsWith("chrome:")
        ) {
            return
        }
        val uri = runCatching { Uri.parse(normalizedUrl) }.getOrNull() ?: return
        val host = uri.host?.lowercase() ?: return
        val fallbackTitle = host.removePrefix("www.")
            .substringBefore(".")
            .replaceFirstChar { it.uppercaseChar() }
        val cleanTitle = pageTitle
            ?.trim()
            ?.takeIf { it.isNotBlank() && !it.startsWith("http", ignoreCase = true) }
            ?.substringBefore(" - ")
            ?.substringBefore(" | ")
            ?.take(28)
            ?.trim()
            ?.ifBlank { fallbackTitle }
            ?: fallbackTitle

        val now = System.currentTimeMillis()
        val current = _shortcuts.value.toMutableList()
        val existingIdx = current.indexOfFirst { sameSite(it.url, normalizedUrl) }
        if (existingIdx >= 0) {
            val existing = current[existingIdx]
            current[existingIdx] = existing.copy(
                visitCount = existing.visitCount + 1,
                lastVisitedAt = now,
                title = if (existing.isPinned) existing.title else cleanTitle
            )
        } else {
            val rootUrl = "${uri.scheme ?: "https"}://$host/"
            current.add(
                SpeedDialShortcut(
                    id = UUID.randomUUID().toString(),
                    title = cleanTitle,
                    url = rootUrl,
                    isPinned = false,
                    visitCount = 1,
                    lastVisitedAt = now
                )
            )
        }
        // Cap auto-tracked unpinned shortcuts to avoid unbounded growth
        val pinnedItems = current.filter { it.isPinned }
        val unpinnedItems = current.filterNot { it.isPinned }
            .sortedWith(compareByDescending<SpeedDialShortcut> { it.visitCount }.thenByDescending { it.lastVisitedAt })
            .take(MAX_AUTO_SHORTCUTS)
        saveShortcuts(pinnedItems + unpinnedItems)
    }

    fun togglePin(id: String) {
        val current = _shortcuts.value.map {
            if (it.id == id) it.copy(isPinned = !it.isPinned) else it
        }
        saveShortcuts(current)
    }

    fun deleteShortcut(id: String) {
        val current = _shortcuts.value.filterNot { it.id == id }
        saveShortcuts(current)
    }

    private fun loadShortcuts(): List<SpeedDialShortcut> {
        val raw = prefs.getString(KEY_SHORTCUTS, null)
        if (raw.isNullOrBlank()) {
            return defaultShortcuts()
        }
        return runCatching {
            val arr = JSONArray(raw)
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url").trim()
                    if (url.isBlank()) continue
                    add(
                        SpeedDialShortcut(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            title = obj.optString("title").ifBlank { "Site" },
                            url = url,
                            isPinned = obj.optBoolean("isPinned", false),
                            visitCount = obj.optInt("visitCount", 0),
                            lastVisitedAt = obj.optLong("lastVisitedAt", 0L)
                        )
                    )
                }
            }
            sortShortcuts(list)
        }.getOrElse { defaultShortcuts() }
    }

    private fun saveShortcuts(list: List<SpeedDialShortcut>) {
        val sorted = sortShortcuts(list)
        val arr = JSONArray()
        sorted.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("url", s.url)
                    put("isPinned", s.isPinned)
                    put("visitCount", s.visitCount)
                    put("lastVisitedAt", s.lastVisitedAt)
                }
            )
        }
        prefs.edit().putString(KEY_SHORTCUTS, arr.toString()).apply()
        _shortcuts.value = sorted
    }

    private fun sortShortcuts(list: List<SpeedDialShortcut>): List<SpeedDialShortcut> =
        list.sortedWith(
            compareByDescending<SpeedDialShortcut> { it.isPinned }
                .thenByDescending { it.visitCount }
                .thenByDescending { it.lastVisitedAt }
        )

    private fun defaultShortcuts(): List<SpeedDialShortcut> = listOf(
        SpeedDialShortcut(
            id = "default_ddg",
            title = "DuckDuckGo",
            url = "https://duckduckgo.com",
            isPinned = true,
            visitCount = 1,
            lastVisitedAt = System.currentTimeMillis()
        ),
        SpeedDialShortcut(
            id = "default_youtube",
            title = "YouTube",
            url = "https://www.youtube.com",
            isPinned = true,
            visitCount = 0,
            lastVisitedAt = 0L
        ),
        SpeedDialShortcut(
            id = "default_archive",
            title = "Internet Archive",
            url = "https://archive.org/details/movies",
            isPinned = true,
            visitCount = 0,
            lastVisitedAt = 0L
        ),
        SpeedDialShortcut(
            id = "default_wikimedia",
            title = "Wikimedia Video",
            url = "https://commons.wikimedia.org",
            isPinned = true,
            visitCount = 0,
            lastVisitedAt = 0L
        )
    )

    companion object {
        private const val PREFS_NAME = "netstar_web_bridge_shortcuts"
        private const val KEY_SHORTCUTS = "shortcuts_json"
        private const val MAX_AUTO_SHORTCUTS = 16

        fun normalizeUrl(raw: String): String? {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return null
            val candidate = if (trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                "https://$trimmed"
            }
            val uri = runCatching { Uri.parse(candidate) }.getOrNull() ?: return null
            val host = uri.host ?: return null
            if (!host.contains(".")) return null
            return candidate
        }

        private fun sameSite(a: String, b: String): Boolean {
            val ha = runCatching { Uri.parse(a).host?.lowercase()?.removePrefix("www.") }.getOrNull()
            val hb = runCatching { Uri.parse(b).host?.lowercase()?.removePrefix("www.") }.getOrNull()
            return ha != null && hb != null && ha == hb
        }
    }
}
