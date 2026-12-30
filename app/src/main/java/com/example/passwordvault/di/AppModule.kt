package com.example.passwordvault.di

import android.content.Context
import androidx.room.Room
import com.example.passwordvault.data.db.AppDatabase
import com.example.passwordvault.data.db.DatabaseMigrations
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    /** 不使用 fallbackToDestructiveMigration：升级失败时保留用户数据并提示导出备份 */
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, "password_vault.db")
            .addMigrations(*DatabaseMigrations.ALL)
            .build()

    @Provides fun provideEntryDao(db: AppDatabase) = db.entryDao()
    @Provides fun provideCategoryDao(db: AppDatabase) = db.categoryDao()
    @Provides fun provideSettingDao(db: AppDatabase) = db.settingDao()
}
