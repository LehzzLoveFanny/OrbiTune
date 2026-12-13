package app.orbitune.data.db

import app.orbitune.data.model.BackupPlaylist
import app.orbitune.data.model.DailyListeningStat
import app.orbitune.data.model.OrbiTuneBackup
import app.orbitune.data.model.PlaylistUi
import app.orbitune.data.model.RecapUiState
import app.orbitune.data.model.TopArtistStat
import app.orbitune.data.model.TopTrackStat
import app.orbitune.data.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

class LibraryRepository(
    private val db: OrbiTuneDatabase,
) {
    private val favoriteDao = db.favoriteDao()
    private val historyDao = db.historyDao()
    private val playlistDao = db.playlistDao()
    private val searchHistoryDao = db.searchHistoryDao()
    private val listeningStatDao = db.listeningStatDao()
    private val songMomentDao = db.songMomentDao()
    private val followedArtistDao = db.followedArtistDao()

    val favorites: Flow<List<Track>> =
        favoriteDao.observeAll().map { rows -> rows.map { it.toTrack() } }

    val followedArtists: Flow<List<app.orbitune.data.model.FollowedArtist>> =
        followedArtistDao.observeAll().map { rows -> rows.map { it.toModel() } }

    val history: Flow<List<Track>> =
        historyDao.observeRecent().map { rows -> rows.map { it.toTrack() } }

    val playlists: Flow<List<PlaylistUi>> =
        playlistDao.observePlaylists().map { rows ->
            rows.map { row ->
                PlaylistUi(
                    id = row.id,
                    name = row.name,
                    createdAt = row.createdAt,
                    trackCount = row.trackCount,
                    coverUrl = row.coverUrl,
                )
            }
        }

    val searchHistory: Flow<List<String>> =
        searchHistoryDao.observeRecent().map { rows -> rows.map { it.query } }

    val listeningRecap: Flow<RecapUiState> =
        listeningStatDao.observeAll().map { rows ->
            computeRecapState(rows)
        }

    fun observeIsFavorite(trackId: String): Flow<Boolean> =
        favoriteDao.observeIsFavorite(trackId)

    fun observePlaylist(playlistId: Long): Flow<PlaylistEntity?> =
        playlistDao.observePlaylist(playlistId)

    fun observePlaylistTracks(playlistId: Long): Flow<List<Track>> =
        playlistDao.observeTracks(playlistId).map { rows -> rows.map { it.toTrack() } }

    fun observeSongMoments(trackId: String): Flow<List<app.orbitune.data.model.SongMoment>> =
        songMomentDao.observeForTrack(trackId).map { rows -> rows.map { it.toModel() } }

    suspend fun addSongMoment(trackId: String, timestampMs: Long, label: String): Long =
        songMomentDao.insert(
            SongMomentEntity(
                trackId = trackId,
                timestampMs = timestampMs.coerceAtLeast(0L),
                label = label.trim().ifEmpty { "Moment" },
            ),
        )

    suspend fun deleteSongMoment(momentId: Long) {
        songMomentDao.deleteById(momentId)
    }

    suspend fun toggleFavorite(track: Track): Boolean {
        val exists = favoriteDao.isFavorite(track.id)
        if (exists) {
            favoriteDao.deleteById(track.id)
            return false
        } else {
            favoriteDao.upsert(track.toFavoriteEntity())
            return true
        }
    }

    fun observeIsArtistFollowed(artistId: String): Flow<Boolean> =
        followedArtistDao.observeIsFollowed(artistId)

    suspend fun toggleFollowArtist(artist: app.orbitune.data.model.FollowedArtist): Boolean {
        val cleanId = artist.artistId.trim()
        if (cleanId.isBlank()) return false
        val exists = followedArtistDao.isFollowed(cleanId)
        if (exists) {
            followedArtistDao.deleteById(cleanId)
            return false
        } else {
            followedArtistDao.upsert(artist.copy(artistId = cleanId).toEntity())
            return true
        }
    }

    suspend fun followArtist(artist: app.orbitune.data.model.FollowedArtist) {
        val cleanId = artist.artistId.trim()
        if (cleanId.isNotBlank()) {
            followedArtistDao.upsert(artist.copy(artistId = cleanId).toEntity())
        }
    }

    suspend fun unfollowArtist(artistId: String) {
        followedArtistDao.deleteById(artistId)
    }

    suspend fun recordHistory(track: Track) {
        historyDao.upsert(track.toHistoryEntity())
        recordListeningSlice(track = track, deltaMs = 0L, incrementPlay = true)
    }

    suspend fun recordListeningSlice(
        track: Track,
        deltaMs: Long,
        incrementPlay: Boolean = false,
        dayKey: String = LocalDate.now().toString(),
    ) {
        val existing = listeningStatDao.getForTrackAndDay(track.id, dayKey)
        val now = System.currentTimeMillis()
        val updated = if (existing == null) {
            ListeningStatEntity(
                trackId = track.id,
                dayKey = dayKey,
                title = track.title,
                artist = track.artist,
                thumbnailUrl = track.thumbnailUrl,
                durationListenedMs = deltaMs.coerceAtLeast(0L),
                playCount = if (incrementPlay) 1 else 0,
                lastPlayedAt = now,
            )
        } else {
            existing.copy(
                title = track.title.ifBlank { existing.title },
                artist = track.artist.ifBlank { existing.artist },
                thumbnailUrl = track.thumbnailUrl.ifBlank { existing.thumbnailUrl },
                durationListenedMs = existing.durationListenedMs + deltaMs.coerceAtLeast(0L),
                playCount = existing.playCount + if (incrementPlay) 1 else 0,
                lastPlayedAt = now,
            )
        }
        listeningStatDao.upsert(updated)
    }

    suspend fun clearListeningStats() {
        listeningStatDao.clearAll()
    }

    suspend fun clearHistory() {
        historyDao.clearAll()
    }

    suspend fun createPlaylist(name: String): Long {
        val clean = name.trim().ifEmpty { "Playlist Baru" }
        return playlistDao.insertPlaylist(PlaylistEntity(name = clean))
    }

    suspend fun renamePlaylist(playlistId: Long, name: String) {
        val clean = name.trim()
        if (clean.isNotEmpty()) {
            playlistDao.renamePlaylist(playlistId, clean)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        playlistDao.deletePlaylist(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, track: Track) {
        val pos = playlistDao.nextPosition(playlistId)
        playlistDao.upsertTrack(track.toPlaylistTrackEntity(playlistId, pos))
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        playlistDao.removeTrack(playlistId, trackId)
        val remaining = playlistDao.getTracks(playlistId)
        playlistDao.reorderTracks(playlistId, remaining.map { it.trackId })
    }

    suspend fun moveTrackInPlaylist(playlistId: Long, fromIndex: Int, toIndex: Int) {
        val items = playlistDao.getTracks(playlistId).toMutableList()
        if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) return
        val moved = items.removeAt(fromIndex)
        items.add(toIndex, moved)
        playlistDao.reorderTracks(playlistId, items.map { it.trackId })
    }

    suspend fun cleanupDuplicates(): Int {
        var removed = 0
        val favs = favoriteDao.getAll()
        val seenFavKeys = HashSet<String>()
        for (fav in favs) {
            val key = normalizedTrackKey(fav.title, fav.artist)
            if (!seenFavKeys.add(key)) {
                favoriteDao.deleteById(fav.id)
                removed++
            }
        }
        val allPlaylists = playlistDao.getAllPlaylists()
        for (pl in allPlaylists) {
            val tracks = playlistDao.getTracks(pl.id)
            val seenPlKeys = HashSet<String>()
            val keptIds = ArrayList<String>(tracks.size)
            for (item in tracks) {
                val key = normalizedTrackKey(item.title, item.artist)
                if (seenPlKeys.add(key)) {
                    keptIds.add(item.trackId)
                } else {
                    playlistDao.removeTrack(pl.id, item.trackId)
                    removed++
                }
            }
            if (keptIds.size != tracks.size && keptIds.isNotEmpty()) {
                playlistDao.reorderTracks(pl.id, keptIds)
            }
        }
        return removed
    }

    private fun normalizedTrackKey(title: String, artist: String): String =
        "${title.trim().lowercase()}::${artist.trim().lowercase()}"

    suspend fun addSearchQuery(query: String) {
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            searchHistoryDao.upsert(SearchHistoryEntity(query = clean))
        }
    }

    suspend fun deleteSearchQuery(query: String) {
        searchHistoryDao.delete(query)
    }

    suspend fun clearSearchHistory() {
        searchHistoryDao.clearAll()
    }

    suspend fun createBackupSnapshot(): OrbiTuneBackup {
        val favs = favoriteDao.getAll().map { it.toTrack() }
        val hist = historyDao.getAll().map { it.toTrack() }
        val search = searchHistoryDao.getAll().map { it.query }
        val followed = followedArtistDao.getAll().map { it.toModel() }
        val pls = playlistDao.getAllPlaylists().map { pl ->
            val tracks = playlistDao.getTracks(pl.id).map { it.toTrack() }
            BackupPlaylist(name = pl.name, createdAt = pl.createdAt, tracks = tracks)
        }
        return OrbiTuneBackup(
            favorites = favs,
            history = hist,
            playlists = pls,
            searchHistory = search,
            followedArtists = followed,
        )
    }

    suspend fun restoreBackup(backup: OrbiTuneBackup, merge: Boolean) {
        if (!merge) {
            favoriteDao.clearAll()
            historyDao.clearAll()
            playlistDao.clearAll()
            searchHistoryDao.clearAll()
            followedArtistDao.clearAll()
        }
        val baseTime = System.currentTimeMillis()
        backup.favorites.forEachIndexed { idx, track ->
            favoriteDao.upsert(track.toFavoriteEntity(addedAt = baseTime - idx))
        }
        backup.history.forEachIndexed { idx, track ->
            historyDao.upsert(track.toHistoryEntity(playedAt = baseTime - idx))
        }
        backup.searchHistory.forEachIndexed { idx, q ->
            searchHistoryDao.upsert(SearchHistoryEntity(query = q, searchedAt = baseTime - idx))
        }
        backup.followedArtists.forEachIndexed { idx, artist ->
            if (artist.artistId.isNotBlank()) {
                followedArtistDao.upsert(artist.copy(followedAt = artist.followedAt.takeIf { it > 0L } ?: (baseTime - idx)).toEntity())
            }
        }
        backup.playlists.forEach { bpl ->
            val id = playlistDao.insertPlaylist(
                PlaylistEntity(name = bpl.name, createdAt = bpl.createdAt),
            )
            val entities = bpl.tracks.mapIndexed { idx, track ->
                track.toPlaylistTrackEntity(playlistId = id, position = idx)
            }
            playlistDao.upsertTracks(entities)
        }
    }

    companion object {
        fun computeRecapState(
            rows: List<ListeningStatEntity>,
            today: LocalDate = LocalDate.now(),
        ): RecapUiState {
            if (rows.isEmpty()) return RecapUiState()

            val totalMs = rows.sumOf { it.durationListenedMs }
            val totalPlays = rows.sumOf { it.playCount }
            val uniqueTracks = rows.mapTo(HashSet()) { it.trackId }.size

            val topTracks = rows
                .groupBy { it.trackId }
                .values
                .map { group ->
                    val latest = group.maxByOrNull { it.lastPlayedAt } ?: group.first()
                    TopTrackStat(
                        trackId = latest.trackId,
                        title = latest.title,
                        artist = latest.artist,
                        thumbnailUrl = latest.thumbnailUrl,
                        playCount = group.sumOf { it.playCount },
                        totalMs = group.sumOf { it.durationListenedMs },
                    )
                }
                .sortedWith(compareByDescending<TopTrackStat> { it.totalMs }.thenByDescending { it.playCount })
                .take(8)

            val topArtists = rows
                .groupBy { it.artist.trim().ifBlank { "Unknown" } }
                .map { (artistName, group) ->
                    TopArtistStat(
                        artist = artistName,
                        playCount = group.sumOf { it.playCount },
                        totalMs = group.sumOf { it.durationListenedMs },
                        thumbnailUrl = group.firstOrNull { it.thumbnailUrl.isNotBlank() }?.thumbnailUrl.orEmpty(),
                    )
                }
                .sortedWith(compareByDescending<TopArtistStat> { it.totalMs }.thenByDescending { it.playCount })
                .take(6)

            val activeDaySet = rows
                .filter { it.playCount > 0 || it.durationListenedMs > 0L }
                .mapNotNull { runCatching { LocalDate.parse(it.dayKey) }.getOrNull() }
                .toHashSet()

            var streak = 0
            var cursor = if (today in activeDaySet) today else today.minusDays(1)
            while (cursor in activeDaySet) {
                streak++
                cursor = cursor.minusDays(1)
            }

            val dayGroups = rows.groupBy { it.dayKey }
            val locale = Locale.getDefault()
            val weekly = (6 downTo 0).map { offset ->
                val date = today.minusDays(offset.toLong())
                val key = date.toString()
                val dayRows = dayGroups[key].orEmpty()
                DailyListeningStat(
                    dayKey = key,
                    label = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
                    totalMs = dayRows.sumOf { it.durationListenedMs },
                    playCount = dayRows.sumOf { it.playCount },
                )
            }

            return RecapUiState(
                totalListeningMs = totalMs,
                totalPlays = totalPlays,
                uniqueTracks = uniqueTracks,
                activeDaysStreak = streak,
                topTracks = topTracks,
                topArtists = topArtists,
                weeklyBreakdown = weekly,
            )
        }
    }
}
