/*
 * Runs the lyrics providers ported from Kordex (ArchiveTune, © Rukamori —
 * github.com/rukamori, GPL-3.0) as one ordered chain.
 *
 * Deliberate simplifications compared to Kordex's LyricsHelper: Kordex races
 * all providers concurrently, scores results by sync quality, caches them,
 * and lets the user reorder/disable providers in settings. Here the order is
 * fixed to Kordex's default priority order, every provider is enabled, and
 * providers are tried sequentially — the first one whose result converts to
 * usable synchronized LRC (see LyricsFormat) wins. There is no settings UI.
 *
 * The last two slots of Kordex's chain — YouTube Subtitle and YouTube — need
 * the host app's YouTube Music engine, so they are hooks: the host wires
 * [captionFetcher] / [youTubeLyricsFetcher] to its streaming module (the
 * integration guide shows the exact code for the kotlinYtmusicScraper
 * engine). While a hook is null its slot is skipped. The caption hook must
 * return SYNCHRONIZED LRC text; the YouTube hook returns the plain lyrics
 * text of YouTube's own lyrics endpoint (it only wins if timestamped).
 */

package com.lehzz.lyrics

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull

object LyricsHelper {
    /** Host-wired fetcher for the YouTube Subtitle slot: (videoId, preferLang) -> synced LRC text. */
    var captionFetcher: (suspend (videoId: String, preferLang: String) -> String?)? = null

    /** Host-wired fetcher for the YouTube slot: (videoId) -> plain lyrics text. */
    var youTubeLyricsFetcher: (suspend (videoId: String) -> String?)? = null

    /** Language passed to [captionFetcher]. */
    var captionPreferLang: String = "en"

    /** The self-contained providers, in Kordex's priority order. */
    val providers: List<LyricsProvider> =
        listOf(
            BetterLyricsProvider,
            BetterLyricsPortatoProvider,
            YouLyPlusLyricsProvider,
            BinimumLyricsProvider,
            LrcRedLyricsProvider,
            LrcLibLyricsProvider,
            KuGouLyricsProvider,
            MegalobizLyricsProvider,
            SimpMusicLyricsProvider,
            UnisonLyricsProvider,
            PaxsenixAppleMusicLyricsProvider,
            PaxsenixSpotifyLyricsProvider,
            PaxsenixMusixmatchLyricsProvider,
        )

    private const val PROVIDER_TIMEOUT_MS = 8_000L

    /**
     * Returns synchronized lyrics for the song as LRC text (enhanced LRC when
     * the winning provider supplied word timings), or null when every
     * provider in the chain failed or returned nothing usable.
     */
    suspend fun getLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        durationSeconds: Int,
    ): String? {
        for (provider in providers) {
            tryProvider { provider.getLyrics(id, title, artist, album, durationSeconds) }
                ?.let { return it }
        }

        captionFetcher?.let { fetcher ->
            tryProvider { fetcher(id, captionPreferLang)?.let { Result.success(it) } }
                ?.let { return it }
        }

        youTubeLyricsFetcher?.let { fetcher ->
            tryProvider { fetcher(id)?.let { Result.success(it) } }
                ?.let { return it }
        }

        return null
    }

    private suspend fun tryProvider(block: suspend () -> Result<String>?): String? {
        val raw =
            try {
                withTimeoutOrNull(PROVIDER_TIMEOUT_MS) { block() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        return raw?.getOrNull()?.let { LyricsFormat.toSyncedLrc(it) }
    }
}
