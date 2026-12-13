package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.example.data.model.CallLogEntity
import com.example.data.model.CallType
import com.example.data.model.ContactEntity
import com.example.ui.components.T9KeypadInterface
import com.example.ui.components.T9SearchResultsList
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppLanguage
import com.example.util.T9SearchEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class T9KeypadRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun t9KeypadDisplaysAlphabetKeysAndTriggersDigitClicks() {
        var typed = ""

        composeTestRule.setContent {
            MyApplicationTheme {
                T9KeypadInterface(
                    inputQuery = typed,
                    matchCount = 0,
                    onDigitClick = { digit -> typed += digit },
                    onLongDigitClick = {},
                    onCallClick = {},
                    onBackspaceClick = {},
                    onClearAllClick = {},
                    onAddContactClick = {},
                    onToggleKeypad = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("t9_keypad_interface").assertIsDisplayed()

        // Verify digits 2..9 and their T9 alphabet mappings are displayed
        listOf(
            '2' to "A B C",
            '3' to "D E F",
            '4' to "G H I",
            '5' to "J K L",
            '6' to "M N O",
            '7' to "P Q R S",
            '8' to "T U V",
            '9' to "W X Y Z"
        ).forEach { (digit, letters) ->
            composeTestRule.onNodeWithTag("keypad_key_$digit").assertIsDisplayed()
            composeTestRule.onNodeWithText(letters).assertIsDisplayed()
        }

        // Tap digits 3, 2, 7 ("FAR")
        composeTestRule.onNodeWithTag("keypad_key_3").performClick()
        composeTestRule.onNodeWithTag("keypad_key_2").performClick()
        composeTestRule.onNodeWithTag("keypad_key_7").performClick()
        composeTestRule.waitForIdle()

        assertEquals("327", typed)
    }

    @Test
    fun t9KeypadShowsActiveMappingStripWhenQueryPresent() {
        composeTestRule.setContent {
            MyApplicationTheme {
                T9KeypadInterface(
                    inputQuery = "327",
                    matchCount = 2,
                    onDigitClick = {},
                    onLongDigitClick = {},
                    onCallClick = {},
                    onBackspaceClick = {},
                    onClearAllClick = {},
                    onAddContactClick = {},
                    onToggleKeypad = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("t9_mapping_strip").assertIsDisplayed()
        composeTestRule.onNodeWithText("DEF").assertIsDisplayed()
        composeTestRule.onNodeWithText("ABC").assertIsDisplayed()
        composeTestRule.onNodeWithText("PQRS").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 matches").assertIsDisplayed()
    }

    @Test
    fun t9SearchEngineFiltersContactsAndCallLogsByT9AndNumber() {
        val sampleContacts = listOf(
            ContactEntity(id = 1, name = "Sheikh Farid", phoneNumber = "+880 1712-345678"),
            ContactEntity(id = 2, name = "Nadia Islam", phoneNumber = "+880 1855-998877")
        )
        val sampleLogs = listOf(
            CallLogEntity(
                id = 10,
                number = "+880 1712-345678",
                cachedName = "Sheikh Farid",
                type = CallType.INCOMING,
                timestamp = 1_700_000_000_000L
            ),
            CallLogEntity(
                id = 11,
                number = "01855-998877",
                cachedName = "",
                type = CallType.MISSED,
                timestamp = 1_700_000_100_000L
            )
        )

        // "327" -> DEF-ABC-PQRS matches "Farid" in both contacts and call logs
        val contactT9 = T9SearchEngine.filterContacts("327", sampleContacts)
        val callLogT9 = T9SearchEngine.filterCallLogs("327", sampleLogs)
        assertEquals(1, contactT9.size)
        assertEquals("Sheikh Farid", contactT9.first().contact.name)
        assertEquals(1, callLogT9.size)
        assertEquals(10L, callLogT9.first().callLog.id)

        // "01855" matches Nadia Islam's phone number AND unnamed missed call log
        val contactNum = T9SearchEngine.filterContacts("01855", sampleContacts)
        val callLogNum = T9SearchEngine.filterCallLogs("01855", sampleLogs)
        assertEquals(1, contactNum.size)
        assertEquals(2L, contactNum.first().contact.id)
        assertEquals(1, callLogNum.size)
        assertEquals(11L, callLogNum.first().callLog.id)
        assertTrue(T9SearchEngine.matchesCallLog("327", sampleLogs.first()))
    }

    @Test
    fun typingOnT9KeypadFiltersContactsAndCallLogsLive() {
        val sampleContacts = listOf(
            ContactEntity(id = 1, name = "Farid Ahmed", phoneNumber = "+880 1712-345678"),
            ContactEntity(id = 2, name = "Zarin Tasnim", phoneNumber = "+880 1911-223344")
        )
        val sampleLogs = listOf(
            CallLogEntity(
                id = 10,
                number = "+880 1712-345678",
                cachedName = "Farid Ahmed",
                type = CallType.OUTGOING,
                timestamp = System.currentTimeMillis() - 120_000L,
                simSlot = 1
            ),
            CallLogEntity(
                id = 11,
                number = "+880 1911-223344",
                cachedName = "Zarin Tasnim",
                type = CallType.INCOMING,
                timestamp = System.currentTimeMillis() - 60_000L,
                simSlot = 2
            )
        )

        composeTestRule.setContent {
            var query by remember { mutableStateOf("") }
            val contactMatches = remember(query) {
                if (query.isEmpty()) emptyList() else T9SearchEngine.filterContacts(query, sampleContacts)
            }
            val callLogMatches = remember(query) {
                if (query.isEmpty()) emptyList() else T9SearchEngine.filterCallLogs(query, sampleLogs)
            }

            MyApplicationTheme {
                Column(modifier = Modifier.fillMaxSize()) {
                    if (query.isNotEmpty()) {
                        T9SearchResultsList(
                            inputQuery = query,
                            contactMatches = contactMatches,
                            callLogMatches = callLogMatches,
                            language = AppLanguage.ENGLISH,
                            onSelectNumber = { query = it },
                            onCallContact = {},
                            onCallLogEntry = {},
                            onAddContactClick = {},
                            modifier = Modifier.weight(1f)
                        )
                    }
                    T9KeypadInterface(
                        inputQuery = query,
                        matchCount = contactMatches.size + callLogMatches.size,
                        contactMatchCount = contactMatches.size,
                        callLogMatchCount = callLogMatches.size,
                        onDigitClick = { query += it },
                        onLongDigitClick = { query += it },
                        onCallClick = {},
                        onBackspaceClick = { query = query.dropLast(1) },
                        onClearAllClick = { query = "" },
                        onAddContactClick = {},
                        onToggleKeypad = {}
                    )
                }
            }
        }

        // Initially no results list
        assertTrue(composeTestRule.onAllNodesWithTag("t9_results_list").fetchSemanticsNodes().isEmpty())

        // Tap 3 (DEF) -> 2 (ABC) -> 7 (PQRS) for "FAR"
        composeTestRule.onNodeWithTag("keypad_key_3").performClick()
        composeTestRule.onNodeWithTag("keypad_key_2").performClick()
        composeTestRule.onNodeWithTag("keypad_key_7").performClick()
        composeTestRule.waitForIdle()

        // Verify both contact & call log match cards for Farid appear, and Zarin is filtered out
        composeTestRule.onNodeWithTag("t9_contacts_section_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("t9_match_card_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("t9_results_list")
            .performScrollToNode(hasTestTag("t9_call_logs_section_header"))
        composeTestRule.onNodeWithTag("t9_call_logs_section_header").assertIsDisplayed()
        composeTestRule.onNodeWithTag("t9_results_list")
            .performScrollToNode(hasTestTag("t9_call_log_card_10"))
        composeTestRule.onNodeWithTag("t9_call_log_card_10").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithTag("t9_match_card_2").fetchSemanticsNodes().isEmpty())
        assertTrue(composeTestRule.onAllNodesWithTag("t9_call_log_card_11").fetchSemanticsNodes().isEmpty())
        composeTestRule.onNodeWithText("1 contacts • 1 calls").assertIsDisplayed()
    }
}
