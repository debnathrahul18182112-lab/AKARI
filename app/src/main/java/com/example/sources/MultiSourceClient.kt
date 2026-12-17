package com.example.sources

import com.example.model.ArtistRef
import com.example.model.Shelf
import com.example.model.ShelfItem
import com.example.model.ShelfStyle
import com.example.model.SourceOrigin
import com.example.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.text.Normalizer
import kotlin.math.abs

/**
 * Original-recording matcher used across YouTube Music, JioSaavn, Deezer,
 * Apple Music, and Spotify link imports.
 *
 * Ensures that when you play or cross-resolve a track, AKARI accepts the
 * genuine original artist's studio recording — rejecting cover singers, karaoke,
 * tribute bands, slowed+reverb, lofi edits, 8D audio, and mismatched artists —
 * while tolerating soundtrack subtitles, feat./ft. variations, punctuation
 * differences, and up to ±25 seconds duration drift.
 */
object OriginalTrackMatcher {
    private val NOISE_PARENS = Regex(
        """\s*[(\[](?:official\s*(?:music\s*)?(?:video|audio|lyric(?:s)?(?:\s*video)?)|lyric(?:s)?(?:\s*video)?|hd|4k|hq|audio|video|full\s*(?:song|audio|video)|from\s*"[^"]*"|from\s*'[^']*'|from\s+[^)\]]+|original\s+motion\s+picture\s+soundtrack|motion\s+picture\s+soundtrack|soundtrack(?:\s+version)?|ost|feat\.?\s*[^)\]]+|ft\.?\s*[^)\]]+|featuring\s+[^)\]]+|with\s+[^)\]]+|remaster(?:ed)?(?:\s*\d{4})?|radio\s*edit|single(?:\s*version)?|album\s*version|film\s*version|deluxe(?:\s*edition)?|bonus\s*track|explicit|clean|hindi|tamil|telugu|punjabi|bengali|malayalam|kannada|marathi|original(?:\s*version)?)(?:\s*[^)\]]*)?[\)\]]""",
        RegexOption.IGNORE_CASE,
    )
    private val TRAILING_FEAT = Regex(
        """\s+\b(?:feat\.?|ft\.?|featuring)\s+[^(\[\-|]+""",
        RegexOption.IGNORE_CASE,
    )
    private val TRAILING_PIPE = Regex("""\s*\|.*$""")
    private val TRAILING_DASH_NOISE = Regex(
        """\s*[-–—]\s*(?:from\s+.*|official.*|lyric.*|audio.*|video.*|full\s*song.*|radio\s*edit.*|single(?:\s*version)?.*|album\s*version.*|film\s*version.*|soundtrack.*|motion\s+picture.*|ost\b.*|remaster(?:ed)?.*|deluxe.*|explicit.*|clean.*|topic|hindi|tamil|telugu|punjabi|bengali|malayalam|kannada|marathi)$""",
        RegexOption.IGNORE_CASE,
    )
    private val COMBINING_MARKS = Regex("""\p{InCombiningDiacriticalMarks}+""")
    private val APOSTROPHES = Regex("""['’`´]""")
    private val NON_ALNUM = Regex("""[^\p{L}\p{N}\s]+""")
    private val WHITESPACE = Regex("""\s+""")
    private val ARTIST_SPLIT = Regex("""(?:\s*(?:,|&|·|•|\||/|\+|;)\s*|\s+(?:feat\.?|ft\.?|featuring|x|with)\s+)""", RegexOption.IGNORE_CASE)

