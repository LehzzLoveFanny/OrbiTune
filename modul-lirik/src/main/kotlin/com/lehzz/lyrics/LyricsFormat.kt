/*
 * Format detection / conversion helpers for the ported Kordex lyrics chain.
 *
 * The detection functions (`isTtml`, `isLineSyncedLrc`, `normalizeLyricsText`)
 * are ported from Kordex's LyricsUtils (ArchiveTune, © Rukamori —
 * github.com/rukamori, GPL-3.0). Providers in the chain return raw TTML /
 * QRC / YRC / LRC text; this module's storage format is a single LRC string,
 * so word-timed results are encoded as ENHANCED LRC — a `[mm:ss.xx]` line
 * tag followed by `<mm:ss.xx>` inline tags before each word. Any ordinary
 * LRC parser still reads those lines as plain lines; the inline tags are
 * parsed back by [parseWordLines] for per-word highlighting in the player.
 */

package com.lehzz.lyrics

import com.lehzz.lyrics.betterlyrics.QRCParser
import com.lehzz.lyrics.betterlyrics.TTMLParser

object LyricsFormat {
    private const val LYRICS_NOT_FOUND = "LYRICS_NOT_FOUND"
    private const val NBSP = '\u00A0'

    private val LINE_REGEX = Regex("""((\[\d{1,3}:\d{2}(?:[.:]\d{2,3})?\]\s*)+)(.*)""")
    private val YRC_LINE_REGEX = Regex("""\[(\d{1,8}),\d{1,8}\](.*)""")
    private val YRC_WORD_REGEX = Regex("""\((\d{1,8}),(\d{1,8})(?:,\d{1,8})?\)""")
    private val INVISIBLE_CHARS_REGEX = Regex("[\u200B\u200C\u200D\u2060\u00AD]")

