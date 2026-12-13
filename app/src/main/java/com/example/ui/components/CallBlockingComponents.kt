package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pattern
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BlockPatternType
import com.example.data.model.BlockedNumberEntity
import com.example.data.model.BlockedPatternEntity
import com.example.ui.theme.CallGreen
import com.example.ui.theme.SpamRed
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.AppLanguage
import com.example.util.CallBlockDecision
import com.example.util.CarrierLookupEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class SpamPatternTemplate(
    val pattern: String,
    val type: BlockPatternType,
    val label: String,
    val reason: String
)

@Composable
fun BlockedNumberItemCard(
    item: BlockedNumberEntity,
    language: AppLanguage,
    onUnblockClick: () -> Unit
) {
    val carrierInfo = remember(item.number) { CarrierLookupEngine.lookup(item.number) }
    val dateString = remember(item.blockedAt) {
        val sdf = SimpleDateFormat("MMM dd, yyyy • hh:mm a", Locale.getDefault())
        sdf.format(Date(item.blockedAt))
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("blocked_card_${item.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(SpamRed.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Block,
                    contentDescription = "Blocked number",
                    tint = SpamRed,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (item.name.isNotBlank()) item.name else item.number,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (item.name.isNotBlank()) {
                    Text(
                        text = item.number,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = when {
                            item.reason.contains("Scam", ignoreCase = true) ||
                                item.reason.contains("Fraud", ignoreCase = true) -> SpamRed.copy(alpha = 0.12f)
                            item.reason.contains("Telemarket", ignoreCase = true) -> WarningAmber.copy(alpha = 0.15f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    ) {
                        Text(
                            text = item.reason,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = when {
                                item.reason.contains("Scam", ignoreCase = true) ||
                                    item.reason.contains("Fraud", ignoreCase = true) -> SpamRed
                                item.reason.contains("Telemarket", ignoreCase = true) -> WarningAmber
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    if (carrierInfo.name != "Unknown Carrier") {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = carrierInfo.name,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${if (language == AppLanguage.BENGALI) "ব্লক করা হয়েছে: " else "Blocked: "}$dateString",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.outline
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            OutlinedButton(
                onClick = onUnblockClick,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("btn_unblock_${item.id}")
            ) {
                Text(
                    text = if (language == AppLanguage.BENGALI) "আনব্লক" else "Unblock",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun BlockedPatternItemCard(
    rule: BlockedPatternEntity,
    language: AppLanguage,
    onToggleEnabled: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val typeLabel = when (rule.patternType) {
        BlockPatternType.PREFIX -> if (language == AppLanguage.BENGALI) "শুরু (Prefix)" else "PREFIX"
        BlockPatternType.CONTAINS -> if (language == AppLanguage.BENGALI) "অংশ (Contains)" else "CONTAINS"
        BlockPatternType.SUFFIX -> if (language == AppLanguage.BENGALI) "শেষ (Suffix)" else "SUFFIX"
        BlockPatternType.WILDCARD -> if (language == AppLanguage.BENGALI) "ওয়াইল্ডকার্ড" else "WILDCARD"
        BlockPatternType.SPAM_KEYWORD -> if (language == AppLanguage.BENGALI) "কীওয়ার্ড" else "KEYWORD"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pattern_card_${rule.id}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (rule.isEnabled) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (rule.isEnabled) 1.dp else 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (rule.isEnabled) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Pattern,
                    contentDescription = "Spam pattern rule",
                    tint = if (rule.isEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = rule.pattern,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = typeLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                if (rule.label.isNotBlank()) {
                    Text(
                        text = rule.label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = WarningAmber.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = rule.reason,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WarningAmber,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Switch(
                checked = rule.isEnabled,
                onCheckedChange = { onToggleEnabled() },
                modifier = Modifier.testTag("switch_pattern_${rule.id}")
            )

            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.testTag("btn_delete_pattern_${rule.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete spam pattern",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
fun AddBlockedNumberDialog(
    language: AppLanguage,
    onDismiss: () -> Unit,
    onConfirm: (number: String, name: String, reason: String) -> Unit
) {
    var inputNumber by remember { mutableStateOf("") }
    var inputName by remember { mutableStateOf("") }
    var selectedReason by remember { mutableStateOf("Scammer / Fraud") }
    var customReason by remember { mutableStateOf("") }
    var isError by remember { mutableStateOf(false) }

    val presetReasons = listOf(
        "Scammer / Fraud",
        "Telemarketer / Sales",
        "Robocall / Automation",
        "Harassment / Nuisance",
        "Fake Courier / Phishing",
        "Personal / Other"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Block,
                    contentDescription = "Block Icon",
                    tint = SpamRed,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (language == AppLanguage.BENGALI) "ব্লকলিস্টে নতুন নম্বর যোগ করুন" else "Add Number to Blacklist",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (language == AppLanguage.BENGALI) "এই নম্বরটি সরাসরি লোকাল ডাটাবেসে সেভ হয়ে স্বয়ংক্রিয়ভাবে ব্লক হবে।" else "This number will be stored locally and blocked automatically for incoming and outgoing screening.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = inputNumber,
                    onValueChange = {
                        inputNumber = it
                        if (it.isNotBlank()) isError = false
                    },
                    label = { Text(if (language == AppLanguage.BENGALI) "ফোন নম্বর *" else "Phone Number *") },
                    placeholder = { Text("e.g. +880 1899-001122 or 01712345678") },
                    isError = isError,
                    supportingText = if (isError) {
                        { Text(if (language == AppLanguage.BENGALI) "নম্বর প্রদান করা আবশ্যক" else "Phone number is required", color = MaterialTheme.colorScheme.error) }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_block_number")
                )

                OutlinedTextField(
                    value = inputName,
                    onValueChange = { inputName = it },
                    label = { Text(if (language == AppLanguage.BENGALI) "কলার নাম বা বিবরণ (ঐচ্ছিক)" else "Caller Name / Label (Optional)") },
                    placeholder = { Text("e.g. Fake Bank Caller") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_block_name")
                )

                Text(
                    text = if (language == AppLanguage.BENGALI) "ব্লক করার কারণ নির্বাচন করুন:" else "Select Block Reason:",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    presetReasons.chunked(2).forEach { rowReasons ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowReasons.forEach { reason ->
                                FilterChip(
                                    selected = selectedReason == reason,
                                    onClick = { selectedReason = reason },
                                    label = { Text(reason, fontSize = 11.sp) }
                                )
                            }
                        }
                    }
                }

                if (selectedReason == "Personal / Other") {
                    OutlinedTextField(
                        value = customReason,
                        onValueChange = { customReason = it },
                        label = { Text("Specific reason") },
                        placeholder = { Text("Enter custom reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (inputNumber.isBlank()) {
                        isError = true
                    } else {
                        val finalReason = if (selectedReason == "Personal / Other" && customReason.isNotBlank()) {
                            customReason.trim()
                        } else {
                            selectedReason
                        }
                        onConfirm(inputNumber.trim(), inputName.trim(), finalReason)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = SpamRed),
                modifier = Modifier.testTag("btn_confirm_add_blacklist")
            ) {
                Text(if (language == AppLanguage.BENGALI) "ব্লকলিস্টে যোগ করুন" else "Add to Blacklist")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_cancel_add_blacklist")
            ) {
                Text(if (language == AppLanguage.BENGALI) "বাতিল" else "Cancel")
            }
        }
    )
}

@Composable
fun AddSpamPatternDialog(
    language: AppLanguage,
    onDismiss: () -> Unit,
    onConfirm: (pattern: String, type: BlockPatternType, label: String, reason: String) -> Unit
) {
    var pattern by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(BlockPatternType.PREFIX) }
    var label by remember { mutableStateOf("") }
    var selectedReason by remember { mutableStateOf("Telemarketer / Sales") }
    var isError by remember { mutableStateOf(false) }

    val templates = remember {
        listOf(
            SpamPatternTemplate("096*", BlockPatternType.PREFIX, "VoIP Promo Calls", "Telemarketer / Sales"),
            SpamPatternTemplate("+8801800*", BlockPatternType.PREFIX, "Toll-Free Promo", "Telemarketer / Sales"),
            SpamPatternTemplate("*0000", BlockPatternType.SUFFIX, "Repeated 0000 Ending", "Robocall / Automation"),
            SpamPatternTemplate("019??99*", BlockPatternType.WILDCARD, "Random Spam Range", "Scammer / Fraud"),
            SpamPatternTemplate("Lottery", BlockPatternType.SPAM_KEYWORD, "Lottery Caller Name", "Scammer / Fraud")
        )
    }

    val reasonOptions = listOf("Telemarketer / Sales", "Scammer / Fraud", "Robocall / Automation", "Harassment")

    AlertDialog(
        modifier = Modifier.testTag("dialog_add_pattern"),
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Pattern,
                    contentDescription = "Pattern rule icon",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (language == AppLanguage.BENGALI) "নতুন স্প্যাম প্যাটার্ন যোগ করুন" else "Add Spam Pattern Rule",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (language == AppLanguage.BENGALI) "দ্রুত টেমপ্লেট:" else "Quick Templates:",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    templates.forEachIndexed { index, tpl ->
                        SuggestionChip(
                            onClick = {
                                pattern = tpl.pattern
                                selectedType = tpl.type
                                label = tpl.label
                                selectedReason = tpl.reason
                                isError = false
                            },
                            label = { Text(tpl.pattern, fontSize = 11.sp) },
                            modifier = Modifier.testTag("preset_pattern_$index")
                        )
                    }
                }

                Text(
                    text = if (language == AppLanguage.BENGALI) "ম্যাচিং ধরন:" else "Match Type:",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BlockPatternType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = {
                                val text = when (type) {
                                    BlockPatternType.PREFIX -> "Prefix"
                                    BlockPatternType.CONTAINS -> "Contains"
                                    BlockPatternType.SUFFIX -> "Suffix"
                                    BlockPatternType.WILDCARD -> "Wildcard (*,?)"
                                    BlockPatternType.SPAM_KEYWORD -> "Keyword"
                                }
                                Text(text, fontSize = 11.sp)
                            },
                            modifier = Modifier.testTag("pattern_type_${type.name}")
                        )
                    }
                }

                OutlinedTextField(
                    value = pattern,
                    onValueChange = {
                        pattern = it
                        if (it.isNotBlank()) isError = false
                    },
                    label = {
                        Text(
                            when (selectedType) {
                                BlockPatternType.PREFIX -> "Number Prefix *"
                                BlockPatternType.CONTAINS -> "Digits Inside Number *"
                                BlockPatternType.SUFFIX -> "Number Ending *"
                                BlockPatternType.WILDCARD -> "Wildcard (* / ?) *"
                                BlockPatternType.SPAM_KEYWORD -> "Caller Name Keyword *"
                            }
                        )
                    },
                    placeholder = {
                        Text(
                            when (selectedType) {
                                BlockPatternType.PREFIX -> "e.g. 096 or +8801800*"
                                BlockPatternType.CONTAINS -> "e.g. 0000"
                                BlockPatternType.SUFFIX -> "e.g. 9999"
                                BlockPatternType.WILDCARD -> "e.g. 017??00*"
                                BlockPatternType.SPAM_KEYWORD -> "e.g. Fake Bank or Loan"
                            }
                        )
                    },
                    isError = isError,
                    supportingText = if (isError) {
                        { Text("Pattern is required", color = MaterialTheme.colorScheme.error) }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_spam_pattern")
                )

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(if (language == AppLanguage.BENGALI) "নিয়মের নাম (ঐচ্ছিক)" else "Rule Label (Optional)") },
                    placeholder = { Text("e.g. Unwanted VoIP Telemarketing") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_pattern_label")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    reasonOptions.forEach { reason ->
                        FilterChip(
                            selected = selectedReason == reason,
                            onClick = { selectedReason = reason },
                            label = { Text(reason, fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pattern.isBlank()) {
                        isError = true
                    } else {
                        onConfirm(pattern.trim(), selectedType, label.trim(), selectedReason)
                    }
                },
                modifier = Modifier.testTag("btn_confirm_add_pattern")
            ) {
                Text(if (language == AppLanguage.BENGALI) "নিয়ম সেভ করুন" else "Save Pattern")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_cancel_add_pattern")
            ) {
                Text(if (language == AppLanguage.BENGALI) "বাতিল" else "Cancel")
            }
        }
    )
}

@Composable
fun TestCallBlockingDialog(
    language: AppLanguage,
    onEvaluate: (number: String, callerName: String) -> CallBlockDecision,
    onDismiss: () -> Unit
) {
    var testNumber by remember { mutableStateOf("") }
    var testName by remember { mutableStateOf("") }
    val decision = remember(testNumber, testName) {
        if (testNumber.isBlank() && testName.isBlank()) null
        else onEvaluate(testNumber, testName)
    }

    AlertDialog(
        modifier = Modifier.testTag("dialog_test_block_rules"),
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "Rule tester",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (language == AppLanguage.BENGALI) "ব্লকিং নিয়ম পরীক্ষা করুন" else "Test Call Blocking Rules",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (language == AppLanguage.BENGALI)
                        "একটি নম্বর বা কলার নাম লিখে দেখুন বর্তমান নিয়মে কলটি ব্লক হবে কিনা।"
                    else
                        "Enter a sample number or caller name to verify whether your active blocklist and spam patterns intercept it.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = testNumber,
                    onValueChange = { testNumber = it },
                    label = { Text(if (language == AppLanguage.BENGALI) "টেস্ট নম্বর" else "Phone Number") },
                    placeholder = { Text("e.g. 09612345678 or Private") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_test_block_number")
                )

                OutlinedTextField(
                    value = testName,
                    onValueChange = { testName = it },
                    label = { Text(if (language == AppLanguage.BENGALI) "কলার নাম (ঐচ্ছিক)" else "Caller Name (Optional)") },
                    placeholder = { Text("e.g. Fake Bank KYC Agent") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_test_block_name")
                )

                decision?.let { result ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (result.shouldBlock) SpamRed.copy(alpha = 0.12f) else CallGreen.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("test_block_result_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (result.shouldBlock) Icons.Default.Shield else Icons.Default.CheckCircle,
                                contentDescription = if (result.shouldBlock) "Blocked" else "Allowed",
                                tint = if (result.shouldBlock) SpamRed else CallGreen,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = if (result.shouldBlock) {
                                        if (language == AppLanguage.BENGALI) "ব্লক হবে (BLOCKED)" else "BLOCKED"
                                    } else {
                                        if (language == AppLanguage.BENGALI) "অনুমোদিত (ALLOWED)" else "ALLOWED"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (result.shouldBlock) SpamRed else CallGreen
                                )
                                Text(
                                    text = if (result.shouldBlock) {
                                        "${result.matchedRuleLabel} • ${result.reason}"
                                    } else {
                                        if (language == AppLanguage.BENGALI) "কোনো ব্লকিং নিয়মের সাথে মেলেনি" else "No matching blacklist number or spam pattern"
                                    },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_close_test_rules")
            ) {
                Text(if (language == AppLanguage.BENGALI) "বন্ধ করুন" else "Done")
            }
        }
    )
}

@Composable
fun UnblockConfirmDialog(
    item: BlockedNumberEntity,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = "Warning",
                tint = WarningAmber
            )
        },
        title = {
            Text(
                text = if (language == AppLanguage.BENGALI) "নম্বরটি আনব্লক করতে চান?" else "Unblock this number?",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Text(
                text = if (language == AppLanguage.BENGALI)
                    "${item.number} নম্বরটি আপনার ব্লকলিস্ট থেকে সরানো হবে এবং তারা আবার কল করতে পারবে।"
                else
                    "${item.number} will be removed from your local blacklist and will be able to call you again."
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("btn_confirm_unblock")
            ) {
                Text(if (language == AppLanguage.BENGALI) "হ্যাঁ, আনব্লক করুন" else "Unblock")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("btn_cancel_unblock")
            ) {
                Text(if (language == AppLanguage.BENGALI) "বাতিল" else "Cancel")
            }
        }
    )
}
