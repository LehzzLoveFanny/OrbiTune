package app.orbitune.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FavoriteEntity::class,
        HistoryEntity::class,
        PlaylistEntity::class,
        PlaylistTrackEntity::class,
        SearchHistoryEntity::class,
        ListeningStatEntity::class,
        SongMomentEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class OrbiTuneDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun historyDao(): HistoryDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun searchHistoryDao(): SearchHistoryDao
    abstract fun listeningStatDao(): ListeningStatDao
    abstract fun songMomentDao(): SongMomentDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS listening_stats (
                        trackId TEXT NOT NULL,
                        dayKey TEXT NOT NULL,
                        title TEXT NOT NULL,
                        artist TEXT NOT NULL,
                        thumbnailUrl TEXT NOT NULL,
                        durationListenedMs INTEGER NOT NULL,
                        playCount INTEGER NOT NULL,
                        lastPlayedAt INTEGER NOT NULL,
                        PRIMARY KEY(trackId, dayKey)
                    )
                    """.trimIndent(),
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS song_moments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        trackId TEXT NOT NULL,
                        timestampMs INTEGER NOT NULL,
                        label TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent(),
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_song_moments_trackId ON song_moments(trackId)")
            }
        }

        fun create(context: Context): OrbiTuneDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                OrbiTuneDatabase::class.java,
                "orbitune_library.db",
            )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}
