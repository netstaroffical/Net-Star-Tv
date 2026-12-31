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
    val isPinned: Boolean = true,
    val visitCount: Int = 0,
    val lastVisitedAt: Long = 0L
)

data class BrowserBookmark(
    val id: String,
    val title: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class BrowserHistoryEntry(
    val id: String,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

class WebBridgeShortcutStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // One-time clean reset flag so old browser data, shortcuts, bookmarks, and history are fully wiped
    val pendingWebViewDataClear: Boolean

    private val _shortcuts = MutableStateFlow<List<SpeedDialShortcut>>(emptyList())
    val shortcuts: StateFlow<List<SpeedDialShortcut>> = _shortcuts.asStateFlow()

    private val _bookmarks = MutableStateFlow<List<BrowserBookmark>>(emptyList())
    val bookmarks: StateFlow<List<BrowserBookmark>> = _bookmarks.asStateFlow()

    private val _history = MutableStateFlow<List<BrowserHistoryEntry>>(emptyList())
    val history: StateFlow<List<BrowserHistoryEntry>> = _history.asStateFlow()

    init {
        val currentVersion = prefs.getInt(KEY_RESET_VERSION, 0)
        if (currentVersion < FRESH_RESET_VERSION) {
            prefs.edit()
                .remove(KEY_SHORTCUTS)
                .remove(KEY_BOOKMARKS)
                .remove(KEY_HISTORY)
                .putInt(KEY_RESET_VERSION, FRESH_RESET_VERSION)
                .putBoolean(KEY_NEEDS_WEBVIEW_WIPE, true)
                .apply()
            pendingWebViewDataClear = true
        } else {
            pendingWebViewDataClear = prefs.getBoolean(KEY_NEEDS_WEBVIEW_WIPE, false)
        }
        _shortcuts.value = loadShortcuts()
        _bookmarks.value = loadBookmarks()
        _history.value = loadHistory()
    }

    fun markWebViewDataCleared() {
        prefs.edit().putBoolean(KEY_NEEDS_WEBVIEW_WIPE, false).apply()
    }

    fun addShortcut(title: String, rawUrl: String, pinned: Boolean = true): SpeedDialShortcut? {
        val normalizedUrl = normalizeUrl(rawUrl) ?: return null
        val finalTitle = cleanTitleOrHost(title, normalizedUrl)
        val current = _shortcuts.value.toMutableList()
        val existingIdx = current.indexOfFirst { sameUrl(it.url, normalizedUrl) || sameSite(it.url, normalizedUrl) }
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

    fun hasShortcutForUrl(rawUrl: String): Boolean {
        val normalized = normalizeUrl(rawUrl) ?: return false
        return _shortcuts.value.any { sameUrl(it.url, normalized) || sameSite(it.url, normalized) }
    }

    fun togglePin(id: String) {
        val current = _shortcuts.value.map {
            if (it.id == id) it.copy(isPinned = !it.isPinned) else it
        }
        saveShortcuts(current)
    }

    fun deleteShortcut(id: String) {
        saveShortcuts(_shortcuts.value.filterNot { it.id == id })
    }

    fun clearShortcuts() {
        prefs.edit().remove(KEY_SHORTCUTS).apply()
        _shortcuts.value = emptyList()
    }

    // Bookmarks
    fun isBookmarked(rawUrl: String): Boolean {
        val normalized = normalizeUrl(rawUrl) ?: return false
        return _bookmarks.value.any { sameUrl(it.url, normalized) }
    }

    fun toggleBookmark(title: String, rawUrl: String): Boolean {
        val normalizedUrl = normalizeUrl(rawUrl) ?: return false
        val current = _bookmarks.value.toMutableList()
        val existingIdx = current.indexOfFirst { sameUrl(it.url, normalizedUrl) }
        return if (existingIdx >= 0) {
            current.removeAt(existingIdx)
            saveBookmarks(current)
            false
        } else {
            current.add(
                0,
                BrowserBookmark(
                    id = UUID.randomUUID().toString(),
                    title = cleanTitleOrHost(title, normalizedUrl),
                    url = normalizedUrl,
                    createdAt = System.currentTimeMillis()
                )
            )
            saveBookmarks(current.take(MAX_BOOKMARKS))
            true
        }
    }

    fun removeBookmark(id: String) {
        saveBookmarks(_bookmarks.value.filterNot { it.id == id })
    }

    // History
    fun recordHistory(rawUrl: String, pageTitle: String?) {
        val normalizedUrl = normalizeUrl(rawUrl) ?: return
        val lower = normalizedUrl.lowercase()
        if (lower.startsWith("about:") || lower.startsWith("data:") || lower.startsWith("chrome:")) {
            return
        }
        val title = cleanTitleOrHost(pageTitle.orEmpty(), normalizedUrl)
        val now = System.currentTimeMillis()
        val current = _history.value.toMutableList()
        val last = current.firstOrNull()
        if (last != null && sameUrl(last.url, normalizedUrl)) {
            current[0] = last.copy(title = title.ifBlank { last.title }, visitedAt = now)
        } else {
            current.removeAll { sameUrl(it.url, normalizedUrl) }
            current.add(
                0,
                BrowserHistoryEntry(
                    id = UUID.randomUUID().toString(),
                    title = title,
                    url = normalizedUrl,
                    visitedAt = now
                )
            )
        }
        saveHistory(current.take(MAX_HISTORY))
    }

    fun removeHistoryEntry(id: String) {
        saveHistory(_history.value.filterNot { it.id == id })
    }

    fun clearHistory() {
        prefs.edit().remove(KEY_HISTORY).apply()
        _history.value = emptyList()
    }

    fun clearAllBrowserData() {
        prefs.edit()
            .remove(KEY_SHORTCUTS)
            .remove(KEY_BOOKMARKS)
            .remove(KEY_HISTORY)
            .apply()
        _shortcuts.value = emptyList()
        _bookmarks.value = emptyList()
        _history.value = emptyList()
    }

    private fun loadShortcuts(): List<SpeedDialShortcut> {
        val raw = prefs.getString(KEY_SHORTCUTS, null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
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
                            isPinned = obj.optBoolean("isPinned", true),
                            visitCount = obj.optInt("visitCount", 0),
                            lastVisitedAt = obj.optLong("lastVisitedAt", 0L)
                        )
                    )
                }
            }
            sortShortcuts(list)
        }.getOrDefault(emptyList())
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

    private fun loadBookmarks(): List<BrowserBookmark> {
        val raw = prefs.getString(KEY_BOOKMARKS, null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url").trim()
                    if (url.isBlank()) continue
                    add(
                        BrowserBookmark(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            title = obj.optString("title").ifBlank { "Bookmark" },
                            url = url,
                            createdAt = obj.optLong("createdAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveBookmarks(list: List<BrowserBookmark>) {
        val arr = JSONArray()
        list.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("id", b.id)
                    put("title", b.title)
                    put("url", b.url)
                    put("createdAt", b.createdAt)
                }
            )
        }
        prefs.edit().putString(KEY_BOOKMARKS, arr.toString()).apply()
        _bookmarks.value = list
    }

    private fun loadHistory(): List<BrowserHistoryEntry> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url").trim()
                    if (url.isBlank()) continue
                    add(
                        BrowserHistoryEntry(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            title = obj.optString("title").ifBlank { url },
                            url = url,
                            visitedAt = obj.optLong("visitedAt", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveHistory(list: List<BrowserHistoryEntry>) {
        val arr = JSONArray()
        list.forEach { h ->
            arr.put(
                JSONObject().apply {
                    put("id", h.id)
                    put("title", h.title)
                    put("url", h.url)
                    put("visitedAt", h.visitedAt)
                }
            )
        }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
        _history.value = list
    }

    private fun sortShortcuts(list: List<SpeedDialShortcut>): List<SpeedDialShortcut> =
        list.sortedWith(
            compareByDescending<SpeedDialShortcut> { it.isPinned }
                .thenByDescending { it.lastVisitedAt }
        )

    private fun cleanTitleOrHost(rawTitle: String, normalizedUrl: String): String {
        val cleaned = rawTitle.trim()
            .takeIf { it.isNotBlank() && !it.startsWith("http", ignoreCase = true) }
            ?.substringBefore(" - ")
            ?.substringBefore(" | ")
            ?.take(32)
            ?.trim()
        if (!cleaned.isNullOrBlank()) return cleaned
        return runCatching {
            Uri.parse(normalizedUrl).host?.removePrefix("www.")?.substringBefore(".")
                ?.replaceFirstChar { it.uppercaseChar() }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Site"
    }

    companion object {
        private const val PREFS_NAME = "netstar_web_bridge_shortcuts"
        private const val KEY_SHORTCUTS = "shortcuts_json"
        private const val KEY_BOOKMARKS = "bookmarks_json"
        private const val KEY_HISTORY = "history_json"
        private const val KEY_RESET_VERSION = "reset_version"
        private const val KEY_NEEDS_WEBVIEW_WIPE = "needs_webview_wipe"
        private const val FRESH_RESET_VERSION = 2
        private const val MAX_BOOKMARKS = 100
        private const val MAX_HISTORY = 150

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

        private fun sameUrl(a: String, b: String): Boolean =
            a.trim().trimEnd('/').equals(b.trim().trimEnd('/'), ignoreCase = true)

        private fun sameSite(a: String, b: String): Boolean {
            val ha = runCatching { Uri.parse(a).host?.lowercase()?.removePrefix("www.") }.getOrNull()
            val hb = runCatching { Uri.parse(b).host?.lowercase()?.removePrefix("www.") }.getOrNull()
            return ha != null && hb != null && ha == hb
        }
    }
}
