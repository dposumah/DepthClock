package com.depthclock.wallpaper

import com.depthclock.wallpaper.engine.ClockRenderer
import com.depthclock.wallpaper.model.DateFormatMode
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class ClockFormattingTest {

    @Test
    fun formats24HourWithAndWithoutLeadingZero() {
        val padded = ClockRenderer.formatTimeParts(hour24 = 7, minute = 5, use24HourFormat = true, leadingZero = true)
        assertEquals("07", padded.hourStr)
        assertEquals("05", padded.minuteStr)
        assertEquals("", padded.amPm)

        val unpadded = ClockRenderer.formatTimeParts(hour24 = 7, minute = 5, use24HourFormat = true, leadingZero = false)
        assertEquals("7", unpadded.hourStr)
        assertEquals("05", unpadded.minuteStr)
    }

    @Test
    fun formats12HourMidnightAndAfternoonCorrectly() {
        val midnight = ClockRenderer.formatTimeParts(hour24 = 0, minute = 15, use24HourFormat = false, leadingZero = true)
        assertEquals("12", midnight.hourStr)
        assertEquals("15", midnight.minuteStr)
        assertEquals("AM", midnight.amPm)

        val afternoon = ClockRenderer.formatTimeParts(hour24 = 15, minute = 42, use24HourFormat = false, leadingZero = false)
        assertEquals("3", afternoon.hourStr)
        assertEquals("42", afternoon.minuteStr)
        assertEquals("PM", afternoon.amPm)
    }

    @Test
    fun formatsIndonesianAndEnglishDates() {
        val fullId = ClockRenderer.formatDate(
            dayOfWeek = Calendar.SUNDAY,
            dayOfMonth = 27,
            monthZeroBased = Calendar.DECEMBER,
            mode = DateFormatMode.FULL_ID
        )
        assertEquals("Minggu, 27 Des", fullId)

        val shortId = ClockRenderer.formatDate(
            dayOfWeek = Calendar.MONDAY,
            dayOfMonth = 5,
            monthZeroBased = Calendar.MAY,
            mode = DateFormatMode.SHORT_ID
        )
        assertEquals("Sen 5/5", shortId)

        val fullEn = ClockRenderer.formatDate(
            dayOfWeek = Calendar.SUNDAY,
            dayOfMonth = 27,
            monthZeroBased = Calendar.DECEMBER,
            mode = DateFormatMode.FULL_EN
        )
        assertEquals("Sun, Dec 27", fullEn)

        val hidden = ClockRenderer.formatDate(
            dayOfWeek = Calendar.SUNDAY,
            dayOfMonth = 27,
            monthZeroBased = Calendar.DECEMBER,
            mode = DateFormatMode.HIDDEN
        )
        assertEquals("", hidden)

        val fullMonthId = ClockRenderer.formatDate(
            dayOfWeek = Calendar.SUNDAY,
            dayOfMonth = 27,
            monthZeroBased = Calendar.DECEMBER,
            mode = DateFormatMode.FULL_MONTH_ID
        )
        assertEquals("Minggu, 27 Desember", fullMonthId)

        val dayOnlyId = ClockRenderer.formatDate(
            dayOfWeek = Calendar.SUNDAY,
            dayOfMonth = 27,
            monthZeroBased = Calendar.DECEMBER,
            mode = DateFormatMode.DAY_ONLY_ID
        )
        assertEquals("Minggu", dayOnlyId)

        val dateOnlyId = ClockRenderer.formatDate(
            dayOfWeek = Calendar.SUNDAY,
            dayOfMonth = 27,
            monthZeroBased = Calendar.DECEMBER,
            mode = DateFormatMode.DATE_ONLY_ID,
            year = 2026
        )
        assertEquals("27 Des 2026", dateOnlyId)
    }
}
