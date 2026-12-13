package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppDatabase
import com.example.data.model.CallLogEntity
import com.example.data.model.CallRecordingEntity
import com.example.data.model.CallType
import com.example.ui.components.CallRecordingPlaybackCard
import com.example.ui.screens.CallRecordingStorageContent
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppLanguage
import com.example.util.CallRecordingManager
import com.example.util.CallRecordingPlayer
import com.example.util.RecordingAudioSource
import com.example.util.RecordingPlaybackState
import com.example.util.RecordingRetentionPolicy
import com.example.util.RecordingStartResult
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class CallRecordingRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var recordingManager: CallRecordingManager

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("call_recording_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        recordingManager = CallRecordingManager(context)
        recordingManager.getRecordingsDirectory().listFiles()?.forEach { it.delete() }
    }

    @After
    fun tearDown() {
        recordingManager.getRecordingsDirectory().listFiles()?.forEach { it.delete() }
        db.close()
    }

    @Test
    fun recordingSettingsPersistAndStartRecordingRequiresMicPermission() {
        assertFalse(recordingManager.autoRecordCalls.value)
        assertEquals(RecordingRetentionPolicy.DAYS_30, recordingManager.retentionPolicy.value)
        assertEquals(250, recordingManager.maxStorageLimitMb.value)
        assertEquals(RecordingAudioSource.AUTO_VOICE_CALL, recordingManager.audioSource.value)

        recordingManager.setAutoRecordCalls(true)
        recordingManager.setRetentionPolicy(RecordingRetentionPolicy.DAYS_7)
        recordingManager.setMaxStorageLimitMb(500)
        recordingManager.setAudioSource(RecordingAudioSource.MICROPHONE)

        val reloaded = CallRecordingManager(context)
        assertTrue(reloaded.isAutoRecordEnabled())
        assertEquals(RecordingRetentionPolicy.DAYS_7, reloaded.retentionPolicy.value)
        assertEquals(500, reloaded.maxStorageLimitMb.value)
        assertEquals(RecordingAudioSource.MICROPHONE, reloaded.audioSource.value)

        // Robolectric starts without RECORD_AUDIO granted by default
        val result = reloaded.startRecording("+8801712345678", "Sheikh Farid")
        assertTrue(result is RecordingStartResult.PermissionMissing)
    }

    @Test
    fun matchRecordingAndComputeStatsWorkAccurately() {
        val dir = recordingManager.getRecordingsDirectory()
        val file1 = File(dir, "rec_1.m4a").apply { writeBytes(ByteArray(2048)) }
        val file2 = File(dir, "rec_2.m4a").apply { writeBytes(ByteArray(4096)) }

        val rec1 = CallRecordingEntity(
            id = 10L,
            callLogId = 101L,
            phoneNumber = "+880 1712-345678",
            contactName = "Sheikh Farid",
            fileName = file1.name,
            filePath = file1.absolutePath,
            timestamp = 1_700_000_000_000L,
            durationSeconds = 45L,
            fileSizeBytes = file1.length(),
            isPinned = true
        )
        val rec2 = CallRecordingEntity(
            id = 11L,
            callLogId = null,
            phoneNumber = "01911223344",
            contactName = "Rubel Sheikh",
            fileName = file2.name,
            filePath = file2.absolutePath,
            timestamp = 1_700_000_050_000L,
            durationSeconds = 85L,
            fileSizeBytes = file2.length(),
            isPinned = false
        )

        val matchedById = CallRecordingManager.findMatchingRecording(
            CallLogEntity(
                id = 101L,
                number = "+880 1712-345678",
                type = CallType.INCOMING,
                timestamp = 1_700_000_999_000L
            ),
            listOf(rec1, rec2)
        )
        assertEquals(10L, matchedById?.id)

        val matchedByNumberAndWindow = CallRecordingManager.findMatchingRecording(
            CallLogEntity(
                id = 202L,
                number = "+8801911-223344",
                type = CallType.OUTGOING,
                timestamp = 1_700_000_090_000L // within 180s window
            ),
            listOf(rec1, rec2)
        )
        assertEquals(11L, matchedByNumberAndWindow?.id)

        val outOfWindow = CallRecordingManager.findMatchingRecording(
            CallLogEntity(
                id = 203L,
                number = "+8801911-223344",
                type = CallType.OUTGOING,
                timestamp = 1_700_000_500_000L // outside 180s window
            ),
            listOf(rec1, rec2)
        )
        assertNull(outOfWindow)

        val stats = CallRecordingManager.computeStorageStats(listOf(rec1, rec2), limitMb = 100)
        assertEquals(2, stats.totalFiles)
        assertEquals(6144L, stats.totalBytes)
        assertEquals(1, stats.pinnedCount)
        assertEquals(2048L, stats.pinnedBytes)
        assertEquals(1, stats.unpinnedCount)
        assertEquals(4096L, stats.freeableBytes)
        assertEquals(130L, stats.totalDurationSeconds)
    }

    @Test
    fun retentionPolicyAndDeleteUnpinnedPreservePinnedFiles() = runBlocking {
        val dao = db.appDao()
        val dir = recordingManager.getRecordingsDirectory()
        val now = 1_750_000_000_000L
        val tenDaysAgo = now - 10L * 24L * 60L * 60L * 1000L
        val oneDayAgo = now - 1L * 24L * 60L * 60L * 1000L

        val expiredUnpinnedFile = File(dir, "expired_unpinned.m4a").apply { writeBytes(ByteArray(512)) }
        val expiredPinnedFile = File(dir, "expired_pinned.m4a").apply { writeBytes(ByteArray(512)) }
        val recentUnpinnedFile = File(dir, "recent_unpinned.m4a").apply { writeBytes(ByteArray(512)) }

        dao.insertRecording(
            CallRecordingEntity(
                phoneNumber = "01711111111",
                fileName = expiredUnpinnedFile.name,
                filePath = expiredUnpinnedFile.absolutePath,
                timestamp = tenDaysAgo,
                durationSeconds = 20L,
                fileSizeBytes = 512L,
                isPinned = false
            )
        )
        dao.insertRecording(
            CallRecordingEntity(
                phoneNumber = "01722222222",
                fileName = expiredPinnedFile.name,
                filePath = expiredPinnedFile.absolutePath,
                timestamp = tenDaysAgo,
                durationSeconds = 40L,
                fileSizeBytes = 512L,
                isPinned = true
            )
        )
        dao.insertRecording(
            CallRecordingEntity(
                phoneNumber = "01733333333",
                fileName = recentUnpinnedFile.name,
                filePath = recentUnpinnedFile.absolutePath,
                timestamp = oneDayAgo,
                durationSeconds = 30L,
                fileSizeBytes = 512L,
                isPinned = false
            )
        )

        recordingManager.setRetentionPolicy(RecordingRetentionPolicy.DAYS_7)
        val prunedCount = recordingManager.enforceRetentionAndQuota(dao, nowMillis = now)
        assertEquals(1, prunedCount)
        assertFalse(expiredUnpinnedFile.exists())
        assertTrue(expiredPinnedFile.exists())
        assertTrue(recentUnpinnedFile.exists())

        val afterPolicy = dao.getAllRecordingsSnapshot()
        assertEquals(2, afterPolicy.size)

        val cleanedUnpinned = recordingManager.deleteAllUnpinned(dao)
        assertEquals(1, cleanedUnpinned)
        assertFalse(recentUnpinnedFile.exists())
        assertTrue(expiredPinnedFile.exists())

        val remaining = dao.getAllRecordingsSnapshot()
        assertEquals(1, remaining.size)
        assertTrue(remaining.first().isPinned)
    }

    @Test
    fun migration3To4CreatesCallRecordingsTableCleanly() {
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE IF NOT EXISTS contacts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, phoneNumber TEXT NOT NULL)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val sqliteDb = helper.writableDatabase
        AppDatabase.MIGRATION_3_4.migrate(sqliteDb)

        sqliteDb.execSQL(
            """
            INSERT INTO call_recordings (callLogId, phoneNumber, contactName, fileName, filePath, timestamp, durationSeconds, fileSizeBytes, isPinned)
            VALUES (1, '01712345678', 'Test', 'rec.m4a', '/tmp/rec.m4a', 1700000000000, 12, 1024, 1)
            """.trimIndent()
        )
        sqliteDb.query("SELECT COUNT(*) FROM call_recordings").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }
        helper.close()
    }

    @Test
    fun playbackEngineHandlesMissingFilesAndCyclesSpeedAndSpeaker() = runBlocking {
        val player = CallRecordingPlayer(context)
        val missingRec = CallRecordingEntity(
            id = 55L,
            phoneNumber = "01712345678",
            fileName = "missing.m4a",
            filePath = File(recordingManager.getRecordingsDirectory(), "does_not_exist.m4a").absolutePath,
            durationSeconds = 30L,
            fileSizeBytes = 0L
        )

        player.togglePlayPause(missingRec, this)
        val missingState = player.playbackState.value
        assertFalse(missingState.isPlaying)
        assertNotNull(missingState.errorMessage)

        assertEquals(1.0f, player.playbackState.value.playbackSpeed)
        player.cyclePlaybackSpeed()
        assertEquals(1.25f, player.playbackState.value.playbackSpeed)
        player.cyclePlaybackSpeed()
        assertEquals(1.5f, player.playbackState.value.playbackSpeed)
        player.cyclePlaybackSpeed()
        assertEquals(2.0f, player.playbackState.value.playbackSpeed)
        player.cyclePlaybackSpeed()
        assertEquals(1.0f, player.playbackState.value.playbackSpeed)

        assertTrue(player.playbackState.value.useSpeakerphone)
        player.toggleAudioOutput()
        assertFalse(player.playbackState.value.useSpeakerphone)

        player.stop()
    }

    @Test
    fun storageManagerScreenTogglesSettingsUpdatesQuotaAndListsRecordings() {
        val sampleRecording = CallRecordingEntity(
            id = 7L,
            phoneNumber = "+880 1712-345678",
            contactName = "Sheikh Farid",
            fileName = "rec_sample.m4a",
            filePath = "/tmp/nonexistent.m4a",
            timestamp = 1_750_000_000_000L,
            durationSeconds = 95L,
            fileSizeBytes = 153_600L,
            isPinned = false
        )

        var lastLimitSelected = 250
        var lastRetentionSelected = RecordingRetentionPolicy.DAYS_30
        var cleanupClicked = false

        composeTestRule.setContent {
            MyApplicationTheme {
                var autoRecord by remember { mutableStateOf(false) }
                var limitMb by remember { mutableStateOf(250) }
                var policy by remember { mutableStateOf(RecordingRetentionPolicy.DAYS_30) }
                var items by remember { mutableStateOf(listOf(sampleRecording)) }

                CallRecordingStorageContent(
                    autoRecord = autoRecord,
                    hasMicPermission = true,
                    retentionPolicy = policy,
                    storageLimitMb = limitMb,
                    audioSource = RecordingAudioSource.AUTO_VOICE_CALL,
                    recordings = items,
                    storageStats = CallRecordingManager.computeStorageStats(items, limitMb),
                    playbackState = RecordingPlaybackState(),
                    language = AppLanguage.ENGLISH,
                    onNavigateBack = {},
                    onToggleAutoRecord = { autoRecord = it },
                    onSelectAudioSource = {},
                    onSelectStorageLimitMb = {
                        limitMb = it
                        lastLimitSelected = it
                    },
                    onSelectRetentionPolicy = {
                        policy = it
                        lastRetentionSelected = it
                    },
                    onCleanupUnpinned = {
                        cleanupClicked = true
                        items = emptyList()
                    },
                    onDeleteAll = {},
                    onTogglePlayPause = {},
                    onSeekTo = {},
                    onRewind10s = {},
                    onForward10s = {},
                    onCycleSpeed = {},
                    onToggleSpeaker = {},
                    onTogglePin = {},
                    onShare = {},
                    onDeleteRecording = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("call_recording_storage_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("switch_storage_auto_record").performClick()

        composeTestRule.onNodeWithTag("storage_limit_500").performClick()
        assertEquals(500, lastLimitSelected)

        composeTestRule.onNodeWithTag("retention_DAYS_7").performClick()
        assertEquals(RecordingRetentionPolicy.DAYS_7, lastRetentionSelected)

        composeTestRule.onNodeWithTag("recording_item_7").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_cleanup_unpinned").performClick()
        composeTestRule.waitForIdle()

        assertTrue(cleanupClicked)
        composeTestRule.onNodeWithTag("empty_recordings_state").assertIsDisplayed()
    }

    @Test
    fun playbackCardExposesControlsAndDisplaysPlaybackErrorBanner() {
        val rec = CallRecordingEntity(
            id = 21L,
            phoneNumber = "+880 1911-223344",
            contactName = "Rubel Sheikh",
            fileName = "rec_rubel.m4a",
            filePath = "/tmp/rec_rubel.m4a",
            timestamp = 1_750_000_000_000L,
            durationSeconds = 85L,
            fileSizeBytes = 204_800L,
            isPinned = false
        )

        var playClicked = false
        var rewindClicked = false
        var forwardClicked = false
        var speedClicked = false
        var speakerClicked = false
        var pinClicked = false
        var deleteClicked = false

        composeTestRule.setContent {
            MyApplicationTheme {
                CallRecordingPlaybackCard(
                    recording = rec,
                    playbackState = RecordingPlaybackState(
                        activeRecordingId = 21L,
                        isPlaying = true,
                        currentPositionMs = 20_000L,
                        totalDurationMs = 85_000L,
                        playbackSpeed = 1.5f,
                        useSpeakerphone = false,
                        errorMessage = "Recording audio file not found on device."
                    ),
                    language = AppLanguage.ENGLISH,
                    onTogglePlayPause = { playClicked = true },
                    onSeekTo = {},
                    onRewind10s = { rewindClicked = true },
                    onForward10s = { forwardClicked = true },
                    onCycleSpeed = { speedClicked = true },
                    onToggleSpeaker = { speakerClicked = true },
                    onTogglePin = { pinClicked = true },
                    onShare = {},
                    onDelete = { deleteClicked = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("call_recording_player_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("00:20").assertIsDisplayed()
        composeTestRule.onNodeWithText("01:25").assertIsDisplayed()
        composeTestRule.onNodeWithText("1.5x").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ear").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recording_playback_error").assertIsDisplayed()

        composeTestRule.onNodeWithTag("btn_details_play_pause").performClick()
        composeTestRule.onNodeWithTag("btn_details_rewind").performClick()
        composeTestRule.onNodeWithTag("btn_details_forward").performClick()
        composeTestRule.onNodeWithTag("btn_details_speed").performClick()
        composeTestRule.onNodeWithTag("btn_details_speaker").performClick()
        composeTestRule.onNodeWithTag("btn_details_pin_recording").performClick()
        composeTestRule.onNodeWithTag("btn_details_delete_recording").performClick()

        assertTrue(playClicked)
        assertTrue(rewindClicked)
        assertTrue(forwardClicked)
        assertTrue(speedClicked)
        assertTrue(speakerClicked)
        assertTrue(pinClicked)
        assertTrue(deleteClicked)
    }
}
