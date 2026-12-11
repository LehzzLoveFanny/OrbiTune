package app.orbitune.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Typeface as ComposeTypeface
import androidx.core.content.res.ResourcesCompat
import app.orbitune.R
import app.orbitune.data.model.NowPlayingConfig
import app.orbitune.data.model.PlayerFontPreset
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

@Immutable
data class ResolvedPlayerFont(
    val fontFamily: FontFamily,
    val fontWeight: FontWeight,
    val hasInstalledAsset: Boolean,
    val isUsingCustomFile: Boolean,
)

data class ImportedFontResult(
    val path: String,
    val displayName: String,
)

object PlayerFontManager {
    private const val CUSTOM_DIR = "custom_fonts"
    private const val PRESET_DIR = "preset_fonts"
    private const val MAX_FONT_BYTES = 20 * 1024 * 1024L

    val supportedWeightLevels: List<Int> = listOf(300, 400, 500, 600, 700, 800)

    fun importCustomFont(
        context: Context,
        uri: Uri,
        targetPreset: PlayerFontPreset? = null,
    ): Result<ImportedFontResult> = runCatching {
        val resolver = context.contentResolver
        var rawName = "custom_font.ttf"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { rawName = it }
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        val size = cursor.getLong(sizeIdx)
                        require(size in 1..MAX_FONT_BYTES) { "Font file too large or empty" }
                    }
                }
            }

        val lowerName = rawName.lowercase()
        val ext = when {
            lowerName.endsWith(".otf") -> "otf"
            lowerName.endsWith(".ttf") -> "ttf"
            else -> "ttf"
        }

        val tempFile = File.createTempFile("orbitune_font_check_", ".$ext", context.cacheDir)
        try {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val copied = input.copyTo(output)
                    require(copied in 64..MAX_FONT_BYTES) { "Invalid font file size" }
                }
            } ?: error("Cannot open font URI")

            require(hasFontSignature(tempFile) || lowerName.endsWith(".ttf") || lowerName.endsWith(".otf")) {
                "Unsupported file format; please choose .ttf or .otf"
            }

            // Verify Android can parse the font file cleanly before saving
            val parsed = Typeface.createFromFile(tempFile)
            requireNotNull(parsed) { "Failed to parse font typeface" }

            val destFile = if (targetPreset != null && !targetPreset.resKey.isNullOrBlank()) {
                val dir = File(context.filesDir, PRESET_DIR).apply { mkdirs() }
                File(dir, "${targetPreset.resKey}.$ext").also { target ->
                    // Clean up alternate extension if replacing .ttf with .otf or vice versa
                    File(dir, "${targetPreset.resKey}.ttf").takeIf { it != target }?.delete()
                    File(dir, "${targetPreset.resKey}.otf").takeIf { it != target }?.delete()
                }
            } else {
                val dir = File(context.filesDir, CUSTOM_DIR).apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() }
                File(dir, "active_custom_font.$ext")
            }

            tempFile.copyTo(destFile, overwrite = true)
            val cleanDisplayName = rawName
                .substringBeforeLast('.')
                .replace('_', ' ')
                .ifBlank { "Custom Font" }

            ImportedFontResult(
                path = destFile.absolutePath,
                displayName = cleanDisplayName,
            )
        } finally {
            tempFile.delete()
        }
    }

    fun clearPresetOverride(context: Context, preset: PlayerFontPreset) {
        val key = preset.resKey ?: return
        val dir = File(context.filesDir, PRESET_DIR)
        File(dir, "$key.ttf").delete()
        File(dir, "$key.otf").delete()
    }

    fun hasFontAssetForPreset(context: Context, preset: PlayerFontPreset): Boolean {
        val key = preset.resKey ?: return preset == PlayerFontPreset.SYSTEM_DEFAULT
        if (findPresetOverrideFile(context, key) != null) return true
        if (bundledFontResId(preset) != 0) return true
        val resId = context.resources.getIdentifier(key, "font", context.packageName)
        return resId != 0
    }

    private fun bundledFontResId(preset: PlayerFontPreset): Int = when (preset) {
        PlayerFontPreset.SANSERIFFIC -> R.font.sanseriffic
        PlayerFontPreset.ROMAN_SERIF -> R.font.roman_serif
        PlayerFontPreset.NEGARA_SERIF -> R.font.negara_serif
        PlayerFontPreset.TRUEBO_SERIF -> R.font.truebo_serif
        PlayerFontPreset.URSA_SERIF -> R.font.ursa_serif
        else -> 0
    }

    fun resolveFont(
        context: Context,
        config: NowPlayingConfig,
    ): ResolvedPlayerFont = resolveFont(
        context = context,
        preset = config.fontPreset,
        weightLevel = config.fontWeightLevel,
        customFontPath = config.customFontPath,
    )

    fun resolveFont(
        context: Context,
        preset: PlayerFontPreset,
        weightLevel: Int,
        customFontPath: String?,
    ): ResolvedPlayerFont {
        val clampedWeight = weightLevel.coerceIn(300, 800)
        val composeWeight = FontWeight(clampedWeight)

        var isCustomFile = false
        var hasAsset = preset == PlayerFontPreset.SYSTEM_DEFAULT

        val baseTypeface: Typeface = when (preset) {
            PlayerFontPreset.SYSTEM_DEFAULT -> {
                hasAsset = true
                runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) }.getOrNull()
                    ?: Typeface.DEFAULT
            }

            PlayerFontPreset.CUSTOM -> {
                val file = customFontPath?.let(::File)?.takeIf { it.exists() && it.length() > 64 }
                if (file != null) {
                    val loaded = runCatching { Typeface.createFromFile(file) }.getOrNull()
                    if (loaded != null) {
                        isCustomFile = true
                        hasAsset = true
                        loaded
                    } else {
                        Typeface.DEFAULT
                    }
                } else {
                    Typeface.DEFAULT
                }
            }

            PlayerFontPreset.SANSERIFFIC,
            PlayerFontPreset.ROMAN_SERIF,
            PlayerFontPreset.NEGARA_SERIF,
            PlayerFontPreset.TRUEBO_SERIF,
            PlayerFontPreset.URSA_SERIF -> {
                val key = preset.resKey
                val overrideFile = key?.let { findPresetOverrideFile(context, it) }
                val resId = bundledFontResId(preset).takeIf { it != 0 }
                    ?: if (key != null) context.resources.getIdentifier(key, "font", context.packageName) else 0
                val fromOverride = overrideFile?.let { file ->
                    runCatching { Typeface.createFromFile(file) }.getOrNull()
                }
                val fromRes = if (fromOverride == null && resId != 0) {
                    runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull()
                } else {
                    null
                }
                if (fromOverride != null || fromRes != null) {
                    hasAsset = true
                    isCustomFile = fromOverride != null
                    fromOverride ?: fromRes ?: Typeface.SERIF
                } else {
                    // Graceful distinct fallback until user supplies the .ttf/.otf font file
                    fallbackTypefaceForPreset(context, preset)
                }
            }
        }

        val weightedTypeface = applyWeight(baseTypeface, clampedWeight)
        return ResolvedPlayerFont(
            fontFamily = FontFamily(ComposeTypeface(weightedTypeface)),
            fontWeight = composeWeight,
            hasInstalledAsset = hasAsset,
            isUsingCustomFile = isCustomFile,
        )
    }

    private fun fallbackTypefaceForPreset(context: Context, preset: PlayerFontPreset): Typeface {
        return when (preset) {
            PlayerFontPreset.SANSERIFFIC ->
                runCatching { ResourcesCompat.getFont(context, R.font.outfit) }.getOrNull()
                    ?: Typeface.SANS_SERIF
            PlayerFontPreset.ROMAN_SERIF -> Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            PlayerFontPreset.NEGARA_SERIF -> Typeface.create("serif", Typeface.NORMAL)
            PlayerFontPreset.TRUEBO_SERIF -> Typeface.create(Typeface.SERIF, Typeface.BOLD)
            PlayerFontPreset.URSA_SERIF -> Typeface.create("serif", Typeface.ITALIC)
            else -> Typeface.DEFAULT
        }
    }

    private fun applyWeight(base: Typeface, weight: Int): Typeface {
        val clamped = weight.coerceIn(100, 900)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            Typeface.create(base, clamped, base.isItalic)
        } else {
            val style = when {
                clamped >= 600 && base.isItalic -> Typeface.BOLD_ITALIC
                clamped >= 600 -> Typeface.BOLD
                base.isItalic -> Typeface.ITALIC
                else -> Typeface.NORMAL
            }
            Typeface.create(base, style)
        }
    }

    private fun findPresetOverrideFile(context: Context, key: String): File? {
        val dir = File(context.filesDir, PRESET_DIR)
        val ttf = File(dir, "$key.ttf").takeIf { it.exists() && it.length() > 64 }
        if (ttf != null) return ttf
        return File(dir, "$key.otf").takeIf { it.exists() && it.length() > 64 }
    }

    private fun hasFontSignature(file: File): Boolean {
        return runCatching {
            val header = ByteArray(4)
            FileInputStream(file).use { stream ->
                if (stream.read(header) < 4) return false
            }
            val b0 = header[0].toInt() and 0xFF
            val b1 = header[1].toInt() and 0xFF
            val b2 = header[2].toInt() and 0xFF
            val b3 = header[3].toInt() and 0xFF
            val isTtf = b0 == 0x00 && b1 == 0x01 && b2 == 0x00 && b3 == 0x00
            val tag = String(header, Charsets.US_ASCII)
            isTtf || tag == "OTTO" || tag == "true" || tag == "ttcf"
        }.getOrDefault(false)
    }
}
