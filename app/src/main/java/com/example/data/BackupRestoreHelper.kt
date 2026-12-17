package com.example.data

import android.content.Context
import android.net.Uri
import com.example.model.ArtistRef
import com.example.model.ArtworkTreatment
import com.example.model.LyricsStyle
import com.example.model.SourceOrigin
import com.example.model.Track
import com.example.ui.theme.AurisPaletteTheme
import com.example.ui.theme.AurisWallpaperPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupSummary(
    val playlistsCount: Int,
    val tracksCount: Int,
    val favouritesCount: Int,
    val settingsUpdated: Boolean,
)

object BackupRestoreHelper {

    suspend fun exportToUri(
        context: Context,
        uri: Uri,
        libraryRepository: LibraryRepository,
        settings: AurisSettings,
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val snapshot = libraryRepository.getBackupSnapshot()
            val root = JSONObject().apply {
                put("version", 1)
                put("app", "Alya Beat")
                put("exportedAtMs", System.currentTimeMillis())

                put(
                    "favourites",
                    JSONArray().apply {
                        snapshot.favourites.forEach { put(trackToJson(it)) }
                    },
                )

                put(
                    "playlists",
                    JSONArray().apply {
                        snapshot.playlists.forEach { pl ->
                            put(
                                JSONObject().apply {
                                    put("id", pl.id)
                                    put("title", pl.title)
                                    put("note", pl.note)
                                    put("createdAtMs", pl.createdAtMs)
                                    put(
                                        "tracks",
                                        JSONArray().apply {
                                            pl.tracks.forEach { put(trackToJson(it)) }
                                        },
                                    )
                                },
                            )
                        }
                    },
                )

                put(
                    "settings",
                    JSONObject().apply {
                        put("themeId", settings.themeId)
                        put("wallpaperPresetId", settings.wallpaperPresetId)
                        put("wallpaperDim", settings.wallpaperDim.toDouble())
                        put("autoMatchWallpaperTheme", settings.autoMatchWallpaperTheme)
                        put("splashAnimationEnabled", settings.splashAnimationEnabled)
                        put("liquidGlass", settings.liquidGlass)
                        put("hapticsEnabled", settings.hapticsEnabled)
                        put("reduceMotion", settings.reduceMotion)
                        put("fullScreen", settings.fullScreen)
                        put("audioQuality", settings.audioQuality)
                        put("dataSaver", settings.dataSaver)
                        put("crossfadeSeconds", settings.crossfadeSeconds)
                        put("timedLyricsEnabled", settings.timedLyricsEnabled)
                        put("romaniseLyrics", settings.romaniseLyrics)
                        put("lyricsStyle", settings.lyricsStyle.name)
                        put("artworkTreatment", settings.artworkTreatment.name)
                        put("studioAudioEnabled", settings.studioAudioEnabled)
                        put("vocalClarityDb", settings.vocalClarityDb.toDouble())
                        put("bassDepthDb", settings.bassDepthDb.toDouble())
                        put("stereoWidth", settings.stereoWidth.toDouble())
                        put("sponsorBlockEnabled", settings.sponsorBlockEnabled)
                        put("volumeBoostDb", settings.volumeBoostDb.toDouble())
                        put("librarySortOrder", settings.librarySortOrder)
                        put("libraryGridView", settings.libraryGridView)
                        put("albumsGridView", settings.albumsGridView)
                    },
                )
            }

            val stream = context.contentResolver.openOutputStream(uri)
                ?: error("Unable to open destination file for backup")
            stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                writer.write(root.toString(2))
                writer.flush()
            }

