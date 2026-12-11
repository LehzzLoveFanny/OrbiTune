/*
 * ArchiveTune (2026)
 * © Rukamori — github.com/rukamori
 * GPL-3.0 License | Contributors: see git history
 * Do not remove or alter this notice. - Per GPL-3.0 Section 4 & Section 5
 *
 * Ported from Kordex (ArchiveTune). Adaptations: the original interface
 * also had an `isEnabled(context)` check backed by Kordex's DataStore
 * preferences; this standalone module has no per-provider settings UI, so
 * every provider is always enabled and that method is omitted here.
 */

package com.lehzz.lyrics

data class ProviderLyrics(
    val lyrics: String,
    val author: String? = null,
    val sourceUrl: String? = null,
    val authorUrl: String? = null,
)

interface LyricsProvider {
    val name: String

    val identity: String
        get() = name

    suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
    ): Result<String>

    suspend fun getAllLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
        callback: (String) -> Unit,
    ) {
        getLyrics(id, title, artist, album, duration).onSuccess(callback)
    }

    suspend fun getAttributedLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
    ): Result<ProviderLyrics> = getLyrics(id, title, artist, album, duration).map { ProviderLyrics(it) }

    suspend fun getAllAttributedLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        duration: Int,
        callback: (ProviderLyrics) -> Unit,
    ) {
        getAllLyrics(id, title, artist, album, duration) { callback(ProviderLyrics(it)) }
    }
}