    private val UNWANTED_VARIANT_REGEXES = listOf(
        Regex("""\bkaraoke\b""", RegexOption.IGNORE_CASE),
        Regex("""\btribute\b""", RegexOption.IGNORE_CASE),
        Regex("""\bnightcore\b""", RegexOption.IGNORE_CASE),
        Regex("""\b8d(?:\s+audio)?\b""", RegexOption.IGNORE_CASE),
        Regex("""\bslowed(?:\s*(?:\+|&|and)?\s*reverb)?\b""", RegexOption.IGNORE_CASE),
        Regex("""\breverb\b""", RegexOption.IGNORE_CASE),
        Regex("""\blo[\s-]?fi\b""", RegexOption.IGNORE_CASE),
        Regex("""\bsped\s+up\b""", RegexOption.IGNORE_CASE),
        Regex("""\bringtone\b""", RegexOption.IGNORE_CASE),
        Regex("""\bremix\b""", RegexOption.IGNORE_CASE),
        Regex("""\bmashup\b""", RegexOption.IGNORE_CASE),
        Regex("""\bdj\s+mix\b""", RegexOption.IGNORE_CASE),
        Regex("""\binstrumental\b""", RegexOption.IGNORE_CASE),
        Regex("""\b(?:piano|guitar|violin|flute|acoustic|unplugged|female|male|instrumental)\s+cover\b""", RegexOption.IGNORE_CASE),
        Regex("""\bcover\s+(?:by|version|song)\b""", RegexOption.IGNORE_CASE),
        Regex("""\bcover\b""", RegexOption.IGNORE_CASE),
        Regex("""\bparody\b""", RegexOption.IGNORE_CASE),
        Regex("""\bchipmunk\b""", RegexOption.IGNORE_CASE),
        Regex("""\bbass\s+boosted\b""", RegexOption.IGNORE_CASE),
    )

    private val GENERIC_ARTIST_NAMES = setOf(
        "unknown",
        "unknown artist",
        "various artists",
        "jiosaavn",
        "youtube",
        "youtube music",
        "spotify",
        "akari",
        "auris",
        "alya beat",
        "t-series",
        "t series",
        "tseries",
        "sony music india",
        "sonymusicindia",
        "sony music",
        "sonymusic",
        "zee music company",
        "zeemusiccompany",
        "zee music",
        "saregama",
        "saregama music",
        "saregamamusic",
        "tips official",
        "tips music",
        "tips",
        "yrf",
        "yash raj films",
        "speed records",
        "desi music factory",
        "eros now",
        "svf",
        "svf music",
        "windows",
        "aditya music",
        "lahari music",
        "think music",
        "junglee music",
        "times music",
        "universal music india",
        "warner music india",
        "panoramic music",
    )

    private val STOP_ARTIST_TOKENS = setOf(
        "the", "and", "with", "by", "music", "records", "official", "topic", "vevo", "india", "company", "films", "entertainment",
    )

    private val NOISE_TAIL_PHRASES = Regex(
        """\s*(?:\|\s*(?:spotify|youtube(?:\s*music)?|jiosaavn|amazon\s*music|gaana).*|\s+[-–—]\s*(?:single|ep|topic|spotify|youtube\s*music))$""",
        RegexOption.IGNORE_CASE,
    )

    private fun foldDiacritics(input: String): String =
        Normalizer.normalize(input, Normalizer.Form.NFD).replace(COMBINING_MARKS, "")

    /**
     * Removes noisy video/platform tags such as "(Official Video)", "(Audio)", "(Lyrics)",
     * "| Spotify", "| YouTube Music", and "- Single" while keeping core words intact for search.
     */
    fun stripNoiseTags(raw: String): String = raw
        .trim()
        .replace(NOISE_TAIL_PHRASES, " ")
        .replace(TRAILING_PIPE, " ")
        .replace(NOISE_PARENS, " ")
        .replace(TRAILING_DASH_NOISE, " ")
        .replace(WHITESPACE, " ")
        .trim()

    fun cleanSearchQuery(title: String, artist: String = ""): String {
        val cleanTitle = stripNoiseTags(title).ifBlank { normalizeTitle(title) }
        val cleanArtist = extractPrimaryArtist(artist).ifBlank { stripNoiseTags(artist) }
        return listOf(cleanTitle, cleanArtist)
            .filter {
                it.isNotBlank() &&
                    !it.equals("Unknown Artist", ignoreCase = true) &&
                    !it.equals("YouTube", ignoreCase = true) &&
                    !it.equals("Spotify", ignoreCase = true)
            }
            .joinToString(" ")
            .trim()
    }

