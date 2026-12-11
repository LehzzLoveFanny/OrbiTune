package app.orbitune.data.backup

import android.content.Context
import android.net.Uri
import app.orbitune.data.db.LibraryRepository
import app.orbitune.data.model.OrbiTuneBackup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class BackupManager(
    private val context: Context,
    private val libraryRepository: LibraryRepository,
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun exportToUri(
        uri: Uri,
        openDestError: String = "Gagal membuka berkas tujuan",
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val snapshot = libraryRepository.createBackupSnapshot()
            val payload = json.encodeToString(snapshot)
            context.contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(payload.toByteArray(Charsets.UTF_8))
                stream.flush()
            } ?: error(openDestError)
            snapshot.favorites.size + snapshot.playlists.size + snapshot.history.size
        }
    }

    suspend fun importFromUri(
        uri: Uri,
        merge: Boolean = true,
        readError: String = "Gagal membaca berkas cadangan",
    ): Result<OrbiTuneBackup> =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                    stream.bufferedReader(Charsets.UTF_8).readText()
                } ?: error(readError)
                val backup = json.decodeFromString<OrbiTuneBackup>(raw)
                libraryRepository.restoreBackup(backup, merge = merge)
                backup
            }
        }
}
