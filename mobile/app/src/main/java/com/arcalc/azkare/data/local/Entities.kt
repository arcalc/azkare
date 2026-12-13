package com.arcalc.azkare.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: String,
    val titleAr: String,
    val titleEn: String,
    val icon: String,
    val sortOrder: Int,
    val fileName: String,
    val sha256: String,
    val isUserCreated: Boolean = false,
    val itemsCount: Int = 0
)

@Entity(
    tableName = "adhkar",
    primaryKeys = ["categoryId", "id"],
    indices = [Index(value = ["categoryId"]), Index(value = ["isFavorite"])]
)
data class DhikrEntity(
    val id: String,
    val categoryId: String,
    val title: String?,
    val arabicText: String,
    val plainText: String,
    val virtueOrSource: String,
    val repeatCount: Int,
    val currentCount: Int,
    val completedToday: Boolean = false,
    val lastCompletedDate: String = "",
    val isFavorite: Boolean = false,
    val isUserCreated: Boolean = false,
    val audioHint: String? = null,
    val tagsJson: String = "[]",
    val sortOrder: Int = 0
)

data class CategoryWithStats(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val icon: String,
    val sortOrder: Int,
    val isUserCreated: Boolean,
    val totalCount: Int,
    val completedCount: Int
)
