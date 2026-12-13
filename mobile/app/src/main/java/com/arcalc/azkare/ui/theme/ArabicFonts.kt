package com.arcalc.azkare.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.res.ResourcesCompat
import com.arcalc.azkare.R
import java.io.File

data class ArabicFontOption(
    val key: String,
    val displayNameAr: String,
    val displayNameEn: String,
    val sample: String = "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ"
)

object ArabicFonts {

    val builtInOptions = listOf(
        ArabicFontOption("amiri", "أميري (نسخ تراثي)", "Amiri"),
        ArabicFontOption("amiri_quran", "أميري قرآن (مصحفي)", "Amiri Quran"),
        ArabicFontOption("scheherazade", "شهرزاد الجديد", "Scheherazade New"),
        ArabicFontOption("cairo", "القاهرة (عصري)", "Cairo"),
        ArabicFontOption("ibm_plex", "آي بي إم بلكس عربي", "IBM Plex Sans Arabic"),
        ArabicFontOption("noto_naskh", "نوتو نسخ عربي", "Noto Naskh Arabic")
    )

    fun resolveFontFamily(fontKey: String, customFontPath: String): FontFamily {
        if (fontKey == "custom" && customFontPath.isNotBlank()) {
            val file = File(customFontPath)
            if (file.exists() && file.canRead()) {
                val tf = runCatching { Typeface.createFromFile(file) }.getOrNull()
                if (tf != null) return FontFamily(tf)
            }
        }
        return when (fontKey) {
            "amiri" -> FontFamily(
                Font(R.font.amiri_regular, FontWeight.Normal),
                Font(R.font.amiri_bold, FontWeight.Bold)
            )
            "amiri_quran" -> FontFamily(
                Font(R.font.amiri_quran, FontWeight.Normal)
            )
            "scheherazade" -> FontFamily(
                Font(R.font.scheherazade_new_regular, FontWeight.Normal),
                Font(R.font.scheherazade_new_bold, FontWeight.Bold)
            )
            "cairo" -> FontFamily(
                Font(R.font.cairo_regular, FontWeight.Normal)
            )
            "ibm_plex" -> FontFamily(
                Font(R.font.ibm_plex_sans_arabic_regular, FontWeight.Normal),
                Font(R.font.ibm_plex_sans_arabic_bold, FontWeight.Bold)
            )
            "noto_naskh" -> FontFamily(
                Font(R.font.noto_naskh_arabic_regular, FontWeight.Normal)
            )
            else -> FontFamily(
                Font(R.font.amiri_regular, FontWeight.Normal),
                Font(R.font.amiri_bold, FontWeight.Bold)
            )
        }
    }

    fun resolveTypeface(context: Context, fontKey: String, customFontPath: String): Typeface {
        if (fontKey == "custom" && customFontPath.isNotBlank()) {
            val file = File(customFontPath)
            if (file.exists() && file.canRead()) {
                val tf = runCatching { Typeface.createFromFile(file) }.getOrNull()
                if (tf != null) return tf
            }
        }
        val resId = when (fontKey) {
            "amiri" -> R.font.amiri_regular
            "amiri_quran" -> R.font.amiri_quran
            "scheherazade" -> R.font.scheherazade_new_regular
            "cairo" -> R.font.cairo_regular
            "ibm_plex" -> R.font.ibm_plex_sans_arabic_regular
            "noto_naskh" -> R.font.noto_naskh_arabic_regular
            else -> R.font.amiri_regular
        }
        return runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull() ?: Typeface.DEFAULT
    }

    fun importCustomFont(context: Context, uri: Uri): Result<Pair<String, String>> {
        return runCatching {
            val fileName = queryDisplayName(context, uri) ?: "custom_font_${System.currentTimeMillis()}.ttf"
            require(
                fileName.endsWith(".ttf", ignoreCase = true) ||
                    fileName.endsWith(".otf", ignoreCase = true)
            ) {
                "يرجى اختيار ملف خط بصيغة .ttf أو .otf"
            }

            val dir = File(context.filesDir, "fonts").apply { mkdirs() }
            val dest = File(dir, fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_"))
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } ?: error("تعذر فتح ملف الخط")

            val tf = Typeface.createFromFile(dest)
            require(tf != null) { "ملف الخط غير صالح" }
            dest.absolutePath to fileName.substringBeforeLast('.')
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        return uri.lastPathSegment
    }
}
