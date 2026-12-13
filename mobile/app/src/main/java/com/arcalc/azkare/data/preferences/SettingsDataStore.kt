package com.arcalc.azkare.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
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

    // OTA Sync
    val syncIntervalMinutes: Int = 60, // 0 = Manual Only
    val wifiOnlySync: Boolean = false,
    val manifestEtag: String = "",
    val lastSyncEpochMs: Long = 0L,
    val lastSyncVersion: String = "1.0.0",
    val lastSyncNewItemsCount: Int = 0,
    val lastSyncStatus: String = "جاهز للمزامنة",

    // Reminders & Quiet Hours
    val periodicReminderEnabled: Boolean = false,
    val periodicIntervalMinutes: Int = 60,
    val morningReminderEnabled: Boolean = true,
    val morningTimeMinutes: Int = 6 * 60,       // 06:00
    val eveningReminderEnabled: Boolean = true,
    val eveningTimeMinutes: Int = 17 * 60 + 30, // 17:30
    val sleepReminderEnabled: Boolean = true,
    val sleepTimeMinutes: Int = 22 * 60 + 30,   // 22:30
    val wakingReminderEnabled: Boolean = false,
    val wakingTimeMinutes: Int = 5 * 60 + 30,   // 05:30
    val quietHoursEnabled: Boolean = true,
    val quietStartMinutes: Int = 23 * 60,       // 23:00
    val quietEndMinutes: Int = 4 * 60 + 30      // 04:30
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

        val SYNC_INTERVAL = intPreferencesKey("sync_interval_minutes")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only_sync")
        val MANIFEST_ETAG = stringPreferencesKey("manifest_etag")
        val LAST_SYNC_MS = longPreferencesKey("last_sync_epoch_ms")
        val LAST_SYNC_VERSION = stringPreferencesKey("last_sync_version")
        val LAST_SYNC_NEW_COUNT = intPreferencesKey("last_sync_new_items_count")
        val LAST_SYNC_STATUS = stringPreferencesKey("last_sync_status")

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

            syncIntervalMinutes = prefs[Keys.SYNC_INTERVAL] ?: 60,
            wifiOnlySync = prefs[Keys.WIFI_ONLY] ?: false,
            manifestEtag = prefs[Keys.MANIFEST_ETAG] ?: "",
            lastSyncEpochMs = prefs[Keys.LAST_SYNC_MS] ?: 0L,
            lastSyncVersion = prefs[Keys.LAST_SYNC_VERSION] ?: "1.0.0",
            lastSyncNewItemsCount = prefs[Keys.LAST_SYNC_NEW_COUNT] ?: 0,
            lastSyncStatus = prefs[Keys.LAST_SYNC_STATUS] ?: "جاهز للمزامنة",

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

            prefs[Keys.SYNC_INTERVAL] = updated.syncIntervalMinutes
            prefs[Keys.WIFI_ONLY] = updated.wifiOnlySync
            prefs[Keys.MANIFEST_ETAG] = updated.manifestEtag
            prefs[Keys.LAST_SYNC_MS] = updated.lastSyncEpochMs
            prefs[Keys.LAST_SYNC_VERSION] = updated.lastSyncVersion
            prefs[Keys.LAST_SYNC_NEW_COUNT] = updated.lastSyncNewItemsCount
            prefs[Keys.LAST_SYNC_STATUS] = updated.lastSyncStatus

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

    suspend fun updateSyncMetadata(
        etag: String,
        version: String,
        newItemsCount: Int,
        status: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.MANIFEST_ETAG] = etag
            prefs[Keys.LAST_SYNC_MS] = System.currentTimeMillis()
            prefs[Keys.LAST_SYNC_VERSION] = version
            prefs[Keys.LAST_SYNC_NEW_COUNT] = newItemsCount
            prefs[Keys.LAST_SYNC_STATUS] = status
        }
    }
}
