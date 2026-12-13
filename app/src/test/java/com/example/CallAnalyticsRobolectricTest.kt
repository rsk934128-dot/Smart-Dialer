package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.CallLogEntity
import com.example.data.model.CallType
import com.example.ui.components.CallDurationTrendChartCard
import com.example.ui.components.WeeklyFrequencyBarChartCard
import com.example.ui.screens.AnalyticsScreenContent
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppLanguage
import com.example.util.CallAnalyticsEngine
import com.example.util.TrendWindowDays
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class CallAnalyticsRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun buildFixedMondayAnchorMillis(): Long {
        return Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 23, 14, 0, 0) // Monday, Nov 23, 2026
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun sampleLogsAcrossWeek(anchorMillis: Long): List<CallLogEntity> {
        fun daysBefore(days: Int, hour: Int = 11): Long {
            return Calendar.getInstance().apply {
                timeInMillis = anchorMillis
                add(Calendar.DAY_OF_YEAR, -days)
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, 15)
            }.timeInMillis
        }

        return listOf(
            // Monday (anchor day) - 1 incoming (300s) + 1 outgoing (120s)
            CallLogEntity(id = 1, number = "01711111111", type = CallType.INCOMING, timestamp = daysBefore(0, 10), durationSeconds = 300),
            CallLogEntity(id = 2, number = "01722222222", type = CallType.OUTGOING, timestamp = daysBefore(0, 12), durationSeconds = 120),
            // Thursday (-4 days from Monday -> Nov 19, 2026) - 2 missed + 1 incoming (600s)
            CallLogEntity(id = 3, number = "01811111111", type = CallType.INCOMING, timestamp = daysBefore(4, 9), durationSeconds = 600),
            CallLogEntity(id = 4, number = "01822222222", type = CallType.MISSED, timestamp = daysBefore(4, 13), durationSeconds = 0),
            CallLogEntity(id = 5, number = "01833333333", type = CallType.MISSED, timestamp = daysBefore(4, 16), durationSeconds = 0),
            // Friday (-3 days -> Nov 20, 2026) - 1 blocked
            CallLogEntity(id = 6, number = "09612884422", type = CallType.BLOCKED, timestamp = daysBefore(3, 15), durationSeconds = 0, isSpam = true)
        )
    }

    @Test
    fun analyticsEngineAggregatesDurationTrendsAndWeeklyFrequenciesAccurately() {
        val anchor = buildFixedMondayAnchorMillis()
        val logs = sampleLogsAcrossWeek(anchor)

        val summary7d = CallAnalyticsEngine.buildSummary(
            logs = logs,
            windowDays = TrendWindowDays.SEVEN_DAYS,
            nowMillis = anchor
        )

        assertEquals(7, summary7d.trendPoints.size)
        assertEquals(6, summary7d.totalWindowCalls)
        assertNotNull(summary7d.peakTrendDay)
        assertEquals(600L, summary7d.peakTrendDay!!.totalDurationSeconds)
        assertEquals(1, summary7d.trendPoints.last().incomingDurationSeconds.let { if (it == 300L) 1 else 0 })
        assertEquals(120L, summary7d.trendPoints.last().outgoingDurationSeconds)

        // Monday..Sunday ordering
        assertEquals(listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"), summary7d.weekdayStats.map { it.shortLabel })
        assertEquals("Thursday", summary7d.busiestWeekday?.fullLabel)
        assertEquals(3, summary7d.busiestWeekday?.totalCalls)

        val mon = summary7d.weekdayStats.first { it.shortLabel == "Mon" }
        assertEquals(1, mon.incomingCount)
        assertEquals(1, mon.outgoingCount)
        assertEquals(420L, mon.totalDurationSeconds)

        val fri = summary7d.weekdayStats.first { it.shortLabel == "Fri" }
        assertEquals(1, fri.blockedCount)

        // Verify 14D and 30D bucket counts + duration formatter
        assertEquals(14, CallAnalyticsEngine.computeDurationTrends(logs, TrendWindowDays.FOURTEEN_DAYS, anchor).size)
        assertEquals(30, CallAnalyticsEngine.computeDurationTrends(logs, TrendWindowDays.THIRTY_DAYS, anchor).size)
        assertEquals("1h 5m", CallAnalyticsEngine.formatMinutesCompact(3900L))
        assertEquals("5m 10s", CallAnalyticsEngine.formatMinutesCompact(310L))
        assertEquals("45s", CallAnalyticsEngine.formatMinutesCompact(45L))
    }

    @Test
    fun durationTrendChartSwitchesTimeRangesAndShowsPeakCallout() {
        val anchor = buildFixedMondayAnchorMillis()
        val logs = sampleLogsAcrossWeek(anchor)

        composeTestRule.setContent {
            MyApplicationTheme {
                var selectedWindow by remember { mutableStateOf(TrendWindowDays.SEVEN_DAYS) }
                val summary = remember(selectedWindow) {
                    CallAnalyticsEngine.buildSummary(logs, selectedWindow, anchor)
                }
                CallDurationTrendChartCard(
                    trendPoints = summary.trendPoints,
                    selectedWindow = selectedWindow,
                    onSelectWindow = { selectedWindow = it },
                    averageDailyMinutes = summary.averageDailyMinutes,
                    language = AppLanguage.ENGLISH
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chart_duration_trends").assertIsDisplayed()
        composeTestRule.onNodeWithTag("duration_trend_callout").assertIsDisplayed()
        composeTestRule.onNodeWithText("10m 0s").assertIsDisplayed()

        composeTestRule.onNodeWithTag("chart_range_FOURTEEN_DAYS").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("duration_trend_callout").assertIsDisplayed()

        composeTestRule.onNodeWithTag("chart_range_THIRTY_DAYS").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("duration_trend_callout").assertIsDisplayed()
    }

    @Test
    fun durationTrendChartShowsEmptyStateNoticeWhenNoCallsExist() {
        val anchor = buildFixedMondayAnchorMillis()
        val emptyTrends = CallAnalyticsEngine.computeDurationTrends(emptyList(), TrendWindowDays.SEVEN_DAYS, anchor)

        composeTestRule.setContent {
            MyApplicationTheme {
                CallDurationTrendChartCard(
                    trendPoints = emptyTrends,
                    selectedWindow = TrendWindowDays.SEVEN_DAYS,
                    onSelectWindow = {},
                    averageDailyMinutes = 0f,
                    language = AppLanguage.ENGLISH
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chart_empty_state").assertIsDisplayed()
    }

    @Test
    fun weeklyFrequencyChartSelectsWeekdaysAndUpdatesDetailCallout() {
        val anchor = buildFixedMondayAnchorMillis()
        val summary = CallAnalyticsEngine.buildSummary(
            logs = sampleLogsAcrossWeek(anchor),
            windowDays = TrendWindowDays.SEVEN_DAYS,
            nowMillis = anchor
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                WeeklyFrequencyBarChartCard(
                    weekdayStats = summary.weekdayStats,
                    busiestWeekday = summary.busiestWeekday,
                    language = AppLanguage.ENGLISH
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("chart_weekly_frequency").assertIsDisplayed()
        composeTestRule.onNodeWithTag("weekday_detail_callout").assertIsDisplayed()
        composeTestRule.onNodeWithText("Thursday • 3 calls").assertIsDisplayed()

        composeTestRule.onNodeWithTag("weekday_chip_Mon").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Monday • 2 calls").assertIsDisplayed()

        composeTestRule.onNodeWithTag("weekday_chip_Fri").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Friday • 1 call").assertIsDisplayed()
    }

    @Test
    fun analyticsScreenDisplaysBothChartsAndSimFilterChips() {
        val anchor = buildFixedMondayAnchorMillis()
        val multiSimLogs = sampleLogsAcrossWeek(anchor) + CallLogEntity(
            id = 99,
            number = "+880 1755-889900",
            cachedName = "SIM 2 Business Line",
            type = CallType.OUTGOING,
            timestamp = anchor - 3_600_000L,
            durationSeconds = 180L,
            simSlot = 2
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                AnalyticsScreenContent(
                    callLogs = multiSimLogs,
                    blockedRulesCount = 3,
                    language = AppLanguage.ENGLISH,
                    nowMillis = anchor
                )
            }
        }

        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("analytics_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("analytics_sim_filter_all").assertIsDisplayed()
        composeTestRule.onNodeWithTag("analytics_sim_filter_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("analytics_sim_filter_2").assertIsDisplayed()

        // Scroll to both interactive charts
        composeTestRule.onNodeWithTag("analytics_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("chart_duration_trends"))
        composeTestRule.onNodeWithTag("chart_duration_trends").assertIsDisplayed()

        composeTestRule.onNodeWithTag("analytics_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("chart_weekly_frequency"))
        composeTestRule.onNodeWithTag("chart_weekly_frequency").assertIsDisplayed()

        // Filter to SIM 2 and verify KPI + chart re-aggregation updates cleanly
        composeTestRule.onNodeWithTag("analytics_screen").performScrollToIndex(0)
        composeTestRule.onNodeWithTag("analytics_sim_filter_2").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("analytics_screen")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("chart_duration_trends"))
        composeTestRule.onNodeWithText("3m 0s").assertIsDisplayed()
    }
}
