package com.schedule.assistant.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.schedule.assistant.data.db.AppDatabase
import com.schedule.assistant.data.db.entity.AlarmEntity
import com.schedule.assistant.data.db.entity.ReminderRuleEntity
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 备份 / 恢复的端到端验证：真实序列化 + 真实数据库事务。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: BackupRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = BackupRepository(context, db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `导出后恢复能完整还原数据`() = runBlocking {
        // 造数据
        val typeId = db.shiftTypeDao().insert(
            ShiftTypeEntity(name = "早班", startTime = "08:00", endTime = "18:00", color = 0xFF4CAF50.toInt())
        )
        db.shiftDao().insert(
            ShiftEntity(date = "2026-09-12", shiftTypeId = typeId, startTime = "08:00", endTime = "18:00", note = "带工牌")
        )
        db.alarmDao().insert(AlarmEntity(name = "起床", timeMinutes = 7 * 60))
        db.reminderRuleDao().upsert(ReminderRuleEntity(shiftTypeId = typeId, leadMinutes = 60, enabled = true))

        // 导出
        val file = repository.export()
        assertTrue(file.exists())
        assertTrue(file.length() > 0)

        // 清空后恢复
        db.shiftDao().deleteAll()
        db.alarmDao().deleteAll()
        db.reminderRuleDao().deleteAll()
        db.shiftTypeDao().deleteAll()
        assertEquals(0, db.shiftDao().count())

        val result = repository.restore(file)
        assertTrue(result.message, result.success)
        assertEquals(1, result.shiftCount)

        // 校验还原结果
        assertEquals(1, db.shiftTypeDao().count())
        assertEquals(1, db.shiftDao().count())
        val restored = db.shiftDao().getByDate("2026-09-12").first()
        assertEquals("08:00", restored.startTime)
        assertEquals("带工牌", restored.note)
        assertEquals(1, db.alarmDao().getAll().size)
        assertEquals(1, db.reminderRuleDao().getAll().size)
        assertEquals(60, db.reminderRuleDao().getAll().first().leadMinutes)
    }

    @Test
    fun `损坏的文件不会破坏现有数据`() = runBlocking {
        val typeId = db.shiftTypeDao().insert(ShiftTypeEntity(name = "早班"))
        db.shiftDao().insert(ShiftEntity(date = "2026-09-12", shiftTypeId = typeId))

        val bad = java.io.File(
            ApplicationProvider.getApplicationContext<Context>().cacheDir, "bad.json"
        )
        bad.writeText("{ 这不是合法 JSON ")

        val result = repository.restore(bad)
        assertTrue(!result.success)
        // 原有数据必须还在
        assertEquals(1, db.shiftDao().count())
    }

    @Test
    fun `空备份会被拒绝且不清空数据`() = runBlocking {
        val typeId = db.shiftTypeDao().insert(ShiftTypeEntity(name = "早班"))
        db.shiftDao().insert(ShiftEntity(date = "2026-09-12", shiftTypeId = typeId))

        val empty = java.io.File(
            ApplicationProvider.getApplicationContext<Context>().cacheDir, "empty.json"
        )
        empty.writeText("""{"formatVersion":1,"shiftTypes":[],"shifts":[]}""")

        val result = repository.restore(empty)
        assertTrue(!result.success)
        assertEquals(1, db.shiftDao().count())
    }
}