    fun normalizeTitle(raw: String): String {
        val cleaned = foldDiacritics(raw)
            .replace(NOISE_TAIL_PHRASES, " ")
            .replace(TRAILING_PIPE, " ")
            .replace(NOISE_PARENS, " ")
            .replace(TRAILING_FEAT, " ")
            .replace(TRAILING_DASH_NOISE, " ")
            .substringBefore(" - Topic")
            .lowercase()
            .replace(APOSTROPHES, "")
            .replace(NON_ALNUM, " ")
            .replace(WHITESPACE, " ")
            .trim()
        return cleaned
    }

    /**
     * Returns the clean primary artist name (strips VEVO/Topic/Official, splits multi-artist/featuring lists,
     * and returns empty string if the credit is a generic record label like T-Series or Sony Music India).
     */
    fun extractPrimaryArtist(rawArtist: String): String {
        val folded = foldDiacritics(rawArtist)
            .replace(" - Topic", "", ignoreCase = true)
            .replace(Regex("""\bvevo\b""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""vevo$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\bofficial\b""", RegexOption.IGNORE_CASE), "")
            .trim()
        if (folded.isBlank()) return ""
        val parts = folded.split(ARTIST_SPLIT).map { it.trim() }.filter { it.isNotBlank() }
        val firstReal = parts.firstOrNull { part ->
            val key = part.lowercase().replace(NON_ALNUM, " ").replace(WHITESPACE, " ").trim()
            val compact = key.replace(" ", "")
            key !in GENERIC_ARTIST_NAMES && compact !in GENERIC_ARTIST_NAMES
        } ?: return ""
        return firstReal
    }

    fun primaryArtistTokens(rawArtist: String): Set<String> {
        val primary = extractPrimaryArtist(rawArtist)
        if (primary.isBlank()) return emptySet()
        return tokenizeArtistString(primary)
    }

    fun extractArtistTokens(rawArtist: String): Set<String> {
        val folded = foldDiacritics(rawArtist)
            .lowercase()
            .replace(" - topic", "")
            .replace(Regex("""vevo\b"""), "")
            .replace("official", "")
            .trim()
        val normalizedFull = folded.replace(NON_ALNUM, " ").replace(WHITESPACE, " ").trim()
        val compactFull = normalizedFull.replace(" ", "")
        if (normalizedFull in GENERIC_ARTIST_NAMES || compactFull in GENERIC_ARTIST_NAMES) return emptySet()

        val parts = folded.split(ARTIST_SPLIT)
            .map { it.trim() }
            .filter { part ->
                val norm = part.replace(NON_ALNUM, " ").replace(WHITESPACE, " ").trim()
                val compact = norm.replace(" ", "")
                norm.isNotBlank() && norm !in GENERIC_ARTIST_NAMES && compact !in GENERIC_ARTIST_NAMES
            }
        if (parts.isEmpty()) return emptySet()
        return parts.flatMap { tokenizeArtistString(it) }.toSet()
    }

    private fun tokenizeArtistString(text: String): Set<String> = text
        .lowercase()
        .replace(APOSTROPHES, "")
        .replace(NON_ALNUM, " ")
        .split(WHITESPACE)
        .map { it.trim() }
        .filter { it.length >= 2 && it !in STOP_ARTIST_TOKENS }
        .toSet()

    fun isUnwantedVariant(candidateTitle: String, candidateArtist: String, targetTitle: String): Boolean {
        val candCombined = "${candidateTitle.lowercase()} ${candidateArtist.lowercase()}"
        val targetLower = targetTitle.lowercase()
        return UNWANTED_VARIANT_REGEXES.any { regex ->
            regex.containsMatchIn(candCombined) && !regex.containsMatchIn(targetLower)
        }
    }

