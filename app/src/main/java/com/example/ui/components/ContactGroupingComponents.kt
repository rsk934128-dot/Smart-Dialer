package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ContactEntity
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.CallGreen
import com.example.ui.theme.SpamRed
import com.example.ui.theme.VerifiedTeal
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.AppLanguage
import com.example.util.CallAnalyticsEngine
import com.example.util.ContactGroupSection
import com.example.util.ContactGroupingEngine
import com.example.util.ContactGroupingMode
import com.example.util.ContactInteractionMetrics

@Composable
fun ContactGroupingModeBar(
    selectedMode: ContactGroupingMode,
    availableRelationshipTags: List<String>,
    selectedRelationshipFilter: String?,
    language: AppLanguage,
    onSelectMode: (ContactGroupingMode) -> Unit,
    onSelectRelationshipFilter: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("contact_grouping_bar"),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(ContactGroupingMode.entries) { mode ->
                val icon = when (mode) {
                    ContactGroupingMode.ALL -> Icons.Default.Group
                    ContactGroupingMode.FREQUENCY -> Icons.Default.Repeat
                    ContactGroupingMode.RECENCY -> Icons.Default.Schedule
                    ContactGroupingMode.RELATIONSHIP -> Icons.AutoMirrored.Filled.Label
                }
                FilterChip(
                    selected = selectedMode == mode,
                    onClick = { onSelectMode(mode) },
                    leadingIcon = {
                        Icon(
                            imageVector = icon,
                            contentDescription = mode.labelEn,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (language == AppLanguage.BENGALI) mode.labelBn else mode.labelEn,
                            fontSize = 12.sp,
                            fontWeight = if (selectedMode == mode) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("grouping_mode_${mode.name}")
                )
            }
        }

        if (selectedMode == ContactGroupingMode.RELATIONSHIP && availableRelationshipTags.isNotEmpty()) {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("relationship_filter_row"),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedRelationshipFilter == null,
                        onClick = { onSelectRelationshipFilter(null) },
                        label = {
                            Text(
                                text = if (language == AppLanguage.BENGALI) "সব ট্যাগ" else "All Tags",
                                fontSize = 11.sp
                            )
                        },
                        modifier = Modifier.testTag("rel_filter_ALL")
                    )
                }
                items(availableRelationshipTags) { tag ->
                    val isSelected = selectedRelationshipFilter.equals(tag, ignoreCase = true)
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            onSelectRelationshipFilter(if (isSelected) null else tag)
                        },
                        label = {
                            Text(
                                text = if (language == AppLanguage.BENGALI) {
                                    ContactGroupingEngine.localizeRelationshipTagBn(tag)
                                } else {
                                    tag
                                },
                                fontSize = 11.sp
                            )
                        },
                        modifier = Modifier.testTag("rel_filter_$tag")
                    )
                }
            }
        }
    }
}