            BackupSummary(
                playlistsCount = snapshot.playlists.size,
                tracksCount = snapshot.playlists.sumOf { it.tracks.size },
                favouritesCount = snapshot.favourites.size,
                settingsUpdated = true,
            )
        }
    }

    suspend fun restoreFromUri(
        context: Context,
        uri: Uri,
        libraryRepository: LibraryRepository,
        settingsStore: SettingsStore,
    ): Result<BackupSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openInputStream(uri)
                ?: error("Unable to read backup file")
            val rawText = stream.bufferedReader(Charsets.UTF_8).use { it.readText() }.trim()
            if (rawText.isEmpty()) error("Selected backup file is empty")
            val root = JSONObject(rawText)

            val favArr = root.optJSONArray("favourites") ?: JSONArray()
            val favourites = buildList {
                for (i in 0 until favArr.length()) {
                    val obj = favArr.optJSONObject(i) ?: continue
                    jsonToTrack(obj)?.let(::add)
                }
            }

            val plArr = root.optJSONArray("playlists") ?: JSONArray()
            val playlists = buildList {
                for (i in 0 until plArr.length()) {
                    val plObj = plArr.optJSONObject(i) ?: continue
                    val title = plObj.optString("title").trim()
                    if (title.isBlank()) continue
                    val tracksArr = plObj.optJSONArray("tracks") ?: JSONArray()
                    val tracks = buildList {
                        for (j in 0 until tracksArr.length()) {
                            val tObj = tracksArr.optJSONObject(j) ?: continue
                            jsonToTrack(tObj)?.let(::add)
                        }
                    }
                    add(
                        BackupPlaylistData(
                            id = plObj.optString("id").trim(),
                            title = title,
                            note = plObj.optString("note").trim(),
                            createdAtMs = plObj.optLong("createdAtMs", System.currentTimeMillis()),
                            tracks = tracks,
                        ),
                    )
                }
            }

            val (mergedPlaylists, _) = libraryRepository.mergeBackupData(
                playlistsToMerge = playlists,
                favouritesToMerge = favourites,
            )

            val settingsObj = root.optJSONObject("settings")
            var settingsRestored = false
            if (settingsObj != null) {
                settingsStore.update { cur ->
                    val themeId = if (settingsObj.has("themeId")) {
                        AurisPaletteTheme.byId(settingsObj.optString("themeId")).id
                    } else cur.themeId

                    val presetId = if (settingsObj.has("wallpaperPresetId")) {
                        AurisWallpaperPreset.byId(settingsObj.optString("wallpaperPresetId")).id
                    } else cur.wallpaperPresetId

                    val lyricsStyle = if (settingsObj.has("lyricsStyle")) {
                        runCatching { LyricsStyle.valueOf(settingsObj.optString("lyricsStyle")) }
                            .getOrDefault(cur.lyricsStyle)
                    } else cur.lyricsStyle

                    val artworkTreatment = if (settingsObj.has("artworkTreatment")) {
                        runCatching { ArtworkTreatment.valueOf(settingsObj.optString("artworkTreatment")) }
                            .getOrDefault(cur.artworkTreatment)
                    } else cur.artworkTreatment

                    cur.copy(
                        themeId = themeId,
                        wallpaperPresetId = presetId,
                        wallpaperDim = settingsObj.optDouble("wallpaperDim", cur.wallpaperDim.toDouble()).toFloat().coerceIn(0.20f, 0.88f),
                        autoMatchWallpaperTheme = settingsObj.optBoolean("autoMatchWallpaperTheme", cur.autoMatchWallpaperTheme),
                        splashAnimationEnabled = settingsObj.optBoolean("splashAnimationEnabled", cur.splashAnimationEnabled),
                        liquidGlass = settingsObj.optBoolean("liquidGlass", cur.liquidGlass),
                        hapticsEnabled = settingsObj.optBoolean("hapticsEnabled", cur.hapticsEnabled),
                        reduceMotion = settingsObj.optBoolean("reduceMotion", cur.reduceMotion),
                        fullScreen = settingsObj.optBoolean("fullScreen", cur.fullScreen),
                        audioQuality = AurisSettings.normalizeAudioQuality(
                            settingsObj.optString("audioQuality", cur.audioQuality),
                            cur.audioQuality,
                        ),
                        dataSaver = settingsObj.optBoolean("dataSaver", cur.dataSaver),
                        crossfadeSeconds = settingsObj.optInt("crossfadeSeconds", cur.crossfadeSeconds).coerceIn(0, 12),
                        timedLyricsEnabled = settingsObj.optBoolean("timedLyricsEnabled", cur.timedLyricsEnabled),
                        romaniseLyrics = settingsObj.optBoolean("romaniseLyrics", cur.romaniseLyrics),
                        lyricsStyle = lyricsStyle,
                        artworkTreatment = artworkTreatment,
                        studioAudioEnabled = settingsObj.optBoolean("studioAudioEnabled", cur.studioAudioEnabled),
                        vocalClarityDb = settingsObj.optDouble("vocalClarityDb", cur.vocalClarityDb.toDouble()).toFloat().coerceIn(0f, 6f),
                        bassDepthDb = settingsObj.optDouble("bassDepthDb", cur.bassDepthDb.toDouble()).toFloat().coerceIn(0f, 6f),
                        stereoWidth = settingsObj.optDouble("stereoWidth", cur.stereoWidth.toDouble()).toFloat().coerceIn(0f, 1f),
                        sponsorBlockEnabled = settingsObj.optBoolean("sponsorBlockEnabled", cur.sponsorBlockEnabled),
                        volumeBoostDb = settingsObj.optDouble("volumeBoostDb", cur.volumeBoostDb.toDouble()).toFloat().coerceIn(0f, 6f),
                        librarySortOrder = AurisSettings.normalizeLibrarySort(
                            settingsObj.optString("librarySortOrder", cur.librarySortOrder),
                        ),
                        libraryGridView = settingsObj.optBoolean("libraryGridView", cur.libraryGridView),
                        albumsGridView = settingsObj.optBoolean("albumsGridView", cur.albumsGridView),
                    )
                }
                settingsRestored = true
            }

            BackupSummary(
                playlistsCount = mergedPlaylists,
                tracksCount = playlists.sumOf { it.tracks.size },
                favouritesCount = favourites.size,
                settingsUpdated = settingsRestored,
            )
        }
    }

    private fun trackToJson(track: Track): JSONObject = JSONObject().apply {
        put("id", track.id)
        put("title", track.title)
        put(
            "artists",
            JSONArray().apply {
                track.artists.forEach { a ->
                    put(
                        JSONObject().apply {
                            put("id", a.id ?: JSONObject.NULL)
                            put("name", a.name)
                        },
                    )
                }
            },
        )
        put("albumId", track.albumId ?: JSONObject.NULL)
        put("albumTitle", track.albumTitle ?: JSONObject.NULL)
        put("artworkUrl", track.artworkUrl ?: JSONObject.NULL)
        put("durationMs", track.durationMs)
        put("source", track.source.name)
        put("localUri", track.localUri ?: JSONObject.NULL)
        put("localFolder", track.localFolder ?: JSONObject.NULL)
        put("isExplicit", track.isExplicit)
        put("genre", track.genre ?: JSONObject.NULL)
        put("addedAtMs", track.addedAtMs)
    }

    private fun jsonToTrack(obj: JSONObject): Track? {
        val id = obj.optString("id").trim()
        val title = obj.optString("title").trim()
        if (id.isBlank() || title.isBlank()) return null

        val artistsArr = obj.optJSONArray("artists")
        val artists = buildList {
            if (artistsArr != null) {
                for (i in 0 until artistsArr.length()) {
                    val aObj = artistsArr.optJSONObject(i) ?: continue
                    val name = aObj.optString("name").trim()
                    if (name.isNotBlank()) {
                        add(
                            ArtistRef(
                                id = aObj.optString("id").takeIf { it.isNotBlank() && it != "null" },
                                name = name,
                            ),
                        )
                    }
                }
            }
        }.ifEmpty { listOf(ArtistRef(name = "Unknown Artist")) }

        return Track(
            id = id,
            title = title,
            artists = artists,
            albumId = obj.optString("albumId").takeIf { it.isNotBlank() && it != "null" },
            albumTitle = obj.optString("albumTitle").takeIf { it.isNotBlank() && it != "null" },
            artworkUrl = obj.optString("artworkUrl").takeIf { it.isNotBlank() && it != "null" },
            durationMs = obj.optLong("durationMs", 0L),
            source = runCatching { SourceOrigin.valueOf(obj.optString("source")) }.getOrDefault(SourceOrigin.YTMUSIC),
            localUri = obj.optString("localUri").takeIf { it.isNotBlank() && it != "null" },
            localFolder = obj.optString("localFolder").takeIf { it.isNotBlank() && it != "null" },
            isExplicit = obj.optBoolean("isExplicit", false),
            genre = obj.optString("genre").takeIf { it.isNotBlank() && it != "null" },
            addedAtMs = obj.optLong("addedAtMs", 0L),
        )
    }
}
