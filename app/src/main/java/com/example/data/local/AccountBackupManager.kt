package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.example.data.model.UserProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File

data class AccountBackupSummary(
    val movieFavoritesCount: Int = 0,
    val liveFavoritesCount: Int = 0,
    val deletedChannelsCount: Int = 0,
    val speedDialCount: Int = 0,
    val addonsCount: Int = 0,
    val profilesCount: Int = 0,
    val lastBackupAtMs: Long = 0L,
    val hasLocalQuickBackup: Boolean = false
)

data class AccountBackupCounts(
    val movieFavorites: Int,
    val liveFavorites: Int,
    val deletedChannels: Int,
    val speedDialShortcuts: Int,
    val addons: Int,
    val profiles: Int
)

object AccountBackupManager {

    private const val BACKUP_FORMAT_VERSION = 1
    private const val BACKUP_APP_ID = "netstar_tv"
    private const val MAX_AVATAR_RAW_BYTES = 2_500_000L
    private const val BACKUP_META_PREFS = "netstar_backup_meta"
    private const val KEY_LAST_BACKUP_MS = "last_backup_at_ms"
    private const val SPEED_DIAL_PREFS = "netstar_web_bridge_shortcuts"
    private const val KEY_SPEED_DIAL_JSON = "shortcuts_json"
    private const val KEY_HIDDEN_IDS = "hidden_ids"

    fun quickBackupFile(context: Context): File {
        val baseDir = context.getExternalFilesDir(null) ?: context.filesDir
        val folder = File(baseDir, "NetStarBackups").apply { if (!exists()) mkdirs() }
        return File(folder, "netstar_account_backup.json")
    }

    fun getLastBackupTimestamp(context: Context): Long {
        return context.getSharedPreferences(BACKUP_META_PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_BACKUP_MS, 0L)
    }

    private fun recordBackupTimestamp(context: Context, timestampMs: Long = System.currentTimeMillis()) {
        context.getSharedPreferences(BACKUP_META_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_BACKUP_MS, timestampMs)
            .apply()
    }

    suspend fun getLiveSummary(
        context: Context,
        dao: NetStarDao,
        settingsStore: SettingsDataStore,
        hiddenChannelsPrefs: SharedPreferences
    ): AccountBackupSummary = withContext(Dispatchers.IO) {
        val watchlist = dao.getAllWatchlistEntities()
        val liveFavs = dao.getFavoriteLiveChannelIds()
        val deletedIds = hiddenChannelsPrefs.getStringSet(KEY_HIDDEN_IDS, emptySet()).orEmpty()
        val addons = dao.getAllExtensions()
        val settings = settingsStore.settingsFlow.first()
        val speedDialPrefs = context.getSharedPreferences(SPEED_DIAL_PREFS, Context.MODE_PRIVATE)
        val speedDialCount = runCatching {
            val raw = speedDialPrefs.getString(KEY_SPEED_DIAL_JSON, null)
            if (raw.isNullOrBlank()) 0 else JSONArray(raw).length()
        }.getOrDefault(0)
        val quickFile = quickBackupFile(context)

        AccountBackupSummary(
            movieFavoritesCount = watchlist.size,
            liveFavoritesCount = liveFavs.size,
            deletedChannelsCount = deletedIds.size,
            speedDialCount = speedDialCount,
            addonsCount = addons.size,
            profilesCount = settings.profiles.size,
            lastBackupAtMs = getLastBackupTimestamp(context),
            hasLocalQuickBackup = quickFile.exists() && quickFile.length() > 10L
        )
    }

