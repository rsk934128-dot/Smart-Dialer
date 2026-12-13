package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CallRecordingEntity
import com.example.ui.components.RecordingStorageItemCard
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.CallGreen
import com.example.ui.theme.SpamRed
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.AppLanguage
import com.example.ui.viewmodel.DialerViewModel
import com.example.util.CallRecordingManager
import com.example.util.PermissionHelper
import com.example.util.RecordingAudioSource
import com.example.util.RecordingPlaybackState
import com.example.util.RecordingRetentionPolicy
import com.example.util.RecordingStorageStats

@Composable
fun CallRecordingStorageScreen(
    viewModel: DialerViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val autoRecord by viewModel.autoRecordCalls.collectAsState()
    val retentionPolicy by viewModel.recordingRetentionPolicy.collectAsState()
    val storageLimitMb by viewModel.recordingStorageLimitMb.collectAsState()
    val audioSource by viewModel.recordingAudioSource.collectAsState()
    val recordings by viewModel.recordings.collectAsState()
    val storageStats by viewModel.recordingStorageStats.collectAsState()
    val playbackState by viewModel.recordingPlaybackState.collectAsState()
    val language by viewModel.currentLanguage.collectAsState()

    val context = LocalContext.current
    var hasMicPermission by remember { mutableStateOf(PermissionHelper.hasRecordAudioPermission(context)) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            viewModel.setAutoRecordCalls(true)
            viewModel.showSnackbar(
                if (language == AppLanguage.BENGALI) "স্বয়ংক্রিয় কল রেকর্ডিং চালু হয়েছে"
                else "Automatic call recording enabled"
            )
        } else {
            viewModel.setAutoRecordCalls(false)
            viewModel.showSnackbar(
                if (language == AppLanguage.BENGALI) "কল রেকর্ডিংয়ের জন্য মাইক্রোফোন অনুমতি প্রয়োজন"
                else "Microphone permission is required for call recording"
            )
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopRecordingPlayback()
        }
    }

    CallRecordingStorageContent(
        autoRecord = autoRecord,
        hasMicPermission = hasMicPermission,
        retentionPolicy = retentionPolicy,
        storageLimitMb = storageLimitMb,
        audioSource = audioSource,
        recordings = recordings,
        storageStats = storageStats,
        playbackState = playbackState,
        language = language,
        onNavigateBack = onNavigateBack,
        onToggleAutoRecord = { desired ->
            if (!desired) {
                viewModel.setAutoRecordCalls(false)
            } else if (PermissionHelper.hasRecordAudioPermission(context)) {
                hasMicPermission = true
                viewModel.setAutoRecordCalls(true)
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        },
        onSelectAudioSource = { viewModel.setRecordingAudioSource(it) },
        onSelectStorageLimitMb = { viewModel.setRecordingStorageLimitMb(it) },
        onSelectRetentionPolicy = { viewModel.setRecordingRetentionPolicy(it) },
        onCleanupUnpinned = { viewModel.cleanupUnpinnedRecordings() },
        onDeleteAll = { viewModel.deleteAllRecordings() },
        onTogglePlayPause = { viewModel.toggleRecordingPlayback(it) },
        onSeekTo = { viewModel.seekRecordingPlayback(it) },
        onRewind10s = { viewModel.skipRecordingPlaybackBy(-10_000L) },
        onForward10s = { viewModel.skipRecordingPlaybackBy(10_000L) },
        onCycleSpeed = { viewModel.cycleRecordingPlaybackSpeed() },
        onToggleSpeaker = { viewModel.toggleRecordingSpeaker() },
        onTogglePin = { viewModel.toggleRecordingPin(it) },
        onShare = { viewModel.shareRecording(context, it) },
        onDeleteRecording = { viewModel.deleteRecording(it) },
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CallRecordingStorageContent(
    autoRecord: Boolean,
    hasMicPermission: Boolean,
    retentionPolicy: RecordingRetentionPolicy,
    storageLimitMb: Int,
    audioSource: RecordingAudioSource,
    recordings: List<CallRecordingEntity>,
    storageStats: RecordingStorageStats,
    playbackState: RecordingPlaybackState,
    language: AppLanguage,
    onNavigateBack: () -> Unit,
    onToggleAutoRecord: (Boolean) -> Unit,
    onSelectAudioSource: (RecordingAudioSource) -> Unit,
    onSelectStorageLimitMb: (Int) -> Unit,
    onSelectRetentionPolicy: (RecordingRetentionPolicy) -> Unit,
    onCleanupUnpinned: () -> Unit,
    onDeleteAll: () -> Unit,
    onTogglePlayPause: (CallRecordingEntity) -> Unit,
    onSeekTo: (Long) -> Unit,
    onRewind10s: () -> Unit,
    onForward10s: () -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onTogglePin: (CallRecordingEntity) -> Unit,
    onShare: (CallRecordingEntity) -> Unit,
    onDeleteRecording: (CallRecordingEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDeleteAllConfirm by remember { mutableStateOf(false) }

    BackHandler(enabled = true) {
        onNavigateBack()
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("call_recording_storage_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (language == AppLanguage.BENGALI)
                                "কল রেকর্ডিং ও স্টোরেজ"
                            else
                                "Call Recording & Storage",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (language == AppLanguage.BENGALI)
                                "স্বয়ংক্রিয় রেকর্ডিং ও ফাইল ম্যানেজার"
                            else
                                "Auto-record settings, retention & saved audio",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("btn_recording_storage_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    // Auto Call Recording Toggle Card
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_auto_record_settings"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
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
                                        .background(if (autoRecord) CallGreen.copy(alpha = 0.16f) else AccentBlue.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = "Auto Call Recording",
                                        tint = if (autoRecord) CallGreen else AccentBlue
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (language == AppLanguage.BENGALI)
                                            "স্বয়ংক্রিয় কল রেকর্ডিং"
                                        else
                                            "Automatic Call Recording",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = if (hasMicPermission) {
                                            "Record incoming & outgoing calls to private storage"
                                        } else {
                                            "Requires Microphone permission when enabled"
                                        },
                                        fontSize = 11.sp,
                                        color = if (hasMicPermission) MaterialTheme.colorScheme.onSurfaceVariant else WarningAmber
                                    )
                                }
                                Switch(
                                    checked = autoRecord,
                                    onCheckedChange = onToggleAutoRecord,
                                    modifier = Modifier.testTag("switch_storage_auto_record")
                                )
                            }

                            Text(
                                text = if (language == AppLanguage.BENGALI) "অডিও সোর্স" else "Audio Capture Source",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RecordingAudioSource.entries.forEach { src ->
                                    FilterChip(
                                        selected = audioSource == src,
                                        onClick = { onSelectAudioSource(src) },
                                        label = {
                                            Text(
                                                text = if (language == AppLanguage.BENGALI) src.labelBn else src.labelEn,
                                                fontSize = 12.sp
                                            )
                                        },
                                        modifier = Modifier.testTag("audio_source_${src.name}")
                                    )
                                }
                            }
                        }
                    }
                }

                // Storage Manager Quota & Cleanup Card
                item {
                    val usageColor = when {
                        storageStats.usageFraction >= 0.9f -> SpamRed
                        storageStats.usageFraction >= 0.75f -> WarningAmber
                        else -> AccentBlue
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("card_recording_storage_quota"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Storage,
                                        contentDescription = "Storage Manager",
                                        tint = usageColor
                                    )
                                    Column {
                                        Text(
                                            text = if (language == AppLanguage.BENGALI) "স্টোরেজ ব্যবহার" else "Storage Manager",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                        Text(
                                            text = "${CallRecordingManager.formatFileSize(storageStats.totalBytes)} / ${CallRecordingManager.formatFileSize(storageStats.maxLimitBytes)} used",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = usageColor.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = "${storageStats.totalFiles} files",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = usageColor,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            LinearProgressIndicator(
                                progress = { storageStats.usageFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp)),
                                color = usageColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )

                            Text(
                                text = "Pinned: ${storageStats.pinnedCount} • Freeable: ${CallRecordingManager.formatFileSize(storageStats.freeableBytes)} • Total audio: ${CallRecordingManager.formatDurationClock(storageStats.totalDurationSeconds)}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Text(
                                text = if (language == AppLanguage.BENGALI) "সর্বোচ্চ স্টোরেজ সীমা" else "Storage Quota Limit",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CallRecordingManager.STORAGE_LIMIT_OPTIONS_MB.forEach { limitMb ->
                                    val label = if (limitMb >= 1024) "1 GB" else "$limitMb MB"
                                    FilterChip(
                                        selected = storageLimitMb == limitMb,
                                        onClick = { onSelectStorageLimitMb(limitMb) },
                                        label = { Text(label, fontSize = 12.sp) },
                                        modifier = Modifier.testTag("storage_limit_$limitMb")
                                    )
                                }
                            }

                            Text(
                                text = if (language == AppLanguage.BENGALI) "অটো-ডিলিট সময়সীমা" else "Auto-Cleanup Retention",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RecordingRetentionPolicy.entries.forEach { policy ->
                                    FilterChip(
                                        selected = retentionPolicy == policy,
                                        onClick = { onSelectRetentionPolicy(policy) },
                                        label = {
                                            Text(
                                                text = if (language == AppLanguage.BENGALI) policy.labelBn else policy.labelEn,
                                                fontSize = 12.sp
                                            )
                                        },
                                        modifier = Modifier.testTag("retention_${policy.name}")
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onCleanupUnpinned,
                                    enabled = storageStats.unpinnedCount > 0,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("btn_cleanup_unpinned")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CleaningServices,
                                        contentDescription = "Clean Up Unpinned",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Clean Unpinned", fontSize = 12.sp)
                                }

                                Button(
                                    onClick = { showDeleteAllConfirm = true },
                                    enabled = recordings.isNotEmpty(),
                                    colors = ButtonDefaults.buttonColors(containerColor = SpamRed),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("btn_delete_all_recordings")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteForever,
                                        contentDescription = "Delete All Recordings",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Delete All", fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                // Saved Recordings List Header
                item {
                    Text(
                        text = if (language == AppLanguage.BENGALI)
                            "সংরক্ষিত রেকর্ডিং (${recordings.size})"
                        else
                            "SAVED CALL RECORDINGS (${recordings.size})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 1.sp
                    )
                }

                if (recordings.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("empty_recordings_state")
                        ) {
                            Text(
                                text = if (language == AppLanguage.BENGALI)
                                    "এখনও কোনো কল রেকর্ডিং সংরক্ষিত নেই। অটো-রেকর্ড চালু করলে কল রেকর্ড হবে।"
                                else
                                    "No call recordings saved yet. Enable Automatic Call Recording or tap Record during any call.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    items(recordings, key = { it.id }) { recording ->
                        RecordingStorageItemCard(
                            recording = recording,
                            playbackState = playbackState,
                            language = language,
                            onTogglePlayPause = { onTogglePlayPause(recording) },
                            onSeekTo = onSeekTo,
                            onRewind10s = onRewind10s,
                            onForward10s = onForward10s,
                            onCycleSpeed = onCycleSpeed,
                            onToggleSpeaker = onToggleSpeaker,
                            onTogglePin = { onTogglePin(recording) },
                            onShare = { onShare(recording) },
                            onDelete = { onDeleteRecording(recording) }
                        )
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }

    if (showDeleteAllConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAllConfirm = false },
            title = { Text("Delete All Call Recordings?", fontWeight = FontWeight.Bold) },
            text = {
                Text("This permanently deletes all ${recordings.size} saved recording files, including pinned calls.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAll()
                        showDeleteAllConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SpamRed),
                    modifier = Modifier.testTag("btn_confirm_delete_all_recordings")
                ) {
                    Text("Delete All")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteAllConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
