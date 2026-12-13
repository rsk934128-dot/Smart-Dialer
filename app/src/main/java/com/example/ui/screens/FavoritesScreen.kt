package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ContactEntity
import com.example.ui.components.AddContactDialog
import com.example.ui.components.AddFavoritesPickerDialog
import com.example.ui.components.FavoriteQuickActionsDialog
import com.example.ui.components.QuickDialFavoriteCard
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.CallGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.AppLanguage
import com.example.ui.viewmodel.DialerViewModel
import com.example.util.FavoritesQuickDialManager

@Composable
fun FavoritesScreen(
    viewModel: DialerViewModel,
    modifier: Modifier = Modifier
) {
    val orderedFavorites by viewModel.orderedFavorites.collectAsState()
    val allContacts by viewModel.contacts.collectAsState()
    val selectedSimSlot by viewModel.selectedSimSlot.collectAsState()
    val isCompactGrid by viewModel.isFavoritesCompactGrid.collectAsState()
    val language by viewModel.currentLanguage.collectAsState()
    val context = LocalContext.current

    FavoritesScreenContent(
        favorites = orderedFavorites,
        allContacts = allContacts,
        selectedSimSlot = selectedSimSlot,
        isCompactGrid = isCompactGrid,
        language = language,
        onSelectSimSlot = { viewModel.selectSimSlot(it) },
        onToggleGridDensity = { viewModel.toggleFavoritesGridDensity() },
        onQuickDial = { contact, simOverride ->
            viewModel.startCall(contact.phoneNumber, overrideSimSlot = simOverride)
        },
        onSmsContact = { contact ->
            viewModel.sendSms(context, contact.phoneNumber)
        },
        onSetFavorite = { contact, isFav ->
            viewModel.setContactFavorite(contact, isFav)
        },
        onCreateFavoriteContact = { name, number, email, company ->
            viewModel.createContact(name, number, email, company, isFavorite = true)
        },
        onMoveFavoriteOrder = { contactId, delta ->
            viewModel.moveFavoriteOrder(contactId, delta)
        },
        onPinFavoriteFirst = { contactId ->
            viewModel.pinFavoriteFirst(contactId)
        },
        modifier = modifier
    )
}

