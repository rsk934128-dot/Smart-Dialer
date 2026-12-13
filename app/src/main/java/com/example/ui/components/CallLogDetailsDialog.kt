package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CallLogEntity
import com.example.data.model.CallRecordingEntity
import com.example.ui.theme.CallGreen
import com.example.ui.theme.SpamRed
import com.example.ui.viewmodel.AppLanguage
import com.example.util.RecordingPlaybackState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CallLogDetailsDialog(
    log: CallLogEntity,
    matchedRecording: CallRecordingEntity?,
    playbackState: RecordingPlaybackState,
    autoRecordEnabled: Boolean,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onCall: () -> Unit,
    onSms: () -> Unit,
    onBlock: () -> Unit,
    onDeleteLog: () -> Unit,
    onTogglePlayPause: (CallRecordingEntity) -> Unit,
    onSeekPlayback: (Long) -> Unit,
    onRewind10s: () -> Unit,
    onForward10s: () -> Unit,
    onCycleSpeed: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onTogglePinRecording: (CallRecordingEntity) -> Unit,
    onShareRecording: (CallRecordingEntity) -> Unit,
    onDeleteRecording: (CallRecordingEntity) -> Unit,
    onOpenRecordingSettings: (() -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("dialog_call_log_details"),
        title = {
            Text(
                text = if (log.cachedName.isNotBlank()) log.cachedName else log.number,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Number: ${log.number}", fontSize = 14.sp)
                Text("Type: ${log.type.name} • SIM ${log.simSlot}", fontSize = 14.sp)
                Text(
                    text = "Time: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(log.timestamp))}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (log.durationSeconds > 0) {
                    Text("Duration: ${log.durationSeconds} seconds", fontSize = 13.sp)
                }
                if (log.carrier.isNotBlank()) {
                    Text(
                        text = "Operator: ${log.carrier}",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (log.isSpam) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = SpamRed.copy(alpha = 0.15f),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = "Reported as: ${log.spamCategory}",
                            color = SpamRed,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                // Call Recording Playback Section
                if (matchedRecording != null) {
                    CallRecordingPlaybackCard(
                        recording = matchedRecording,
                        playbackState = playbackState,
                        language = language,
                        onTogglePlayPause = { onTogglePlayPause(matchedRecording) },
                        onSeekTo = onSeekPlayback,
                        onRewind10s = onRewind10s,
                        onForward10s = onForward10s,
                        onCycleSpeed = onCycleSpeed,
                        onToggleSpeaker = onToggleSpeaker,
                        onTogglePin = { onTogglePinRecording(matchedRecording) },
                        onShare = { onShareRecording(matchedRecording) },
                        onDelete = { onDeleteRecording(matchedRecording) }
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("call_details_no_recording")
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.GraphicEq,
                                    contentDescription = "No Recording",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = if (language == AppLanguage.BENGALI)
                                            "কোনো কল রেকর্ডিং নেই"
                                        else
                                            "No recording for this call",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (autoRecordEnabled) {
                                            if (language == AppLanguage.BENGALI) "অটো-রেকর্ডিং চালু আছে" else "Auto-record is ON"
                                        } else {
                                            if (language == AppLanguage.BENGALI) "অটো-রেকর্ডিং বন্ধ আছে" else "Auto-record is OFF"
                                        },
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (onOpenRecordingSettings != null) {
                                TextButton(
                                    onClick = onOpenRecordingSettings,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("btn_details_open_recording_settings")
                                ) {
                                    Text(
                                        text = if (language == AppLanguage.BENGALI) "সেটিংস" else "Settings",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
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
                    Text("Call (SIM ${log.simSlot})")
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
                OutlinedButton(
                    onClick = onBlock,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SpamRed)
                ) {
                    Icon(Icons.Default.Block, contentDescription = "Block", modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Block")
                }

                IconButton(onClick = onDeleteLog) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete Call Log", tint = SpamRed)
                }
            }
        }
    )
}
