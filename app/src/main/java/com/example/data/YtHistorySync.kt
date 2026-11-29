package com.example.data

import com.example.model.Track
import com.example.ytmusic.YtMusicClient
import com.example.ytmusic.YtWebSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext

data class YtSyncSummary(
    val historyImported: Int,
    val likesImported: Int,
    val newHistoryAdded: Int = historyImported,
)

class YtHistorySync(
    private val accountStore: YtAccountStore,
    private val ytMusicClient: YtMusicClient,
    private val libraryRepository: LibraryRepository,
) {
    suspend fun syncAll(): Result<YtSyncSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val session = YtWebSession.parse(accountStore.cookies.value)
                ?: error("Not signed in to YouTube Music")

            val (historyTracks, likedTracks) = coroutineScope {
                val historyDeferred = async {
                    ytMusicClient.fetchBrowseTracks(
                        browseId = "FEmusic_history",
                        session = session,
                    )
                }
                val likedDeferred = async {
                    ytMusicClient.fetchBrowseTracks(
                        browseId = "FEmusic_liked_videos",
                        session = session,
                    )
                }
                historyDeferred.await() to likedDeferred.await()
            }

            val baseTime = System.currentTimeMillis()
            var newlyAddedHistory = 0
            historyTracks.forEachIndexed { index, track ->
                val added = libraryRepository.recordImportedPlay(
                    track = track,
                    playedAtMs = baseTime - (index * 60_000L),
                )
                if (added) newlyAddedHistory++
            }

            likedTracks.forEach { track ->
                libraryRepository.saveImportedLike(track)
            }

            YtSyncSummary(
                historyImported = historyTracks.size,
                likesImported = likedTracks.size,
                newHistoryAdded = newlyAddedHistory,
            )
        }
    }
}