@Composable
fun ContactGroupSectionHeader(
    section: ContactGroupSection,
    mode: ContactGroupingMode,
    isExpanded: Boolean,
    language: AppLanguage,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when {
        section.key.startsWith("freq_high") || section.key == "rec_24h" -> CallGreen
        section.key.startsWith("freq_regular") || section.key == "rec_7d" -> AccentBlue
        section.key.startsWith("freq_occasional") || section.key == "rec_30d" -> VerifiedTeal
        section.key == "rel_vip" -> WarningAmber
        section.key == "rel_medical" -> SpamRed
        section.key == "rel_work" || section.key == "rel_business" -> AccentBlue
        section.key == "rel_family" || section.key == "rel_friends" -> CallGreen
        else -> MaterialTheme.colorScheme.primary
    }

    val icon = when (mode) {
        ContactGroupingMode.FREQUENCY -> Icons.Default.Repeat
        ContactGroupingMode.RECENCY -> Icons.Default.Schedule
        ContactGroupingMode.RELATIONSHIP -> Icons.AutoMirrored.Filled.Label
        ContactGroupingMode.ALL -> Icons.Default.Group
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.10f),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggleExpand)
            .testTag("contact_group_header_${section.key}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = section.titleEn,
                        tint = accent,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Column {
                    Text(
                        text = if (language == AppLanguage.BENGALI) section.titleBn else section.titleEn,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (language == AppLanguage.BENGALI) section.subtitleBn else section.subtitleEn,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = "${section.contacts.size}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (isExpanded) "Collapse group" else "Expand group",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContactDetailsWithTagDialog(
    contact: ContactEntity,
    metrics: ContactInteractionMetrics,
    language: AppLanguage,
    nowMillis: Long = System.currentTimeMillis(),
    onDismiss: () -> Unit,
    onCall: () -> Unit,
    onSms: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    onUpdateRelationshipTag: (String) -> Unit
) {
    val activeTag = ContactGroupingEngine.resolveRelationshipTag(contact)
    var customTagInput by remember(contact.id, contact.relationshipTag) {
        mutableStateOf(contact.relationshipTag)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("dialog_contact_details"),
        title = {
            Text(text = contact.name, fontWeight = FontWeight.Bold)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Phone: ${contact.phoneNumber} (${contact.label})", fontSize = 14.sp)
                if (contact.email.isNotBlank()) {
                    Text("Email: ${contact.email}", fontSize = 13.sp)
                }
                if (contact.company.isNotBlank()) {
                    Text("Company: ${contact.company}", fontSize = 13.sp)
                }
                if (contact.notes.isNotBlank()) {
                    Text("Notes: ${contact.notes}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                // Interaction summary card
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (language == AppLanguage.BENGALI) "কল বিশ্লেষণ" else "Interaction Activity",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val relTime = ContactGroupingEngine.formatRelativeInteraction(
                            metrics.lastCallTimestamp,
                            nowMillis,
                            language
                        )
                        val talkStr = CallAnalyticsEngine.formatMinutesCompact(metrics.totalDurationSeconds)
                        Text(
                            text = "${metrics.callCount} calls • Last: $relTime • Talk: $talkStr",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                // Relationship Tag Assignment Section
                ContactRelationshipTagEditor(
                    activeTag = activeTag,
                    initialCustomTag = contact.relationshipTag,
                    contactId = contact.id,
                    language = language,
                    onUpdateRelationshipTag = onUpdateRelationshipTag
                )
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onCall,
                    colors = ButtonDefaults.buttonColors(containerColor = CallGreen)
                ) {
                    Icon(Icons.Default.Call, contentDescription = "Call", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Call")
                }
                OutlinedButton(onClick = onSms) {
                    Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "SMS", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("SMS")
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (contact.isFavorite) Icons.Default.Star else Icons.Outlined.StarOutline,
                        contentDescription = "Favorite",
                        tint = if (contact.isFavorite) WarningAmber else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = SpamRed)
                }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContactRelationshipTagEditor(
    activeTag: String,
    initialCustomTag: String,
    contactId: Long,
    language: AppLanguage,
    onUpdateRelationshipTag: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var customTagInput by remember(contactId, initialCustomTag) {
        mutableStateOf(initialCustomTag)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = if (language == AppLanguage.BENGALI)
                "সম্পর্ক ট্যাগ নির্বাচন করুন ($activeTag)"
            else
                "Relationship Tag ($activeTag)",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("contact_relationship_tag_picker"),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ContactGroupingEngine.PRESET_RELATIONSHIP_TAGS.forEach { tag ->
                val selected = activeTag.equals(tag, ignoreCase = true)
                FilterChip(
                    selected = selected,
                    onClick = {
                        customTagInput = tag
                        onUpdateRelationshipTag(tag)
                    },
                    label = {
                        Text(
                            text = if (language == AppLanguage.BENGALI) {
                                ContactGroupingEngine.localizeRelationshipTagBn(tag)
                            } else {
                                tag
                            },
                            fontSize = 11.sp
                        )
                    },
                    modifier = Modifier.testTag("tag_chip_$tag")
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = customTagInput,
                onValueChange = { customTagInput = it },
                label = { Text("Custom tag", fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("input_custom_relationship_tag")
            )
            IconButton(
                onClick = {
                    if (customTagInput.isNotBlank()) {
                        onUpdateRelationshipTag(customTagInput.trim())
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(AccentBlue.copy(alpha = 0.14f))
                    .testTag("btn_apply_custom_tag")
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Apply Custom Tag",
                    tint = AccentBlue
                )
            }
        }
    }
}
