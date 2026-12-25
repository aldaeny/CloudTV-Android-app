package co.cloudtv.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Collections
import java.util.UUID

/**
 * Sequential offline download queue with pause/resume/retry. Every record (including its
 * credential-bearing stream URL) is persisted encrypted; completed files stay playable after
 * a Plus subscription ends.
 */
class DownloadManager(
    filesDir: File,
    private val store: AppStore,
    private val client: OkHttpClient,
    private val scope: CoroutineScope,
) {
    val downloadsDir: File = File(filesDir, "downloads").apply { mkdirs() }

    private val _records = MutableStateFlow(
        store.loadDownloads().map {
            if (it.status == DownloadRecord.STATUS_DOWNLOADING) it.copy(status = DownloadRecord.STATUS_PAUSED) else it
        }
    )
    val records: StateFlow<List<DownloadRecord>> = _records.asStateFlow()

    private val pausedIds: MutableSet<String> = Collections.synchronizedSet(HashSet<String>())
    private val deletedIds: MutableSet<String> = Collections.synchronizedSet(HashSet<String>())
    private val lock = Any()
    private var workerJob: Job? = null

    fun enqueue(
        accountId: String,
        type: String,
        movieId: String = "",
        seriesId: String = "",
        season: Int = 0,
        episodeNum: Int = 0,
        title: String,
        parentTitle: String = "",
        image: String = "",
        url: String,
        containerExtension: String = "mp4",
    ): DownloadRecord {
        val id = UUID.randomUUID().toString()
        val ext = containerExtension.trim().removePrefix(".").ifEmpty { "mp4" }
        val record = DownloadRecord(
            id = id,
            accountId = accountId,
            type = type,
            movieId = movieId,
            seriesId = seriesId,
            season = season,
            episodeNum = episodeNum,
            title = title,
            parentTitle = parentTitle,
            image = image,
            url = url,
            containerExtension = ext,
            status = DownloadRecord.STATUS_QUEUED,
            filePath = File(downloadsDir, "$id.$ext").absolutePath,
            addedAt = System.currentTimeMillis(),
        )
        _records.update { it + record }
        persist()
        ensureWorker()
        return record
    }

    fun pause(id: String) {
        pausedIds.add(id)
        _records.update { list ->
            list.map {
                if (it.id == id && (it.status == DownloadRecord.STATUS_QUEUED || it.status == DownloadRecord.STATUS_DOWNLOADING)) {
                    it.copy(status = DownloadRecord.STATUS_PAUSED)
                } else it
            }
        }
        persist()
    }

    fun resume(id: String) {
        pausedIds.remove(id)
        _records.update { list ->
            list.map {
                if (it.id == id && (it.status == DownloadRecord.STATUS_PAUSED || it.status == DownloadRecord.STATUS_FAILED)) {
                    it.copy(status = DownloadRecord.STATUS_QUEUED, error = "")
                } else it
            }
        }
        persist()
        ensureWorker()
    }

    fun retry(id: String) = resume(id)

    fun delete(id: String) {
        deletedIds.add(id)
        pausedIds.add(id)
        val record = _records.value.firstOrNull { it.id == id }
        _records.update { list -> list.filterNot { it.id == id } }
        record?.filePath?.takeIf { it.isNotBlank() }?.let { runCatching { File(it).delete() } }
        persist()
    }

    private fun persist() {
        store.saveDownloads(_records.value)
    }

    private fun ensureWorker() {
        synchronized(lock) {
            if (workerJob?.isActive == true) return
            workerJob = scope.launch(Dispatchers.IO) {
                try {
                    runWorker()
                } finally {
                    synchronized(lock) { workerJob = null }
                    if (_records.value.any { it.status == DownloadRecord.STATUS_QUEUED && !pausedIds.contains(it.id) }) {
                        ensureWorker()
                    }
                }
            }
        }
    }

    private suspend fun runWorker() {
        while (true) {
            val next = _records.value.firstOrNull {
                it.status == DownloadRecord.STATUS_QUEUED && !pausedIds.contains(it.id) && !deletedIds.contains(it.id)
            } ?: break
            downloadOne(next)
        }
    }

    private fun downloadOne(record: DownloadRecord) {
        updateRecord(record.id) { it.copy(status = DownloadRecord.STATUS_DOWNLOADING, error = "") }
        val file = File(record.filePath)
        val existingBytes = if (file.exists()) file.length() else 0L
        val requestBuilder = Request.Builder().url(record.url).header("User-Agent", "CLOUDTV-Android/3.0")
        if (existingBytes > 0L) requestBuilder.header("Range", "bytes=$existingBytes-")
        val response = try {
            client.newCall(requestBuilder.build()).execute()
        } catch (e: IOException) {
            failOrPause(record.id, "Network error. Tap retry to resume.")
            return
        }
        response.use { res ->
            val append = existingBytes > 0L && res.code == 206
            if (!res.isSuccessful) {
                failOrPause(record.id, "Provider returned HTTP ${res.code}.")
                return@use
            }
            val body = res.body ?: run {
                failOrPause(record.id, "The provider returned an empty file.")
                return@use
            }
            val contentLength = body.contentLength()
            val total = when {
                res.code == 206 && contentLength > 0 -> existingBytes + contentLength
                contentLength > 0 -> contentLength
                else -> -1L
            }
            updateRecord(record.id, persistNow = true) {
                it.copy(status = DownloadRecord.STATUS_DOWNLOADING, totalBytes = total, bytesDownloaded = if (append) existingBytes else 0L)
            }
            var written = if (append) existingBytes else 0L
            var lastPersist = System.currentTimeMillis()
            var paused = false
            var failed: String? = null
            try {
                FileOutputStream(file, append).use { out ->
                    val buffer = ByteArray(64 * 1024)
                    val input = body.byteStream()
                    while (true) {
                        if (deletedIds.contains(record.id)) break
                        if (pausedIds.contains(record.id)) {
                            paused = true
                            break
                        }
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        written += read
                        val now = System.currentTimeMillis()
                        val shouldPersist = now - lastPersist > 1200
                        if (shouldPersist) lastPersist = now
                        updateRecord(record.id, persistNow = shouldPersist) {
                            it.copy(bytesDownloaded = written, totalBytes = if (total > 0) total else it.totalBytes)
                        }
                    }
                }
            } catch (e: IOException) {
                failed = "Download interrupted. Tap retry to resume."
            }
            if (deletedIds.contains(record.id)) {
                runCatching { file.delete() }
                return@use
            }
            when {
                failed != null -> updateRecord(record.id, persistNow = true) {
                    it.copy(status = DownloadRecord.STATUS_FAILED, bytesDownloaded = written, error = failed ?: "")
                }
                paused -> updateRecord(record.id, persistNow = true) {
                    it.copy(status = DownloadRecord.STATUS_PAUSED, bytesDownloaded = written)
                }
                total > 0 && written >= total -> updateRecord(record.id, persistNow = true) {
                    it.copy(
                        status = DownloadRecord.STATUS_COMPLETED,
                        bytesDownloaded = file.length(),
                        totalBytes = file.length(),
                        error = "",
                    )
                }
                total <= 0 -> updateRecord(record.id, persistNow = true) {
                    it.copy(
                        status = DownloadRecord.STATUS_COMPLETED,
                        bytesDownloaded = file.length(),
                        totalBytes = file.length(),
                        error = "",
                    )
                }
                else -> updateRecord(record.id, persistNow = true) {
                    it.copy(status = DownloadRecord.STATUS_PAUSED, bytesDownloaded = written, error = "Download stopped early. Tap retry to resume.")
                }
            }
        }
    }

    private fun failOrPause(id: String, message: String) {
        updateRecord(id, persistNow = true) { it.copy(status = DownloadRecord.STATUS_FAILED, error = message) }
    }

    private fun updateRecord(id: String, persistNow: Boolean = false, transform: (DownloadRecord) -> DownloadRecord) {
        _records.update { list -> list.map { if (it.id == id) transform(it) else it } }
        if (persistNow) persist()
    }
}
