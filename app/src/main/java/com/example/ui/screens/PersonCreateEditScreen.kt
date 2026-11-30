package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.SpaceAccessScopeType
import com.example.data.roles.RolePermissionEngine
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.roles.RoleManagementViewModel
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonCreateEditScreen(
    viewModel: RoleManagementViewModel,
    onNavigateBack: () -> Unit,
    onPersonSaved: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val form by viewModel.personFormUiState.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val isEditing = form.editingMemberId != null

    var passwordVisible by remember { mutableStateOf(false) }
    var spacesDropdownExpanded by remember { mutableStateOf(false) }
    var isCustomRoleExpanded by remember { mutableStateOf(true) }

    val allSpaceIds = remember(uiState.spaces) {
        uiState.spaces.map { it.id }.toSet()
    }
    val selectedSpaces = remember(uiState.spaces, form.scopeType, form.selectedSpaceIds) {
        if (form.scopeType == SpaceAccessScopeType.ALL_SPACES) {
            uiState.spaces
        } else {
            uiState.spaces.filter { it.id in form.selectedSpaceIds }
        }
    }
    val selectedSpaceCount = selectedSpaces.size
    val spacesDisplayValue = when {
        selectedSpaceCount == 0 -> ""
        selectedSpaceCount == 1 -> selectedSpaces.first().name
        else -> "${selectedSpaces.first().name} and more"
    }

    BackHandler {
        onNavigateBack()
    }

    Scaffold(
        modifier = modifier.testTag("person_create_edit_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isEditing) "Edit Team Member" else "Add Team Member",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "OWNER / SELLER MODE • Team Access",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("person_editor_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_person_editor_title),
                        body = stringResource(R.string.help_person_editor_body),
                        testTag = "person_editor_help_btn"
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 4.dp
            ) {
                // 1/2-width buttons -> Text words only (Tier 2 uniformity rule)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("person_editor_cancel_btn")
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { viewModel.savePersonAssignment(onPersonSaved) },
                        enabled = form.hasUnsavedChanges && !form.isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("person_editor_save_btn")
                    ) {
                        Text(if (isEditing) "Save Changes" else "Add Member")
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (form.validationError != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusErrorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = form.validationError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusError,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Section 1: Person & Account Credentials
            item {
                SectionSurfaceCard(title = "PERSON INFORMATION") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = form.fullName,
                            onValueChange = viewModel::onPersonNameChange,
                            label = { Text("Full Name *") },
                            placeholder = { Text("e.g., Jordan Lee") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("person_name_input")
                        )

                        OutlinedTextField(
                            value = form.email,
                            onValueChange = viewModel::onPersonEmailChange,
                            label = { Text("Email Address *") },
                            placeholder = { Text("e.g., jordan@venuebay.com") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("person_email_input")
                        )

                        OutlinedTextField(
                            value = form.contactNumber,
                            onValueChange = viewModel::onPersonContactNumberChange,
                            label = { Text("Contact Number *") },
                            placeholder = { Text("e.g., +1 555 234 5678") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("person_contact_number_input")
                        )

                        OutlinedTextField(
                            value = form.password,
                            onValueChange = viewModel::onPersonPasswordChange,
                            label = {
                                Text(if (isEditing) "New Password (Optional)" else "Password *")
                            },
                            placeholder = {
                                Text(
                                    if (isEditing) {
                                        "Leave blank to keep current password"
                                    } else {
                                        "Minimum 6 characters"
                                    }
                                )
                            },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            trailingIcon = {
                                IconButton(
                                    onClick = { passwordVisible = !passwordVisible },
                                    modifier = Modifier.testTag("person_password_toggle_btn")
                                ) {
                                    Icon(
                                        imageVector = if (passwordVisible) {
                                            Icons.Default.VisibilityOff
                                        } else {
                                            Icons.Default.Visibility
                                        },
                                        contentDescription = if (passwordVisible) {
                                            "Hide password"
                                        } else {
                                            "Show password"
                                        }
                                    )
                                }
                            },
                            supportingText = {
                                Text(
                                    text = if (isEditing) {
                                        "Stored securely as a password hash. Leave blank to keep unchanged."
                                    } else {
                                        "Minimum 6 characters. Stored securely as a password hash."
                                    }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("person_password_input")
                        )
                    }
                }
            }

            // Section 2: Roles (Predefined vs Custom Tab)
            item {
                SectionSurfaceCard(title = "ROLE") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SecondaryTabRow(
                            selectedTabIndex = form.roleAssignmentTab,
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            Tab(
                                selected = form.roleAssignmentTab == 0,
                                onClick = { viewModel.onPersonRoleAssignmentTabChange(0) },
                                text = {
                                    Text(
                                        text = "Predefined",
                                        fontWeight = if (form.roleAssignmentTab == 0) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("person_role_tab_predefined")
                            )
                            Tab(
                                selected = form.roleAssignmentTab == 1,
                                onClick = { viewModel.onPersonRoleAssignmentTabChange(1) },
                                text = {
                                    Text(
                                        text = "Custom",
                                        fontWeight = if (form.roleAssignmentTab == 1) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag("person_role_tab_custom")
                            )
                        }

                        if (form.roleAssignmentTab == 0) {
                            // Predefined tab: show all saved roles directly below in checkbox format
                            if (uiState.roles.isEmpty()) {
                                Text(
                                    text = "No predefined roles exist yet. Switch to the Custom tab to configure permissions for this member.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 6.dp)
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    uiState.roles.forEachIndexed { idx, roleItem ->
                                        val isChecked = roleItem.role.id in form.selectedRoleIds
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { viewModel.onPersonToggleRole(roleItem.role.id) }
                                                .padding(vertical = 6.dp, horizontal = 4.dp)
                                                .testTag("person_predefined_role_checkbox_${roleItem.role.id}"),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Checkbox(
                                                checked = isChecked,
                                                onCheckedChange = { viewModel.onPersonToggleRole(roleItem.role.id) }
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = roleItem.role.name,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = if (isChecked) FontWeight.Bold else FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f, fill = false)
                                                    )
                                                    if (!roleItem.role.isActive) {
                                                        StatusBadgePill(
                                                            label = "Inactive",
                                                            containerColor = StatusDisabledContainer,
                                                            contentColor = StatusDisabled
                                                        )
                                                    }
                                                }
                                                Text(
                                                    text = if (roleItem.role.description.isNotBlank()) {
                                                        "${roleItem.permissions.size} permissions • ${roleItem.role.description}"
                                                    } else {
                                                        "${roleItem.permissions.size} permissions"
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (idx < uiState.roles.lastIndex) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Custom tab: collapsible inline role builder taken from Create Reusable Role
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { isCustomRoleExpanded = !isCustomRoleExpanded }
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                        .testTag("person_custom_role_collapse_header"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "Custom Role Configuration",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${form.customPermissions.size} permissions selected • ${if (form.customAdvancedEnabled) "Advanced" else "Basic"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isCustomRoleExpanded) {
                                            Icons.Default.ExpandLess
                                        } else {
                                            Icons.Default.ExpandMore
                                        },
                                        contentDescription = if (isCustomRoleExpanded) {
                                            "Collapse custom role options"
                                        } else {
                                            "Expand custom role options"
                                        },
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            AnimatedVisibility(
                                visible = isCustomRoleExpanded,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut()
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    OutlinedTextField(
                                        value = form.customRoleName,
                                        onValueChange = viewModel::onPersonCustomRoleNameChange,
                                        label = { Text("Custom Role Name *") },
                                        placeholder = { Text("e.g., Weekend Venue Lead") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("person_custom_role_name_input")
                                    )

                                    OutlinedTextField(
                                        value = form.customRoleDescription,
                                        onValueChange = viewModel::onPersonCustomRoleDescriptionChange,
                                        label = { Text("Description (Optional)") },
                                        placeholder = { Text("Summarize what this custom role handles...") },
                                        minLines = 2,
                                        maxLines = 3,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("person_custom_role_desc_input")
                                    )

                                    // Enable Advanced Toggle (Basic vs Advanced)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    viewModel.onPersonCustomAdvancedToggle(!form.customAdvancedEnabled)
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = "Enable Advanced",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = if (form.customAdvancedEnabled) {
                                                        "Showing granular permissions for Event Spaces, Schedule, Bids, Confirmed Bookings & Payouts, and Role Management."
                                                    } else {
                                                        "Showing Basic section toggles. Turn on for granular permissions."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Switch(
                                                checked = form.customAdvancedEnabled,
                                                onCheckedChange = viewModel::onPersonCustomAdvancedToggle,
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = StatusActive,
                                                    checkedTrackColor = StatusActiveContainer
                                                ),
                                                modifier = Modifier.testTag("person_custom_enable_advanced_switch")
                                            )
                                        }
                                    }

                                    // Basic or Advanced Permission Sections (reused from Create Reusable Role)
                                    RolePermissionEngine.sections.forEach { section ->
                                        PermissionSectionCard(
                                            section = section,
                                            isAdvancedMode = form.customAdvancedEnabled,
                                            selectedPermissions = form.customPermissions,
                                            onToggleBasic = { enabled ->
                                                viewModel.onPersonCustomToggleSectionBasic(section.id, enabled)
                                            },
                                            onToggleAdvancedOption = { key, enabled ->
                                                viewModel.onPersonCustomTogglePermissionAdvanced(key, enabled)
                                            },
                                            testTagPrefix = "person_custom_role"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 3: Event Spaces Dropdown with clean +X count indicator (no "All Event Spaces" tag)
            item {
                SectionSurfaceCard(title = "EVENT SPACES ACCESS") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ExposedDropdownMenuBox(
                            expanded = spacesDropdownExpanded,
                            onExpandedChange = { spacesDropdownExpanded = it },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = spacesDisplayValue,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Select Event Spaces *") },
                                placeholder = { Text("Choose event spaces") },
                                trailingIcon = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(end = 4.dp)
                                    ) {
                                        if (selectedSpaceCount > 0) {
                                            StatusBadgePill(
                                                label = "+$selectedSpaceCount",
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.testTag("person_spaces_count_badge")
                                            )
                                        }
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = spacesDropdownExpanded)
                                    }
                                },
                                modifier = Modifier
                                    .menuAnchor()
                                    .fillMaxWidth()
                                    .testTag("person_spaces_dropdown")
                            )

                            ExposedDropdownMenu(
                                expanded = spacesDropdownExpanded,
                                onDismissRequest = { spacesDropdownExpanded = false }
                            ) {
                                val allChecked = form.scopeType == SpaceAccessScopeType.ALL_SPACES
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Checkbox(
                                            checked = allChecked,
                                            onCheckedChange = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    },
                                    text = {
                                        Column {
                                            Text(
                                                text = "Select All (${uiState.spaces.size})",
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "Includes all current and future event spaces",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    onClick = { viewModel.onPersonToggleAllSpaces(!allChecked) },
                                    modifier = Modifier.testTag("person_space_option_all")
                                )

                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                if (uiState.spaces.isEmpty()) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = "No event spaces created yet",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        },
                                        enabled = false,
                                        onClick = {}
                                    )
                                } else {
                                    uiState.spaces.forEach { space ->
                                        val isSpaceChecked = allChecked || space.id in form.selectedSpaceIds
                                        DropdownMenuItem(
                                            leadingIcon = {
                                                Checkbox(
                                                    checked = isSpaceChecked,
                                                    onCheckedChange = null,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            },
                                            text = {
                                                Column {
                                                    Text(
                                                        text = space.name,
                                                        fontWeight = if (isSpaceChecked) FontWeight.SemiBold else FontWeight.Normal,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (space.address.isNotBlank()) {
                                                        Text(
                                                            text = space.address,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            },
                                            onClick = {
                                                viewModel.onPersonToggleSpaceScope(
                                                    spaceId = space.id,
                                                    allSpaceIds = allSpaceIds
                                                )
                                            },
                                            modifier = Modifier.testTag("person_space_option_${space.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
