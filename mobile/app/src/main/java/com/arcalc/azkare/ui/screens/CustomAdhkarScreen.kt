package com.arcalc.azkare.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.arcalc.azkare.data.local.CategoryWithStats
import com.arcalc.azkare.data.local.DhikrEntity
import com.arcalc.azkare.ui.theme.LocalAzkarePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomAdhkarScreen(
    categories: List<CategoryWithStats>,
    userItems: List<DhikrEntity>,
    onCreateCategory: (String) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onSaveCustomDhikr: (categoryId: String, existingId: String?, title: String?, text: String, source: String, repeatCount: Int) -> Unit,
    onDeleteCustomDhikr: (categoryId: String, id: String) -> Unit,
    onOpenCategory: (String) -> Unit
) {
    val palette = LocalAzkarePalette.current
    var showNewCategoryDialog by remember { mutableStateOf(false) }
    var editingDhikr by remember { mutableStateOf<DhikrEntity?>(null) }
    var showNewDhikrDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp)
    ) {
        item {
            Text(
                text = "أذكاري المخصصة",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = palette.primary
            )
            Text(
                text = "أنشئ تصنيفاتك الخاصة وأضف أذكارك أو أدعيتك مع تحديد عدد التكرار، ولا تتأثر أبداً بمزامنة المستودع.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        editingDhikr = null
                        showNewDhikrDialog = true
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text("إضافة ذكر")
                }
                OutlinedButton(
                    onClick = { showNewCategoryDialog = true },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text("تصنيف جديد")
                }
            }
        }

        val customCategories = categories.filter { it.isUserCreated }
        if (customCategories.isNotEmpty()) {
            item {
                Text(
                    text = "التصنيفات المخصصة",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary
                )
            }
            items(customCategories, key = { it.id }) { cat ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenCategory(cat.id) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = palette.surface),
                    border = BorderStroke(1.dp, palette.borderSubtle)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(cat.titleAr, fontWeight = FontWeight.Bold, color = palette.textPrimary)
                            Text("${cat.totalCount} ذكراً", style = MaterialTheme.typography.bodySmall, color = palette.textSecondary)
                        }
                        IconButton(onClick = { onDeleteCategory(cat.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "حذف التصنيف", tint = palette.textSecondary)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "الأذكار المخصصة (${userItems.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
        }

        if (userItems.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = palette.surface),
                    border = BorderStroke(1.dp, palette.borderSubtle)
                ) {
                    Text(
                        text = "لم تضف أي ذكر مخصص بعد. اضغط «إضافة ذكر» للبدء.",
                        modifier = Modifier.padding(16.dp),
                        color = palette.textSecondary
                    )
                }
            }
        } else {
            items(userItems, key = { "${it.categoryId}_${it.id}" }) { dhikr ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenCategory(dhikr.categoryId) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = palette.surface),
                    border = BorderStroke(1.dp, palette.borderSubtle)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = dhikr.title ?: "ذكر مخصص",
                                fontWeight = FontWeight.Bold,
                                color = palette.primary
                            )
                            Row {
                                IconButton(onClick = {
                                    editingDhikr = dhikr
                                    showNewDhikrDialog = true
                                }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "تعديل")
                                }
                                IconButton(onClick = { onDeleteCustomDhikr(dhikr.categoryId, dhikr.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "حذف")
                                }
                            }
                        }
                        Text(dhikr.arabicText, color = palette.textPrimary)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "التكرار: ${dhikr.repeatCount}" +
                                if (dhikr.virtueOrSource.isNotBlank()) " • ${dhikr.virtueOrSource}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        }
    }

    if (showNewCategoryDialog) {
        var catName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewCategoryDialog = false },
            title = { Text("تصنيف جديد") },
            text = {
                OutlinedTextField(
                    value = catName,
                    onValueChange = { catName = it },
                    label = { Text("اسم التصنيف (مثال: أذكار الدراسة)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateCategory(catName)
                        showNewCategoryDialog = false
                    },
                    enabled = catName.isNotBlank()
                ) { Text("إنشاء") }
            },
            dismissButton = {
                TextButton(onClick = { showNewCategoryDialog = false }) { Text("إلغاء") }
            }
        )
    }

    if (showNewDhikrDialog) {
        val defaultCategoryId = editingDhikr?.categoryId
            ?: categories.firstOrNull { it.isUserCreated }?.id
            ?: categories.firstOrNull()?.id
            ?: "morning"
        var selectedCatId by remember { mutableStateOf(defaultCategoryId) }
        var catDropdownExpanded by remember { mutableStateOf(false) }
        var title by remember { mutableStateOf(editingDhikr?.title.orEmpty()) }
        var arabicText by remember { mutableStateOf(editingDhikr?.arabicText.orEmpty()) }
        var source by remember { mutableStateOf(editingDhikr?.virtueOrSource.orEmpty()) }
        var repeatText by remember { mutableStateOf((editingDhikr?.repeatCount ?: 3).toString()) }

        AlertDialog(
            onDismissRequest = { showNewDhikrDialog = false },
            title = { Text(if (editingDhikr == null) "إضافة ذكر مخصص" else "تعديل الذكر") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExposedDropdownMenuBox(
                        expanded = catDropdownExpanded,
                        onExpandedChange = { catDropdownExpanded = !catDropdownExpanded }
                    ) {
                        val selectedTitle = categories.firstOrNull { it.id == selectedCatId }?.titleAr ?: "اختر التصنيف"
                        OutlinedTextField(
                            value = selectedTitle,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("التصنيف") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = catDropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = catDropdownExpanded,
                            onDismissRequest = { catDropdownExpanded = false }
                        ) {
                            categories.forEach { cat ->
                                DropdownMenuItem(
                                    text = { Text(cat.titleAr) },
                                    onClick = {
                                        selectedCatId = cat.id
                                        catDropdownExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("عنوان اختياري") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = arabicText,
                        onValueChange = { arabicText = it },
                        label = { Text("نص الذكر أو الدعاء") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = source,
                        onValueChange = { source = it },
                        label = { Text("الفضل أو السند (اختياري)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = repeatText,
                        onValueChange = { repeatText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("عدد التكرار") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val count = repeatText.toIntOrNull()?.coerceIn(1, 10_000) ?: 1
                        onSaveCustomDhikr(
                            selectedCatId,
                            editingDhikr?.id,
                            title,
                            arabicText,
                            source,
                            count
                        )
                        showNewDhikrDialog = false
                    },
                    enabled = arabicText.isNotBlank()
                ) { Text("حفظ") }
            },
            dismissButton = {
                TextButton(onClick = { showNewDhikrDialog = false }) { Text("إلغاء") }
            }
        )
    }
}
