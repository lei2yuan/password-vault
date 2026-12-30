package com.example.passwordvault.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import com.example.passwordvault.data.db.dao.CategoryDao
import com.example.passwordvault.data.db.dao.EntryDao
import com.example.passwordvault.data.db.dao.SettingDao
import com.example.passwordvault.data.db.entity.CategoryEntity
import com.example.passwordvault.data.db.entity.EntryEntity
import com.example.passwordvault.data.db.entity.PasswordHistoryEntity
import com.example.passwordvault.data.db.entity.SettingEntity

/**
 * 本地加密数据库。
 * 版本号 1；后续升级必须添加显式 Migration，禁止使用 fallbackToDestructiveMigration 作为常规方案。
 */
@Database(
    entities = [
        CategoryEntity::class,
        EntryEntity::class,
        SettingEntity::class,
        PasswordHistoryEntity::class
    ],
    version = 1,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun entryDao(): EntryDao
    abstract fun categoryDao(): CategoryDao
    abstract fun settingDao(): SettingDao
}

object DatabaseMigrations {
    /**
     * 迁移数组；v1 为初始版本所以为空。
     * 升级示例：
     * val MIGRATION_1_2 = object : Migration(1, 2) {
     *     override fun migrate(db: SupportSQLiteDatabase) {
     *         db.execSQL("ALTER TABLE entries ADD COLUMN new_col TEXT NOT NULL DEFAULT ''")
     *     }
     * }
     */
    val ALL: Array<Migration> = emptyArray()
}
