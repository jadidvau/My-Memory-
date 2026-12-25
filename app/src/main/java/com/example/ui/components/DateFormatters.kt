package com.example.ui.components

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateFormatters {
    private val fullDateFmt = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault())
    private val shortDateFmt = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
    private val stampMonthFmt = SimpleDateFormat("MMM", Locale.getDefault())
    private val stampDayFmt = SimpleDateFormat("dd", Locale.getDefault())
    private val stampYearFmt = SimpleDateFormat("yyyy", Locale.getDefault())
    private val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())

    fun fullDate(ts: Long): String = fullDateFmt.format(Date(ts))
    fun shortDate(ts: Long): String = shortDateFmt.format(Date(ts))
    fun monthShort(ts: Long): String = stampMonthFmt.format(Date(ts)).uppercase(Locale.getDefault())
    fun dayTwoDigit(ts: Long): String = stampDayFmt.format(Date(ts))
    fun yearFourDigit(ts: Long): String = stampYearFmt.format(Date(ts))
    fun time(ts: Long): String = timeFmt.format(Date(ts))

    fun isSameMonthAndDay(ts: Long, referenceMs: Long = System.currentTimeMillis()): Boolean {
        val c1 = Calendar.getInstance().apply { timeInMillis = ts }
        val c2 = Calendar.getInstance().apply { timeInMillis = referenceMs }
        return c1.get(Calendar.MONTH) == c2.get(Calendar.MONTH) &&
            c1.get(Calendar.DAY_OF_MONTH) == c2.get(Calendar.DAY_OF_MONTH)
    }

    fun yearsAgoLabel(ts: Long): String {
        val c1 = Calendar.getInstance().apply { timeInMillis = ts }
        val c2 = Calendar.getInstance()
        val yearDiff = c2.get(Calendar.YEAR) - c1.get(Calendar.YEAR)
        return when {
            yearDiff >= 1 && isSameMonthAndDay(ts) -> "$yearDiff year${if (yearDiff > 1) "s" else ""} ago today"
            yearDiff >= 1 -> "From ${shortDate(ts)}"
            else -> "Smart Throwback"
        }
    }
}
