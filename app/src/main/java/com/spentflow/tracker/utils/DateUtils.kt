package com.spentflow.tracker.utils

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Thread-safe date and time formatting helpers for epoch-millisecond timestamps.
 *
 * Uses immutable [DateTimeFormatter] instances (thread-safe unlike legacy `SimpleDateFormat`)
 * configured with [Locale.US] patterns and interpreted in the device's current [ZoneId.systemDefault].
 */
object DateUtils {
    private val dateFormatFull: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM dd, yyyy", Locale.US)
    private val dateFormatShort: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM dd", Locale.US)
    private val timeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
    private val yearMonthFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM", Locale.US)
    private val monthNameFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.US)

    /**
     * Formats [timestamp] in [ZoneId.systemDefault] using the supplied immutable [formatter].
     *
     * @param timestamp Unix timestamp in milliseconds since the UTC epoch.
     * @param formatter Pre-built [DateTimeFormatter] pattern to apply.
     * @return Formatted date/time string.
     */
    private fun format(timestamp: Long, formatter: DateTimeFormatter): String {
        return Instant.ofEpochMilli(timestamp)
            .atZone(ZoneId.systemDefault())
            .format(formatter)
    }

    /**
     * Formats [timestamp] as a full date string (`"MMM dd, yyyy"`, e.g. `"Nov 20, 2026"`).
     *
     * @param timestamp Unix timestamp in milliseconds.
     * @return Formatted full date string.
     */
    fun formatDate(timestamp: Long): String = format(timestamp, dateFormatFull)

    /**
     * Formats [timestamp] as a compact month-and-day string (`"MMM dd"`, e.g. `"Nov 20"`).
     *
     * @param timestamp Unix timestamp in milliseconds.
     * @return Formatted short date string.
     */
    fun formatDateShort(timestamp: Long): String = format(timestamp, dateFormatShort)

    /**
     * Formats [timestamp] as a 12-hour clock time string (`"h:mm a"`, e.g. `"2:35 PM"`).
     *
     * @param timestamp Unix timestamp in milliseconds.
     * @return Formatted time string.
     */
    fun formatTime(timestamp: Long): String = format(timestamp, timeFormat)

    /**
     * Formats [timestamp] as a lexicographically sortable year-month key (`"yyyy-MM"`, e.g. `"2026-11"`).
     *
     * @param timestamp Unix timestamp in milliseconds.
     * @return Year-month grouping key.
     */
    fun formatYearMonthKey(timestamp: Long): String = format(timestamp, yearMonthFormat)

    /**
     * Formats [timestamp] as a human-readable month and year label (`"MMM yyyy"`, e.g. `"Nov 2026"`).
     *
     * @param timestamp Unix timestamp in milliseconds.
     * @return Formatted month-year label.
     */
    fun formatMonthName(timestamp: Long): String = format(timestamp, monthNameFormat)
}