    /**
     * Returns a positive match score (>= 45 means verified original artist & song),
     * or Int.MIN_VALUE when the candidate is a cover, karaoke, 8D, slowed+reverb, lofi, or different artist.
     */
    fun scoreCandidate(
        candidate: Track,
        targetTitle: String,
        targetArtist: String,
        targetDurationMs: Long = 0L,
        allowRelaxedArtist: Boolean = false,
    ): Int {
        if (isUnwantedVariant(candidate.title, candidate.artistText, targetTitle)) {
            return Int.MIN_VALUE
        }

        val normTargetTitle = normalizeTitle(targetTitle)
        val normCandTitle = normalizeTitle(candidate.title)
        if (normTargetTitle.isBlank() || normCandTitle.isBlank()) return Int.MIN_VALUE

        val targetTitleWords = normTargetTitle.split(' ').filter { it.length >= 2 }.toSet()
        val candTitleWords = normCandTitle.split(' ').filter { it.length >= 2 }.toSet()

        val titleScore = when {
            normCandTitle == normTargetTitle -> 72
            normCandTitle.startsWith(normTargetTitle) || normTargetTitle.startsWith(normCandTitle) -> 60
            normCandTitle.contains(normTargetTitle) || normTargetTitle.contains(normCandTitle) -> 50
            targetTitleWords.isNotEmpty() && candTitleWords.isNotEmpty() -> {
                val matched = targetTitleWords.intersect(candTitleWords).size
                val overlapTarget = matched.toFloat() / targetTitleWords.size
                val overlapCand = matched.toFloat() / candTitleWords.size
                val bestOverlap = maxOf(overlapTarget, overlapCand)
                when {
                    overlapTarget >= 0.75f -> 46
                    overlapTarget >= 0.55f || bestOverlap >= 0.75f -> 34
                    overlapTarget >= 0.45f && matched >= 2 -> 24
                    else -> return Int.MIN_VALUE
                }
            }
            else -> return Int.MIN_VALUE
        }

        val primaryTargetTokens = primaryArtistTokens(targetArtist)
        val targetArtistTokens = extractArtistTokens(targetArtist)
        val candArtistTokens = extractArtistTokens(candidate.artistText)
        val candTitleAndArtistTokens = candArtistTokens + extractArtistTokens(candidate.title)

        val artistScore = if (targetArtistTokens.isEmpty() || candArtistTokens.isEmpty()) {
            28
        } else {
            val primaryOverlap = primaryTargetTokens.intersect(candArtistTokens).size
            val exactArtistOverlap = targetArtistTokens.intersect(candArtistTokens).size
            val looseOverlap = targetArtistTokens.intersect(candTitleAndArtistTokens).size
            when {
                primaryTargetTokens.isNotEmpty() && primaryOverlap == primaryTargetTokens.size -> 60
                exactArtistOverlap == targetArtistTokens.size -> 60
                primaryOverlap > 0 -> 50
                exactArtistOverlap > 0 -> 44
                looseOverlap > 0 -> 30
                allowRelaxedArtist && titleScore >= 46 -> 16
                else -> return Int.MIN_VALUE
            }
        }

        var durationScore = 0
        if (targetDurationMs > 20_000L && candidate.durationMs > 20_000L) {
            val diffSec = abs(targetDurationMs - candidate.durationMs) / 1000L
            durationScore = when {
                diffSec <= 8L -> 25
                diffSec <= 25L -> 18
                diffSec <= 45L -> 5
                diffSec <= 75L -> -10
                else -> -45
            }
        } else if (candidate.durationMs in 1L..55_999L && targetDurationMs >= 90_000L) {
            // Reject short previews/ringtones for full songs
            return Int.MIN_VALUE
        }

        val total = titleScore + artistScore + durationScore
        val threshold = if (allowRelaxedArtist) 48 else 56
        return if (total >= threshold) total else Int.MIN_VALUE
    }

