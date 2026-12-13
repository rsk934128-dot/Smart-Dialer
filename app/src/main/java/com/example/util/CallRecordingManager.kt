package com.example.util

import android.content.Context
import android.content.SharedPreferences
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import com.example.data.db.AppDao
import com.example.data.model.CallLogEntity
import com.example.data.model.CallRecordingEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.Locale
import kotlin.math.abs

enum class RecordingRetentionPolicy(
    val days: Int?,
    val labelEn: String,
    val labelBn: String
) {
    DAYS_7(7, "7 Days", "৭ দিন"),
    DAYS_30(30, "30 Days", "৩০ দিন"),
    DAYS_90(90, "90 Days", "৯০ দিন"),
    KEEP_FOREVER(null, "Keep Forever", "সর্বদা রাখুন")
}

enum class RecordingAudioSource(
    val labelEn: String,
    val labelBn: String
) {
    AUTO_VOICE_CALL("Auto (Voice Call)", "অটো (ভয়েস)"),
    MICROPHONE("Microphone", "মাইক্রোফোন")
}

data class RecordingStorageStats(
    val totalFiles: Int = 0,
    val totalBytes: Long = 0L,
    val pinnedCount: Int = 0,
    val pinnedBytes: Long = 0L,
    val totalDurationSeconds: Long = 0L,
    val maxLimitBytes: Long = 250L * 1024L * 1024L
) {
    val unpinnedCount: Int
        get() = (totalFiles - pinnedCount).coerceAtLeast(0)

    val freeableBytes: Long
        get() = (totalBytes - pinnedBytes).coerceAtLeast(0L)

    val usageFraction: Float
        get() = if (maxLimitBytes <= 0L) 0f
        else (totalBytes.toFloat() / maxLimitBytes.toFloat()).coerceIn(0f, 1f)
}

sealed class RecordingStartResult {
    data class Started(val filePath: String) : RecordingStartResult()
    data object PermissionMissing : RecordingStartResult()
    data class Failed(val reason: String) : RecordingStartResult()
}

class CallRecordingManager(context: Context) {

    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _autoRecordCalls = MutableStateFlow(
        prefs.getBoolean(KEY_AUTO_RECORD_CALLS, false)
    )
    val autoRecordCalls: StateFlow<Boolean> = _autoRecordCalls.asStateFlow()

    private val _retentionPolicy = MutableStateFlow(loadRetentionPolicy())
    val retentionPolicy: StateFlow<RecordingRetentionPolicy> = _retentionPolicy.asStateFlow()

    private val _maxStorageLimitMb = MutableStateFlow(
        prefs.getInt(KEY_MAX_STORAGE_MB, DEFAULT_STORAGE_LIMIT_MB).coerceIn(50, 4096)
    )
    val maxStorageLimitMb: StateFlow<Int> = _maxStorageLimitMb.asStateFlow()

    private val _audioSource = MutableStateFlow(loadAudioSource())
    val audioSource: StateFlow<RecordingAudioSource> = _audioSource.asStateFlow()

    private val _isRecordingNow = MutableStateFlow(false)
    val isRecordingNow: StateFlow<Boolean> = _isRecordingNow.asStateFlow()

    private val _activeRecordingNumber = MutableStateFlow("")
    val activeRecordingNumber: StateFlow<String> = _activeRecordingNumber.asStateFlow()

    private var mediaRecorder: MediaRecorder? = null
    private var activeFile: File? = null
    private var activeContactName: String = ""
    private var activeStartedAtMillis: Long = 0L

    fun getRecordingsDirectory(): File {
        return File(appContext.filesDir, RECORDINGS_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
    }

    fun isAutoRecordEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_RECORD_CALLS, false)

