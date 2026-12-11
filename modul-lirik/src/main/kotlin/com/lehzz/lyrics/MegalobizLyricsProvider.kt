/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.lehzz.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.lehzz.lyrics.clients.megalobiz.MegalobizLyrics

object MegalobizLyricsProvider : LyricsProvider {
    override val name: String = "Megalobiz"


    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
    ): Result<String> =
        withContext(Dispatchers.IO) {
            MegalobizLyrics.getLyrics(title = title, artist = artist).mapCatching { lyrics ->
                if (!LyricsFormat.isLineSyncedLrc(lyrics)) throw NoSuchElementException("Lyrics not found on Megalobiz")
                lyrics
            }
        }
}
