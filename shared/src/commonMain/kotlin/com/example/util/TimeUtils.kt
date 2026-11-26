@file:OptIn(ExperimentalTime::class)

package com.example.util

import com.example.data.model.TimeFilter
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

object TimeUtils {

    private val timeZone: TimeZone
        get() = TimeZone.currentSystemDefault()

    fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()

    fun currentMonth(nowMillis: Long = currentTimeMillis()): Int {
        return Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(timeZone).monthNumber
    }

    fun currentYear(nowMillis: Long = currentTimeMillis()): Int {
        return Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(timeZone).year
    }

    fun formatVnd(amount: Double): String {
        val rounded = amount.roundToLong()
        val isNegative = rounded < 0
        val digits = abs(rounded).toString()
        val grouped = buildString {
            for (i in digits.indices) {
                if (i > 0 && (digits.length - i) % 3 == 0) {
                    append('.')
                }
                append(digits[i])
            }
        }
        return if (isNegative) "-$grouped ₫" else "$grouped ₫"
    }

    fun formatTwoDigits(value: Int): String {
        val absVal = abs(value)
        val prefix = if (value < 0) "-" else ""
        return prefix + if (absVal < 10) "0$absVal" else absVal.toString()
    }

    fun formatOneDecimal(value: Float): String = formatOneDecimal(value.toDouble())

    fun formatOneDecimal(value: Double): String {
        val scaled = (value * 10.0).roundToLong()
        val sign = if (scaled < 0) "-" else ""
        val absScaled = abs(scaled)
        val intPart = absScaled / 10L
        val decPart = absScaled % 10L
        return "$sign$intPart.$decPart"
    }

    fun formatZeroDecimal(value: Double): String = value.roundToLong().toString()

    fun formatDate(timestamp: Long): String {
        val dt = Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(timeZone)
        return "${formatTwoDigits(dt.dayOfMonth)}/${formatTwoDigits(dt.monthNumber)}/${dt.year}"
    }

    fun formatTime(timestamp: Long): String {
        val dt = Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(timeZone)
        return "${formatTwoDigits(dt.hour)}:${formatTwoDigits(dt.minute)}"
    }

    fun formatDateTime(timestamp: Long): String = "${formatDate(timestamp)} ${formatTime(timestamp)}"

    fun formatMonthYear(timestamp: Long): String {
        val dt = Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(timeZone)
        return "${formatTwoDigits(dt.monthNumber)}/${dt.year}"
    }

    fun formatFileTimestamp(timestamp: Long = currentTimeMillis()): String {
        val dt = Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(timeZone)
        return "${dt.year}${formatTwoDigits(dt.monthNumber)}${formatTwoDigits(dt.dayOfMonth)}_" +
            "${formatTwoDigits(dt.hour)}${formatTwoDigits(dt.minute)}${formatTwoDigits(dt.second)}"
    }

    private fun startOfLocalDateMillis(date: LocalDate): Long {
        return date.atTime(0, 0, 0, 0).toInstant(timeZone).toEpochMilliseconds()
    }

    private fun endOfLocalDateMillis(date: LocalDate): Long {
        return date.atTime(23, 59, 59, 999_000_000).toInstant(timeZone).toEpochMilliseconds()
    }

    fun getDayRange(timestamp: Long = currentTimeMillis()): Pair<Long, Long> {
        val date = Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(timeZone).date
        return Pair(startOfLocalDateMillis(date), endOfLocalDateMillis(date))
    }