    suspend fun exportToJson(
        context: Context,
        dao: NetStarDao,
        settingsStore: SettingsDataStore,
        hiddenChannelsPrefs: SharedPreferences
    ): String = withContext(Dispatchers.IO) {
        val settings = settingsStore.settingsFlow.first()
        val watchlist = dao.getAllWatchlistEntities()
        val watchIds = watchlist.map { it.mediaId }.toSet()
        val allCustomMedia = dao.getAllCustomMedia()
        val favoriteMediaSnapshots = allCustomMedia.filter { it.id in watchIds }
        val allLive = dao.getAllLiveChannels()
        val favoriteLive = allLive.filter { it.isFavorite }
        val deletedIds = hiddenChannelsPrefs.getStringSet(KEY_HIDDEN_IDS, emptySet()).orEmpty()
        val addons = dao.getAllExtensions()
        val speedDialPrefs = context.getSharedPreferences(SPEED_DIAL_PREFS, Context.MODE_PRIVATE)
        val speedDialRaw = speedDialPrefs.getString(KEY_SPEED_DIAL_JSON, null)
        val speedDialArray = runCatching {
            if (speedDialRaw.isNullOrBlank()) JSONArray() else JSONArray(speedDialRaw)
        }.getOrElse { JSONArray() }

        val root = JSONObject().apply {
            put("app", BACKUP_APP_ID)
            put("version", BACKUP_FORMAT_VERSION)
            put("exportedAtMs", System.currentTimeMillis())

            // Profiles (name + active id + Base64 avatar picture)
            put("activeProfileId", settings.activeProfileId)
            put("activeProfileName", settings.profileName)
            put("profiles", JSONArray().apply {
                settings.profiles.forEach { profile ->
                    put(
                        JSONObject().apply {
                            put("id", profile.id)
                            put("name", profile.name)
                            val encodedAvatar = encodeAvatarBase64(profile.avatarPath)
                            if (!encodedAvatar.isNullOrBlank()) {
                                put("avatarBase64", encodedAvatar)
                            }
                        }
                    )
                }
            })

            // Movies & Series Watchlist / Favorites + item metadata snapshot
            put("movieFavorites", JSONArray().apply {
                watchlist.forEach { w ->
                    put(JSONObject().put("mediaId", w.mediaId).put("addedAt", w.addedAt))
                }
            })
            put("favoriteMediaSnapshots", JSONArray().apply {
                favoriteMediaSnapshots.forEach { m -> put(encodeCustomMedia(m)) }
            })

            // Live TV Favorites (IDs + full channel snapshots so custom playlists survive)
            put("liveFavorites", JSONArray().apply {
                favoriteLive.forEach { ch -> put(encodeLiveChannel(ch)) }
            })

            // Deleted Live TV channel IDs
            put("deletedLiveChannelIds", JSONArray().apply {
                deletedIds.forEach { id -> put(id) }
            })

            // Web Bridge Speed Dial shortcuts (pinned + visit counts)
            put("webBridgeSpeedDial", speedDialArray)

            // Add-ons / Extensions / M3U Playlists / Bridges
            put("addons", JSONArray().apply {
                addons.forEach { ext -> put(encodeExtension(ext)) }
            })

            // Handy layout preferences
            put("homeSectionOrder", JSONArray().apply {
                settings.homeSectionOrder.forEach { put(it) }
            })
        }

        recordBackupTimestamp(context)
        root.toString(2)
    }

    suspend fun restoreFromJson(
        context: Context,
        rawJson: String,
        dao: NetStarDao,
        settingsStore: SettingsDataStore,
        hiddenChannelsPrefs: SharedPreferences
    ): Result<AccountBackupCounts> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject(rawJson.trim())
            val appTag = root.optString("app")
            if (appTag.isNotBlank() && appTag != BACKUP_APP_ID) {
                throw IllegalArgumentException("This file is not a Net Star backup.")
            }

            // 1) Restore Profiles + Avatar Pictures
            val profilesArr = root.optJSONArray("profiles")
            val restoredProfiles = mutableListOf<UserProfile>()
            if (profilesArr != null && profilesArr.length() > 0) {
                val avatarsDir = File(context.filesDir, "avatars").apply { if (!exists()) mkdirs() }
                for (i in 0 until profilesArr.length()) {
                    val obj = profilesArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim().ifBlank { "pf_restored_$i" }
                    val name = obj.optString("name").trim().ifBlank { "Viewer ${i + 1}" }
                    val b64 = obj.optString("avatarBase64").takeIf { it.isNotBlank() }
                    val avatarPath = if (b64 != null) {
                        decodeAvatarBase64(b64, File(avatarsDir, "restored_${id.replace(Regex("[^a-zA-Z0-9_-]"), "_")}.jpg"))
                    } else null
                    restoredProfiles.add(UserProfile(id = id, name = name, avatarPath = avatarPath))
                }
                settingsStore.restoreProfilesSnapshot(
                    profiles = restoredProfiles,
                    activeProfileId = root.optString("activeProfileId").ifBlank { null },
                    fallbackName = root.optString("activeProfileName").ifBlank { null }
                )
            }

            // 2) Restore Home Section Order if present
            root.optJSONArray("homeSectionOrder")?.let { arr ->
                val order = buildList {
                    for (i in 0 until arr.length()) {
                        arr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { add(it) }
                    }
                }
                if (order.isNotEmpty()) {
                    settingsStore.setHomeSectionOrder(order)
                }
            }

