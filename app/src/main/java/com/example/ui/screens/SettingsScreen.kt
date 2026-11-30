package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.settings.AppSettingsDefaults
import com.example.data.settings.AppThemeMode
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.customer.MarketplaceSortOption
import com.example.ui.settings.ChangePasswordUiState
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer

/**
 * Reusable 3-way highlight-only App Theme selector (System Default | Light | Dark),
 * shared across Customer Settings, Owner Settings, and Team Member Profile.
 */
@Composable
fun AppThemeSelectorRow(
    selectedMode: AppThemeMode,
    onSelectMode: (AppThemeMode) -> Unit,
    testTagPrefix: String = "theme_mode",
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppThemeMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    width = if (selected) 1.5.dp else 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectMode(mode) }
                    .testTag("${testTagPrefix}_${mode.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (mode == AppThemeMode.SYSTEM) "System" else mode.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Role-scoped Settings screen strictly controlling real existing VenueBay features:
 * - Customer View: Appearance, Explore Default Sort, Bidding Contact Sharing Default, Change Password.
 * - Owner / Seller View (Account Owner): Appearance, New Event Space Defaults (Currency, Slot Duration, Pricing Mode),
 *   Negotiation Contact Sharing Default, Change Password.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    isOwnerMode: Boolean,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val passwordUiState by viewModel.changePasswordState.collectAsStateWithLifecycle()
    val rolePrefix = if (isOwnerMode) "owner" else "customer"
    var showChangePasswordDialog by remember { mutableStateOf(false) }

    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            accountLabel = if (isOwnerMode) "Owner Account" else "Customer Account",
            uiState = passwordUiState,
            onClearError = viewModel::clearPasswordError,
            onDismiss = {
                viewModel.clearPasswordError()
                showChangePasswordDialog = false
            },
            onConfirm = { current, next, confirm ->
                viewModel.changePassword(
                    isOwnerAccount = isOwnerMode,
                    currentPassword = current,
                    newPassword = next,
                    confirmPassword = confirm,
                    onSuccess = { msg ->
                        showChangePasswordDialog = false
                        onShowMessage(msg)
                    }
                )
            }
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("${rolePrefix}_settings_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Appearance (Device-Level Aesthetic)
        item {
            SectionSurfaceCard(title = "APPEARANCE") {
                Text(
                    text = "App Theme",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Choose how VenueBay looks on this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                AppThemeSelectorRow(
                    selectedMode = settings.themeMode,
                    onSelectMode = { mode ->
                        viewModel.setThemeMode(mode)
                    },
                    testTagPrefix = "${rolePrefix}_settings_theme"
                )
            }
        }

        if (!isOwnerMode) {
            // 2. Customer Explore Default Sort
            item {
                var sortMenuExpanded by remember { mutableStateOf(false) }
                SectionSurfaceCard(title = "DISCOVERY PREFERENCES") {
                    Text(
                        text = "Default Explore Sort Order",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Sets the default sort order used when browsing venues on Explore.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    ExposedDropdownMenuBox(
                        expanded = sortMenuExpanded,
                        onExpandedChange = { sortMenuExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = settings.customerDefaultSort.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Default Sort") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = sortMenuExpanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                                .testTag("customer_settings_default_sort_field")
                        )
                        ExposedDropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false }
                        ) {
                            MarketplaceSortOption.entries.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option.label) },
                                    onClick = {
                                        viewModel.setCustomerDefaultSort(option)
                                        sortMenuExpanded = false
                                        onShowMessage("Default Explore sort set to ${option.label}.")
                                    },
                                    modifier = Modifier.testTag("customer_settings_sort_${option.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }

            // 3. Customer Bidding Privacy Default
            item {
                SectionSurfaceCard(title = "BIDDING PRIVACY") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Enable Contact Sharing",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Pre-enables \"Enable Contact Information\" when starting a new bid. You can still change it per bid.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = settings.customerAutoShareContact,
                            onCheckedChange = { enabled ->
                                viewModel.setCustomerAutoShareContact(enabled)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StatusActive,
                                checkedTrackColor = StatusActiveContainer
                            ),
                            modifier = Modifier
                                .testTag("customer_settings_auto_contact_switch")
                                .semantics {
                                    contentDescription = "Auto-enable contact sharing on new bids"
                                }
                        )
                    }
                }
            }
        } else {
            // 2. Owner New Event Space Defaults
            item {
                var currencyExpanded by remember { mutableStateOf(false) }
                var slotPresetExpanded by remember { mutableStateOf(false) }

                SectionSurfaceCard(title = "NEW EVENT SPACE DEFAULTS") {
                    Text(
                        text = "Pre-fills new listings in Create Event Space without changing existing spaces.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Default Currency
                    ExposedDropdownMenuBox(
                        expanded = currencyExpanded,
                        onExpandedChange = { currencyExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = settings.ownerDefaultCurrency,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Default Currency") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = currencyExpanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                                .testTag("owner_settings_currency_field")
                        )
                        ExposedDropdownMenu(
                            expanded = currencyExpanded,
                            onDismissRequest = { currencyExpanded = false }
                        ) {
                            AppSettingsDefaults.CURRENCY_OPTIONS.forEach { currency ->
                                DropdownMenuItem(
                                    text = { Text(currency) },
                                    onClick = {
                                        viewModel.setOwnerDefaultCurrency(currency)
                                        currencyExpanded = false
                                    },
                                    modifier = Modifier.testTag("owner_settings_currency_${currency.lowercase()}")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Default Slot Duration Preset
                    ExposedDropdownMenuBox(
                        expanded = slotPresetExpanded,
                        onExpandedChange = { slotPresetExpanded = it }
                    ) {
                        OutlinedTextField(
                            value = settings.ownerSlotPreset.label,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Default Time-Slot Duration") },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = slotPresetExpanded)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor()
                                .testTag("owner_settings_slot_preset_field")
                        )
                        ExposedDropdownMenu(
                            expanded = slotPresetExpanded,
                            onDismissRequest = { slotPresetExpanded = false }
                        ) {
                            AppSettingsDefaults.SLOT_DURATION_PRESETS.forEach { preset ->
                                DropdownMenuItem(
                                    text = { Text(preset.label) },
                                    onClick = {
                                        viewModel.setOwnerDefaultSlotPreset(preset)
                                        slotPresetExpanded = false
                                    },
                                    modifier = Modifier.testTag("owner_settings_slot_${preset.id.lowercase()}")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(12.dp))

                    // Default Pricing Mode
                    Text(
                        text = "Default Pricing Mode",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            true to "Bidding Open",
                            false to "Fixed Rate"
                        ).forEach { (isBidding, label) ->
                            val selected = settings.ownerDefaultBiddingEnabled == isBidding
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { viewModel.setOwnerDefaultBiddingEnabled(isBidding) }
                                    .testTag(
                                        if (isBidding) {
                                            "owner_settings_mode_bidding"
                                        } else {
                                            "owner_settings_mode_fixed"
                                        }
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. Owner Negotiation Privacy Default
            item {
                SectionSurfaceCard(title = "NEGOTIATION PRIVACY") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Auto-Enable Contact Sharing",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Automatically enables Owner contact sharing on newly received bids. Direct calls and messages still require the customer to enable sharing too.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = settings.ownerAutoShareContact,
                            onCheckedChange = { enabled ->
                                viewModel.setOwnerAutoShareContact(enabled)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StatusActive,
                                checkedTrackColor = StatusActiveContainer
                            ),
                            modifier = Modifier
                                .testTag("owner_settings_auto_contact_switch")
                                .semantics {
                                    contentDescription = "Auto-enable owner contact sharing on new bids"
                                }
                        )
                    }
                }
            }
        }

        // 4. Account Security (Change Password)
        item {
            SectionSurfaceCard(title = "ACCOUNT SECURITY") {
                Text(
                    text = if (isOwnerMode) {
                        "Update the password used to log in to your Owner account."
                    } else {
                        "Update the password used to log in to your Customer account."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                // Full-width row button -> Icon + descriptive words
                OutlinedButton(
                    onClick = {
                        viewModel.clearPasswordError()
                        showChangePasswordDialog = true
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("${rolePrefix}_settings_change_password_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Change Password",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
    }
}

@Composable
private fun ChangePasswordDialog(
    accountLabel: String,
    uiState: ChangePasswordUiState,
    onClearError: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (current: String, next: String, confirm: String) -> Unit
) {
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showCurrent by remember { mutableStateOf(false) }
    var showNew by remember { mutableStateOf(false) }
    var showConfirm by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!uiState.isSubmitting) onDismiss() },
        title = { Text("Change Password") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = accountLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = currentPassword,
                    onValueChange = {
                        currentPassword = it
                        if (uiState.errorMessage != null) onClearError()
                    },
                    label = { Text("Current Password") },
                    singleLine = true,
                    visualTransformation = if (showCurrent) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showCurrent = !showCurrent }) {
                            Icon(
                                imageVector = if (showCurrent) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showCurrent) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_password_current_input")
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        if (uiState.errorMessage != null) onClearError()
                    },
                    label = { Text("New Password (min 6 chars)") },
                    singleLine = true,
                    visualTransformation = if (showNew) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showNew = !showNew }) {
                            Icon(
                                imageVector = if (showNew) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showNew) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_password_new_input")
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        if (uiState.errorMessage != null) onClearError()
                    },
                    label = { Text("Confirm New Password") },
                    singleLine = true,
                    visualTransformation = if (showConfirm) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showConfirm = !showConfirm }) {
                            Icon(
                                imageVector = if (showConfirm) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (showConfirm) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_password_confirm_input")
                )
                if (!uiState.errorMessage.isNullOrBlank()) {
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("change_password_error_text")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(currentPassword, newPassword, confirmPassword) },
                enabled = !uiState.isSubmitting &&
                    currentPassword.isNotBlank() &&
                    newPassword.isNotBlank() &&
                    confirmPassword.isNotBlank(),
                modifier = Modifier.testTag("change_password_save_btn")
            ) {
                if (uiState.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text("Update")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !uiState.isSubmitting,
                modifier = Modifier.testTag("change_password_cancel_btn")
            ) {
                Text("Cancel")
            }
        }
    )
}
