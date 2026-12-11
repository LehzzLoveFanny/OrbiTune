package app.orbitune.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class TranslatedLineResult(
    val translatedText: String?,
    val romanizedText: String?,
)

data class TranslationLanguageOption(
    val code: String,
    val label: String,
)

object LyricsTranslator {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    // Key: "trackId|targetLang|wantTranslate|wantRomanize|hash"
    private val cache = ConcurrentHashMap<String, List<TranslatedLineResult>>()

    val supportedLanguages = listOf(
        TranslationLanguageOption("id", "Bahasa Indonesia"),
        TranslationLanguageOption("en", "English"),
        TranslationLanguageOption("ms", "Bahasa Melayu"),
        TranslationLanguageOption("ja", "日本語 (Japanese)"),
        TranslationLanguageOption("ko", "한국어 (Korean)"),
        TranslationLanguageOption("zh-CN", "简体中文 (Chinese)"),
        TranslationLanguageOption("es", "Español"),
        TranslationLanguageOption("pt", "Português"),
        TranslationLanguageOption("fr", "Français"),
        TranslationLanguageOption("de", "Deutsch"),
        TranslationLanguageOption("ar", "العربية (Arabic)"),
        TranslationLanguageOption("hi", "हिन्दी (Hindi)"),
        TranslationLanguageOption("th", "ไทย (Thai)"),
        TranslationLanguageOption("vi", "Tiếng Việt"),
        TranslationLanguageOption("ru", "Русский"),
        TranslationLanguageOption("tr", "Türkçe"),
    )

    fun languageLabel(code: String): String =
        supportedLanguages.firstOrNull { it.code.equals(code, ignoreCase = true) }?.label ?: code.uppercase()

    suspend fun translateLines(
        trackId: String,
        lines: List<String>,
        targetLang: String,
        wantTranslation: Boolean,
        wantRomanization: Boolean,
    ): List<TranslatedLineResult> = withContext(Dispatchers.IO) {
        if (lines.isEmpty() || (!wantTranslation && !wantRomanization)) {
            return@withContext emptyList()
        }
        val key = "$trackId|$targetLang|$wantTranslation|$wantRomanization|${lines.hashCode()}"
        cache[key]?.let { return@withContext it }

        val chunkSize = 20
        val out = ArrayList<TranslatedLineResult>(lines.size)

        for (start in lines.indices step chunkSize) {
            val end = (start + chunkSize).coerceAtMost(lines.size)
            val chunk = lines.subList(start, end)
            val chunkResults = fetchChunk(chunk, targetLang, wantTranslation, wantRomanization)
            out.addAll(chunkResults)
        }

        if (out.size == lines.size) {
            cache[key] = out
        }
        out
    }

