package com.example.sources

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.example.model.ArtistRef
import com.example.model.FolderSummary
import com.example.model.SourceOrigin
import com.example.model.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LocalAudioSource(private val context: Context) {

    fun requiredPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, requiredPermission()) == PackageManager.PERMISSION_GRANTED

    suspend fun scanTracks(excludedFolders: Set<String> = emptySet()): List<Track> =
        withContext(Dispatchers.IO) {
            if (!hasPermission()) return@withContext emptyList()
            runCatching {
                val projection = buildList {
                    add(MediaStore.Audio.Media._ID)
                    add(MediaStore.Audio.Media.TITLE)
                    add(MediaStore.Audio.Media.ARTIST)
                    add(MediaStore.Audio.Media.ALBUM)
                    add(MediaStore.Audio.Media.ALBUM_ID)
                    add(MediaStore.Audio.Media.DURATION)
                    add(MediaStore.Audio.Media.DATE_ADDED)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        add(MediaStore.Audio.Media.GENRE)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        add(MediaStore.Audio.Media.RELATIVE_PATH)
                    } else {
                        @Suppress("DEPRECATION")
                        add(MediaStore.Audio.Media.DATA)
                    }
                }.toTypedArray()

                val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 5000"
                val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"
                val tracks = mutableListOf<Track>()

                context.contentResolver.query(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    projection,
                    selection,
                    null,
                    sortOrder,
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                    val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                    val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                    val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                    val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                    val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                    val addedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
                    val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
                    } else {
                        -1
                    }
                    val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                    } else {
                        @Suppress("DEPRECATION")
                        cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                    }

                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idCol)
                        val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Untitled"
                        val artist = cursor.getString(artistCol)
                            ?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Unknown Artist"
                        val album = cursor.getString(albumCol)
                            ?.takeIf { it.isNotBlank() && it != "<unknown>" }
                        val albumId = cursor.getLong(albumIdCol)
                        val duration = cursor.getLong(durCol)
                        val addedAtMs = if (addedCol >= 0) cursor.getLong(addedCol).coerceAtLeast(0L) * 1000L else 0L
                        val genre = if (genreCol >= 0) {
                            cursor.getString(genreCol)
                                ?.trim()
                                ?.takeIf { it.isNotBlank() && !it.equals("<unknown>", ignoreCase = true) }
                        } else {
                            null
                        }
                        val rawPath = if (pathCol >= 0) cursor.getString(pathCol).orEmpty() else ""
                        val folder = normalizeFolder(rawPath)

                        if (folder in excludedFolders) continue

                        val contentUri = ContentUris.withAppendedId(
                            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                            id,
                        )
                        val albumArtUri = if (albumId > 0L) {
                            ContentUris.withAppendedId(
                                Uri.parse("content://media/external/audio/albumart"),
                                albumId,
                            ).toString()
                        } else {
                            null
                        }

                        tracks.add(
                            Track(
                                id = "local_$id",
                                title = title,
                                artists = listOf(ArtistRef(null, artist)),
                                albumId = if (albumId > 0L) "local_alb_$albumId" else null,
                                albumTitle = album,
                                artworkUrl = albumArtUri,
                                durationMs = duration,
                                source = SourceOrigin.LOCAL,
                                localUri = contentUri.toString(),
                                localFolder = folder,
                                genre = genre,
                                addedAtMs = addedAtMs,
                            ),
                        )
                    }
                }
                tracks
            }.getOrDefault(emptyList())
        }

    suspend fun scanFolders(excludedFolders: Set<String>): List<FolderSummary> =
        withContext(Dispatchers.IO) {
            val all = scanTracks(excludedFolders = emptySet())
            all.groupBy { it.localFolder ?: "Music" }
                .map { (path, list) ->
                    FolderSummary(
                        path = path,
                        displayName = path.trimEnd('/').substringAfterLast('/').ifBlank { "Music" },
                        trackCount = list.size,
                        included = path !in excludedFolders,
                    )
                }
                .sortedByDescending { it.trackCount }
        }

    private fun normalizeFolder(raw: String): String {
        if (raw.isBlank()) return "Music"
        val clean = raw.trimEnd('/')
        return if (clean.contains(".")) {
            clean.substringBeforeLast('/', "Music")
        } else {
            clean
        }
    }
}
