package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer
import com.example.ui.theme.StatusUpcoming
import com.example.ui.theme.StatusUpcomingContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer

/**
 * Reusable Contact Information sharing card for Owner / Seller View and Customer View.
 *
 * When enabled by both parties, exposes the counterparty's personal Name, Email, and Phone
 * along with direct Call, Message, and Email actions (with safe clipboard fallback).
 */
@Composable
fun ContactInformationSharingCard(
    isOwnerView: Boolean,
    mySharingEnabled: Boolean,
    otherPartySharingEnabled: Boolean,
    myName: String,
    myEmail: String,
    myPhone: String,
    otherPartyName: String,
    otherPartyEmail: String,
    otherPartyPhone: String,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    onToggleSharing: (Boolean) -> Unit = {},
    onUpdateMyContact: (name: String, email: String, phone: String) -> Unit = { _, _, _ -> },
    onFeedbackMessage: (String) -> Unit = {},
    testTagPrefix: String = "contact_sharing"
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var showEditDialog by remember { mutableStateOf(false) }

    val otherPartyRole = if (isOwnerView) "Bidder" else "Venue Owner"
    val mutualActive = mySharingEnabled && otherPartySharingEnabled

    val (badgeBg, badgeFg, badgeLabel) = when {
        mutualActive -> Triple(StatusActiveContainer, StatusActive, "Direct Contact Active")
        mySharingEnabled -> Triple(
            StatusWarningContainer,
            StatusWarning,
            "Your Info Shared • Waiting for $otherPartyRole"
        )
        otherPartySharingEnabled -> Triple(
            StatusUpcomingContainer,
            StatusUpcoming,
            "$otherPartyRole Enabled Sharing • Turn On to Connect"
        )
        else -> Triple(StatusDisabledContainer, StatusDisabled, "Contact Information Private")
    }

    SectionSurfaceCard(
        title = "CONTACT INFORMATION",
        modifier = modifier.testTag("${testTagPrefix}_section")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Enable Contact Information",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "When enabled by both parties, you can speak directly using your personal contact information.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!readOnly) {
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = mySharingEnabled,
                    onCheckedChange = onToggleSharing,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StatusActive,
                        checkedTrackColor = StatusActiveContainer
                    ),
                    modifier = Modifier
                        .testTag("${testTagPrefix}_toggle")
                        .semantics { contentDescription = "Enable contact information sharing" }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        StatusBadgePill(
            label = badgeLabel,
            containerColor = badgeBg,
            contentColor = badgeFg
        )

        // Counterparty personal contact info + Call / Message / Email actions when mutually enabled
        if (mutualActive) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StatusActiveContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, StatusActive.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("${testTagPrefix}_counterparty_card")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$otherPartyRole Contact Details",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = StatusActive
                    )

                    ContactDetailRow(
                        icon = Icons.Default.Person,
                        text = otherPartyName.ifBlank { otherPartyRole }
                    )
                    if (otherPartyEmail.isNotBlank()) {
                        ContactDetailRow(
                            icon = Icons.Default.Email,
                            text = otherPartyEmail
                        )
                    }
                    if (otherPartyPhone.isNotBlank()) {
                        ContactDetailRow(
                            icon = Icons.Default.Phone,
                            text = otherPartyPhone
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // 1/3-width action row -> Text words ONLY (3-tier Button Labelling Uniformity Rule)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val phone = otherPartyPhone.trim()
                                if (phone.isBlank()) {
                                    onFeedbackMessage("No phone number provided.")
                                } else {
                                    val launched = runCatching {
                                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone"))
                                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                    }.isSuccess
                                    if (!launched) {
                                        clipboard.setText(AnnotatedString(phone))
                                        onFeedbackMessage("Phone number copied: $phone")
                                    }
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("${testTagPrefix}_call_btn")
                        ) {
                            Text("Call", maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = {
                                val phone = otherPartyPhone.trim()
                                if (phone.isBlank()) {
                                    onFeedbackMessage("No phone number provided.")
                                } else {
                                    val launched = runCatching {
                                        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$phone"))
                                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                    }.isSuccess
                                    if (!launched) {
                                        clipboard.setText(AnnotatedString(phone))
                                        onFeedbackMessage("Phone number copied for messaging: $phone")
                                    }
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("${testTagPrefix}_message_btn")
                        ) {
                            Text("Message", maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedButton(
                            onClick = {
                                val email = otherPartyEmail.trim()
                                if (email.isBlank()) {
                                    onFeedbackMessage("No email address provided.")
                                } else {
                                    val launched = runCatching {
                                        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email"))
                                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        context.startActivity(intent)
                                    }.isSuccess
                                    if (!launched) {
                                        clipboard.setText(AnnotatedString(email))
                                        onFeedbackMessage("Email copied: $email")
                                    }
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("${testTagPrefix}_email_btn")
                        ) {
                            Text("Email", maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Own shared contact summary + edit action
        if (mySharingEnabled) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Your Shared Contact Info",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (!readOnly) {
                            // Compact button -> Icon ONLY
                            IconButton(
                                onClick = { showEditDialog = true },
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("${testTagPrefix}_edit_my_info_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = "Edit your shared contact info",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ContactDetailRow(icon = Icons.Default.Person, text = myName.ifBlank { "Not set" })
                    ContactDetailRow(icon = Icons.Default.Email, text = myEmail.ifBlank { "Not set" })
                    ContactDetailRow(icon = Icons.Default.Phone, text = myPhone.ifBlank { "Not set" })
                }
            }
        }
    }

    if (showEditDialog) {
        var draftName by remember(myName) { mutableStateOf(myName) }
        var draftEmail by remember(myEmail) { mutableStateOf(myEmail) }
        var draftPhone by remember(myPhone) { mutableStateOf(myPhone) }
        var errorText by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = {
                Text(
                    text = "Edit Your Contact Info",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = {
                            draftName = it
                            errorText = null
                        },
                        label = { Text("Full Name *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_edit_name_input")
                    )
                    OutlinedTextField(
                        value = draftEmail,
                        onValueChange = {
                            draftEmail = it
                            errorText = null
                        },
                        label = { Text("Email Address *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_edit_email_input")
                    )
                    OutlinedTextField(
                        value = draftPhone,
                        onValueChange = {
                            draftPhone = it
                            errorText = null
                        },
                        label = { Text("Phone Number *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("${testTagPrefix}_edit_phone_input")
                    )
                    if (errorText != null) {
                        Text(
                            text = errorText!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmedName = draftName.trim()
                        val trimmedEmail = draftEmail.trim()
                        val trimmedPhone = draftPhone.trim()
                        if (trimmedName.isBlank() || trimmedEmail.isBlank() || trimmedPhone.isBlank()) {
                            errorText = "Please enter your name, email, and phone number."
                        } else {
                            showEditDialog = false
                            onUpdateMyContact(trimmedName, trimmedEmail, trimmedPhone)
                        }
                    },
                    modifier = Modifier.testTag("${testTagPrefix}_edit_save_btn")
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ContactDetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
