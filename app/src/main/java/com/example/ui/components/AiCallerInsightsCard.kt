package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SpamRiskLevel
import com.example.data.remote.AiCallerLookupState
import com.example.ui.theme.CallGreen
import com.example.ui.theme.Navy900
import com.example.ui.theme.SpamRed
import com.example.ui.theme.VerifiedTeal
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.AppLanguage

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiCallerInsightsCard(
    state: AiCallerLookupState,
    language: AppLanguage,
    darkOverlayStyle: Boolean = true,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    if (state is AiCallerLookupState.Idle || state is AiCallerLookupState.NotNeeded) {
        return
    }

    val containerColor = when (state) {
        is AiCallerLookupState.Error -> SpamRed.copy(alpha = 0.14f)
        is AiCallerLookupState.Success -> when (state.insights.riskLevel) {
            SpamRiskLevel.HIGH_RISK -> SpamRed.copy(alpha = 0.16f)
            SpamRiskLevel.SUSPICIOUS -> WarningAmber.copy(alpha = 0.16f)
            SpamRiskLevel.SAFE -> if (darkOverlayStyle) Navy900.copy(alpha = 0.9f) else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        }
        else -> if (darkOverlayStyle) Navy900.copy(alpha = 0.9f) else MaterialTheme.colorScheme.surfaceVariant
    }

    val borderColor = when (state) {
        is AiCallerLookupState.Error -> SpamRed.copy(alpha = 0.45f)
        is AiCallerLookupState.Success -> when (state.insights.riskLevel) {
            SpamRiskLevel.HIGH_RISK -> SpamRed.copy(alpha = 0.45f)
            SpamRiskLevel.SUSPICIOUS -> WarningAmber.copy(alpha = 0.45f)
            SpamRiskLevel.SAFE -> VerifiedTeal.copy(alpha = 0.4f)
        }
        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
    }

    val primaryTextColor = if (darkOverlayStyle) Color.White else MaterialTheme.colorScheme.onSurface
    val secondaryTextColor = if (darkOverlayStyle) Color(0xFFCBD5E1) else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .testTag("caller_id_ai_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (state) {
                is AiCallerLookupState.Loading -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.testTag("caller_id_ai_loading")
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = VerifiedTeal
                        )
                        Column {
                            Text(
                                text = if (language == AppLanguage.BENGALI)
                                    "এআই কলার লুকআপ চলছে..."
                                else
                                    "Identifying Unknown Caller with AI...",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = primaryTextColor
                            )
                            Text(
                                text = if (language == AppLanguage.BENGALI)
                                    "নম্বর প্যাটার্ন, অপারেটর ও ঝুঁকি বিশ্লেষণ করা হচ্ছে"
                                else
                                    "Analyzing telecom prefix, carrier & fraud signals in real time",
                                fontSize = 11.sp,
                                color = secondaryTextColor
                            )
                        }
                    }
                }

                is AiCallerLookupState.Success -> {
                    val info = state.insights
                    val riskColor = when (info.riskLevel) {
                        SpamRiskLevel.HIGH_RISK -> SpamRed
                        SpamRiskLevel.SUSPICIOUS -> WarningAmber
                        SpamRiskLevel.SAFE -> CallGreen
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("caller_id_ai_details"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = "AI Caller Insights",
                                tint = VerifiedTeal,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (language == AppLanguage.BENGALI) "AI কলার বিশ্লেষণ" else "AI CALLER INSIGHTS",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = VerifiedTeal,
                                letterSpacing = 0.6.sp
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = riskColor.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "${info.callerCategory} • ${info.confidencePercent}%",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = riskColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    if (info.carrierAndRegion.isNotBlank()) {
                        Text(
                            text = info.carrierAndRegion,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = primaryTextColor
                        )
                    }

                    if (info.detailsSummary.isNotBlank()) {
                        Text(
                            text = info.detailsSummary,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = secondaryTextColor
                        )
                    }

                    if (info.indicators.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            info.indicators.take(4).forEach { signal ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (darkOverlayStyle) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
                                ) {
                                    Text(
                                        text = signal,
                                        fontSize = 10.sp,
                                        color = primaryTextColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                is AiCallerLookupState.Error -> {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.testTag("caller_id_ai_error")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Warning,
                                contentDescription = "AI Lookup Error",
                                tint = SpamRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (language == AppLanguage.BENGALI)
                                    "AI কলার লুকআপ ব্যর্থ হয়েছে"
                                else
                                    "AI Caller Lookup Unavailable",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = SpamRed
                            )
                        }
                        Text(
                            text = state.message,
                            fontSize = 11.sp,
                            color = secondaryTextColor
                        )
                        if (onRetry != null) {
                            OutlinedButton(
                                onClick = onRetry,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("btn_retry_ai_lookup")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = "Retry AI Lookup",
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (language == AppLanguage.BENGALI) "আবার চেষ্টা করুন" else "Retry AI Lookup",
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                else -> Unit
            }
        }
    }
}
