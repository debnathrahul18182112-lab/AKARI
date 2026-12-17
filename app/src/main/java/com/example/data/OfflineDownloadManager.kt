package com.example.data

import android.content.Context
import android.net.Uri
import android.os.SystemClock
import com.example.model.ArtistRef
import com.example.model.PlayableStream
import com.example.model.SourceOrigin
import com.example.model.StreamManifest
import com.example.model.Track
import com.example.remote.EclipseRemoteManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

class OfflineDownloadManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val streamResolver: suspend (Track) -> PlayableStream?,
) {
    private val offlineDir = File(context.filesDir, "offline_audio").apply { mkdirs() }
    private val indexFile = File(offlineDir, "index.json")
    private val indexLock = Any()
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _downloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadProgress: StateFlow<Map<String, Float>> = _downloadProgress.asStateFlow()

    private val _downloadedTracks = MutableStateFlow<List<Track>>(emptyList())
    val downloadedTracks: StateFlow<List<Track>> = _downloadedTracks.asStateFlow()

    private val _downloadedIds = MutableStateFlow<Set<String>>(emptySet())
    val downloadedIds: StateFlow<Set<String>> = _downloadedIds.asStateFlow()

    private val _downloadedTotalBytes = MutableStateFlow(0L)
    val downloadedTotalBytes: StateFlow<Long> = _downloadedTotalBytes.asStateFlow()

    init {
        refreshIndexState()
    }

    fun isDownloadsEnabled(): Boolean =
        EclipseRemoteManager.isFeatureEnabled("offline_downloads_enabled", true)

    fun isDownloaded(trackId: String): Boolean = getOfflineFile(trackId) != null

    fun getOfflineFile(trackId: String): File? {
        if (!isDownloadsEnabled()) return null
        val file = File(offlineDir, "${safeTrackId(trackId)}.m4a")
        return file.takeIf { it.exists() && it.isFile && it.length() > MIN_VALID_AUDIO_BYTES }
    }

    fun getTotalBytes(): Long {
        if (!offlineDir.exists()) return 0L
        return offlineDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".m4a") }
            ?.sumOf { it.length() }
            ?: 0L
    }

    fun downloadTrack(
        track: Track,
        onComplete: ((Boolean, String) -> Unit)? = null,
    ) {
        if (!isDownloadsEnabled()) {
            onComplete?.invoke(false, "Offline downloads are currently disabled.")
            return
        }
        if (isDownloaded(track.id)) {
            onComplete?.invoke(true, "\"${track.title}\" is already downloaded.")
            return
        }
        if (activeJobs[track.id]?.isActive == true) {
            onComplete?.invoke(true, "Already downloading \"${track.title}\".")
            return
        }

        val job = scope.launch(Dispatchers.IO) {
            val fileName = "${safeTrackId(track.id)}.m4a"
            val targetFile = File(offlineDir, fileName)
            val partFile = File(offlineDir, "$fileName.part")
            try {
                if (!offlineDir.exists()) offlineDir.mkdirs()
                runCatching { if (partFile.exists()) partFile.delete() }
                _downloadProgress.update { it + (track.id to 0.02f) }

                if (track.source == SourceOrigin.LOCAL && !track.localUri.isNullOrBlank()) {
                    val copied = copyLocalAudio(Uri.parse(track.localUri), partFile)
                    if (!copied) {
                        runCatching { partFile.delete() }
                        _downloadProgress.update { it - track.id }
                        onComplete?.invoke(false, "Could not save local file for offline playback.")
                        return@launch
                    }
                } else {
                    val stream = streamResolver(track)
                    if (stream == null || stream.manifest != StreamManifest.NONE || stream.url.isBlank()) {
                        runCatching { partFile.delete() }
                        _downloadProgress.update { it - track.id }
                        onComplete?.invoke(false, "No downloadable audio stream found for \"${track.title}\".")
                        return@launch
                    }

                    val downloadedOk = downloadUrlToFile(
                        trackId = track.id,
                        stream = stream,
                        partFile = partFile,
                    )
                    if (!downloadedOk || !isActive) {
                        runCatching { partFile.delete() }
                        _downloadProgress.update { it - track.id }
                        onComplete?.invoke(false, "Download failed for \"${track.title}\".")
                        return@launch
                    }
                }

                if (partFile.length() <= MIN_VALID_AUDIO_BYTES) {
                    runCatching { partFile.delete() }
                    _downloadProgress.update { it - track.id }
                    onComplete?.invoke(false, "Downloaded audio file was incomplete.")
                    return@launch
                }

                if (targetFile.exists()) targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }

                upsertTrackMetadata(track, fileName)
                refreshIndexState()
                _downloadProgress.update { it - track.id }
                onComplete?.invoke(true, "Downloaded \"${track.title}\" for offline playback.")
            } catch (_: Exception) {
                runCatching { if (partFile.exists()) partFile.delete() }
                _downloadProgress.update { it - track.id }
                onComplete?.invoke(false, "Download failed for \"${track.title}\".")
            } finally {
                activeJobs.remove(track.id)
            }
        }
        activeJobs[track.id] = job
    }

    fun deleteDownload(trackId: String) {
        activeJobs.remove(trackId)?.cancel()
        _downloadProgress.update { it - trackId }
        scope.launch(Dispatchers.IO) {
            val file = File(offlineDir, "${safeTrackId(trackId)}.m4a")
            val part = File(offlineDir, "${safeTrackId(trackId)}.m4a.part")
            runCatching { if (file.exists()) file.delete() }
            runCatching { if (part.exists()) part.delete() }
            removeTrackMetadata(trackId)
            refreshIndexState()
        }
    }

    fun clearAllDownloads() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        _downloadProgress.value = emptyMap()
        scope.launch(Dispatchers.IO) {
            synchronized(indexLock) {
                offlineDir.listFiles()?.forEach { f ->
                    runCatching { f.delete() }
                }
                if (!offlineDir.exists()) offlineDir.mkdirs()
                runCatching { indexFile.writeText("[]") }
            }
            refreshIndexState()
        }
    }

    private fun copyLocalAudio(uri: Uri, dest: File): Boolean = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                input.copyTo(output)
                output.flush()
            }
            true
        } ?: false
    }.getOrDefault(false)

    private fun downloadUrlToFile(
        trackId: String,
        stream: PlayableStream,
        partFile: File,
    ): Boolean {
        var conn: HttpURLConnection? = null
        try {
            val opened = openConnectionFollowingRedirects(stream.url, stream.headers)
            conn = opened.first
            val code = opened.second
            if (code !in 200..299) return false

            val totalBytes = conn.contentLengthLong.coerceAtLeast(0L)
            val buffer = ByteArray(16 * 1024)
            var downloadedBytes = 0L
            var lastProgressEmitMs = 0L

            BufferedInputStream(conn.inputStream).use { input ->
                FileOutputStream(partFile).use { output ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloadedBytes += read

                        val now = SystemClock.elapsedRealtime()
                        if (now - lastProgressEmitMs >= 100L) {
                            lastProgressEmitMs = now
                            val fraction = if (totalBytes > 0L) {
                                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0.02f, 0.98f)
                            } else {
                                0.5f
                            }
                            _downloadProgress.update { current ->
                                if (trackId in current) current + (trackId to fraction) else current
                            }
                        }
                    }
                    output.flush()
                }
            }
            return downloadedBytes > MIN_VALID_AUDIO_BYTES
        } finally {
            conn?.disconnect()
        }
    }

    private fun openConnectionFollowingRedirects(
        startUrl: String,
        headers: Map<String, String>,
    ): Pair<HttpURLConnection, Int> {
        var currentUrl = startUrl
        var redirects = 0
        while (redirects < 5) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 30_000
                requestMethod = "GET"
                val ua = headers.entries.firstOrNull { it.key.equals("User-Agent", ignoreCase = true) }?.value
                    ?: DEFAULT_USER_AGENT
                setRequestProperty("User-Agent", ua)
                headers.forEach { (k, v) ->
                    if (!k.equals("User-Agent", ignoreCase = true)) {
                        setRequestProperty(k, v)
                    }
                }
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IllegalStateException("Redirect missing location")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
            } else {
                return conn to code
            }
        }
        throw IllegalStateException("Too many redirects while downloading audio")
    }

    private fun upsertTrackMetadata(track: Track, fileName: String) {
        synchronized(indexLock) {
            val arr = readIndexArrayLocked()
            val updated = JSONArray()
            val now = System.currentTimeMillis()
            val newObj = trackToJson(track, fileName, now)
            var replaced = false
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (obj.optString("id") == track.id) {
                    if (!replaced) {
                        updated.put(newObj)
                        replaced = true
                    }
                } else {
                    updated.put(obj)
                }
            }
            if (!replaced) {
                // Prepend newest download first
                val prepended = JSONArray()
                prepended.put(newObj)
                for (i in 0 until updated.length()) {
                    prepended.put(updated.get(i))
                }
                writeIndexArrayLocked(prepended)
            } else {
                writeIndexArrayLocked(updated)
            }
        }
    }

    private fun removeTrackMetadata(trackId: String) {
        synchronized(indexLock) {
            val arr = readIndexArrayLocked()
            val updated = JSONArray()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (obj.optString("id") != trackId) {
                    updated.put(obj)
                }
            }
            writeIndexArrayLocked(updated)
        }
    }

    private fun refreshIndexState() {
        val list = synchronized(indexLock) {
            val arr = readIndexArrayLocked()
            val validTracks = mutableListOf<Track>()
            val cleaned = JSONArray()
            var changed = false
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isBlank()) {
                    changed = true
                    continue
                }
                val fileName = obj.optString("fileName").ifBlank { "${safeTrackId(id)}.m4a" }
                val file = File(offlineDir, fileName)
                if (file.exists() && file.length() > MIN_VALID_AUDIO_BYTES) {
                    cleaned.put(obj)
                    validTracks.add(jsonToTrack(obj))
                } else {
                    changed = true
                }
            }
            if (changed) {
                writeIndexArrayLocked(cleaned)
            }
            validTracks
        }
        _downloadedTracks.value = list
        _downloadedIds.value = list.map { it.id }.toSet()
        _downloadedTotalBytes.value = getTotalBytes()
    }

    private fun readIndexArrayLocked(): JSONArray {
        if (!indexFile.exists()) return JSONArray()
        return runCatching {
            val raw = indexFile.readText().trim()
            if (raw.isEmpty()) JSONArray() else JSONArray(raw)
        }.getOrElse { JSONArray() }
    }

    private fun writeIndexArrayLocked(array: JSONArray) {
        runCatching {
            if (!offlineDir.exists()) offlineDir.mkdirs()
            indexFile.writeText(array.toString())
        }
    }

    private fun safeTrackId(trackId: String): String {
        val sanitized = trackId.replace(SAFE_ID_REGEX, "_").trim('_')
        return if (sanitized.isBlank() || sanitized.length > 72) {
            val prefix = sanitized.take(48).ifBlank { "track" }
            val hash = trackId.hashCode().toUInt().toString(16)
            "${prefix}_$hash"
        } else {
            sanitized
        }
    }

    private fun trackToJson(track: Track, fileName: String, downloadedAtMs: Long): JSONObject {
        val artistsArr = JSONArray()
        track.artists.forEach { a ->
            artistsArr.put(
                JSONObject().apply {
                    put("id", a.id ?: JSONObject.NULL)
                    put("name", a.name)
                },
            )
        }
        return JSONObject().apply {
            put("id", track.id)
            put("title", track.title)
            put("artists", artistsArr)
            put("albumId", track.albumId ?: JSONObject.NULL)
            put("albumTitle", track.albumTitle ?: JSONObject.NULL)
            put("artworkUrl", track.artworkUrl ?: JSONObject.NULL)
            put("durationMs", track.durationMs)
            put("source", track.source.name)
            put("isExplicit", track.isExplicit)
            put("genre", track.genre ?: JSONObject.NULL)
            put("addedAtMs", if (track.addedAtMs > 0L) track.addedAtMs else downloadedAtMs)
            put("downloadedAtMs", downloadedAtMs)
            put("fileName", fileName)
        }
    }

    private fun jsonToTrack(obj: JSONObject): Track {
        val artistsArr = obj.optJSONArray("artists")
        val artists = buildList {
            if (artistsArr != null) {
                for (i in 0 until artistsArr.length()) {
                    val item = artistsArr.optJSONObject(i) ?: continue
                    val name = item.optString("name").trim()
                    if (name.isNotBlank()) {
                        add(
                            ArtistRef(
                                id = item.optString("id").takeIf { it.isNotBlank() && it != "null" },
                                name = name,
                            ),
                        )
                    }
                }
            }
        }.ifEmpty { listOf(ArtistRef(name = "Unknown Artist")) }

        return Track(
            id = obj.optString("id"),
            title = obj.optString("title").ifBlank { "Untitled" },
            artists = artists,
            albumId = obj.optString("albumId").takeIf { it.isNotBlank() && it != "null" },
            albumTitle = obj.optString("albumTitle").takeIf { it.isNotBlank() && it != "null" },
            artworkUrl = obj.optString("artworkUrl").takeIf { it.isNotBlank() && it != "null" },
            durationMs = obj.optLong("durationMs", 0L),
            source = runCatching { SourceOrigin.valueOf(obj.optString("source")) }.getOrDefault(SourceOrigin.YTMUSIC),
            isExplicit = obj.optBoolean("isExplicit", false),
            genre = obj.optString("genre").takeIf { it.isNotBlank() && it != "null" },
            addedAtMs = obj.optLong("addedAtMs", 0L),
        )
    }

    private companion object {
        const val MIN_VALID_AUDIO_BYTES = 1024L
        const val DEFAULT_USER_AGENT = "AlyaBeat/3.1 (Android)"
        val SAFE_ID_REGEX = Regex("[^A-Za-z0-9._-]")
    }
}
