package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.CallGreen
import com.example.ui.theme.SpamRed
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.AppLanguage
import com.example.util.CallAnalyticsEngine
import com.example.util.WeekdayFrequencyStat
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeeklyFrequencyBarChartCard(
    weekdayStats: List<WeekdayFrequencyStat>,
    busiestWeekday: WeekdayFrequencyStat?,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val maxCalls = remember(weekdayStats) {
        (weekdayStats.maxOfOrNull { it.totalCalls } ?: 0).coerceAtLeast(1)
    }
    var selectedDayIndex by remember(weekdayStats) {
        val bestIdx = weekdayStats.indices.maxByOrNull { weekdayStats[it].totalCalls } ?: 0
        mutableIntStateOf(bestIdx)
    }
    val safeDayIndex = selectedDayIndex.coerceIn(0, (weekdayStats.size - 1).coerceAtLeast(0))
    val selectedDay = weekdayStats.getOrNull(safeDayIndex)

    val barProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "bar_reveal"
    )

    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val selectedBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("chart_weekly_frequency"),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(CallGreen.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.BarChart,
                        contentDescription = "Weekly Call Frequency",
                        tint = CallGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (language == AppLanguage.BENGALI)
                            "সাপ্তাহিক কল ফ্রিকোয়েন্সি (সোম-রবি)"
                        else
                            "Call Frequency by Day of Week",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (busiestWeekday != null) {
                            if (language == AppLanguage.BENGALI)
                                "সর্বোচ্চ ব্যস্ত দিন: ${busiestWeekday.fullLabel} (${busiestWeekday.totalCalls}টি)"
                            else
                                "Busiest day: ${busiestWeekday.fullLabel} (${busiestWeekday.totalCalls} calls)"
                        } else {
                            if (language == AppLanguage.BENGALI) "কোন কল ডাটা নেই" else "No calls recorded yet"
                        },
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (weekdayStats.all { it.totalCalls == 0 }) {
                EmptyChartNotice(
                    message = if (language == AppLanguage.BENGALI)
                        "সাপ্তাহিক কল ফ্রিকোয়েন্সি দেখতে কল হিস্টরি যোগ বা সিঙ্ক করুন"
                    else
                        "Log or sync calls to view weekly day-by-day call distribution."
                )
            } else {
                selectedDay?.let { day ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("weekday_detail_callout")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "${day.fullLabel} • ${day.totalCalls} ${if (day.totalCalls == 1) "call" else "calls"}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "In ${day.incomingCount} • Out ${day.outgoingCount} • Missed ${day.missedCount} • Blocked ${day.blockedCount}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = CallAnalyticsEngine.formatMinutesCompact(day.totalDurationSeconds),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CallGreen
                            )
                        }
                    }
                }

                // Grouped Stacked Column Canvas
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .height(160.dp)
                            .width(26.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("$maxCalls", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${(maxCalls / 2f).roundToInt()}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("0", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(160.dp)
                            .testTag("weekly_frequency_canvas")
                            .pointerInput(weekdayStats) {
                                detectTapGestures { offset ->
                                    if (weekdayStats.isNotEmpty() && size.width > 0) {
                                        val colW = size.width.toFloat() / weekdayStats.size
                                        val idx = (offset.x / colW).toInt()
                                            .coerceIn(0, weekdayStats.lastIndex)
                                        selectedDayIndex = idx
                                    }
                                }
                            }
                    ) {
                        val padV = 12.dp.toPx()
                        val chartH = (size.height - padV * 2).coerceAtLeast(1f)
                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)

                        listOf(0f, 0.5f, 1f).forEach { frac ->
                            val y = padV + chartH * frac
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = dashEffect
                            )
                        }

                        val slotW = size.width / weekdayStats.size.coerceAtLeast(1)
                        val barW = (slotW * 0.48f).coerceAtMost(28.dp.toPx())

                        weekdayStats.forEachIndexed { idx, stat ->
                            val centerX = slotW * idx + slotW / 2f
                            if (idx == safeDayIndex) {
                                drawRoundRect(
                                    color = selectedBg,
                                    topLeft = Offset(slotW * idx + 4.dp.toPx(), 4.dp.toPx()),
                                    size = Size((slotW - 8.dp.toPx()).coerceAtLeast(1f), size.height - 8.dp.toPx()),
                                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                                )
                            }

                            val segments = listOf(
                                stat.incomingCount to CallGreen,
                                stat.outgoingCount to AccentBlue,
                                stat.missedCount to WarningAmber,
                                stat.blockedCount to SpamRed
                            ).filter { it.first > 0 }

                            var currentBottom = padV + chartH
                            segments.forEach { (segCount, segColor) ->
                                val segH = (segCount.toFloat() / maxCalls.toFloat()) * chartH * barProgress
                                val topY = currentBottom - segH
                                drawRoundRect(
                                    color = segColor,
                                    topLeft = Offset(centerX - barW / 2f, topY),
                                    size = Size(barW, segH.coerceAtLeast(2.dp.toPx())),
                                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                                )
                                currentBottom = topY - 1.dp.toPx()
                            }
                        }
                    }
                }

                // Tappable Weekday Selector Row (>= 48dp touch targets)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 26.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    weekdayStats.forEachIndexed { idx, stat ->
                        val isSelected = idx == safeDayIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selectedDayIndex = idx }
                                .testTag("weekday_chip_${stat.shortLabel}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = stat.shortLabel,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "${stat.totalCalls}",
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ChartLegendDot(color = CallGreen, label = "Incoming")
                    ChartLegendDot(color = AccentBlue, label = "Outgoing")
                    ChartLegendDot(color = WarningAmber, label = "Missed")
                    ChartLegendDot(color = SpamRed, label = "Blocked")
                }
            }
        }
    }
}
