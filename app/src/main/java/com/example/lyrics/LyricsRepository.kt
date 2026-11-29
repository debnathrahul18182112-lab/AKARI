package com.example.lyrics

import android.content.Context
import com.example.model.Track
import com.example.ytmusic.YtMusicClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

/**
 * Multi-provider timed lyrics repository:
 * 1. Disk cache
 * 2. LRCLIB (synced + plain)
 * 3. LyricsPlus / BetterLyrics (word-level / synced)
 * 4. KuGou (synced)
 * 5. YouTube Music plain lyrics fallback
 */
class LyricsRepository(
    context: Context,
    private val http: OkHttpClient,
    private val ytMusic: YtMusicClient,
) {
    private val cacheDir = File(context.cacheDir, "auris_lyrics").apply { mkdirs() }

    suspend fun fetch(
        track: Track,
        enabledProviders: Set<String>,
    ): LyricsDocument? = withContext(Dispatchers.IO) {
        val key = cacheKey(track)
        readCache(key)?.let { return@withContext it }

        val cleanTitle = cleanQuery(track.title)
        val cleanArtist = cleanQuery(track.primaryArtist?.name ?: track.artistText)
        val durationSec = (track.durationMs / 1000L).toInt()

        var bestPlain: LyricsDocument? = null

        if ("lrclib" in enabledProviders) {
            fetchLrclib(cleanTitle, cleanArtist, track.albumTitle, durationSec)?.let { doc ->
                if (doc.isSynced) {
                    writeCache(key, doc)
                    return@withContext doc
                } else {
                    bestPlain = doc
                }
            }
        }

        if ("lyricsplus" in enabledProviders) {
            fetchLyricsPlus(cleanTitle, cleanArtist, durationSec)?.let { doc ->
                if (doc.isSynced) {
                    writeCache(key, doc)
                    return@withContext doc
                } else if (bestPlain == null) {
                    bestPlain = doc
                }
            }
        }

        if ("kugou" in enabledProviders) {
            fetchKuGou(cleanTitle, cleanArtist, track.durationMs)?.let { doc ->
                if (doc.isSynced) {
                    writeCache(key, doc)
                    return@withContext doc
                }
            }
        }

        if (bestPlain != null) {
            writeCache(key, bestPlain!!)
            return@withContext bestPlain
        }

        if ("ytmusic" in enabledProviders && !track.id.startsWith("local_")) {
            ytMusic.ytPlainLyrics(track.id)?.let { text ->
                LrcParser.parsePlain(text, "YouTube Music")?.let { doc ->
                    writeCache(key, doc)
                    return@withContext doc
                }
            }
        }

        null
    }

    private fun fetchLrclib(
        title: String,
        artist: String,
        album: String?,
        durationSec: Int,
    ): LyricsDocument? = runCatching {
        val url = "https://lrclib.net/api/get".toHttpUrl().newBuilder()
            .addQueryParameter("track_name", title)
            .addQueryParameter("artist_name", artist)
            .apply {
                if (!album.isNullOrBlank()) addQueryParameter("album_name", album)
                if (durationSec > 0) addQueryParameter("duration", durationSec.toString())
            }
            .build()
        val req = Request.Builder().url(url).header("User-Agent", "AKARI/${com.example.BuildConfig.VERSION_NAME}").build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val obj = JSONObject(resp.body?.string() ?: return@use null)
            val synced = obj.optString("syncedLyrics")
            if (synced.isNotBlank()) return@use LrcParser.parseLrc(synced, "LRCLIB")
            val plain = obj.optString("plainLyrics")
            if (plain.isNotBlank()) return@use LrcParser.parsePlain(plain, "LRCLIB")
            null
        }
    }.getOrNull() ?: runCatching {
        val searchUrl = "https://lrclib.net/api/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", "$title $artist")
            .build()
        val req = Request.Builder().url(searchUrl).header("User-Agent", "AKARI/${com.example.BuildConfig.VERSION_NAME}").build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val arr = JSONArray(resp.body?.string() ?: return@use null)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val synced = obj.optString("syncedLyrics")
                if (synced.isNotBlank()) return@use LrcParser.parseLrc(synced, "LRCLIB")
            }
            val plain = arr.optJSONObject(0)?.optString("plainLyrics").orEmpty()
            if (plain.isNotBlank()) LrcParser.parsePlain(plain, "LRCLIB") else null
        }
    }.getOrNull()

    private fun fetchLyricsPlus(title: String, artist: String, durationSec: Int): LyricsDocument? =
        runCatching {
            val url = "https://lyricsplus.prjktla.workers.dev/v2/lyrics/get".toHttpUrl().newBuilder()
                .addQueryParameter("title", title)
                .addQueryParameter("artist", artist)
                .apply { if (durationSec > 0) addQueryParameter("duration", durationSec.toString()) }
                .build()
            val req = Request.Builder().url(url).header("User-Agent", "AKARI/${com.example.BuildConfig.VERSION_NAME}").build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val obj = JSONObject(resp.body?.string() ?: return@use null)
                val arr = obj.optJSONArray("lyrics") ?: return@use null
                val lines = buildList {
                    for (i in 0 until arr.length()) {
                        val l = arr.optJSONObject(i) ?: continue
                        val start = l.optLong("time", 0L)
                        val dur = l.optLong("duration", 3000L)
                        val text = l.optString("text")
                        val sylArr = l.optJSONArray("syllabus")
                        val words = buildList {
                            if (sylArr != null) {
                                for (j in 0 until sylArr.length()) {
                                    val s = sylArr.optJSONObject(j) ?: continue
                                    val st = s.optLong("time", start)
                                    val sd = s.optLong("duration", 300L)
                                    val wText = s.optString("text")
                                    if (wText.isNotEmpty()) {
                                        add(LyricWord(wText, st, st + sd.coerceAtLeast(80L)))
                                    }
                                }
                            }
                        }
                        if (text.isNotBlank() || words.isNotEmpty()) {
                            add(
                                LyricLine(
                                    startMs = start,
                                    endMs = start + dur.coerceAtLeast(400L),
                                    text = text.ifBlank { words.joinToString("") { it.text } },
                                    words = words,
                                ),
                            )
                        }
                    }
                }
                if (lines.isEmpty()) null else LyricsDocument(lines, isSynced = true, sourceName = "LyricsPlus")
            }
        }.getOrNull()

    private fun fetchKuGou(title: String, artist: String, durationMs: Long): LyricsDocument? =
        runCatching {
            val searchUrl = "https://lyrics.kugou.com/search".toHttpUrl().newBuilder()
                .addQueryParameter("ver", "1")
                .addQueryParameter("man", "yes")
                .addQueryParameter("client", "mobi")
                .addQueryParameter("keyword", "$artist - $title")
                .apply { if (durationMs > 0) addQueryParameter("duration", durationMs.toString()) }
                .build()
            val searchReq = Request.Builder().url(searchUrl).build()
            val candidate = http.newCall(searchReq).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val obj = JSONObject(resp.body?.string() ?: return@use null)
                obj.optJSONArray("candidates")?.optJSONObject(0)
            } ?: return null

            val id = candidate.optString("id")
            val accessKey = candidate.optString("accesskey")
            if (id.isBlank() || accessKey.isBlank()) return null

            val dlUrl = "https://lyrics.kugou.com/download".toHttpUrl().newBuilder()
                .addQueryParameter("ver", "1")
                .addQueryParameter("client", "pc")
                .addQueryParameter("id", id)
                .addQueryParameter("accesskey", accessKey)
                .addQueryParameter("fmt", "lrc")
                .addQueryParameter("charset", "utf8")
                .build()
            http.newCall(Request.Builder().url(dlUrl).build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val obj = JSONObject(resp.body?.string() ?: return@use null)
                val b64 = obj.optString("content")
                if (b64.isBlank()) return@use null
                val lrc = String(android.util.Base64.decode(b64, android.util.Base64.DEFAULT), Charsets.UTF_8)
                LrcParser.parseLrc(lrc, "KuGou")
            }
        }.getOrNull()

    private fun cleanQuery(raw: String): String =
        raw.replace(Regex("""\s*[\(\[](?:Official|Lyrics|Audio|Video|HD|HQ|Remastered|feat\.|ft\.)[^)\]]*[\)\]]""", RegexOption.IGNORE_CASE), "")
            .trim()

    private fun cacheKey(track: Track): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("${track.id}|${track.title}|${track.artistText}".toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun readCache(key: String): LyricsDocument? = runCatching {
        val file = File(cacheDir, "$key.json")
        if (!file.exists()) return null
        val obj = JSONObject(file.readText())
        val synced = obj.optBoolean("synced", false)
        val source = obj.optString("source", "Cached")
        val arr = obj.optJSONArray("lines") ?: return null
        val lines = buildList {
            for (i in 0 until arr.length()) {
                val l = arr.getJSONObject(i)
                val wArr = l.optJSONArray("words")
                val words = buildList {
                    if (wArr != null) {
                        for (j in 0 until wArr.length()) {
                            val w = wArr.getJSONObject(j)
                            add(LyricWord(w.getString("t"), w.getLong("s"), w.getLong("e")))
                        }
                    }
                }
                add(
                    LyricLine(
                        startMs = l.getLong("s"),
                        endMs = l.getLong("e"),
                        text = l.getString("t"),
                        words = words,
                        isRightAligned = l.optBoolean("r", false),
                    ),
                )
            }
        }
        if (lines.isEmpty()) null else LyricsDocument(lines, synced, source)
    }.getOrNull()

    private fun writeCache(key: String, doc: LyricsDocument) = runCatching {
        val obj = JSONObject().apply {
            put("synced", doc.isSynced)
            put("source", doc.sourceName)
            put(
                "lines",
                JSONArray().apply {
                    for (l in doc.lines) {
                        put(
                            JSONObject().apply {
                                put("s", l.startMs)
                                put("e", l.endMs)
                                put("t", l.text)
                                put("r", l.isRightAligned)
                                if (l.words.isNotEmpty()) {
                                    put(
                                        "words",
                                        JSONArray().apply {
                                            for (w in l.words) {
                                                put(
                                                    JSONObject().apply {
                                                        put("t", w.text)
                                                        put("s", w.startMs)
                                                        put("e", w.endMs)
                                                    },
                                                )
                                            }
                                        },
                                    )
                                }
                            },
                        )
                    }
                },
            )
        }
        File(cacheDir, "$key.json").writeText(obj.toString())
    }
}
