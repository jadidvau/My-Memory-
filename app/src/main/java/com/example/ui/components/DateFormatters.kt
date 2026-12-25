package com.example.ui.components

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateFormatters {
    private val fullDateFmt = SimpleDateFormat("EEEE, d MMMM yyyy", Locale.getDefault())
    private val shortDateFmt = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
    private val monthYearFmt = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    private val stampMonthFmt = SimpleDateFormat("MMM", Locale.getDefault())
    private val stampDayFmt = SimpleDateFormat("dd", Locale.getDefault())
    private val stampYearFmt = SimpleDateFormat("yyyy", Locale.getDefault())
    private val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault())

    fun fullDate(ts: Long): String = fullDateFmt.format(Date(ts))
    fun shortDate(ts: Long): String = shortDateFmt.format(Date(ts))
    fun monthYear(ts: Long): String = monthYearFmt.format(Date(ts))
    fun monthShort(ts: Long): String = stampMonthFmt.format(Date(ts)).uppercase(Locale.getDefault())
    fun dayTwoDigit(ts: Long): String = stampDayFmt.format(Date(ts))
    fun yearFourDigit(ts: Long): String = stampYearFmt.format(Date(ts))
    fun time(ts: Long): String = timeFmt.format(Date(ts))

    fun timelineGroupLabel(ts: Long): String {
        val target = Calendar.getInstance().apply { timeInMillis = ts }
        val today = Calendar.getInstance()
        val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        return when {
            isSameDay(target, today) -> "Today"
            isSameDay(target, yesterday) -> "Yesterday"
            else -> monthYear(ts)
        }
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }
}
