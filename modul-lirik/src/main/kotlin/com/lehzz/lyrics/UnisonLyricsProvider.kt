/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 */

package com.lehzz.lyrics

import android.util.Log
import com.lehzz.lyrics.clients.unison.Unison
import com.lehzz.lyrics.clients.unison.models.UnisonLyrics

object UnisonLyricsProvider : LyricsProvider {
    init {
        Unison.logger = { message ->
            Log.i("Unison", message)
        }
    }

    override val name = "Unison"


    override suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
    ): Result<String> = getAttributedLyrics(id, title, artist, album, duration).map { it.lyrics }

    override suspend fun getAllLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
        callback: (String) -> Unit,
    ) {
        getAllAttributedLyrics(id, title, artist, album, duration) { callback(it.lyrics) }
    }

    override suspend fun getAttributedLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
    ): Result<ProviderLyrics> =
        Unison
            .getLyrics(
                videoId = id,
                title = title,
                artist = artist,
                album = album,
                durationSeconds = duration,
            ).map { it.toProviderLyrics() }

    override suspend fun getAllAttributedLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
        callback: (ProviderLyrics) -> Unit,
    ) {
        Unison.getAllLyrics(
            videoId = id,
            title = title,
            artist = artist,
            album = album,
            durationSeconds = duration,
        ) { callback(it.toProviderLyrics()) }
    }

    private fun UnisonLyrics.toProviderLyrics() =
        ProviderLyrics(
            lyrics = lyrics,
            author = submitterName,
            sourceUrl = Unison.lyricsPageUrl(this),
            authorUrl = Unison.submitterPageUrl(this),
        )
}
