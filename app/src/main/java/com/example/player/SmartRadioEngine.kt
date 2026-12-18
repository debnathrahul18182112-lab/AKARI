package com.example.player

import android.util.Log
import com.example.model.SearchFilter
import com.example.model.ShelfItem
import com.example.model.SourceOrigin
import com.example.model.Track
import com.example.sources.OriginalTrackMatcher
import com.example.sources.SaavnClient
import com.example.ytmusic.YtMusicClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import java.util.regex.Pattern

enum class TrackLanguage {
    HINDI,
    BENGALI,
    PUNJABI,
    ENGLISH,
    JAPANESE,
    KOREAN,
    TAMIL,
    TELUGU,
    SPANISH,
    UNKNOWN,
}

enum class TrackEra {
    RETRO_CLASSIC,
    NOSTALGIA_2010S,
    NEW_TRENDING,
    UNKNOWN,
}

enum class TrackStyle {
    ROMANTIC_SAD,
    PARTY_DANCE,
    LOFI_CHILL,
    PHONK_BASS,
    ANIME_JPOP,
    RAP_HIPHOP,
    ACOUSTIC_INDIE,
    GENERAL,
}

data class TrackVibeProfile(
    val language: TrackLanguage,
    val era: TrackEra,
    val style: TrackStyle,
    val detectedYear: Int? = null,
) {
    fun differsSignificantlyFrom(other: TrackVibeProfile?): Boolean {
        if (other == null) return false
        val languageChanged = language != TrackLanguage.UNKNOWN &&
            other.language != TrackLanguage.UNKNOWN &&
            language != other.language
        val eraChanged = era != TrackEra.UNKNOWN &&
            other.era != TrackEra.UNKNOWN &&
            era != other.era
        val styleChanged = style != TrackStyle.GENERAL &&
            other.style != TrackStyle.GENERAL &&
            style != other.style
        return languageChanged || eraChanged || styleChanged
    }
}

/**
 * Vibe-, Language-, and Era-aware Autoplay & Smart Radio engine.
 *
 * Infers a seed track's [TrackVibeProfile] (language, release era, mood/style),
 * gathers candidates from JioSaavn recommendations, YouTube Music RDAMVM AutoMix,
 * and targeted `language + era + vibe` search queries, hard-filters mismatched
 * languages whenever compatible candidates exist, penalizes opposite-era jumps,
 * deduplicates already-played session tracks, and prevents >2 consecutive same-artist plays.
 */
