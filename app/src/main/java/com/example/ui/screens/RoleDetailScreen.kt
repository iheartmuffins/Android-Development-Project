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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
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
import com.example.ui.components.CompositeAddFab
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.TeamActivityHistoryPanel
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer
import com.example.ui.theme.StatusUpcoming
import com.example.ui.theme.StatusUpcomingContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RoleDetailScreen(
    role: TeamRoleEntity,
    assignedMembers: List<TeamMemberEntity>,
    spaces: List<EventSpaceEntity>,
    activityLogs: List<TeamActivityLogEntity> = emptyList(),
    selectedTab: Int = 0, // 0 = Overview, 1 = People, 2 = History
    onSelectTab: (Int) -> Unit = {},
    historyFilterState: TeamActivityFilterState = TeamActivityFilterState(),
    onUpdateHistoryFilter: (TeamActivityFilterState) -> Unit = {},
    onOpenFilterHistory: () -> Unit = {},
    onOpenAssignPeople: () -> Unit = {},
    onSetMemberRoleEnabled: (TeamMemberEntity, Boolean) -> Unit = { _, _ -> },
    onRemoveMemberFromRole: (TeamMemberEntity, (String) -> Unit) -> Unit = { _, _ -> },
    onNavigateBack: () -> Unit,
    onEditRole: () -> Unit,
    onSetRoleActive: (Boolean) -> Unit,
    onViewMember: (TeamMemberEntity) -> Unit = {},
    canEditRole: Boolean = true,
    canManagePeopleAccess: Boolean = true,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val permissions = remember(role.permissionsJson) {
        RolePermissionEngine.parsePermissions(role.permissionsJson)
    }
    val isActive = role.isActive

    var peopleSearchQuery by remember(role.id) { mutableStateOf("") }
    var memberPendingRemoval by remember { mutableStateOf<TeamMemberEntity?>(null) }

    val filteredAssignedMembers = remember(assignedMembers, peopleSearchQuery) {
        assignedMembers.filter { RolePermissionEngine.matchesPersonNameOnly(it, peopleSearchQuery) }
    }

    val assignedMemberIds = remember(assignedMembers) {
        assignedMembers.map { it.id }.toSet()
    }
    val roleLogs = remember(activityLogs, role.id, assignedMemberIds) {
        RoleActivityFilterEngine.logsForRole(
            allLogs = activityLogs,
            roleId = role.id,
            assignedMemberIds = assignedMemberIds
        )
    }

    BackHandler {
        onNavigateBack()
    }

    memberPendingRemoval?.let { targetMember ->
        AlertDialog(
            onDismissRequest = { memberPendingRemoval = null },
            title = { Text("Remove from ${role.name}?") },
            text = {
                Text(
                    "Remove ${targetMember.fullName} from \"${role.name}\"? Their team account will remain intact and can be reassigned anytime."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val memberToRemove = targetMember
                        memberPendingRemoval = null
                        onRemoveMemberFromRole(memberToRemove) { msg ->
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                snackbarHostState.showSnackbar(msg)
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("role_detail_confirm_remove_member_btn")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { memberPendingRemoval = null },
                    modifier = Modifier.testTag("role_detail_cancel_remove_member_btn")
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.testTag("role_detail_screen"),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = role.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "OWNER / SELLER MODE • Role Information",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("role_detail_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_role_detail_title),
                        body = stringResource(R.string.help_role_detail_body),
                        testTag = "role_detail_help_btn"
                    )
                    if (canEditRole) {
                        IconButton(
                            onClick = onEditRole,
                            modifier = Modifier.testTag("role_detail_edit_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Edit Role"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            if (selectedTab == 1 && canManagePeopleAccess) {
                CompositeAddFab(
                    entityIcon = Icons.Default.Person,
                    contentDescription = "Assign people to ${role.name}",
                    onClick = onOpenAssignPeople,
                    testTag = "role_detail_assign_people_fab"
                )
            }
        },
        bottomBar = {
            if (selectedTab == 0 && canEditRole) {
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
                            onClick = onEditRole,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("role_detail_bottom_edit_btn"),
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
                                text = "Edit Role",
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
                    text = { Text("Overview") },
                    modifier = Modifier.testTag("role_detail_tab_overview")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { onSelectTab(1) },
                    text = { Text("People (${assignedMembers.size})") },
                    modifier = Modifier.testTag("role_detail_tab_people")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { onSelectTab(2) },
                    text = { Text("History (${roleLogs.size})") },
                    modifier = Modifier.testTag("role_detail_tab_history")
                )
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // SECTION 1: Role Overview (Read-Only)
                        item {
                            SectionSurfaceCard(title = "1. ROLE OVERVIEW") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Role Name",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = role.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = if (isActive) "Active" else "Inactive",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isActive) StatusActive else StatusDisabled
                                        )
                                        if (canEditRole) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Switch(
                                                checked = isActive,
                                                onCheckedChange = { activeNow ->
                                                    onSetRoleActive(activeNow)
                                                    scope.launch {
                                                        snackbarHostState.currentSnackbarData?.dismiss()
                                                        val msg = if (activeNow) {
                                                            "Role \"${role.name}\" activated."
                                                        } else {
                                                            "Role \"${role.name}\" deactivated."
                                                        }
                                                        val result = snackbarHostState.showSnackbar(
                                                            message = msg,
                                                            actionLabel = "Undo",
                                                            duration = SnackbarDuration.Short
                                                        )
                                                        if (result == SnackbarResult.ActionPerformed) {
                                                            onSetRoleActive(!activeNow)
                                                        }
                                                    }
                                                },
                                                colors = SwitchDefaults.colors(
                                                    checkedThumbColor = StatusActive,
                                                    checkedTrackColor = StatusActiveContainer
                                                ),
                                                modifier = Modifier
                                                    .testTag("role_detail_active_switch")
                                                    .semantics {
                                                        contentDescription = "Toggle ${role.name} active status"
                                                    }
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    StatusBadgePill(
                                        label = if (role.configMode == RoleConfigMode.ADVANCED) "Advanced" else "Basic",
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    StatusBadgePill(
                                        label = "${assignedMembers.size} assigned",
                                        containerColor = if (assignedMembers.isNotEmpty()) StatusActiveContainer else StatusDisabledContainer,
                                        contentColor = if (assignedMembers.isNotEmpty()) StatusActive else StatusDisabled
                                    )
                                    StatusBadgePill(
                                        label = "${permissions.size} permissions",
                                        containerColor = StatusUpcomingContainer,
                                        contentColor = StatusUpcoming
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(modifier = Modifier.height(12.dp))

                                Text(
                                    text = "Description",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = role.description.ifBlank { "No description provided." },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (role.description.isBlank()) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )

                                Spacer(modifier = Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Configuration Mode",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (role.configMode == RoleConfigMode.ADVANCED) "Advanced Mode" else "Basic Mode",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        // SECTION 2: Read-Only Permissions Breakdown
                        item {
                            SectionSurfaceCard(title = "2. PERMISSIONS (${permissions.size} ENABLED)") {
                                ReadOnlyPermissionsBreakdown(permissions = permissions)
                            }
                        }

                        item { Spacer(modifier = Modifier.height(48.dp)) }
                    }
                }

                1 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f)
                    ) {
                        // Sticky Person-Name-Only Search Bar
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 1.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = peopleSearchQuery,
                                onValueChange = { peopleSearchQuery = it },
                                placeholder = { Text("Search people by name…") },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Default.Search, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (peopleSearchQuery.isNotEmpty()) {
                                        IconButton(
                                            onClick = { peopleSearchQuery = "" },
                                            modifier = Modifier.testTag("role_detail_people_clear_search")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Clear search"
                                            )
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                                    .testTag("role_detail_people_search_input")
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .weight(1f),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (filteredAssignedMembers.isEmpty()) {
                                item(key = "people_empty") {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(24.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (assignedMembers.isEmpty()) {
                                                    "No People Assigned"
                                                } else {
                                                    "No Matching People"
                                                },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = if (assignedMembers.isEmpty()) {
                                                    "Tap the + button below to assign existing team members to this role."
                                                } else {
                                                    "Try a different name search."
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            } else {
                                items(items = filteredAssignedMembers, key = { it.id }) { member ->
                                    val isRoleEnabledForMember = RolePermissionEngine.isRoleEnabledForMember(member, role.id)
                                    val isAccountActive = member.status == TeamMemberStatus.ACTIVE
                                    val effectivelyActive = isRoleEnabledForMember && isAccountActive
                                    val assignedSpaceIds = RolePermissionEngine.parseSpaceIds(member.assignedSpaceIdsJson)
                                    val spaceCount = if (member.scopeType == SpaceAccessScopeType.ALL_SPACES) {
                                        spaces.size
                                    } else {
                                        assignedSpaceIds.size
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .alpha(if (effectivelyActive) 1f else 0.62f)
                                            .testTag("role_detail_assigned_member_${member.id}")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { onViewMember(member) },
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Text(
                                                        text = member.fullName,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    if (member.email.isNotBlank()) {
                                                        Text(
                                                            text = member.email,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                    ) {
                                                        Text(
                                                            text = "Event Spaces: +$spaceCount",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        if (!isAccountActive) {
                                                            StatusBadgePill(
                                                                label = "Account Disabled",
                                                                containerColor = StatusDisabledContainer,
                                                                contentColor = StatusDisabled
                                                            )
                                                        } else if (!isRoleEnabledForMember) {
                                                            StatusBadgePill(
                                                                label = "Role Paused",
                                                                containerColor = StatusDisabledContainer,
                                                                contentColor = StatusDisabled
                                                            )
                                                        }
                                                    }
                                                }

                                                Spacer(modifier = Modifier.width(8.dp))

                                                Column(horizontalAlignment = Alignment.End) {
                                                    if (canManagePeopleAccess) {
                                                        Switch(
                                                            checked = isRoleEnabledForMember,
                                                            onCheckedChange = { enabledNow ->
                                                                onSetMemberRoleEnabled(member, enabledNow)
                                                                scope.launch {
                                                                    snackbarHostState.currentSnackbarData?.dismiss()
                                                                    val msg = if (enabledNow) {
                                                                        "Enabled \"${role.name}\" privileges for ${member.fullName}."
                                                                    } else {
                                                                        "Disabled \"${role.name}\" privileges for ${member.fullName}."
                                                                    }
                                                                    val result = snackbarHostState.showSnackbar(
                                                                        message = msg,
                                                                        actionLabel = "Undo",
                                                                        duration = SnackbarDuration.Short
                                                                    )
                                                                    if (result == SnackbarResult.ActionPerformed) {
                                                                        onSetMemberRoleEnabled(member, !enabledNow)
                                                                    }
                                                                }
                                                            },
                                                            colors = SwitchDefaults.colors(
                                                                checkedThumbColor = StatusActive,
                                                                checkedTrackColor = StatusActiveContainer
                                                            ),
                                                            modifier = Modifier
                                                                .testTag("role_detail_member_toggle_${member.id}")
                                                                .semantics {
                                                                    contentDescription = "Toggle ${role.name} privileges for ${member.fullName}"
                                                                }
                                                        )
                                                    }
                                                    Text(
                                                        text = if (isRoleEnabledForMember) "Active" else "Disabled",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (isRoleEnabledForMember) StatusActive else StatusDisabled
                                                    )
                                                }
                                            }

                                            if (canManagePeopleAccess) {
                                                HorizontalDivider(
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                                )

                                                // Last Row: Single full-width Delete button (Tier 3: icon + descriptive word)
                                                OutlinedButton(
                                                    onClick = { memberPendingRemoval = member },
                                                    colors = ButtonDefaults.outlinedButtonColors(
                                                        contentColor = MaterialTheme.colorScheme.error
                                                    ),
                                                    border = BorderStroke(
                                                        1.dp,
                                                        MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(48.dp)
                                                        .testTag("role_detail_member_delete_${member.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Delete,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text("Delete", fontWeight = FontWeight.SemiBold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item { Spacer(modifier = Modifier.height(76.dp)) }
                        }
                    }
                }

                else -> {
                    TeamActivityHistoryPanel(
                        logs = roleLogs,
                        filterState = historyFilterState,
                        showActorSearch = true,
                        showScopeBadge = true,
                        onActorSearchChange = { query ->
                            onUpdateHistoryFilter(historyFilterState.copy(actorSearchQuery = query))
                        },
                        onOpenFilterScreen = onOpenFilterHistory,
                        onUpdateFilterState = onUpdateHistoryFilter,
                        emptySubtitle = "Role updates and actions performed by assigned team members will appear here.",
                        testTagPrefix = "role_history",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun ReadOnlyPermissionsBreakdown(
    permissions: Set<String>,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RolePermissionEngine.sections.forEachIndexed { sectionIndex, section ->
            val grantedOptions = section.options.filter { it.key in permissions }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = section.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusBadgePill(
                        label = if (grantedOptions.isEmpty()) {
                            "No Access"
                        } else {
                            "${grantedOptions.size}/${section.options.size} Enabled"
                        },
                        containerColor = if (grantedOptions.isEmpty()) StatusDisabledContainer else StatusActiveContainer,
                        contentColor = if (grantedOptions.isEmpty()) StatusDisabled else StatusActive
                    )
                }

                if (grantedOptions.isEmpty()) {
                    Text(
                        text = "No permissions enabled in this section.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        grantedOptions.forEach { option ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = StatusActive,
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(16.dp)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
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
                        }
                    }
                }
            }

            if (sectionIndex < RolePermissionEngine.sections.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }
    }
}
