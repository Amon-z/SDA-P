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

/**
 * 3 → 4：新增轮班模板表（P3）。
 *
 * 建表语句必须与 Room 依据实体生成的预期结构逐字一致，否则运行时校验会失败。
 * 结构以 app/schemas/…/4.json 为准。
 */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `rotation_patterns` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `name` TEXT NOT NULL,
                `sequence` TEXT NOT NULL,
                `anchorDate` TEXT NOT NULL,
                `skipHolidays` INTEGER NOT NULL,
                `isPreset` INTEGER NOT NULL,
                `updatedAt` INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }
}

/**
 * 4 → 5：班次类型新增「权重」，用于解决"周期排的班撞上周末/法定节假日"时谁生效。
 *
 * 默认 2（大于休息日默认权重 1），因此升级后原有排班行为不变：照常盖过周末。
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `shift_types` ADD COLUMN `weight` INTEGER NOT NULL DEFAULT 2")
    }
}
