package com.schedule.assistant.sync

import com.schedule.assistant.backup.BackupPayload
import com.schedule.assistant.data.db.entity.AlarmEntity
import com.schedule.assistant.data.db.entity.RotationPatternEntity
import com.schedule.assistant.data.db.entity.ShiftEntity
import com.schedule.assistant.data.db.entity.ShiftTypeEntity

/** 合并统计（用于向用户解释这次同步发生了什么） */
data class MergeStats(
    val keptLocalChanges: Int = 0,
    val keptRemoteChanges: Int = 0,
    val conflicts: Int = 0,
    val deletedLocal: Int = 0,
    val deletedRemote: Int = 0,
    val addedFromRemote: Int = 0,
    val firstSync: Boolean = false
) {
    val totalChanges: Int
        get() = keptLocalChanges + keptRemoteChanges + conflicts +
            deletedLocal + deletedRemote + addedFromRemote
}

data class MergeResult(
    val payload: BackupPayload,
    val stats: MergeStats,
    val notes: List<String> = emptyList()
)

/**
 * 三方合并：本地 / 远端 / 上次同步基线。
 *
 * 规则：
 * - 只有一边改了 → 采用改过的那一边
 * - 两边都改了 → 按更新时间新者胜；时间戳相同但内容不同时保留双方副本（不静默覆盖）
 * - 基线里有、某一边没有了 → 视为删除，并把删除同步到另一边
 * - 首次同步（没有基线）→ 只做并集，绝不删除任何数据
 *
 * 纯逻辑，不依赖 Android 框架，可直接单测。
 */
object SyncMerger {

    fun merge(local: BackupPayload, remote: BackupPayload?, base: BackupPayload?): MergeResult {
        if (remote == null) {
            return MergeResult(
                payload = local,
                stats = MergeStats(firstSync = true, keptLocalChanges = local.shifts.size),
                notes = listOf("远端还没有备份文件，已上传本机数据")
            )
        }

        val firstSync = base == null
        val notes = mutableListOf<String>()

        val types = mergeRecords(
            local = local.shiftTypes, remote = remote.shiftTypes, base = base?.shiftTypes,
            idOf = { it.id }, updatedOf = { it.updatedAt }, firstSync = firstSync
        )
        val shifts = mergeRecords(
            local = local.shifts, remote = remote.shifts, base = base?.shifts,
            idOf = { it.id }, updatedOf = { it.updatedAt }, firstSync = firstSync
        )
        val alarms = mergeRecords(
            local = local.alarms, remote = remote.alarms, base = base?.alarms,
            idOf = { it.id }, updatedOf = { it.updatedAt }, firstSync = firstSync
        )
        val rules = mergeRecords(
            local = local.reminderRules, remote = remote.reminderRules, base = base?.reminderRules,
            idOf = { it.shiftTypeId }, updatedOf = { it.updatedAt }, firstSync = firstSync
        )
        val patterns = mergeRecords(
            local = local.rotationPatterns, remote = remote.rotationPatterns, base = base?.rotationPatterns,
            idOf = { it.id }, updatedOf = { it.updatedAt }, firstSync = firstSync
        )

        val stats = MergeStats(
            keptLocalChanges = types.keptLocal + shifts.keptLocal + alarms.keptLocal + rules.keptLocal + patterns.keptLocal,
            keptRemoteChanges = types.keptRemote + shifts.keptRemote + alarms.keptRemote + rules.keptRemote + patterns.keptRemote,
            conflicts = types.conflicts + shifts.conflicts + alarms.conflicts + rules.conflicts + patterns.conflicts,
            deletedLocal = types.deletedLocal + shifts.deletedLocal + alarms.deletedLocal + rules.deletedLocal + patterns.deletedLocal,
            deletedRemote = types.deletedRemote + shifts.deletedRemote + alarms.deletedRemote + rules.deletedRemote + patterns.deletedRemote,
            addedFromRemote = types.addedFromRemote + shifts.addedFromRemote + alarms.addedFromRemote + rules.addedFromRemote + patterns.addedFromRemote,
            firstSync = firstSync
        )

        if (firstSync) notes += "首次同步：只做并集，不会删除任何数据"
        if (stats.conflicts > 0) notes += "有 ${stats.conflicts} 处两边都改过，已按更新时间合并，同时间的冲突保留双方副本"

        return MergeResult(
            payload = BackupPayload(
                formatVersion = BackupPayload.CURRENT_FORMAT_VERSION,
                appVersion = local.appVersion,
                exportedAt = local.exportedAt,
                shiftTypes = types.list,
                shifts = shifts.list,
                alarms = alarms.list,
                reminderRules = rules.list,
                rotationPatterns = patterns.list
            ),
            stats = stats,
            notes = notes
        )
    }

    private data class ListMerge<T>(
        val list: List<T>,
        val keptLocal: Int = 0,
        val keptRemote: Int = 0,
        val conflicts: Int = 0,
        val deletedLocal: Int = 0,
        val deletedRemote: Int = 0,
        val addedFromRemote: Int = 0
    )

    private fun <T : Any> mergeRecords(
        local: List<T>,
        remote: List<T>,
        base: List<T>?,
        idOf: (T) -> Long,
        updatedOf: (T) -> Long,
        firstSync: Boolean
    ): ListMerge<T> {
        val localById = local.associateBy(idOf)
        val remoteById = remote.associateBy(idOf)
        val baseById = base?.associateBy(idOf) ?: emptyMap()

        val result = LinkedHashMap<Long, T>()
        var keptLocal = 0
        var keptRemote = 0
        var conflicts = 0
        var deletedLocal = 0
        var deletedRemote = 0
        var addedFromRemote = 0
        var nextId = (local + remote).maxOfOrNull(idOf) ?: 0L

        (localById.keys + remoteById.keys).forEach { id ->
            val l = localById[id]
            val r = remoteById[id]
            val inBase = baseById.containsKey(id)

            if (l != null && r != null) {
                val lTime = updatedOf(l)
                val rTime = updatedOf(r)
                when {
                    lTime > rTime -> { result[id] = l; keptLocal++ }
                    rTime > lTime -> { result[id] = r; keptRemote++ }
                    l == r -> result[id] = l
                    else -> {
                        // 时间戳相同但内容不同：两份都保留，远端那份换一个新 id
                        result[id] = l
                        conflicts++
                        nextId += 1
                        result[nextId] = copyWithId(r, nextId)
                    }
                }
            } else if (l != null) {
                if (!firstSync && inBase) {
                    deletedRemote++   // 远端删掉了
                } else {
                    result[id] = l
                    keptLocal++
                }
            } else if (r != null) {
                if (!firstSync && inBase) {
                    deletedLocal++    // 本机删掉了
                } else {
                    result[id] = r
                    addedFromRemote++
                }
            }
        }

        return ListMerge(
            list = result.values.toList(),
            keptLocal = keptLocal,
            keptRemote = keptRemote,
            conflicts = conflicts,
            deletedLocal = deletedLocal,
            deletedRemote = deletedRemote,
            addedFromRemote = addedFromRemote
        )
    }

    /** 冲突时给记录换一个新 id（只对带自增主键的类型调用） */
    private fun <T : Any> copyWithId(record: T, id: Long): T {
        val copy: Any = when (record) {
            is ShiftEntity -> record.copy(id = id)
            is ShiftTypeEntity -> record.copy(id = id)
            is AlarmEntity -> record.copy(id = id)
            is RotationPatternEntity -> record.copy(id = id)
            else -> record
        }
        @Suppress("UNCHECKED_CAST")
        return copy as T
    }
}