    private fun fetchChunk(
        chunk: List<String>,
        targetLang: String,
        wantTranslation: Boolean,
        wantRomanization: Boolean,
    ): List<TranslatedLineResult> {
        val sanitized = chunk.map { it.replace('\n', ' ').trim() }
        val joined = sanitized.joinToString("\n")
        if (joined.isBlank()) {
            return chunk.map { TranslatedLineResult(null, null) }
        }

        val url = "https://translate.googleapis.com/translate_a/single".toHttpUrl().newBuilder()
            .addQueryParameter("client", "gtx")
            .addQueryParameter("sl", "auto")
            .addQueryParameter("tl", targetLang)
            .addQueryParameter("dt", "t")
            .addQueryParameter("dt", "rm")
            .addQueryParameter("q", joined)
            .build()

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0")
            .build()

        val apiResult = runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                if (body.isBlank()) return@use null
                parseGoogleResponse(body)
            }
        }.getOrNull()

        val translatedLines = apiResult?.first?.split('\n')
        val romanizedLines = apiResult?.second?.split('\n')

        val hasExactTranslation = translatedLines != null && translatedLines.size == sanitized.size
        val hasExactRomanization = romanizedLines != null && romanizedLines.size == sanitized.size

        if (hasExactTranslation || hasExactRomanization) {
            return sanitized.indices.map { i ->
                val orig = sanitized[i]
                val tr = if (wantTranslation) {
                    translatedLines?.getOrNull(i)?.trim()
                        ?.takeIf { it.isNotBlank() && !it.equals(orig, ignoreCase = true) }
                } else null
                val rm = if (wantRomanization) {
                    val apiRm = romanizedLines?.getOrNull(i)?.trim()?.takeIf { it.isNotBlank() }
                    apiRm ?: romanizeLocallyIfNonLatin(orig)
                } else null
                TranslatedLineResult(tr, rm)
            }
        }

        // Fallback: translate individual non-blank lines or use local romanization
        return sanitized.map { line ->
            val tr = if (wantTranslation && line.isNotBlank()) {
                fetchSingleLineTranslation(line, targetLang)
            } else null
            val rm = if (wantRomanization) romanizeLocallyIfNonLatin(line) else null
            TranslatedLineResult(tr, rm)
        }
    }

    private fun fetchSingleLineTranslation(line: String, targetLang: String): String? {
        val url = "https://translate.googleapis.com/translate_a/single".toHttpUrl().newBuilder()
            .addQueryParameter("client", "gtx")
            .addQueryParameter("sl", "auto")
            .addQueryParameter("tl", targetLang)
            .addQueryParameter("dt", "t")
            .addQueryParameter("q", line)
            .build()
        return runCatching {
            client.newCall(Request.Builder().url(url).header("User-Agent", "Mozilla/5.0").build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val body = resp.body?.string().orEmpty()
                val parsed = parseGoogleResponse(body).first.trim()
                parsed.takeIf { it.isNotBlank() && !it.equals(line, ignoreCase = true) }
            }
        }.getOrNull()
    }

    private fun parseGoogleResponse(body: String): Pair<String, String> {
        val root = JSONArray(body)
        val sentences = root.optJSONArray(0) ?: return "" to ""
        val transBuilder = StringBuilder()
        val romBuilder = StringBuilder()
        for (i in 0 until sentences.length()) {
            val seg = sentences.optJSONArray(i) ?: continue
            val t = seg.optString(0, "")
            val r = seg.optString(3, "").ifBlank { seg.optString(2, "") }
            transBuilder.append(t)
            if (r.isNotBlank()) {
                if (romBuilder.isNotEmpty() && !romBuilder.endsWith('\n')) romBuilder.append(' ')
                romBuilder.append(r)
            }
        }
        return transBuilder.toString() to romBuilder.toString()
    }

    fun romanizeLocallyIfNonLatin(text: String): String? {
        var hasHangul = false
        var hasKana = false
        for (ch in text) {
            if (ch in '\uAC00'..'\uD7A3') hasHangul = true
            if (ch in '\u3040'..'\u30FF') hasKana = true
        }
        return when {
            hasHangul -> romanizeHangul(text).takeIf { it.isNotBlank() }
            hasKana -> romanizeKana(text).takeIf { it.isNotBlank() }
            else -> null
        }
    }

    private val hangulLead = arrayOf(
        "g", "kk", "n", "d", "tt", "r", "m", "b", "pp",
        "s", "ss", "", "j", "jj", "ch", "k", "t", "p", "h",
    )
    private val hangulVowel = arrayOf(
        "a", "ae", "ya", "yae", "eo", "e", "yeo", "ye", "o", "wa", "wae",
        "oe", "yo", "u", "wo", "we", "wi", "yu", "eu", "ui", "i",
    )
    private val hangulTail = arrayOf(
        "", "k", "k", "k", "n", "n", "n", "t", "l", "l", "l", "l", "l",
        "l", "l", "l", "m", "p", "p", "t", "t", "ng", "t", "t", "k", "t", "p", "t",
    )

    private fun romanizeHangul(input: String): String {
        val sb = StringBuilder(input.length * 2)
        for (ch in input) {
            if (ch in '\uAC00'..'\uD7A3') {
                val base = ch.code - 0xAC00
                val lead = base / (21 * 28)
                val vowel = (base % (21 * 28)) / 28
                val tail = base % 28
                sb.append(hangulLead[lead]).append(hangulVowel[vowel]).append(hangulTail[tail])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private val kanaMap = mapOf(
        'あ' to "a", 'い' to "i", 'う' to "u", 'え' to "e", 'お' to "o",
        'か' to "ka", 'き' to "ki", 'く' to "ku", 'け' to "ke", 'こ' to "ko",
        'さ' to "sa", 'し' to "shi", 'す' to "su", 'せ' to "se", 'そ' to "so",
        'た' to "ta", 'ち' to "chi", 'つ' to "tsu", 'て' to "te", 'と' to "to",
        'な' to "na", 'に' to "ni", 'ぬ' to "nu", 'ね' to "ne", 'の' to "no",
        'は' to "ha", 'ひ' to "hi", 'ふ' to "fu", 'へ' to "he", 'ほ' to "ho",
        'ま' to "ma", 'み' to "mi", 'む' to "mu", 'め' to "me", 'も' to "mo",
        'や' to "ya", 'ゆ' to "yu", 'よ' to "yo",
        'ら' to "ra", 'り' to "ri", 'る' to "ru", 'れ' to "re", 'ろ' to "ro",
        'わ' to "wa", 'を' to "wo", 'ん' to "n",
        'が' to "ga", 'ぎ' to "gi", 'ぐ' to "gu", 'げ' to "ge", 'ご' to "go",
        'ざ' to "za", 'じ' to "ji", 'ず' to "zu", 'ぜ' to "ze", 'ぞ' to "zo",
        'だ' to "da", 'ぢ' to "ji", 'づ' to "zu", 'で' to "de", 'ど' to "do",
        'ば' to "ba", 'び' to "bi", 'ぶ' to "bu", 'べ' to "be", 'ぼ' to "bo",
        'ぱ' to "pa", 'ぴ' to "pi", 'ぷ' to "pu", 'ぺ' to "pe", 'ぽ' to "po",
        'ぁ' to "a", 'ぃ' to "i", 'ぅ' to "u", 'ぇ' to "e", 'ぉ' to "o",
        'ゃ' to "ya", 'ゅ' to "yu", 'ょ' to "yo", 'ー' to "-",
    )

    private fun romanizeKana(input: String): String {
        val sb = StringBuilder(input.length * 2)
        for (ch in input) {
            val normalized = if (ch in '\u30A1'..'\u30F6') (ch.code - 0x60).toChar() else ch
            val mapped = kanaMap[normalized]
            if (mapped != null) {
                sb.append(mapped)
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }
}
