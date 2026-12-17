package com.feelgoodinc.paymentapp.data

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class SyncTimeTest {
    private fun at(day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance().apply {
            clear()
            set(2026, Calendar.DECEMBER, day, hour, minute)
        }.timeInMillis

    @Test
    fun `same day shows only the time`() {
        assertEquals("9:38 AM", syncTime(at(15, 9, 38), now = at(15, 23, 59)))
    }

    @Test
    fun `an earlier day also shows the date`() {
        assertEquals("Dec 15, 11:59 PM", syncTime(at(15, 23, 59), now = at(16, 0, 1)))
    }
}
