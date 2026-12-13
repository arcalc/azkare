package com.arcalc.azkare.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.arcalc.azkare.AzkareApp
import com.arcalc.azkare.data.local.CategoryEntity
import com.arcalc.azkare.data.local.CategoryWithStats
import com.arcalc.azkare.data.local.DhikrEntity
import com.arcalc.azkare.data.preferences.AzkareSettings
import com.arcalc.azkare.data.preferences.AzkareThemeId
import com.arcalc.azkare.data.preferences.VibrationIntensity
import com.arcalc.azkare.data.sync.HourlyAdhkarSyncWorker
import com.arcalc.azkare.data.sync.RepoSyncManager
import com.arcalc.azkare.data.sync.SyncResult
import com.arcalc.azkare.notifications.ReminderScheduler
import com.arcalc.azkare.ui.theme.ArabicFonts
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as AzkareApp
    private val dao = app.container.dao
    private val settingsStore = app.container.settingsStore
    private val syncManager = app.container.repoSyncManager

    val settings: StateFlow<AzkareSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AzkareSettings())

    val categories: StateFlow<List<CategoryWithStats>> =
        dao.observeCategoriesWithStats(RepoSyncManager.todayDateKey())
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favorites: StateFlow<List<DhikrEntity>> = dao.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val userCustomDhikr: StateFlow<List<DhikrEntity>> = dao.observeUserCreatedDhikr()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val searchResults: StateFlow<List<DhikrEntity>> = _searchQuery
        .flatMapLatest { q ->
            if (q.isBlank()) flowOf(emptyList()) else dao.searchAdhkar(q.trim())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        viewModelScope.launch {
            syncManager.seedFromAssetsIfEmpty()
            // Lightweight ETag check on launch
            syncNow(isForegroundOrManual = false)
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun setSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun observeCategoryItems(categoryId: String): Flow<List<DhikrEntity>> =
        dao.observeDhikrByCategory(categoryId)

    fun syncNow(isForegroundOrManual: Boolean = true) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            val result = syncManager.syncNow(isForegroundOrManual = isForegroundOrManual)
            _isSyncing.value = false
            if (isForegroundOrManual) {
                _snackbarMessage.value = when (result) {
                    is SyncResult.Success -> if (result.newOrUpdatedItems > 0) {
                        "تمت المزامنة: ${result.newOrUpdatedItems} ذكر جديد/محدث"
                    } else {
                        "جميع الأذكار محدثة (${result.version})"
                    }
                    is SyncResult.UpToDate -> "جميع الأذكار محدثة (${result.version})"
                    is SyncResult.Deferred -> result.reason
                    is SyncResult.Error -> result.message
                }
            }
        }
    }

    fun decrementDhikr(dhikr: DhikrEntity) {
        viewModelScope.launch {
            if (dhikr.currentCount <= 0) return@launch
            val next = (dhikr.currentCount - 1).coerceAtLeast(0)
            dao.updateCounter(
                categoryId = dhikr.categoryId,
                id = dhikr.id,
                newCount = next,
                completedToday = next == 0,
                date = RepoSyncManager.todayDateKey()
            )
        }
    }

    fun resetDhikr(dhikr: DhikrEntity) {
        viewModelScope.launch {
            dao.updateCounter(
                categoryId = dhikr.categoryId,
                id = dhikr.id,
                newCount = dhikr.repeatCount,
                completedToday = false,
                date = RepoSyncManager.todayDateKey()
            )
        }
    }

    fun resetCategory(categoryId: String) {
        viewModelScope.launch {
            dao.resetCategoryCounters(categoryId)
            _snackbarMessage.value = "تمت إعادة ضبط عدادات القسم"
        }
    }

    fun toggleFavorite(dhikr: DhikrEntity) {
        viewModelScope.launch {
            dao.setFavorite(dhikr.categoryId, dhikr.id, !dhikr.isFavorite)
        }
    }

    fun createCustomCategory(titleAr: String) {
        val clean = titleAr.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            val id = "custom_${UUID.randomUUID().toString().take(8)}"
            dao.upsertCategory(
                CategoryEntity(
                    id = id,
                    titleAr = clean,
                    titleEn = clean,
                    icon = "bookmark",
                    sortOrder = 100,
                    fileName = "",
                    sha256 = "",
                    isUserCreated = true,
                    itemsCount = 0
                )
            )
            _snackbarMessage.value = "تم إنشاء التصنيف: $clean"
        }
    }

    fun deleteCustomCategory(categoryId: String) {
        viewModelScope.launch {
            dao.deleteUserDhikrByCategory(categoryId)
            dao.deleteUserCategory(categoryId)
            _snackbarMessage.value = "تم حذف التصنيف المخصص"
        }
    }

    fun saveCustomDhikr(
        categoryId: String,
        existingId: String?,
        title: String?,
        arabicText: String,
        virtueOrSource: String,
        repeatCount: Int
    ) {
        val text = arabicText.trim()
        if (text.isBlank()) return
        viewModelScope.launch {
            val id = existingId ?: "user_${UUID.randomUUID().toString().take(8)}"
            val safeCount = repeatCount.coerceIn(1, 10_000)
            dao.upsertDhikr(
                DhikrEntity(
                    id = id,
                    categoryId = categoryId,
                    title = title?.trim()?.takeIf { it.isNotBlank() },
                    arabicText = text,
                    plainText = RepoSyncManager.stripTashkeel(text),
                    virtueOrSource = virtueOrSource.trim(),
                    repeatCount = safeCount,
                    currentCount = safeCount,
                    completedToday = false,
                    lastCompletedDate = "",
                    isFavorite = false,
                    isUserCreated = true,
                    audioHint = null,
                    tagsJson = "[\"مخصص\"]",
                    sortOrder = 999
                )
            )
            _snackbarMessage.value = "تم حفظ الذكر"
        }
    }

    fun deleteCustomDhikr(categoryId: String, id: String) {
        viewModelScope.launch {
            dao.deleteUserDhikr(categoryId, id)
            _snackbarMessage.value = "تم حذف الذكر المخصص"
        }
    }

    fun updateSettings(transform: (AzkareSettings) -> AzkareSettings) {
        viewModelScope.launch {
            settingsStore.update(transform)
            val updated = settingsStore.getCurrent()
            HourlyAdhkarSyncWorker.schedule(
                context = app,
                intervalMinutes = updated.syncIntervalMinutes,
                wifiOnly = updated.wifiOnlySync
            )
            ReminderScheduler.rescheduleAll(app, updated)
        }
    }

    fun setTheme(themeId: AzkareThemeId) = updateSettings { it.copy(themeId = themeId) }
    fun setFollowSystemTheme(follow: Boolean) = updateSettings { it.copy(followSystemTheme = follow) }
    fun setFontKey(fontKey: String) = updateSettings { it.copy(fontKey = fontKey) }
    fun setFontSize(sp: Float) = updateSettings { it.copy(fontSizeSp = sp.coerceIn(16f, 44f)) }
    fun setLineSpacing(mult: Float) = updateSettings { it.copy(lineSpacingMultiplier = mult.coerceIn(1.3f, 2.2f)) }
    fun setCardPadding(dp: Int) = updateSettings { it.copy(cardPaddingDp = dp.coerceIn(12, 32)) }
    fun setShowTashkeel(show: Boolean) = updateSettings { it.copy(showTashkeel = show) }
    fun setShowVirtueSource(show: Boolean) = updateSettings { it.copy(showVirtueSource = show) }
    fun setKeepScreenOn(keep: Boolean) = updateSettings { it.copy(keepScreenOn = keep) }
    fun setAutoAdvance(auto: Boolean) = updateSettings { it.copy(autoAdvanceOnZero = auto) }
    fun setVibration(intensity: VibrationIntensity) = updateSettings { it.copy(vibrationIntensity = intensity) }
    fun setClickSound(enabled: Boolean) = updateSettings { it.copy(clickSoundEnabled = enabled) }

    fun importCustomFont(uri: Uri) {
        viewModelScope.launch {
            val result = ArabicFonts.importCustomFont(app, uri)
            result.onSuccess { (path, name) ->
                updateSettings {
                    it.copy(
                        fontKey = "custom",
                        customFontPath = path,
                        customFontName = name
                    )
                }
                _snackbarMessage.value = "تم استيراد الخط: $name"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "فشل استيراد الخط"
            }
        }
    }

    fun exportBackupToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val json = syncManager.exportBackupJson()
                app.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("تعذر فتح ملف التصدير")
            }.onSuccess {
                _snackbarMessage.value = "تم تصدير النسخة الاحتياطية بنجاح"
            }.onFailure { err ->
                _snackbarMessage.value = "فشل التصدير: ${err.message}"
            }
        }
    }

    fun importBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val raw = app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("تعذر قراءة الملف")
                syncManager.importBackupJson(raw).getOrThrow()
            }.onSuccess { count ->
                _snackbarMessage.value = "تمت استعادة $count عنصر وإعدادات التطبيق"
            }.onFailure { err ->
                _snackbarMessage.value = "فشل الاستيراد: ${err.message}"
            }
        }
    }
}
