package com.example

import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppDao
import com.example.data.db.AppDatabase
import com.example.data.model.BlockPatternType
import com.example.data.model.BlockedNumberEntity
import com.example.data.model.BlockedPatternEntity
import com.example.data.model.SpamReportEntity
import com.example.data.model.SpamRiskLevel
import com.example.data.repository.DialerRepository
import com.example.ui.components.AddBlockedNumberDialog
import com.example.ui.components.AddSpamPatternDialog
import com.example.ui.components.TestCallBlockingDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppLanguage
import com.example.util.CallBlockingManager
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class CallBlockingManagerRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var database: AppDatabase
    private lateinit var dao: AppDao
    private lateinit var repository: DialerRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Application>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = database.appDao()
        repository = DialerRepository(dao, context)
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun managerMatchesExactNumbersIncludingBangladeshNormalization() {
        val blocked = listOf(
            BlockedNumberEntity(
                id = 1,
                number = "+880 1899-001122",
                name = "Fake Bank",
                reason = "Scammer / Fraud"
            )
        )

        val localMatch = CallBlockingManager.evaluateCall(
            rawNumber = "01899001122",
            blockedNumbers = blocked
        )
        assertTrue(localMatch.shouldBlock)
        assertEquals("EXACT_NUMBER", localMatch.ruleType)

        val intlMatch = CallBlockingManager.evaluateCall(
            rawNumber = "+8801899001122",
            blockedNumbers = blocked
        )
        assertTrue(intlMatch.shouldBlock)

        val safeCall = CallBlockingManager.evaluateCall(
            rawNumber = "01712345678",
            blockedNumbers = blocked
        )
        assertFalse(safeCall.shouldBlock)
    }

    @Test
    fun managerMatchesAllSpamPatternTypes() {
        val patterns = listOf(
            BlockedPatternEntity(
                id = 1,
                pattern = "096*",
                patternType = BlockPatternType.PREFIX,
                label = "VoIP Promo",
                reason = "Telemarketer",
                isEnabled = true
            ),
            BlockedPatternEntity(
                id = 2,
                pattern = "0000",
                patternType = BlockPatternType.CONTAINS,
                label = "Repeated Zeros",
                reason = "Robocall",
                isEnabled = true
            ),
            BlockedPatternEntity(
                id = 3,
                pattern = "9999",
                patternType = BlockPatternType.SUFFIX,
                label = "9999 Ending",
                reason = "Robocall",
                isEnabled = true
            ),
            BlockedPatternEntity(
                id = 4,
                pattern = "019??99*",
                patternType = BlockPatternType.WILDCARD,
                label = "Wildcard Range",
                reason = "Scammer",
                isEnabled = true
            ),
            BlockedPatternEntity(
                id = 5,
                pattern = "Lottery",
                patternType = BlockPatternType.SPAM_KEYWORD,
                label = "Lottery Keyword",
                reason = "Scammer",
                isEnabled = true
            ),
            BlockedPatternEntity(
                id = 6,
                pattern = "015*",
                patternType = BlockPatternType.PREFIX,
                label = "Disabled Rule",
                reason = "Test",
                isEnabled = false
            )
        )

        assertTrue(CallBlockingManager.evaluateCall("+880 9612-345678", patterns = patterns).shouldBlock)
        assertTrue(CallBlockingManager.evaluateCall("01700001234", patterns = patterns).shouldBlock)
        assertTrue(CallBlockingManager.evaluateCall("01811119999", patterns = patterns).shouldBlock)
        assertTrue(CallBlockingManager.evaluateCall("01945991234", patterns = patterns).shouldBlock)
        assertTrue(
            CallBlockingManager.evaluateCall(
                rawNumber = "01711223344",
                callerName = "Mega Lottery Winner",
                patterns = patterns
            ).shouldBlock
        )
        assertFalse(CallBlockingManager.evaluateCall("01552334455", patterns = patterns).shouldBlock)
        assertFalse(CallBlockingManager.evaluateCall("01712345678", patterns = patterns).shouldBlock)
    }

    @Test
    fun managerRespectsHiddenCallerAndHighRiskTogglesWithPersistence() {
        val manager = CallBlockingManager(context)
        manager.setBlockHiddenNumbers(true)
        manager.setAutoBlockHighRisk(true)

        val reloaded = CallBlockingManager(context)
        assertTrue(reloaded.isBlockHiddenNumbersEnabled())
        assertTrue(reloaded.isAutoBlockHighRiskEnabled())

        assertTrue(
            CallBlockingManager.evaluateCall(
                rawNumber = "Private",
                blockHiddenNumbers = reloaded.isBlockHiddenNumbersEnabled()
            ).shouldBlock
        )
        assertFalse(
            CallBlockingManager.evaluateCall(
                rawNumber = "Private",
                blockHiddenNumbers = false
            ).shouldBlock
        )

        val highRiskReport = SpamReportEntity(
            number = "01899001122",
            reportedName = "OTP Scammer",
            category = "Scammer",
            riskLevel = SpamRiskLevel.HIGH_RISK
        )
        assertTrue(
            CallBlockingManager.evaluateCall(
                rawNumber = "01899001122",
                spamReport = highRiskReport,
                autoBlockHighRisk = true
            ).shouldBlock
        )
        assertFalse(
            CallBlockingManager.evaluateCall(
                rawNumber = "01899001122",
                spamReport = highRiskReport,
                autoBlockHighRisk = false
            ).shouldBlock
        )
    }

    @Test
    fun repositoryLookupBlocksMatchingSpamPatternsAndSupportsToggleDelete() = runBlocking {
        repository.addBlockedPattern(
            pattern = "096*",
            patternType = BlockPatternType.PREFIX,
            label = "VoIP Spam",
            reason = "Telemarketer / Sales"
        )

        val allPatterns = repository.blockedPatterns.first()
        assertEquals(1, allPatterns.size)
        val inserted = allPatterns.first()

        val blockedLookup = repository.lookupNumber("+880 9612-000111")
        assertTrue(blockedLookup.isBlocked)

        repository.toggleBlockedPattern(inserted)
        val afterDisableLookup = repository.lookupNumber("+880 9612-000111")
        assertFalse(afterDisableLookup.isBlocked)

        repository.deleteBlockedPattern(inserted.id)
        assertTrue(repository.blockedPatterns.first().isEmpty())
    }

    @Test
    fun blockedNumberAndPatternCardsTriggerCallbacks() {
        var unblocked = false
        var toggled = false
        var deleted = false

        composeTestRule.setContent {
            MyApplicationTheme {
                androidx.compose.foundation.layout.Column {
                    com.example.ui.components.BlockedNumberItemCard(
                        item = BlockedNumberEntity(
                            id = 7,
                            number = "+880 1899-001122",
                            name = "Fake Bank KYC",
                            reason = "Scammer / Fraud"
                        ),
                        language = AppLanguage.ENGLISH,
                        onUnblockClick = { unblocked = true }
                    )
                    com.example.ui.components.BlockedPatternItemCard(
                        rule = BlockedPatternEntity(
                            id = 9,
                            pattern = "096*",
                            patternType = BlockPatternType.PREFIX,
                            label = "VoIP Promo",
                            reason = "Telemarketer",
                            isEnabled = true
                        ),
                        language = AppLanguage.ENGLISH,
                        onToggleEnabled = { toggled = true },
                        onDeleteClick = { deleted = true }
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("blocked_card_7").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_unblock_7").performClick()
        assertTrue(unblocked)

        composeTestRule.onNodeWithTag("pattern_card_9").assertIsDisplayed()
        composeTestRule.onNodeWithText("096*").assertIsDisplayed()
        composeTestRule.onNodeWithText("PREFIX").assertIsDisplayed()
        composeTestRule.onNodeWithTag("switch_pattern_9").performClick()
        composeTestRule.onNodeWithTag("btn_delete_pattern_9").performClick()
        assertTrue(toggled)
        assertTrue(deleted)
    }

    @Test
    fun callBlockingScreenDisplaysManagerSwitchesAndSwitchesBetweenNumbersAndPatternsTabs() {
        val viewModel = com.example.ui.viewmodel.DialerViewModel(context as Application)
        viewModel.addBlockedPattern(
            pattern = "01888*",
            patternType = BlockPatternType.PREFIX,
            label = "Promo Range Test",
            reason = "Telemarketer"
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                com.example.ui.screens.CallBlockingScreen(
                    viewModel = viewModel,
                    onNavigateBack = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("call_blocking_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("switch_auto_block_high_risk").assertIsDisplayed()
        composeTestRule.onNodeWithTag("switch_block_hidden").assertIsDisplayed()

        // Toggle block hidden numbers switch
        val beforeHidden = viewModel.blockHiddenNumbers.value
        composeTestRule.onNodeWithTag("switch_block_hidden").performClick()
        composeTestRule.waitForIdle()
        assertEquals(!beforeHidden, viewModel.blockHiddenNumbers.value)

        // Switch to Spam Patterns tab and confirm newly added pattern appears
        composeTestRule.onNodeWithTag("tab_spam_patterns").performClick()
        composeTestRule.waitUntil(3000) {
            composeTestRule.onAllNodesWithTag("pattern_card_${viewModel.blockedPatterns.value.firstOrNull { it.pattern == "01888*" }?.id ?: -1}")
                .fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithText("01888*").assertIsDisplayed()
    }
}
