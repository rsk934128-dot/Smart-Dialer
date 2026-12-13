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
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppDatabase
import com.example.data.model.CallLogEntity
import com.example.data.model.CallType
import com.example.data.model.ContactEntity
import com.example.ui.components.ContactRelationshipTagEditor
import com.example.ui.screens.ContactsScreenContent
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppLanguage
import com.example.util.ContactGroupingEngine
import com.example.util.ContactGroupingMode
import com.example.util.DialerPermissionsStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp")
class ContactGroupingRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val anchorMillis = 1_760_000_000_000L
    private val hourMs = 60L * 60L * 1000L
    private val dayMs = 24L * hourMs

    private fun sampleContacts(): List<ContactEntity> = listOf(
        ContactEntity(
            id = 1L,
            name = "Sheikh Farid",
            phoneNumber = "+880 1712-345678",
            company = "NoorAI Systems",
            label = "Work",
            isFavorite = true,
            relationshipTag = "Work"
        ),
        ContactEntity(
            id = 2L,
            name = "Mom Home",
            phoneNumber = "+880 1911-223344",
            label = "Personal",
            isFavorite = true,
            relationshipTag = "" // Tests auto-inference -> Family
        ),
        ContactEntity(
            id = 3L,
            name = "Dr. Nusrat Jahan",
            phoneNumber = "+880 1622-445566",
            company = "Square Hospitals",
            label = "Work",
            isFavorite = false,
            relationshipTag = "" // Tests auto-inference -> Medical
        ),
        ContactEntity(
            id = 4L,
            name = "Ayesha Rahman",
            phoneNumber = "+880 1745-667788",
            company = "Rahman Legal",
            label = "Mobile",
            isFavorite = false,
            relationshipTag = "Business"
        )
    )

    private fun sampleLogs(): List<CallLogEntity> = listOf(
        // 5 calls to Sheikh Farid (last call 2h ago)
        CallLogEntity(id = 10, number = "01712345678", type = CallType.INCOMING, timestamp = anchorMillis - 2 * hourMs, durationSeconds = 120),
        CallLogEntity(id = 11, number = "+8801712345678", type = CallType.OUTGOING, timestamp = anchorMillis - 5 * hourMs, durationSeconds = 90),
        CallLogEntity(id = 12, number = "+880 1712-345678", type = CallType.INCOMING, timestamp = anchorMillis - 1 * dayMs, durationSeconds = 60),
        CallLogEntity(id = 13, number = "01712345678", type = CallType.OUTGOING, timestamp = anchorMillis - 2 * dayMs, durationSeconds = 45),
        CallLogEntity(id = 14, number = "01712345678", type = CallType.MISSED, timestamp = anchorMillis - 3 * dayMs, durationSeconds = 0),
        // 2 calls to Mom Home (last call 3d ago)
        CallLogEntity(id = 15, number = "01911223344", type = CallType.INCOMING, timestamp = anchorMillis - 3 * dayMs, durationSeconds = 300),
        CallLogEntity(id = 16, number = "+880 1911-223344", type = CallType.OUTGOING, timestamp = anchorMillis - 6 * dayMs, durationSeconds = 240),
        // 1 call to Dr. Nusrat Jahan (12d ago)
        CallLogEntity(id = 17, number = "01622445566", type = CallType.OUTGOING, timestamp = anchorMillis - 12 * dayMs, durationSeconds = 180)
        // 0 calls to Ayesha Rahman
    )

    @Test
    fun groupingEngineClassifiesByFrequencyRecencyAndRelationshipTags() {
        val contacts = sampleContacts()
        val logs = sampleLogs()

        // 1. Frequency grouping
        val byFreq = ContactGroupingEngine.groupContacts(
            contacts = contacts,
            callLogs = logs,
            mode = ContactGroupingMode.FREQUENCY,
            nowMillis = anchorMillis
        )
        assertEquals(listOf("freq_high", "freq_regular", "freq_occasional", "freq_none"), byFreq.map { it.key })
        assertEquals("Sheikh Farid", byFreq[0].contacts.first().contact.name)
        assertEquals(5, byFreq[0].contacts.first().metrics.callCount)
        assertEquals("Mom Home", byFreq[1].contacts.first().contact.name)
        assertEquals(2, byFreq[1].contacts.first().metrics.callCount)
        assertEquals("Dr. Nusrat Jahan", byFreq[2].contacts.first().contact.name)
        assertEquals("Ayesha Rahman", byFreq[3].contacts.first().contact.name)

        // 2. Recency grouping
        val byRecency = ContactGroupingEngine.groupContacts(
            contacts = contacts,
            callLogs = logs,
            mode = ContactGroupingMode.RECENCY,
            nowMillis = anchorMillis
        )
        assertEquals(listOf("rec_24h", "rec_7d", "rec_30d", "rec_older"), byRecency.map { it.key })
        assertEquals("Sheikh Farid", byRecency[0].contacts.first().contact.name)
        assertEquals("Mom Home", byRecency[1].contacts.first().contact.name)
        assertEquals("Dr. Nusrat Jahan", byRecency[2].contacts.first().contact.name)
        assertEquals("Ayesha Rahman", byRecency[3].contacts.first().contact.name)

        // 3. Relationship grouping (explicit + auto-inferred) + filtering
        val byRelationship = ContactGroupingEngine.groupContacts(
            contacts = contacts,
            callLogs = logs,
            mode = ContactGroupingMode.RELATIONSHIP,
            nowMillis = anchorMillis
        )
        val keys = byRelationship.map { it.key }
        assertTrue(keys.containsAll(listOf("rel_family", "rel_work", "rel_business", "rel_medical")))

        val familyOnly = ContactGroupingEngine.groupContacts(
            contacts = contacts,
            callLogs = logs,
            mode = ContactGroupingMode.RELATIONSHIP,
            nowMillis = anchorMillis,
            relationshipFilterTag = "Family"
        )
        assertEquals(1, familyOnly.size)
        assertEquals("Mom Home", familyOnly.first().contacts.first().contact.name)
    }

    @Test
    fun migration4To5AddsRelationshipTagWithDefaultEmptyString() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(null)
                .callback(object : SupportSQLiteOpenHelper.Callback(4) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            """
                            CREATE TABLE IF NOT EXISTS contacts (
                                id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                                name TEXT NOT NULL,
                                phoneNumber TEXT NOT NULL,
                                email TEXT NOT NULL,
                                company TEXT NOT NULL,
                                label TEXT NOT NULL,
                                isFavorite INTEGER NOT NULL,
                                notes TEXT NOT NULL,
                                avatarColorIndex INTEGER NOT NULL,
                                createdAt INTEGER NOT NULL
                            )
                            """.trimIndent()
                        )
                        db.execSQL(
                            "INSERT INTO contacts (name, phoneNumber, email, company, label, isFavorite, notes, avatarColorIndex, createdAt) VALUES ('Test', '01700000000', '', '', 'Mobile', 0, '', 0, 1700000000000)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        val sqliteDb = helper.writableDatabase
        AppDatabase.MIGRATION_4_5.migrate(sqliteDb)

        sqliteDb.query("SELECT relationshipTag FROM contacts").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("", cursor.getString(0))
        }
        helper.close()
    }

    @Test
    fun contactsScreenSwitchesGroupingModesAndFiltersRelationshipTags() {
        val contacts = sampleContacts()
        val logs = sampleLogs()

        composeTestRule.setContent {
            MyApplicationTheme {
                var mode by remember { mutableStateOf(ContactGroupingMode.FREQUENCY) }
                var relFilter by remember { mutableStateOf<String?>(null) }

                ContactsScreenContent(
                    contacts = contacts,
                    favorites = contacts.filter { it.isFavorite },
                    callLogs = logs,
                    groupingMode = mode,
                    selectedRelationshipFilter = relFilter,
                    permissionStatus = DialerPermissionsStatus(
                        hasPhoneState = true,
                        hasCallLog = true,
                        hasCallPhone = true,
                        hasContacts = true,
                        hasNotifications = true,
                        hasRecordAudio = true
                    ),
                    language = AppLanguage.ENGLISH,
                    onSelectGroupingMode = {
                        mode = it
                        if (it != ContactGroupingMode.RELATIONSHIP) relFilter = null
                    },
                    onSelectRelationshipFilter = { relFilter = it },
                    onRequestSyncContacts = {},
                    onCreateContact = { _, _, _, _, _ -> },
                    onCallContact = {},
                    onSmsContact = {},
                    onToggleFavorite = {},
                    onDeleteContact = {},
                    onUpdateRelationshipTag = { _, _ -> },
                    nowMillis = anchorMillis
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("contact_grouping_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("contacts_grouped_list")
            .performScrollToNode(hasTestTag("contact_group_header_freq_high"))
        composeTestRule.onNodeWithTag("contact_group_header_freq_high").assertIsDisplayed()

        // Switch to Recency mode
        composeTestRule.onNodeWithTag("grouping_mode_RECENCY").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("contacts_grouped_list")
            .performScrollToNode(hasTestTag("contact_group_header_rec_24h"))
        composeTestRule.onNodeWithTag("contact_group_header_rec_24h").assertIsDisplayed()

        // Switch to Relationship mode and filter to Family
        composeTestRule.onNodeWithTag("grouping_mode_RELATIONSHIP").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("relationship_filter_row").assertIsDisplayed()

        composeTestRule.onNodeWithTag("rel_filter_Family").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("contacts_grouped_list")
            .performScrollToNode(hasTestTag("contact_group_header_rel_family"))
        composeTestRule.onNodeWithTag("contact_group_header_rel_family").assertIsDisplayed()
        composeTestRule.onNodeWithTag("contact_card_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("contact_card_1").assertDoesNotExist()
    }

    @Test
    fun contactDetailsDialogAssignsRelationshipTag() {
        var assignedTag = ""
        val contact = sampleContacts().first()

        composeTestRule.setContent {
            MyApplicationTheme {
                ContactRelationshipTagEditor(
                    activeTag = "Work",
                    initialCustomTag = contact.relationshipTag,
                    contactId = contact.id,
                    language = AppLanguage.ENGLISH,
                    onUpdateRelationshipTag = { assignedTag = it }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("contact_relationship_tag_picker").assertIsDisplayed()
        composeTestRule.onNodeWithTag("tag_chip_VIP").performClick()
        assertEquals("VIP", assignedTag)

        composeTestRule.onNodeWithTag("input_custom_relationship_tag").performTextReplacement("Mentor")
        composeTestRule.onNodeWithTag("btn_apply_custom_tag").performClick()
        assertEquals("Mentor", assignedTag)
    }
}
