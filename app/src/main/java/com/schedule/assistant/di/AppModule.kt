package com.schedule.assistant.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import com.schedule.assistant.data.db.AppDatabase
import com.schedule.assistant.data.db.MIGRATION_2_3
import com.schedule.assistant.data.db.MIGRATION_3_4
import com.schedule.assistant.data.db.MIGRATION_4_5
import com.schedule.assistant.data.db.dao.AlarmDao
import com.schedule.assistant.data.db.dao.ReminderRuleDao
import com.schedule.assistant.data.db.dao.RotationPatternDao
import com.schedule.assistant.data.db.dao.ShiftDao
import com.schedule.assistant.data.db.dao.ShiftTypeDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.DB_NAME)
            // 已知版本内置迁移；更早的旧库（1.2.x）结构差异过大，走破坏性重建
            .addMigrations(MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun provideShiftTypeDao(db: AppDatabase): ShiftTypeDao = db.shiftTypeDao()

    @Provides
    fun provideShiftDao(db: AppDatabase): ShiftDao = db.shiftDao()

    @Provides
    fun provideAlarmDao(db: AppDatabase): AlarmDao = db.alarmDao()

    @Provides
    fun provideReminderRuleDao(db: AppDatabase): ReminderRuleDao = db.reminderRuleDao()

    @Provides
    fun provideRotationPatternDao(db: AppDatabase): RotationPatternDao = db.rotationPatternDao()

    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        ) {
            context.preferencesDataStoreFile("app_settings")
        }
}
