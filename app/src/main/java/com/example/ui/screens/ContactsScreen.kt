package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CallLogEntity
import com.example.data.model.ContactEntity
import com.example.ui.components.AddContactDialog
import com.example.ui.components.ContactCard
import com.example.ui.components.ContactDetailsWithTagDialog
import com.example.ui.components.ContactGroupSectionHeader
import com.example.ui.components.ContactGroupingModeBar
import com.example.ui.components.FavoriteContactBubble
import com.example.ui.components.PermissionRationaleDialog
import com.example.ui.viewmodel.AppLanguage
import com.example.ui.viewmodel.DialerViewModel
import com.example.util.ContactGroupingEngine
import com.example.util.ContactGroupingMode
import com.example.util.ContactInteractionMetrics
import com.example.util.DialerPermissionsStatus
import com.example.util.PermissionHelper

@Composable
fun ContactsScreen(
    viewModel: DialerViewModel,
    onOpenFavoritesTab: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val contacts by viewModel.contacts.collectAsState()
    val favorites by viewModel.favorites.collectAsState()
    val callLogs by viewModel.callLogs.collectAsState()
    val groupingMode by viewModel.contactGroupingMode.collectAsState()
    val selectedRelationshipFilter by viewModel.selectedRelationshipFilter.collectAsState()
    val language by viewModel.currentLanguage.collectAsState()
    val permissionStatus by viewModel.permissionStatus.collectAsState()
    val context = LocalContext.current

    var showContactsRationaleDialog by remember { mutableStateOf(false) }
    var isPermanentlyDenied by remember { mutableStateOf(false) }

    val contactsPermissions = remember { PermissionHelper.contactsPermissionsArray() }
    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshSimsAndSyncHistory(showFeedback = false)
        viewModel.syncContactsNow(showFeedback = true)
    }

    fun requestContactsPermission() {
        val missing = PermissionHelper.getMissingPermissions(context, contactsPermissions)
        if (missing.isEmpty()) {
            viewModel.syncContactsNow(showFeedback = true)
            return
        }
        val permDeniedForever = PermissionHelper.isPermanentlyDenied(context, missing)
        if (permDeniedForever) {
            isPermanentlyDenied = true
            showContactsRationaleDialog = true
        } else {
            PermissionHelper.markPermissionsPrompted(context, missing)
            contactsPermissionLauncher.launch(missing.toTypedArray())
        }
    }

    ContactsScreenContent(
        contacts = contacts,
        favorites = favorites,
        callLogs = callLogs,
        groupingMode = groupingMode,
        selectedRelationshipFilter = selectedRelationshipFilter,
        permissionStatus = permissionStatus,
        language = language,
        onSelectGroupingMode = { viewModel.setContactGroupingMode(it) },
        onSelectRelationshipFilter = { viewModel.setRelationshipFilter(it) },
        onRequestSyncContacts = { requestContactsPermission() },
        onCreateContact = { name, num, email, company, relTag ->
            viewModel.createContact(
                name = name,
                number = num,
                email = email,
                company = company,
                relationshipTag = relTag
            )
        },
        onCallContact = { viewModel.startCall(it.phoneNumber) },
        onSmsContact = { viewModel.sendSms(context, it.phoneNumber) },
        onToggleFavorite = { viewModel.toggleFavorite(it) },
        onDeleteContact = { viewModel.deleteContact(it) },
        onUpdateRelationshipTag = { contact, tag ->
            viewModel.updateContactRelationshipTag(contact, tag)
        },
        onOpenFavoritesTab = onOpenFavoritesTab,
        modifier = modifier
    )

    if (showContactsRationaleDialog) {
        PermissionRationaleDialog(
            language = language,
            status = permissionStatus.copy(hasCallLog = true, hasPhoneState = true, hasCallPhone = true),
            isPermanentlyDenied = isPermanentlyDenied,
            onGrantPermissions = {
                showContactsRationaleDialog = false
                val missing = PermissionHelper.getMissingPermissions(context, contactsPermissions)
                if (missing.isNotEmpty()) {
                    PermissionHelper.markPermissionsPrompted(context, missing)
                    contactsPermissionLauncher.launch(missing.toTypedArray())
                }
            },
            onOpenSettings = {
                showContactsRationaleDialog = false
                context.startActivity(PermissionHelper.createAppSettingsIntent(context))
            },
            onDismiss = { showContactsRationaleDialog = false }
        )
    }
}

