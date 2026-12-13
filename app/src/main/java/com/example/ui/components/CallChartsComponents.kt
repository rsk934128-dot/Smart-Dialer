package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.VerifiedTeal
import com.example.ui.viewmodel.AppLanguage
import com.example.util.CallAnalyticsEngine
import com.example.util.DurationTrendPoint
import com.example.util.TrendWindowDays
import kotlin.math.roundToInt

@Composable
fun CallDurationTrendChartCard(
    trendPoints: List<DurationTrendPoint>,
    selectedWindow: TrendWindowDays,
    onSelectWindow: (TrendWindowDays) -> Unit,
    averageDailyMinutes: Float,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    val maxSeconds = remember(trendPoints) {
        (trendPoints.maxOfOrNull { it.totalDurationSeconds } ?: 0L).coerceAtLeast(60L)
    }
    var selectedIndex by remember(trendPoints) {
        val peakIdx = trendPoints.indices.maxByOrNull { trendPoints[it].totalDurationSeconds } ?: 0
        mutableIntStateOf(peakIdx)
    }
    val safeIndex = selectedIndex.coerceIn(0, (trendPoints.size - 1).coerceAtLeast(0))
    val selectedPoint = trendPoints.getOrNull(safeIndex)

    val revealProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "trend_reveal"
    )

    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    val surfaceBg = MaterialTheme.colorScheme.surface

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("chart_duration_trends"),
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
                        .background(AccentBlue.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ShowChart,
                        contentDescription = "Call Duration Trends",
                        tint = AccentBlue,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (language == AppLanguage.BENGALI) "কলের সময়কাল ট্রেন্ড" else "Call Duration Trends",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (language == AppLanguage.BENGALI)
                            "দৈনিক গড়: %.1f মি.".format(averageDailyMinutes)
                        else
                            "Daily avg: %.1f min".format(averageDailyMinutes),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TrendWindowDays.entries.forEach { window ->
                    FilterChip(
                        selected = selectedWindow == window,
                        onClick = { onSelectWindow(window) },
                        label = {
                            Text(
                                text = when (window) {
                                    TrendWindowDays.SEVEN_DAYS -> "7 Days"
                                    TrendWindowDays.FOURTEEN_DAYS -> "14 Days"
                                    TrendWindowDays.THIRTY_DAYS -> "30 Days"
                                },
                                fontSize = 11.sp,
                                fontWeight = if (selectedWindow == window) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        modifier = Modifier.testTag("chart_range_${window.name}")
                    )
                }
            }

            if (trendPoints.isEmpty() || trendPoints.all { it.totalDurationSeconds == 0L && it.callCount == 0 }) {
                EmptyChartNotice(
                    message = if (language == AppLanguage.BENGALI)
                        "এই সময়সীমায় কোনো কল রেকর্ডের সময়কাল নেই"
                    else
                        "No call duration recorded in this period yet."
                )
            } else {
                selectedPoint?.let { point ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("duration_trend_callout")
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
                                    text = "${point.fullDateLabel} • ${point.callCount} ${if (point.callCount == 1) "call" else "calls"}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "In: ${CallAnalyticsEngine.formatMinutesCompact(point.incomingDurationSeconds)} • Out: ${CallAnalyticsEngine.formatMinutesCompact(point.outgoingDurationSeconds)}",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AccentBlue.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = CallAnalyticsEngine.formatMinutesCompact(point.totalDurationSeconds),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AccentBlue,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Y-axis reference labels + Line/Area Chart Canvas
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .height(160.dp)
                            .width(34.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        val maxMins = (maxSeconds / 60f).roundToInt().coerceAtLeast(1)
                        Text("${maxMins}m", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${(maxMins / 2f).roundToInt()}m", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("0m", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }

                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(160.dp)
                            .testTag("duration_trend_canvas")
                            .pointerInput(trendPoints) {
                                detectTapGestures { offset ->
                                    if (trendPoints.size > 1 && size.width > 0) {
                                        val step = size.width.toFloat() / (trendPoints.size - 1)
                                        val tapped = (offset.x / step).roundToInt()
                                            .coerceIn(0, trendPoints.lastIndex)
                                        selectedIndex = tapped
                                    }
                                }
                            }
                    ) {
                        val padV = 14.dp.toPx()
                        val padH = 10.dp.toPx()
                        val chartW = (size.width - padH * 2).coerceAtLeast(1f)
                        val chartH = (size.height - padV * 2).coerceAtLeast(1f)

                        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                        listOf(0f, 0.5f, 1f).forEach { frac ->
                            val y = padV + chartH * frac
                            drawLine(
                                color = gridColor,
                                start = Offset(padH, y),
                                end = Offset(padH + chartW, y),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = dashEffect
                            )
                        }

                        val count = trendPoints.size
                        val coords = trendPoints.mapIndexed { idx, pt ->
                            val x = if (count == 1) padH + chartW / 2f else padH + chartW * (idx.toFloat() / (count - 1))
                            val ratio = (pt.totalDurationSeconds.toFloat() / maxSeconds.toFloat()).coerceIn(0f, 1f) * revealProgress
                            val y = padV + chartH * (1f - ratio)
                            Offset(x, y)
                        }

                        if (coords.isNotEmpty()) {
                            val linePath = Path().apply {
                                moveTo(coords.first().x, coords.first().y)
                                for (i in 0 until coords.lastIndex) {
                                    val curr = coords[i]
                                    val next = coords[i + 1]
                                    val midX = (curr.x + next.x) / 2f
                                    cubicTo(midX, curr.y, midX, next.y, next.x, next.y)
                                }
                            }

                            val fillPath = Path().apply {
                                addPath(linePath)
                                lineTo(coords.last().x, padV + chartH)
                                lineTo(coords.first().x, padV + chartH)
                                close()
                            }

                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        AccentBlue.copy(alpha = 0.34f),
                                        VerifiedTeal.copy(alpha = 0.04f)
                                    ),
                                    startY = padV,
                                    endY = padV + chartH
                                )
                            )

                            drawPath(
                                path = linePath,
                                color = AccentBlue,
                                style = Stroke(
                                    width = 3.dp.toPx(),
                                    cap = StrokeCap.Round,
                                    join = StrokeJoin.Round
                                )
                            )

                            // Selected guideline + nodes
                            val selCoord = coords[safeIndex]
                            drawLine(
                                color = VerifiedTeal.copy(alpha = 0.65f),
                                start = Offset(selCoord.x, padV),
                                end = Offset(selCoord.x, padV + chartH),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = dashEffect
                            )

                            coords.forEachIndexed { idx, pt ->
                                val isSel = idx == safeIndex
                                if (count <= 14 || isSel) {
                                    drawCircle(
                                        color = if (isSel) VerifiedTeal else AccentBlue,
                                        radius = if (isSel) 6.dp.toPx() else 3.5.dp.toPx(),
                                        center = pt
                                    )
                                    drawCircle(
                                        color = surfaceBg,
                                        radius = if (isSel) 2.5.dp.toPx() else 1.5.dp.toPx(),
                                        center = pt
                                    )
                                }
                            }
                        }
                    }
                }

                // X-axis labels
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 34.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val step = when {
                        trendPoints.size <= 7 -> 1
                        trendPoints.size <= 14 -> 3
                        else -> 6
                    }
                    trendPoints.forEachIndexed { idx, pt ->
                        if (idx % step == 0 || idx == trendPoints.lastIndex) {
                            Text(
                                text = pt.shortLabel,
                                fontSize = 10.sp,
                                fontWeight = if (idx == safeIndex) FontWeight.Bold else FontWeight.Normal,
                                color = if (idx == safeIndex) AccentBlue else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ChartLegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun EmptyChartNotice(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
            .testTag("chart_empty_state")
    ) {
        Text(
            text = message,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(20.dp)
        )
    }
}
