package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ContactEntity
import com.example.ui.theme.AvatarColors
import com.example.ui.theme.CallGreen
import com.example.ui.theme.SpamRed
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.AppLanguage
import com.example.util.FavoritesQuickDialManager

@Composable
fun FavoriteQuickActionsDialog(
    contact: ContactEntity,
    slotIndex: Int,
    totalFavorites: Int,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onCallSim1: () -> Unit,
    onCallSim2: () -> Unit,
    onSms: () -> Unit,
    onMoveEarlier: () -> Unit,
    onMoveLater: () -> Unit,
    onPinFirst: () -> Unit,
    onRemoveFavorite: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("dialog_favorite_actions"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Favorite",
                    tint = WarningAmber,
                    modifier = Modifier.size(22.dp)
                )
                Column {
                    Text(
                        text = contact.name,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (language == AppLanguage.BENGALI)
                            "কুইক-ডায়াল স্লট #${slotIndex + 1}"
                        else
                            "Quick-Dial Slot #${slotIndex + 1} of $totalFavorites",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${contact.phoneNumber} • ${contact.label}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                if (contact.company.isNotBlank()) {
                    Text(
                        text = contact.company,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (contact.notes.isNotBlank()) {
                    Text(
                        text = contact.notes,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Speed-dial slot ordering controls
                if (totalFavorites > 1) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (language == AppLanguage.BENGALI)
                                    "কুইক-ডায়াল অবস্থান পরিবর্তন"
                                else
                                    "Quick-Dial Slot Order",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onMoveEarlier,
                                    enabled = slotIndex > 0,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("btn_move_fav_earlier")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = "Move Earlier",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text("Earlier", fontSize = 11.sp)
                                }

                                OutlinedButton(
                                    onClick = onMoveLater,
                                    enabled = slotIndex < totalFavorites - 1,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("btn_move_fav_later")
                                ) {
                                    Text("Later", fontSize = 11.sp)
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Move Later",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                OutlinedButton(
                                    onClick = onPinFirst,
                                    enabled = slotIndex > 0,
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("btn_pin_fav_first")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.PushPin,
                                        contentDescription = "Pin to Slot #1",
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text("#1", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                // Dual-SIM instant dial choices
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onCallSim1,
                        colors = ButtonDefaults.buttonColors(containerColor = CallGreen),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_fav_call_sim1")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = "Call SIM 1", modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("SIM 1", fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = onCallSim2,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_fav_call_sim2")
                    ) {
                        Icon(Icons.Default.Call, contentDescription = "Call SIM 2", modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("SIM 2", fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(
                onClick = onSms,
                modifier = Modifier.testTag("btn_fav_dialog_sms")
            ) {
                Icon(Icons.AutoMirrored.Filled.Message, contentDescription = "SMS", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("SMS")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onRemoveFavorite,
                colors = ButtonDefaults.textButtonColors(contentColor = SpamRed),
                modifier = Modifier.testTag("btn_remove_favorite")
            ) {
                Icon(Icons.Outlined.StarOutline, contentDescription = "Unstar", modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(if (language == AppLanguage.BENGALI) "সরান" else "Unstar")
            }
        }
    )
}

@Composable
fun AddFavoritesPickerDialog(
    nonFavoriteContacts: List<ContactEntity>,
    language: AppLanguage,
    onDismiss: () -> Unit,
    onStarContact: (ContactEntity) -> Unit,
    onCreateNewFavorite: () -> Unit
) {
    var pickerQuery by remember { mutableStateOf("") }
    val filtered = remember(nonFavoriteContacts, pickerQuery) {
        FavoritesQuickDialManager.filterContacts(nonFavoriteContacts, pickerQuery)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("dialog_add_favorites_picker"),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (language == AppLanguage.BENGALI) "প্রিয়তে যুক্ত করুন" else "Add to Favorites",
                    fontWeight = FontWeight.Bold
                )
                TextButton(
                    onClick = onCreateNewFavorite,
                    modifier = Modifier.testTag("btn_create_new_favorite")
                ) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = "New Starred Contact",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (language == AppLanguage.BENGALI) "নতুন" else "New", fontSize = 12.sp)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = pickerQuery,
                    onValueChange = { pickerQuery = it },
                    placeholder = {
                        Text(
                            if (language == AppLanguage.BENGALI) "নাম বা নম্বর খুঁজুন..." else "Search contacts to star...",
                            fontSize = 13.sp
                        )
                    },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = "Search contacts")
                    },
                    trailingIcon = {
                        if (pickerQuery.isNotEmpty()) {
                            IconButton(onClick = { pickerQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_picker_search")
                )

                if (filtered.isEmpty()) {
                    Text(
                        text = if (nonFavoriteContacts.isEmpty()) {
                            if (language == AppLanguage.BENGALI)
                                "সব কন্টাক্ট ইতিমধ্যে প্রিয় তালিকায় আছে।"
                            else
                                "All saved contacts are already starred."
                        } else {
                            if (language == AppLanguage.BENGALI)
                                "কোনো কন্টাক্ট পাওয়া যায়নি।"
                            else
                                "No matching contacts found."
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filtered, key = { it.id }) { contact ->
                            val bg = AvatarColors[contact.avatarColorIndex.mod(AvatarColors.size)]
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onStarContact(contact) }
                                    .testTag("btn_pick_favorite_${contact.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(bg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = contact.name.trim().take(1).uppercase(),
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = contact.name,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = contact.phoneNumber,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Outlined.StarOutline,
                                        contentDescription = "Add ${contact.name} to favorites",
                                        tint = WarningAmber
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(if (language == AppLanguage.BENGALI) "বন্ধ করুন" else "Done")
            }
        }
    )
}
