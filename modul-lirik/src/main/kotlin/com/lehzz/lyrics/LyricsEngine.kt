/*
 * Modul Lirik Per Kata — LehzzTeam.
 *
 * The lyrics engine is ported from Kordex (ArchiveTune, © Rukamori —
 * github.com/rukamori, GPL-3.0); see the file headers and README.md.
 */

package com.lehzz.lyrics

/**
 * Public entry point of the per-word lyrics module. Everything the host app
 * needs is on this object; the providers, clients and parsers behind it are
 * implementation details.
 *
 * Typical use:
 * ```
 * val lrc = LyricsEngine.getSyncedLyrics(videoId, title, artist, album, durationSec)
 * if (lrc != null) {
 *     val lines = LyricsEngine.parseLines(lrc)          // line start ms -> text
 *     val words = LyricsEngine.wordTimings(lrc)         // line start ms -> per-word timings
 * }
 * ```
 */
object LyricsEngine {
    /**
     * Optional wiring for the YouTube Subtitle slot: (videoId, preferLang)
     * -> synchronized LRC text. Wire it to the streaming engine's caption
     * function (see the integration guide). Null = slot skipped.
     */
    var captionFetcher: (suspend (videoId: String, preferLang: String) -> String?)?
        get() = LyricsHelper.captionFetcher
        set(value) {
            LyricsHelper.captionFetcher = value
        }

    /**
     * Optional wiring for the YouTube slot: (videoId) -> plain lyrics text
     * from YouTube's own lyrics endpoint. Null = slot skipped.
     */
    var youTubeLyricsFetcher: (suspend (videoId: String) -> String?)?
        get() = LyricsHelper.youTubeLyricsFetcher
        set(value) {
            LyricsHelper.youTubeLyricsFetcher = value
        }

    /** Language handed to [captionFetcher] (default "en"). */
    var captionPreferLang: String
        get() = LyricsHelper.captionPreferLang
        set(value) {
            LyricsHelper.captionPreferLang = value
        }

    /** Sets the Paxsenix API key, enabling the three Paxsenix providers. */
    fun setPaxsenixApiKey(apiKey: String) {
        com.lehzz.lyrics.clients.paxsenix.PaxsenixLyrics.setApiKey(apiKey)
    }

    /**
     * Fetches synchronized lyrics through the provider chain. Returns LRC
     * text — enhanced LRC with inline `<mm:ss.xx>` word tags when the
     * winning provider supplied word timings — or null when nothing usable
     * was found.
     */
    suspend fun getSyncedLyrics(
        id: String,
        title: String,
        artist: String,
        album: String?,
        durationSeconds: Int,
    ): String? = LyricsHelper.getLyrics(id, title, artist, album, durationSeconds)

    /** True when [lrc] carries inline word-timing tags (per-word lyrics). */
    fun hasWordTimings(lrc: String): Boolean = LyricsFormat.hasWordTags(lrc)

    /**
     * Per-word timings of an enhanced-LRC text, keyed by line start time in
     * milliseconds. Lines without word tags are absent from the result.
     */
    fun wordTimings(lrc: String): Map<Long, List<LyricsFormat.WordTiming>> = LyricsFormat.parseWordLines(lrc)

    /** Removes inline `<mm:ss.xx>` word tags, leaving the plain line text. */
    fun stripWordTags(text: String): String = LyricsFormat.stripWordTags(text)

    /**
     * Splits LRC text into (line start ms -> plain line text) pairs, in
     * order, with word tags stripped — the line-level view of the lyrics.
     */
    fun parseLines(lrc: String): List<Pair<Long, String>> {
        val lineTag = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{2,3}))?]""")
        return lrc.lines().mapNotNull { line ->
            val match = lineTag.find(line.trim()) ?: return@mapNotNull null
            val minutes = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
            val seconds = match.groupValues[2].toLongOrNull() ?: return@mapNotNull null
            val fraction = match.groupValues[3]
            val millis =
                when (fraction.length) {
                    0 -> 0L
                    1 -> (fraction.toLongOrNull() ?: 0L) * 100L
                    2 -> (fraction.toLongOrNull() ?: 0L) * 10L
                    else -> fraction.toLongOrNull() ?: 0L
                }
            val text = LyricsFormat.stripWordTags(line.trim().substring(match.range.last + 1)).trim()
            (minutes * 60_000L + seconds * 1_000L + millis) to text
        }
    }
}
