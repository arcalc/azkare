package com.arcalc.azkare.ui.screens

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.SoundEffectConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arcalc.azkare.data.local.DhikrEntity
import com.arcalc.azkare.data.preferences.AzkareSettings
import com.arcalc.azkare.data.preferences.VibrationIntensity
import com.arcalc.azkare.ui.theme.ArabicFonts
import com.arcalc.azkare.ui.theme.LocalAzkarePalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(
    title: String,
    items: List<DhikrEntity>,
    settings: AzkareSettings,
    onBack: () -> Unit,
    onDecrement: (DhikrEntity) -> Unit,
    onResetItem: (DhikrEntity) -> Unit,
    onResetCategory: () -> Unit,
    onToggleFavorite: (DhikrEntity) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onLineSpacingChange: (Float) -> Unit,
    onShowTashkeelChange: (Boolean) -> Unit,
    onShowVirtueChange: (Boolean) -> Unit,
    onAutoAdvanceChange: (Boolean) -> Unit
) {
    val palette = LocalAzkarePalette.current
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    var showQuickSettings by remember { mutableStateOf(false) }

    // Keep Screen On while reading if enabled
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose {
            view.keepScreenOn = false
        }
    }

    val arabicFont = remember(settings.fontKey, settings.customFontPath) {
        ArabicFonts.resolveFontFamily(settings.fontKey, settings.customFontPath)
    }

    Scaffold(
        containerColor = palette.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = title,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "رجوع",
                            tint = palette.textPrimary
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onResetCategory) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "إعادة ضبط القسم",
                            tint = palette.textPrimary
                        )
                    }
                    IconButton(onClick = { showQuickSettings = true }) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "إعدادات القراءة",
                            tint = palette.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = palette.background)
            )
        }
    ) { innerPadding ->
        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Text("لا توجد أذكار في هذا القسم بعد", color = palette.textSecondary)
            }
            return@Scaffold
        }

        val pagerState = rememberPagerState(pageCount = { items.size })

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Top page indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "الذكر ${pagerState.currentPage + 1} من ${items.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textSecondary
                )
                val completedInList = items.count { it.currentCount == 0 }
                Text(
                    text = "المكتمل: $completedInList / ${items.size}",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primary
                )
            }

            LinearProgressIndicator(
                progress = { (pagerState.currentPage + 1).toFloat() / items.size },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = palette.primary,
                trackColor = palette.surfaceElevated
            )

            Spacer(modifier = Modifier.height(10.dp))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { page ->
                val dhikr = items[page]
                val handleTap: () -> Unit = {
                    if (dhikr.currentCount > 0) {
                        triggerHaptic(context, settings.vibrationIntensity)
                        if (settings.clickSoundEnabled) {
                            view.playSoundEffect(SoundEffectConstants.CLICK)
                        }
                        val willReachZero = dhikr.currentCount == 1
                        onDecrement(dhikr)
                        if (willReachZero && settings.autoAdvanceOnZero && page < items.lastIndex) {
                            scope.launch {
                                delay(220)
                                pagerState.animateScrollToPage(page + 1)
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Main Dhikr Card (tap anywhere to decrement)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = handleTap
                            ),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = palette.surface),
                        border = BorderStroke(
                            width = if (dhikr.currentCount == 0) 2.dp else 1.dp,
                            color = if (dhikr.currentCount == 0) palette.primary else palette.borderSubtle
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(settings.cardPaddingDp.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = dhikr.title ?: "ذكر",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = palette.primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Row {
                                    IconButton(onClick = { onToggleFavorite(dhikr) }) {
                                        Icon(
                                            imageVector = if (dhikr.isFavorite) {
                                                Icons.Rounded.Favorite
                                            } else {
                                                Icons.Rounded.FavoriteBorder
                                            },
                                            contentDescription = "مفضلة",
                                            tint = palette.primary
                                        )
                                    }
                                    IconButton(onClick = { shareDhikr(context, dhikr) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.Share,
                                            contentDescription = "مشاركة",
                                            tint = palette.textSecondary
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            val displayText = if (settings.showTashkeel) dhikr.arabicText else dhikr.plainText
                            val lineHeightSp = (settings.fontSizeSp * settings.lineSpacingMultiplier).sp

                            Text(
                                text = displayText,
                                fontFamily = arabicFont,
                                fontSize = settings.fontSizeSp.sp,
                                lineHeight = lineHeightSp,
                                color = palette.textPrimary,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.fillMaxWidth()
                            )

                            AnimatedVisibility(visible = settings.showVirtueSource && dhikr.virtueOrSource.isNotBlank()) {
                                Column {
                                    Spacer(modifier = Modifier.height(14.dp))
                                    HorizontalDivider(color = palette.borderSubtle)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = dhikr.virtueOrSource,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = palette.textSecondary,
                                        lineHeight = 22.sp
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Tactile Tasbih Counter Dock
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 18.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { onResetItem(dhikr) }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "إعادة العداد",
                                tint = palette.textSecondary
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Surface(
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                                .clickable(onClick = handleTap),
                            shape = CircleShape,
                            color = if (dhikr.currentCount == 0) palette.primary else palette.surfaceElevated,
                            border = BorderStroke(2.dp, palette.primary)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (dhikr.currentCount == 0) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "مكتمل",
                                        tint = palette.onPrimary,
                                        modifier = Modifier.size(38.dp)
                                    )
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "${dhikr.currentCount}",
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = palette.primary
                                        )
                                        Text(
                                            text = "من ${dhikr.repeatCount}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(16.dp))
                        Spacer(modifier = Modifier.width(48.dp))
                    }
                }
            }
        }
    }

    if (showQuickSettings) {
        ModalBottomSheet(
            onDismissRequest = { showQuickSettings = false },
            containerColor = palette.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "تخصيص القراءة السريع",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )

                Text("حجم الخط: ${settings.fontSizeSp.toInt()} sp", color = palette.textPrimary)
                Slider(
                    value = settings.fontSizeSp,
                    onValueChange = onFontSizeChange,
                    valueRange = 16f..44f
                )

                Text(
                    text = "تباعد الأسطر: ${String.format("%.2f", settings.lineSpacingMultiplier)}x",
                    color = palette.textPrimary
                )
                Slider(
                    value = settings.lineSpacingMultiplier,
                    onValueChange = onLineSpacingChange,
                    valueRange = 1.3f..2.2f
                )

                QuickToggleRow("إظهار التشكيل", settings.showTashkeel, onShowTashkeelChange)
                QuickToggleRow("إظهار الفضل والسند", settings.showVirtueSource, onShowVirtueChange)
                QuickToggleRow("الانتقال التلقائي عند الانتهاء", settings.autoAdvanceOnZero, onAutoAdvanceChange)

                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun QuickToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun triggerHaptic(context: Context, intensity: VibrationIntensity) {
    if (intensity == VibrationIntensity.OFF) return
    val duration = intensity.durationMs
    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        vm.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }
    if (!vibrator.hasVibrator()) return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val amplitude = when (intensity) {
            VibrationIntensity.LIGHT -> 60
            VibrationIntensity.MEDIUM -> 140
            VibrationIntensity.STRONG -> 255
            VibrationIntensity.OFF -> 0
        }
        vibrator.vibrate(VibrationEffect.createOneShot(duration, amplitude))
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(duration)
    }
}

private fun shareDhikr(context: Context, dhikr: DhikrEntity) {
    val shareText = buildString {
        if (!dhikr.title.isNullOrBlank()) appendLine(dhikr.title)
        appendLine(dhikr.arabicText)
        if (dhikr.virtueOrSource.isNotBlank()) {
            appendLine()
            appendLine(dhikr.virtueOrSource)
        }
        appendLine("التكرار: ${dhikr.repeatCount}")
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, shareText)
    }
    context.startActivity(Intent.createChooser(intent, "مشاركة الذكر"))
}
