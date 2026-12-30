package com.example.passwordvault.data.db.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert
import com.example.passwordvault.data.db.entity.CategoryEntity
import com.example.passwordvault.data.db.entity.EntryEntity
import com.example.passwordvault.data.db.entity.SettingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EntryDao {
    @Query("SELECT * FROM entries WHERE deleted_at IS NULL ORDER BY is_favorite DESC, updated_at DESC")
    fun observeAllActive(): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries WHERE deleted_at IS NOT NULL ORDER BY deleted_at DESC")
    fun observeTrash(): Flow<List<EntryEntity>>

    @Query("SELECT * FROM entries WHERE deleted_at IS NULL ORDER BY is_favorite DESC, updated_at DESC")
    suspend fun getAllActive(): List<EntryEntity>

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun getById(id: String): EntryEntity?

    @Query("SELECT * FROM entries WHERE title = :title AND deleted_at IS NULL")
    suspend fun findByTitle(title: String): List<EntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: EntryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entries: List<EntryEntity>)

    @Update
    suspend fun update(entry: EntryEntity)

    @Upsert
    suspend fun upsert(entry: EntryEntity)

    @Query("UPDATE entries SET is_favorite = :favorite, updated_at = :now WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Int, now: Long)

    @Query("UPDATE entries SET last_used_at = :now WHERE id = :id")
    suspend fun touchLastUsed(id: String, now: Long)

    @Query("UPDATE entries SET deleted_at = :now, expire_at = :expireAt WHERE id = :id")
    suspend fun moveToTrash(id: String, now: Long, expireAt: Long)

    @Query("UPDATE entries SET deleted_at = NULL, expire_at = NULL, category_id = :validCategoryId WHERE id = :id")
    suspend fun restore(id: String, validCategoryId: String?)

    @Query("UPDATE entries SET deleted_at = NULL, expire_at = NULL WHERE id = :id")
    suspend fun restoreAsIs(id: String)

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun permanentlyDelete(id: String)

    @Query("DELETE FROM entries WHERE expire_at IS NOT NULL AND expire_at < :now")
    suspend fun purgeExpired(now: Long)

    @Query("DELETE FROM entries")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM entries WHERE deleted_at IS NULL")
    suspend fun countActive(): Int
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE deleted_at IS NULL ORDER BY sort_order ASC, created_at ASC")
    fun observeActive(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories")
    suspend fun getAll(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id")
    suspend fun getById(id: String): CategoryEntity?

    @Query("SELECT * FROM categories WHERE name = :name AND deleted_at IS NULL")
    suspend fun findByName(name: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Update
    suspend fun update(category: CategoryEntity)

    @Delete
    suspend fun delete(category: CategoryEntity)

    @Query("DELETE FROM categories")
    suspend fun deleteAll()

    @Query("UPDATE entries SET category_id = NULL WHERE category_id = :categoryId")
    suspend fun clearEntriesCategory(categoryId: String)
}

@Dao
interface SettingDao {
    @Query("SELECT * FROM settings")
    fun observeAll(): Flow<List<SettingEntity>>

    @Query("SELECT value FROM settings WHERE `key` = :key")
    suspend fun get(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(setting: SettingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putAll(settings: List<SettingEntity>)

    @Query("DELETE FROM settings")
    suspend fun deleteAll()

    @Delete
    suspend fun delete(setting: SettingEntity)
}