            // 3) Restore Movie / Series Favorites + Snapshots
            val snapArr = root.optJSONArray("favoriteMediaSnapshots")
            if (snapArr != null && snapArr.length() > 0) {
                val mediaList = buildList {
                    for (i in 0 until snapArr.length()) {
                        snapArr.optJSONObject(i)?.let { decodeCustomMedia(it) }?.let { add(it) }
                    }
                }
                if (mediaList.isNotEmpty()) {
                    dao.upsertCustomMediaList(mediaList)
                }
            }
            val watchArr = root.optJSONArray("movieFavorites")
            val watchEntries = buildList {
                if (watchArr != null) {
                    for (i in 0 until watchArr.length()) {
                        val obj = watchArr.optJSONObject(i) ?: continue
                        val mediaId = obj.optString("mediaId").trim()
                        if (mediaId.isNotEmpty()) {
                            add(WatchlistEntity(mediaId = mediaId, addedAt = obj.optLong("addedAt", System.currentTimeMillis())))
                        }
                    }
                }
            }
            if (watchEntries.isNotEmpty()) {
                dao.upsertWatchlistAll(watchEntries)
            }

            // 4) Restore Deleted Live TV Channel IDs first
            val deletedArr = root.optJSONArray("deletedLiveChannelIds")
            val deletedIds = mutableSetOf<String>()
            if (deletedArr != null) {
                for (i in 0 until deletedArr.length()) {
                    deletedArr.optString(i).trim().takeIf { it.isNotEmpty() }?.let { deletedIds.add(it) }
                }
                val mergedHidden = (hiddenChannelsPrefs.getStringSet(KEY_HIDDEN_IDS, emptySet()).orEmpty() + deletedIds)
                hiddenChannelsPrefs.edit().putStringSet(KEY_HIDDEN_IDS, mergedHidden).apply()
                deletedIds.forEach { id -> dao.deleteLiveChannel(id) }
            }

            // 5) Restore Live TV Favorite Channels (skipping any explicitly deleted ID)
            val liveArr = root.optJSONArray("liveFavorites")
            val restoredLive = buildList {
                if (liveArr != null) {
                    for (i in 0 until liveArr.length()) {
                        val obj = liveArr.optJSONObject(i) ?: continue
                        val ch = decodeLiveChannel(obj) ?: continue
                        if (ch.id !in deletedIds) {
                            add(ch.copy(isFavorite = true))
                        }
                    }
                }
            }
            if (restoredLive.isNotEmpty()) {
                dao.upsertLiveChannels(restoredLive)
                restoredLive.forEach { ch -> dao.setLiveChannelFavorite(ch.id, true) }
            }

            // 6) Restore Web Bridge Speed Dial shortcuts
            val speedDialArr = root.optJSONArray("webBridgeSpeedDial")
            val speedDialCount = speedDialArr?.length() ?: 0
            if (speedDialArr != null && speedDialCount > 0) {
                context.getSharedPreferences(SPEED_DIAL_PREFS, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_SPEED_DIAL_JSON, speedDialArr.toString())
                    .apply()
            }

            // 7) Restore Add-ons / Extensions / Playlists / Bridges
            val addonsArr = root.optJSONArray("addons")
            val restoredAddons = buildList {
                if (addonsArr != null) {
                    for (i in 0 until addonsArr.length()) {
                        addonsArr.optJSONObject(i)?.let { decodeExtension(it) }?.let { add(it) }
                    }
                }
            }
            if (restoredAddons.isNotEmpty()) {
                dao.upsertExtensions(restoredAddons)
            }

