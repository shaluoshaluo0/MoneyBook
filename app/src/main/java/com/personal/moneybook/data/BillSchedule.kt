package com.personal.moneybook.data

import java.time.LocalDate

enum class BillFrequency { WEEKLY, MONTHLY, YEARLY }

/** 首次到期日决定每期的星期、日或月日。短月顺延到下一期时仍使用原定日期。 */
data class BillSchedule(val firstDue: LocalDate, val frequency: BillFrequency) {
    fun dateAt(index: Long): LocalDate {
        require(index >= 0)
        return when (frequency) {
            BillFrequency.WEEKLY -> firstDue.plusWeeks(index)
            BillFrequency.MONTHLY -> firstDue.plusMonths(index)
            BillFrequency.YEARLY -> firstDue.plusYears(index)
        }
    }

    /** 从首个未入账期次开始，截止日包含在内。调用方应将进度与账单一起提交。 */
    fun dueDates(nextIndex: Long, through: LocalDate): Sequence<LocalDate> {
        require(nextIndex >= 0)
        return generateSequence(nextIndex) { it + 1 }
            .map(::dateAt)
            .takeWhile { !it.isAfter(through) }
    }
}
