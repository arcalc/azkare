package com.arcalc.azkare.ui.screens

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arcalc.azkare.data.preferences.AzkareSettings
import com.arcalc.azkare.data.preferences.WallpaperVerticalAlignment
import com.arcalc.azkare.ui.theme.ArabicFonts
import com.arcalc.azkare.ui.theme.LocalAzkarePalette
import com.arcalc.azkare.wallpaper.AzkareLiveWallpaperService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WallpaperScreen(
    settings: AzkareSettings,
    onUpdateSettings: ((AzkareSettings) -> AzkareSettings) -> Unit
) {
    val palette = LocalAzkarePalette.current
    val context = LocalContext.current
    val arabicFont = remember(settings.fontKey, settings.customFontPath) {
        ArabicFonts.resolveFontFamily(settings.fontKey, settings.customFontPath)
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
            onUpdateSettings {
                it.copy(
                    wallpaperUseCustomPhoto = true,
                    wallpaperImageUri = uri.toString()
                )
            }
        }
    }

    val previewBitmap = produceState<ImageBitmap?>(
        initialValue = null,
        settings.wallpaperUseCustomPhoto,
        settings.wallpaperImageUri
    ) {
        value = if (settings.wallpaperUseCustomPhoto && settings.wallpaperImageUri.isNotBlank()) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    context.contentResolver.openInputStream(Uri.parse(settings.wallpaperImageUri))?.use {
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
                text = "تظهر الأذكار مباشرة على طبقة الخلفية أسفل الأيقونات والودجت دون استهلاك للبطارية عند فتح التطبيقات، وتتبدل عند فتح القفل أو بالنقر المزدوج.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
        }

        // Live Wallpaper Preview
        item {
            val previewAlignment = when (settings.wallpaperAlignment) {
                WallpaperVerticalAlignment.TOP -> Alignment.TopCenter
                WallpaperVerticalAlignment.CENTER -> Alignment.Center
                WallpaperVerticalAlignment.BOTTOM -> Alignment.BottomCenter
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.verticalGradient(listOf(palette.background, palette.surfaceElevated))
                    ),
                contentAlignment = previewAlignment
            ) {
                val bmp = previewBitmap.value
                if (settings.wallpaperUseCustomPhoto && bmp != null) {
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

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 22.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = if (settings.wallpaperUseCustomPhoto) {
                        Color.Black.copy(alpha = 0.45f)
                    } else {
                        palette.surface.copy(alpha = 0.72f)
                    }
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val previewSample = if (settings.showTashkeel) {
                            "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ"
                        } else {
                            "سبحان الله وبحمده، سبحان الله العظيم"
                        }
                        val textColor = if (settings.wallpaperUseCustomPhoto) {
                            Color(0xFFFAF8F0).copy(alpha = settings.wallpaperTextOpacity)
                        } else {
                            palette.textPrimary.copy(alpha = settings.wallpaperTextOpacity)
                        }
                        Text(
                            text = previewSample,
                            fontFamily = arabicFont,
                            fontSize = settings.wallpaperFontSizeSp.sp,
                            lineHeight = (settings.wallpaperFontSizeSp * 1.45f).sp,
                            color = textColor,
                            textAlign = TextAlign.Center
                        )
                        if (settings.wallpaperShowSource) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "كلمتان خفيفتان على اللسان ثقيلتان في الميزان — متفق عليه",
                                fontSize = (settings.wallpaperFontSizeSp * 0.58f).coerceAtLeast(11f).sp,
                                color = if (settings.wallpaperUseCustomPhoto) {
                                    Color(0xFFE0E0E0).copy(alpha = settings.wallpaperTextOpacity)
                                } else {
                                    palette.primary.copy(alpha = settings.wallpaperTextOpacity)
                                },
                                textAlign = TextAlign.Center
                            )
                        }
                    }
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

        // Background Source Selection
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
                    Text("مصدر الخلفية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterChip(
                            selected = !settings.wallpaperUseCustomPhoto,
                            onClick = { onUpdateSettings { it.copy(wallpaperUseCustomPhoto = false) } },
                            label = { Text("سمة أذكاري النشطة") },
                            modifier = Modifier.weight(1f)
                        )
                        FilterChip(
                            selected = settings.wallpaperUseCustomPhoto,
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

        // Typography, Opacity, Alignment & Cycle Controls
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
                    Text("تخصيص نص الخلفية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Text("حجم خط الخلفية: ${settings.wallpaperFontSizeSp.toInt()} sp")
                    Slider(
                        value = settings.wallpaperFontSizeSp,
                        onValueChange = { v -> onUpdateSettings { it.copy(wallpaperFontSizeSp = v) } },
                        valueRange = 14f..40f
                    )

                    Text("شفافية النص: ${(settings.wallpaperTextOpacity * 100).toInt()}%")
                    Slider(
                        value = settings.wallpaperTextOpacity,
                        onValueChange = { v -> onUpdateSettings { it.copy(wallpaperTextOpacity = v) } },
                        valueRange = 0.35f..1.0f
                    )

                    Text("الموضع العمودي", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        WallpaperVerticalAlignment.entries.forEach { align ->
                            FilterChip(
                                selected = settings.wallpaperAlignment == align,
                                onClick = { onUpdateSettings { it.copy(wallpaperAlignment = align) } },
                                label = { Text(align.labelAr) }
                            )
                        }
                    }

                    Text("دورة تبديل الذكر التلقائية", style = MaterialTheme.typography.labelLarge)
                    val cycles = listOf(
                        0 to "عند فتح القفل / النقر المزدوج",
                        30 to "٣٠ ثانية",
                        60 to "١ دقيقة",
                        300 to "٥ دقائق",
                        900 to "١٥ دقيقة"
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        cycles.forEach { (sec, label) ->
                            FilterChip(
                                selected = settings.wallpaperCycleSeconds == sec,
                                onClick = { onUpdateSettings { it.copy(wallpaperCycleSeconds = sec) } },
                                label = { Text(label) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("إظهار المصدر والفضل على الخلفية")
                        Switch(
                            checked = settings.wallpaperShowSource,
                            onCheckedChange = { on -> onUpdateSettings { it.copy(wallpaperShowSource = on) } }
                        )
                    }
                }
            }
        }
    }
}
