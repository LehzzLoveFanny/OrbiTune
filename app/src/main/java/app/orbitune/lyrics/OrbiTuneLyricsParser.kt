package app.orbitune.lyrics

import app.orbitune.data.model.LyricLineUi
import com.lehzz.lyrics.LyricsEngine
import com.lehzz.lyrics.LyricsFormat
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader

/**
 * Unified OrbiTune synced lyrics parser supporting:
 * - Timed XML/TTML lyrics (word timings, multi-singer duet agents)
 * - Word-timed QRC `[start,dur]word(start,dur)`
 * - Enhanced LRC `<mm:ss.xx>` word-by-word & Standard LRC
 * - Automatic intro, mid-song (>6.5s), and outro instrumental break insertion
 */
object OrbiTuneLyricsParser {

    private const val INTRO_THRESHOLD_MS = 4_000L
    private const val MID_BREAK_THRESHOLD_MS = 6_500L
    private const val OUTRO_THRESHOLD_MS = 5_000L

    private val QRC_LYRIC_ATTR = Regex("""LyricContent\s*=\s*"([^"]*)"""")
    private val QRC_LINE_REGEX = Regex("""^\[(\d{1,8}),(\d{1,8})\](.*)$""")
    private val QRC_WORD_REGEX = Regex("""([^(\[\]]*?)\((\d{1,8}),(\d{1,8})(?:,\d{1,8})?\)""")
    private val VOICE_PREFIX_REGEX = Regex("""^([A-Za-z0-9\s]{1,22}|v[12]|v1000)\s*[:：]\s*(.+)$""")

    data class ParsedLyricsBundle(
        val lines: List<LyricLineUi>,
        val hasWordTimings: Boolean,
        val plainFallback: String?,
        val showsDuetAlignment: Boolean,
    )

    fun parseToOrbiTuneLines(
        rawContent: String,
        songDurationMs: Long = 0L,
    ): ParsedLyricsBundle {
        val trimmed = rawContent.trim()
        if (trimmed.isEmpty()) {
            return ParsedLyricsBundle(emptyList(), false, null, false)
        }

        val parsedRaw: List<LyricLineUi> = when {
            looksLikeTtml(trimmed) -> parseTtmlLines(trimmed)
            looksLikeQrc(trimmed) -> parseQrcLines(trimmed)
            else -> parseLrcOrEnhancedLines(trimmed)
        }

        if (parsedRaw.isEmpty()) {
            val cleanedPlain = LyricsEngine.stripWordTags(trimmed)
                .replace(Regex("""<[^>]+>"""), " ")
                .replace(Regex("""\s+\n"""), "\n")
                .trim()
            return ParsedLyricsBundle(
                lines = emptyList(),
                hasWordTimings = false,
                plainFallback = cleanedPlain.takeIf { it.isNotBlank() },
                showsDuetAlignment = false,
            )
        }

        val withBreaks = insertInstrumentalBreaks(parsedRaw, songDurationMs)
        val hasWords = withBreaks.any { !it.isInstrumental && it.words.isNotEmpty() }
        val nonInstrumentalAlignments = withBreaks
            .filterNot { it.isInstrumental }
            .map { it.alignment }
            .distinct()
        val hasDuet = nonInstrumentalAlignments.size > 1 ||
            withBreaks.any { !it.isInstrumental && it.singers.isNotEmpty() }

        return ParsedLyricsBundle(
            lines = withBreaks,
            hasWordTimings = hasWords,
            plainFallback = null,
            showsDuetAlignment = hasDuet,
        )
    }

    fun insertInstrumentalBreaks(
        entries: List<LyricLineUi>,
        songDurationMs: Long = 0L,
    ): List<LyricLineUi> {
        val vocalLines = entries
            .filter { !it.isInstrumental && (it.text.isNotBlank() || it.words.isNotEmpty()) }
            .sortedBy { it.startMs }
        if (vocalLines.isEmpty()) return emptyList()

        val result = mutableListOf<LyricLineUi>()

        val first = vocalLines.first()
        if (first.startMs >= INTRO_THRESHOLD_MS) {
            result.add(
                LyricLineUi(
                    startMs = 0L,
                    endMs = first.startMs,
                    text = "",
                    isInstrumental = true,
                ),
            )
        }

        vocalLines.forEachIndexed { index, current ->
            val next = vocalLines.getOrNull(index + 1)
            val estimatedEnd = when {
                current.endMs > current.startMs -> current.endMs
                current.words.isNotEmpty() -> {
                    val lastWord = current.words.last()
                    (lastWord.startMs + 1_200L).coerceAtMost(next?.startMs ?: Long.MAX_VALUE)
                }
                next != null -> (current.startMs + 4_500L).coerceAtMost(next.startMs)
                else -> current.startMs + 4_500L
            }
            val normalizedCurrent = current.copy(endMs = estimatedEnd.coerceAtLeast(current.startMs + 400L))
            result.add(normalizedCurrent)

            if (next != null) {
                val gapStart = normalizedCurrent.endMs + 300L
                val gapDuration = next.startMs - gapStart
                if (gapDuration >= MID_BREAK_THRESHOLD_MS) {
                    result.add(
                        LyricLineUi(
                            startMs = gapStart,
                            endMs = next.startMs,
                            text = "",
                            isInstrumental = true,
                        ),
                    )
                }
            }
        }

        if (songDurationMs > 0L) {
            val lastVocal = result.lastOrNull { !it.isInstrumental }
            if (lastVocal != null) {
                val outroStart = (lastVocal.endMs + 400L).coerceAtLeast(lastVocal.startMs + 2_500L)
                if (songDurationMs - outroStart >= OUTRO_THRESHOLD_MS) {
                    result.add(
                        LyricLineUi(
                            startMs = outroStart,
                            endMs = songDurationMs,
                            text = "",
                            isInstrumental = true,
                        ),
                    )
                }
            }
        }

        return result
    }

    private fun parseLrcOrEnhancedLines(raw: String): List<LyricLineUi> {
        val hasWords = LyricsEngine.hasWordTimings(raw)
        val wordMap = if (hasWords) LyricsEngine.wordTimings(raw) else emptyMap()
        val parsed = LyricsEngine.parseLines(raw)
        val valid = parsed.filter { (startMs, text) ->
            text.isNotBlank() || wordMap[startMs].orEmpty().isNotEmpty()
        }

        val speakerAliases = LinkedHashMap<String, Int>()
        var nextSpeakerSlot = 0

        return valid.mapIndexedNotNull { idx, (startMs, rawText) ->
            val words = wordMap[startMs].orEmpty()
            var cleanText = rawText.trim()
            var singers = emptyList<String>()
            var alignment = 0

            val prefixMatch = VOICE_PREFIX_REGEX.matchEntire(cleanText)
            if (prefixMatch != null) {
                val rawTag = prefixMatch.groupValues[1].trim()
                val remainder = prefixMatch.groupValues[2].trim()
                val upper = rawTag.uppercase()
                if (upper !in METADATA_PREFIXES && remainder.isNotEmpty()) {
                    cleanText = remainder
                    when {
                        upper == "V1" -> {
                            singers = listOf("v1")
                            alignment = 0
                        }
                        upper == "V2" -> {
                            singers = listOf("v2")
                            alignment = 1
                        }
                        upper == "V1000" || upper == "ALL" || upper == "CHORUS" || upper == "合" -> {
                            singers = listOf("v1000")
                            alignment = 2
                        }
                        else -> {
                            val slot = speakerAliases.getOrPut(rawTag) {
                                (nextSpeakerSlot++ % 2)
                            }
                            singers = listOf(rawTag)
                            alignment = slot
                        }
                    }
                }
            }

            if (cleanText.isBlank() && words.isEmpty()) return@mapIndexedNotNull null

            val nextStart = valid.getOrNull(idx + 1)?.first
            val endMs = if (words.isNotEmpty()) {
                val lastWordEnd = words.last().startMs + 900L
                if (nextStart != null) minOf(nextStart, lastWordEnd.coerceAtLeast(startMs + 600L)) else lastWordEnd
            } else {
                if (nextStart != null) minOf(nextStart, startMs + 4_800L) else startMs + 4_500L
            }

            LyricLineUi(
                startMs = startMs,
                endMs = endMs.coerceAtLeast(startMs + 350L),
                text = cleanText,
                words = words,
                singers = singers,
                alignment = alignment,
            )
        }
    }

    private fun looksLikeQrc(content: String): Boolean =
        content.contains("LyricContent=\"") ||
            content.lineSequence().any { QRC_LINE_REGEX.matches(it.trim()) && QRC_WORD_REGEX.containsMatchIn(it) }

    private fun parseQrcLines(raw: String): List<LyricLineUi> {
        val body = QRC_LYRIC_ATTR.find(raw)?.groupValues?.getOrNull(1)
            ?.replace("&quot;", "\"")
            ?.replace("&apos;", "'")
            ?.replace("&lt;", "<")
            ?.replace("&gt;", ">")
            ?.replace("&amp;", "&")
            ?: raw

        val rawLines = mutableListOf<LyricLineUi>()
        body.lineSequence().forEach { line ->
            val trimmed = line.trim()
            val match = QRC_LINE_REGEX.matchEntire(trimmed) ?: return@forEach
            val lineStart = match.groupValues[1].toLongOrNull() ?: return@forEach
            val lineDur = match.groupValues[2].toLongOrNull() ?: 0L
            val wordChunk = match.groupValues[3]
            val words = QRC_WORD_REGEX.findAll(wordChunk).mapNotNull { wm ->
                val wordText = wm.groupValues[1]
                val wStart = wm.groupValues[2].toLongOrNull() ?: return@mapNotNull null
                if (wordText.isEmpty()) null else LyricsFormat.WordTiming(text = wordText, startMs = wStart)
            }.toList()
            val fullText = if (words.isNotEmpty()) {
                words.joinToString("") { it.text }.trim()
            } else {
                wordChunk.replace(QRC_WORD_REGEX, "$1").trim()
            }
            if (fullText.isBlank()) return@forEach
            rawLines.add(
                LyricLineUi(
                    startMs = lineStart,
                    endMs = (lineStart + lineDur).coerceAtLeast(lineStart + 400L),
                    text = fullText,
                    words = words,
                ),
            )
        }
        return rawLines
    }

    private fun looksLikeTtml(content: String): Boolean {
        val lower = content.lowercase()
        return lower.contains("<tt") && (lower.contains("<p ") || lower.contains("<p>"))
    }

    private fun parseTtmlLines(ttml: String): List<LyricLineUi> {
        return runCatching {
            val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
            val parser = factory.newPullParser()
            parser.setInput(StringReader(ttml))

            val results = mutableListOf<LyricLineUi>()
            val agentMap = LinkedHashMap<String, String>()

            var eventType = parser.eventType
            var insideP = false
            var pBeginMs = 0L
            var pEndMs = 0L
            var pAgent: String? = null
            val pTextBuilder = StringBuilder()
            val pWords = mutableListOf<LyricsFormat.WordTiming>()

            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        val tag = parser.name.orEmpty().substringAfter(':')
                        when (tag) {
                            "agent" -> {
                                val id = parser.getAttributeValue(null, "xml:id")
                                    ?: parser.getAttributeValue(null, "id")
                                val type = parser.getAttributeValue(null, "type")
                                if (!id.isNullOrBlank()) {
                                    agentMap[id] = type ?: id
                                }
                            }
                            "p" -> {
                                val beginStr = parser.getAttributeValue(null, "begin")
                                val endStr = parser.getAttributeValue(null, "end")
                                if (!beginStr.isNullOrBlank()) {
                                    insideP = true
                                    pBeginMs = parseTtmlTimeMs(beginStr)
                                    pEndMs = if (!endStr.isNullOrBlank()) parseTtmlTimeMs(endStr) else pBeginMs + 4_000L
                                    pAgent = parser.getAttributeValue(null, "ttm:agent")
                                        ?: parser.getAttributeValue(null, "agent")
                                    pTextBuilder.clear()
                                    pWords.clear()
                                }
                            }
                            "span" -> if (insideP) {
                                val role = parser.getAttributeValue(null, "ttm:role")
                                    ?: parser.getAttributeValue(null, "role")
                                val wBegin = parser.getAttributeValue(null, "begin")
                                val spanText = readElementTextSafely(parser)
                                if (role != "x-translation" && role != "x-roman" && spanText.isNotBlank()) {
                                    pTextBuilder.append(spanText)
                                    if (!wBegin.isNullOrBlank()) {
                                        pWords.add(
                                            LyricsFormat.WordTiming(
                                                startMs = parseTtmlTimeMs(wBegin),
                                                text = spanText,
                                            ),
                                        )
                                    }
                                }
                            }
                        }
                    }
                    XmlPullParser.TEXT -> if (insideP) {
                        val t = parser.text.orEmpty()
                        if (t.isNotBlank()) {
                            pTextBuilder.append(t)
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val tag = parser.name.orEmpty().substringAfter(':')
                        if (tag == "p" && insideP) {
                            insideP = false
                            val lineText = pTextBuilder.toString().replace(Regex("""\s+"""), " ").trim()
                            if (lineText.isNotEmpty()) {
                                val alignment = when {
                                    pAgent == null -> 0
                                    pAgent.equals("v1000", ignoreCase = true) ||
                                        agentMap[pAgent].equals("group", ignoreCase = true) -> 2
                                    pAgent.endsWith("2") ||
                                        (agentMap.keys.indexOf(pAgent) % 2 == 1) -> 1
                                    else -> 0
                                }
                                results.add(
                                    LyricLineUi(
                                        startMs = pBeginMs,
                                        endMs = pEndMs.coerceAtLeast(pBeginMs + 400L),
                                        text = lineText,
                                        words = pWords.toList(),
                                        singers = listOfNotNull(pAgent),
                                        alignment = alignment,
                                    ),
                                )
                            }
                        }
                    }
                }
                eventType = parser.next()
            }
            results
        }.getOrDefault(emptyList())
    }

    private fun readElementTextSafely(parser: XmlPullParser): String {
        val sb = StringBuilder()
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.TEXT -> sb.append(parser.text.orEmpty())
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
                XmlPullParser.END_DOCUMENT -> break
            }
        }
        return sb.toString()
    }

    fun parseTtmlTimeMs(raw: String): Long {
        val s = raw.trim()
        if (s.endsWith("ms")) {
            return s.removeSuffix("ms").toDoubleOrNull()?.toLong() ?: 0L
        }
        if (s.endsWith("s")) {
            return ((s.removeSuffix("s").toDoubleOrNull() ?: 0.0) * 1000.0).toLong()
        }
        val parts = s.split(":")
        return when (parts.size) {
            3 -> {
                val h = parts[0].toLongOrNull() ?: 0L
                val m = parts[1].toLongOrNull() ?: 0L
                val sec = parts[2].toDoubleOrNull() ?: 0.0
                (h * 3600_000L + m * 60_000L + (sec * 1000.0).toLong())
            }
            2 -> {
                val m = parts[0].toLongOrNull() ?: 0L
                val sec = parts[1].toDoubleOrNull() ?: 0.0
                (m * 60_000L + (sec * 1000.0).toLong())
            }
            1 -> ((parts[0].toDoubleOrNull() ?: 0.0) * 1000.0).toLong()
            else -> 0L
        }
    }

    fun computeWordProgress(
        word: LyricsFormat.WordTiming,
        nextWordStartMs: Long,
        posMs: Long,
    ): Float {
        if (posMs <= word.startMs) return 0f
        val endMs = nextWordStartMs.coerceAtLeast(word.startMs + 180L)
        if (posMs >= endMs) return 1f
        return ((posMs - word.startMs).toFloat() / (endMs - word.startMs).toFloat()).coerceIn(0f, 1f)
    }

    fun findActiveLineIndex(lines: List<LyricLineUi>, adjustedPosMs: Long): Int {
        if (lines.isEmpty()) return -1
        for (i in lines.indices.reversed()) {
            val line = lines[i]
            if (line.isInstrumental) {
                if (adjustedPosMs in line.startMs until line.endMs) return i
            } else if (line.startMs <= adjustedPosMs) {
                val nextBreak = lines.getOrNull(i + 1)?.takeIf { it.isInstrumental }
                if (nextBreak != null && adjustedPosMs in nextBreak.startMs until nextBreak.endMs) {
                    return i + 1
                }
                return i
            }
        }
        return -1
    }

    private val METADATA_PREFIXES = setOf(
        "TI", "AR", "AL", "BY", "OFFSET", "LYRICS", "MUSIC", "COMPOSER", "ARRANGER",
    )
}
