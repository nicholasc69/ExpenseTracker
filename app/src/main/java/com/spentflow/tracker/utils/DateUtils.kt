package com.spentflow.tracker.utils

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateUtils {
    private val dateFormatFull: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US)
    private val dateFormatShort: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM dd", Locale.US)
    private val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private val yearMonthFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM", Locale.US)
    private val monthNameFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.US)

    private fun format(timestamp: Long, formatter: DateTimeFormatter): String {
        return Instant.ofEpochMilli(timestamp)
            .atZone(ZoneId.systemDefault())
            .format(formatter)
    }

    fun formatDate(timestamp: Long): String = format(timestamp, dateFormatFull)

    fun formatDateShort(timestamp: Long): String = format(timestamp, dateFormatShort)

    fun formatTime(timestamp: Long): String = format(timestamp, timeFormat)

    fun formatYearMonthKey(timestamp: Long): String = format(timestamp, yearMonthFormat)

    fun formatMonthName(timestamp: Long): String = format(timestamp, monthNameFormat)
}
