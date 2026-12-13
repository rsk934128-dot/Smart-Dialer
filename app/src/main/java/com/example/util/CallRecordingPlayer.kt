package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.util.Log
import com.example.data.model.CallRecordingEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class RecordingPlaybackState(
    val activeRecordingId: Long? = null,
    val activeFilePath: String? = null,
    val isPlaying: Boolean = false,
    val currentPositionMs: Long = 0L,
    val totalDurationMs: Long = 0L,
    val playbackSpeed: Float = 1.0f,
    val useSpeakerphone: Boolean = true,
    val errorMessage: String? = null
) {
    val progressFraction: Float
        get() = if (totalDurationMs <= 0L) 0f
        else (currentPositionMs.toFloat() / totalDurationMs.toFloat()).coerceIn(0f, 1f)
}

class CallRecordingPlayer(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val _playbackState = MutableStateFlow(RecordingPlaybackState())
    val playbackState: StateFlow<RecordingPlaybackState> = _playbackState.asStateFlow()

    private var mediaPlayer: MediaPlayer? = null
    private var progressTickerJob: Job? = null

    fun togglePlayPause(recording: CallRecordingEntity, scope: CoroutineScope) {
        val current = _playbackState.value
        if (current.activeRecordingId == recording.id && mediaPlayer != null) {
            if (current.isPlaying) {
                pause()
            } else {
                resume(scope)
            }
            return
        }

        startPlayback(recording, scope)
    }

    private fun startPlayback(recording: CallRecordingEntity, scope: CoroutineScope) {
        stop()

        val file = File(recording.filePath)
        if (!file.exists() || file.length() <= 0L) {
            _playbackState.value = RecordingPlaybackState(
                activeRecordingId = recording.id,
                activeFilePath = recording.filePath,
                totalDurationMs = (recording.durationSeconds * 1000L).coerceAtLeast(0L),
                playbackSpeed = _playbackState.value.playbackSpeed,
                useSpeakerphone = _playbackState.value.useSpeakerphone,
                errorMessage = "Recording audio file not found on device."
            )
            return
        }

        try {
            val useSpeaker = _playbackState.value.useSpeakerphone
            val speed = _playbackState.value.playbackSpeed

            val player = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(
                            if (useSpeaker) AudioAttributes.USAGE_MEDIA
                            else AudioAttributes.USAGE_VOICE_COMMUNICATION
                        )
                        .build()
                )
                setDataSource(file.absolutePath)
                prepare()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    try {
                        playbackParams = playbackParams.setSpeed(speed)
                    } catch (_: Exception) {
                    }
                }
                setOnCompletionListener {
                    progressTickerJob?.cancel()
                    _playbackState.value = _playbackState.value.copy(
                        isPlaying = false,
                        currentPositionMs = 0L
                    )
                }
                start()
            }

            applyAudioRouting(useSpeaker)
            mediaPlayer = player

            val durationMs = player.duration.toLong()
                .takeIf { it > 0L }
                ?: (recording.durationSeconds * 1000L).coerceAtLeast(1000L)

            _playbackState.value = RecordingPlaybackState(
                activeRecordingId = recording.id,
                activeFilePath = recording.filePath,
                isPlaying = true,
                currentPositionMs = 0L,
                totalDurationMs = durationMs,
                playbackSpeed = speed,
                useSpeakerphone = useSpeaker,
                errorMessage = null
            )

            startProgressTicker(scope)
        } catch (e: Exception) {
            Log.e(TAG, "Unable to play call recording ${recording.fileName}", e)
            stop()
            _playbackState.value = _playbackState.value.copy(
                activeRecordingId = recording.id,
                activeFilePath = recording.filePath,
                isPlaying = false,
                errorMessage = "Unable to decode audio file: ${e.localizedMessage ?: "Unsupported format"}"
            )
        }
    }

    fun pause() {
        try {
            mediaPlayer?.takeIf { it.isPlaying }?.pause()
        } catch (_: Exception) {
        }
        progressTickerJob?.cancel()
        _playbackState.value = _playbackState.value.copy(isPlaying = false)
    }

    private fun resume(scope: CoroutineScope) {
        val player = mediaPlayer ?: return
        try {
            player.start()
            _playbackState.value = _playbackState.value.copy(isPlaying = true, errorMessage = null)
            startProgressTicker(scope)
        } catch (e: Exception) {
            _playbackState.value = _playbackState.value.copy(
                isPlaying = false,
                errorMessage = e.localizedMessage ?: "Failed to resume playback"
            )
        }
    }

    fun seekTo(positionMs: Long) {
        val total = _playbackState.value.totalDurationMs.coerceAtLeast(0L)
        val clamped = positionMs.coerceIn(0L, total)
        try {
            mediaPlayer?.seekTo(clamped.toInt())
        } catch (_: Exception) {
        }
        _playbackState.value = _playbackState.value.copy(currentPositionMs = clamped)
    }

    fun skipBy(deltaMs: Long) {
        seekTo(_playbackState.value.currentPositionMs + deltaMs)
    }

    fun cyclePlaybackSpeed() {
        val nextSpeed = when (_playbackState.value.playbackSpeed) {
            1.0f -> 1.25f
            1.25f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            try {
                mediaPlayer?.let { player ->
                    val wasPlaying = player.isPlaying
                    player.playbackParams = player.playbackParams.setSpeed(nextSpeed)
                    if (!wasPlaying && player.isPlaying) {
                        player.pause()
                    }
                }
            } catch (_: Exception) {
            }
        }
        _playbackState.value = _playbackState.value.copy(playbackSpeed = nextSpeed)
    }

    fun toggleAudioOutput() {
        val nextSpeaker = !_playbackState.value.useSpeakerphone
        applyAudioRouting(nextSpeaker)
        _playbackState.value = _playbackState.value.copy(useSpeakerphone = nextSpeaker)
    }

    fun stop() {
        progressTickerJob?.cancel()
        progressTickerJob = null
        try {
            mediaPlayer?.apply {
                if (isPlaying) stop()
                reset()
                release()
            }
        } catch (_: Exception) {
        }
        mediaPlayer = null
        _playbackState.value = RecordingPlaybackState(
            playbackSpeed = _playbackState.value.playbackSpeed,
            useSpeakerphone = _playbackState.value.useSpeakerphone
        )
    }

    private fun startProgressTicker(scope: CoroutineScope) {
        progressTickerJob?.cancel()
        progressTickerJob = scope.launch {
            while (isActive) {
                val player = mediaPlayer ?: break
                val pos = try {
                    player.currentPosition.toLong()
                } catch (_: Exception) {
                    _playbackState.value.currentPositionMs
                }
                _playbackState.value = _playbackState.value.copy(
                    currentPositionMs = pos.coerceAtLeast(0L)
                )
                delay(250L)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun applyAudioRouting(useSpeaker: Boolean) {
        try {
            audioManager?.let { am ->
                am.mode = if (useSpeaker) AudioManager.MODE_NORMAL else AudioManager.MODE_IN_COMMUNICATION
                am.isSpeakerphoneOn = useSpeaker
            }
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val TAG = "CallRecordingPlayer"
    }
}
