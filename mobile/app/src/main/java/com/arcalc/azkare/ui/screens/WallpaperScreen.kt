package com.arcalc.azkare.ui.screens

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arcalc.azkare.data.preferences.AzkareSettings
import com.arcalc.azkare.data.preferences.WallpaperAutoPreset
import com.arcalc.azkare.data.preferences.WallpaperCategoryFilter
import com.arcalc.azkare.data.preferences.WallpaperPositionMode
import com.arcalc.azkare.data.preferences.WallpaperScreenProfile
import com.arcalc.azkare.ui.theme.ArabicFonts
import com.arcalc.azkare.ui.theme.LocalAzkarePalette
import com.arcalc.azkare.wallpaper.AzkareLiveWallpaperService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class WallpaperScreenTab(val labelAr: String) {
    HOME("الشاشة الرئيسية"),
    LOCK("شاشة القفل")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WallpaperScreen(
    settings: AzkareSettings,
    onUpdateSettings: ((AzkareSettings) -> AzkareSettings) -> Unit
) {
    val palette = LocalAzkarePalette.current
    val context = LocalContext.current
    val density = LocalDensity.current

    var activeTab by remember { mutableStateOf(WallpaperScreenTab.HOME) }
    var showSafeZoneOverlay by remember { mutableStateOf(true) }
    var isDraggingCard by remember { mutableStateOf(false) }

    val isEditingLock = activeTab == WallpaperScreenTab.LOCK
    val activeProfile = if (isEditingLock && settings.lockScreenSeparateEnabled) {
        settings.lockWallpaper
    } else {
        settings.homeWallpaper
    }

    fun updateActiveProfile(transform: (WallpaperScreenProfile) -> WallpaperScreenProfile) {
        onUpdateSettings { current ->
            if (isEditingLock && current.lockScreenSeparateEnabled) {
                current.copy(lockWallpaper = transform(current.lockWallpaper))
            } else {
                current.copy(homeWallpaper = transform(current.homeWallpaper))
            }
        }
    }

    val arabicFont = remember(activeProfile.fontKey, settings.customFontPath) {
        ArabicFonts.resolveFontFamily(activeProfile.fontKey, settings.customFontPath)
    }

    val galleryPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            updateActiveProfile {
                it.copy(
                    useCustomPhoto = true,
                    imageUri = uri.toString()
                )
            }
        }
    }

    val previewBitmap = produceState<ImageBitmap?>(
        initialValue = null,
        activeProfile.useCustomPhoto,
        activeProfile.imageUri
    ) {
        value = if (activeProfile.useCustomPhoto && activeProfile.imageUri.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    context.contentResolver.openInputStream(Uri.parse(activeProfile.imageUri))?.use {
                        BitmapFactory.decodeStream(it, null, opts)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        } else null
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
    ) {
        item {
            Text(
                text = "خلفية الأذكار الحية (فوق الخلفية وتحت التطبيقات)",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = palette.primary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "تظهر الأذكار مباشرة على طبقة الخلفية أسفل الأيقونات والودجت دون استهلاك للبطارية، وتتبدل عند فتح القفل أو النقر المزدوج أو وفق الفاصل المحدد.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }

        // Home vs Lock Screen Independent Profile Switcher
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = palette.surface),
                border = BorderStroke(1.dp, palette.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        WallpaperScreenTab.entries.forEachIndexed { idx, tab ->
                            SegmentedButton(
                                selected = activeTab == tab,
                                onClick = { activeTab = tab },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = WallpaperScreenTab.entries.size
                                ),
                                icon = {
                                    Icon(
                                        imageVector = if (tab == WallpaperScreenTab.HOME) {
                                            Icons.Rounded.PhoneAndroid
                                        } else {
                                            Icons.Rounded.Lock
                                        },
                                        contentDescription = null
                                    )
                                }
                            ) {
                                Text(tab.labelAr)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "تفعيل إعدادات مستقلة لشاشة القفل",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (settings.lockScreenSeparateEnabled) {
                                    "تُطبَّق إعدادات مخصصة لشاشة القفل مختلفة عن الشاشة الرئيسية"
                                } else {
                                    "تُستخدم إعدادات الشاشة الرئيسية لكلا الشاشتين"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                        Switch(
                            checked = settings.lockScreenSeparateEnabled,
                            onCheckedChange = { enabled ->
                                onUpdateSettings { current ->
                                    val copiedLock = if (enabled && current.lockWallpaper == WallpaperScreenProfile(yPercent = 0.56f)) {
                                        current.homeWallpaper.copy(yPercent = 0.56f)
                                    } else {
                                        current.lockWallpaper
                                    }
                                    current.copy(
                                        lockScreenSeparateEnabled = enabled,
                                        lockWallpaper = copiedLock
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }

        // Interactive Live Phone Preview Canvas (Draggable in Manual Mode + Safe Zone Overlay)
        item {
            val effectiveX = if (activeProfile.positionMode == WallpaperPositionMode.MANUAL) {
                activeProfile.xPercent
            } else {
                0.50f
            }
            val effectiveY = if (activeProfile.positionMode == WallpaperPositionMode.MANUAL) {
                activeProfile.yPercent
            } else {
                if (isEditingLock) activeProfile.autoPreset.lockY else activeProfile.autoPreset.homeY
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (activeProfile.positionMode == WallpaperPositionMode.MANUAL) {
                            "اسحب بطاقة الذكر لتحديد موضعها بحرية"
                        } else {
                            "معاينة حية (${activeProfile.autoPreset.labelAr})"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textSecondary
                    )
                }

                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .border(1.5.dp, palette.borderSubtle, RoundedCornerShape(24.dp))
                        .background(
                            Brush.verticalGradient(listOf(palette.background, palette.surfaceElevated))
                        )
                ) {
                    val containerWidthPx = with(density) { maxWidth.toPx() }
                    val containerHeightPx = with(density) { maxHeight.toPx() }
                    var cardSize by remember { mutableStateOf(IntSize.Zero) }

                    val bmp = previewBitmap.value
                    if (activeProfile.useCustomPhoto && bmp != null) {
                        Image(
                            bitmap = bmp,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.25f))
                        )
                    }

                    // Safe-Zone & Center Snap Guides
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        if (showSafeZoneOverlay) {
                            val topZoneTop = size.height * 0.08f
                            val topZoneBottom = size.height * (if (isEditingLock) 0.36f else 0.27f)
                            drawRect(
                                color = Color(0x285289AD),
                                topLeft = Offset(size.width * 0.06f, topZoneTop),
                                size = Size(size.width * 0.88f, topZoneBottom - topZoneTop)
                            )
                            drawRect(
                                color = Color(0x805289AD),
                                topLeft = Offset(size.width * 0.06f, topZoneTop),
                                size = Size(size.width * 0.88f, topZoneBottom - topZoneTop),
                                style = Stroke(width = 2f, pathEffect = dashEffect)
                            )

                            val dockTop = size.height * 0.78f
                            val dockBottom = size.height * 0.94f
                            drawRect(
                                color = Color(0x24C9A84C),
                                topLeft = Offset(size.width * 0.06f, dockTop),
                                size = Size(size.width * 0.88f, dockBottom - dockTop)
                            )
                            drawRect(
                                color = Color(0x88C9A84C),
                                topLeft = Offset(size.width * 0.06f, dockTop),
                                size = Size(size.width * 0.88f, dockBottom - dockTop),
                                style = Stroke(width = 2f, pathEffect = dashEffect)
                            )
                        }

                        // Magnetic center snap line when dragging or snapped at center
                        if (isDraggingCard || (activeProfile.positionMode == WallpaperPositionMode.MANUAL && abs(effectiveX - 0.50f) < 0.015f)) {
                            drawLine(
                                color = Color(0xCCE5C76B),
                                start = Offset(size.width / 2f, 0f),
                                end = Offset(size.width / 2f, size.height),
                                strokeWidth = 2.5f,
                                pathEffect = dashEffect
                            )
                        }
                    }

                    if (showSafeZoneOverlay) {
                        Text(
                            text = if (isEditingLock) "منطقة ساعة القفل" else "منطقة الويدجت العلوي",
                            fontSize = 10.sp,
                            color = Color.White.copy(alpha = 0.82f),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 34.dp)
                        )
                        Text(
                            text = "منطقة شريط التطبيقات",
                            fontSize = 10.sp,
                            color = Color.White.copy(alpha = 0.82f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 26.dp)
                        )
                    }

                    // Draggable / Positioned Dhikr Card
                    val cardWidthDp = maxWidth * activeProfile.maxWidthPercent.coerceIn(0.60f, 0.96f)
                    val offsetX = ((containerWidthPx * effectiveX) - (cardSize.width / 2f))
                        .roundToInt()
                        .coerceIn(8, (containerWidthPx - cardSize.width - 8).roundToInt().coerceAtLeast(8))
                    val offsetY = ((containerHeightPx * effectiveY) - (cardSize.height / 2f))
                        .roundToInt()
                        .coerceIn(16, (containerHeightPx - cardSize.height - 16).roundToInt().coerceAtLeast(16))

                    Surface(
                        modifier = Modifier
                            .width(cardWidthDp)
                            .onSizeChanged { cardSize = it }
                            .offset { IntOffset(offsetX, offsetY) }
                            .pointerInput(activeProfile.positionMode, isEditingLock, settings.lockScreenSeparateEnabled) {
                                if (activeProfile.positionMode == WallpaperPositionMode.MANUAL) {
                                    detectDragGestures(
                                        onDragStart = { isDraggingCard = true },
                                        onDragEnd = { isDraggingCard = false },
                                        onDragCancel = { isDraggingCard = false },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val dxPct = dragAmount.x / containerWidthPx.coerceAtLeast(1f)
                                            val dyPct = dragAmount.y / containerHeightPx.coerceAtLeast(1f)
                                            updateActiveProfile { prof ->
                                                var nextX = (prof.xPercent + dxPct).coerceIn(0.05f, 0.95f)
                                                if (abs(nextX - 0.50f) < 0.025f) nextX = 0.50f
                                                val nextY = (prof.yPercent + dyPct).coerceIn(0.10f, 0.90f)
                                                prof.copy(xPercent = nextX, yPercent = nextY)
                                            }
                                        }
                                    )
                                }
                            },
                        shape = RoundedCornerShape(18.dp),
                        color = if (activeProfile.useCustomPhoto) {
                            Color.Black.copy(alpha = activeProfile.scrimOpacity)
                        } else {
                            palette.surface.copy(alpha = activeProfile.scrimOpacity.coerceAtLeast(0.12f))
                        },
                        border = if (activeProfile.positionMode == WallpaperPositionMode.MANUAL) {
                            BorderStroke(1.dp, palette.primary.copy(alpha = 0.55f))
                        } else null
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val previewSample = if (activeProfile.showTashkeel) {
                                "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ"
                            } else {
                                "سبحان الله وبحمده، سبحان الله العظيم"
                            }
                            val textColor = if (activeProfile.useCustomPhoto) {
                                Color(0xFFFAF8F0).copy(alpha = activeProfile.textOpacity)
                            } else {
                                palette.textPrimary.copy(alpha = activeProfile.textOpacity)
                            }
                            Text(
                                text = previewSample,
                                fontFamily = arabicFont,
                                fontSize = (activeProfile.fontSizeSp * 0.85f).sp,
                                lineHeight = (activeProfile.fontSizeSp * 1.25f).sp,
                                color = textColor,
                                textAlign = TextAlign.Center
                            )
                            if (activeProfile.showSource) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "كلمتان خفيفتان على اللسان ثقيلتان في الميزان — متفق عليه",
                                    fontSize = (activeProfile.fontSizeSp * 0.52f).coerceAtLeast(10f).sp,
                                    color = if (activeProfile.useCustomPhoto) {
                                        Color(0xFFE0E0E0).copy(alpha = activeProfile.textOpacity)
                                    } else {
                                        palette.primary.copy(alpha = activeProfile.textOpacity)
                                    },
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "معاينة حدود الويدجت والأيقونات (Safe-Zone)",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = showSafeZoneOverlay,
                        onCheckedChange = { showSafeZoneOverlay = it }
                    )
                }
            }
        }

        // Launch Live Wallpaper Picker
        item {
            Button(
                onClick = {
                    val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                        putExtra(
                            WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                            ComponentName(context, AzkareLiveWallpaperService::class.java)
                        )
                    }
                    runCatching { context.startActivity(intent) }.onFailure {
                        runCatching {
                            context.startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Wallpaper, contentDescription = null)
                Text("  تعيين كخلفية للشاشة")
            }
        }

        // Automatic & Manual Text Positioning Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = palette.surface),
                border = BorderStroke(1.dp, palette.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("موضع النص على الشاشة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        WallpaperPositionMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = activeProfile.positionMode == mode,
                                onClick = { updateActiveProfile { it.copy(positionMode = mode) } },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = WallpaperPositionMode.entries.size
                                )
                            ) {
                                Text(mode.labelAr)
                            }
                        }
                    }

                    if (activeProfile.positionMode == WallpaperPositionMode.AUTO) {
                        Text("أوضاع التموضع التلقائي الذكي", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            WallpaperAutoPreset.entries.forEach { preset ->
                                FilterChip(
                                    selected = activeProfile.autoPreset == preset,
                                    onClick = {
                                        updateActiveProfile {
                                            it.copy(
                                                autoPreset = preset,
                                                yPercent = if (isEditingLock) preset.lockY else preset.homeY
                                            )
                                        }
                                    },
                                    label = { Text(preset.labelAr) }
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                updateActiveProfile {
                                    val optimalY = if (isEditingLock) {
                                        WallpaperAutoPreset.SMART_AUTO_SAFE.lockY
                                    } else {
                                        WallpaperAutoPreset.SMART_AUTO_SAFE.homeY
                                    }
                                    it.copy(
                                        positionMode = WallpaperPositionMode.AUTO,
                                        autoPreset = WallpaperAutoPreset.SMART_AUTO_SAFE,
                                        xPercent = 0.50f,
                                        yPercent = optimalY,
                                        maxWidthPercent = 0.88f
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null)
                            Text("  تحديد المكان الأنسب تلقائياً")
                        }
                    } else {
                        Text("الموضع الأفقي (X): ${(activeProfile.xPercent * 100).roundToInt()}%")
                        Slider(
                            value = activeProfile.xPercent,
                            onValueChange = { v ->
                                val snapped = if (abs(v - 0.50f) < 0.02f) 0.50f else v
                                updateActiveProfile { it.copy(xPercent = snapped) }
                            },
                            valueRange = 0.05f..0.95f
                        )

                        Text("الموضع العمودي (Y): ${(activeProfile.yPercent * 100).roundToInt()}%")
                        Slider(
                            value = activeProfile.yPercent,
                            onValueChange = { v -> updateActiveProfile { it.copy(yPercent = v) } },
                            valueRange = 0.10f..0.90f
                        )

                        Text("عرض البطاقة: ${(activeProfile.maxWidthPercent * 100).roundToInt()}%")
                        Slider(
                            value = activeProfile.maxWidthPercent,
                            onValueChange = { v -> updateActiveProfile { it.copy(maxWidthPercent = v) } },
                            valueRange = 0.60f..0.96f
                        )
                    }
                }
            }
        }

        // Background Source Selection (Per Screen)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = palette.surface),
                border = BorderStroke(1.dp, palette.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "مصدر الخلفية (${activeTab.labelAr})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = !activeProfile.useCustomPhoto,
                            onClick = { updateActiveProfile { it.copy(useCustomPhoto = false) } },
                            label = { Text("سمة أذكاري النشطة") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = activeProfile.useCustomPhoto,
                            onClick = { galleryPicker.launch(arrayOf("image/*")) },
                            label = { Text("صورة من المعرض") },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedButton(
                        onClick = { galleryPicker.launch(arrayOf("image/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null)
                        Text("  اختيار صورة خلفية من المعرض")
                    }
                }
            }
        }

        // Typography, Opacity, Category Filter & Rotation Controls
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = palette.surface),
                border = BorderStroke(1.dp, palette.borderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "الخط والتبديل والتنسيق (${activeTab.labelAr})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Text("خط الخلفية", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ArabicFonts.builtInOptions.forEach { fontOpt ->
                            FilterChip(
                                selected = activeProfile.fontKey == fontOpt.key,
                                onClick = { updateActiveProfile { it.copy(fontKey = fontOpt.key) } },
                                label = { Text(fontOpt.displayNameAr) }
                            )
                        }
                        if (settings.customFontPath.isNotBlank()) {
                            FilterChip(
                                selected = activeProfile.fontKey == "custom",
                                onClick = { updateActiveProfile { it.copy(fontKey = "custom") } },
                                label = { Text(settings.customFontName.ifBlank { "خط مخصص" }) }
                            )
                        }
                    }

                    Text("حجم خط الخلفية: ${activeProfile.fontSizeSp.toInt()} sp")
                    Slider(
                        value = activeProfile.fontSizeSp,
                        onValueChange = { v -> updateActiveProfile { it.copy(fontSizeSp = v) } },
                        valueRange = 14f..40f
                    )

                    Text("شفافية النص: ${(activeProfile.textOpacity * 100).toInt()}%")
                    Slider(
                        value = activeProfile.textOpacity,
                        onValueChange = { v -> updateActiveProfile { it.copy(textOpacity = v) } },
                        valueRange = 0.35f..1.0f
                    )

                    Text("شفافية البطاقة الخلفية: ${(activeProfile.scrimOpacity * 100).toInt()}%")
                    Slider(
                        value = activeProfile.scrimOpacity,
                        onValueChange = { v -> updateActiveProfile { it.copy(scrimOpacity = v) } },
                        valueRange = 0.0f..0.85f
                    )

                    Text("تصفية فئة الأذكار", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WallpaperCategoryFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = activeProfile.categoryFilter == filter,
                                onClick = { updateActiveProfile { it.copy(categoryFilter = filter) } },
                                label = { Text(filter.labelAr) }
                            )
                        }
                    }

                    Text("دورة تبديل الذكر التلقائية", style = MaterialTheme.typography.labelLarge)
                    val cycles = listOf(
                        0 to "عند كل فتح قفل",
                        60 to "١ دقيقة",
                        300 to "٥ دقائق",
                        900 to "١٥ دقيقة",
                        1800 to "٣٠ دقيقة",
                        3600 to "١ ساعة"
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        cycles.forEach { (sec, label) ->
                            FilterChip(
                                selected = activeProfile.cycleSeconds == sec,
                                onClick = { updateActiveProfile { it.copy(cycleSeconds = sec) } },
                                label = { Text(label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("ترتيب عشوائي بدون تكرار")
                        Switch(
                            checked = activeProfile.shuffleMode,
                            onCheckedChange = { on -> updateActiveProfile { it.copy(shuffleMode = on) } }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("عرض التشكيل على الخلفية")
                        Switch(
                            checked = activeProfile.showTashkeel,
                            onCheckedChange = { on -> updateActiveProfile { it.copy(showTashkeel = on) } }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("إظهار المصدر والفضل على الخلفية")
                        Switch(
                            checked = activeProfile.showSource,
                            onCheckedChange = { on -> updateActiveProfile { it.copy(showSource = on) } }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "تغيير الذكر أو تحريكه مع التنقل بين صفحات الشاشة الرئيسية",
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = settings.wallpaperMultiPageEnabled,
                            onCheckedChange = { on ->
                                onUpdateSettings { it.copy(wallpaperMultiPageEnabled = on) }
                            }
                        )
                    }
                }
            }
        }
    }
}
