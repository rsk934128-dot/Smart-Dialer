package com.example.util

import com.example.data.model.CallLogEntity
import com.example.data.model.CallType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class TrendWindowDays(val days: Int, val label: String) {
    SEVEN_DAYS(7, "7D"),
    FOURTEEN_DAYS(14, "14D"),
    THIRTY_DAYS(30, "30D")
}

data class DurationTrendPoint(
    val dayStartMillis: Long,
    val shortLabel: String,
    val fullDateLabel: String,
    val totalDurationSeconds: Long,
    val incomingDurationSeconds: Long,
    val outgoingDurationSeconds: Long,
    val callCount: Int
) {
    val totalMinutes: Float
        get() = totalDurationSeconds / 60f

    val avgSecondsPerCall: Long
        get() = if (callCount > 0) totalDurationSeconds / callCount else 0L
}

data class WeekdayFrequencyStat(
    val calendarDayOfWeek: Int,
    val shortLabel: String,
    val fullLabel: String,
    val incomingCount: Int,
    val outgoingCount: Int,
    val missedCount: Int,
    val blockedCount: Int,
    val totalDurationSeconds: Long
) {
    val totalCalls: Int
        get() = incomingCount + outgoingCount + missedCount + blockedCount
}

data class CallAnalyticsSummary(
    val trendPoints: List<DurationTrendPoint>,
    val weekdayStats: List<WeekdayFrequencyStat>,
    val peakTrendDay: DurationTrendPoint?,
    val busiestWeekday: WeekdayFrequencyStat?,
    val averageDailyMinutes: Float,
    val totalWindowCalls: Int
)

object CallAnalyticsEngine {

    private val orderedDaysOfWeek = listOf(
        Triple(Calendar.MONDAY, "Mon", "Monday"),
        Triple(Calendar.TUESDAY, "Tue", "Tuesday"),
        Triple(Calendar.WEDNESDAY, "Wed", "Wednesday"),
        Triple(Calendar.THURSDAY, "Thu", "Thursday"),
        Triple(Calendar.FRIDAY, "Fri", "Friday"),
        Triple(Calendar.SATURDAY, "Sat", "Saturday"),
        Triple(Calendar.SUNDAY, "Sun", "Sunday")
    )

    fun computeDurationTrends(
        logs: List<CallLogEntity>,
        windowDays: TrendWindowDays = TrendWindowDays.SEVEN_DAYS,
        nowMillis: Long = System.currentTimeMillis()
    ): List<DurationTrendPoint> {
        val shortDateFmt = SimpleDateFormat("EEE", Locale.ENGLISH)
        val fullDateFmt = SimpleDateFormat("MMM d", Locale.ENGLISH)

        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -(windowDays.days - 1))
        }

        val dayBuckets = mutableListOf<Pair<Long, Long>>()
        for (i in 0 until windowDays.days) {
            val start = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val end = cal.timeInMillis
            dayBuckets.add(start to end)
        }

        return dayBuckets.map { (start, end) ->
            val dayLogs = logs.filter { it.timestamp in start until end }
            val totalDuration = dayLogs.sumOf { it.durationSeconds.coerceAtLeast(0L) }
            val incomingDuration = dayLogs
                .filter { it.type == CallType.INCOMING }
                .sumOf { it.durationSeconds.coerceAtLeast(0L) }
            val outgoingDuration = dayLogs
                .filter { it.type == CallType.OUTGOING }
                .sumOf { it.durationSeconds.coerceAtLeast(0L) }

            val dateObj = Date(start)
            val shortLabel = if (windowDays == TrendWindowDays.SEVEN_DAYS) {
                shortDateFmt.format(dateObj)
            } else {
                fullDateFmt.format(dateObj)
            }

            DurationTrendPoint(
                dayStartMillis = start,
                shortLabel = shortLabel,
                fullDateLabel = fullDateFmt.format(dateObj),
                totalDurationSeconds = totalDuration,
                incomingDurationSeconds = incomingDuration,
                outgoingDurationSeconds = outgoingDuration,
                callCount = dayLogs.size
            )
        }
    }

    fun computeWeekdayFrequency(
        logs: List<CallLogEntity>
    ): List<WeekdayFrequencyStat> {
        val groupedByWeekday = logs.groupBy { log ->
            Calendar.getInstance().apply { timeInMillis = log.timestamp }.get(Calendar.DAY_OF_WEEK)
        }

        return orderedDaysOfWeek.map { (calDay, shortLabel, fullLabel) ->
            val dayLogs = groupedByWeekday[calDay].orEmpty()
            var incoming = 0
            var outgoing = 0
            var missed = 0
            var blocked = 0
            var duration = 0L

            dayLogs.forEach { log ->
                duration += log.durationSeconds.coerceAtLeast(0L)
                when {
                    log.type == CallType.BLOCKED || log.type == CallType.REJECTED || log.isSpam -> blocked++
                    log.type == CallType.MISSED -> missed++
                    log.type == CallType.INCOMING -> incoming++
                    log.type == CallType.OUTGOING -> outgoing++
                }
            }

            WeekdayFrequencyStat(
                calendarDayOfWeek = calDay,
                shortLabel = shortLabel,
                fullLabel = fullLabel,
                incomingCount = incoming,
                outgoingCount = outgoing,
                missedCount = missed,
                blockedCount = blocked,
                totalDurationSeconds = duration
            )
        }
    }

    fun buildSummary(
        logs: List<CallLogEntity>,
        windowDays: TrendWindowDays = TrendWindowDays.SEVEN_DAYS,
        nowMillis: Long = System.currentTimeMillis()
    ): CallAnalyticsSummary {
        val trends = computeDurationTrends(logs, windowDays, nowMillis)
        val weekdays = computeWeekdayFrequency(logs)
        val peakTrend = trends.maxByOrNull { it.totalDurationSeconds }
            ?.takeIf { it.totalDurationSeconds > 0L || it.callCount > 0 }
        val busiestDay = weekdays.maxByOrNull { it.totalCalls }
            ?.takeIf { it.totalCalls > 0 }
        val totalTrendMins = trends.sumOf { it.totalDurationSeconds } / 60f
        val avgDailyMins = if (trends.isNotEmpty()) totalTrendMins / trends.size else 0f

        return CallAnalyticsSummary(
            trendPoints = trends,
            weekdayStats = weekdays,
            peakTrendDay = peakTrend,
            busiestWeekday = busiestDay,
            averageDailyMinutes = avgDailyMins,
            totalWindowCalls = trends.sumOf { it.callCount }
        )
    }

    fun formatMinutesCompact(seconds: Long): String {
        val safeSeconds = seconds.coerceAtLeast(0L)
        val mins = safeSeconds / 60L
        val remSec = safeSeconds % 60L
        return when {
            mins >= 60L -> "${mins / 60L}h ${mins % 60L}m"
            mins > 0L -> "${mins}m ${remSec}s"
            else -> "${remSec}s"
        }
    }
}
