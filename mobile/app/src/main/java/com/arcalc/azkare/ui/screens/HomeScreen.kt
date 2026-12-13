package com.arcalc.azkare.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.arcalc.azkare.data.local.CategoryWithStats
import com.arcalc.azkare.data.local.DhikrEntity
import com.arcalc.azkare.data.preferences.AzkareSettings
import com.arcalc.azkare.ui.theme.ArabicFonts
import com.arcalc.azkare.ui.theme.LocalAzkarePalette

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    categories: List<CategoryWithStats>,
    favorites: List<DhikrEntity>,
    searchQuery: String,
    searchResults: List<DhikrEntity>,
    settings: AzkareSettings,
    isSyncing: Boolean,
    onSearchQueryChange: (String) -> Unit,
    onRefreshSync: () -> Unit,
    onCategoryClick: (String) -> Unit,
    onOpenFavorites: () -> Unit
) {
    val palette = LocalAzkarePalette.current
    val arabicFont = remember(settings.fontKey, settings.customFontPath) {
        ArabicFonts.resolveFontFamily(settings.fontKey, settings.customFontPath)
    }
    var showFavoritesOnly by remember { mutableStateOf(false) }

    val totalItems = categories.sumOf { it.totalCount }
    val completedItems = categories.sumOf { it.completedCount }
    val overallProgress = if (totalItems > 0) completedItems.toFloat() / totalItems else 0f

    PullToRefreshBox(
        isRefreshing = isSyncing,
        onRefresh = onRefreshSync,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // Header Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = palette.surface),
                border = BorderStroke(1.dp, palette.borderSubtle)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "أذكاري",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = palette.primary,
                                fontFamily = arabicFont
                            )
                            Text(
                                text = "أنجزت اليوم $completedItems من $totalItems ذكراً",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textSecondary
                            )
                        }
                        IconButton(onClick = onRefreshSync) {
                            Icon(
                                imageVector = Icons.Rounded.Sync,
                                contentDescription = "مزامنة",
                                tint = palette.primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { overallProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        color = palette.primary,
                        trackColor = palette.surfaceElevated
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Search Bar
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("ابحث في الأذكار والأدعية والسند...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "مسح")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp)
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !showFavoritesOnly,
                    onClick = { showFavoritesOnly = false },
                    label = { Text("جميع الأقسام (${categories.size})") }
                )
                FilterChip(
                    selected = showFavoritesOnly,
                    onClick = { showFavoritesOnly = true },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Favorite,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("المفضلة (${favorites.size})") }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            when {
                searchQuery.isNotBlank() -> {
                    if (searchResults.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("لا توجد نتائج مطابقة لـ «$searchQuery»", color = palette.textSecondary)
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(searchResults, key = { "${it.categoryId}_${it.id}" }) { item ->
                                DhikrSearchPreviewCard(
                                    dhikr = item,
                                    settings = settings,
                                    onClick = { onCategoryClick(item.categoryId) }
                                )
                            }
                        }
                    }
                }
                showFavoritesOnly -> {
                    if (favorites.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("لم تُضف أي أذكار إلى المفضلة بعد", color = palette.textSecondary)
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 24.dp)
                        ) {
                            items(favorites, key = { "${it.categoryId}_${it.id}" }) { item ->
                                DhikrSearchPreviewCard(
                                    dhikr = item,
                                    settings = settings,
                                    onClick = onOpenFavorites
                                )
                            }
                        }
                    }
                }
                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 160.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 24.dp)
                    ) {
                        items(categories, key = { it.id }) { cat ->
                            CategoryCard(
                                category = cat,
                                onClick = { onCategoryClick(cat.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryCard(
    category: CategoryWithStats,
    onClick: () -> Unit
) {
    val palette = LocalAzkarePalette.current
    val progress = if (category.totalCount > 0) {
        category.completedCount.toFloat() / category.totalCount
    } else 0f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        border = BorderStroke(1.dp, palette.borderSubtle)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = categoryIconFor(category.icon),
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(26.dp)
                )
                if (category.isUserCreated) {
                    Text(
                        text = "مخصص",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primary
                    )
                }
            }

            Text(
                text = category.titleAr,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "${category.completedCount} / ${category.totalCount} ذكراً",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(RoundedCornerShape(5.dp)),
                color = palette.primary,
                trackColor = palette.surfaceElevated
            )
        }
    }
}

@Composable
private fun DhikrSearchPreviewCard(
    dhikr: DhikrEntity,
    settings: AzkareSettings,
    onClick: () -> Unit
) {
    val palette = LocalAzkarePalette.current
    val font = remember(settings.fontKey, settings.customFontPath) {
        ArabicFonts.resolveFontFamily(settings.fontKey, settings.customFontPath)
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = palette.surface),
        border = BorderStroke(1.dp, palette.borderSubtle)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (!dhikr.title.isNullOrBlank()) {
                Text(
                    text = dhikr.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.primary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
            }
            Text(
                text = if (settings.showTashkeel) dhikr.arabicText else dhikr.plainText,
                fontFamily = font,
                fontSize = 18.sp,
                lineHeight = 30.sp,
                color = palette.textPrimary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            if (settings.showVirtueSource && dhikr.virtueOrSource.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = dhikr.virtueOrSource,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

fun categoryIconFor(key: String): ImageVector = when (key) {
    "wb_sunny" -> Icons.Rounded.WbSunny
    "nights_stay" -> Icons.Rounded.NightsStay
    "mosque" -> Icons.Rounded.Mosque
    "bedtime" -> Icons.Rounded.Bedtime
    "alarm" -> Icons.Rounded.Alarm
    "menu_book" -> Icons.Rounded.MenuBook
    "flare" -> Icons.Rounded.Flare
    "shield" -> Icons.Rounded.Shield
    "explore" -> Icons.Rounded.Explore
    "bookmark" -> Icons.Rounded.Bookmark
    else -> Icons.Rounded.AutoAwesome
}
