package com.example.system

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.data.local.DownloadTaskDao
import com.example.data.local.DownloadTaskEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * Multi-Connection Parallel HTTP Byte-Range Turbo Download Engine.
 * Splits large files across N concurrent server connections (4–12 threads),
 * writes segments in parallel via RandomAccessFile, tracks real-time throughput,
 * supports Pause/Resume, and publishes completed files into Android Downloads via MediaStore.
 */
class TurboDownloadEngine(
    private val context: Context,
    private val downloadDao: DownloadTaskDao,
) {
    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<Long, Job>()

    private val userAgent =
        "Mozilla/5.0 (Linux; Android 16; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36 MengSecurity/2.0"

    fun enqueueAndStart(url: String, threads: Int = 8, onStarted: ((Long) -> Unit)? = null) {
        val cleanUrl = extractFirstUrl(url) ?: return
        val guessedName = guessFileName(cleanUrl, null)
        engineScope.launch {
            val id = downloadDao.insert(
                DownloadTaskEntity(
                    url = cleanUrl,
                    fileName = guessedName,
                    threadCount = threads.coerceIn(2, 16),
                    status = "QUEUED",
                )
            )
            onStarted?.invoke(id)
            startOrResume(id)
        }
    }

    fun startOrResume(taskId: Long) {
        if (activeJobs[taskId]?.isActive == true) return
        val job = engineScope.launch {
            val task = downloadDao.getById(taskId) ?: return@launch
            try {
                executeDownload(task)
            } catch (_: CancellationException) {
                val latest = downloadDao.getById(taskId)
                if (latest != null && latest.status == "DOWNLOADING") {
                    downloadDao.updateProgress(
                        id = taskId,
                        fileName = latest.fileName,
                        mimeType = latest.mimeType,
                        localPath = latest.localPath,
                        totalBytes = latest.totalBytes,
                        downloadedBytes = latest.downloadedBytes,
                        speedBytesPerSec = 0L,
                        supportsResume = latest.supportsResume,
                        status = "PAUSED",
                        errorMessage = null,
                    )
                }
            } catch (e: Throwable) {
                val latest = downloadDao.getById(taskId) ?: task
                downloadDao.updateProgress(
                    id = taskId,
                    fileName = latest.fileName,
                    mimeType = latest.mimeType,
                    localPath = latest.localPath,
                    totalBytes = latest.totalBytes,
                    downloadedBytes = latest.downloadedBytes,
                    speedBytesPerSec = 0L,
                    supportsResume = latest.supportsResume,
                    status = "FAILED",
                    errorMessage = e.localizedMessage ?: "Hitilafu ya mtandao / Network error",
                )
            } finally {
                activeJobs.remove(taskId)
            }
        }
        activeJobs[taskId] = job
    }

    fun pause(taskId: Long) {
        activeJobs.remove(taskId)?.cancel()
        engineScope.launch {
            val task = downloadDao.getById(taskId) ?: return@launch
            if (task.status == "DOWNLOADING" || task.status == "QUEUED") {
                downloadDao.updateProgress(
                    id = taskId,
                    fileName = task.fileName,
                    mimeType = task.mimeType,
                    localPath = task.localPath,
                    totalBytes = task.totalBytes,
                    downloadedBytes = task.downloadedBytes,
                    speedBytesPerSec = 0L,
                    supportsResume = task.supportsResume,
                    status = "PAUSED",
                    errorMessage = null,
                )
            }
        }
    }

    fun delete(taskId: Long) {
        activeJobs.remove(taskId)?.cancel()
        engineScope.launch {
            val task = downloadDao.getById(taskId)
            if (task != null && task.localPath.isNotBlank()) {
                try {
                    File(task.localPath).delete()
                } catch (_: Throwable) {
                }
            }
            downloadDao.deleteById(taskId)
        }
    }

    private data class ProbeResult(
        val finalUrl: String,
        val totalBytes: Long,
        val supportsRange: Boolean,
        val fileName: String,
        val mimeType: String,
    )

    private fun probeRemoteFile(rawUrl: String): ProbeResult {
        var currentUrl = rawUrl
        var redirects = 0
        while (redirects < 5) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept-Encoding", "identity")
            }
            try {
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location")
                    if (!location.isNullOrBlank()) {
                        currentUrl = URL(URL(currentUrl), location).toString()
                        redirects++
                        continue
                    }
                }
                val contentLength = conn.contentLengthLong
                val acceptRanges = conn.getHeaderField("Accept-Ranges")
                val supportsRange = acceptRanges?.contains("bytes", ignoreCase = true) == true && contentLength > 0L
                val disposition = conn.getHeaderField("Content-Disposition")
                val mime = conn.contentType?.substringBefore(";")?.trim()
                    ?.takeIf { it.isNotBlank() } ?: guessMimeType(currentUrl)
                val fileName = guessFileName(currentUrl, disposition)

                if (code in 200..299 && contentLength > 0L) {
                    return ProbeResult(currentUrl, contentLength, supportsRange, fileName, mime)
                }
                break
            } finally {
                conn.disconnect()
            }
        }

        // Fallback GET probe with Range: bytes=0-0 (many CDNs reject HEAD but support Range GET)
        val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 15_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Range", "bytes=0-0")
            setRequestProperty("Accept-Encoding", "identity")
        }
        try {
            val code = conn.responseCode
            val contentRange = conn.getHeaderField("Content-Range") // e.g. bytes 0-0/104857600
            val rangeTotal = contentRange?.substringAfter("/")?.toLongOrNull() ?: -1L
            val total = if (rangeTotal > 0L) rangeTotal else conn.contentLengthLong
            val supportsRange = code == HttpURLConnection.HTTP_PARTIAL && total > 0L
            val disposition = conn.getHeaderField("Content-Disposition")
            val mime = conn.contentType?.substringBefore(";")?.trim()
                ?.takeIf { it.isNotBlank() } ?: guessMimeType(conn.url.toString())
            val fileName = guessFileName(conn.url.toString(), disposition)
            return ProbeResult(conn.url.toString(), total, supportsRange, fileName, mime)
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun executeDownload(task: DownloadTaskEntity) = coroutineScope {
        val probe = probeRemoteFile(task.url)
        val downloadsDir = getTargetDownloadDir()
        val destFile = if (task.localPath.isNotBlank() && File(task.localPath).parentFile == downloadsDir) {
            File(task.localPath)
        } else {
            uniqueFile(downloadsDir, probe.fileName)
        }

        downloadDao.updateProgress(
            id = task.id,
            fileName = destFile.name,
            mimeType = probe.mimeType,
            localPath = destFile.absolutePath,
            totalBytes = probe.totalBytes,
            downloadedBytes = 0L,
            speedBytesPerSec = 0L,
            supportsResume = probe.supportsRange,
            status = "DOWNLOADING",
            errorMessage = null,
        )

        val downloadedAtomic = AtomicLong(0L)
        val monitorJob = launch {
            var lastBytes = 0L
            var lastTime = System.currentTimeMillis()
            while (isActive) {
                delay(450L)
                val now = System.currentTimeMillis()
                val curBytes = downloadedAtomic.get()
                val dtMs = (now - lastTime).coerceAtLeast(1L)
                val speed = ((curBytes - lastBytes) * 1000L / dtMs).coerceAtLeast(0L)
                lastBytes = curBytes
                lastTime = now
                downloadDao.updateProgress(
                    id = task.id,
                    fileName = destFile.name,
                    mimeType = probe.mimeType,
                    localPath = destFile.absolutePath,
                    totalBytes = probe.totalBytes,
                    downloadedBytes = curBytes,
                    speedBytesPerSec = speed,
                    supportsResume = probe.supportsRange,
                    status = "DOWNLOADING",
                    errorMessage = null,
                )
            }
        }

        try {
            val useMultiThread = probe.supportsRange && probe.totalBytes >= 512 * 1024L && task.threadCount > 1
            if (useMultiThread) {
                val threadCount = task.threadCount.coerceIn(2, 12)
                RandomAccessFile(destFile, "rw").use { raf ->
                    raf.setLength(probe.totalBytes)
                }

                val chunkSize = probe.totalBytes / threadCount
                val jobs = (0 until threadCount).map { idx ->
                    val startByte = idx * chunkSize
                    val endByte = if (idx == threadCount - 1) probe.totalBytes - 1 else (startByte + chunkSize - 1)
                    async(Dispatchers.IO) {
                        downloadSegment(
                            urlStr = probe.finalUrl,
                            destFile = destFile,
                            startByte = startByte,
                            endByte = endByte,
                            downloadedCounter = downloadedAtomic,
                        )
                    }
                }
                jobs.awaitAll()
            } else {
                downloadSingleStream(
                    urlStr = probe.finalUrl,
                    destFile = destFile,
                    downloadedCounter = downloadedAtomic,
                )
            }
        } finally {
            monitorJob.cancel()
        }

        // Publish completed file to Android public Downloads folder (zero permissions needed on API 29+)
        exportToPublicDownloads(destFile, probe.mimeType)

        val finalSize = if (probe.totalBytes > 0L) probe.totalBytes else destFile.length()
        downloadDao.updateProgress(
            id = task.id,
            fileName = destFile.name,
            mimeType = probe.mimeType,
            localPath = destFile.absolutePath,
            totalBytes = finalSize,
            downloadedBytes = finalSize,
            speedBytesPerSec = 0L,
            supportsResume = probe.supportsRange,
            status = "COMPLETED",
            errorMessage = null,
        )
    }

    private suspend fun downloadSegment(
        urlStr: String,
        destFile: File,
        startByte: Long,
        endByte: Long,
        downloadedCounter: AtomicLong,
    ) = coroutineScope {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Range", "bytes=$startByte-$endByte")
            setRequestProperty("Accept-Encoding", "identity")
        }
        try {
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_PARTIAL && code != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("HTTP $code")
            }
            val buffer = ByteArray(64 * 1024)
            conn.inputStream.use { input ->
                RandomAccessFile(destFile, "rw").use { raf ->
                    raf.seek(startByte)
                    var read: Int
                    while (isActive) {
                        read = input.read(buffer)
                        if (read == -1) break
                        raf.write(buffer, 0, read)
                        downloadedCounter.addAndGet(read.toLong())
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun downloadSingleStream(
        urlStr: String,
        destFile: File,
        downloadedCounter: AtomicLong,
    ) = coroutineScope {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            instanceFollowRedirects = true
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", userAgent)
            setRequestProperty("Accept-Encoding", "identity")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            val buffer = ByteArray(64 * 1024)
            conn.inputStream.use { input ->
                FileOutputStream(destFile).use { output ->
                    var read: Int
                    while (isActive) {
                        read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedCounter.addAndGet(read.toLong())
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun exportToPublicDownloads(sourceFile: File, mimeType: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q || !sourceFile.exists()) return
        try {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, sourceFile.name)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/MengSecurity")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out, bufferSize = 64 * 1024)
                }
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (_: Throwable) {
            // File remains safely stored in app-scoped Downloads dir
        }
    }

    private fun getTargetDownloadDir(): File {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: File(context.filesDir, "downloads")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun uniqueFile(dir: File, desiredName: String): File {
        val safeName = desiredName.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(90)
            .ifBlank { "download_${System.currentTimeMillis()}.bin" }
        var candidate = File(dir, safeName)
        if (!candidate.exists()) return candidate
        val base = safeName.substringBeforeLast(".", safeName)
        val ext = safeName.substringAfterLast(".", "")
        var idx = 1
        while (candidate.exists() && idx < 999) {
            candidate = File(dir, if (ext.isNotEmpty()) "${base}_$idx.$ext" else "${base}_$idx")
            idx++
        }
        return candidate
    }

    private fun guessFileName(urlStr: String, contentDisposition: String?): String {
        if (!contentDisposition.isNullOrBlank()) {
            val regex = Regex("filename\\*?=(?:UTF-8''|\"?)([^\";]+)", RegexOption.IGNORE_CASE)
            val match = regex.find(contentDisposition)?.groupValues?.getOrNull(1)?.trim('"')
            if (!match.isNullOrBlank()) {
                return try {
                    URLDecoder.decode(match, "UTF-8")
                } catch (_: Exception) {
                    match
                }
            }
        }
        val path = try {
            URL(urlStr).path
        } catch (_: Exception) {
            ""
        }
        val lastSegment = path.substringAfterLast("/").substringBefore("?")
        return if (lastSegment.isNotBlank() && lastSegment.contains(".")) {
            lastSegment
        } else {
            "ngao_file_${System.currentTimeMillis()}.bin"
        }
    }

    private fun guessMimeType(urlStr: String): String {
        val ext = MimeTypeMap.getFileExtensionFromUrl(urlStr)
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase())
            ?: "application/octet-stream"
    }

    companion object {
        fun extractFirstUrl(rawText: String?): String? {
            if (rawText.isNullOrBlank()) return null
            val regex = Regex("https?://\\S+", RegexOption.IGNORE_CASE)
            val found = regex.find(rawText.trim())?.value ?: return null
            return found.trimEnd(',', '.', ')', ']', '"', '\'')
        }

        fun openDownloadedFile(context: Context, localPath: String, mimeType: String): Boolean {
            val file = File(localPath)
            if (!file.exists()) return false
            return try {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mimeType.ifBlank { "*/*" })
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, file.name).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
                true
            } catch (_: Throwable) {
                false
            }
        }

        fun openSystemBrowser(context: Context) {
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (_: Throwable) {
            }
        }
    }
}

fun formatSpeed(bytesPerSec: Long): String {
    if (bytesPerSec <= 0L) return "0 KB/s"
    val kb = 1024.0
    val mb = kb * 1024.0
    return when {
        bytesPerSec >= mb -> String.format("%.2f MB/s", bytesPerSec / mb)
        else -> String.format("%.0f KB/s", bytesPerSec / kb)
    }
}
