package com.arcalc.azkare

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.arcalc.azkare.notifications.ReminderScheduler
import com.arcalc.azkare.ui.screens.CustomAdhkarScreen
import com.arcalc.azkare.ui.screens.HomeScreen
import com.arcalc.azkare.ui.screens.ReaderScreen
import com.arcalc.azkare.ui.screens.RemindersAndPowerScreen
import com.arcalc.azkare.ui.screens.SettingsScreen
import com.arcalc.azkare.ui.screens.WallpaperScreen
import com.arcalc.azkare.ui.theme.AzkareTheme
import com.arcalc.azkare.ui.theme.LocalAzkarePalette
import com.arcalc.azkare.ui.viewmodel.MainViewModel

private enum class MainTab(val label: String) {
    HOME("الأذكار"),
    WALLPAPER("الخلفية"),
    CUSTOM("مخصصة"),
    REMINDERS("التنبيهات"),
    SETTINGS("الإعدادات")
}

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val initialCategoryFromNotif = intent?.getStringExtra(ReminderScheduler.EXTRA_CATEGORY_ID)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            AzkareTheme(
                themeId = settings.themeId,
                followSystemTheme = settings.followSystemTheme
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AzkareRootApp(
                        viewModel = viewModel,
                        initialCategoryId = initialCategoryFromNotif
                    )
                }
            }
        }
    }
}

@Composable
private fun AzkareRootApp(
    viewModel: MainViewModel,
    initialCategoryId: String?
) {
    val palette = LocalAzkarePalette.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var activeCategoryId by remember { mutableStateOf(initialCategoryId) }
    var readingFavorites by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    if (activeCategoryId != null || readingFavorites) {
        val itemsFlow = remember(activeCategoryId, readingFavorites) {
            if (readingFavorites) viewModel.favorites else viewModel.observeCategoryItems(activeCategoryId!!)
        }
        val items by itemsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
        val title = if (readingFavorites) {
            "المفضلة"
        } else {
            categories.firstOrNull { it.id == activeCategoryId }?.titleAr ?: "الأذكار"
        }

        ReaderScreen(
            title = title,
            items = items,
            settings = settings,
            onBack = {
                activeCategoryId = null
                readingFavorites = false
            },
            onDecrement = viewModel::decrementDhikr,
            onResetItem = viewModel::resetDhikr,
            onResetCategory = {
                activeCategoryId?.let { viewModel.resetCategory(it) }
            },
            onToggleFavorite = viewModel::toggleFavorite,
            onFontSizeChange = viewModel::setFontSize,
            onLineSpacingChange = viewModel::setLineSpacing,
            onShowTashkeelChange = viewModel::setShowTashkeel,
            onShowVirtueChange = viewModel::setShowVirtueSource,
            onAutoAdvanceChange = viewModel::setAutoAdvance
        )
        return
    }

    Scaffold(
        containerColor = palette.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(containerColor = palette.surface) {
                NavigationBarItem(
                    selected = currentTab == MainTab.HOME,
                    onClick = { currentTab = MainTab.HOME },
                    icon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                    label = { Text(MainTab.HOME.label) }
                )
                NavigationBarItem(
                    selected = currentTab == MainTab.WALLPAPER,
                    onClick = { currentTab = MainTab.WALLPAPER },
                    icon = { Icon(Icons.Rounded.Wallpaper, contentDescription = null) },
                    label = { Text(MainTab.WALLPAPER.label) }
                )
                NavigationBarItem(
                    selected = currentTab == MainTab.CUSTOM,
                    onClick = { currentTab = MainTab.CUSTOM },
                    icon = { Icon(Icons.Rounded.BookmarkAdd, contentDescription = null) },
                    label = { Text(MainTab.CUSTOM.label) }
                )
                NavigationBarItem(
                    selected = currentTab == MainTab.REMINDERS,
                    onClick = { currentTab = MainTab.REMINDERS },
                    icon = { Icon(Icons.Rounded.Notifications, contentDescription = null) },
                    label = { Text(MainTab.REMINDERS.label) }
                )
                NavigationBarItem(
                    selected = currentTab == MainTab.SETTINGS,
                    onClick = { currentTab = MainTab.SETTINGS },
                    icon = { Icon(Icons.Rounded.Settings, contentDescription = null) },
                    label = { Text(MainTab.SETTINGS.label) }
                )
            }
        }
    ) { innerPadding ->
        androidx.compose.foundation.layout.Box(modifier = Modifier.padding(innerPadding)) {
            when (currentTab) {
                MainTab.HOME -> HomeScreen(
                    categories = categories,
                    favorites = favorites,
                    searchQuery = searchQuery,
                    searchResults = searchResults,
                    settings = settings,
                    isSyncing = isSyncing,
                    onSearchQueryChange = viewModel::setSearchQuery,
                    onRefreshSync = { viewModel.syncNow(isForegroundOrManual = true) },
                    onCategoryClick = { catId -> activeCategoryId = catId },
                    onOpenFavorites = { readingFavorites = true }
                )
                MainTab.WALLPAPER -> WallpaperScreen(
                    settings = settings,
                    onUpdateSettings = viewModel::updateSettings
                )
                MainTab.CUSTOM -> {
                    val userCustomList by viewModel.userCustomDhikr.collectAsStateWithLifecycle()
                    CustomAdhkarScreen(
                        categories = categories,
                        userItems = userCustomList,
                        onCreateCategory = viewModel::createCustomCategory,
                        onDeleteCategory = viewModel::deleteCustomCategory,
                        onSaveCustomDhikr = viewModel::saveCustomDhikr,
                        onDeleteCustomDhikr = viewModel::deleteCustomDhikr,
                        onOpenCategory = { catId -> activeCategoryId = catId }
                    )
                }
                MainTab.REMINDERS -> RemindersAndPowerScreen(
                    settings = settings,
                    onUpdateSettings = viewModel::updateSettings
                )
                MainTab.SETTINGS -> SettingsScreen(
                    settings = settings,
                    onUpdateSettings = viewModel::updateSettings,
                    onImportFont = viewModel::importCustomFont,
                    onExportBackup = viewModel::exportBackupToUri,
                    onImportBackup = viewModel::importBackupFromUri
                )
            }
        }
    }
}
