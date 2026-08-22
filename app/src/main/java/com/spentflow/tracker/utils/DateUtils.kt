package com.spentflow.tracker.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DateUtils {
    private val dateFormatFull = SimpleDateFormat("MMM dd, yyyy", Locale.US)
    private val dateFormatShort = SimpleDateFormat("MMM dd", Locale.US)
    private val timeFormat = SimpleDateFormat("h:mm a", Locale.US)
    private val yearMonthFormat = SimpleDateFormat("yyyy-MM", Locale.US)
    private val monthNameFormat = SimpleDateFormat("MMM yyyy", Locale.US)

    fun formatDate(timestamp: Long): String {
        return dateFormatFull.format(Date(timestamp))
    }

    fun formatDateShort(timestamp: Long): String {
        return dateFormatShort.format(Date(timestamp))
    }

    fun formatTime(timestamp: Long): String {
        return timeFormat.format(Date(timestamp))
    }

    fun formatYearMonthKey(timestamp: Long): String {
        return yearMonthFormat.format(Date(timestamp))
    }

    fun formatMonthName(timestamp: Long): String {
        return monthNameFormat.format(Date(timestamp))
    }
}
