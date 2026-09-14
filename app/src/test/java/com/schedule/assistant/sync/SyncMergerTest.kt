package com.schedule.assistant.sync

import com.schedule.assistant.backup.BackupPayload
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyncMergerTest {

    private fun shift(id: Long, date: String, updatedAt: Long, note: String = "") =
        ShiftEntity(
            id = id, date = date, shiftTypeId = 1,
            startTime = "08:00", endTime = "18:00", note = note, updatedAt = updatedAt
        )

    private fun payload(
        shifts: List<ShiftEntity> = emptyList(),
        types: List<ShiftTypeEntity> = listOf(ShiftTypeEntity(id = 1, name = "早班"))
    ) = BackupPayload(appVersion = "test", exportedAt = "now", shiftTypes = types, shifts = shifts)

    @Test
    fun `只有远端改了就用远端`() {
        val base = payload(shifts = listOf(shift(1, "2026-09-01", 100)))
        val local = payload(shifts = listOf(shift(1, "2026-09-01", 100)))
        val remote = payload(shifts = listOf(shift(1, "2026-09-01", 200, "远端改的")))

        val result = SyncMerger.merge(local, remote, base)
        assertEquals(1, result.payload.shifts.size)
        assertEquals("远端改的", result.payload.shifts.first().note)
        assertEquals(1, result.stats.keptRemoteChanges)
    }

    @Test
    fun `只有本机改了就用本机`() {
        val base = payload(shifts = listOf(shift(1, "2026-09-01", 100)))
        val local = payload(shifts = listOf(shift(1, "2026-09-01", 300, "本机改的")))
        val remote = payload(shifts = listOf(shift(1, "2026-09-01", 100)))

        val result = SyncMerger.merge(local, remote, base)
        assertEquals("本机改的", result.payload.shifts.first().note)
        assertEquals(1, result.stats.keptLocalChanges)
    }

    @Test
    fun `两边都改时新者胜`() {
        val base = payload(shifts = listOf(shift(1, "2026-09-01", 100)))
        val local = payload(shifts = listOf(shift(1, "2026-09-01", 300, "本机改的")))
        val remote = payload(shifts = listOf(shift(1, "2026-09-01", 200, "远端改的")))

        val result = SyncMerger.merge(local, remote, base)
        assertEquals("本机改的", result.payload.shifts.first().note)
    }

    @Test
    fun `时间相同但内容不同则保留双方副本`() {
        val base = payload(shifts = listOf(shift(1, "2026-09-01", 100)))
        val local = payload(shifts = listOf(shift(1, "2026-09-01", 200, "A")))
        val remote = payload(shifts = listOf(shift(1, "2026-09-01", 200, "B")))

        val result = SyncMerger.merge(local, remote, base)
        assertEquals(2, result.payload.shifts.size)
        assertEquals(1, result.stats.conflicts)
        assertEquals(setOf("A", "B"), result.payload.shifts.map { it.note }.toSet())
        // id 必须不同，否则落库会互相覆盖
        assertEquals(2, result.payload.shifts.map { it.id }.toSet().size)
    }

    @Test
    fun `本机删除会同步到远端`() {
        val base = payload(shifts = listOf(shift(1, "2026-09-01", 100), shift(2, "2026-09-02", 100)))
        val local = payload(shifts = listOf(shift(2, "2026-09-02", 100)))
        val remote = payload(shifts = listOf(shift(1, "2026-09-01", 100), shift(2, "2026-09-02", 100)))

        val result = SyncMerger.merge(local, remote, base)
        assertEquals(1, result.payload.shifts.size)
        assertEquals(2L, result.payload.shifts.first().id)
        assertEquals(1, result.stats.deletedLocal)
    }

    @Test
    fun `远端新增会合并到本地`() {
        val base = payload(shifts = listOf(shift(1, "2026-09-01", 100)))
        val local = payload(shifts = listOf(shift(1, "2026-09-01", 100)))
        val remote = payload(shifts = listOf(shift(1, "2026-09-01", 100), shift(9, "2026-09-09", 150)))

        val result = SyncMerger.merge(local, remote, base)
        assertEquals(2, result.payload.shifts.size)
        assertEquals(1, result.stats.addedFromRemote)
    }

    @Test
    fun `首次同步只做并集不删除`() {
        val local = payload(shifts = listOf(shift(1, "2026-09-01", 100)))
        val remote = payload(shifts = listOf(shift(2, "2026-09-02", 100)))

        val result = SyncMerger.merge(local, remote, base = null)
        assertEquals(2, result.payload.shifts.size)
        assertTrue(result.stats.firstSync)
        assertEquals(0, result.stats.deletedLocal)
        assertEquals(0, result.stats.deletedRemote)
    }

    @Test
    fun `远端没有文件时直接上传本地数据`() {
        val local = payload(shifts = listOf(shift(1, "2026-09-01", 100)))
        val result = SyncMerger.merge(local, remote = null, base = null)
        assertEquals(1, result.payload.shifts.size)
        assertTrue(result.stats.firstSync)
    }

    @Test
    fun `本机新增会保留下来`() {
        val base = payload(shifts = listOf(shift(1, "2026-09-01", 100)))
        val local = payload(shifts = listOf(shift(1, "2026-09-01", 100), shift(5, "2026-09-05", 120)))
        val remote = payload(shifts = listOf(shift(1, "2026-09-01", 100)))

        val result = SyncMerger.merge(local, remote, base)
        assertEquals(2, result.payload.shifts.size)
        assertEquals(0, result.stats.deletedRemote)
    }
}