    fun getWeekRange(timestamp: Long = currentTimeMillis()): Pair<Long, Long> {
        val date = Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(timeZone).date
        val offsetFromMonday = when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> 0
            DayOfWeek.TUESDAY -> 1
            DayOfWeek.WEDNESDAY -> 2
            DayOfWeek.THURSDAY -> 3
            DayOfWeek.FRIDAY -> 4
            DayOfWeek.SATURDAY -> 5
            DayOfWeek.SUNDAY -> 6
        }
        val monday = date.minus(DatePeriod(days = offsetFromMonday))
        val sunday = monday.plus(DatePeriod(days = 6))
        return Pair(startOfLocalDateMillis(monday), endOfLocalDateMillis(sunday))
    }

    fun getMonthRange(month: Int, year: Int): Pair<Long, Long> {
        val firstDay = LocalDate(year, month, 1)
        val nextMonthFirst = firstDay.plus(DatePeriod(months = 1))
        val lastDay = nextMonthFirst.minus(DatePeriod(days = 1))
        return Pair(startOfLocalDateMillis(firstDay), endOfLocalDateMillis(lastDay))
    }

    fun getYearRange(year: Int): Pair<Long, Long> {
        val firstDay = LocalDate(year, 1, 1)
        val lastDay = LocalDate(year, 12, 31)
        return Pair(startOfLocalDateMillis(firstDay), endOfLocalDateMillis(lastDay))
    }

    fun isToday(timestamp: Long): Boolean {
        val (start, end) = getDayRange()
        return timestamp in start..end
    }

    fun isYesterday(timestamp: Long): Boolean {
        val today = Instant.fromEpochMilliseconds(currentTimeMillis()).toLocalDateTime(timeZone).date
        val yesterday = today.minus(DatePeriod(days = 1))
        val start = startOfLocalDateMillis(yesterday)
        val end = endOfLocalDateMillis(yesterday)
        return timestamp in start..end
    }

    fun yesterdayTimestamp(): Long {
        val nowDt = Instant.fromEpochMilliseconds(currentTimeMillis()).toLocalDateTime(timeZone)
        val yesterday = nowDt.date.minus(DatePeriod(days = 1))
        return LocalDateTime(yesterday, LocalTime(nowDt.hour, nowDt.minute, nowDt.second))
            .toInstant(timeZone)
            .toEpochMilliseconds()
    }

    fun formatFriendlyDate(timestamp: Long): String {
        val time = formatTime(timestamp)
        return when {
            isToday(timestamp) -> "Hôm nay, $time"
            isYesterday(timestamp) -> "Hôm qua, $time"
            else -> "${formatDate(timestamp)} $time"
        }
    }

    fun formatDateWithDayName(timestamp: Long): String {
        val dt = Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(timeZone)
        val dateStr = formatDate(timestamp)
        val dayName = when (dt.dayOfWeek) {
            DayOfWeek.MONDAY -> "Thứ Hai"
            DayOfWeek.TUESDAY -> "Thứ Ba"
            DayOfWeek.WEDNESDAY -> "Thứ Tư"
            DayOfWeek.THURSDAY -> "Thứ Năm"
            DayOfWeek.FRIDAY -> "Thứ Sáu"
            DayOfWeek.SATURDAY -> "Thứ Bảy"
            DayOfWeek.SUNDAY -> "Chủ Nhật"
        }
        return when {
            isToday(timestamp) -> "Hôm nay ($dayName, $dateStr)"
            isYesterday(timestamp) -> "Hôm qua ($dayName, $dateStr)"
            else -> "$dayName, $dateStr"
        }
    }

    fun getStartOfDay(timestamp: Long): Long {
        val date = Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(timeZone).date
        return startOfLocalDateMillis(date)
    }

    fun getEndOfDay(timestamp: Long): Long {
        val date = Instant.fromEpochMilliseconds(timestamp).toLocalDateTime(timeZone).date
        return endOfLocalDateMillis(date)
    }

    fun normalizeRange(startTimestamp: Long, endTimestamp: Long): Pair<Long, Long> {
        val start = getStartOfDay(minOf(startTimestamp, endTimestamp))
        val end = getEndOfDay(maxOf(startTimestamp, endTimestamp))
        return Pair(start, end)
    }

    fun getLastMonthRange(): Pair<Long, Long> {
        val today = Instant.fromEpochMilliseconds(currentTimeMillis()).toLocalDateTime(timeZone).date
        val lastMonthDate = LocalDate(today.year, today.monthNumber, 1).minus(DatePeriod(months = 1))
        return getMonthRange(lastMonthDate.monthNumber, lastMonthDate.year)
    }

    fun getLast30DaysRange(): Pair<Long, Long> {
        val today = Instant.fromEpochMilliseconds(currentTimeMillis()).toLocalDateTime(timeZone).date
        val startDate = today.minus(DatePeriod(days = 29))
        return Pair(startOfLocalDateMillis(startDate), endOfLocalDateMillis(today))
    }

    fun dateTimeMillis(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long {
        val date = LocalDate(year, month, day)
        return date.atTime(hour, minute, 0, 0).toInstant(timeZone).toEpochMilliseconds()
    }

    fun daysInMonth(month: Int, year: Int): Int {
        val firstDay = LocalDate(year, month, 1)
        val lastDay = firstDay.plus(DatePeriod(months = 1)).minus(DatePeriod(days = 1))
        return lastDay.dayOfMonth
    }

    fun utcPickerMillisToLocalMillis(utcMillis: Long, referenceMillis: Long = currentTimeMillis()): Long {
        val utcDate = Instant.fromEpochMilliseconds(utcMillis).toLocalDateTime(TimeZone.UTC).date
        val refTime = Instant.fromEpochMilliseconds(referenceMillis).toLocalDateTime(timeZone).time
        return LocalDateTime(utcDate, refTime).toInstant(timeZone).toEpochMilliseconds()
    }

    fun getRangeForFilter(filter: TimeFilter, month: Int, year: Int): Pair<Long, Long> {
        return when (filter) {
            TimeFilter.TODAY -> getDayRange()
            TimeFilter.WEEK -> getWeekRange()
            TimeFilter.MONTH -> getMonthRange(month, year)
            TimeFilter.YEAR -> getYearRange(year)
            TimeFilter.ALL -> Pair(0L, Long.MAX_VALUE)
        }
    }
}
