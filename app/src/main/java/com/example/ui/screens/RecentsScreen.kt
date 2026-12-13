package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PhoneMissed
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CallLogEntity
import com.example.ui.components.CallLogCard
import com.example.ui.components.CallLogDetailsDialog
import com.example.ui.components.FilterChipRow
import com.example.ui.components.PermissionRationaleDialog
import com.example.ui.theme.SpamRed
import com.example.ui.viewmodel.AppLanguage
import com.example.ui.viewmodel.DialerViewModel
import com.example.util.CallRecordingManager
import com.example.util.PermissionHelper

@Composable
fun RecentsScreen(
    viewModel: DialerViewModel,
    onOpenCloudSync: (() -> Unit)? = null,
    onOpenRecordingStorage: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val logs by viewModel.filteredCallLogs.collectAsState()
    val recordings by viewModel.recordings.collectAsState()
    val playbackState by viewModel.recordingPlaybackState.collectAsState()
    val autoRecordCalls by viewModel.autoRecordCalls.collectAsState()
    val selectedFilter by viewModel.recentsFilter.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val language by viewModel.currentLanguage.collectAsState()
    val hasCallLogPermission by viewModel.hasCallLogPermission.collectAsState()
    val permissionStatus by viewModel.permissionStatus.collectAsState()
    val isSyncing by viewModel.isSyncingCallLogs.collectAsState()
    val context = LocalContext.current

    var selectedLogForDetails by remember { mutableStateOf<CallLogEntity?>(null) }
    var showClearConfirmDialog by remember { mutableStateOf(false) }
    var showCallLogRationaleDialog by remember { mutableStateOf(false) }
    var isCallLogPermDenied by remember { mutableStateOf(false) }

    val callLogPermissions = remember { PermissionHelper.callLogAndPhonePermissionsArray() }
    val callLogPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshSimsAndSyncHistory(showFeedback = true)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("recents_screen")
    ) {
        // Search & Clear Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { viewModel.setSearchQuery(it) },
                placeholder = {
                    Text(
                        if (language == AppLanguage.BENGALI) "কল হিস্ট্রি খুঁজুন..." else "Search recents by name or number...",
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
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("search_recents_input")
            )

            Spacer(modifier = Modifier.width(6.dp))

            if (onOpenRecordingStorage != null) {
                IconButton(
                    onClick = onOpenRecordingStorage,
                    modifier = Modifier.testTag("btn_recents_recording_storage")
                ) {
                    Icon(
                        imageVector = Icons.Default.GraphicEq,
                        contentDescription = "Call Recording Storage",
                        tint = if (autoRecordCalls) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            IconButton(
                onClick = { showClearConfirmDialog = true },
                modifier = Modifier.testTag("btn_clear_call_logs")
            ) {
                Icon(
                    imageVector = Icons.Default.ClearAll,
                    contentDescription = "Clear Call Logs",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Real Call History Backup / Sync Card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDownload,
                        contentDescription = "Backup Call Log",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = if (language == AppLanguage.BENGALI)
                                "রিয়েল কল হিস্টরি ব্যাকআপ"
                            else
                                "Real Call History Backup",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (language == AppLanguage.BENGALI) {
                                if (hasCallLogPermission) "ফোনের কল লগ থেকে নাম্বার অ্যাপে আনুন"
                                else "ব্যাকআপের জন্য Call Log পারমিশন দিন"
                            } else {
                                if (hasCallLogPermission) "Import numbers & SIM info from device log"
                                else "Grant Call Log permission to backup history"
                            },
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Button(
                    onClick = {
                        if (hasCallLogPermission) {
                            viewModel.refreshSimsAndSyncHistory(showFeedback = true)
                        } else {
                            val missing = PermissionHelper.getMissingPermissions(context, callLogPermissions)
                            if (PermissionHelper.isPermanentlyDenied(context, missing)) {
                                isCallLogPermDenied = true
                                showCallLogRationaleDialog = true
                            } else {
                                PermissionHelper.markPermissionsPrompted(context, missing)
                                callLogPermissionLauncher.launch(missing.toTypedArray())
                            }
                        }
                    },
                    enabled = !isSyncing,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("btn_sync_real_call_log")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = "Sync Real Call Log",
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (language == AppLanguage.BENGALI) "ব্যাকআপ আনুন" else "Sync Now",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (onOpenCloudSync != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedButton(
                        onClick = onOpenCloudSync,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("btn_recents_cloud_sync")
                    ) {
                        Text(
                            text = if (language == AppLanguage.BENGALI) "ক্লাউড" else "Cloud",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Filter chips row
        FilterChipRow(
            selectedFilter = selectedFilter,
            onFilterSelected = { viewModel.setRecentsFilter(it) }
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Logs list
        if (logs.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.PhoneMissed,
                        contentDescription = "Empty",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = if (language == AppLanguage.BENGALI) "কোন কল লগ পাওয়া যায়নি" else "No recent calls found",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(logs, key = { it.id }) { log ->
                    val hasRecording = remember(log.id, recordings) {
                        CallRecordingManager.findMatchingRecording(log, recordings) != null
                    }
                    CallLogCard(
                        callLog = log,
                        hasRecording = hasRecording,
                        onCallClick = { viewModel.startCall(log.number, overrideSimSlot = log.simSlot) },
                        onDetailsClick = { selectedLogForDetails = log }
                    )
                }
                item {
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }
    }

    // Call Details Modal with Call Recording Playback Options
    selectedLogForDetails?.let { log ->
        val matchedRecording = remember(log.id, recordings) {
            CallRecordingManager.findMatchingRecording(log, recordings)
        }
        CallLogDetailsDialog(
            log = log,
            matchedRecording = matchedRecording,
            playbackState = playbackState,
            autoRecordEnabled = autoRecordCalls,
            language = language,
            onDismiss = {
                viewModel.stopRecordingPlayback()
                selectedLogForDetails = null
            },
            onCall = {
                viewModel.stopRecordingPlayback()
                viewModel.startCall(log.number, overrideSimSlot = log.simSlot)
                selectedLogForDetails = null
            },
            onSms = {
                viewModel.stopRecordingPlayback()
                viewModel.sendSms(context, log.number)
                selectedLogForDetails = null
            },
            onBlock = {
                viewModel.stopRecordingPlayback()
                viewModel.blockNumber(log.number, log.cachedName, "Blocked from recents")
                selectedLogForDetails = null
            },
            onDeleteLog = {
                viewModel.stopRecordingPlayback()
                viewModel.deleteCallLog(log.id)
                selectedLogForDetails = null
            },
            onTogglePlayPause = { rec -> viewModel.toggleRecordingPlayback(rec) },
            onSeekPlayback = { pos -> viewModel.seekRecordingPlayback(pos) },
            onRewind10s = { viewModel.skipRecordingPlaybackBy(-10_000L) },
            onForward10s = { viewModel.skipRecordingPlaybackBy(10_000L) },
            onCycleSpeed = { viewModel.cycleRecordingPlaybackSpeed() },
            onToggleSpeaker = { viewModel.toggleRecordingSpeaker() },
            onTogglePinRecording = { rec -> viewModel.toggleRecordingPin(rec) },
            onShareRecording = { rec -> viewModel.shareRecording(context, rec) },
            onDeleteRecording = { rec -> viewModel.deleteRecording(rec) },
            onOpenRecordingSettings = onOpenRecordingStorage?.let { openFn ->
                {
                    viewModel.stopRecordingPlayback()
                    selectedLogForDetails = null
                    openFn()
                }
            }
        )
    }

    // Clear confirmation dialog
    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            title = { Text(if (language == AppLanguage.BENGALI) "কল হিস্ট্রি মুছবেন?" else "Clear All Call Logs?") },
            text = {
                Text(if (language == AppLanguage.BENGALI) "সমস্ত কল হিস্ট্রি মুছে যাবে।" else "This will permanently delete all entries in your call history.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllLogs()
                        showClearConfirmDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SpamRed)
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showClearConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showCallLogRationaleDialog) {
        PermissionRationaleDialog(
            language = language,
            status = permissionStatus.copy(hasContacts = true),
            isPermanentlyDenied = isCallLogPermDenied,
            onGrantPermissions = {
                showCallLogRationaleDialog = false
                val missing = PermissionHelper.getMissingPermissions(context, callLogPermissions)
                if (missing.isNotEmpty()) {
                    PermissionHelper.markPermissionsPrompted(context, missing)
                    callLogPermissionLauncher.launch(missing.toTypedArray())
                }
            },
            onOpenSettings = {
                showCallLogRationaleDialog = false
                context.startActivity(PermissionHelper.createAppSettingsIntent(context))
            },
            onDismiss = { showCallLogRationaleDialog = false }
        )
    }
}
