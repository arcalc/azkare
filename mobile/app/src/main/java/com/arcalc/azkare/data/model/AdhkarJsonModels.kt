package com.arcalc.azkare.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class ManifestDto(
    val version: String = "1.0.0",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("sync_interval_minutes") val syncIntervalMinutes: Int = 60,
    val categories: List<ManifestCategoryDto> = emptyList()
)

@Serializable
data class ManifestCategoryDto(
    val id: String,
    @SerialName("title_ar") val titleAr: String,
    @SerialName("title_en") val titleEn: String = "",
    val icon: String = "auto_awesome",
    val order: Int = 99,
    val file: String,
    val sha256: String = "",
    @SerialName("items_count") val itemsCount: Int = 0
)

@Serializable
data class CategoryFileDto(
    val category: CategoryHeaderDto,
    val items: List<DhikrItemDto> = emptyList()
)

@Serializable
data class CategoryHeaderDto(
    val id: String,
    @SerialName("title_ar") val titleAr: String,
    @SerialName("title_en") val titleEn: String = "",
    val icon: String = "auto_awesome",
    val order: Int = 99
)

@Serializable
data class DhikrItemDto(
    val id: String,
    @SerialName("category_id") val categoryId: String,
    val title: String? = null,
    @SerialName("arabic_text") val arabicText: String,
    @SerialName("plain_text") val plainText: String = "",
    @SerialName("virtue_or_source") val virtueOrSource: String = "",
    @SerialName("repeat_count") val repeatCount: Int = 1,
    @SerialName("audio_hint") val audioHint: String? = null,
    val tags: List<String> = emptyList()
)

@Serializable
data class GitHubContentItemDto(
    val name: String,
    val path: String = "",
    val sha: String = "",
    val type: String = "file",
    @SerialName("download_url") val downloadUrl: String? = null
)

@Serializable
data class BackupCategoryDto(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val icon: String,
    val sortOrder: Int,
    val isUserCreated: Boolean
)

@Serializable
data class BackupDhikrDto(
    val id: String,
    val categoryId: String,
    val title: String?,
    val arabicText: String,
    val plainText: String,
    val virtueOrSource: String,
    val repeatCount: Int,
    val currentCount: Int,
    val completedToday: Boolean,
    val lastCompletedDate: String,
    val isFavorite: Boolean,
    val isUserCreated: Boolean,
    val audioHint: String?,
    val tags: List<String>,
    val sortOrder: Int
)

@Serializable
data class BackupSettingsDto(
    val fontKey: String = "amiri",
    val fontSizeSp: Float = 24f,
    val lineSpacingMultiplier: Float = 1.65f,
    val cardPaddingDp: Int = 20,
    val showTashkeel: Boolean = true,
    val showVirtueSource: Boolean = true,
    val keepScreenOn: Boolean = true,
    val autoAdvanceOnZero: Boolean = true,
    val vibrationIntensity: String = "MEDIUM",
    val clickSoundEnabled: Boolean = true,
    val themeId: String = "ANDALUSIAN_PARCHMENT",
    val followSystemTheme: Boolean = false,
    val syncIntervalMinutes: Int = 60,
    val wifiOnlySync: Boolean = false
)

@Serializable
data class BackupPayloadDto(
    val format: String = "azkare-backup-v1",
    val exportedAt: String,
    val customCategories: List<BackupCategoryDto> = emptyList(),
    val customAndProgressItems: List<BackupDhikrDto> = emptyList(),
    val settings: BackupSettingsDto? = null
)