    /**
     * Ranks verified candidates from best to worst:
     * 1) Clean title + primary artist studio originals first (zero covers/karaoke/8D/slowed+reverb/lofi).
     * 2) If none matched (e.g., film label vs singer credit mismatch), relaxes only the artist
     *    credit check while STILL strictly blocking covers, karaoke, 8D, slowed+reverb, and lofi.
     */
    fun rankOriginals(
        candidates: List<Track>,
        targetTitle: String,
        targetArtist: String,
        targetDurationMs: Long = 0L,
    ): List<Track> {
        val strict = candidates
            .map { it to scoreCandidate(it, targetTitle, targetArtist, targetDurationMs, allowRelaxedArtist = false) }
            .filter { it.second > Int.MIN_VALUE }
            .sortedByDescending { it.second }
            .map { it.first }
        if (strict.isNotEmpty()) return strict

        return candidates
            .map { it to scoreCandidate(it, targetTitle, targetArtist, targetDurationMs, allowRelaxedArtist = true) }
            .filter { it.second > Int.MIN_VALUE }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    fun pickBestOriginal(
        candidates: List<Track>,
        targetTitle: String,
        targetArtist: String,
        targetDurationMs: Long = 0L,
    ): Track? = rankOriginals(candidates, targetTitle, targetArtist, targetDurationMs).firstOrNull()

    fun dedupeKey(track: Track): String {
        val t = normalizeTitle(track.title)
        if (t.isBlank()) return "id:${track.id}"
        val a = extractArtistTokens(track.artistText).sorted().take(2).joinToString("_")
        return "$t|$a"
    }
}

/**
 * Multi-platform public music catalogue discovery client (Deezer + Apple Music/iTunes).
 * Zero API key, zero login. Supplies worldwide original studio tracks & high-res artwork
 * alongside YouTube Music and JioSaavn, while PlaybackController resolves verified
 * original-artist full streams cleanly.
 */
class MultiSourceClient(private val http: OkHttpClient) {

    suspend fun globalChartShelves(): List<Shelf> = withContext(Dispatchers.IO) {
        coroutineScope {
            val deezerDeferred = async { fetchDeezerGlobalShelf() }
            val appleDeferred = async { fetchAppleTopShelf() }
            listOfNotNull(deezerDeferred.await(), appleDeferred.await())
        }
    }

    suspend fun globalChartShelf(): Shelf? = fetchDeezerGlobalShelf()

