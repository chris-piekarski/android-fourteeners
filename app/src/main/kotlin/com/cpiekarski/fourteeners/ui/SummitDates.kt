package com.cpiekarski.fourteeners.ui

import com.cpiekarski.fourteeners.utils.RegisterDate
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

internal object SummitDates {
    fun day(iso: String?): String {
        if (iso.isNullOrBlank()) return ""
        val date = RegisterDate(iso)
        val calendar = Calendar.getInstance(Locale.US)
        calendar.set(Calendar.YEAR, date.getIntField(Calendar.YEAR))
        calendar.set(Calendar.MONTH, date.getIntField(Calendar.MONTH))
        calendar.set(Calendar.DAY_OF_MONTH, date.getIntField(Calendar.DAY_OF_MONTH))
        val month = calendar.getDisplayName(Calendar.MONTH, Calendar.SHORT, Locale.US)
        val day = date.getIntField(Calendar.DAY_OF_MONTH)
        val year = date.getIntField(Calendar.YEAR)
        return "$month $day, $year"
    }

    fun clock(iso: String?): String {
        if (iso.isNullOrBlank()) return ""
        val date = RegisterDate(iso)
        val hour = date.getIntField(Calendar.HOUR)
        val minute = date.getIntField(Calendar.MINUTE)
        val suffix = if (date.getIntField(Calendar.AM_PM) == Calendar.AM) "AM" else "PM"
        val shownHour = if (hour == 0) 12 else hour
        return String.format(Locale.US, "%d:%02d %s", shownHour, minute, suffix)
    }

    fun feet(value: Int): String = NumberFormat.getIntegerInstance(Locale.US).format(value)
}
