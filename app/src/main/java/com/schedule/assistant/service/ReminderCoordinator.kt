package com.schedule.assistant.service

import com.schedule.assistant.data.repository.ReminderRuleRepository
import com.schedule.assistant.data.repository.ShiftRepository
import com.schedule.assistant.data.repository.ShiftTypeRepository
import com.schedule.assistant.domain.ReminderOccurrence
import com.schedule.assistant.domain.ReminderPlanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 提醒闭环的调度中枢：班表 / 班次类型 / 提醒规则 任一变化
 * → 重新计算未来 30 天的提醒 → 整体替换系统闹钟。
 *
 * 这就是"排完班不用再手动设闹钟"的实现位置。
 */
@Singleton
class ReminderCoordinator @Inject constructor(
    private val shiftRepository: ShiftRepository,
    private val shiftTypeRepository: ShiftTypeRepository,
    private val ruleRepository: ReminderRuleRepository,
    private val scheduler: ReminderScheduler
) {
    /** 观察数据变化并自动重排（在 Application 里启动一次） */
    fun start(scope: CoroutineScope) {
        scope.launch {
            combine(
                shiftRepository.observeAll(),
                shiftTypeRepository.observeAll(),
                ruleRepository.observeAll()
            ) { shifts, types, rules -> Triple(shifts, types, rules) }
                .conflate()
                .collect { (shifts, types, rules) ->
                    val plan = ReminderPlanner.plan(
                        shifts = shifts,
                        types = types,
                        rules = rules.associateBy { it.shiftTypeId },
                        from = LocalDate.now(),
                        days = PLAN_DAYS,
                        nowMillis = System.currentTimeMillis()
                    )
                    scheduler.reschedule(plan)
                }
        }
    }

    /** 立即重排一次（开机、时间变更、授予权限后调用） */
    suspend fun rescheduleNow() {
        val plan = ReminderPlanner.plan(
            shifts = shiftRepository.getAll(),
            types = shiftTypeRepository.getAll(),
            rules = ruleRepository.getAll().associateBy { it.shiftTypeId },
            from = LocalDate.now(),
            days = PLAN_DAYS,
            nowMillis = System.currentTimeMillis()
        )
        scheduler.reschedule(plan)
    }

    /** 供界面预览：未来 N 天内将要触发的提醒 */
    suspend fun upcoming(days: Int = 14): List<ReminderOccurrence> = ReminderPlanner.plan(
        shifts = shiftRepository.getAll(),
        types = shiftTypeRepository.getAll(),
        rules = ruleRepository.getAll().associateBy { it.shiftTypeId },
        from = LocalDate.now(),
        days = days,
        nowMillis = System.currentTimeMillis()
    )

    companion object {
        /** 一次排定未来 30 天的提醒；数据变化时会随时重排 */
        const val PLAN_DAYS = 30
    }
}
