package com.arcalc.azkare.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "azkare_settings")

enum class VibrationIntensity(val labelAr: String, val durationMs: Long) {
    OFF("إيقاف", 0L),
    LIGHT("خفيف", 18L),
    MEDIUM("متوسط", 36L),
    STRONG("قوي", 65L)
}

enum class AzkareThemeId(val titleAr: String, val titleEn: String, val isDark: Boolean) {
    ANDALUSIAN_PARCHMENT("رقعة أندلسية دافئة", "Andalusian Warm Parchment", false),
    DEEP_NAVY_GOLD("أزرق ليلي وذهب مطفأ", "Deep Navy & Satin Gold", true),
    MASJID_EMERALD("زمرد المسجد", "Masjid Emerald", true),
    OLED_BLACK("أسود OLED نقي", "OLED Pure Black", true),
    SOFT_DAYLIGHT("ورق نهاري ناعم", "Soft Daylight Paper", false)
}

enum class WallpaperVerticalAlignment(val labelAr: String) {
    TOP("أعلى الشاشة"),
    CENTER("منتصف الشاشة"),
    BOTTOM("أسفل الشاشة")
}

data class AzkareSettings(
    val fontKey: String = "amiri",
    val customFontPath: String = "",
    val customFontName: String = "",
    val fontSizeSp: Float = 24f,
    val lineSpacingMultiplier: Float = 1.65f,
    val cardPaddingDp: Int = 20,
    val showTashkeel: Boolean = true,
    val showVirtueSource: Boolean = true,
    val keepScreenOn: Boolean = true,
    val autoAdvanceOnZero: Boolean = true,
    val vibrationIntensity: VibrationIntensity = VibrationIntensity.MEDIUM,
    val clickSoundEnabled: Boolean = true,
    val themeId: AzkareThemeId = AzkareThemeId.ANDALUSIAN_PARCHMENT,
    val followSystemTheme: Boolean = false,

    // Internal OTA Sync State (mandatory 24h sync, hidden from Settings UI)
    val manifestEtag: String = "",
    val lastSyncVersion: String = "1.0.0",

    // Live Wallpaper Preferences
    val wallpaperUseCustomPhoto: Boolean = false,
    val wallpaperImageUri: String = "",
    val wallpaperFontSizeSp: Float = 22f,
    val wallpaperTextOpacity: Float = 0.94f,
    val wallpaperAlignment: WallpaperVerticalAlignment = WallpaperVerticalAlignment.CENTER,
    val wallpaperCycleSeconds: Int = 60,
    val wallpaperShowSource: Boolean = true,

    // Reminders & Quiet Hours
    val periodicReminderEnabled: Boolean = false,
    val periodicIntervalMinutes: Int = 60,
    val morningReminderEnabled: Boolean = true,
    val morningTimeMinutes: Int = 6 * 60,
    val eveningReminderEnabled: Boolean = true,
    val eveningTimeMinutes: Int = 17 * 60 + 30,
    val sleepReminderEnabled: Boolean = true,
    val sleepTimeMinutes: Int = 22 * 60 + 30,
    val wakingReminderEnabled: Boolean = false,
    val wakingTimeMinutes: Int = 5 * 60 + 30,
    val quietHoursEnabled: Boolean = true,
    val quietStartMinutes: Int = 23 * 60,
    val quietEndMinutes: Int = 4 * 60 + 30
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val FONT_KEY = stringPreferencesKey("font_key")
        val CUSTOM_FONT_PATH = stringPreferencesKey("custom_font_path")
        val CUSTOM_FONT_NAME = stringPreferencesKey("custom_font_name")
        val FONT_SIZE_SP = floatPreferencesKey("font_size_sp")
        val LINE_SPACING = floatPreferencesKey("line_spacing_multiplier")
        val CARD_PADDING_DP = intPreferencesKey("card_padding_dp")
        val SHOW_TASHKEEL = booleanPreferencesKey("show_tashkeel")
        val SHOW_VIRTUE_SOURCE = booleanPreferencesKey("show_virtue_source")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val AUTO_ADVANCE = booleanPreferencesKey("auto_advance_on_zero")
        val VIBRATION = stringPreferencesKey("vibration_intensity")
        val CLICK_SOUND = booleanPreferencesKey("click_sound_enabled")
        val THEME_ID = stringPreferencesKey("theme_id")
        val FOLLOW_SYSTEM = booleanPreferencesKey("follow_system_theme")

        val MANIFEST_ETAG = stringPreferencesKey("manifest_etag")
        val LAST_SYNC_VERSION = stringPreferencesKey("last_sync_version")

        val WALLPAPER_USE_PHOTO = booleanPreferencesKey("wallpaper_use_custom_photo")
        val WALLPAPER_IMAGE_URI = stringPreferencesKey("wallpaper_image_uri")
        val WALLPAPER_FONT_SIZE = floatPreferencesKey("wallpaper_font_size_sp")
        val WALLPAPER_OPACITY = floatPreferencesKey("wallpaper_text_opacity")
        val WALLPAPER_ALIGNMENT = stringPreferencesKey("wallpaper_alignment")
        val WALLPAPER_CYCLE_SEC = intPreferencesKey("wallpaper_cycle_seconds")
        val WALLPAPER_SHOW_SOURCE = booleanPreferencesKey("wallpaper_show_source")

        val PERIODIC_ENABLED = booleanPreferencesKey("periodic_reminder_enabled")
        val PERIODIC_INTERVAL = intPreferencesKey("periodic_interval_minutes")
        val MORNING_ENABLED = booleanPreferencesKey("morning_reminder_enabled")
        val MORNING_TIME = intPreferencesKey("morning_time_minutes")
        val EVENING_ENABLED = booleanPreferencesKey("evening_reminder_enabled")
        val EVENING_TIME = intPreferencesKey("evening_time_minutes")
        val SLEEP_ENABLED = booleanPreferencesKey("sleep_reminder_enabled")
        val SLEEP_TIME = intPreferencesKey("sleep_time_minutes")
        val WAKING_ENABLED = booleanPreferencesKey("waking_reminder_enabled")
        val WAKING_TIME = intPreferencesKey("waking_time_minutes")
        val QUIET_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_START = intPreferencesKey("quiet_start_minutes")
        val QUIET_END = intPreferencesKey("quiet_end_minutes")
    }

    val settingsFlow: Flow<AzkareSettings> = context.dataStore.data.map { prefs ->
        AzkareSettings(
            fontKey = prefs[Keys.FONT_KEY] ?: "amiri",
            customFontPath = prefs[Keys.CUSTOM_FONT_PATH] ?: "",
            customFontName = prefs[Keys.CUSTOM_FONT_NAME] ?: "",
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 24f).coerceIn(16f, 44f),
            lineSpacingMultiplier = (prefs[Keys.LINE_SPACING] ?: 1.65f).coerceIn(1.3f, 2.2f),
            cardPaddingDp = (prefs[Keys.CARD_PADDING_DP] ?: 20).coerceIn(12, 32),
            showTashkeel = prefs[Keys.SHOW_TASHKEEL] ?: true,
            showVirtueSource = prefs[Keys.SHOW_VIRTUE_SOURCE] ?: true,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            autoAdvanceOnZero = prefs[Keys.AUTO_ADVANCE] ?: true,
            vibrationIntensity = prefs[Keys.VIBRATION]?.let {
                runCatching { VibrationIntensity.valueOf(it) }.getOrNull()
            } ?: VibrationIntensity.MEDIUM,
            clickSoundEnabled = prefs[Keys.CLICK_SOUND] ?: true,
            themeId = prefs[Keys.THEME_ID]?.let {
                runCatching { AzkareThemeId.valueOf(it) }.getOrNull()
            } ?: AzkareThemeId.ANDALUSIAN_PARCHMENT,
            followSystemTheme = prefs[Keys.FOLLOW_SYSTEM] ?: false,

            manifestEtag = prefs[Keys.MANIFEST_ETAG] ?: "",
            lastSyncVersion = prefs[Keys.LAST_SYNC_VERSION] ?: "1.0.0",

            wallpaperUseCustomPhoto = prefs[Keys.WALLPAPER_USE_PHOTO] ?: false,
            wallpaperImageUri = prefs[Keys.WALLPAPER_IMAGE_URI] ?: "",
            wallpaperFontSizeSp = (prefs[Keys.WALLPAPER_FONT_SIZE] ?: 22f).coerceIn(14f, 40f),
            wallpaperTextOpacity = (prefs[Keys.WALLPAPER_OPACITY] ?: 0.94f).coerceIn(0.3f, 1.0f),
            wallpaperAlignment = prefs[Keys.WALLPAPER_ALIGNMENT]?.let {
                runCatching { WallpaperVerticalAlignment.valueOf(it) }.getOrNull()
            } ?: WallpaperVerticalAlignment.CENTER,
            wallpaperCycleSeconds = prefs[Keys.WALLPAPER_CYCLE_SEC] ?: 60,
            wallpaperShowSource = prefs[Keys.WALLPAPER_SHOW_SOURCE] ?: true,

            periodicReminderEnabled = prefs[Keys.PERIODIC_ENABLED] ?: false,
            periodicIntervalMinutes = prefs[Keys.PERIODIC_INTERVAL] ?: 60,
            morningReminderEnabled = prefs[Keys.MORNING_ENABLED] ?: true,
            morningTimeMinutes = prefs[Keys.MORNING_TIME] ?: (6 * 60),
            eveningReminderEnabled = prefs[Keys.EVENING_ENABLED] ?: true,
            eveningTimeMinutes = prefs[Keys.EVENING_TIME] ?: (17 * 60 + 30),
            sleepReminderEnabled = prefs[Keys.SLEEP_ENABLED] ?: true,
            sleepTimeMinutes = prefs[Keys.SLEEP_TIME] ?: (22 * 60 + 30),
            wakingReminderEnabled = prefs[Keys.WAKING_ENABLED] ?: false,
            wakingTimeMinutes = prefs[Keys.WAKING_TIME] ?: (5 * 60 + 30),
            quietHoursEnabled = prefs[Keys.QUIET_ENABLED] ?: true,
            quietStartMinutes = prefs[Keys.QUIET_START] ?: (23 * 60),
            quietEndMinutes = prefs[Keys.QUIET_END] ?: (4 * 60 + 30)
        )
    }

    suspend fun getCurrent(): AzkareSettings = settingsFlow.first()

    suspend fun update(block: (AzkareSettings) -> AzkareSettings) {
        context.dataStore.edit { prefs ->
            val current = settingsFlow.first()
            val updated = block(current)
            prefs[Keys.FONT_KEY] = updated.fontKey
            prefs[Keys.CUSTOM_FONT_PATH] = updated.customFontPath
            prefs[Keys.CUSTOM_FONT_NAME] = updated.customFontName
            prefs[Keys.FONT_SIZE_SP] = updated.fontSizeSp
            prefs[Keys.LINE_SPACING] = updated.lineSpacingMultiplier
            prefs[Keys.CARD_PADDING_DP] = updated.cardPaddingDp
            prefs[Keys.SHOW_TASHKEEL] = updated.showTashkeel
            prefs[Keys.SHOW_VIRTUE_SOURCE] = updated.showVirtueSource
            prefs[Keys.KEEP_SCREEN_ON] = updated.keepScreenOn
            prefs[Keys.AUTO_ADVANCE] = updated.autoAdvanceOnZero
            prefs[Keys.VIBRATION] = updated.vibrationIntensity.name
            prefs[Keys.CLICK_SOUND] = updated.clickSoundEnabled
            prefs[Keys.THEME_ID] = updated.themeId.name
            prefs[Keys.FOLLOW_SYSTEM] = updated.followSystemTheme

            prefs[Keys.MANIFEST_ETAG] = updated.manifestEtag
            prefs[Keys.LAST_SYNC_VERSION] = updated.lastSyncVersion

            prefs[Keys.WALLPAPER_USE_PHOTO] = updated.wallpaperUseCustomPhoto
            prefs[Keys.WALLPAPER_IMAGE_URI] = updated.wallpaperImageUri
            prefs[Keys.WALLPAPER_FONT_SIZE] = updated.wallpaperFontSizeSp
            prefs[Keys.WALLPAPER_OPACITY] = updated.wallpaperTextOpacity
            prefs[Keys.WALLPAPER_ALIGNMENT] = updated.wallpaperAlignment.name
            prefs[Keys.WALLPAPER_CYCLE_SEC] = updated.wallpaperCycleSeconds
            prefs[Keys.WALLPAPER_SHOW_SOURCE] = updated.wallpaperShowSource

            prefs[Keys.PERIODIC_ENABLED] = updated.periodicReminderEnabled
            prefs[Keys.PERIODIC_INTERVAL] = updated.periodicIntervalMinutes
            prefs[Keys.MORNING_ENABLED] = updated.morningReminderEnabled
            prefs[Keys.MORNING_TIME] = updated.morningTimeMinutes
            prefs[Keys.EVENING_ENABLED] = updated.eveningReminderEnabled
            prefs[Keys.EVENING_TIME] = updated.eveningTimeMinutes
            prefs[Keys.SLEEP_ENABLED] = updated.sleepReminderEnabled
            prefs[Keys.SLEEP_TIME] = updated.sleepTimeMinutes
            prefs[Keys.WAKING_ENABLED] = updated.wakingReminderEnabled
            prefs[Keys.WAKING_TIME] = updated.wakingTimeMinutes
            prefs[Keys.QUIET_ENABLED] = updated.quietHoursEnabled
            prefs[Keys.QUIET_START] = updated.quietStartMinutes
            prefs[Keys.QUIET_END] = updated.quietEndMinutes
        }
    }

    suspend fun updateInternalSyncMetadata(etag: String, version: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MANIFEST_ETAG] = etag
            prefs[Keys.LAST_SYNC_VERSION] = version
        }
    }
}
