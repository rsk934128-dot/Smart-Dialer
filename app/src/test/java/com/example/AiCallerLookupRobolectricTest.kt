package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.CarrierInfo
import com.example.data.model.SpamReportEntity
import com.example.data.model.SpamRiskLevel
import com.example.data.remote.AiCallerInsights
import com.example.data.remote.AiCallerLookupService
import com.example.data.remote.AiCallerLookupState
import com.example.data.remote.CallerIntelligenceProvider
import com.example.ui.components.CallerIdOverlayDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.ActiveCallState
import com.example.ui.viewmodel.AppLanguage
import com.example.ui.viewmodel.DialerViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class AiCallerLookupRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun parseCallerInsightsJsonExtractsStructuredFieldsSafely() {
        val rawJson = """
            {
              "suggestedName": "VoIP Promotional Center",
              "callerCategory": "Telemarketer / Promo",
              "riskLevel": "SUSPICIOUS",
              "confidencePercent": 86,
              "carrierAndRegion": "IP Telephony • Bangladesh (+880 96)",
              "detailsSummary": "Likely commercial VoIP promotional campaign; avoid sharing personal codes.",
              "indicators": ["096 VoIP prefix", "No CNAM provided"]
            }
        """.trimIndent()

        val parsed = AiCallerLookupService.parseCallerInsightsJson(rawJson)
        assertEquals("VoIP Promotional Center", parsed.suggestedName)
        assertEquals("Telemarketer / Promo", parsed.callerCategory)
        assertEquals(SpamRiskLevel.SUSPICIOUS, parsed.riskLevel)
        assertEquals(86, parsed.confidencePercent)
        assertEquals(2, parsed.indicators.size)
        assertTrue(parsed.detailsSummary.contains("VoIP"))

        val prompt = AiCallerLookupService.buildLookupPrompt(
            rawNumber = "+880 9612-884422",
            carrierInfo = CarrierInfo("IP Telecom", "Bangladesh", "+880", "VoIP"),
            callerDisplayName = "",
            localSpamReport = null
        )
        assertTrue(prompt.contains("+880 9612-884422"))
        assertTrue(prompt.contains("IP Telecom"))
    }

    @Test
    fun viewModelIdentifiesUnknownIncomingCallAndHandlesTransparentErrors() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val vm = DialerViewModel(context)

        var invokedCount = 0
        vm.setCallerIntelligenceProvider(object : CallerIntelligenceProvider {
            override suspend fun identifyUnknownCaller(
                rawNumber: String,
                carrierInfo: CarrierInfo,
                callerDisplayName: String,
                localSpamReport: SpamReportEntity?
            ): Pair<AiCallerInsights, String> {
                invokedCount++
                return AiCallerInsights(
                    suggestedName = "Unverified Loan Telemarketer",
                    callerCategory = "Fraud / Phishing Risk",
                    riskLevel = SpamRiskLevel.HIGH_RISK,
                    confidencePercent = 91,
                    carrierAndRegion = "Robi Axiata • Bangladesh",
                    detailsSummary = "High-risk promotional/loan pattern detected.",
                    indicators = listOf("High-risk pattern", "Unsolicited prefix")
                ) to "gemini-4-hydrogen"
            }
        })

        vm.simulateUnknownAiIncomingCall("+880 1855-443322")
        composeTestRule.waitUntil(3000) {
            vm.activeCallState.value.aiLookupState is AiCallerLookupState.Success
        }

        val state = vm.activeCallState.value
        assertEquals(1, invokedCount)
        assertEquals("Unverified Loan Telemarketer", state.callerName)
        assertTrue(state.isSpam)
        assertEquals(SpamRiskLevel.HIGH_RISK, state.riskLevel)
        assertEquals("Fraud / Phishing Risk", state.spamCategory)

        // Verify error state is transparently surfaced when provider fails
        vm.setCallerIntelligenceProvider(object : CallerIntelligenceProvider {
            override suspend fun identifyUnknownCaller(
                rawNumber: String,
                carrierInfo: CarrierInfo,
                callerDisplayName: String,
                localSpamReport: SpamReportEntity?
            ): Pair<AiCallerInsights, String> {
                throw IllegalStateException("App Check attestation unavailable")
            }
        })

        vm.simulateUnknownAiIncomingCall("+880 1944-112233")
        composeTestRule.waitUntil(3000) {
            vm.activeCallState.value.aiLookupState is AiCallerLookupState.Error
        }
        val errState = vm.activeCallState.value.aiLookupState as AiCallerLookupState.Error
        assertTrue(errState.message.contains("App Check"))
    }

    @Test
    fun callerIdOverlayDisplaysAiCallerDetailsAndRetryAction() {
        var retried = false
        val callState = ActiveCallState(
            isIncomingRinging = true,
            callerName = "VoIP Automated Desk",
            number = "+880 9612-884422",
            carrier = "IP Telephony",
            location = "Bangladesh",
            simSlot = 1,
            aiLookupState = AiCallerLookupState.Success(
                insights = AiCallerInsights(
                    suggestedName = "VoIP Automated Desk",
                    callerCategory = "VoIP / Automated",
                    riskLevel = SpamRiskLevel.SUSPICIOUS,
                    confidencePercent = 82,
                    carrierAndRegion = "IP Telephony • Dhaka, BD",
                    detailsSummary = "Automated VoIP business dialer range.",
                    indicators = listOf("096 VoIP Prefix", "Automated Range")
                ),
                modelUsed = "gemini-4-hydrogen"
            )
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                CallerIdOverlayDialog(
                    callState = callState,
                    language = AppLanguage.ENGLISH,
                    onAccept = {},
                    onDecline = {},
                    onBlockAndReport = {},
                    onQuickSms = {},
                    onRetryAiLookup = { retried = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("caller_id_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("caller_id_ai_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("caller_id_ai_details").assertIsDisplayed()
        composeTestRule.onNodeWithText("VoIP / Automated • 82%").assertIsDisplayed()
        composeTestRule.onNodeWithText("096 VoIP Prefix").assertIsDisplayed()
        assertFalse(retried)
    }

    @Test
    fun callerIdOverlayErrorCardTriggersRetryCallback() {
        var retried = false
        val errorCallState = ActiveCallState(
            isIncomingRinging = true,
            callerName = "+880 1755-009988",
            number = "+880 1755-009988",
            carrier = "Grameenphone",
            simSlot = 1,
            aiLookupState = AiCallerLookupState.Error("Network timeout during lookup")
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                CallerIdOverlayDialog(
                    callState = errorCallState,
                    language = AppLanguage.ENGLISH,
                    onAccept = {},
                    onDecline = {},
                    onBlockAndReport = {},
                    onQuickSms = {},
                    onRetryAiLookup = { retried = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("caller_id_ai_error").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_retry_ai_lookup").performClick()
        assertTrue(retried)
    }
}
