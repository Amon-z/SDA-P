package com.schedule.assistant.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.schedule.assistant.data.db.dao.AlarmDao
import com.schedule.assistant.data.db.dao.ReminderRuleDao
import com.schedule.assistant.data.db.dao.RotationPatternDao
import com.schedule.assistant.data.db.dao.ShiftDao
import com.schedule.assistant.data.db.dao.ShiftTypeDao
import com.schedule.assistant.data.db.entity.AlarmEntity
import com.schedule.assistant.data.db.entity.ReminderRuleEntity
import com.schedule.assistant.data.db.entity.RotationPatternEntity
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity

/**
 * 数据库。
 *
 * 说明：迁移到新栈时数据结构整体重做，因此使用了**新的数据库文件名**
 * （schedule_assistant_v2.db），避免与旧版本的结构冲突导致崩溃。
 * 旧版本数据不会被自动迁移——这是迁移期的已知取舍，后续版本会补一次性导入。
 */
@Database(
    entities = [
        ShiftTypeEntity::class, ShiftEntity::class, AlarmEntity::class,
        ReminderRuleEntity::class, RotationPatternEntity::class
    ],
    version = 5,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun shiftTypeDao(): ShiftTypeDao
    abstract fun shiftDao(): ShiftDao
    abstract fun alarmDao(): AlarmDao
    abstract fun reminderRuleDao(): ReminderRuleDao
    abstract fun rotationPatternDao(): RotationPatternDao

    companion object {
        const val DB_NAME = "schedule_assistant_v2.db"
    }
}