@Composable
fun ContactsScreenContent(
    contacts: List<ContactEntity>,
    favorites: List<ContactEntity>,
    callLogs: List<CallLogEntity>,
    groupingMode: ContactGroupingMode,
    selectedRelationshipFilter: String?,
    permissionStatus: DialerPermissionsStatus,
    language: AppLanguage,
    onSelectGroupingMode: (ContactGroupingMode) -> Unit,
    onSelectRelationshipFilter: (String?) -> Unit,
    onRequestSyncContacts: () -> Unit,
    onCreateContact: (name: String, number: String, email: String, company: String, relationshipTag: String) -> Unit,
    onCallContact: (ContactEntity) -> Unit,
    onSmsContact: (ContactEntity) -> Unit,
    onToggleFavorite: (ContactEntity) -> Unit,
    onDeleteContact: (ContactEntity) -> Unit,
    onUpdateRelationshipTag: (ContactEntity, String) -> Unit,
    onOpenFavoritesTab: (() -> Unit)? = null,
    nowMillis: Long = System.currentTimeMillis(),
    modifier: Modifier = Modifier
) {
    var searchContactQuery by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedContactDetails by remember { mutableStateOf<ContactEntity?>(null) }
    val collapsedGroupKeys = remember { mutableStateMapOf<String, Boolean>() }

    val filteredContacts = remember(contacts, searchContactQuery) {
        if (searchContactQuery.isBlank()) {
            contacts
        } else {
            contacts.filter {
                val resolvedTag = ContactGroupingEngine.resolveRelationshipTag(it)
                it.name.contains(searchContactQuery, ignoreCase = true) ||
                    it.phoneNumber.contains(searchContactQuery) ||
                    it.company.contains(searchContactQuery, ignoreCase = true) ||
                    resolvedTag.contains(searchContactQuery, ignoreCase = true)
            }
        }
    }

    val availableRelationshipTags = remember(contacts) {
        ContactGroupingEngine.availableRelationshipTags(contacts)
    }

    val groupedSections = remember(
        filteredContacts,
        callLogs,
        groupingMode,
        selectedRelationshipFilter,
        nowMillis
    ) {
        ContactGroupingEngine.groupContacts(
            contacts = filteredContacts,
            callLogs = callLogs,
            mode = groupingMode,
            nowMillis = nowMillis,
            relationshipFilterTag = selectedRelationshipFilter
        )
    }

    val metricsByContactId = remember(groupedSections) {
        groupedSections.flatMap { it.contacts }.associate { it.contact.id to it.metrics }
    }

    if (showAddDialog) {
        AddContactDialog(
            onDismiss = { showAddDialog = false },
            onSave = { name, num, email, company ->
                onCreateContact(name, num, email, company, "")
            },
            onSaveWithRelationship = { name, num, email, company, relTag ->
                onCreateContact(name, num, email, company, relTag)
            }
        )
    }

    Box(modifier = modifier.fillMaxSize().testTag("contacts_screen")) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search & Add Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchContactQuery,
                    onValueChange = { searchContactQuery = it },
                    placeholder = {
                        Text(
                            if (language == AppLanguage.BENGALI) "কন্টাক্ট বা ট্যাগ খুঁজুন..." else "Search contacts or tags...",
                            fontSize = 13.sp
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_contacts_input")
                )

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = onRequestSyncContacts,
                    modifier = Modifier.testTag("btn_sync_contacts")
                ) {
                    Icon(
                        imageVector = Icons.Default.Sync,
                        contentDescription = "Sync Contacts",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                IconButton(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.testTag("btn_add_contact_top")
                ) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = "Add Contact",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Smart Auto-Grouping Mode Selector
            ContactGroupingModeBar(
                selectedMode = groupingMode,
                availableRelationshipTags = availableRelationshipTags,
                selectedRelationshipFilter = selectedRelationshipFilter,
                language = language,
                onSelectMode = onSelectGroupingMode,
                onSelectRelationshipFilter = onSelectRelationshipFilter
            )

            Spacer(modifier = Modifier.height(4.dp))

            // Contacts Permission Prompt Card if READ_CONTACTS not yet granted
            if (!permissionStatus.hasContacts) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("card_contacts_permission"),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Contacts,
                                contentDescription = "Contacts Permission",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (language == AppLanguage.BENGALI)
                                    "কন্টাক্ট পারমিশন প্রয়োজন"
                                else
                                    "Sync Device Contacts",
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (language == AppLanguage.BENGALI)
                                    "ফোনবুক থেকে কন্টাক্ট আনতে এবং T9 সার্চ করতে অনুমতি দিন"
                                else
                                    "Allow Contacts access to import phonebook & power T9 search",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                lineHeight = 14.sp
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onRequestSyncContacts,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("btn_grant_contacts_permission")
                        ) {
                            Text(
                                text = if (language == AppLanguage.BENGALI) "অনুমতি দিন" else "Allow",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .testTag("contacts_grouped_list"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Favorites horizontal quick strip
                if (favorites.isNotEmpty() && searchContactQuery.isBlank()) {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 2.dp, vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (language == AppLanguage.BENGALI) "প্রিয় কন্টাক্টসমূহ" else "FAVORITES",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (onOpenFavoritesTab != null) {
                                    TextButton(
                                        onClick = onOpenFavoritesTab,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier.testTag("btn_contacts_open_favorites")
                                    ) {
                                        Text(
                                            text = if (language == AppLanguage.BENGALI) "কুইক-ডায়াল গ্রিড →" else "Quick-Dial Grid →",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            LazyRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                items(favorites, key = { "fav_strip_${it.id}" }) { fav ->
                                    FavoriteContactBubble(
                                        contact = fav,
                                        onClick = { onCallContact(fav) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (groupingMode == ContactGroupingMode.ALL) {
                    val flatItems = groupedSections.firstOrNull()?.contacts.orEmpty()
                    item {
                        Text(
                            text = if (language == AppLanguage.BENGALI)
                                "সকল কন্টাক্ট (${flatItems.size})"
                            else
                                "ALL CONTACTS (${flatItems.size})",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp)
                        )
                    }
                    items(flatItems, key = { "all_${it.contact.id}" }) { item ->
                        ContactCard(
                            contact = item.contact,
                            metrics = item.metrics,
                            nowMillis = nowMillis,
                            onCallClick = { onCallContact(item.contact) },
                            onSmsClick = { onSmsContact(item.contact) },
                            onFavoriteToggle = { onToggleFavorite(item.contact) },
                            onClick = { selectedContactDetails = item.contact }
                        )
                    }
                } else {
                    groupedSections.forEach { section ->
                        val isExpanded = collapsedGroupKeys[section.key] != true
                        item(key = "header_${section.key}") {
                            ContactGroupSectionHeader(
                                section = section,
                                mode = groupingMode,
                                isExpanded = isExpanded,
                                language = language,
                                onToggleExpand = {
                                    collapsedGroupKeys[section.key] = isExpanded
                                }
                            )
                        }
                        if (isExpanded) {
                            items(
                                items = section.contacts,
                                key = { "${section.key}_${it.contact.id}" }
                            ) { item ->
                                ContactCard(
                                    contact = item.contact,
                                    metrics = item.metrics,
                                    nowMillis = nowMillis,
                                    onCallClick = { onCallContact(item.contact) },
                                    onSmsClick = { onSmsContact(item.contact) },
                                    onFavoriteToggle = { onToggleFavorite(item.contact) },
                                    onClick = { selectedContactDetails = item.contact }
                                )
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(80.dp))
                }
            }
        }
    }

    // Contact Details Modal with Relationship Tag Editor
    selectedContactDetails?.let { contact ->
        val latestContact = contacts.firstOrNull { it.id == contact.id } ?: contact
        val metrics = metricsByContactId[latestContact.id] ?: ContactInteractionMetrics(
            resolvedRelationshipTag = ContactGroupingEngine.resolveRelationshipTag(latestContact)
        )
        ContactDetailsWithTagDialog(
            contact = latestContact,
            metrics = metrics,
            language = language,
            nowMillis = nowMillis,
            onDismiss = { selectedContactDetails = null },
            onCall = {
                onCallContact(latestContact)
                selectedContactDetails = null
            },
            onSms = {
                onSmsContact(latestContact)
                selectedContactDetails = null
            },
            onToggleFavorite = {
                onToggleFavorite(latestContact)
                selectedContactDetails = latestContact.copy(isFavorite = !latestContact.isFavorite)
            },
            onDelete = {
                onDeleteContact(latestContact)
                selectedContactDetails = null
            },
            onUpdateRelationshipTag = { newTag ->
                onUpdateRelationshipTag(latestContact, newTag)
                selectedContactDetails = latestContact.copy(relationshipTag = newTag)
            }
        )
    }
}
