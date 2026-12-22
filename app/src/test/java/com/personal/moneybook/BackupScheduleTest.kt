package com.personal.moneybook

import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class BackupScheduleTest {
    @Test fun calendarBoundariesAndDelayedRun() {
        fun verify(mode: String, start: String, end: String) {
            val last = ZonedDateTime.parse(start)
            val due = ZonedDateTime.parse(end)
            assertFalse(backupDue(mode,last,due.minusSeconds(1)))
            assertTrue(backupDue(mode,last,due))
            val delayed = due.plusMonths(2)
            assertTrue(backupDue(mode,last,delayed))
            assertFalse(backupDue(mode,delayed,delayed))
            assertFalse(backupDue("关闭",last,delayed))
        }
        verify("每天","2024-02-28T12:00Z","2024-02-29T12:00Z")
        verify("每周","2025-12-29T12:00Z","2026-01-05T12:00Z")
        verify("每月","2024-01-31T12:00Z","2024-02-29T12:00Z")
        verify("每月","2025-01-31T12:00Z","2025-02-28T12:00Z")
        verify("每天","2025-03-08T12:00-05:00[America/New_York]","2025-03-09T12:00-04:00[America/New_York]")
    }
}