@Composable
fun FavoritesScreenContent(
    favorites: List<ContactEntity>,
    allContacts: List<ContactEntity>,
    selectedSimSlot: Int,
    isCompactGrid: Boolean,
    language: AppLanguage,
    onSelectSimSlot: (Int) -> Unit,
    onToggleGridDensity: () -> Unit,
    onQuickDial: (ContactEntity, Int?) -> Unit,
    onSmsContact: (ContactEntity) -> Unit,
    onSetFavorite: (ContactEntity, Boolean) -> Unit,
    onCreateFavoriteContact: (name: String, number: String, email: String, company: String) -> Unit,
    onMoveFavoriteOrder: (Long, Int) -> Unit,
    onPinFavoriteFirst: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var showAddFavoritesPicker by remember { mutableStateOf(false) }
    var showCreateFavoriteDialog by remember { mutableStateOf(false) }
    var activeOptionsContact by remember { mutableStateOf<ContactEntity?>(null) }

    val filteredFavorites = remember(favorites, searchQuery) {
        FavoritesQuickDialManager.filterContacts(favorites, searchQuery)
    }

    val nonFavoriteContacts = remember(allContacts) {
        allContacts.filter { !it.isFavorite }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("favorites_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
        ) {
            val columnCount = when {
                maxWidth >= 640.dp && isCompactGrid -> 4
                maxWidth >= 640.dp -> 3
                isCompactGrid -> 3
                else -> 2
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(6.dp))

                // Quick-Dial Summary Hero Header
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("card_favorites_header"),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        WarningAmber.copy(alpha = 0.14f),
                                        AccentBlue.copy(alpha = 0.08f)
                                    )
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(WarningAmber.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = "Favorites Quick Dial",
                                        tint = WarningAmber,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = if (language == AppLanguage.BENGALI)
                                            "প্রিয় কুইক-ডায়াল"
                                        else
                                            "Quick-Dial Favorites",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (language == AppLanguage.BENGALI)
                                            "${favorites.size} জন তারকাচিহ্নিত • ১-ট্যাপ কল"
                                        else
                                            "${favorites.size} starred • Tap any tile to call",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                // SIM 1 / SIM 2 toggle for quick dialing
                                Surface(
                                    onClick = {
                                        onSelectSimSlot(if (selectedSimSlot == 1) 2 else 1)
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = CallGreen.copy(alpha = 0.14f),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("btn_favorites_sim_toggle")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SimCard,
                                            contentDescription = "Active Quick Dial SIM",
                                            tint = CallGreen,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "SIM $selectedSimSlot",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CallGreen
                                        )
                                    }
                                }

                                // Grid density toggle (2-col detailed vs 3-col compact)
                                IconButton(
                                    onClick = onToggleGridDensity,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("btn_toggle_grid_density")
                                ) {
                                    Icon(
                                        imageVector = if (isCompactGrid) Icons.Default.ViewAgenda else Icons.Default.GridView,
                                        contentDescription = "Toggle Quick-Dial Grid Size",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }

                                // Add starred contact picker
                                IconButton(
                                    onClick = { showAddFavoritesPicker = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("btn_add_favorite_picker")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PersonAdd,
                                        contentDescription = "Add Starred Contact",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                // Search bar when favorites exist
                if (favorites.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = if (language == AppLanguage.BENGALI)
                                    "প্রিয় কন্টাক্ট খুঁজুন..."
                                else
                                    "Filter starred contacts...",
                                fontSize = 13.sp
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search Favorites",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Clear Filter"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_favorites_input")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                when {
                    favorites.isEmpty() -> {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .testTag("empty_favorites_state")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(WarningAmber.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = "No Starred Contacts",
                                        tint = WarningAmber,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                                Text(
                                    text = if (language == AppLanguage.BENGALI)
                                        "কোনো প্রিয় কন্টাক্ট নেই"
                                    else
                                        "No Starred Contacts Yet",
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (language == AppLanguage.BENGALI)
                                        "১-ট্যাপ কুইক-ডায়াল গ্রিডে যুক্ত করতে কন্টাক্ট তারকাচিহ্নিত করুন।"
                                    else
                                        "Star your important contacts to pin them to this 1-tap quick-dial grid.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Button(
                                    onClick = { showAddFavoritesPicker = true },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("btn_empty_add_favorites")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PersonAdd,
                                        contentDescription = "Add Starred Contacts",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (language == AppLanguage.BENGALI)
                                            "প্রিয় কন্টাক্ট যুক্ত করুন"
                                        else
                                            "Add Starred Contacts",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    filteredFavorites.isEmpty() -> {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("empty_favorites_search_state")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "No starred contacts match \"$searchQuery\"",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                OutlinedButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.testTag("btn_clear_favorites_search")
                                ) {
                                    Text("Clear Filter")
                                }
                            }
                        }
                    }

                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columnCount),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("favorites_quick_dial_grid"),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 88.dp)
                        ) {
                            itemsIndexed(
                                items = filteredFavorites,
                                key = { _, contact -> contact.id }
                            ) { index, contact ->
                                val globalSlotIndex = favorites.indexOfFirst { it.id == contact.id }
                                    .takeIf { it >= 0 } ?: index
                                QuickDialFavoriteCard(
                                    contact = contact,
                                    slotNumber = globalSlotIndex + 1,
                                    selectedSimSlot = selectedSimSlot,
                                    isCompact = isCompactGrid,
                                    language = language,
                                    onQuickDial = { onQuickDial(contact, selectedSimSlot) },
                                    onSmsClick = { onSmsContact(contact) },
                                    onMoreClick = { activeOptionsContact = contact }
                                )
                            }

                            item(span = { GridItemSpan(columnCount) }) {
                                Spacer(modifier = Modifier.height(12.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    activeOptionsContact?.let { selected ->
        val slotIdx = favorites.indexOfFirst { it.id == selected.id }.coerceAtLeast(0)
        FavoriteQuickActionsDialog(
            contact = selected,
            slotIndex = slotIdx,
            totalFavorites = favorites.size,
            language = language,
            onDismiss = { activeOptionsContact = null },
            onCallSim1 = {
                onQuickDial(selected, 1)
                activeOptionsContact = null
            },
            onCallSim2 = {
                onQuickDial(selected, 2)
                activeOptionsContact = null
            },
            onSms = {
                onSmsContact(selected)
                activeOptionsContact = null
            },
            onMoveEarlier = {
                onMoveFavoriteOrder(selected.id, -1)
            },
            onMoveLater = {
                onMoveFavoriteOrder(selected.id, 1)
            },
            onPinFirst = {
                onPinFavoriteFirst(selected.id)
                activeOptionsContact = null
            },
            onRemoveFavorite = {
                onSetFavorite(selected, false)
                activeOptionsContact = null
            }
        )
    }

    if (showAddFavoritesPicker) {
        AddFavoritesPickerDialog(
            nonFavoriteContacts = nonFavoriteContacts,
            language = language,
            onDismiss = { showAddFavoritesPicker = false },
            onStarContact = { contact ->
                onSetFavorite(contact, true)
            },
            onCreateNewFavorite = {
                showAddFavoritesPicker = false
                showCreateFavoriteDialog = true
            }
        )
    }

    if (showCreateFavoriteDialog) {
        AddContactDialog(
            onDismiss = { showCreateFavoriteDialog = false },
            onSave = { name, num, email, company ->
                onCreateFavoriteContact(name, num, email, company)
            }
        )
    }
}
