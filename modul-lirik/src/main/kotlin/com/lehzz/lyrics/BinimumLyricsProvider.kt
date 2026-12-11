/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.lehzz.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.lehzz.lyrics.clients.binimum.BinimumLyrics
import java.io.IOException

object BinimumLyricsProvider : LyricsProvider {
    override val name = "Binimum Lyrics"


    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
    ): Result<String> =
        withContext(Dispatchers.IO) {
            BinimumLyrics.getLyrics(title = title, artist = artist, album = album, durationSeconds = duration).mapCatching { lyrics ->
                if (!LyricsFormat.isTtml(lyrics)) throw IOException("Invalid TTML response from Binimum Lyrics")
                lyrics
            }
        }

    override suspend fun getAllLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
        callback: (String) -> Unit,
    ): Unit =
        withContext(Dispatchers.IO) {
            BinimumLyrics.getAllLyrics(title = title, artist = artist, album = album, durationSeconds = duration) { lyrics ->
                if (LyricsFormat.isTtml(lyrics)) callback(lyrics)
            }
        }
}
