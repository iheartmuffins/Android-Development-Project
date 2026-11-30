package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.EventSpaceEntity
import com.example.data.model.RoleConfigMode
import com.example.data.model.SpaceAccessScopeType
import com.example.data.model.TeamActivityLogEntity
import com.example.data.model.TeamMemberEntity
import com.example.data.model.TeamMemberStatus
import com.example.data.model.TeamRoleEntity
import com.example.data.roles.RoleActivityFilterEngine
import com.example.data.roles.RolePermissionEngine
import com.example.data.roles.TeamActivityFilterState
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.TeamActivityHistoryPanel
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PersonDetailScreen(
    member: TeamMemberEntity,
    assignedRoles: List<TeamRoleEntity>,
    spaces: List<EventSpaceEntity>,
    activityLogs: List<TeamActivityLogEntity> = emptyList(),
    selectedTab: Int = 0, // 0 = Permissions, 1 = History
    onSelectTab: (Int) -> Unit = {},
    historyFilterState: TeamActivityFilterState = TeamActivityFilterState(),
    onUpdateHistoryFilter: (TeamActivityFilterState) -> Unit = {},
    onOpenFilterHistory: () -> Unit = {},
    onNavigateBack: () -> Unit,
    onEditPerson: () -> Unit,
    onSetMemberActive: (Boolean) -> Unit,
    onViewRole: (TeamRoleEntity) -> Unit = {},
    canEditPerson: Boolean = true,
    canViewRole: Boolean = true,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val isActive = member.status == TeamMemberStatus.ACTIVE
    val disabledRoleIds = remember(member.disabledRoleIdsJson) {
        RolePermissionEngine.memberDisabledRoleIds(member)
    }

    val memberLogs = remember(activityLogs, member.id) {
        RoleActivityFilterEngine.logsForMember(activityLogs, member.id)
    }

    val rolesById = remember(assignedRoles) { assignedRoles.associateBy { it.id } }
    val effectivePermissions = remember(member, rolesById) {
        RolePermissionEngine.effectivePermissionsForMember(member, rolesById)
    }

    val accessibleSpaces = remember(spaces, member.scopeType, member.assignedSpaceIdsJson) {
        if (member.scopeType == SpaceAccessScopeType.ALL_SPACES) {
            spaces
        } else {
            val ids = RolePermissionEngine.parseSpaceIds(member.assignedSpaceIdsJson)
            spaces.filter { it.id in ids }
        }
    }

    BackHandler {
        onNavigateBack()
    }

    Scaffold(
        modifier = modifier.testTag("person_detail_screen"),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = member.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "OWNER / SELLER MODE • Team Account Info",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("person_detail_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_person_detail_title),
                        body = stringResource(R.string.help_person_detail_body),
                        testTag = "person_detail_help_btn"
                    )
                    if (canEditPerson) {
                        IconButton(
                            onClick = onEditPerson,
                            modifier = Modifier.testTag("person_detail_edit_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Team Member"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            if (selectedTab == 0 && canEditPerson) {
                Surface(
                    tonalElevation = 8.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        // Full-width row button -> Icon + descriptive words (Tier 3 uniformity rule)
                        Button(
                            onClick = onEditPerson,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("person_detail_bottom_edit_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Edit Team Member",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { onSelectTab(0) },
                    text = { Text("Permissions") },
                    modifier = Modifier.testTag("person_detail_tab_permissions")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { onSelectTab(1) },
                    text = { Text("History (${memberLogs.size})") },
                    modifier = Modifier.testTag("person_detail_tab_history")
                )
            }

            if (selectedTab == 1) {
                // Person History: NO search bar, full-width sticky Filter History button on top
                TeamActivityHistoryPanel(
                    logs = memberLogs,
                    filterState = historyFilterState,
                    showActorSearch = false,
                    showScopeBadge = false,
                    onActorSearchChange = {},
                    onOpenFilterScreen = onOpenFilterHistory,
                    onUpdateFilterState = onUpdateHistoryFilter,
                    emptySubtitle = "Actions performed by ${member.fullName} will appear here.",
                    testTagPrefix = "person_history",
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // SECTION 1: Account Information (Read-Only)
                    item {
                        SectionSurfaceCard(title = "1. ACCOUNT INFORMATION") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Full Name",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = member.fullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (isActive) "Active" else "Disabled",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isActive) StatusActive else StatusDisabled
                                    )
                                    if (canEditPerson) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Switch(
                                            checked = isActive,
                                            onCheckedChange = { activeNow ->
                                                onSetMemberActive(activeNow)
                                                scope.launch {
                                                    snackbarHostState.currentSnackbarData?.dismiss()
                                                    val msg = if (activeNow) {
                                                        "Account enabled for ${member.fullName}."
                                                    } else {
                                                        "Account disabled for ${member.fullName}."
                                                    }
                                                    val result = snackbarHostState.showSnackbar(
                                                        message = msg,
                                                        actionLabel = "Undo",
                                                        duration = SnackbarDuration.Short
                                                    )
                                                    if (result == SnackbarResult.ActionPerformed) {
                                                        onSetMemberActive(!activeNow)
                                                    }
                                                }
                                            },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = StatusActive,
                                                checkedTrackColor = StatusActiveContainer
                                            ),
                                            modifier = Modifier
                                                .testTag("person_detail_active_switch")
                                                .semantics {
                                                    contentDescription = "Toggle ${member.fullName} account status"
                                                }
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(12.dp))

                            PersonReadOnlyRow(
                                label = "Email Address",
                                value = member.email.ifBlank { member.contactEmailOrPhone.ifBlank { "Not set" } }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            PersonReadOnlyRow(
                                label = "Contact Number",
                                value = member.contactNumber.ifBlank { "Not set" }
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            PersonReadOnlyRow(
                                label = "Account Credentials",
                                value = if (member.passwordHash.isNotBlank()) "Password configured" else "Not set"
                            )
                        }
                    }

                    // SECTION 2: Assigned Roles & Effective Permissions
                    item {
                        SectionSurfaceCard(title = "2. ASSIGNED ROLES & PERMISSIONS") {
                            if (assignedRoles.isEmpty()) {
                                Text(
                                    text = member.roleNameSnapshot.ifBlank { "No roles assigned." },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    assignedRoles.forEach { role ->
                                        val isPausedForMember = role.id in disabledRoleIds
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .then(
                                                    if (canViewRole) {
                                                        Modifier.clickable { onViewRole(role) }
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .testTag("person_detail_assigned_role_${role.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(12.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = role.name,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (role.description.isNotBlank()) {
                                                        Text(
                                                            text = role.description,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    StatusBadgePill(
                                                        label = if (role.configMode == RoleConfigMode.ADVANCED) "Advanced" else "Basic",
                                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                                    )
                                                    if (isPausedForMember) {
                                                        StatusBadgePill(
                                                            label = "Paused",
                                                            containerColor = StatusDisabledContainer,
                                                            contentColor = StatusDisabled
                                                        )
                                                    } else if (!role.isActive) {
                                                        StatusBadgePill(
                                                            label = "Inactive",
                                                            containerColor = StatusDisabledContainer,
                                                            contentColor = StatusDisabled
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(14.dp))

                            Text(
                                text = "Effective Permissions (${effectivePermissions.size} enabled)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            ReadOnlyPermissionsBreakdown(permissions = effectivePermissions)
                        }
                    }

                    // SECTION 3: Event Spaces Access (+X)
                    item {
                        SectionSurfaceCard(title = "3. EVENT SPACES ACCESS (+${accessibleSpaces.size})") {
                            if (accessibleSpaces.isEmpty()) {
                                Text(
                                    text = "No event spaces assigned.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    accessibleSpaces.forEach { space ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.LocationOn,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = space.name,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (space.address.isNotBlank()) {
                                                        Text(
                                                            text = space.address,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(48.dp)) }
                }
            }
        }
    }
}

@Composable
private fun PersonReadOnlyRow(
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
