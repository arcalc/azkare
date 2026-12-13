package com.arcalc.azkare.data.sync

import android.content.Context
import com.arcalc.azkare.data.local.AzkareDao
import com.arcalc.azkare.data.local.CategoryEntity
import com.arcalc.azkare.data.local.DhikrEntity
import com.arcalc.azkare.data.model.BackupCategoryDto
import com.arcalc.azkare.data.model.BackupDhikrDto
import com.arcalc.azkare.data.model.BackupPayloadDto
import com.arcalc.azkare.data.model.BackupSettingsDto
import com.arcalc.azkare.data.model.CategoryFileDto
import com.arcalc.azkare.data.model.GitHubContentItemDto
import com.arcalc.azkare.data.model.ManifestDto
import com.arcalc.azkare.data.preferences.AzkareThemeId
import com.arcalc.azkare.data.preferences.SettingsDataStore
import com.arcalc.azkare.data.preferences.VibrationIntensity
import com.arcalc.azkare.notifications.PowerAndBatteryHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

sealed class SyncResult {
    data class Success(val version: String, val newOrUpdatedItems: Int, val categoriesSynced: Int) : SyncResult()
    data class UpToDate(val version: String) : SyncResult()
    data class Deferred(val reason: String) : SyncResult()
    data class Error(val message: String) : SyncResult()
}

