package com.personal.moneybook.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** Material 3 日期选择器用 UTC 毫秒表示日历日，避免设备时区造成日期偏移。 */
object DatePickerDate {
    fun toMillis(date: LocalDate): Long = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    fun fromMillis(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
}
