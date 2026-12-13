package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CallLogEntity
import com.example.data.model.CallType
import com.example.data.model.ContactEntity
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AvatarColors
import com.example.ui.theme.CallGreen
import com.example.ui.theme.SpamRed
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.AppLanguage
import com.example.util.T9SearchEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun T9SearchResultsList(
    inputQuery: String,
    contactMatches: List<T9SearchEngine.T9MatchResult>,
    callLogMatches: List<T9SearchEngine.T9CallLogMatchResult>,
    language: AppLanguage,
    onSelectNumber: (String) -> Unit,
    onCallContact: (ContactEntity) -> Unit,
    onCallLogEntry: (CallLogEntity) -> Unit,
    onAddContactClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .testTag("t9_results_list"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        contentPadding = PaddingValues(bottom = 8.dp)
    ) {
        if (contactMatches.isNotEmpty()) {
            item(key = "header_contacts") {
                T9SectionHeader(
                    icon = Icons.Default.Contacts,
                    title = if (language == AppLanguage.BENGALI) {
                        "পরিচিতি (${contactMatches.size})"
                    } else {
                        "Contacts (${contactMatches.size})"
                    },
                    modifier = Modifier.testTag("t9_contacts_section_header")
                )
            }
            items(
                items = contactMatches.take(6),
                key = { match -> "contact_${match.contact.id}" }
            ) { match ->
                T9ContactMatchCard(
                    match = match,
                    onSelect = { onSelectNumber(match.contact.phoneNumber) },
                    onCallClick = { onCallContact(match.contact) }
                )
            }
        }

        if (callLogMatches.isNotEmpty()) {
            item(key = "header_call_logs") {
                T9SectionHeader(
                    icon = Icons.Default.History,
                    title = if (language == AppLanguage.BENGALI) {
                        "সাম্প্রতিক কল লগ (${callLogMatches.size})"
                    } else {
                        "Recent Calls (${callLogMatches.size})"
                    },
                    modifier = Modifier
                        .padding(top = if (contactMatches.isNotEmpty()) 4.dp else 0.dp)
                        .testTag("t9_call_logs_section_header")
                )
            }
            items(
                items = callLogMatches.take(8),
                key = { match -> "log_${match.callLog.id}" }
            ) { match ->
                T9CallLogMatchCard(
                    match = match,
                    onSelect = { onSelectNumber(match.callLog.number) },
                    onCallClick = { onCallLogEntry(match.callLog) }
                )
            }
        }

        if (contactMatches.isEmpty() && callLogMatches.isEmpty()) {
            item(key = "empty_matches") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp)
                        .testTag("t9_no_matches_empty_state"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SearchOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = if (language == AppLanguage.BENGALI) {
                            "কোন পরিচিতি বা কল লগ মেলেনি"
                        } else {
                            "No matching contacts or call logs"
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (inputQuery.isNotBlank()) {
                        OutlinedButton(
                            onClick = onAddContactClick,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("t9_empty_add_contact")
                        ) {
                            Icon(
                                imageVector = Icons.Default.PersonAdd,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (language == AppLanguage.BENGALI) {
                                    "নতুন পরিচিতি সেভ করুন"
                                } else {
                                    "Save as new contact"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun T9SectionHeader(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun T9ContactMatchCard(
    match: T9SearchEngine.T9MatchResult,
    onSelect: () -> Unit,
    onCallClick: () -> Unit
) {
    val contact = match.contact
    val avatarBg = AvatarColors[abs(contact.avatarColorIndex) % AvatarColors.size]
    val primaryColor = MaterialTheme.colorScheme.primary

    val highlightedName = remember(contact.name, match.matchedNameIndices, primaryColor) {
        buildHighlightedText(
            text = contact.name,
            highlightedIndices = match.matchedNameIndices,
            highlightColor = primaryColor,
            highlightBackground = primaryColor.copy(alpha = 0.14f),
            bold = true
        )
    }
    val highlightedNumber = remember(contact.phoneNumber, match.matchedNumberRange, primaryColor) {
        buildHighlightedRangeText(
            text = contact.phoneNumber,
            highlightedRange = match.matchedNumberRange,
            highlightColor = primaryColor
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("t9_match_card_${contact.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(avatarBg),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = contact.name.take(1).uppercase(),
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 16.sp
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = highlightedName,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    T9MatchBadge(matchType = match.matchType, primaryColor = primaryColor)
                }
                Text(
                    text = highlightedNumber,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onCallClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .testTag("t9_match_call_${contact.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = "Call ${contact.name}",
                    tint = CallGreen,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun T9CallLogMatchCard(
    match: T9SearchEngine.T9CallLogMatchResult,
    onSelect: () -> Unit,
    onCallClick: () -> Unit
) {
    val log = match.callLog
    val primaryColor = MaterialTheme.colorScheme.primary
    val displayTitle = log.cachedName.ifBlank { log.number }

    val typeColor = when (log.type) {
        CallType.INCOMING -> CallGreen
        CallType.OUTGOING -> AccentBlue
        CallType.MISSED -> SpamRed
        CallType.BLOCKED -> SpamRed
        CallType.REJECTED -> WarningAmber
    }
    val typeIcon = when (log.type) {
        CallType.INCOMING -> Icons.AutoMirrored.Filled.CallReceived
        CallType.OUTGOING -> Icons.AutoMirrored.Filled.CallMade
        CallType.MISSED -> Icons.AutoMirrored.Filled.CallMissed
        CallType.BLOCKED -> Icons.Default.Block
        CallType.REJECTED -> Icons.Default.Shield
    }

    val highlightedName = remember(displayTitle, match.matchedNameIndices, log.cachedName, match.matchedNumberRange, primaryColor) {
        if (log.cachedName.isNotBlank()) {
            buildHighlightedText(
                text = log.cachedName,
                highlightedIndices = match.matchedNameIndices,
                highlightColor = primaryColor,
                highlightBackground = primaryColor.copy(alpha = 0.14f),
                bold = true
            )
        } else {
            buildHighlightedRangeText(
                text = log.number,
                highlightedRange = match.matchedNumberRange,
                highlightColor = primaryColor
            )
        }
    }
    val highlightedNumber = remember(log.number, match.matchedNumberRange, primaryColor) {
        buildHighlightedRangeText(
            text = log.number,
            highlightedRange = match.matchedNumberRange,
            highlightColor = primaryColor
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .testTag("t9_call_log_card_${log.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (log.isSpam) {
                SpamRed.copy(alpha = 0.08f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            }
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(typeColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = typeIcon,
                    contentDescription = log.type.name,
                    tint = typeColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = highlightedName,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.sp,
                        color = if (log.type == CallType.MISSED || log.isSpam) SpamRed else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    T9MatchBadge(matchType = match.matchType, primaryColor = primaryColor)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (log.cachedName.isNotBlank()) {
                        Text(
                            text = highlightedNumber,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "•",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = formatRelativeCallTime(log.timestamp),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (log.simSlot in 1..2) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = if (log.simSlot == 1) CallGreen.copy(alpha = 0.14f) else AccentBlue.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "SIM ${log.simSlot}",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (log.simSlot == 1) CallGreen else AccentBlue,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
            IconButton(
                onClick = onCallClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .testTag("t9_call_log_call_${log.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = "Call $displayTitle",
                    tint = CallGreen,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun T9MatchBadge(
    matchType: T9SearchEngine.MatchType,
    primaryColor: Color
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = if (matchType == T9SearchEngine.MatchType.NAME) {
            primaryColor.copy(alpha = 0.12f)
        } else {
            CallGreen.copy(alpha = 0.12f)
        }
    ) {
        Text(
            text = if (matchType == T9SearchEngine.MatchType.NAME) "T9" else "NUM",
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (matchType == T9SearchEngine.MatchType.NAME) primaryColor else CallGreen,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
        )
    }
}

private fun buildHighlightedText(
    text: String,
    highlightedIndices: Set<Int>,
    highlightColor: Color,
    highlightBackground: Color,
    bold: Boolean
): AnnotatedString = buildAnnotatedString {
    text.forEachIndexed { idx, ch ->
        if (idx in highlightedIndices) {
            withStyle(
                SpanStyle(
                    color = highlightColor,
                    fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Bold,
                    background = highlightBackground
                )
            ) {
                append(ch)
            }
        } else {
            append(ch)
        }
    }
}

private fun buildHighlightedRangeText(
    text: String,
    highlightedRange: IntRange?,
    highlightColor: Color
): AnnotatedString = buildAnnotatedString {
    text.forEachIndexed { idx, ch ->
        if (highlightedRange != null && idx in highlightedRange) {
            withStyle(
                SpanStyle(
                    color = highlightColor,
                    fontWeight = FontWeight.Bold
                )
            ) {
                append(ch)
            }
        } else {
            append(ch)
        }
    }
}

private fun formatRelativeCallTime(timeMs: Long): String {
    val diff = System.currentTimeMillis() - timeMs
    return when {
        diff < 60 * 1000 -> "Just now"
        diff < 60 * 60 * 1000 -> "${diff / (60 * 1000)}m ago"
        diff < 24 * 60 * 60 * 1000 -> "${diff / (60 * 60 * 1000)}h ago"
        diff < 48 * 60 * 60 * 1000 -> "Yesterday"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timeMs))
    }
}