class RepoSyncManager(
    private val context: Context,
    private val dao: AzkareDao,
    private val settingsStore: SettingsDataStore
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        prettyPrint = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    companion object {
        private const val RAW_BASE = "https://raw.githubusercontent.com/arcalc/azkare/main/data/adhkar"
        private const val API_CONTENTS = "https://api.github.com/repos/arcalc/azkare/contents/data/adhkar"
        private val TASHKEEL_REGEX = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06DC\\u06DF-\\u06E8\\u06EA-\\u06ED]")

        fun todayDateKey(): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return fmt.format(Date())
        }

        fun stripTashkeel(input: String): String {
            return TASHKEEL_REGEX.replace(input, "").replace('\u0671', '\u0627')
        }
    }

    suspend fun seedFromAssetsIfEmpty() = withContext(Dispatchers.IO) {
        dao.resetStaleDailyProgress(todayDateKey())
        if (dao.getCategoryCount() > 0) return@withContext

        val manifestStr = context.assets.open("adhkar/manifest.json").bufferedReader().use { it.readText() }
        val manifest = json.decodeFromString<ManifestDto>(manifestStr)

        for (catMeta in manifest.categories) {
            val fileStr = context.assets.open("adhkar/${catMeta.file}").bufferedReader().use { it.readText() }
            val parsed = parseAndValidateCategoryJson(fileStr) ?: continue
            val (categoryEntity, items) = toEntities(parsed, catMeta.file, catMeta.sha256)
            dao.mergeSyncedCategoryAndItems(categoryEntity, items)
        }
        settingsStore.updateSyncMetadata(
            etag = "",
            version = manifest.version,
            newItemsCount = 0,
            status = "بيانات مدمجة جاهزة بدون إنترنت"
        )
    }

    suspend fun syncNow(isForegroundOrManual: Boolean = false): SyncResult = withContext(Dispatchers.IO) {
        val settings = settingsStore.getCurrent()

        if (!isForegroundOrManual) {
            val deferReason = PowerAndBatteryHelper.shouldDeferBackgroundNetworkSync(
                context = context,
                wifiOnly = settings.wifiOnlySync
            )
            if (deferReason != null) {
                settingsStore.update { it.copy(lastSyncStatus = deferReason) }
                return@withContext SyncResult.Deferred(deferReason)
            }
        } else if (settings.wifiOnlySync) {
            val deferReason = PowerAndBatteryHelper.shouldDeferBackgroundNetworkSync(
                context = context,
                wifiOnly = true
            )
            if (deferReason != null && deferReason.contains("Wi-Fi")) {
                settingsStore.update { it.copy(lastSyncStatus = deferReason) }
                return@withContext SyncResult.Deferred(deferReason)
            }
        }

        try {
            val manifestReqBuilder = Request.Builder()
                .url("$RAW_BASE/manifest.json")
                .header("Accept", "application/json")
            if (settings.manifestEtag.isNotBlank() && !isForegroundOrManual) {
                manifestReqBuilder.header("If-None-Match", settings.manifestEtag)
            }

            val manifestResp = client.newCall(manifestReqBuilder.build()).execute()
            if (manifestResp.code == 304) {
                manifestResp.close()
                settingsStore.updateSyncMetadata(
                    etag = settings.manifestEtag,
                    version = settings.lastSyncVersion,
                    newItemsCount = 0,
                    status = "محدّث بالكامل (ETag)"
                )
                return@withContext SyncResult.UpToDate(settings.lastSyncVersion)
            }

            var newEtag = settings.manifestEtag
            var manifestVersion = settings.lastSyncVersion
            val filesToFetch = linkedMapOf<String, Pair<String, String>>() // fileName -> (downloadUrl, sha256)

            if (manifestResp.isSuccessful) {
                newEtag = manifestResp.header("ETag") ?: newEtag
                val body = manifestResp.body?.string().orEmpty()
                manifestResp.close()
                if (body.isNotBlank()) {
                    val manifest = json.decodeFromString<ManifestDto>(body)
                    manifestVersion = manifest.version
                    for (cat in manifest.categories) {
                        if (cat.file.endsWith(".json")) {
                            filesToFetch[cat.file] = "$RAW_BASE/${cat.file}" to cat.sha256
                        }
                    }
                }
            } else {
                manifestResp.close()
            }

            // Dynamic discovery via GitHub Contents API so newly pushed files are discovered even without manifest update
            runCatching {
                val apiReq = Request.Builder()
                    .url(API_CONTENTS)
                    .header("Accept", "application/vnd.github.v3+json")
                    .build()
                client.newCall(apiReq).execute().use { apiResp ->
                    if (apiResp.isSuccessful) {
                        val apiBody = apiResp.body?.string().orEmpty()
                        val contents = json.decodeFromString<List<GitHubContentItemDto>>(apiBody)
                        for (entry in contents) {
                            if (entry.type == "file" &&
                                entry.name.endsWith(".json") &&
                                entry.name != "manifest.json" &&
                                !filesToFetch.containsKey(entry.name)
                            ) {
                                val dlUrl = entry.downloadUrl ?: "$RAW_BASE/${entry.name}"
                                filesToFetch[entry.name] = dlUrl to entry.sha
                            }
                        }
                    }
                }
            }

            if (filesToFetch.isEmpty()) {
                val msg = "تعذر العثور على ملفات صالحة في المستودع"
                settingsStore.update { it.copy(lastSyncStatus = msg) }
                return@withContext SyncResult.Error(msg)
            }

            var totalNewOrUpdated = 0
            var categoriesSynced = 0

            for ((fileName, urlAndSha) in filesToFetch) {
                val (url, sha) = urlAndSha
                val req = Request.Builder().url(url).build()
                val bodyStr = runCatching {
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) resp.body?.string() else null
                    }
                }.getOrNull() ?: continue

                // Validate strictly in memory BEFORE touching Room
                val validated = parseAndValidateCategoryJson(bodyStr) ?: continue
                val (categoryEntity, itemEntities) = toEntities(validated, fileName, sha)
                totalNewOrUpdated += dao.mergeSyncedCategoryAndItems(categoryEntity, itemEntities)
                categoriesSynced++
            }

            val statusText = if (totalNewOrUpdated > 0) {
                "تمت المزامنة: +$totalNewOrUpdated ذكر جديد/محدث"
            } else {
                "محدّث ($categoriesSynced فئات)"
            }
            settingsStore.updateSyncMetadata(
                etag = newEtag,
                version = manifestVersion,
                newItemsCount = totalNewOrUpdated,
                status = statusText
            )
            SyncResult.Success(manifestVersion, totalNewOrUpdated, categoriesSynced)
        } catch (e: Exception) {
            val errMsg = "خطأ شبكة: ${e.localizedMessage ?: "غير معروف"}"
            settingsStore.update { it.copy(lastSyncStatus = errMsg) }
            SyncResult.Error(errMsg)
        }
    }

    private fun parseAndValidateCategoryJson(rawJson: String): CategoryFileDto? {
        return runCatching {
            val dto = json.decodeFromString<CategoryFileDto>(rawJson)
            if (dto.category.id.isBlank() || dto.category.titleAr.isBlank()) return null
            val validItems = dto.items.filter {
                it.id.isNotBlank() && it.arabicText.isNotBlank() && it.repeatCount > 0
            }
            if (validItems.isEmpty()) return null
            dto.copy(items = validItems)
        }.getOrNull()
    }

    private fun toEntities(
        dto: CategoryFileDto,
        fileName: String,
        sha256: String
    ): Pair<CategoryEntity, List<DhikrEntity>> {
        val cat = CategoryEntity(
            id = dto.category.id.trim(),
            titleAr = dto.category.titleAr.trim(),
            titleEn = dto.category.titleEn.trim(),
            icon = dto.category.icon.ifBlank { "auto_awesome" },
            sortOrder = dto.category.order,
            fileName = fileName,
            sha256 = sha256,
            isUserCreated = false,
            itemsCount = dto.items.size
        )
        val items = dto.items.mapIndexed { index, item ->
            val plain = item.plainText.ifBlank { stripTashkeel(item.arabicText) }
            DhikrEntity(
                id = item.id.trim(),
                categoryId = cat.id,
                title = item.title?.takeIf { it.isNotBlank() },
                arabicText = item.arabicText.trim(),
                plainText = plain.trim(),
                virtueOrSource = item.virtueOrSource.trim(),
                repeatCount = item.repeatCount.coerceAtLeast(1),
                currentCount = item.repeatCount.coerceAtLeast(1),
                completedToday = false,
                lastCompletedDate = "",
                isFavorite = false,
                isUserCreated = false,
                audioHint = item.audioHint,
                tagsJson = json.encodeToString(item.tags),
                sortOrder = index
            )
        }
        return cat to items
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val customCats = dao.getUserCategoriesOnce().map {
            BackupCategoryDto(
                id = it.id,
                titleAr = it.titleAr,
                titleEn = it.titleEn,
                icon = it.icon,
                sortOrder = it.sortOrder,
                isUserCreated = it.isUserCreated
            )
        }
        val itemsToBackup = dao.getAllDhikrOnce().filter {
            it.isUserCreated || it.isFavorite || it.completedToday || it.currentCount != it.repeatCount
        }.map {
            val tags = runCatching { json.decodeFromString<List<String>>(it.tagsJson) }.getOrDefault(emptyList())
            BackupDhikrDto(
                id = it.id,
                categoryId = it.categoryId,
                title = it.title,
                arabicText = it.arabicText,
                plainText = it.plainText,
                virtueOrSource = it.virtueOrSource,
                repeatCount = it.repeatCount,
                currentCount = it.currentCount,
                completedToday = it.completedToday,
                lastCompletedDate = it.lastCompletedDate,
                isFavorite = it.isFavorite,
                isUserCreated = it.isUserCreated,
                audioHint = it.audioHint,
                tags = tags,
                sortOrder = it.sortOrder
            )
        }
        val s = settingsStore.getCurrent()
        val settingsDto = BackupSettingsDto(
            fontKey = s.fontKey,
            fontSizeSp = s.fontSizeSp,
            lineSpacingMultiplier = s.lineSpacingMultiplier,
            cardPaddingDp = s.cardPaddingDp,
            showTashkeel = s.showTashkeel,
            showVirtueSource = s.showVirtueSource,
            keepScreenOn = s.keepScreenOn,
            autoAdvanceOnZero = s.autoAdvanceOnZero,
            vibrationIntensity = s.vibrationIntensity.name,
            clickSoundEnabled = s.clickSoundEnabled,
            themeId = s.themeId.name,
            followSystemTheme = s.followSystemTheme,
            syncIntervalMinutes = s.syncIntervalMinutes,
            wifiOnlySync = s.wifiOnlySync
        )
        val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val payload = BackupPayloadDto(
            exportedAt = isoFmt.format(Date()),
            customCategories = customCats,
            customAndProgressItems = itemsToBackup,
            settings = settingsDto
        )
        json.encodeToString(payload)
    }

    suspend fun importBackupJson(rawJson: String): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = json.decodeFromString<BackupPayloadDto>(rawJson)
            require(payload.format == "azkare-backup-v1") { "صيغة النسخة الاحتياطية غير مدعومة" }

            for (cat in payload.customCategories) {
                dao.upsertCategory(
                    CategoryEntity(
                        id = cat.id,
                        titleAr = cat.titleAr,
                        titleEn = cat.titleEn,
                        icon = cat.icon,
                        sortOrder = cat.sortOrder,
                        fileName = "",
                        sha256 = "",
                        isUserCreated = true,
                        itemsCount = 0
                    )
                )
            }

            var restored = 0
            for (item in payload.customAndProgressItems) {
                if (item.isUserCreated) {
                    dao.upsertDhikr(
                        DhikrEntity(
                            id = item.id,
                            categoryId = item.categoryId,
                            title = item.title,
                            arabicText = item.arabicText,
                            plainText = item.plainText.ifBlank { stripTashkeel(item.arabicText) },
                            virtueOrSource = item.virtueOrSource,
                            repeatCount = item.repeatCount.coerceAtLeast(1),
                            currentCount = item.currentCount.coerceAtLeast(0),
                            completedToday = item.completedToday,
                            lastCompletedDate = item.lastCompletedDate,
                            isFavorite = item.isFavorite,
                            isUserCreated = true,
                            audioHint = item.audioHint,
                            tagsJson = json.encodeToString(item.tags),
                            sortOrder = item.sortOrder
                        )
                    )
                    restored++
                } else {
                    val existing = dao.getDhikrById(item.categoryId, item.id)
                    if (existing != null) {
                        dao.setFavorite(item.categoryId, item.id, item.isFavorite)
                        dao.updateCounter(
                            categoryId = item.categoryId,
                            id = item.id,
                            newCount = item.currentCount.coerceIn(0, existing.repeatCount),
                            completedToday = item.completedToday,
                            date = item.lastCompletedDate
                        )
                        restored++
                    }
                }
            }

            payload.settings?.let { bs ->
                settingsStore.update { cur ->
                    cur.copy(
                        fontKey = bs.fontKey,
                        fontSizeSp = bs.fontSizeSp.coerceIn(16f, 44f),
                        lineSpacingMultiplier = bs.lineSpacingMultiplier.coerceIn(1.3f, 2.2f),
                        cardPaddingDp = bs.cardPaddingDp.coerceIn(12, 32),
                        showTashkeel = bs.showTashkeel,
                        showVirtueSource = bs.showVirtueSource,
                        keepScreenOn = bs.keepScreenOn,
                        autoAdvanceOnZero = bs.autoAdvanceOnZero,
                        vibrationIntensity = runCatching { VibrationIntensity.valueOf(bs.vibrationIntensity) }
                            .getOrDefault(cur.vibrationIntensity),
                        clickSoundEnabled = bs.clickSoundEnabled,
                        themeId = runCatching { AzkareThemeId.valueOf(bs.themeId) }
                            .getOrDefault(cur.themeId),
                        followSystemTheme = bs.followSystemTheme,
                        syncIntervalMinutes = bs.syncIntervalMinutes,
                        wifiOnlySync = bs.wifiOnlySync
                    )
                }
            }
            restored
        }
    }
}
