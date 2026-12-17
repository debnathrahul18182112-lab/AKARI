package com.example.data

import android.content.Context
import androidx.compose.runtime.Immutable
import com.example.BuildConfig
import com.example.model.ArtworkTreatment
import com.example.model.LyricsStyle
import com.example.remote.EclipseRemoteManager
import com.example.ui.theme.AurisPaletteTheme
import com.example.ui.theme.AurisWallpaperPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class SpotifyLinkedEntry(
    val playlistId: String,
    val title: String,
    val url: String,
)

@Immutable
data class AurisSettings(
    val welcomeDone: Boolean = false,
    val listenerName: String = "Rahul Debnath",
    val dataSaver: Boolean = false,
    val crossfadeSeconds: Int = 0,
    val hapticsEnabled: Boolean = true,
    val reduceMotion: Boolean = false,
    val fullScreen: Boolean = false,
    val liquidGlass: Boolean = true,
    val timedLyricsEnabled: Boolean = true,
    val lyricsStyle: LyricsStyle = LyricsStyle.VERSE,
    val romaniseLyrics: Boolean = false,
    val artworkTreatment: ArtworkTreatment = ArtworkTreatment.ORIGINAL,
    val enabledLyricProviders: Set<String> = DEFAULT_LYRIC_PROVIDERS,
    val excludedFolders: Set<String> = emptySet(),
    val addonBaseUrl: String = "",
    val cardMetallicSilver: Boolean = false,
    val spotifyLinks: List<SpotifyLinkedEntry> = emptyList(),
    val themeId: String = AurisPaletteTheme.ALYA_OBSIDIAN.id,
    val fontStyleId: String = "modern",
    // Wallpapers (Built-in presets + Custom Photo Picker)
    val wallpaperPresetId: String = "none",
    val wallpaperPath: String = "",
    val wallpaperDim: Float = 0.58f,
    val autoMatchWallpaperTheme: Boolean = true,
    val splashAnimationEnabled: Boolean = true,
    // Studio Audio & Voice Quality DSP
    val studioAudioEnabled: Boolean = true,
    val vocalClarityDb: Float = 2.0f,
    val bassDepthDb: Float = 1.5f,
    val stereoWidth: Float = 0.28f,
    // Live Remote Config & GitHub In-App Updates
    val githubRepo: String = BuildConfig.GITHUB_REPO,
    val remoteConfigUrl: String = "",
    // Phase 3 Library Sort & Layout Preferences
    val librarySortOrder: String = "title",
    val libraryGridView: Boolean = false,
    val albumsGridView: Boolean = true,
    // Phase 6 Google Account Sign-In
    val googleEmail: String = "",
    val googleDisplayName: String = "",
    val googlePhotoUrl: String = "",
    // Phase 8 Audio Quality ("low", "balanced", "high")
    val audioQuality: String = "high",
    // Phase 9 SponsorBlock non-music auto-skip & Volume Boost (0..6 dB)
    val sponsorBlockEnabled: Boolean = true,
    val volumeBoostDb: Float = 0f,
    // v3.2.repair Unified YouTube Music sync toggle under Google profile
    val ytMusicSyncEnabled: Boolean = false,
) {
    companion object {
        val DEFAULT_LYRIC_PROVIDERS = setOf(
            "lrclib",
            "betterlyrics",
            "lyricsplus",
            "kugou",
            "ytmusic",
            "embedded",
        )

        val VALID_LIBRARY_SORTS = setOf(
            "title",
            "title_desc",
            "artist",
            "recent",
            "duration",
        )

        fun normalizeLibrarySort(id: String?): String =
            if (id != null && id in VALID_LIBRARY_SORTS) id else "title"

        val VALID_AUDIO_QUALITIES = setOf("low", "balanced", "high")

        fun normalizeAudioQuality(id: String?, fallback: String = "high"): String {
            val clean = id?.trim()?.lowercase()
            return if (clean != null && clean in VALID_AUDIO_QUALITIES) clean else {
                val fb = fallback.trim().lowercase()
                if (fb in VALID_AUDIO_QUALITIES) fb else "high"
            }
        }
    }
}

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("auris_settings", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(load())
    val state: StateFlow<AurisSettings> = _state.asStateFlow()

    private fun load(): AurisSettings {
        val savedDataSaver = prefs.getBoolean("data_saver", false)
        val remoteDefaultQuality = AurisSettings.normalizeAudioQuality(
            EclipseRemoteManager.getVar("default_audio_quality", "high"),
            fallback = "high",
        )
        val savedAudioQuality = prefs.getString("audio_quality", null)
        val resolvedAudioQuality = if (savedAudioQuality != null) {
            AurisSettings.normalizeAudioQuality(savedAudioQuality, remoteDefaultQuality)
        } else if (savedDataSaver) {
            "low"
        } else {
            remoteDefaultQuality
        }
        return AurisSettings(
        welcomeDone = prefs.getBoolean("welcome_done", false),
        listenerName = prefs.getString("listener_name", "Rahul Debnath") ?: "Rahul Debnath",
        dataSaver = savedDataSaver,
        crossfadeSeconds = prefs.getInt("crossfade_s", 0).coerceIn(0, 12),
        hapticsEnabled = prefs.getBoolean("haptics", true),
        reduceMotion = prefs.getBoolean("reduce_motion", false),
        fullScreen = prefs.getBoolean("full_screen", false),
        liquidGlass = prefs.getBoolean("liquid_glass", true),
        timedLyricsEnabled = prefs.getBoolean("timed_lyrics", true),
        lyricsStyle = runCatching {
            LyricsStyle.valueOf(prefs.getString("lyrics_style", LyricsStyle.VERSE.name) ?: LyricsStyle.VERSE.name)
        }.getOrDefault(LyricsStyle.VERSE),
        romaniseLyrics = prefs.getBoolean("romanise_lyrics", false),
        artworkTreatment = runCatching {
            ArtworkTreatment.valueOf(
                prefs.getString("artwork_treatment", ArtworkTreatment.ORIGINAL.name)
                    ?: ArtworkTreatment.ORIGINAL.name,
            )
        }.getOrDefault(ArtworkTreatment.ORIGINAL),
        enabledLyricProviders = prefs.getStringSet("lyric_providers", AurisSettings.DEFAULT_LYRIC_PROVIDERS)
            ?: AurisSettings.DEFAULT_LYRIC_PROVIDERS,
        excludedFolders = prefs.getStringSet("excluded_folders", emptySet()) ?: emptySet(),
        addonBaseUrl = prefs.getString("addon_url", "") ?: "",
        cardMetallicSilver = prefs.getBoolean("card_silver", false),
        spotifyLinks = decodeSpotifyLinks(prefs.getStringSet("spotify_links", emptySet()).orEmpty()),
        themeId = AurisPaletteTheme.byId(prefs.getString("theme_id", AurisPaletteTheme.AMOLED_GHOST.id)).id,
        fontStyleId = prefs.getString("font_style_id", "modern") ?: "modern",
        wallpaperPresetId = AurisWallpaperPreset.byId(prefs.getString("wallpaper_preset_id", AurisWallpaperPreset.NONE.id)).id,
        wallpaperPath = prefs.getString("wallpaper_path", "") ?: "",
        wallpaperDim = prefs.getFloat("wallpaper_dim", 0.58f).coerceIn(0.20f, 0.88f),
        autoMatchWallpaperTheme = prefs.getBoolean("auto_match_wallpaper_theme", true),
        splashAnimationEnabled = prefs.getBoolean("splash_animation_enabled", true),
        studioAudioEnabled = prefs.getBoolean("studio_audio_enabled", true),
        vocalClarityDb = prefs.getFloat("vocal_clarity_db", 2.0f).coerceIn(0f, 6f),
        bassDepthDb = prefs.getFloat("bass_depth_db", 1.5f).coerceIn(0f, 6f),
        stereoWidth = prefs.getFloat("stereo_width", 0.28f).coerceIn(0f, 1f),
        githubRepo = prefs.getString("github_repo", BuildConfig.GITHUB_REPO)
            ?.trim()
            ?.takeIf {
                it.isNotBlank() &&
                    !it.equals("eclipse-lab-dev/akari-release", ignoreCase = true) &&
                    !it.equals("eclipse-lab-dev/auris", ignoreCase = true)
            }
            ?: BuildConfig.GITHUB_REPO,
        remoteConfigUrl = prefs.getString("remote_config_url", "") ?: "",
        librarySortOrder = AurisSettings.normalizeLibrarySort(prefs.getString("library_sort_order", "title")),
        libraryGridView = prefs.getBoolean("library_grid_view", false),
        albumsGridView = prefs.getBoolean("albums_grid_view", true),
        googleEmail = prefs.getString("google_email", "") ?: "",
        googleDisplayName = prefs.getString("google_display_name", "") ?: "",
        googlePhotoUrl = prefs.getString("google_photo_url", "") ?: "",
        audioQuality = resolvedAudioQuality,
        sponsorBlockEnabled = prefs.getBoolean("sponsorblock_enabled", true),
        volumeBoostDb = prefs.getFloat("volume_boost_db", 0f).coerceIn(0f, 6f),
        ytMusicSyncEnabled = prefs.getBoolean("yt_music_sync_enabled", false),
    )
    }

    fun update(transform: (AurisSettings) -> AurisSettings) {
        val transformed = transform(_state.value)
        val updated = transformed.copy(
            librarySortOrder = AurisSettings.normalizeLibrarySort(transformed.librarySortOrder),
            audioQuality = AurisSettings.normalizeAudioQuality(transformed.audioQuality),
        )
        _state.value = updated
        prefs.edit()
            .putBoolean("welcome_done", updated.welcomeDone)
            .putString("listener_name", updated.listenerName)
            .putBoolean("data_saver", updated.dataSaver)
            .putInt("crossfade_s", updated.crossfadeSeconds)
            .putBoolean("haptics", updated.hapticsEnabled)
            .putBoolean("reduce_motion", updated.reduceMotion)
            .putBoolean("full_screen", updated.fullScreen)
            .putBoolean("liquid_glass", updated.liquidGlass)
            .putBoolean("timed_lyrics", updated.timedLyricsEnabled)
            .putString("lyrics_style", updated.lyricsStyle.name)
            .putBoolean("romanise_lyrics", updated.romaniseLyrics)
            .putString("artwork_treatment", updated.artworkTreatment.name)
            .putStringSet("lyric_providers", updated.enabledLyricProviders)
            .putStringSet("excluded_folders", updated.excludedFolders)
            .putString("addon_url", updated.addonBaseUrl)
            .putBoolean("card_silver", updated.cardMetallicSilver)
            .putStringSet("spotify_links", encodeSpotifyLinks(updated.spotifyLinks))
            .putString("theme_id", updated.themeId)
            .putString("font_style_id", updated.fontStyleId)
            .putString("wallpaper_preset_id", updated.wallpaperPresetId)
            .putString("wallpaper_path", updated.wallpaperPath)
            .putFloat("wallpaper_dim", updated.wallpaperDim)
            .putBoolean("auto_match_wallpaper_theme", updated.autoMatchWallpaperTheme)
            .putBoolean("splash_animation_enabled", updated.splashAnimationEnabled)
            .putBoolean("studio_audio_enabled", updated.studioAudioEnabled)
            .putFloat("vocal_clarity_db", updated.vocalClarityDb)
            .putFloat("bass_depth_db", updated.bassDepthDb)
            .putFloat("stereo_width", updated.stereoWidth)
            .putString("github_repo", updated.githubRepo)
            .putString("remote_config_url", updated.remoteConfigUrl)
            .putString("library_sort_order", updated.librarySortOrder)
            .putBoolean("library_grid_view", updated.libraryGridView)
            .putBoolean("albums_grid_view", updated.albumsGridView)
            .putString("google_email", updated.googleEmail)
            .putString("google_display_name", updated.googleDisplayName)
            .putString("google_photo_url", updated.googlePhotoUrl)
            .putString("audio_quality", updated.audioQuality)
            .putBoolean("sponsorblock_enabled", updated.sponsorBlockEnabled)
            .putFloat("volume_boost_db", updated.volumeBoostDb.coerceIn(0f, 6f))
            .putBoolean("yt_music_sync_enabled", updated.ytMusicSyncEnabled)
            .apply()
    }

    private fun decodeSpotifyLinks(raw: Set<String>): List<SpotifyLinkedEntry> =
        raw.mapNotNull { line ->
            val parts = line.split("\u001F")
            if (parts.size >= 3) SpotifyLinkedEntry(parts[0], parts[1], parts[2]) else null
        }.sortedBy { it.title.lowercase() }

    private fun encodeSpotifyLinks(entries: List<SpotifyLinkedEntry>): Set<String> =
        entries.map { "${it.playlistId}\u001F${it.title}\u001F${it.url}" }.toSet()

    fun setLastQueueIndex(index: Int) {
        prefs.edit().putInt("last_queue_index", index).apply()
    }

    fun getLastQueueIndex(): Int = prefs.getInt("last_queue_index", 0)
}
