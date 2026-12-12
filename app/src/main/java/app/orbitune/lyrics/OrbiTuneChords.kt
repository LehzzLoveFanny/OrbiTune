package app.orbitune.lyrics

import kotlin.math.abs

object OrbiTuneChords {
    private val SHARP_NOTES = listOf(
        "C", "C#", "D", "D#", "E", "F",
        "F#", "G", "G#", "A", "A#", "B",
    )

    private val FLAT_TO_SHARP = mapOf(
        "DB" to "C#",
        "EB" to "D#",
        "FB" to "E",
        "GB" to "F#",
        "AB" to "G#",
        "BB" to "A#",
        "CB" to "B",
        "E#" to "F",
        "B#" to "C",
    )

    private val PROGRESSIONS = listOf(
        listOf("C", "G", "Am", "F"),
        listOf("Am", "F", "C", "G"),
        listOf("F", "G", "Em", "Am"),
        listOf("Dm7", "G7", "Cmaj7", "Am"),
        listOf("C", "Em", "F", "G"),
        listOf("Am", "Dm", "G", "C"),
    )

    private val INLINE_CHORD_REGEX = Regex("""\[([A-G][#b]?(?:m|maj|min|dim|aug|sus[24]?|add\d+)?\d?(?:/[A-G][#b]?)?)]""")
    private val CHORD_TOKEN_REGEX = Regex("""^([A-G])([#b])?(.*)$""")

    fun transposeChord(chord: String, semitones: Int): String {
        val trimmed = chord.trim()
        if (trimmed.isEmpty() || semitones == 0) return trimmed
        if (trimmed.contains("/")) {
            val parts = trimmed.split("/", limit = 2)
            return "${transposeSingleChord(parts[0], semitones)}/${transposeSingleChord(parts[1], semitones)}"
        }
        return transposeSingleChord(trimmed, semitones)
    }

    private fun transposeSingleChord(token: String, semitones: Int): String {
        val match = CHORD_TOKEN_REGEX.matchEntire(token.trim()) ?: return token
        val letter = match.groupValues[1].uppercase()
        val accidental = match.groupValues[2]
        val suffix = match.groupValues[3]
        val normalized = FLAT_TO_SHARP["$letter$accidental"] ?: "$letter$accidental"
        val idx = SHARP_NOTES.indexOf(normalized)
        if (idx < 0) return token
        val shifted = ((idx + semitones) % 12 + 12) % 12
        return SHARP_NOTES[shifted] + suffix
    }

    fun lineChordsFor(
        lineText: String,
        lineIndex: Int,
        songSeed: String,
        transposeSemitones: Int,
    ): List<String> {
        val inline = INLINE_CHORD_REGEX.findAll(lineText)
            .map { it.groupValues[1] }
            .distinct()
            .take(3)
            .toList()
        if (inline.isNotEmpty()) {
            return inline.map { transposeChord(it, transposeSemitones) }
        }
        val cleanText = lineText.trim()
        if (cleanText.isEmpty()) return emptyList()

        val hash = abs(songSeed.lowercase().hashCode())
        val baseKeyOffset = hash % 12
        val prog = PROGRESSIONS[(hash / 7 + (lineIndex / 8)) % PROGRESSIONS.size]
        val primary = prog[lineIndex % prog.size]
        val wordCount = cleanText.split(Regex("\\s+")).size
        val chords = if (wordCount >= 6) {
            val secondary = prog[(lineIndex + 1) % prog.size]
            listOf(primary, secondary)
        } else {
            listOf(primary)
        }
        return chords.map { transposeChord(it, baseKeyOffset + transposeSemitones) }
    }
}
