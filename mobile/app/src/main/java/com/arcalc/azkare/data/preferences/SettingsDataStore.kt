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

enum class WallpaperPositionMode(val labelAr: String) {
    AUTO("تلقائي ذكي"),
    MANUAL("يدوي حر")
}

enum class WallpaperAutoPreset(
    val labelAr: String,
    val homeY: Float,
    val lockY: Float
) {
    SMART_AUTO_SAFE("تلقائي متوازن (Smart Auto-Safe)", 0.48f, 0.56f),
    BELOW_TOP_WIDGET("أسفل الويدجت العلوي", 0.36f, 0.54f),
    ABOVE_APP_DOCK("أعلى شريط التطبيقات", 0.64f, 0.68f),
    ANTI_BURN_IN("تبديل تلقائي ذكي (Anti-Burn-in)", 0.48f, 0.56f)
}

enum class WallpaperCategoryFilter(val labelAr: String, val categoryIds: List<String>) {
    ALL("جميع الأذكار", emptyList()),
    MORNING_EVENING("الصباح والمساء", listOf("morning", "evening")),
    QURANIC_DUAS("أدعية قرآنية ونبوية", listOf("quranic_duas", "prophetic_duas")),
    SHORT_TASBIH("تسابيح قصيرة", listOf("tasbih")),
    SLEEP_WAKING("النوم والاستيقاظ", listOf("sleep", "waking"))
}