            AccountBackupCounts(
                movieFavorites = watchEntries.size,
                liveFavorites = restoredLive.size,
                deletedChannels = deletedIds.size,
                speedDialShortcuts = speedDialCount,
                addons = restoredAddons.size,
                profiles = restoredProfiles.size
            )
        }
    }

    private fun encodeAvatarBase64(avatarPath: String?): String? {
        if (avatarPath.isNullOrBlank()) return null
        val file = File(avatarPath)
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            val rawBytes = if (file.length() <= MAX_AVATAR_RAW_BYTES) {
                file.readBytes()
            } else {
                val decoded = BitmapFactory.decodeFile(file.absolutePath) ?: return@runCatching null
                val maxDim = 512
                val scale = minOf(maxDim.toFloat() / decoded.width, maxDim.toFloat() / decoded.height, 1f)
                val scaled = Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                )
                val baos = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                baos.toByteArray()
            }
            Base64.encodeToString(rawBytes, Base64.NO_WRAP)
        }.getOrNull()
    }

    private fun decodeAvatarBase64(base64: String, outputFile: File): String? {
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            if (bytes.isEmpty()) return@runCatching null
            outputFile.writeBytes(bytes)
            outputFile.absolutePath
        }.getOrNull()
    }

    private fun encodeCustomMedia(m: CustomMediaEntity): JSONObject = JSONObject().apply {
        put("id", m.id)
        put("title", m.title)
        put("subtitle", m.subtitle)
        put("description", m.description)
        put("streamUrl", m.streamUrl)
        put("formatName", m.formatName)
        put("mediaTypeName", m.mediaTypeName)
        put("catalogName", m.catalogName)
        put("posterUrl", m.posterUrl.orEmpty())
        put("backdropUrl", m.backdropUrl.orEmpty())
        put("year", m.year)
        put("rating", m.rating)
        put("providerName", m.providerName)
        put("addonBaseUrl", m.addonBaseUrl.orEmpty())
        put("stremioType", m.stremioType.orEmpty())
        put("stremioId", m.stremioId.orEmpty())
        put("addedAt", m.addedAt)
    }

    private fun decodeCustomMedia(o: JSONObject): CustomMediaEntity? {
        val id = o.optString("id").trim().ifBlank { return null }
        val title = o.optString("title").trim().ifBlank { return null }
        return CustomMediaEntity(
            id = id,
            title = title,
            subtitle = o.optString("subtitle"),
            description = o.optString("description"),
            streamUrl = o.optString("streamUrl"),
            formatName = o.optString("formatName").ifBlank { "AUTO" },
            mediaTypeName = o.optString("mediaTypeName").ifBlank { "MOVIE" },
            catalogName = o.optString("catalogName"),
            posterUrl = o.optString("posterUrl").ifBlank { null },
            backdropUrl = o.optString("backdropUrl").ifBlank { null },
            year = o.optString("year"),
            rating = o.optString("rating"),
            providerName = o.optString("providerName"),
            addonBaseUrl = o.optString("addonBaseUrl").ifBlank { null },
            stremioType = o.optString("stremioType").ifBlank { null },
            stremioId = o.optString("stremioId").ifBlank { null },
            addedAt = o.optLong("addedAt", System.currentTimeMillis())
        )
    }

    private fun encodeLiveChannel(ch: LiveChannelEntity): JSONObject = JSONObject().apply {
        put("id", ch.id)
        put("name", ch.name)
        put("category", ch.category)
        put("catalogName", ch.catalogName)
        put("country", ch.country)
        put("streamUrl", ch.streamUrl)
        put("logoUrl", ch.logoUrl.orEmpty())
        put("quality", ch.quality)
        put("sourcePlaylist", ch.sourcePlaylist)
        put("isFavorite", ch.isFavorite)
        put("drmLicenseType", ch.drmLicenseType.orEmpty())
        put("drmLicenseKey", ch.drmLicenseKey.orEmpty())
        put("headersJson", ch.headersJson.orEmpty())
    }

    private fun decodeLiveChannel(o: JSONObject): LiveChannelEntity? {
        val id = o.optString("id").trim().ifBlank { return null }
        val name = o.optString("name").trim().ifBlank { return null }
        val url = o.optString("streamUrl").trim().ifBlank { return null }
        return LiveChannelEntity(
            id = id,
            name = name,
            category = o.optString("category"),
            catalogName = o.optString("catalogName").ifBlank { "Others" },
            country = o.optString("country"),
            streamUrl = url,
            logoUrl = o.optString("logoUrl").ifBlank { null },
            quality = o.optString("quality").ifBlank { "HD" },
            sourcePlaylist = o.optString("sourcePlaylist").ifBlank { "Restored" },
            isFavorite = true,
            drmLicenseType = o.optString("drmLicenseType").ifBlank { null },
            drmLicenseKey = o.optString("drmLicenseKey").ifBlank { null },
            headersJson = o.optString("headersJson").ifBlank { null }
        )
    }

    private fun encodeExtension(ext: ExtensionEntity): JSONObject = JSONObject().apply {
        put("id", ext.id)
        put("name", ext.name)
        put("catalogName", ext.catalogName)
        put("version", ext.version)
        put("typeName", ext.typeName)
        put("endpointUrl", ext.endpointUrl)
        put("description", ext.description)
        put("isEnabled", ext.isEnabled)
        put("itemCount", ext.itemCount)
        put("lastSyncedAt", ext.lastSyncedAt)
        put("statusMessage", ext.statusMessage)
    }

    private fun decodeExtension(o: JSONObject): ExtensionEntity? {
        val id = o.optString("id").trim().ifBlank { return null }
        val endpoint = o.optString("endpointUrl").trim().ifBlank { return null }
        return ExtensionEntity(
            id = id,
            name = o.optString("name").ifBlank { "Addon" },
            catalogName = o.optString("catalogName"),
            version = o.optString("version").ifBlank { "1.0.0" },
            typeName = o.optString("typeName").ifBlank { "STREMIO_ADDON" },
            endpointUrl = endpoint,
            description = o.optString("description"),
            isEnabled = o.optBoolean("isEnabled", true),
            itemCount = o.optInt("itemCount", 0),
            lastSyncedAt = o.optLong("lastSyncedAt", 0L),
            statusMessage = o.optString("statusMessage").ifBlank { "Restored" }
        )
    }
}
