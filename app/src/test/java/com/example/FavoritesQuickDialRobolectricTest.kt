package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.ContactEntity
import com.example.ui.screens.FavoritesScreenContent
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.AppLanguage
import com.example.util.FavoritesQuickDialManager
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
class FavoritesQuickDialRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context

    private fun sampleContacts(): List<ContactEntity> = listOf(
        ContactEntity(
            id = 1L,
            name = "Sheikh Farid",
            phoneNumber = "+880 1712-345678",
            company = "NoorAI Systems",
            isFavorite = true,
            avatarColorIndex = 0
        ),
        ContactEntity(
            id = 2L,
            name = "Rubel Sheikh",
            phoneNumber = "+880 1911-223344",
            company = "Tech Hero BD",
            isFavorite = true,
            avatarColorIndex = 1
        ),
        ContactEntity(
            id = 3L,
            name = "Sadia Islam",
            phoneNumber = "+880 1301-998877",
            company = "Creative Flow",
            isFavorite = true,
            avatarColorIndex = 4
        ),
        ContactEntity(
            id = 4L,
            name = "Dr. Nusrat Jahan",
            phoneNumber = "+880 1622-445566",
            company = "Square Hospitals",
            isFavorite = false,
            avatarColorIndex = 3
        )
    )

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("favorites_quick_dial_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun quickDialManagerPersistsSlotOrderingAndCompactPreference() {
        val manager = FavoritesQuickDialManager(context)
        val starred = sampleContacts().filter { it.isFavorite }

        // Initial alphabetical fallback
        val initialSorted = FavoritesQuickDialManager.sortFavorites(starred, manager.quickDialOrderIds.value)
        assertEquals(listOf("Rubel Sheikh", "Sadia Islam", "Sheikh Farid"), initialSorted.map { it.name })

        // Move Sheikh Farid (#3 -> #2) and then pin Sadia Islam first
        manager.moveContact(1L, -1, initialSorted.map { it.id })
        val afterMove = FavoritesQuickDialManager.sortFavorites(starred, manager.quickDialOrderIds.value)
        assertEquals(listOf(2L, 1L, 3L), afterMove.map { it.id })

        manager.pinContactFirst(3L, afterMove.map { it.id })
        manager.setCompactGrid(true)

        // Verify persistence across new manager instance
        val reloaded = FavoritesQuickDialManager(context)
        assertTrue(reloaded.isCompactGrid.value)
        val persistedSorted = FavoritesQuickDialManager.sortFavorites(starred, reloaded.quickDialOrderIds.value)
        assertEquals(listOf(3L, 2L, 1L), persistedSorted.map { it.id })

        // Verify filtering by name, digits, and company
        assertEquals(1, FavoritesQuickDialManager.filterContacts(starred, "NoorAI").size)
        assertEquals(1, FavoritesQuickDialManager.filterContacts(starred, "191122").size)
        assertEquals(2, FavoritesQuickDialManager.filterContacts(starred, "Sheikh").size)
    }

    @Test
    fun favoritesScreenQuickDialGridCallsWithSelectedSimAndFiltersCleanly() {
        val all = sampleContacts()
        val starred = all.filter { it.isFavorite }
        var dialedNumber = ""
        var dialedSim: Int? = null

        composeTestRule.setContent {
            MyApplicationTheme {
                var simSlot by remember { mutableIntStateOf(1) }
                var compact by remember { mutableStateOf(false) }

                FavoritesScreenContent(
                    favorites = starred,
                    allContacts = all,
                    selectedSimSlot = simSlot,
                    isCompactGrid = compact,
                    language = AppLanguage.ENGLISH,
                    onSelectSimSlot = { simSlot = it },
                    onToggleGridDensity = { compact = !compact },
                    onQuickDial = { contact, sim ->
                        dialedNumber = contact.phoneNumber
                        dialedSim = sim
                    },
                    onSmsContact = {},
                    onSetFavorite = { _, _ -> },
                    onCreateFavoriteContact = { _, _, _, _ -> },
                    onMoveFavoriteOrder = { _, _ -> },
                    onPinFavoriteFirst = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("favorites_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("favorites_quick_dial_grid").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_dial_card_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("speed_dial_badge_1", useUnmergedTree = true).assertIsDisplayed()

        // Toggle active SIM 1 -> SIM 2 and quick-dial Sheikh Farid
        composeTestRule.onNodeWithTag("btn_favorites_sim_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("btn_favorites_sim_toggle").assertTextContains("SIM 2")
        composeTestRule.onNodeWithTag("btn_quick_dial_call_1").assertTextContains("SIM 2")

        composeTestRule.onNodeWithTag("btn_quick_dial_call_1").performClick()
        assertEquals("+880 1712-345678", dialedNumber)
        assertEquals(2, dialedSim)

        // Toggle compact 3-column grid
        composeTestRule.onNodeWithTag("btn_toggle_grid_density").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_dial_card_2").assertIsDisplayed()

        // Filter to non-existent contact -> empty search state -> clear filter
        composeTestRule.onNodeWithTag("search_favorites_input").performTextInput("zzzzz")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("empty_favorites_search_state").assertIsDisplayed()

        composeTestRule.onNodeWithTag("btn_clear_favorites_search").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_dial_card_1").assertIsDisplayed()
    }

    @Test
    fun favoritesScreenDisplaysEmptyStateWhenNoStarredContactsExist() {
        val unstarredOnly = sampleContacts().map { it.copy(isFavorite = false) }

        composeTestRule.setContent {
            MyApplicationTheme {
                FavoritesScreenContent(
                    favorites = emptyList(),
                    allContacts = unstarredOnly,
                    selectedSimSlot = 1,
                    isCompactGrid = false,
                    language = AppLanguage.ENGLISH,
                    onSelectSimSlot = {},
                    onToggleGridDensity = {},
                    onQuickDial = { _, _ -> },
                    onSmsContact = {},
                    onSetFavorite = { _, _ -> },
                    onCreateFavoriteContact = { _, _, _, _ -> },
                    onMoveFavoriteOrder = { _, _ -> },
                    onPinFavoriteFirst = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("empty_favorites_state").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_empty_add_favorites").assertIsDisplayed()
        assertFalse(unstarredOnly.any { it.isFavorite })
    }
}