class SmartRadioEngine(
    private val ytMusicClient: YtMusicClient,
    private val saavnClient: SaavnClient,
) {
    data class MetadataHint(
        val language: String? = null,
        val year: Int? = null,
        val subtitle: String? = null,
    )

    fun analyzeProfile(track: Track): TrackVibeProfile {
        val hint = metadataHints[track.id]
        val combinedText = buildString {
            append(track.title)
            append(' ')
            append(track.artistText)
            track.albumTitle?.let { append(' ').append(it) }
            track.genre?.let { append(' ').append(it) }
            hint?.subtitle?.let { append(' ').append(it) }
        }
        val lower = combinedText.lowercase()
        val year = hint?.year
            ?: extractYearFromText(hint?.subtitle)
            ?: extractYearFromText(track.albumTitle)
            ?: extractYearFromText(track.title)

        val language = detectLanguage(track, lower, hint?.language)
        val style = detectStyle(track, lower, language)
        val era = detectEra(year, lower)

        return TrackVibeProfile(
            language = language,
            era = era,
            style = style,
            detectedYear = year,
        )
    }

    suspend fun generateAutoplayTracks(
        seedTrack: Track,
        sessionPlayedIds: Set<String> = emptySet(),
        sessionPlayedKeys: Set<String> = emptySet(),
        queueExistingIds: Set<String> = emptySet(),
        limit: Int = 24,
    ): List<Track> = withContext(Dispatchers.IO) {
        val seedProfile = analyzeProfile(seedTrack)
        val targetedQueries = buildTargetedQueries(seedTrack, seedProfile)

        val rawCandidates = withTimeoutOrNull(8_500L) {
            coroutineScope {
                val ytRadioDef = async {
                    runCatching {
                        if (seedTrack.source == SourceOrigin.YTMUSIC &&
                            !com.example.sources.MultiSourceClient.isExternalCatalogId(seedTrack.id)
                        ) {
                            ytMusicClient.upNextRadio(seedTrack.id)
                        } else {
                            val q = OriginalTrackMatcher.cleanSearchQuery(seedTrack.title, seedTrack.artistText)
                                .ifBlank { seedTrack.title }
                            val firstYt = ytMusicClient.search(q, SearchFilter.SONGS)
                                .shelves.flatMap { it.items }
                                .filterIsInstance<ShelfItem.SongItem>()
                                .firstOrNull()?.track
                            if (firstYt != null) ytMusicClient.upNextRadio(firstYt.id) else emptyList()
                        }
                    }.getOrDefault(emptyList())
                }

                val saavnRecoDef = async {
                    runCatching {
                        if (seedTrack.source == SourceOrigin.SAAVN) {
                            saavnClient.recommendations(seedTrack.id)
                        } else {
                            saavnClient.recommendationsByQuery(seedTrack.title, seedTrack.artistText)
                        }
                    }.getOrDefault(emptyList())
                }

                val targetedSaavnDefs = targetedQueries.take(2).map { q ->
                    async {
                        runCatching { saavnClient.searchSongs(q, limit = 14) }.getOrDefault(emptyList())
                    }
                }

                val targetedYtDefs = targetedQueries.take(2).map { q ->
                    async {
                        runCatching {
                            ytMusicClient.search(q, SearchFilter.SONGS)
                                .shelves.flatMap { it.items }
                                .filterIsInstance<ShelfItem.SongItem>()
                                .map { it.track }
                        }.getOrDefault(emptyList())
                    }
                }

                buildList {
                    addAll(ytRadioDef.await())
                    addAll(saavnRecoDef.await())
                    targetedSaavnDefs.forEach { addAll(it.await()) }
                    targetedYtDefs.forEach { addAll(it.await()) }
                }
            }
        }.orEmpty()

        val fallbackArtistsPool = if (rawCandidates.isEmpty()) {
            val q = targetedQueries.firstOrNull()
                ?: OriginalTrackMatcher.extractPrimaryArtist(seedTrack.artistText).ifBlank { seedTrack.title }
            runCatching { saavnClient.searchSongs(q, 16) }.getOrDefault(emptyList())
                .ifEmpty {
                    runCatching {
                        ytMusicClient.search(q, SearchFilter.SONGS)
                            .shelves.flatMap { it.items }
                            .filterIsInstance<ShelfItem.SongItem>()
                            .map { it.track }
                    }.getOrDefault(emptyList())
                }
        } else {
            emptyList()
        }

        val combined = (rawCandidates + fallbackArtistsPool)
        if (combined.isEmpty()) return@withContext emptyList()

        val seenIds = HashSet<String>(sessionPlayedIds.size + queueExistingIds.size + 64).apply {
            add(seedTrack.id)
            addAll(sessionPlayedIds)
            addAll(queueExistingIds)
        }
        val seenKeys = HashSet<String>(sessionPlayedKeys.size + 64).apply {
            add(OriginalTrackMatcher.dedupeKey(seedTrack))
            addAll(sessionPlayedKeys)
        }

        val uniqueFiltered = combined.filter { cand ->
            val durOk = cand.durationMs == 0L || cand.durationMs in 60_000L..780_000L
            val variantOk = !OriginalTrackMatcher.isUnwantedVariant(
                candidateTitle = cand.title,
                candidateArtist = cand.artistText,
                targetTitle = seedTrack.title,
                candidateAlbum = cand.albumTitle,
                candidateSubtitle = metadataHints[cand.id]?.subtitle,
            )
            durOk &&
                variantOk &&
                seenIds.add(cand.id) &&
                seenKeys.add(OriginalTrackMatcher.dedupeKey(cand))
        }

        if (uniqueFiltered.isEmpty()) return@withContext emptyList()

        data class ScoredCandidate(
            val track: Track,
            val profile: TrackVibeProfile,
            val score: Int,
            val languageMismatch: Boolean,
        )

        val scored = uniqueFiltered.map { cand ->
            val candProfile = analyzeProfile(cand)
            var score = 0

            val langMismatch = seedProfile.language != TrackLanguage.UNKNOWN &&
                candProfile.language != TrackLanguage.UNKNOWN &&
                candProfile.language != seedProfile.language

            score += when {
                seedProfile.language != TrackLanguage.UNKNOWN &&
                    candProfile.language == seedProfile.language -> 50
                langMismatch -> -100
                seedProfile.language != TrackLanguage.UNKNOWN &&
                    candProfile.language == TrackLanguage.UNKNOWN -> -10
                else -> 0
            }

            score += when {
                seedProfile.era != TrackEra.UNKNOWN && candProfile.era == seedProfile.era -> 25
                (seedProfile.era == TrackEra.RETRO_CLASSIC && candProfile.era == TrackEra.NEW_TRENDING) ||
                    (seedProfile.era == TrackEra.NEW_TRENDING && candProfile.era == TrackEra.RETRO_CLASSIC) -> -35
                else -> 0
            }

            score += when {
                seedProfile.style != TrackStyle.GENERAL && candProfile.style == seedProfile.style -> 25
                isComplementaryStyle(seedProfile.style, candProfile.style) -> 8
                else -> 0
            }

            // Light boost when primary artist differs cleanly so radio isn't monopolized by covers/reuploads,
            // while still rewarding related artists in the same scene.
            val candSourceBonus = if (cand.source == seedTrack.source) 4 else 0
            val officialBonus = if (OriginalTrackMatcher.officialVocalPriority(cand, cand.title) >= 40) 5 else 0
            score += candSourceBonus + officialBonus

            ScoredCandidate(
                track = cand,
                profile = candProfile,
                score = score,
                languageMismatch = langMismatch,
            )
        }

        val compatible = scored.filterNot { it.languageMismatch }
        val pool = (if (compatible.isNotEmpty()) compatible else scored)
            .sortedByDescending { it.score }

        val finalOrdered = enforceArtistDiversity(
            ranked = pool.map { it.track },
            maxConsecutiveSameArtist = 2,
            limit = limit,
        )

        Log.d(
            TAG,
            "SmartRadio(${seedTrack.title}) -> seed=${seedProfile.language}/${seedProfile.era}/${seedProfile.style}, picked=${finalOrdered.size}/${uniqueFiltered.size}",
        )
        finalOrdered
    }

    private fun enforceArtistDiversity(
        ranked: List<Track>,
        maxConsecutiveSameArtist: Int,
        limit: Int,
    ): List<Track> {
        if (ranked.size <= maxConsecutiveSameArtist) return ranked.take(limit)
        val remaining = ranked.toMutableList()
        val out = ArrayList<Track>(minOf(limit, remaining.size))
        val recentArtists = mutableListOf<String>()

        while (out.size < limit && remaining.isNotEmpty()) {
            val pickIdx = remaining.indexOfFirst { cand ->
                val artistKey = normalizedArtistKey(cand)
                artistKey.isBlank() ||
                    recentArtists.size < maxConsecutiveSameArtist ||
                    !recentArtists.takeLast(maxConsecutiveSameArtist).all { it == artistKey }
            }
            val chosen = if (pickIdx >= 0) {
                remaining.removeAt(pickIdx)
            } else {
                // Only one artist left in pool; take highest-scored item cleanly
                remaining.removeAt(0)
            }
            out.add(chosen)
            val key = normalizedArtistKey(chosen)
            if (key.isNotBlank()) {
                recentArtists.add(key)
                while (recentArtists.size > maxConsecutiveSameArtist) {
                    recentArtists.removeAt(0)
                }
            }
        }
        return out
    }

    private fun normalizedArtistKey(track: Track): String {
        val primary = OriginalTrackMatcher.extractPrimaryArtist(track.artistText)
            .ifBlank { track.primaryArtist?.name ?: track.artistText }
            .lowercase()
            .trim()
        return if (primary == "unknown artist" || primary == "jiosaavn" || primary == "youtube") "" else primary
    }

    private fun buildTargetedQueries(seed: Track, profile: TrackVibeProfile): List<String> {
        val langWord = when (profile.language) {
            TrackLanguage.HINDI -> "hindi"
            TrackLanguage.BENGALI -> "bengali"
            TrackLanguage.PUNJABI -> "punjabi"
            TrackLanguage.ENGLISH -> "english"
            TrackLanguage.JAPANESE -> if (profile.style == TrackStyle.ANIME_JPOP) "anime" else "jpop"
            TrackLanguage.KOREAN -> "kpop"
            TrackLanguage.TAMIL -> "tamil"
            TrackLanguage.TELUGU -> "telugu"
            TrackLanguage.SPANISH -> "latin"
            TrackLanguage.UNKNOWN -> ""
        }
        val eraWord = when (profile.era) {
            TrackEra.RETRO_CLASSIC -> if (profile.detectedYear != null && profile.detectedYear < 1990) "retro classic" else "90s"
            TrackEra.NOSTALGIA_2010S -> "2010s"
            TrackEra.NEW_TRENDING -> "new trending"
            TrackEra.UNKNOWN -> ""
        }
        val styleWord = when (profile.style) {
            TrackStyle.ROMANTIC_SAD -> "romantic hits"
            TrackStyle.PARTY_DANCE -> "party hits"
            TrackStyle.LOFI_CHILL -> "lofi chill songs"
            TrackStyle.PHONK_BASS -> "phonk bass hits"
            TrackStyle.ANIME_JPOP -> "upbeat hits"
            TrackStyle.RAP_HIPHOP -> "hip hop hits"
            TrackStyle.ACOUSTIC_INDIE -> "acoustic indie songs"
            TrackStyle.GENERAL -> "top songs"
        }

        val queries = mutableListOf<String>()
        val combinedMain = listOf(eraWord, langWord, styleWord)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .trim()
        if (combinedMain.isNotBlank()) queries.add(combinedMain)

        val artist = OriginalTrackMatcher.extractPrimaryArtist(seed.artistText)
        if (artist.isNotBlank()) {
            val artistQuery = listOf(artist, langWord, if (profile.style != TrackStyle.GENERAL) styleWord else "hits")
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .trim()
            if (artistQuery.isNotBlank() && !artistQuery.equals(combinedMain, ignoreCase = true)) {
                queries.add(artistQuery)
            }
        }
        if (langWord.isNotBlank() && eraWord.isNotBlank()) {
            val alt = "$eraWord $langWord best songs".trim()
            if (alt !in queries) queries.add(alt)
        }
        return queries.distinct().take(3)
    }

    private fun isComplementaryStyle(a: TrackStyle, b: TrackStyle): Boolean =
        (a == TrackStyle.ROMANTIC_SAD && b == TrackStyle.ACOUSTIC_INDIE) ||
            (a == TrackStyle.ACOUSTIC_INDIE && b == TrackStyle.ROMANTIC_SAD) ||
            (a == TrackStyle.PARTY_DANCE && b == TrackStyle.RAP_HIPHOP) ||
            (a == TrackStyle.RAP_HIPHOP && b == TrackStyle.PARTY_DANCE) ||
            (a == TrackStyle.LOFI_CHILL && b == TrackStyle.ACOUSTIC_INDIE) ||
            (a == TrackStyle.ACOUSTIC_INDIE && b == TrackStyle.LOFI_CHILL)

    private fun detectLanguage(track: Track, lower: String, metaLanguage: String?): TrackLanguage {
        when (metaLanguage?.trim()?.lowercase()) {
            "hindi" -> return TrackLanguage.HINDI
            "bengali", "bangla" -> return TrackLanguage.BENGALI
            "punjabi" -> return TrackLanguage.PUNJABI
            "english" -> return TrackLanguage.ENGLISH
            "japanese" -> return TrackLanguage.JAPANESE
            "korean" -> return TrackLanguage.KOREAN
            "tamil" -> return TrackLanguage.TAMIL
            "telugu" -> return TrackLanguage.TELUGU
            "spanish" -> return TrackLanguage.SPANISH
        }

        // Script detection (strongest signal after explicit API metadata)
        val rawTitleAndArtist = "${track.title} ${track.artistText} ${track.albumTitle.orEmpty()}"
        for (ch in rawTitleAndArtist) {
            when (ch.code) {
                in 0x0980..0x09FF -> return TrackLanguage.BENGALI
                in 0x0900..0x097F -> return TrackLanguage.HINDI
                in 0x0A00..0x0A7F -> return TrackLanguage.PUNJABI
                in 0x0B80..0x0BFF -> return TrackLanguage.TAMIL
                in 0x0C00..0x0C7F -> return TrackLanguage.TELUGU
                in 0x3040..0x30FF -> return TrackLanguage.JAPANESE
                in 0xAC00..0xD7AF, in 0x1100..0x11FF -> return TrackLanguage.KOREAN
            }
        }
        // Hanzi/Kanji + Japanese artist/anime cue
        if (rawTitleAndArtist.any { it.code in 0x4E00..0x9FFF } && ANIME_JP_REGEX.containsMatchIn(lower)) {
            return TrackLanguage.JAPANESE
        }

        if (BENGALI_CUE_REGEX.containsMatchIn(lower)) return TrackLanguage.BENGALI
        if (PUNJABI_CUE_REGEX.containsMatchIn(lower)) return TrackLanguage.PUNJABI
        if (TAMIL_CUE_REGEX.containsMatchIn(lower)) return TrackLanguage.TAMIL
        if (TELUGU_CUE_REGEX.containsMatchIn(lower)) return TrackLanguage.TELUGU
        if (JAPANESE_CUE_REGEX.containsMatchIn(lower)) return TrackLanguage.JAPANESE
        if (KOREAN_CUE_REGEX.containsMatchIn(lower)) return TrackLanguage.KOREAN
        if (HINDI_CUE_REGEX.containsMatchIn(lower)) return TrackLanguage.HINDI
        if (SPANISH_CUE_REGEX.containsMatchIn(lower)) return TrackLanguage.SPANISH
        if (ENGLISH_ARTIST_CUE_REGEX.containsMatchIn(lower)) return TrackLanguage.ENGLISH

        val asciiOnly = rawTitleAndArtist.all { it.code < 128 }
        if (asciiOnly && ENGLISH_FUNCTION_WORD_REGEX.findAll(lower).count() >= 2) {
            return TrackLanguage.ENGLISH
        }
        return TrackLanguage.UNKNOWN
    }

    private fun detectStyle(track: Track, lower: String, language: TrackLanguage): TrackStyle = when {
        PHONK_REGEX.containsMatchIn(lower) -> TrackStyle.PHONK_BASS
        language == TrackLanguage.JAPANESE || ANIME_JP_REGEX.containsMatchIn(lower) -> TrackStyle.ANIME_JPOP
        LOFI_REGEX.containsMatchIn(lower) -> TrackStyle.LOFI_CHILL
        RAP_REGEX.containsMatchIn(lower) -> TrackStyle.RAP_HIPHOP
        PARTY_REGEX.containsMatchIn(lower) -> TrackStyle.PARTY_DANCE
        ACOUSTIC_REGEX.containsMatchIn(lower) -> TrackStyle.ACOUSTIC_INDIE
        ROMANTIC_SAD_REGEX.containsMatchIn(lower) -> TrackStyle.ROMANTIC_SAD
        track.genre?.contains("hip", ignoreCase = true) == true -> TrackStyle.RAP_HIPHOP
        else -> TrackStyle.GENERAL
    }

    private fun detectEra(year: Int?, lower: String): TrackEra {
        if (year != null) {
            return when {
                year < 2005 -> TrackEra.RETRO_CLASSIC
                year <= 2018 -> TrackEra.NOSTALGIA_2010S
                else -> TrackEra.NEW_TRENDING
            }
        }
        return when {
            RETRO_ERA_REGEX.containsMatchIn(lower) -> TrackEra.RETRO_CLASSIC
            NOSTALGIA_ERA_REGEX.containsMatchIn(lower) -> TrackEra.NOSTALGIA_2010S
            NEW_ERA_REGEX.containsMatchIn(lower) -> TrackEra.NEW_TRENDING
            else -> TrackEra.UNKNOWN
        }
    }

    private fun extractYearFromText(text: String?): Int? {
        if (text.isNullOrBlank()) return null
        val matcher = YEAR_PATTERN.matcher(text)
        var found: Int? = null
        while (matcher.find()) {
            val y = matcher.group(1)?.toIntOrNull() ?: continue
            if (y in 1950..2029) found = y
        }
        return found
    }

    companion object {
        private const val TAG = "SmartRadioEngine"
        private val metadataHints = ConcurrentHashMap<String, MetadataHint>()
        private val YEAR_PATTERN = Pattern.compile("\\b(19[5-9]\\d|20[0-2]\\d)\\b")

        fun recordMetadata(
            trackId: String,
            language: String? = null,
            year: Int? = null,
            subtitle: String? = null,
        ) {
            if (trackId.isBlank()) return
            val cleanLang = language?.trim()?.takeIf { it.isNotBlank() }
            val cleanYear = year?.takeIf { it in 1950..2029 }
            val cleanSub = subtitle?.trim()?.takeIf { it.isNotBlank() }
            if (cleanLang == null && cleanYear == null && cleanSub == null) return

            val existing = metadataHints[trackId]
            metadataHints[trackId] = MetadataHint(
                language = cleanLang ?: existing?.language,
                year = cleanYear ?: existing?.year,
                subtitle = cleanSub ?: existing?.subtitle,
            )
            if (metadataHints.size > 4000) {
                val iter = metadataHints.keys.iterator()
                var removed = 0
                while (iter.hasNext() && removed < 1000) {
                    iter.next()
                    iter.remove()
                    removed++
                }
            }
        }

        private val BENGALI_CUE_REGEX = Regex(
            """\b(?:bengali|bangla|anupam\s+roy|rupam\s+islam|fossils|nachiketa|anjan\s+dutt|kabir\s+suman|iman\s+chakraborty|lagnajita|somlata|hemanta\s+mukherjee|rabindra\s*sangeet|nazrul\s*geeti|svf(?:\s+music)?|bhalobasha|valobasha|tomake|bojhena|praktan|baishe\s+srabon|chotushkone|belaseshe|mon\s+majhi|amake\s+amar\s+moto|tumi\s+jaake|poran\s+jai\s+jolia|kolkata|arindom|indraadip\s+dasgupta|srikanto\s+acharya|lopamudra)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val PUNJABI_CUE_REGEX = Regex(
            """\b(?:punjabi|diljit\s+dosanjh|karan\s+aujla|sidhu\s+moose\s*wala|ap\s+dhillon|gurinder\s+gill|shubh|guru\s+randhawa|harrdy\s+sandhu|b\s+praak|jaani|gippy\s+grewal|mankirt\s+aulakh|parmish\s+verma|nimrat\s+khaira|ammy\s+virk|garry\s+sandhu|babbu\s+maan|sharry\s+mann|nooran\s+sisters|jass\s+manak|sunanda\s+sharma|talwiinder|arjan\s+dhillon|prem\s+dhillon|speed\s+records|white\s+hill|bhangra|jatt|gabru|patiala|sohneya|lalkara|pind)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val HINDI_CUE_REGEX = Regex(
            """\b(?:hindi|bollywood|arijit\s+singh|atif\s+aslam|pritam|sonu\s+nigam|shaan|udit\s+narayan|kumar\s+sanu|alka\s+yagnik|lata\s+mangeshkar|kishore\s+kumar|mohammed\s+rafi|asha\s+bhosle|kk|mohit\s+chauhan|vishal[\s-]+shekhar|mithoon|jubin\s+nautiyal|armaan\s+malik|shreya\s+ghoshal|sunidhi\s+chauhan|neha\s+kakkar|badshah|honey\s+singh|sachet[\s-]+parampara|sachin[\s-]+jigar|amit\s+trivedi|salim[\s-]+sulaiman|vishal\s+mishra|anuv\s+jain|prateek\s+kuhad|darshan\s+raval|papon|lucky\s+ali|rahat\s+fateh|nusrat\s+fateh|shankar[\s-]+ehsaan[\s-]+loy|t[\s-]?series|zee\s+music|yash\s+raj|yrf|tips\s+official|sony\s+music\s+india|aashiqui|kesariya|chaleya|kabira|channa\s+mereya|tum\s+hi\s+ho|pyaar|ishq|mohabbat|zindagi|baarishein|sanam|aankhon|dil\s+se|lag\s+ja\s+gale|tera|tere|meri|mere|khwab)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val TAMIL_CUE_REGEX = Regex(
            """\b(?:tamil|anirudh\s+ravichander|ilaiyaraaja|yuvan\s+shankar|harris\s+jayaraj|g\.?v\.?\s+prakash|santhosh\s+narayanan|think\s+music\s+india|sony\s+music\s+south|kollywood)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val TELUGU_CUE_REGEX = Regex(
            """\b(?:telugu|devi\s+sri\s+prasad|thaman\s*s|keeravani|hesham\s+abdul\s+wahab|aditya\s+music|lahari\s+music|tollywood)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val JAPANESE_CUE_REGEX = Regex(
            """\b(?:japanese|j[\s-]?pop|yoasobi|kenshi\s+yonezu|lisa|aimer|ado|radwimps|eve|king\s+gnu|official\s+hige\s+dandism|mrs\.?\s*green\s+apple|vaundy|fujii\s+kaze|creepy\s+nuts|yuki\s+kajiura|hiroyuki\s+sawano|joe\s+hisaishi|kana[\s-]+boon|asian\s+kung[\s-]+fu|bump\s+of\s+chicken|uverworld|yorushika|zutomayo|reona|eir\s+aoi|hikaru\s+utada|suzume|kimi\s+no\s+na\s+wa|shingeki|kimetsu|jujutsu\s+kaisen|chainsaw\s+man|naruto|bleach|tokyo\s+ghoul|oshi\s+no\s+ko|frieren|bocchi)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val KOREAN_CUE_REGEX = Regex(
            """\b(?:korean|k[\s-]?pop|bts|blackpink|newjeans|stray\s+kids|twice|seventeen|exo|jung\s+kook|jungkook|jimin|suga|aespa|le\s+sserafim|enhypen|g[\s-]?idle|ateez|red\s+velvet|taeyeon|bigbang|illit|babymonster)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val SPANISH_CUE_REGEX = Regex(
            """\b(?:reggaeton|español|espanol|bad\s+bunny|karol\s+g|shakira|rosalia|j\s+balvin|daddy\s+yankee|maluma|peso\s+pluma|feid|rauw\s+alejandro|enrique\s+iglesias|luis\s+fonsi)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val ENGLISH_ARTIST_CUE_REGEX = Regex(
            """\b(?:taylor\s+swift|the\s+weeknd|drake|ed\s+sheeran|billie\s+eilish|ariana\s+grande|coldplay|imagine\s+dragons|dua\s+lipa|justin\s+bieber|bruno\s+mars|eminem|kendrick\s+lamar|travis\s+scott|post\s+malone|lana\s+del\s+rey|sabrina\s+carpenter|chappell\s+roan|olivia\s+rodrigo|arctic\s+monkeys|radiohead|queen|beatles|michael\s+jackson|linkin\s+park|alan\s+walker|marshmello|avicii|david\s+guetta|calvin\s+harris|frank\s+ocean|harry\s+styles|shawn\s+mendes|charlie\s+puth|maroon\s+5|nirvana|metallica|green\s+day)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val ENGLISH_FUNCTION_WORD_REGEX = Regex(
            """\b(?:the|you|your|my|love|night|heart|with|without|forever|always|lonely|dancing|midnight|broken|dreams|away|still|when|never|baby|under|stars|lights|eyes|back|home)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val ANIME_JP_REGEX = Regex(
            """\b(?:anime|opening|ending|op\s*\d*|ed\s*\d*|j[\s-]?pop|anisong|vocaloid|yoasobi|lisa|aimer|ado|radwimps|sawano|kajiura|suzume|jujutsu|kimetsu|naruto|bleach|chainsaw|shingeki|oshi\s+no\s+ko|frieren|demon\s+slayer|attack\s+on\s+titan)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val PHONK_REGEX = Regex(
            """\b(?:phonk|drift\s+phonk|brazilian\s+phonk|montagem|memphis|cowbell|slap\s+house|hardstyle)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val LOFI_REGEX = Regex(
            """\b(?:lo[\s-]?fi|chillhop|chill\s+vibes|study\s+beats|sleep|late\s+night|ambient|dreamy)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val RAP_REGEX = Regex(
            """\b(?:rap|hip[\s-]?hop|trap|drill|freestyle|cypher|eminem|kendrick|drake|travis\s+scott|krsna|kr\$na|raftaar|divine|seedhe\s+maut|mc\s+stan|emiway|sidhu\s+moose|karan\s+aujla|badshah|shubh|ap\s+dhillon)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val PARTY_REGEX = Regex(
            """\b(?:party|dance|club|edm|disco|electro|techno|festival|bhangra|item\s+song|upbeat|dj|badtameez|kala\s+chashma|kar\s+gayi\s+chull)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val ACOUSTIC_REGEX = Regex(
            """\b(?:acoustic|unplugged|indie|folk|coke\s+studio|mtv\s+unplugged|anuv\s+jain|prateek\s+kuhad|local\s+train|when\s+chai\s+met\s+toast|anupam\s+roy)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val ROMANTIC_SAD_REGEX = Regex(
            """\b(?:love|romantic|romance|sad|heartbreak|broken|tears|miss\s+you|pyaar|pyar|ishq|mohabbat|dil|judai|bewafa|dard|tanhai|bhalobasha|valobasha|ballad|arijit|atif\s+aslam|mithoon|jubin|shreya\s+ghoshal|armaan\s+malik|darshan\s+raval)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val RETRO_ERA_REGEX = Regex(
            """\b(?:90s|80s|70s|60s|199\d|198\d|197\d|retro|classic|evergreen|old\s+is\s+gold|kishore\s+kumar|lata\s+mangeshkar|mohammed\s+rafi|asha\s+bhosle|kumar\s+sanu|udit\s+narayan|alka\s+yagnik|hemanta\s+mukherjee|mukesh|jagjit\s+singh)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val NOSTALGIA_ERA_REGEX = Regex(
            """\b(?:2000s|2010s|200[5-9]|201[0-8]|aashiqui\s*2|yeh\s+jawaani|emraan\s+hashmi|\bkk\b)\b""",
            RegexOption.IGNORE_CASE,
        )

        private val NEW_ERA_REGEX = Regex(
            """\b(?:2019|202[0-9]|trending|viral|latest)\b""",
            RegexOption.IGNORE_CASE,
        )
    }
}
