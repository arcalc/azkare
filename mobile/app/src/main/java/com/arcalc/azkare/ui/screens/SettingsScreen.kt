package com.arcalc.azkare.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arcalc.azkare.data.preferences.AzkareSettings
import com.arcalc.azkare.data.preferences.AzkareThemeId
import com.arcalc.azkare.data.preferences.VibrationIntensity
import com.arcalc.azkare.ui.theme.ArabicFonts
import com.arcalc.azkare.ui.theme.LocalAzkarePalette
import com.arcalc.azkare.ui.theme.paletteForTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AzkareSettings,
    isSyncing: Boolean,
    onUpdateSettings: ((AzkareSettings) -> AzkareSettings) -> Unit,
    onSyncNow: () -> Unit,
    onImportFont: (Uri) -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit
) {
    val palette = LocalAzkarePalette.current
    val previewFont = remember(settings.fontKey, settings.customFontPath) {
        ArabicFonts.resolveFontFamily(settings.fontKey, settings.customFontPath)
    }

    val fontPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportFont(uri) }

    val exportPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportBackup(uri) }

    val importPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportBackup(uri) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
    ) {
        item {
            Text(
                text = "المظهر والخطوط والمزامنة",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.primary
            )
        }

        // Live Preview Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = palette.surface),
                border = BorderStroke(1.dp, palette.primary)
            ) {
                Column(modifier = Modifier.padding(settings.cardPaddingDp.dp)) {
                    Text(
                        text = "معاينة حية للخط والقراءة",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val sample = if (settings.showTashkeel) {
                        "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ"
                    } else {
                        "سبحان الله وبحمده، سبحان الله العظيم"
                    }
                    Text(
                        text = sample,
                        fontFamily = previewFont,
                        fontSize = settings.fontSizeSp.sp,
                        lineHeight = (settings.fontSizeSp * settings.lineSpacingMultiplier).sp,
                        color = palette.textPrimary
                    )
                    if (settings.showVirtueSource) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "كلمتان خفيفتان على اللسان ثقيلتان في الميزان — متفق عليه",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }

        // Curated Themes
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = palette.primary)
                        Text("السمات المختارة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    AzkareThemeId.entries.forEach { themeId ->
                        val tp = paletteForTheme(themeId)
                        val selected = settings.themeId == themeId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (selected) 2.dp else 1.dp,
                                    color = if (selected) palette.primary else palette.borderSubtle,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onUpdateSettings { it.copy(themeId = themeId) } }
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(themeId.titleAr, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(tp.background)
                                        .border(1.dp, tp.borderSubtle, CircleShape)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(tp.primary)
                                )
                            }
                        }
                    }

                    SettingSwitchRow(
                        title = "اتباع وضع النظام (فاتح / داكن)",
                        checked = settings.followSystemTheme,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(followSystemTheme = on) } }
                    )
                }
            }
        }

        // Arabic Fonts & Typography Sliders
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.FontDownload, contentDescription = null, tint = palette.primary)
                        Text("الخطوط العربية والتنسيق", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ArabicFonts.builtInOptions.forEach { opt ->
                            FilterChip(
                                selected = settings.fontKey == opt.key,
                                onClick = { onUpdateSettings { it.copy(fontKey = opt.key) } },
                                label = { Text(opt.displayNameAr) }
                            )
                        }
                        if (settings.customFontPath.isNotBlank()) {
                            FilterChip(
                                selected = settings.fontKey == "custom",
                                onClick = { onUpdateSettings { it.copy(fontKey = "custom") } },
                                label = { Text("مخصص: ${settings.customFontName}") }
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { fontPicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("استيراد خط مخصص (.ttf / .otf)")
                    }

                    HorizontalDivider(color = palette.borderSubtle)

                    Text("حجم الخط: ${settings.fontSizeSp.toInt()} sp")
                    Slider(
                        value = settings.fontSizeSp,
                        onValueChange = { v -> onUpdateSettings { it.copy(fontSizeSp = v) } },
                        valueRange = 16f..44f
                    )

                    Text("تباعد الأسطر: ${String.format("%.2f", settings.lineSpacingMultiplier)}x")
                    Slider(
                        value = settings.lineSpacingMultiplier,
                        onValueChange = { v -> onUpdateSettings { it.copy(lineSpacingMultiplier = v) } },
                        valueRange = 1.3f..2.2f
                    )

                    Text("مساحة الراحة داخل البطاقة: ${settings.cardPaddingDp} dp")
                    Slider(
                        value = settings.cardPaddingDp.toFloat(),
                        onValueChange = { v -> onUpdateSettings { it.copy(cardPaddingDp = v.toInt()) } },
                        valueRange = 12f..32f
                    )

                    SettingSwitchRow("إظهار التشكيل", settings.showTashkeel) { on ->
                        onUpdateSettings { it.copy(showTashkeel = on) }
                    }
                    SettingSwitchRow("إظهار الفضل والسند", settings.showVirtueSource) { on ->
                        onUpdateSettings { it.copy(showVirtueSource = on) }
                    }
                    SettingSwitchRow("إبقاء الشاشة مضيئة أثناء القراءة", settings.keepScreenOn) { on ->
                        onUpdateSettings { it.copy(keepScreenOn = on) }
                    }
                    SettingSwitchRow("الانتقال التلقائي للذكر التالي", settings.autoAdvanceOnZero) { on ->
                        onUpdateSettings { it.copy(autoAdvanceOnZero = on) }
                    }
                    SettingSwitchRow("صوت نقرة خفيف عند التسبيح", settings.clickSoundEnabled) { on ->
                        onUpdateSettings { it.copy(clickSoundEnabled = on) }
                    }

                    Text("شدة الاهتزاز عند التسبيح", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VibrationIntensity.entries.forEach { vib ->
                            FilterChip(
                                selected = settings.vibrationIntensity == vib,
                                onClick = { onUpdateSettings { it.copy(vibrationIntensity = vib) } },
                                label = { Text(vib.labelAr) }
                            )
                        }
                    }
                }
            }
        }

        // OTA Repo Sync Card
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
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Sync, contentDescription = null, tint = palette.primary)
                        Text("المزامنة التلقائية مع المستودع (OTA)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    val lastSyncLabel = if (settings.lastSyncEpochMs > 0L) {
                        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                            .format(Date(settings.lastSyncEpochMs))
                    } else "لم تتم بعد"

                    Text("الحالة: ${settings.lastSyncStatus}", color = palette.primary, fontWeight = FontWeight.Medium)
                    Text(
                        text = "آخر مزامنة: $lastSyncLabel • الإصدار: ${settings.lastSyncVersion} • عناصر جديدة: ${settings.lastSyncNewItemsCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )

                    Text("فترة المزامنة التلقائية", style = MaterialTheme.typography.labelLarge)
                    val intervals = listOf(
                        15 to "١٥ د",
                        30 to "٣٠ د",
                        60 to "١ س",
                        180 to "٣ س",
                        360 to "٦ س",
                        720 to "١٢ س",
                        1440 to "٢٤ س",
                        0 to "يدوي فقط"
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        intervals.forEach { (mins, label) ->
                            FilterChip(
                                selected = settings.syncIntervalMinutes == mins,
                                onClick = { onUpdateSettings { it.copy(syncIntervalMinutes = mins) } },
                                label = { Text(label) }
                            )
                        }
                    }

                    SettingSwitchRow(
                        title = "المزامنة عبر Wi-Fi فقط",
                        checked = settings.wifiOnlySync,
                        onCheckedChange = { on -> onUpdateSettings { it.copy(wifiOnlySync = on) } }
                    )

                    Button(
                        onClick = onSyncNow,
                        enabled = !isSyncing,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (isSyncing) "جارٍ المزامنة..." else "مزامنة الآن")
                    }
                }
            }
        }

        // Backup & Restore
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
                    Text("النسخ الاحتياطي والاستعادة", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "تصدير أو استيراد أذكارك المخصصة والمفضلة وتقدمك اليومي وإعداداتك بصيغة .azkare-backup.json.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { exportPicker.launch("backup.azkare-backup.json") },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Backup, contentDescription = null)
                            Text("تصدير")
                        }
                        OutlinedButton(
                            onClick = { importPicker.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Restore, contentDescription = null)
                            Text("استيراد")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
