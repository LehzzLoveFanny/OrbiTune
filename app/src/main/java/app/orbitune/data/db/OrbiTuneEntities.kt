package app.orbitune.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import app.orbitune.data.model.Track

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val artistId: String?,
    val album: String?,
    val albumId: String?,
    val durationSec: Int,
    val thumbnailUrl: String,
    val isLocal: Boolean,
    val localUri: String?,
    val addedAt: Long,
) {
    fun toTrack(): Track = Track(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        durationSec = durationSec,
        thumbnailUrl = thumbnailUrl,
        isLocal = isLocal,
        localUri = localUri,
    )
}

fun Track.toFavoriteEntity(addedAt: Long = System.currentTimeMillis()): FavoriteEntity =
    FavoriteEntity(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        durationSec = durationSec,
        thumbnailUrl = thumbnailUrl,
        isLocal = isLocal,
        localUri = localUri,
        addedAt = addedAt,
    )

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val artistId: String?,
    val album: String?,
    val albumId: String?,
    val durationSec: Int,
    val thumbnailUrl: String,
    val isLocal: Boolean,
    val localUri: String?,
    val playedAt: Long,
) {
    fun toTrack(): Track = Track(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        durationSec = durationSec,
        thumbnailUrl = thumbnailUrl,
        isLocal = isLocal,
        localUri = localUri,
    )
}

fun Track.toHistoryEntity(playedAt: Long = System.currentTimeMillis()): HistoryEntity =
    HistoryEntity(
        id = id,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        durationSec = durationSec,
        thumbnailUrl = thumbnailUrl,
        isLocal = isLocal,
        localUri = localUri,
        playedAt = playedAt,
    )

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("playlistId")],
)
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackId: String,
    val title: String,
    val artist: String,
    val artistId: String?,
    val album: String?,
    val albumId: String?,
    val durationSec: Int,
    val thumbnailUrl: String,
    val isLocal: Boolean,
    val localUri: String?,
    val position: Int,
    val addedAt: Long,
) {
    fun toTrack(): Track = Track(
        id = trackId,
        title = title,
        artist = artist,
        artistId = artistId,
        album = album,
        albumId = albumId,
        durationSec = durationSec,
        thumbnailUrl = thumbnailUrl,
        isLocal = isLocal,
        localUri = localUri,
    )
}

fun Track.toPlaylistTrackEntity(
    playlistId: Long,
    position: Int,
    addedAt: Long = System.currentTimeMillis(),
): PlaylistTrackEntity = PlaylistTrackEntity(
    playlistId = playlistId,
    trackId = id,
    title = title,
    artist = artist,
    artistId = artistId,
    album = album,
    albumId = albumId,
    durationSec = durationSec,
    thumbnailUrl = thumbnailUrl,
    isLocal = isLocal,
    localUri = localUri,
    position = position,
    addedAt = addedAt,
)

@Entity(tableName = "search_history")
data class SearchHistoryEntity(
    @PrimaryKey val query: String,
    val searchedAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "listening_stats",
    primaryKeys = ["trackId", "dayKey"],
)
data class ListeningStatEntity(
    val trackId: String,
    val dayKey: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String,
    val durationListenedMs: Long,
    val playCount: Int,
    val lastPlayedAt: Long,
)

data class PlaylistSummaryRow(
    val id: Long,
    val name: String,
    val createdAt: Long,
    val trackCount: Int,
    val coverUrl: String?,
)

@Entity(
    tableName = "song_moments",
    indices = [Index("trackId")],
)
data class SongMomentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val trackId: String,
    val timestampMs: Long,
    val label: String,
    val createdAt: Long = System.currentTimeMillis(),
) {
    fun toModel(): app.orbitune.data.model.SongMoment = app.orbitune.data.model.SongMoment(
        id = id,
        trackId = trackId,
        timestampMs = timestampMs,
        label = label,
        createdAt = createdAt,
    )
}

@Entity(tableName = "followed_artists")
data class FollowedArtistEntity(
    @PrimaryKey val artistId: String,
    val name: String,
    val thumbnailUrl: String,
    val subscribers: String?,
    val followedAt: Long = System.currentTimeMillis(),
) {
    fun toModel(): app.orbitune.data.model.FollowedArtist = app.orbitune.data.model.FollowedArtist(
        artistId = artistId,
        name = name,
        thumbnailUrl = thumbnailUrl,
        subscribers = subscribers,
        followedAt = followedAt,
    )
}

fun app.orbitune.data.model.FollowedArtist.toEntity(): FollowedArtistEntity =
    FollowedArtistEntity(
        artistId = artistId,
        name = name,
        thumbnailUrl = thumbnailUrl,
        subscribers = subscribers,
        followedAt = followedAt,
    )
