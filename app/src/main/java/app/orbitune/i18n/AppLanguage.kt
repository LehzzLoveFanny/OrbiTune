package app.orbitune.i18n

enum class AppLanguage(
    val code: String,
    val ytHl: String,
    val nativeName: String,
    val englishName: String,
) {
    INDONESIAN("id", "id", "Bahasa Indonesia", "Indonesian"),
    ENGLISH("en", "en", "English", "English"),
    MALAY("ms", "ms", "Bahasa Melayu", "Malay"),
    JAPANESE("ja", "ja", "日本語", "Japanese"),
    KOREAN("ko", "ko", "한국어", "Korean"),
    CHINESE_SIMPLIFIED("zh-CN", "zh-CN", "简体中文", "Chinese (Simplified)"),
    CHINESE_TRADITIONAL("zh-TW", "zh-TW", "繁體中文", "Chinese (Traditional)"),
    SPANISH("es", "es", "Español", "Spanish"),
    PORTUGUESE("pt", "pt", "Português", "Portuguese"),
    FRENCH("fr", "fr", "Français", "French"),
    GERMAN("de", "de", "Deutsch", "German"),
    ITALIAN("it", "it", "Italiano", "Italian"),
    RUSSIAN("ru", "ru", "Русский", "Russian"),
    ARABIC("ar", "ar", "العربية", "Arabic"),
    HINDI("hi", "hi", "हिन्दी", "Hindi"),
    THAI("th", "th", "ภาษาไทย", "Thai"),
    VIETNAMESE("vi", "vi", "Tiếng Việt", "Vietnamese"),
    TURKISH("tr", "tr", "Türkçe", "Turkish");

    companion object {
        fun fromCode(code: String?): AppLanguage {
            if (code.isNullOrBlank()) return INDONESIAN
            return entries.firstOrNull {
                it.code.equals(code, ignoreCase = true) || it.name.equals(code, ignoreCase = true)
            } ?: INDONESIAN
        }
    }
}
