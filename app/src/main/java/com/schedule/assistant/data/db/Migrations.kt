package com.schedule.assistant.data.db

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * 数据库迁移。
 *
 * 2 → 3：放开"一天只能一条排班"的限制。
 * 表结构本身不变，只是把 date 上的**唯一索引**换成**普通索引**，
 * 因此不需要重建表，也就不会有数据丢失的风险。
 */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("DROP INDEX IF EXISTS index_shifts_date")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_shifts_date ON shifts(date)")
    }
}
