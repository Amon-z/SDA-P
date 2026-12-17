package com.schedule.assistant.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.schedule.assistant.data.db.AppDatabase
import com.schedule.assistant.data.db.entity.AlarmEntity
import com.schedule.assistant.data.db.entity.RotationPatternEntity
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import com.schedule.assistant.data.repository.RotationPatternRepository
import com.schedule.assistant.data.repository.ShiftTypeRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 数据库运行时验证：在没有真机/模拟器的情况下，用 Robolectric 跑真实的 Room + SQLite，
 * 确保实体定义、DAO 查询、唯一索引等确实能工作（编译通过≠运行时正确）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DatabaseTest {

    private lateinit var db: AppDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `班次类型可以写入并读回`() = runBlocking {
        val id = db.shiftTypeDao().insert(
            ShiftTypeEntity(name = "早班", startTime = "08:00", endTime = "18:00")
        )
        val loaded = db.shiftTypeDao().getById(id)
        assertNotNull(loaded)
        assertEquals("早班", loaded!!.name)
    }

    @Test
    fun `同一天可以排多条班次（P2）`() = runBlocking {
        val dayId = db.shiftTypeDao().insert(ShiftTypeEntity(name = "早班", startTime = "08:00", endTime = "18:00"))
        val nightId = db.shiftTypeDao().insert(ShiftTypeEntity(name = "夜班", startTime = "20:00", endTime = "08:00"))
        db.shiftDao().insert(
            ShiftEntity(date = "2026-09-11", shiftTypeId = dayId, startTime = "08:00", endTime = "18:00")
        )
        db.shiftDao().insert(
            ShiftEntity(date = "2026-09-11", shiftTypeId = nightId, startTime = "20:00", endTime = "08:00")
        )
        assertEquals(2, db.shiftDao().count())
        val shifts = db.shiftDao().getByDate("2026-09-11")
        assertEquals(2, shifts.size)
        assertEquals("08:00", shifts.first().startTime) // 按开始时间升序
    }

    @Test
    fun `删除单条排班只影响那一条`() = runBlocking {
        val typeId = db.shiftTypeDao().insert(ShiftTypeEntity(name = "早班", startTime = "08:00", endTime = "18:00"))
        val firstId = db.shiftDao().insert(
            ShiftEntity(date = "2026-09-11", shiftTypeId = typeId, startTime = "08:00", endTime = "12:00")
        )
        db.shiftDao().insert(
            ShiftEntity(date = "2026-09-11", shiftTypeId = typeId, startTime = "13:00", endTime = "18:00")
        )
        db.shiftDao().deleteById(firstId)
        assertEquals(1, db.shiftDao().count())
        assertEquals("13:00", db.shiftDao().getByDate("2026-09-11").first().startTime)
    }

    @Test
    fun `按月查询返回该月全部班次`() = runBlocking {
        val typeId = db.shiftTypeDao().insert(ShiftTypeEntity(name = "夜班", startTime = "20:00", endTime = "08:00"))
        listOf("2026-09-01", "2026-09-15", "2026-09-30").forEach { date ->
            db.shiftDao().insert(
                ShiftEntity(date = date, shiftTypeId = typeId, startTime = "20:00", endTime = "08:00")
            )
        }
        db.shiftDao().insert(
            ShiftEntity(date = "2026-10-01", shiftTypeId = typeId, startTime = "20:00", endTime = "08:00")
        )
        val september = db.shiftDao().observeBetween("2026-09-01", "2026-09-30").first()
        assertEquals(3, september.size)
    }

    @Test
    fun `闹钟可以开关与排序`() = runBlocking {
        db.alarmDao().insert(AlarmEntity(name = "早班提醒", timeMinutes = 7 * 60 + 30))
        db.alarmDao().insert(AlarmEntity(name = "夜班出门", timeMinutes = 19 * 60))
        val alarms = db.alarmDao().getAll()
        assertEquals(2, alarms.size)
        assertEquals("早班提醒", alarms.first().name) // 按时间升序

        db.alarmDao().setEnabled(alarms.first().id, false)
        assertTrue(db.alarmDao().getAll().none { it.enabled && it.name == "早班提醒" })
    }

    @Test
    fun `用户周期模板可以删除且不影响已排班次`() = runBlocking {
        val typeId = db.shiftTypeDao().insert(
            ShiftTypeEntity(name = "早班", startTime = "08:00", endTime = "18:00")
        )
        db.shiftDao().insert(
            ShiftEntity(date = "2026-09-11", shiftTypeId = typeId, startTime = "08:00", endTime = "18:00")
        )
        val repository = RotationPatternRepository(
            db.rotationPatternDao(),
            ShiftTypeRepository(db.shiftTypeDao())
        )
        repository.save(
            RotationPatternEntity(
                name = "我的模板",
                sequence = listOf(typeId),
                anchorDate = "2026-09-01",
                isPreset = false
            )
        )

        val saved = repository.getAll().single { it.name == "我的模板" }
        repository.delete(saved)

        assertTrue(repository.getAll().none { it.name == "我的模板" })
        assertEquals(1, db.shiftDao().count())
    }

    @Test
    fun `内置周期模板不允许删除`() = runBlocking {
        val typeId = db.shiftTypeDao().insert(
            ShiftTypeEntity(name = "早班", startTime = "08:00", endTime = "18:00")
        )
        val repository = RotationPatternRepository(
            db.rotationPatternDao(),
            ShiftTypeRepository(db.shiftTypeDao())
        )
        repository.save(
            RotationPatternEntity(
                name = "内置班制",
                sequence = listOf(typeId),
                anchorDate = "2026-09-01",
                isPreset = true
            )
        )

        val saved = repository.getAll().single { it.name == "内置班制" }
        repository.delete(saved)

        assertEquals(1, repository.getAll().count { it.name == "内置班制" })
    }
}
