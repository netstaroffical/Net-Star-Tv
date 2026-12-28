package com.example.data.network

import android.content.Context
import android.net.Uri
import com.example.data.local.DownloadEntity
import com.example.data.local.NetStarDao
import com.example.data.model.DownloadStatus
import com.example.data.model.StreamFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

class DownloadEngine(
    private val context: Context,
    private val dao: NetStarDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val downloadsDir: File
        get() = File(context.filesDir, "downloads").apply {
            if (!exists()) mkdirs()
        }

    fun startDownload(
        mediaId: String,
        title: String,
        subtitle: String,
        sourceUrl: String,
        artworkRes: Int? = null,
        artworkUrl: String? = null
    ): String {
        val id = "dl_${UUID.randomUUID().toString().take(10)}"
        val format = StreamFormat.detect(sourceUrl)
        val ext = when (format) {
            StreamFormat.MKV -> "mkv"
            StreamFormat.WEBM -> "webm"
            StreamFormat.MOV -> "mov"
            StreamFormat.AVI -> "avi"
            StreamFormat.TS -> "ts"
            else -> "mp4"
        }
        val safeName = title.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(40)
            .ifBlank { "video" }
        val targetFile = File(downloadsDir, "${safeName}_${id.takeLast(5)}.$ext")

        val initialEntity = DownloadEntity(
            id = id,
            mediaId = mediaId,
            title = title,
            subtitle = subtitle,
            sourceUrl = sourceUrl,
            localFilePath = targetFile.absolutePath,
            mimeType = "video/$ext",
            formatName = format.name,
            downloadedBytes = 0L,
            totalBytes = 0L,
            statusName = DownloadStatus.QUEUED.name,
            artworkRes = artworkRes,
            artworkUrl = artworkUrl
        )

        val job = scope.launch {
            dao.upsertDownload(initialEntity)
            try {
                val request = Request.Builder()
                    .url(sourceUrl)
                    .header("User-Agent", "NetStar/1.0 (Android)")
                    .build()

                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        dao.updateDownloadProgress(
                            id,
                            0L,
                            0L,
                            DownloadStatus.FAILED.name,
                            "HTTP ${response.code}"
                        )
                        return@launch
                    }

                    val body = response.body ?: run {
                        dao.updateDownloadProgress(id, 0L, 0L, DownloadStatus.FAILED.name, "Empty stream")
                        return@launch
                    }

                    val totalBytes = body.contentLength().coerceAtLeast(0L)
                    dao.updateDownloadProgress(id, 0L, totalBytes, DownloadStatus.DOWNLOADING.name, null)

                    var downloaded = 0L
                    var lastEmitTime = 0L
                    body.byteStream().use { input ->
                        FileOutputStream(targetFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmitTime >= 350L) {
                                    lastEmitTime = now
                                    dao.updateDownloadProgress(
                                        id,
                                        downloaded,
                                        totalBytes,
                                        DownloadStatus.DOWNLOADING.name,
                                        null
                                    )
                                }
                            }
                            output.flush()
                        }
                    }

                    dao.updateDownloadProgress(
                        id = id,
                        downloaded = downloaded,
                        total = if (totalBytes > 0) totalBytes else downloaded,
                        status = DownloadStatus.COMPLETED.name,
                        error = null
                    )
                }
            } catch (_: CancellationException) {
                if (targetFile.exists()) targetFile.delete()
                dao.updateDownloadProgress(id, 0L, 0L, DownloadStatus.CANCELLED.name, "Cancelled")
            } catch (e: Exception) {
                if (targetFile.exists()) targetFile.delete()
                dao.updateDownloadProgress(
                    id,
                    0L,
                    0L,
                    DownloadStatus.FAILED.name,
                    e.message ?: "Download failed"
                )
            } finally {
                activeJobs.remove(id)
            }
        }

        activeJobs[id] = job
        return id
    }

    fun cancelDownload(id: String) {
        activeJobs[id]?.cancel()
        activeJobs.remove(id)
    }

    suspend fun deleteDownload(id: String) {
        cancelDownload(id)
        val existing = dao.getDownloadById(id)
        if (existing != null) {
            runCatching { File(existing.localFilePath).delete() }
        }
        dao.deleteDownload(id)
    }

    fun getStorageUsedBytes(): Long {
        return downloadsDir.walkTopDown()
            .filter { it.isFile }
            .sumOf { it.length() }
    }

    fun fileUriFor(path: String): String {
        return Uri.fromFile(File(path)).toString()
    }
}
