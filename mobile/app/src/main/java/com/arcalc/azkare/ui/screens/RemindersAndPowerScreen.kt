package com.arcalc.azkare.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.arcalc.azkare.data.preferences.AzkareSettings
import com.arcalc.azkare.notifications.PowerAndBatteryHelper
import com.arcalc.azkare.ui.theme.LocalAzkarePalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemindersAndPowerScreen(
    settings: AzkareSettings,
    onUpdateSettings: ((AzkareSettings) -> AzkareSettings) -> Unit
) {
    val palette = LocalAzkarePalette.current
    val context = LocalContext.current
    var powerState by remember { mutableStateOf(PowerAndBatteryHelper.getPowerHealthState(context)) }
    var showCustomPeriodicDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
    ) {
        item {
            Text(
                text = "التنبيهات وإدارة الطاقة",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.primary
            )
        }

        // Daily Scheduled Reminders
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
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = palette.primary)
                        Text("مواعيد الأذكار اليومية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }

                    ReminderTimeRow(
                        label = "أذكار الصباح",
                        enabled = settings.morningReminderEnabled,
                        minutesOfDay = settings.morningTimeMinutes,
                        onToggle = { on -> onUpdateSettings { it.copy(morningReminderEnabled = on) } },
                        onPickTime = { m -> onUpdateSettings { it.copy(morningTimeMinutes = m) } }
                    )
                    HorizontalDivider(color = palette.borderSubtle)
                    ReminderTimeRow(
                        label = "أذكار المساء",
                        enabled = settings.eveningReminderEnabled,
                        minutesOfDay = settings.eveningTimeMinutes,
                        onToggle = { on -> onUpdateSettings { it.copy(eveningReminderEnabled = on) } },
                        onPickTime = { m -> onUpdateSettings { it.copy(eveningTimeMinutes = m) } }
                    )
                    HorizontalDivider(color = palette.borderSubtle)
                    ReminderTimeRow(
                        label = "أذكار النوم",
                        enabled = settings.sleepReminderEnabled,
                        minutesOfDay = settings.sleepTimeMinutes,
                        onToggle = { on -> onUpdateSettings { it.copy(sleepReminderEnabled = on) } },
                        onPickTime = { m -> onUpdateSettings { it.copy(sleepTimeMinutes = m) } }
                    )
                    HorizontalDivider(color = palette.borderSubtle)
                    ReminderTimeRow(
                        label = "أذكار الاستيقاظ",
                        enabled = settings.wakingReminderEnabled,
                        minutesOfDay = settings.wakingTimeMinutes,
                        onToggle = { on -> onUpdateSettings { it.copy(wakingReminderEnabled = on) } },
                        onPickTime = { m -> onUpdateSettings { it.copy(wakingTimeMinutes = m) } }
                    )
                }
            }
        }

        // Periodic Dhikr Reminder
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("التذكير الدوري بالذكر", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("إشعار متكرر مع أزرار (التالي / تم / غفوة)", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                        Switch(
                            checked = settings.periodicReminderEnabled,
                            onCheckedChange = { on -> onUpdateSettings { it.copy(periodicReminderEnabled = on) } }
                        )
                    }

                    val presets = listOf(15 to "١٥ د", 30 to "٣٠ د", 60 to "١ س", 120 to "٢ س", 240 to "٤ س")
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        presets.forEach { (mins, label) ->
                            FilterChip(
                                selected = settings.periodicIntervalMinutes == mins,
                                onClick = { onUpdateSettings { it.copy(periodicIntervalMinutes = mins) } },
                                label = { Text(label) }
                            )
                        }
                        FilterChip(
                            selected = presets.none { it.first == settings.periodicIntervalMinutes },
                            onClick = { showCustomPeriodicDialog = true },
                            label = {
                                val isPreset = presets.any { it.first == settings.periodicIntervalMinutes }
                                Text(if (isPreset) "مخصص..." else "${settings.periodicIntervalMinutes} د")
                            }
                        )
                    }
                }
            }
        }

        // Quiet Hours / DND Window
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ساعات الهدوء (عدم الإزعاج)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("تُكتم التنبيهات خلالها للحفاظ على النوم", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                        Switch(
                            checked = settings.quietHoursEnabled,
                            onCheckedChange = { on -> onUpdateSettings { it.copy(quietHoursEnabled = on) } }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                openTimePicker(context, settings.quietStartMinutes) { m ->
                                    onUpdateSettings { it.copy(quietStartMinutes = m) }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("من ${formatMinutes(settings.quietStartMinutes)}")
                        }
                        OutlinedButton(
                            onClick = {
                                openTimePicker(context, settings.quietEndMinutes) { m ->
                                    onUpdateSettings { it.copy(quietEndMinutes = m) }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("إلى ${formatMinutes(settings.quietEndMinutes)}")
                        }
                    }
                }
            }
        }

        // Battery Optimization & OEM Guidance Card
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(
                                imageVector = if (powerState.isIgnoringBatteryOptimizations) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.BatteryAlert
                                },
                                contentDescription = null,
                                tint = palette.primary
                            )
                            Text("حماية البطارية والعمل في الخلفية", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }

                    Text(
                        text = if (powerState.isIgnoringBatteryOptimizations) {
                            "الحالة: مستثنى من قيود البطارية — التنبيهات ستصل في وقتها."
                        } else {
                            "الحالة: مقيد بتحسين البطارية — قد تتأخر التنبيهات عند إغلاق الشاشة."
                        },
                        color = if (powerState.isIgnoringBatteryOptimizations) palette.primary else palette.textPrimary
                    )

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.BatteryChargingFull, contentDescription = null, tint = palette.textSecondary)
                        Text(
                            text = "البطارية: ${powerState.batteryPercent}%" +
                                (if (powerState.isPowerSaveMode) " • وضع توفير البطارية نشط (تُؤجّل مزامنة الشبكة تلقائياً)" else ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }

                    if (!powerState.isIgnoringBatteryOptimizations) {
                        Button(
                            onClick = {
                                runCatching {
                                    context.startActivity(PowerAndBatteryHelper.buildIgnoreBatteryOptimizationIntent(context))
                                }
                                powerState = PowerAndBatteryHelper.getPowerHealthState(context)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("استثناء التطبيق من تحسين البطارية")
                        }
                    } else {
                        OutlinedButton(
                            onClick = { powerState = PowerAndBatteryHelper.getPowerHealthState(context) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("تحديث فحص حالة الطاقة")
                        }
                    }

                    HorizontalDivider(color = palette.borderSubtle)

                    Text(
                        text = powerState.oemGuidanceTitle,
                        fontWeight = FontWeight.Bold,
                        color = palette.primary
                    )
                    powerState.oemGuidanceSteps.forEachIndexed { i, step ->
                        Text(
                            text = "${i + 1}. $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }

    if (showCustomPeriodicDialog) {
        var customText by remember { mutableStateOf(settings.periodicIntervalMinutes.toString()) }
        AlertDialog(
            onDismissRequest = { showCustomPeriodicDialog = false },
            title = { Text("مدة التذكير بالدقائق") },
            text = {
                OutlinedTextField(
                    value = customText,
                    onValueChange = { customText = it.filter { c -> c.isDigit() } },
                    label = { Text("عدد الدقائق (من 5 إلى 720)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val mins = (customText.toIntOrNull() ?: 60).coerceIn(5, 720)
                    onUpdateSettings { it.copy(periodicIntervalMinutes = mins) }
                    showCustomPeriodicDialog = false
                }) { Text("تطبيق") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomPeriodicDialog = false }) { Text("إلغاء") }
            }
        )
    }
}

@Composable
private fun ReminderTimeRow(
    label: String,
    enabled: Boolean,
    minutesOfDay: Int,
    onToggle: (Boolean) -> Unit,
    onPickTime: (Int) -> Unit
) {
    val palette = LocalAzkarePalette.current
    val context = LocalContext.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .clickable { openTimePicker(context, minutesOfDay, onPickTime) }
        ) {
            Text(label, fontWeight = FontWeight.Medium, color = palette.textPrimary)
            Text("الوقت: ${formatMinutes(minutesOfDay)} (اضغط للتعديل)", style = MaterialTheme.typography.bodySmall, color = palette.primary)
        }
        Switch(checked = enabled, onCheckedChange = onToggle)
    }
}

private fun openTimePicker(
    context: android.content.Context,
    initialMinutes: Int,
    onPicked: (Int) -> Unit
) {
    val hour = (initialMinutes / 60).coerceIn(0, 23)
    val minute = (initialMinutes % 60).coerceIn(0, 59)
    TimePickerDialog(context, { _, h, m -> onPicked(h * 60 + m) }, hour, minute, true).show()
}

private fun formatMinutes(minutesOfDay: Int): String {
    val h = (minutesOfDay / 60).coerceIn(0, 23)
    val m = (minutesOfDay % 60).coerceIn(0, 59)
    return String.format("%02d:%02d", h, m)
}
