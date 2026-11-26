package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.RoleConfigMode
import com.example.data.roles.PermissionSectionSpec
import com.example.data.roles.RolePermissionEngine
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.roles.RoleManagementViewModel
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleCreateEditScreen(
    viewModel: RoleManagementViewModel,
    onNavigateBack: () -> Unit,
    onRoleSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val form by viewModel.roleEditorUiState.collectAsStateWithLifecycle()
    val isEditing = form.editingRoleId != null

    BackHandler {
        onNavigateBack()
    }

    Scaffold(
        modifier = modifier.testTag("role_create_edit_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = when {
                                isEditing -> "Edit Role"
                                form.isInlineFromPersonFlow -> "Create Custom Role"
                                else -> "Create Reusable Role"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${form.selectedPermissions.size} permissions selected",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("role_editor_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_role_editor_title),
                        body = stringResource(R.string.help_role_editor_body),
                        testTag = "role_editor_help_btn"
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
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
                            .testTag("role_editor_cancel_btn")
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            viewModel.saveRole { _, _ ->
                                onRoleSaved()
                            }
                        },
                        enabled = form.hasUnsavedChanges && !form.isSaving,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("role_editor_save_btn")
                    ) {
                        Text(if (isEditing) "Save Role" else "Create Role")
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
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

            // Spec I.A.3: When editing a reusable role, show impacted currently assigned people before saving
            if (isEditing && form.impactedMembers.isNotEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = StatusWarningContainer,
                        border = BorderStroke(1.dp, StatusWarning),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("role_edit_impacted_people_banner")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Impacts ${form.impactedMembers.size} Assigned ${if (form.impactedMembers.size == 1) "Person" else "People"}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = StatusWarning
                            )
                            Text(
                                text = "Because roles are reusable, saving changes will immediately update permissions for: ${form.impactedMembers.joinToString(", ") { it.fullName }}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // 1. Role Identity
            item {
                SectionSurfaceCard(title = "ROLE IDENTITY") {
                    OutlinedTextField(
                        value = form.name,
                        onValueChange = viewModel::onRoleNameChange,
                        label = { Text("Role Name *") },
                        placeholder = { Text("e.g., Venue Manager, Bid Reviewer") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("role_name_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = form.description,
                        onValueChange = viewModel::onRoleDescriptionChange,
                        label = { Text("Description (Optional)") },
                        placeholder = { Text("Summarize what this role is responsible for...") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("role_description_input")
                    )
                }
            }

            // 2. Basic / Advanced Configuration Selector (preserves current permissions!)
            item {
                SectionSurfaceCard(title = "PERMISSION CONFIGURATION MODE") {
                    val isAdvanced = form.configMode == RoleConfigMode.ADVANCED
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = !isAdvanced,
                            onClick = { viewModel.onRoleConfigModeChange(RoleConfigMode.BASIC) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("role_mode_basic_btn")
                        ) {
                            Text("Basic")
                        }
                        SegmentedButton(
                            selected = isAdvanced,
                            onClick = { viewModel.onRoleConfigModeChange(RoleConfigMode.ADVANCED) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.testTag("role_mode_advanced_btn")
                        ) {
                            Text("Advanced")
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (isAdvanced) {
                            "Advanced mode exposes granular child permissions. Enabling any Manage action automatically includes the View access required to complete it."
                        } else {
                            "Basic mode shows section-level switches that grant ordinary operations. Switching between Basic and Advanced preserves your current selections."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 3. Permission Section Cards
            items(
                items = RolePermissionEngine.sections,
                key = { it.id }
            ) { section ->
                PermissionSectionCard(
                    section = section,
                    isAdvancedMode = form.configMode == RoleConfigMode.ADVANCED,
                    selectedPermissions = form.selectedPermissions,
                    onToggleBasic = { enabled ->
                        viewModel.onToggleSectionBasic(section.id, enabled)
                    },
                    onToggleAdvancedOption = { key, enabled ->
                        viewModel.onToggleSinglePermissionAdvanced(key, enabled)
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
internal fun PermissionSectionCard(
    section: PermissionSectionSpec,
    isAdvancedMode: Boolean,
    selectedPermissions: Set<String>,
    onToggleBasic: (Boolean) -> Unit,
    onToggleAdvancedOption: (String, Boolean) -> Unit,
    testTagPrefix: String = "role"
) {
    val activeInSection = selectedPermissions.count { it in section.allKeys }
    val allOrdinaryEnabled = section.ordinaryKeys.all { it in selectedPermissions }
    val hasPartialCustom = activeInSection > 0 && !allOrdinaryEnabled

    SectionSurfaceCard(title = section.title.uppercase()) {
        if (!isAdvancedMode) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = section.basicSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (hasPartialCustom) {
                        StatusBadgePill(
                            label = "Custom ($activeInSection/${section.options.size})",
                            containerColor = StatusWarningContainer,
                            contentColor = StatusWarning
                        )
                    } else if (activeInSection > 0) {
                        StatusBadgePill(
                            label = "Enabled ($activeInSection permissions)",
                            containerColor = StatusActiveContainer,
                            contentColor = StatusActive
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = allOrdinaryEnabled,
                    onCheckedChange = onToggleBasic,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StatusActive,
                        checkedTrackColor = StatusActiveContainer
                    ),
                    modifier = Modifier.testTag("${testTagPrefix}_basic_switch_${section.id}")
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                section.options.forEachIndexed { idx, option ->
                    val checked = option.key in selectedPermissions
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onToggleAdvancedOption(option.key, !checked) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggleAdvancedOption(option.key, it) },
                            modifier = Modifier.testTag("${testTagPrefix}_adv_checkbox_${option.key}")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(top = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (option.isOptional) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = "Optional",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = option.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (idx < section.options.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
            }
        }
    }
}
