package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Pattern
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BlockedNumberEntity
import com.example.data.model.BlockedPatternEntity
import com.example.ui.components.AddBlockedNumberDialog
import com.example.ui.components.AddSpamPatternDialog
import com.example.ui.components.BlockedNumberItemCard
import com.example.ui.components.BlockedPatternItemCard
import com.example.ui.components.TestCallBlockingDialog
import com.example.ui.components.UnblockConfirmDialog
import com.example.ui.theme.CallGreen
import com.example.ui.theme.SpamRed
import com.example.ui.viewmodel.AppLanguage
import com.example.ui.viewmodel.DialerViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallBlockingScreen(
    viewModel: DialerViewModel,
    modifier: Modifier = Modifier,
    onNavigateBack: (() -> Unit)? = null
) {
    val blockedNumbers by viewModel.blockedNumbers.collectAsState()
    val blockedPatterns by viewModel.blockedPatterns.collectAsState()
    val autoBlockHighRisk by viewModel.autoBlockHighRisk.collectAsState()
    val blockHiddenNumbers by viewModel.blockHiddenNumbers.collectAsState()
    val language by viewModel.currentLanguage.collectAsState()

    var selectedTabIndex by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedReasonFilter by remember { mutableStateOf("All") }
    var showAddNumberDialog by remember { mutableStateOf(false) }
    var showAddPatternDialog by remember { mutableStateOf(false) }
    var showTestRulesDialog by remember { mutableStateOf(false) }
    var numberToUnblock by remember { mutableStateOf<BlockedNumberEntity?>(null) }

    BackHandler(enabled = onNavigateBack != null) {
        onNavigateBack?.invoke()
    }

    val filterOptions = listOf(
        "All" to if (language == AppLanguage.BENGALI) "সব" else "All",
        "Scammer" to if (language == AppLanguage.BENGALI) "প্রতারক" else "Scammer",
        "Telemarketer" to if (language == AppLanguage.BENGALI) "মার্কেটিং" else "Telemarketing",
        "Robocall" to if (language == AppLanguage.BENGALI) "রোবোকল" else "Robocall",
        "Harassment" to if (language == AppLanguage.BENGALI) "হয়রানি" else "Harassment",
        "Manual" to if (language == AppLanguage.BENGALI) "কাস্টম" else "Manual"
    )

    val filteredBlockedNumbers = remember(blockedNumbers, searchQuery, selectedReasonFilter) {
        blockedNumbers.filter { blocked ->
            val matchesSearch = if (searchQuery.isBlank()) true else {
                blocked.number.contains(searchQuery, ignoreCase = true) ||
                    blocked.name.contains(searchQuery, ignoreCase = true) ||
                    blocked.reason.contains(searchQuery, ignoreCase = true)
            }
            val matchesFilter = when (selectedReasonFilter) {
                "All" -> true
                "Scammer" -> blocked.reason.contains("Scam", ignoreCase = true) ||
                    blocked.reason.contains("Fraud", ignoreCase = true)
                "Telemarketer" -> blocked.reason.contains("Telemarket", ignoreCase = true) ||
                    blocked.reason.contains("Sales", ignoreCase = true)
                "Robocall" -> blocked.reason.contains("Robo", ignoreCase = true) ||
                    blocked.reason.contains("Automated", ignoreCase = true)
                "Harassment" -> blocked.reason.contains("Harass", ignoreCase = true)
                "Manual" -> blocked.reason.contains("Manual", ignoreCase = true) ||
                    (!blocked.reason.contains("Scam", ignoreCase = true) &&
                        !blocked.reason.contains("Telemarket", ignoreCase = true))
                else -> true
            }
            matchesSearch && matchesFilter
        }
    }

    val filteredPatterns = remember(blockedPatterns, searchQuery) {
        blockedPatterns.filter { rule ->
            if (searchQuery.isBlank()) true else {
                rule.pattern.contains(searchQuery, ignoreCase = true) ||
                    rule.label.contains(searchQuery, ignoreCase = true) ||
                    rule.reason.contains(searchQuery, ignoreCase = true) ||
                    rule.patternType.name.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = SpamRed.copy(alpha = 0.12f),
                            modifier = Modifier.padding(end = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = "Blocklist",
                                tint = SpamRed,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = if (language == AppLanguage.BENGALI) "কল ব্লকিং ম্যানেজার" else "Call Blocking Manager",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (language == AppLanguage.BENGALI)
                                    "${blockedNumbers.size}টি নম্বর • ${blockedPatterns.count { it.isEnabled }}টি সক্রিয় প্যাটার্ন"
                                else
                                    "${blockedNumbers.size} numbers • ${blockedPatterns.count { it.isEnabled }} active patterns",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                navigationIcon = {
                    if (onNavigateBack != null) {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("btn_back_from_call_blocking")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showTestRulesDialog = true },
                        modifier = Modifier.testTag("btn_test_block_rules")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "Test Blocking Rules",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = {
                            if (selectedTabIndex == 0) showAddNumberDialog = true
                            else showAddPatternDialog = true
                        },
                        modifier = Modifier.testTag("btn_top_add_blacklist")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Block Rule",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTabIndex == 0) showAddNumberDialog = true
                    else showAddPatternDialog = true
                },
                containerColor = if (selectedTabIndex == 0) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.primaryContainer,
                contentColor = if (selectedTabIndex == 0) MaterialTheme.colorScheme.onErrorContainer
                else MaterialTheme.colorScheme.onPrimaryContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("fab_add_blocked_number")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (selectedTabIndex == 0) Icons.Default.Add else Icons.Default.Pattern,
                        contentDescription = if (selectedTabIndex == 0) "Block Number" else "Add Spam Pattern",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (selectedTabIndex == 0) {
                            if (language == AppLanguage.BENGALI) "নম্বর ব্লক করুন" else "Block Number"
                        } else {
                            if (language == AppLanguage.BENGALI) "প্যাটার্ন যোগ করুন" else "Add Pattern"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .testTag("call_blocking_screen")
        ) {
            SecondaryTabRow(selectedTabIndex = selectedTabIndex) {
                Tab(
                    selected = selectedTabIndex == 0,
                    onClick = { selectedTabIndex = 0 },
                    text = {
                        Text(
                            text = if (language == AppLanguage.BENGALI)
                                "নম্বরসমূহ (${blockedNumbers.size})"
                            else
                                "Numbers (${blockedNumbers.size})",
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    modifier = Modifier.testTag("tab_blocked_numbers")
                )
                Tab(
                    selected = selectedTabIndex == 1,
                    onClick = { selectedTabIndex = 1 },
                    text = {
                        Text(
                            text = if (language == AppLanguage.BENGALI)
                                "স্প্যাম প্যাটার্ন (${blockedPatterns.size})"
                            else
                                "Spam Patterns (${blockedPatterns.size})",
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    modifier = Modifier.testTag("tab_spam_patterns")
                )
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp)
            ) {
                // Protection Manager Switches Card
                item {
                    ProtectionManagerCard(
                        language = language,
                        autoBlockHighRisk = autoBlockHighRisk,
                        blockHiddenNumbers = blockHiddenNumbers,
                        onToggleAutoBlockHighRisk = { viewModel.setAutoBlockHighRisk(it) },
                        onToggleBlockHidden = { viewModel.setBlockHiddenNumbers(it) },
                        onOpenTester = { showTestRulesDialog = true }
                    )
                }

                // Search Bar
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = if (selectedTabIndex == 0) {
                                    if (language == AppLanguage.BENGALI) "ব্লক করা নম্বর বা নাম খুঁজুন..."
                                    else "Search blocked numbers or names..."
                                } else {
                                    if (language == AppLanguage.BENGALI) "স্প্যাম প্যাটার্ন বা কীওয়ার্ড খুঁজুন..."
                                    else "Search spam patterns or keywords..."
                                },
                                fontSize = 13.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = "Clear",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_blocked_input")
                    )
                }

                if (selectedTabIndex == 0) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            filterOptions.forEach { (key, label) ->
                                FilterChip(
                                    selected = selectedReasonFilter == key,
                                    onClick = { selectedReasonFilter = key },
                                    label = { Text(label, fontSize = 12.sp) },
                                    modifier = Modifier.testTag("filter_chip_$key")
                                )
                            }
                        }
                    }

                    item {
                        Text(
                            text = if (language == AppLanguage.BENGALI)
                                "ব্লকলিস্টে সংরক্ষিত নম্বর (${filteredBlockedNumbers.size})"
                            else
                                "BLACKLISTED NUMBERS (${filteredBlockedNumbers.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 0.8.sp
                        )
                    }

                    if (filteredBlockedNumbers.isEmpty()) {
                        item {
                            EmptyBlockingStateCard(
                                title = if (searchQuery.isNotEmpty()) {
                                    if (language == AppLanguage.BENGALI) "কোন মেলানো নম্বর পাওয়া যায়নি" else "No matching blocked numbers"
                                } else {
                                    if (language == AppLanguage.BENGALI) "ব্লকলিস্ট খালি" else "Your Blacklist is Empty"
                                },
                                subtitle = if (language == AppLanguage.BENGALI)
                                    "অবাঞ্ছিত কলার বা স্প্যামারদের ব্লক করতে নিচের বাটনে চাপুন"
                                else
                                    "Add spam, telemarketing, or nuisance numbers to block them automatically",
                                actionLabel = if (language == AppLanguage.BENGALI) "প্রথম নম্বরটি যোগ করুন" else "Add First Number",
                                actionTag = "btn_empty_add_blacklist",
                                onActionClick = { showAddNumberDialog = true }
                            )
                        }
                    } else {
                        items(filteredBlockedNumbers, key = { it.id }) { blocked ->
                            BlockedNumberItemCard(
                                item = blocked,
                                language = language,
                                onUnblockClick = { numberToUnblock = blocked }
                            )
                        }
                    }
                } else {
                    item {
                        Text(
                            text = if (language == AppLanguage.BENGALI)
                                "সক্রিয় স্প্যাম প্যাটার্ন (${filteredPatterns.size})"
                            else
                                "SPAM PATTERN RULES (${filteredPatterns.size})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            letterSpacing = 0.8.sp
                        )
                    }

                    if (filteredPatterns.isEmpty()) {
                        item {
                            EmptyBlockingStateCard(
                                title = if (searchQuery.isNotEmpty()) {
                                    if (language == AppLanguage.BENGALI) "কোন প্যাটার্ন পাওয়া যায়নি" else "No matching spam patterns"
                                } else {
                                    if (language == AppLanguage.BENGALI) "কোন স্প্যাম প্যাটার্ন নেই" else "No Spam Patterns Configured"
                                },
                                subtitle = if (language == AppLanguage.BENGALI)
                                    "প্রিফিক্স (যেমন 096*), ওয়াইল্ডকার্ড বা কলার নাম কীওয়ার্ড দিয়ে অটো-ব্লক নিয়ম তৈরি করুন"
                                else
                                    "Block whole ranges like 096*, repeated suffixes, wildcards, or scammer keywords automatically",
                                actionLabel = if (language == AppLanguage.BENGALI) "প্যাটার্ন যোগ করুন" else "Add Spam Pattern",
                                actionTag = "btn_add_spam_pattern",
                                onActionClick = { showAddPatternDialog = true }
                            )
                        }
                    } else {
                        items(filteredPatterns, key = { it.id }) { rule: BlockedPatternEntity ->
                            BlockedPatternItemCard(
                                rule = rule,
                                language = language,
                                onToggleEnabled = { viewModel.toggleBlockedPattern(rule) },
                                onDeleteClick = { viewModel.deleteBlockedPattern(rule) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAddNumberDialog) {
        AddBlockedNumberDialog(
            language = language,
            onDismiss = { showAddNumberDialog = false },
            onConfirm = { number, name, reason ->
                viewModel.blockNumber(number = number, name = name, reason = reason)
                showAddNumberDialog = false
            }
        )
    }

    if (showAddPatternDialog) {
        AddSpamPatternDialog(
            language = language,
            onDismiss = { showAddPatternDialog = false },
            onConfirm = { pattern, type, label, reason ->
                viewModel.addBlockedPattern(
                    pattern = pattern,
                    patternType = type,
                    label = label,
                    reason = reason
                )
                showAddPatternDialog = false
            }
        )
    }

    if (showTestRulesDialog) {
        TestCallBlockingDialog(
            language = language,
            onEvaluate = { number, name -> viewModel.testCallBlockingRule(number, name) },
            onDismiss = { showTestRulesDialog = false }
        )
    }

    numberToUnblock?.let { item ->
        UnblockConfirmDialog(
            item = item,
            language = language,
            onDismiss = { numberToUnblock = null },
            onConfirm = {
                viewModel.unblockNumber(item.number)
                numberToUnblock = null
            }
        )
    }
}

@Composable
private fun ProtectionManagerCard(
    language: AppLanguage,
    autoBlockHighRisk: Boolean,
    blockHiddenNumbers: Boolean,
    onToggleAutoBlockHighRisk: (Boolean) -> Unit,
    onToggleBlockHidden: (Boolean) -> Unit,
    onOpenTester: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(SpamRed.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Security,
                        contentDescription = "Blocking Shield",
                        tint = SpamRed,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (language == AppLanguage.BENGALI) "অটোমেটিক কল স্ক্রিনিং ইঞ্জিন" else "Active Screening Engine",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (language == AppLanguage.BENGALI)
                            "নম্বর ও প্যাটার্ন মিললেই ইনকামিং কল স্বয়ংক্রিয়ভাবে ব্লক হবে"
                        else
                            "Rejects incoming numbers & spam pattern rules silently",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedButton(
                    onClick = onOpenTester,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (language == AppLanguage.BENGALI) "টেস্ট" else "Test Rules",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (language == AppLanguage.BENGALI) "হাই-রিস্ক স্প্যাম অটো-ব্লক" else "Auto-block High-Risk Spam",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (language == AppLanguage.BENGALI) "চিহ্নিত প্রতারক নম্বর সরাসরি রিজেক্ট করুন" else "Reject known high-risk fraud callers automatically",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoBlockHighRisk,
                    onCheckedChange = onToggleAutoBlockHighRisk,
                    modifier = Modifier.testTag("switch_auto_block_high_risk")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (language == AppLanguage.BENGALI) "গোপন / প্রাইভেট নম্বর ব্লক" else "Block Private / Hidden Numbers",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (language == AppLanguage.BENGALI) "নম্বর ছাড়া বা লুকানো কল রিজেক্ট করুন" else "Block callers with withheld or unknown caller ID",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = blockHiddenNumbers,
                    onCheckedChange = onToggleBlockHidden,
                    modifier = Modifier.testTag("switch_block_hidden")
                )
            }
        }
    }
}

@Composable
private fun EmptyBlockingStateCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    actionTag: String,
    onActionClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(CallGreen.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "All Clear",
                    tint = CallGreen,
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 16.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onActionClick,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag(actionTag)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(actionLabel)
            }
        }
    }
}