    private fun fetchDeezerGlobalShelf(): Shelf? = runCatching {
        val root = getJson("https://api.deezer.com/chart/0/tracks?limit=18") ?: return null
        val arr = root.optJSONArray("data") ?: return null
        val tracks = buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val title = obj.optString("title").trim()
                if (id.isBlank() || title.isBlank()) continue
                val artistObj = obj.optJSONObject("artist")
                val artistName = artistObj?.optString("name")?.trim().orEmpty().ifBlank { "Unknown Artist" }
                val albumObj = obj.optJSONObject("album")
                val albumTitle = albumObj?.optString("title")?.trim()
                val art = (albumObj?.optString("cover_xl")?.ifBlank { null }
                    ?: albumObj?.optString("cover_big")?.ifBlank { null }
                    ?: albumObj?.optString("cover_medium")?.ifBlank { null })
                    ?.replace("http://", "https://")
                val durMs = obj.optLong("duration", 0L) * 1000L
                add(
                    Track(
                        id = "${DEEZER_PREFIX}$id",
                        title = title,
                        artists = listOf(ArtistRef(id = null, name = artistName)),
                        albumTitle = albumTitle,
                        durationMs = durMs,
                        artworkUrl = art,
                        source = SourceOrigin.YTMUSIC,
                    ),
                )
            }
        }
        if (tracks.isEmpty()) return null
        Shelf(
            id = "multisource_global_charts",
            title = "Worldwide Top · Global Charts",
            strapline = "ORIGINAL STUDIO RELEASES · DEEZER & GLOBAL",
            items = tracks.map { ShelfItem.SongItem(it) },
            style = ShelfStyle.CARDS,
        )
    }.getOrNull()

    private fun fetchAppleTopShelf(): Shelf? = runCatching {
        val root = getJson("https://rss.applemarketingtools.com/api/v2/in/music/most-played/16/songs.json")
            ?: getJson("https://rss.applemarketingtools.com/api/v2/us/music/most-played/16/songs.json")
            ?: return null
        val arr = root.optJSONObject("feed")?.optJSONArray("results") ?: return null
        val tracks = buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val title = obj.optString("name").trim()
                val artist = obj.optString("artistName").trim()
                if (id.isBlank() || title.isBlank() || artist.isBlank()) continue
                val art = obj.optString("artworkUrl100")
                    .trim()
                    .replace("100x100bb", "600x600bb")
                    .replace("http://", "https://")
                    .ifBlank { null }
                add(
                    Track(
                        id = "${APPLE_PREFIX}$id",
                        title = title,
                        artists = listOf(ArtistRef(id = null, name = artist)),
                        artworkUrl = art,
                        source = SourceOrigin.YTMUSIC,
                    ),
                )
            }
        }
        if (tracks.isEmpty()) return null
        Shelf(
            id = "multisource_apple_top",
            title = "Top Originals · Apple Music & India",
            strapline = "VERIFIED OFFICIAL RELEASES",
            items = tracks.map { ShelfItem.SongItem(it) },
            style = ShelfStyle.CARDS,
        )
    }.getOrNull()

    suspend fun searchCatalog(query: String, limit: Int = 14): List<Track> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")

        coroutineScope {
            val deezerDeferred = async {
                runCatching {
                    val root = getJson("https://api.deezer.com/search?q=$encoded&limit=$limit") ?: return@runCatching emptyList()
                    val arr = root.optJSONArray("data") ?: return@runCatching emptyList()
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val id = obj.optString("id").trim()
                            val title = obj.optString("title").trim()
                            if (id.isBlank() || title.isBlank()) continue
                            val artistName = obj.optJSONObject("artist")?.optString("name")?.trim().orEmpty().ifBlank { "Unknown Artist" }
                            if (OriginalTrackMatcher.isUnwantedVariant(title, artistName, trimmed)) continue
                            val albumObj = obj.optJSONObject("album")
                            val art = (albumObj?.optString("cover_xl")?.ifBlank { null }
                                ?: albumObj?.optString("cover_big")?.ifBlank { null })
                                ?.replace("http://", "https://")
                            add(
                                Track(
                                    id = "${DEEZER_PREFIX}$id",
                                    title = title,
                                    artists = listOf(ArtistRef(id = null, name = artistName)),
                                    albumTitle = albumObj?.optString("title")?.trim(),
                                    durationMs = obj.optLong("duration", 0L) * 1000L,
                                    artworkUrl = art,
                                    source = SourceOrigin.YTMUSIC,
                                ),
                            )
                        }
                    }
                }.getOrDefault(emptyList())
            }

            val appleDeferred = async {
                runCatching {
                    val root = getJson("https://itunes.apple.com/search?media=music&entity=song&limit=$limit&term=$encoded")
                        ?: return@runCatching emptyList()
                    val arr = root.optJSONArray("results") ?: return@runCatching emptyList()
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val id = obj.optString("trackId").trim()
                            val title = obj.optString("trackName").trim()
                            if (id.isBlank() || title.isBlank()) continue
                            val artistName = obj.optString("artistName").trim().ifBlank { "Unknown Artist" }
                            if (OriginalTrackMatcher.isUnwantedVariant(title, artistName, trimmed)) continue
                            val art = obj.optString("artworkUrl100")
                                .trim()
                                .replace("100x100bb", "600x600bb")
                                .replace("http://", "https://")
                                .ifBlank { null }
                            add(
                                Track(
                                    id = "${APPLE_PREFIX}$id",
                                    title = title,
                                    artists = listOf(ArtistRef(id = null, name = artistName)),
                                    albumTitle = obj.optString("collectionName").trim().ifBlank { null },
                                    durationMs = obj.optLong("trackTimeMillis", 0L),
                                    artworkUrl = art,
                                    source = SourceOrigin.YTMUSIC,
                                ),
                            )
                        }
                    }
                }.getOrDefault(emptyList())
            }

            val seen = HashSet<String>()
            (deezerDeferred.await() + appleDeferred.await())
                .filter { seen.add(OriginalTrackMatcher.dedupeKey(it)) }
                .take(limit)
        }
    }

    private fun getJson(url: String): JSONObject? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
            .header("Accept", "application/json")
            .build()
        http.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty().trim()
            if (body.startsWith("{")) JSONObject(body) else null
        }
    }.getOrNull()

    companion object {
        const val DEEZER_PREFIX = "dz:"
        const val APPLE_PREFIX = "am:"

        fun isExternalCatalogId(trackId: String): Boolean =
            trackId.startsWith(DEEZER_PREFIX) || trackId.startsWith(APPLE_PREFIX)
    }
}
