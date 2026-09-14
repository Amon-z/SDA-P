package com.schedule.assistant.domain

/**
 * 中国大陆法定节假日与调休上班日（内置表，完全离线可用）。
 *
 * 数据来源：国务院办公厅年度节假日安排通知（经公开节假日数据接口整理）。
 * 覆盖年份：2025、2026。2027 年的安排通常在 2026 年底公布，届时更新本表即可。
 *
 * isOffDay = true  法定放假（如"春节""国庆节"）
 * isOffDay = false 调休上班（周末需要补班，如"国庆节后补班"）
 */
data class HolidayInfo(
    val name: String,
    val isOffDay: Boolean
)

object HolidayCalendar {

    private val TABLE: Map<String, HolidayInfo> = mapOf(
        "2025-01-01" to HolidayInfo("元旦", true),
        "2025-01-26" to HolidayInfo("春节前补班", false),
        "2025-01-28" to HolidayInfo("除夕", true),
        "2025-01-29" to HolidayInfo("初一", true),
        "2025-01-30" to HolidayInfo("初二", true),
        "2025-01-31" to HolidayInfo("初三", true),
        "2025-02-01" to HolidayInfo("初四", true),
        "2025-02-02" to HolidayInfo("初五", true),
        "2025-02-03" to HolidayInfo("初六", true),
        "2025-02-04" to HolidayInfo("初七", true),
        "2025-02-08" to HolidayInfo("春节后补班", false),
        "2025-04-04" to HolidayInfo("清明节", true),
        "2025-04-05" to HolidayInfo("清明节", true),
        "2025-04-06" to HolidayInfo("清明节", true),
        "2025-04-27" to HolidayInfo("劳动节前补班", false),
        "2025-05-01" to HolidayInfo("劳动节", true),
        "2025-05-02" to HolidayInfo("劳动节", true),
        "2025-05-03" to HolidayInfo("劳动节", true),
        "2025-05-04" to HolidayInfo("劳动节", true),
        "2025-05-05" to HolidayInfo("劳动节", true),
        "2025-05-31" to HolidayInfo("端午节", true),
        "2025-06-01" to HolidayInfo("端午节", true),
        "2025-06-02" to HolidayInfo("端午节", true),
        "2025-09-28" to HolidayInfo("国庆节前补班", false),
        "2025-10-01" to HolidayInfo("国庆节", true),
        "2025-10-02" to HolidayInfo("国庆节", true),
        "2025-10-03" to HolidayInfo("国庆节", true),
        "2025-10-04" to HolidayInfo("国庆节", true),
        "2025-10-05" to HolidayInfo("国庆节", true),
        "2025-10-06" to HolidayInfo("中秋节", true),
        "2025-10-07" to HolidayInfo("国庆节", true),
        "2025-10-08" to HolidayInfo("国庆节", true),
        "2025-10-11" to HolidayInfo("国庆节后补班", false),
        "2026-01-01" to HolidayInfo("元旦", true),
        "2026-01-02" to HolidayInfo("元旦", true),
        "2026-01-03" to HolidayInfo("元旦", true),
        "2026-01-04" to HolidayInfo("元旦后补班", false),
        "2026-02-14" to HolidayInfo("春节前补班", false),
        "2026-02-15" to HolidayInfo("春节", true),
        "2026-02-16" to HolidayInfo("除夕", true),
        "2026-02-17" to HolidayInfo("初一", true),
        "2026-02-18" to HolidayInfo("初二", true),
        "2026-02-19" to HolidayInfo("初三", true),
        "2026-02-20" to HolidayInfo("初四", true),
        "2026-02-21" to HolidayInfo("初五", true),
        "2026-02-22" to HolidayInfo("初六", true),
        "2026-02-23" to HolidayInfo("初七", true),
        "2026-02-28" to HolidayInfo("春节后补班", false),
        "2026-04-04" to HolidayInfo("清明节", true),
        "2026-04-05" to HolidayInfo("清明节", true),
        "2026-04-06" to HolidayInfo("清明节", true),
        "2026-05-01" to HolidayInfo("劳动节", true),
        "2026-05-02" to HolidayInfo("劳动节", true),
        "2026-05-03" to HolidayInfo("劳动节", true),
        "2026-05-04" to HolidayInfo("劳动节", true),
        "2026-05-05" to HolidayInfo("劳动节", true),
        "2026-05-09" to HolidayInfo("劳动节后补班", false),
        "2026-06-19" to HolidayInfo("端午节", true),
        "2026-06-20" to HolidayInfo("端午节", true),
        "2026-06-21" to HolidayInfo("端午节", true),
        "2026-09-20" to HolidayInfo("中秋节前补班", false),
        "2026-09-25" to HolidayInfo("中秋节", true),
        "2026-09-26" to HolidayInfo("中秋节", true),
        "2026-09-27" to HolidayInfo("中秋节", true),
        "2026-10-01" to HolidayInfo("国庆节", true),
        "2026-10-02" to HolidayInfo("国庆节", true),
        "2026-10-03" to HolidayInfo("国庆节", true),
        "2026-10-04" to HolidayInfo("国庆节", true),
        "2026-10-05" to HolidayInfo("国庆节", true),
        "2026-10-06" to HolidayInfo("国庆节", true),
        "2026-10-07" to HolidayInfo("国庆节", true),
        "2026-10-10" to HolidayInfo("国庆节后补班", false),
    )

    /** 数据覆盖的最后一年；超出范围的日期返回 null（界面不显示节假日信息） */
    val lastCoveredYear: Int = 2026

    fun of(dateKey: String): HolidayInfo? = TABLE[dateKey]

    fun isHoliday(dateKey: String): Boolean = TABLE[dateKey]?.isOffDay == true

    fun isMakeupWorkday(dateKey: String): Boolean = TABLE[dateKey]?.isOffDay == false
}