package com.arcalc.azkare.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AzkareDao {

    @Query(
        """
        SELECT c.id, c.titleAr, c.titleEn, c.icon, c.sortOrder, c.isUserCreated,
               COUNT(a.id) AS totalCount,
               COALESCE(SUM(CASE WHEN a.completedToday = 1 AND a.lastCompletedDate = :today THEN 1 ELSE 0 END), 0) AS completedCount
        FROM categories c
        LEFT JOIN adhkar a ON c.id = a.categoryId
        GROUP BY c.id
        ORDER BY c.isUserCreated ASC, c.sortOrder ASC, c.titleAr ASC
        """
    )
    fun observeCategoriesWithStats(today: String): Flow<List<CategoryWithStats>>

    @Query("SELECT * FROM categories ORDER BY isUserCreated ASC, sortOrder ASC")
    suspend fun getAllCategoriesOnce(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE isUserCreated = 1")
    suspend fun getUserCategoriesOnce(): List<CategoryEntity>

    @Query("SELECT * FROM adhkar WHERE categoryId = :categoryId ORDER BY sortOrder ASC, id ASC")
    fun observeDhikrByCategory(categoryId: String): Flow<List<DhikrEntity>>

    @Query("SELECT * FROM adhkar WHERE isFavorite = 1 ORDER BY categoryId ASC, sortOrder ASC")
    fun observeFavorites(): Flow<List<DhikrEntity>>

    @Query("SELECT * FROM adhkar WHERE isUserCreated = 1 ORDER BY categoryId ASC, sortOrder ASC")
    fun observeUserCreatedDhikr(): Flow<List<DhikrEntity>>

    @Query(
        """
        SELECT * FROM adhkar
        WHERE arabicText LIKE '%' || :query || '%'
           OR plainText LIKE '%' || :query || '%'
           OR COALESCE(title, '') LIKE '%' || :query || '%'
           OR virtueOrSource LIKE '%' || :query || '%'
           OR tagsJson LIKE '%' || :query || '%'
        ORDER BY categoryId ASC, sortOrder ASC
        """
    )
    fun searchAdhkar(query: String): Flow<List<DhikrEntity>>

    @Query("SELECT * FROM adhkar")
    suspend fun getAllDhikrOnce(): List<DhikrEntity>

    @Query("SELECT * FROM adhkar WHERE categoryId = :categoryId ORDER BY sortOrder ASC, id ASC")
    suspend fun getDhikrByCategoryOnce(categoryId: String): List<DhikrEntity>

    @Query("SELECT * FROM adhkar WHERE categoryId = :categoryId AND id = :id LIMIT 1")
    suspend fun getDhikrById(categoryId: String, id: String): DhikrEntity?

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun getCategoryCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCategory(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDhikr(dhikr: DhikrEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDhikrList(items: List<DhikrEntity>)

    @Query("UPDATE adhkar SET isFavorite = :isFavorite WHERE categoryId = :categoryId AND id = :id")
    suspend fun setFavorite(categoryId: String, id: String, isFavorite: Boolean)

    @Query(
        """
        UPDATE adhkar
        SET currentCount = :newCount,
            completedToday = :completedToday,
            lastCompletedDate = :date
        WHERE categoryId = :categoryId AND id = :id
        """
    )
    suspend fun updateCounter(
        categoryId: String,
        id: String,
        newCount: Int,
        completedToday: Boolean,
        date: String
    )

    @Query(
        """
        UPDATE adhkar
        SET currentCount = repeatCount,
            completedToday = 0
        WHERE categoryId = :categoryId
        """
    )
    suspend fun resetCategoryCounters(categoryId: String)

    @Query(
        """
        UPDATE adhkar
        SET currentCount = repeatCount,
            completedToday = 0
        WHERE lastCompletedDate != :today AND lastCompletedDate != ''
        """
    )
    suspend fun resetStaleDailyProgress(today: String)

    @Query("DELETE FROM adhkar WHERE categoryId = :categoryId AND id = :id AND isUserCreated = 1")
    suspend fun deleteUserDhikr(categoryId: String, id: String)

    @Query("DELETE FROM adhkar WHERE categoryId = :categoryId AND isUserCreated = 1")
    suspend fun deleteUserDhikrByCategory(categoryId: String)

    @Query("DELETE FROM categories WHERE id = :categoryId AND isUserCreated = 1")
    suspend fun deleteUserCategory(categoryId: String)

    @Query("DELETE FROM adhkar WHERE categoryId = :categoryId AND isUserCreated = 0 AND id NOT IN (:validIds)")
    suspend fun deleteRemovedRepoItems(categoryId: String, validIds: List<String>)

    /**
     * Atomically merges synced repository category and items while strictly preserving:
     * - User favorites (isFavorite)
     * - Daily counter progress (currentCount, completedToday, lastCompletedDate)
     * - User-created custom Adhkar (isUserCreated = true)
     */
    @Transaction
    suspend fun mergeSyncedCategoryAndItems(
        category: CategoryEntity,
        incomingItems: List<DhikrEntity>
    ): Int {
        val existingCategory = getAllCategoriesOnce().firstOrNull { it.id == category.id }
        if (existingCategory == null || !existingCategory.isUserCreated) {
            upsertCategory(category.copy(isUserCreated = false))
        }

        val existingById = getDhikrByCategoryOnce(category.id).associateBy { it.id }
        var newOrUpdatedCount = 0
        val toUpsert = mutableListOf<DhikrEntity>()

        for (item in incomingItems) {
            val existing = existingById[item.id]
            if (existing != null && existing.isUserCreated) {
                // Never overwrite user-created custom dhikr
                continue
            }
            if (existing == null) {
                newOrUpdatedCount++
                toUpsert.add(item)
            } else {
                val contentChanged = existing.arabicText != item.arabicText ||
                    existing.plainText != item.plainText ||
                    existing.virtueOrSource != item.virtueOrSource ||
                    existing.repeatCount != item.repeatCount ||
                    existing.title != item.title
                if (contentChanged) {
                    newOrUpdatedCount++
                }
                val preservedCurrentCount = if (existing.repeatCount != item.repeatCount) {
                    item.repeatCount.coerceAtMost(existing.currentCount)
                } else {
                    existing.currentCount
                }
                toUpsert.add(
                    item.copy(
                        currentCount = preservedCurrentCount,
                        completedToday = existing.completedToday,
                        lastCompletedDate = existing.lastCompletedDate,
                        isFavorite = existing.isFavorite,
                        isUserCreated = false
                    )
                )
            }
        }

        if (toUpsert.isNotEmpty()) {
            upsertDhikrList(toUpsert)
        }
        val validIds = incomingItems.map { it.id }
        if (validIds.isNotEmpty()) {
            deleteRemovedRepoItems(category.id, validIds)
        }
        return newOrUpdatedCount
    }
}
