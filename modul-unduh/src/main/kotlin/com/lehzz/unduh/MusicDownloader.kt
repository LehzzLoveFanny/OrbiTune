/*
 * Modul Unduh ke Cache — LehzzTeam.
 *
 * Downloads a song's audio stream into the app's private storage so the
 * player can play it offline. The module deliberately knows nothing about
 * YouTube: the host app resolves the playable stream URL (via the streaming
 * engine) and hands it over through the `resolve` lambda of [download].
 * Everything else — transfer, progress, cancel, the on-disk index — lives
 * here.
 *
 * Layout on disk (all inside filesDir/music_cache):
 *   <videoId>.<ext>     finished downloads
 *   <videoId>.part      in-progress download (deleted on failure/cancel)
 *   downloads.json      index of finished downloads
 */

package com.lehzz.unduh

import android.content.Context
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Request
import okhttp3.OkHttpClient

/** A song the host wants downloaded; only [videoId] is used as the file key. */
data class SongRef(
    val videoId: String,
    val title: String,
    val artist: String,
    val durationSeconds: Int,
)

/** A resolved, directly downloadable audio stream. [extension] without a dot ("m4a", "webm", …). */
data class StreamSource(
    val url: String,
    val extension: String,
)

/** One finished download, as stored in downloads.json. */
@Serializable
data class DownloadedSong(
    val videoId: String,
    val title: String,
    val artist: String,
    val durationSeconds: Int,
    val fileName: String,
    val sizeBytes: Long,
    val downloadedAtEpochMs: Long,
)

class MusicDownloader(
    context: Context,
    private val client: OkHttpClient = OkHttpClient(),
) {
    private val dir: File = File(context.filesDir, "music_cache").apply { mkdirs() }
    private val indexFile: File = File(dir, INDEX_FILE_NAME)
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val indexLock = Mutex()
    private val activeCalls = ConcurrentHashMap<String, Call>()

    /**
     * Downloads [song]'s audio. [resolve] must return the current stream URL
     * for the song (stream URLs expire, so resolve at download time, never
     * reuse a stored one). [onProgress] is called with (bytesDownloaded,
     * totalBytes); totalBytes is -1 when the server sends no length.
     *
     * Re-downloading a song that is already downloaded replaces its file.
     * Use [cancel] to stop an in-flight download; a failed or cancelled
     * transfer removes its partial file.
     */
    suspend fun download(
        song: SongRef,
        resolve: suspend (videoId: String) -> StreamSource?,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> },
    ): Result<DownloadedSong> =
        withContext(Dispatchers.IO) {
            val source =
                resolve(song.videoId)
                    ?: return@withContext Result.failure(IllegalStateException("Stream URL could not be resolved for ${song.videoId}"))
            val extension = source.extension.lowercase().filter { it.isLetterOrDigit() }.ifEmpty { "m4a" }
            val finalFile = File(dir, "${song.videoId}.$extension")
            val partFile = File(dir, "${song.videoId}.part")

            val request =
                Request
                    .Builder()
                    .url(source.url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36")
                    .build()
            val call = client.newCall(request)
            activeCalls[song.videoId] = call
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(IllegalStateException("Download failed with HTTP ${response.code}"))
                    }
                    val body = response.body ?: return@withContext Result.failure(IllegalStateException("Empty download body"))
                    val total = body.contentLength()
                    body.byteStream().use { input ->
                        partFile.outputStream().use { output ->
                            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                            var downloaded = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                onProgress(downloaded, total)
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                partFile.delete()
                throw e
            } catch (e: Exception) {
                partFile.delete()
                return@withContext Result.failure(e)
            } finally {
                activeCalls.remove(song.videoId)
            }

            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }

            val entry =
                DownloadedSong(
                    videoId = song.videoId,
                    title = song.title,
                    artist = song.artist,
                    durationSeconds = song.durationSeconds,
                    fileName = finalFile.name,
                    sizeBytes = finalFile.length(),
                    downloadedAtEpochMs = System.currentTimeMillis(),
                )
            indexLock.withLock {
                val entries = loadIndex().filterNot { it.videoId == song.videoId } + entry
                saveIndex(entries)
            }
            Result.success(entry)
        }

    /** The finished file for [videoId], or null when it is not downloaded (or the file vanished). */
    fun downloadedFile(videoId: String): File? {
        val entry = entries().firstOrNull { it.videoId == videoId } ?: return null
        return File(dir, entry.fileName).takeIf { it.exists() }
    }

    fun isDownloaded(videoId: String): Boolean = downloadedFile(videoId) != null

    /** All finished downloads, most recent last. */
    fun entries(): List<DownloadedSong> = loadIndex()

    /** Deletes the file and the index entry for [videoId]. Returns true when an entry existed. */
    suspend fun delete(videoId: String): Boolean =
        indexLock.withLock {
            val entries = loadIndex()
            val entry = entries.firstOrNull { it.videoId == videoId } ?: return@withLock false
            File(dir, entry.fileName).delete()
            saveIndex(entries - entry)
            true
        }

    /** Cancels an in-flight download started by [download] for [videoId], if any. */
    fun cancel(videoId: String) {
        activeCalls[videoId]?.cancel()
    }

    /** Total bytes of finished downloads (the index files only, not .part files). */
    fun totalSizeBytes(): Long = entries().sumOf { File(dir, it.fileName).length() }

    private fun loadIndex(): List<DownloadedSong> =
        runCatching {
            if (!indexFile.exists()) {
                emptyList()
            } else {
                json.decodeFromString<List<DownloadedSong>>(indexFile.readText())
            }
        }.getOrDefault(emptyList())

    private fun saveIndex(entries: List<DownloadedSong>) {
        runCatching { indexFile.writeText(json.encodeToString(entries)) }
    }

    private companion object {
        const val INDEX_FILE_NAME = "downloads.json"
    }
}