    private val LRC_TAG_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{2,3}))?]""")
    private val WORD_TAG_REGEX = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{2,3}))?>""")

    /** A single word of a word-timed line, [startMs] relative to the song start. */
    data class WordTiming(
        val text: String,
        val startMs: Long
    )

    // region Ported from Kordex's LyricsUtils

    fun normalizeLyricsText(lyrics: String): String {
        val raw = lyrics
            .replace("\uFEFF", "")
            .replace(INVISIBLE_CHARS_REGEX, "")
            .trim { it.isWhitespace() || it == NBSP }

        val unwrapped = stripCodeFence(raw)
        val normalized = if (isEscapedTtml(unwrapped)) {
            unwrapped
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
        } else {
            unwrapped
        }

        return normalized.trim { it.isWhitespace() || it == NBSP }
    }

    fun isTtml(lyrics: String): Boolean {
        val trimmed = normalizeLyricsText(lyrics)
        if (!trimmed.startsWith("<")) return false

        return trimmed.contains("<tt", ignoreCase = true) ||
            trimmed.contains("http://www.w3.org/ns/ttml", ignoreCase = true)
    }

    fun isLineSyncedLrc(lyrics: String): Boolean =
        QRCParser.isQrc(normalizeLyricsText(lyrics)) ||
            lyrics.lineSequence().any { line ->
                val trimmedLine = line.trim()
                LINE_REGEX.matches(trimmedLine) || YRC_LINE_REGEX.matches(trimmedLine)
            }

    private fun stripCodeFence(lyrics: String): String {
        if (!lyrics.startsWith("```")) return lyrics

        val lines = lyrics.lines()
        if (lines.size <= 1) return lyrics

        val bodyLines = lines.drop(1).let { remainingLines ->
            if (remainingLines.lastOrNull()?.trim() == "```") {
                remainingLines.dropLast(1)
            } else {
                remainingLines
            }
        }

        return bodyLines.joinToString("\n").trim { it.isWhitespace() || it == NBSP }
    }

    private fun isEscapedTtml(lyrics: String): Boolean {
        val trimmed = lyrics.trimStart()
        return trimmed.startsWith("&lt;tt", ignoreCase = true) ||
            trimmed.contains("&lt;tt", ignoreCase = true) ||
            trimmed.contains("http://www.w3.org/ns/ttml", ignoreCase = true) &&
            trimmed.contains("&lt;", ignoreCase = true)
    }

    // endregion

    /**
     * Converts a raw provider result into synced LRC text (enhanced LRC when
     * the provider supplied word timings), or returns null when the result
     * carries no usable timestamped lyrics (plain text, empty, not-found
     * sentinel, garbage).
     */
    fun toSyncedLrc(raw: String): String? {
        val normalized = normalizeLyricsText(raw)
        if (normalized.isBlank() || normalized == LYRICS_NOT_FOUND) return null

        if (isTtml(normalized)) {
            val lines = TTMLParser.parseTTML(normalized)
            if (lines.isEmpty()) return null

            return buildEnhancedLrc(
                lines.map { line ->
                    TimedLine(
                        startMs = (line.startTime * 1000.0).toLong(),
                        text = line.text,
                        words = line.words
                            .filterNot { it.isBackground }
                            .ifEmpty { line.words }
                            .map { word -> TimedWord(word.text, (word.startTime * 1000.0).toLong()) }
                    )
                }
            )
        }

        if (QRCParser.isQrc(normalized)) {
            val lines = QRCParser.parseQrc(normalized)
            if (lines.isEmpty()) return null

            return buildEnhancedLrc(
                lines.map { line ->
                    TimedLine(
                        startMs = (line.startTime * 1000.0).toLong(),
                        text = line.text,
                        words = line.words.map { word ->
                            TimedWord(word.text, (word.startTime * 1000.0).toLong())
                        }
                    )
                }
            )
        }

        if (YRC_LINE_REGEX.containsMatchIn(normalized)) return convertYrc(normalized)

        // Plain or already-enhanced LRC: keep the provider's text untouched
        // when at least one line carries an LRC timestamp tag.
        return if (normalized.lineSequence().any { line -> LINE_REGEX.matches(line.trim()) }) {
            normalized
        } else {
            null
        }
    }

    /** True when [lrc] contains at least one inline word-timing tag with text after it. */
    fun hasWordTags(lrc: String): Boolean =
        lrc.lineSequence().any { line ->
            val content = LRC_TAG_REGEX.find(line)?.let { line.substring(it.range.last + 1) } ?: line
            val matches = WORD_TAG_REGEX.findAll(content).toList()
            matches.indices.any { index ->
                val textStart = matches[index].range.last + 1
                val textEnd = matches.getOrNull(index + 1)?.range?.first ?: content.length
                textStart < textEnd && content.substring(textStart, textEnd).isNotEmpty()
            }
        }

    /** Removes inline `<mm:ss.xx>` word tags, leaving the plain line text. */
    fun stripWordTags(text: String): String = WORD_TAG_REGEX.replace(text, "")

    /**
     * Parses the inline word tags of an enhanced-LRC [lrc] text back into word
     * timings, keyed by line start time in milliseconds (the same key domain
     * as the key domain of any line-timed LRC parse). Lines without
     * word tags are absent from the result.
     */
    fun parseWordLines(lrc: String): Map<Long, List<WordTiming>> {
        val result = LinkedHashMap<Long, List<WordTiming>>()

        for (line in lrc.lines()) {
            val lineTag = LRC_TAG_REGEX.find(line) ?: continue
            val lineStartMs = lineTag.toTimestampMs() ?: continue
            val content = line.substring(lineTag.range.last + 1)

            val tagMatches = WORD_TAG_REGEX.findAll(content).toList()
            if (tagMatches.isEmpty()) continue

            val words = mutableListOf<WordTiming>()
            tagMatches.forEachIndexed { index, match ->
                val startMs = match.toTimestampMs() ?: return@forEachIndexed
                val textStart = match.range.last + 1
                val textEnd = tagMatches.getOrNull(index + 1)?.range?.first ?: content.length
                var text = content.substring(textStart, textEnd)
                if (index == 0 && match.range.first > 0) {
                    text = content.substring(0, match.range.first) + text
                }
                if (text.isEmpty()) return@forEachIndexed

                if (text.isBlank() && words.isNotEmpty()) {
                    val previous = words.last()
                    words[words.lastIndex] = previous.copy(text = previous.text + text)
                } else {
                    words += WordTiming(text = text, startMs = startMs)
                }
            }

            if (words.isNotEmpty()) result[lineStartMs] = words
        }

        return result
    }

    private data class TimedWord(val text: String, val startMs: Long)

    private data class TimedLine(
        val startMs: Long,
        val text: String,
        val words: List<TimedWord>
    )

    private fun buildEnhancedLrc(lines: List<TimedLine>): String? {
        val output = StringBuilder()

        for (line in lines.sortedBy { it.startMs }) {
            val words = line.words
                .filter { it.text.isNotBlank() }
                .sortedBy { it.startMs }
            val lineText = line.text.trim()

            // A single "word" spanning the whole line carries no word-level
            // information; store the line as plain LRC instead.
            val usableWords = words.takeUnless {
                it.size == 1 && it.single().text.trim() == lineText
            }

            when {
                usableWords != null && usableWords.isNotEmpty() -> {
                    output.append('[').append(formatTimestamp(line.startMs)).append(']')
                    for (word in usableWords) {
                        output.append('<').append(formatTimestamp(word.startMs)).append('>')
                        output.append(word.text)
                    }
                    output.append('\n')
                }

                lineText.isNotEmpty() -> {
                    output.append('[').append(formatTimestamp(line.startMs)).append(']')
                    output.append(lineText)
                    output.append('\n')
                }
            }
        }

        return output.toString().trim().takeIf { it.isNotEmpty() }
    }

    private fun convertYrc(normalized: String): String? {
        val lines = normalized.lines().mapNotNull { line ->
            val match = YRC_LINE_REGEX.matchEntire(line.trim()) ?: return@mapNotNull null
            val startMs = match.groupValues[1].toLongOrNull() ?: return@mapNotNull null
            val content = match.groupValues[2]

            val wordMatches = YRC_WORD_REGEX.findAll(content).toList()
            if (wordMatches.isEmpty()) {
                val text = content.trim()
                if (text.isEmpty()) null else TimedLine(startMs, text, emptyList())
            } else {
                val words = wordMatches.mapIndexed { index, wordMatch ->
                    val textStart = wordMatch.range.last + 1
                    val textEnd = wordMatches.getOrNull(index + 1)?.range?.first ?: content.length
                    TimedWord(
                        text = content.substring(textStart, textEnd),
                        startMs = wordMatch.groupValues[1].toLongOrNull() ?: startMs
                    )
                }
                TimedLine(
                    startMs = startMs,
                    text = words.joinToString("") { it.text }.trim(),
                    words = words
                )
            }
        }

        return if (lines.isEmpty()) null else buildEnhancedLrc(lines)
    }

    private fun formatTimestamp(timeMs: Long): String {
        val safe = timeMs.coerceAtLeast(0L)
        val minutes = safe / 60_000L
        val seconds = (safe / 1_000L) % 60L
        val centiseconds = (safe % 1_000L) / 10L
        return "${minutes.toString().padStart(2, '0')}:" +
            "${seconds.toString().padStart(2, '0')}." +
            centiseconds.toString().padStart(2, '0')
    }

    private fun MatchResult.toTimestampMs(): Long? {
        val minutes = groupValues[1].toLongOrNull() ?: return null
        val seconds = groupValues[2].toLongOrNull()?.takeIf { it in 0L..59L } ?: return null
        val fraction = groupValues[3]
        val milliseconds = when (fraction.length) {
            0 -> 0L
            1 -> fraction.toLongOrNull()?.times(100L)
            2 -> fraction.toLongOrNull()?.times(10L)
            3 -> fraction.toLongOrNull()
            else -> null
        } ?: return null
        return minutes * 60_000L + seconds * 1_000L + milliseconds
    }
}