    fun setAutoRecordCalls(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_RECORD_CALLS, enabled).apply()
        _autoRecordCalls.value = enabled
    }

    fun setRetentionPolicy(policy: RecordingRetentionPolicy) {
        prefs.edit().putString(KEY_RETENTION_POLICY, policy.name).apply()
        _retentionPolicy.value = policy
    }

    fun setMaxStorageLimitMb(limitMb: Int) {
        val safeMb = limitMb.coerceIn(50, 4096)
        prefs.edit().putInt(KEY_MAX_STORAGE_MB, safeMb).apply()
        _maxStorageLimitMb.value = safeMb
    }

    fun setAudioSource(source: RecordingAudioSource) {
        prefs.edit().putString(KEY_AUDIO_SOURCE, source.name).apply()
        _audioSource.value = source
    }

    fun startRecording(phoneNumber: String, contactName: String = ""): RecordingStartResult {
        if (!PermissionHelper.hasRecordAudioPermission(appContext)) {
            return RecordingStartResult.PermissionMissing
        }
        if (_isRecordingNow.value) {
            return activeFile?.absolutePath?.let { RecordingStartResult.Started(it) }
                ?: RecordingStartResult.Failed("Recording already active")
        }

        val now = System.currentTimeMillis()
        val safeDigits = phoneNumber.filter { it.isDigit() }.ifBlank { "unknown" }.takeLast(12)
        val outFile = File(getRecordingsDirectory(), "rec_${now}_${safeDigits}.m4a")

        val preferredSource = when (_audioSource.value) {
            RecordingAudioSource.AUTO_VOICE_CALL -> MediaRecorder.AudioSource.VOICE_COMMUNICATION
            RecordingAudioSource.MICROPHONE -> MediaRecorder.AudioSource.MIC
        }

        val candidateSources = if (preferredSource == MediaRecorder.AudioSource.VOICE_COMMUNICATION) {
            listOf(MediaRecorder.AudioSource.VOICE_COMMUNICATION, MediaRecorder.AudioSource.MIC)
        } else {
            listOf(MediaRecorder.AudioSource.MIC)
        }

        var lastError: Exception? = null
        for (source in candidateSources) {
            var recorder: MediaRecorder? = null
            try {
                recorder = createMediaRecorder()
                recorder.setAudioSource(source)
                recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                recorder.setAudioEncodingBitRate(128_000)
                recorder.setAudioSamplingRate(44_100)
                recorder.setOutputFile(outFile.absolutePath)
                recorder.prepare()
                recorder.start()

                mediaRecorder = recorder
                activeFile = outFile
                activeContactName = contactName
                activeStartedAtMillis = now
                _activeRecordingNumber.value = phoneNumber
                _isRecordingNow.value = true
                return RecordingStartResult.Started(outFile.absolutePath)
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "MediaRecorder failed for source=$source", e)
                try {
                    recorder?.reset()
                    recorder?.release()
                } catch (_: Exception) {
                }
            }
        }

        if (outFile.exists()) {
            outFile.delete()
        }
        _isRecordingNow.value = false
        _activeRecordingNumber.value = ""
        return RecordingStartResult.Failed(
            lastError?.localizedMessage ?: "Audio capture unavailable on this device"
        )
    }

    fun stopRecording(
        fallbackDurationSeconds: Long = 0L,
        callLogId: Long? = null
    ): CallRecordingEntity? {
        val file = activeFile
        val number = _activeRecordingNumber.value
        val name = activeContactName
        val startedAt = activeStartedAtMillis

        val recorder = mediaRecorder
        mediaRecorder = null
        activeFile = null
        activeContactName = ""
        activeStartedAtMillis = 0L
        _activeRecordingNumber.value = ""
        _isRecordingNow.value = false

        if (recorder != null) {
            try {
                recorder.stop()
            } catch (e: Exception) {
                Log.w(TAG, "MediaRecorder stop threw (recording may be too short)", e)
            } finally {
                try {
                    recorder.reset()
                    recorder.release()
                } catch (_: Exception) {
                }
            }
        }

        if (file == null || !file.exists() || file.length() <= 0L) {
            file?.delete()
            return null
        }

        val elapsedSeconds = ((System.currentTimeMillis() - startedAt) / 1000L).coerceAtLeast(1L)
        val duration = if (fallbackDurationSeconds > 0L) fallbackDurationSeconds else elapsedSeconds

        return CallRecordingEntity(
            callLogId = callLogId,
            phoneNumber = number,
            contactName = name,
            fileName = file.name,
            filePath = file.absolutePath,
            timestamp = if (startedAt > 0L) startedAt else System.currentTimeMillis(),
            durationSeconds = duration,
            fileSizeBytes = file.length(),
            isPinned = false
        )
    }

    suspend fun enforceRetentionAndQuota(
        appDao: AppDao,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val snapshot = appDao.getAllRecordingsSnapshot()
        var deletedCount = 0
        val remaining = mutableListOf<CallRecordingEntity>()
        val retentionDays = _retentionPolicy.value.days
        val cutoffMillis = retentionDays?.let { nowMillis - it * MILLIS_PER_DAY }

        for (rec in snapshot) {
            val expired = cutoffMillis != null && !rec.isPinned && rec.timestamp < cutoffMillis
            if (expired) {
                deleteFileSafely(rec.filePath)
                appDao.deleteRecordingById(rec.id)
                deletedCount++
            } else {
                remaining.add(rec)
            }
        }

        val limitBytes = _maxStorageLimitMb.value.toLong() * 1024L * 1024L
        var totalBytes = remaining.sumOf { resolveActualSize(it) }
        if (totalBytes > limitBytes) {
            val oldestUnpinned = remaining
                .filter { !it.isPinned }
                .sortedBy { it.timestamp }
            for (rec in oldestUnpinned) {
                if (totalBytes <= limitBytes) break
                val size = resolveActualSize(rec)
                deleteFileSafely(rec.filePath)
                appDao.deleteRecordingById(rec.id)
                totalBytes = (totalBytes - size).coerceAtLeast(0L)
                deletedCount++
            }
        }

        return deletedCount
    }

    suspend fun deleteSingleRecording(
        recording: CallRecordingEntity,
        appDao: AppDao
    ) {
        deleteFileSafely(recording.filePath)
        appDao.deleteRecordingById(recording.id)
    }

    suspend fun deleteAllUnpinned(appDao: AppDao): Int {
        val snapshot = appDao.getAllRecordingsSnapshot()
        val unpinned = snapshot.filter { !it.isPinned }
        unpinned.forEach { deleteFileSafely(it.filePath) }
        appDao.deleteUnpinnedRecordings()
        return unpinned.size
    }

    suspend fun deleteAllRecordings(appDao: AppDao): Int {
        val snapshot = appDao.getAllRecordingsSnapshot()
        snapshot.forEach { deleteFileSafely(it.filePath) }
        appDao.deleteAllRecordings()
        getRecordingsDirectory().listFiles()?.forEach { it.delete() }
        return snapshot.size
    }

    @Suppress("DEPRECATION")
    private fun createMediaRecorder(): MediaRecorder {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(appContext)
        } else {
            MediaRecorder()
        }
    }

    private fun loadRetentionPolicy(): RecordingRetentionPolicy {
        val raw = prefs.getString(KEY_RETENTION_POLICY, RecordingRetentionPolicy.DAYS_30.name)
        return RecordingRetentionPolicy.entries.firstOrNull { it.name == raw }
            ?: RecordingRetentionPolicy.DAYS_30
    }

    private fun loadAudioSource(): RecordingAudioSource {
        val raw = prefs.getString(KEY_AUDIO_SOURCE, RecordingAudioSource.AUTO_VOICE_CALL.name)
        return RecordingAudioSource.entries.firstOrNull { it.name == raw }
            ?: RecordingAudioSource.AUTO_VOICE_CALL
    }

    companion object {
        private const val TAG = "CallRecordingManager"
        private const val PREFS_NAME = "call_recording_prefs"
        private const val RECORDINGS_DIR_NAME = "call_recordings"
        private const val KEY_AUTO_RECORD_CALLS = "auto_record_calls"
        private const val KEY_RETENTION_POLICY = "retention_policy"
        private const val KEY_MAX_STORAGE_MB = "max_storage_limit_mb"
        private const val KEY_AUDIO_SOURCE = "audio_source"
        private const val DEFAULT_STORAGE_LIMIT_MB = 250
        private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L

        val STORAGE_LIMIT_OPTIONS_MB = listOf(100, 250, 500, 1024)

        fun resolveActualSize(rec: CallRecordingEntity): Long {
            val file = File(rec.filePath)
            return if (file.exists()) file.length() else rec.fileSizeBytes.coerceAtLeast(0L)
        }

        fun deleteFileSafely(path: String): Boolean {
            if (path.isBlank()) return false
            return try {
                val f = File(path)
                !f.exists() || f.delete()
            } catch (_: Exception) {
                false
            }
        }

        fun computeStorageStats(
            recordings: List<CallRecordingEntity>,
            limitMb: Int
        ): RecordingStorageStats {
            var totalBytes = 0L
            var pinnedBytes = 0L
            var pinnedCount = 0
            var totalDuration = 0L

            recordings.forEach { rec ->
                val size = resolveActualSize(rec)
                totalBytes += size
                totalDuration += rec.durationSeconds.coerceAtLeast(0L)
                if (rec.isPinned) {
                    pinnedCount++
                    pinnedBytes += size
                }
            }

            return RecordingStorageStats(
                totalFiles = recordings.size,
                totalBytes = totalBytes,
                pinnedCount = pinnedCount,
                pinnedBytes = pinnedBytes,
                totalDurationSeconds = totalDuration,
                maxLimitBytes = limitMb.coerceAtLeast(50).toLong() * 1024L * 1024L
            )
        }

        fun findMatchingRecording(
            callLog: CallLogEntity,
            recordings: List<CallRecordingEntity>
        ): CallRecordingEntity? {
            if (recordings.isEmpty()) return null
            recordings.firstOrNull { it.callLogId != null && it.callLogId == callLog.id }
                ?.let { return it }

            val logDigits = callLog.number.filter { it.isDigit() }.takeLast(10)
            if (logDigits.isEmpty()) return null

            return recordings
                .filter { rec ->
                    val recDigits = rec.phoneNumber.filter { it.isDigit() }.takeLast(10)
                    recDigits == logDigits && abs(rec.timestamp - callLog.timestamp) <= 180_000L
                }
                .minByOrNull { abs(it.timestamp - callLog.timestamp) }
        }

        fun formatFileSize(bytes: Long): String {
            val safe = bytes.coerceAtLeast(0L)
            return when {
                safe >= 1024L * 1024L * 1024L -> String.format(
                    Locale.ENGLISH,
                    "%.2f GB",
                    safe / (1024.0 * 1024.0 * 1024.0)
                )
                safe >= 1024L * 1024L -> String.format(
                    Locale.ENGLISH,
                    "%.1f MB",
                    safe / (1024.0 * 1024.0)
                )
                safe >= 1024L -> "${safe / 1024L} KB"
                else -> "$safe B"
            }
        }

        fun formatDurationClock(seconds: Long): String {
            val safe = seconds.coerceAtLeast(0L)
            val mins = safe / 60L
            val secs = safe % 60L
            return String.format(Locale.ENGLISH, "%02d:%02d", mins, secs)
        }
    }
}