data class WallpaperScreenProfile(
    val useCustomPhoto: Boolean = false,
    val imageUri: String = "",
    val positionMode: WallpaperPositionMode = WallpaperPositionMode.AUTO,
    val autoPreset: WallpaperAutoPreset = WallpaperAutoPreset.SMART_AUTO_SAFE,
    val xPercent: Float = 0.50f,
    val yPercent: Float = 0.48f,
    val maxWidthPercent: Float = 0.88f,
    val fontKey: String = "amiri",
    val fontSizeSp: Float = 22f,
    val textOpacity: Float = 0.94f,
    val scrimOpacity: Float = 0.45f,
    val showTashkeel: Boolean = true,
    val showSource: Boolean = true,
    val categoryFilter: WallpaperCategoryFilter = WallpaperCategoryFilter.ALL,
    val cycleSeconds: Int = 60, // 0 = on every unlock / double-tap
    val shuffleMode: Boolean = false
)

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

    // Live Wallpaper Preferences (Independent Home Screen vs. Lock Screen)
    val lockScreenSeparateEnabled: Boolean = false,
    val wallpaperMultiPageEnabled: Boolean = true,
    val homeWallpaper: WallpaperScreenProfile = WallpaperScreenProfile(yPercent = 0.48f),
    val lockWallpaper: WallpaperScreenProfile = WallpaperScreenProfile(yPercent = 0.56f),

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

    companion object {
        const val WALLPAPER_STATE_PREFS = "azkare_wallpaper_state"
        const val KEY_WALLPAPER_SETTINGS_PING = "settings_ping_ms"
    }

    private class ProfileKeys(prefix: String) {
        val USE_PHOTO = booleanPreferencesKey("${prefix}_use_custom_photo")
        val IMAGE_URI = stringPreferencesKey("${prefix}_image_uri")
        val POS_MODE = stringPreferencesKey("${prefix}_position_mode")
        val AUTO_PRESET = stringPreferencesKey("${prefix}_auto_preset")
        val X_PERCENT = floatPreferencesKey("${prefix}_x_percent")
        val Y_PERCENT = floatPreferencesKey("${prefix}_y_percent")
        val MAX_WIDTH = floatPreferencesKey("${prefix}_max_width_percent")
        val FONT_KEY = stringPreferencesKey("${prefix}_font_key")
        val FONT_SIZE = floatPreferencesKey("${prefix}_font_size_sp")
        val TEXT_OPACITY = floatPreferencesKey("${prefix}_text_opacity")
        val SCRIM_OPACITY = floatPreferencesKey("${prefix}_scrim_opacity")
        val SHOW_TASHKEEL = booleanPreferencesKey("${prefix}_show_tashkeel")
        val SHOW_SOURCE = booleanPreferencesKey("${prefix}_show_source")
        val CATEGORY_FILTER = stringPreferencesKey("${prefix}_category_filter")
        val CYCLE_SEC = intPreferencesKey("${prefix}_cycle_seconds")
        val SHUFFLE = booleanPreferencesKey("${prefix}_shuffle_mode")
    }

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

        val LOCK_SEPARATE_ENABLED = booleanPreferencesKey("wallpaper_lock_separate_enabled")
        val MULTI_PAGE_ENABLED = booleanPreferencesKey("wallpaper_multi_page_enabled")

        // Legacy fallback keys for smooth upgrade
        val LEGACY_WP_USE_PHOTO = booleanPreferencesKey("wallpaper_use_custom_photo")
        val LEGACY_WP_IMAGE_URI = stringPreferencesKey("wallpaper_image_uri")
        val LEGACY_WP_FONT_SIZE = floatPreferencesKey("wallpaper_font_size_sp")
        val LEGACY_WP_OPACITY = floatPreferencesKey("wallpaper_text_opacity")
        val LEGACY_WP_CYCLE_SEC = intPreferencesKey("wallpaper_cycle_seconds")
        val LEGACY_WP_SHOW_SOURCE = booleanPreferencesKey("wallpaper_show_source")

        val HOME_WP = ProfileKeys("wp_home")
        val LOCK_WP = ProfileKeys("wp_lock")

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

    private fun readProfile(
        prefs: Preferences,
        keys: ProfileKeys,
        defaultY: Float,
        fallbackPhoto: Boolean = false,
        fallbackUri: String = "",
        fallbackFontSize: Float = 22f,
        fallbackOpacity: Float = 0.94f,
        fallbackCycle: Int = 60,
        fallbackSource: Boolean = true,
        fallbackFontKey: String = "amiri",
        fallbackTashkeel: Boolean = true
    ): WallpaperScreenProfile {
        return WallpaperScreenProfile(
            useCustomPhoto = prefs[keys.USE_PHOTO] ?: fallbackPhoto,
            imageUri = prefs[keys.IMAGE_URI] ?: fallbackUri,
            positionMode = prefs[keys.POS_MODE]?.let {
                runCatching { WallpaperPositionMode.valueOf(it) }.getOrNull()
            } ?: WallpaperPositionMode.AUTO,
            autoPreset = prefs[keys.AUTO_PRESET]?.let {
                runCatching { WallpaperAutoPreset.valueOf(it) }.getOrNull()
            } ?: WallpaperAutoPreset.SMART_AUTO_SAFE,
            xPercent = (prefs[keys.X_PERCENT] ?: 0.50f).coerceIn(0.05f, 0.95f),
            yPercent = (prefs[keys.Y_PERCENT] ?: defaultY).coerceIn(0.10f, 0.90f),
            maxWidthPercent = (prefs[keys.MAX_WIDTH] ?: 0.88f).coerceIn(0.60f, 0.96f),
            fontKey = prefs[keys.FONT_KEY] ?: fallbackFontKey,
            fontSizeSp = (prefs[keys.FONT_SIZE] ?: fallbackFontSize).coerceIn(14f, 40f),
            textOpacity = (prefs[keys.TEXT_OPACITY] ?: fallbackOpacity).coerceIn(0.35f, 1.0f),
            scrimOpacity = (prefs[keys.SCRIM_OPACITY] ?: 0.45f).coerceIn(0.0f, 0.85f),
            showTashkeel = prefs[keys.SHOW_TASHKEEL] ?: fallbackTashkeel,
            showSource = prefs[keys.SHOW_SOURCE] ?: fallbackSource,
            categoryFilter = prefs[keys.CATEGORY_FILTER]?.let {
                runCatching { WallpaperCategoryFilter.valueOf(it) }.getOrNull()
            } ?: WallpaperCategoryFilter.ALL,
            cycleSeconds = prefs[keys.CYCLE_SEC] ?: fallbackCycle,
            shuffleMode = prefs[keys.SHUFFLE] ?: false
        )
    }

    private fun writeProfile(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        keys: ProfileKeys,
        profile: WallpaperScreenProfile
    ) {
        prefs[keys.USE_PHOTO] = profile.useCustomPhoto
        prefs[keys.IMAGE_URI] = profile.imageUri
        prefs[keys.POS_MODE] = profile.positionMode.name
        prefs[keys.AUTO_PRESET] = profile.autoPreset.name
        prefs[keys.X_PERCENT] = profile.xPercent.coerceIn(0.05f, 0.95f)
        prefs[keys.Y_PERCENT] = profile.yPercent.coerceIn(0.10f, 0.90f)
        prefs[keys.MAX_WIDTH] = profile.maxWidthPercent.coerceIn(0.60f, 0.96f)
        prefs[keys.FONT_KEY] = profile.fontKey
        prefs[keys.FONT_SIZE] = profile.fontSizeSp.coerceIn(14f, 40f)
        prefs[keys.TEXT_OPACITY] = profile.textOpacity.coerceIn(0.35f, 1.0f)
        prefs[keys.SCRIM_OPACITY] = profile.scrimOpacity.coerceIn(0.0f, 0.85f)
        prefs[keys.SHOW_TASHKEEL] = profile.showTashkeel
        prefs[keys.SHOW_SOURCE] = profile.showSource
        prefs[keys.CATEGORY_FILTER] = profile.categoryFilter.name
        prefs[keys.CYCLE_SEC] = profile.cycleSeconds
        prefs[keys.SHUFFLE] = profile.shuffleMode
    }

    val settingsFlow: Flow<AzkareSettings> = context.dataStore.data.map { prefs ->
        val appFontKey = prefs[Keys.FONT_KEY] ?: "amiri"
        val appTashkeel = prefs[Keys.SHOW_TASHKEEL] ?: true
        val legacyPhoto = prefs[Keys.LEGACY_WP_USE_PHOTO] ?: false
        val legacyUri = prefs[Keys.LEGACY_WP_IMAGE_URI] ?: ""
        val legacySize = (prefs[Keys.LEGACY_WP_FONT_SIZE] ?: 22f).coerceIn(14f, 40f)
        val legacyOpacity = (prefs[Keys.LEGACY_WP_OPACITY] ?: 0.94f).coerceIn(0.35f, 1.0f)
        val legacyCycle = prefs[Keys.LEGACY_WP_CYCLE_SEC] ?: 60
        val legacySource = prefs[Keys.LEGACY_WP_SHOW_SOURCE] ?: true

        val homeProfile = readProfile(
            prefs = prefs,
            keys = Keys.HOME_WP,
            defaultY = 0.48f,
            fallbackPhoto = legacyPhoto,
            fallbackUri = legacyUri,
            fallbackFontSize = legacySize,
            fallbackOpacity = legacyOpacity,
            fallbackCycle = legacyCycle,
            fallbackSource = legacySource,
            fallbackFontKey = appFontKey,
            fallbackTashkeel = appTashkeel
        )
        val lockProfile = readProfile(
            prefs = prefs,
            keys = Keys.LOCK_WP,
            defaultY = 0.56f,
            fallbackPhoto = legacyPhoto,
            fallbackUri = legacyUri,
            fallbackFontSize = legacySize,
            fallbackOpacity = legacyOpacity,
            fallbackCycle = legacyCycle,
            fallbackSource = legacySource,
            fallbackFontKey = appFontKey,
            fallbackTashkeel = appTashkeel
        )

        AzkareSettings(
            fontKey = appFontKey,
            customFontPath = prefs[Keys.CUSTOM_FONT_PATH] ?: "",
            customFontName = prefs[Keys.CUSTOM_FONT_NAME] ?: "",
            fontSizeSp = (prefs[Keys.FONT_SIZE_SP] ?: 24f).coerceIn(16f, 44f),
            lineSpacingMultiplier = (prefs[Keys.LINE_SPACING] ?: 1.65f).coerceIn(1.3f, 2.2f),
            cardPaddingDp = (prefs[Keys.CARD_PADDING_DP] ?: 20).coerceIn(12, 32),
            showTashkeel = appTashkeel,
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

            lockScreenSeparateEnabled = prefs[Keys.LOCK_SEPARATE_ENABLED] ?: false,
            wallpaperMultiPageEnabled = prefs[Keys.MULTI_PAGE_ENABLED] ?: true,
            homeWallpaper = homeProfile,
            lockWallpaper = lockProfile,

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

            prefs[Keys.LOCK_SEPARATE_ENABLED] = updated.lockScreenSeparateEnabled
            prefs[Keys.MULTI_PAGE_ENABLED] = updated.wallpaperMultiPageEnabled
            writeProfile(prefs, Keys.HOME_WP, updated.homeWallpaper)
            writeProfile(prefs, Keys.LOCK_WP, updated.lockWallpaper)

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
        // Ping SharedPreferences so any active WallpaperService.Engine reloads immediately
        context.getSharedPreferences(WALLPAPER_STATE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_WALLPAPER_SETTINGS_PING, System.currentTimeMillis())
            .apply()
    }

    suspend fun updateInternalSyncMetadata(etag: String, version: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MANIFEST_ETAG] = etag
            prefs[Keys.LAST_SYNC_VERSION] = version
        }
    }
}
