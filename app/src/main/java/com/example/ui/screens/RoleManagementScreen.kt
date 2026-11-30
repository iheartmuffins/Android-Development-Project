package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.EventSpaceEntity
import com.example.data.model.RoleConfigMode
import com.example.data.model.SpaceAccessScopeType
import com.example.data.model.TeamMemberEntity
import com.example.data.model.TeamMemberStatus
import com.example.data.model.TeamRoleEntity
import com.example.data.model.UserProfileEntity
import com.example.data.roles.RolePermissionEngine
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.StatusBadgePill
import com.example.ui.roles.RoleListItemUi
import com.example.ui.roles.RoleManagementViewModel
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusUpcoming
import com.example.ui.theme.StatusUpcomingContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleManagementScreen(
    viewModel: RoleManagementViewModel,
    onNavigateBack: () -> Unit,
    onViewRole: (TeamRoleEntity) -> Unit = {},
    onOpenRoleEditor: () -> Unit,
    onViewPerson: (TeamMemberEntity) -> Unit = {},
    onOpenPersonEditor: () -> Unit = {},
    ownerProfile: UserProfileEntity? = null,
    embeddedInShell: Boolean = false,
    externalSnackbarHostState: SnackbarHostState? = null,
    canViewRoles: Boolean = true,
    canCreateRole: Boolean = true,
    canEditRole: Boolean = true,
    canDeleteRole: Boolean = true,
    canViewPeople: Boolean = true,
    canCreatePerson: Boolean = true,
    canEditPerson: Boolean = true,
    canDeletePerson: Boolean = true,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = externalSnackbarHostState ?: remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var pendingDeleteRole by remember { mutableStateOf<TeamRoleEntity?>(null) }
    var pendingDeleteMember by remember { mutableStateOf<TeamMemberEntity?>(null) }

    if (!embeddedInShell) {
        BackHandler {
            onNavigateBack()
        }
    }

    val effectiveTab = when {
        canViewRoles && canViewPeople -> uiState.selectedTab
        canViewRoles -> 0
        else -> 1
    }

    val bodyContent: @Composable (Modifier) -> Unit = { contentModifier ->
        Column(
            modifier = contentModifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (canViewRoles && canViewPeople) {
                PrimaryTabRow(selectedTabIndex = effectiveTab) {
                    Tab(
                        selected = effectiveTab == 0,
                        onClick = { viewModel.selectTab(0) },
                        text = { Text("Roles (${uiState.roles.size})") },
                        modifier = Modifier.testTag("role_management_tab_roles")
                    )
                    Tab(
                        selected = effectiveTab == 1,
                        onClick = { viewModel.selectTab(1) },
                        text = { Text("People (${uiState.members.size + 1})") },
                        modifier = Modifier.testTag("role_management_tab_people")
                    )
                }
            }

            if (uiState.actionError != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusErrorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = uiState.actionError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusError,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (effectiveTab == 0 && canViewRoles) {
                RolesTabContent(
                    allRolesCount = uiState.roles.size,
                    roles = uiState.filteredRoles,
                    searchQuery = uiState.roleSearchQuery,
                    onSearchQueryChange = viewModel::onRoleSearchQueryChange,
                    embeddedInShell = embeddedInShell,
                    canEditRole = canEditRole,
                    canDeleteRole = canDeleteRole,
                    onViewRole = onViewRole,
                    onToggleRoleActive = { role, activeNow ->
                        viewModel.setRoleActive(role, activeNow)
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
                                viewModel.setRoleActive(role, !activeNow)
                            }
                        }
                    },
                    onEditRole = { role ->
                        viewModel.startEditRole(role)
                        onOpenRoleEditor()
                    },
                    onRequestDeleteRole = { role ->
                        pendingDeleteRole = role
                    }
                )
            } else if (canViewPeople) {
                PeopleTabContent(
                    allMembersCount = uiState.members.size,
                    members = uiState.filteredMembers,
                    spaces = uiState.spaces,
                    ownerProfile = ownerProfile,
                    searchQuery = uiState.peopleSearchQuery,
                    onSearchQueryChange = viewModel::onPeopleSearchQueryChange,
                    embeddedInShell = embeddedInShell,
                    canEditPerson = canEditPerson,
                    canDeletePerson = canDeletePerson,
                    onViewPerson = onViewPerson,
                    onToggleMemberActive = { member, activeNow ->
                        viewModel.setMemberActive(member, activeNow)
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
                                viewModel.setMemberActive(member, !activeNow)
                            }
                        }
                    },
                    onEditPerson = { member ->
                        viewModel.startEditPerson(member)
                        onOpenPersonEditor()
                    },
                    onRequestDeleteMember = { member ->
                        pendingDeleteMember = member
                    },
                    onOwnerIdCopied = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                )
            }
        }
    }

    if (embeddedInShell) {
        Box(modifier = modifier.fillMaxSize().testTag("role_management_screen")) {
            bodyContent(Modifier)
            if (externalSnackbarHostState == null) {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    } else {
        Scaffold(
            modifier = modifier.testTag("role_management_screen"),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (effectiveTab == 0 && canCreateRole) {
                    com.example.ui.components.CompositeAddFab(
                        entityIcon = Icons.Default.AdminPanelSettings,
                        contentDescription = "Create Reusable Role",
                        onClick = {
                            viewModel.startCreateRole(inlineFromPersonFlow = false)
                            onOpenRoleEditor()
                        },
                        testTag = "create_role_fab"
                    )
                } else if (effectiveTab == 1 && canCreatePerson) {
                    com.example.ui.components.CompositeAddFab(
                        entityIcon = Icons.Default.Person,
                        contentDescription = "Add Team Member",
                        onClick = {
                            viewModel.startAddPerson()
                            onOpenPersonEditor()
                        },
                        testTag = "invite_person_fab"
                    )
                }
            },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Roles & Team Access",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "OWNER / SELLER MODE • Access Control",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("role_management_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    actions = {
                        HelpTooltipButton(
                            title = stringResource(R.string.help_role_management_title),
                            body = stringResource(R.string.help_role_management_body),
                            testTag = "role_management_help_btn"
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        ) { innerPadding ->
            bodyContent(Modifier.padding(innerPadding))
        }
    }

    pendingDeleteRole?.let { roleToDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteRole = null },
            title = {
                Text(
                    text = "Delete Role \"${roleToDelete.name}\"?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "Roles currently assigned to team members cannot be deleted until those accounts are reassigned or deleted.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteRole = null
                        viewModel.deleteRole(roleToDelete) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_role_btn")
                ) {
                    Text("Delete Role")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteRole = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    pendingDeleteMember?.let { member ->
        AlertDialog(
            onDismissRequest = { pendingDeleteMember = null },
            title = {
                Text(
                    text = "Delete Account for ${member.fullName}?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "This will permanently delete ${member.fullName}'s account and remove all assigned access. This action cannot be undone.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteMember = null
                        viewModel.deleteMember(member) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_delete_member_btn")
                ) {
                    Text("Delete Account")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteMember = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ScopedSectionSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    inputTestTag: String,
    clearTestTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    text = placeholder,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.testTag(clearTestTag)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search"
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag(inputTestTag)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RolesTabContent(
    allRolesCount: Int,
    roles: List<RoleListItemUi>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    embeddedInShell: Boolean,
    canEditRole: Boolean = true,
    canDeleteRole: Boolean = true,
    onViewRole: (TeamRoleEntity) -> Unit,
    onToggleRoleActive: (TeamRoleEntity, Boolean) -> Unit,
    onEditRole: (TeamRoleEntity) -> Unit,
    onRequestDeleteRole: (TeamRoleEntity) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        ScopedSectionSearchBar(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            placeholder = "Search roles by role name…",
            inputTestTag = "roles_search_input",
            clearTestTag = "roles_search_clear_btn"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(if (embeddedInShell) Modifier else Modifier.navigationBarsPadding()),
            contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (roles.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (searchQuery.isNotBlank()) Icons.Default.Search else Icons.Default.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = if (allRolesCount > 0 && searchQuery.isNotBlank()) {
                                "No matching roles"
                            } else {
                                "No reusable roles defined yet"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (allRolesCount > 0 && searchQuery.isNotBlank()) {
                                "No roles matched \"${searchQuery.trim()}\" by role name."
                            } else {
                                "Create named roles using Basic or Advanced permission sets, then assign them to team member accounts."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (allRolesCount > 0 && searchQuery.isNotBlank()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("roles_empty_clear_search_btn")
                            ) {
                                Text("Clear Search")
                            }
                        }
                    }
                }
            } else {
                items(
                    items = roles,
                    key = { it.role.id }
                ) { item ->
                    val isActive = item.role.isActive
                    val dimmedAlpha = if (isActive) 1f else 0.58f

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isActive) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            }
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onViewRole(item.role) }
                            .testTag("role_card_${item.role.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            // Header: Role Name + Description on left, Active/Inactive Switch toggle on right
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .graphicsLayer { alpha = dimmedAlpha },
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = item.role.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.role.description.isNotBlank()) {
                                        Text(
                                            text = item.role.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (canEditRole) {
                                    Spacer(modifier = Modifier.width(8.dp))

                                    Switch(
                                        checked = isActive,
                                        onCheckedChange = { checked ->
                                            onToggleRoleActive(item.role, checked)
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = StatusActive,
                                            checkedTrackColor = StatusActiveContainer
                                        ),
                                        modifier = Modifier
                                            .testTag("role_active_switch_${item.role.id}")
                                            .semantics {
                                                contentDescription = "Toggle ${item.role.name} active status"
                                            }
                                    )
                                }
                            }

                            // Strictly 3 tags only: Basic/Advanced, People Assigned count, Permissions count
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.graphicsLayer { alpha = dimmedAlpha }
                            ) {
                                StatusBadgePill(
                                    label = if (item.role.configMode == RoleConfigMode.ADVANCED) "Advanced" else "Basic",
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                StatusBadgePill(
                                    label = "${item.assignedCount} assigned",
                                    containerColor = if (item.assignedCount > 0) StatusActiveContainer else StatusDisabledContainer,
                                    contentColor = if (item.assignedCount > 0) StatusActive else StatusDisabled
                                )
                                StatusBadgePill(
                                    label = "${item.permissions.size} permissions",
                                    containerColor = StatusUpcomingContainer,
                                    contentColor = StatusUpcoming
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            // 1/3-width buttons -> Text words only (Tier 2 uniformity rule)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onViewRole(item.role) },
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("view_role_btn_${item.role.id}")
                                ) {
                                    Text("View", maxLines = 1)
                                }
                                if (canEditRole) {
                                    OutlinedButton(
                                        onClick = { onEditRole(item.role) },
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("edit_role_btn_${item.role.id}")
                                    ) {
                                        Text("Edit", maxLines = 1)
                                    }
                                }
                                if (canDeleteRole) {
                                    OutlinedButton(
                                        onClick = { onRequestDeleteRole(item.role) },
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error
                                        ),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("delete_role_btn_${item.role.id}")
                                    ) {
                                        Text("Delete", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PeopleTabContent(
    allMembersCount: Int,
    members: List<TeamMemberEntity>,
    spaces: List<EventSpaceEntity>,
    ownerProfile: UserProfileEntity?,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    embeddedInShell: Boolean,
    canEditPerson: Boolean = true,
    canDeletePerson: Boolean = true,
    onViewPerson: (TeamMemberEntity) -> Unit,
    onToggleMemberActive: (TeamMemberEntity, Boolean) -> Unit,
    onEditPerson: (TeamMemberEntity) -> Unit,
    onRequestDeleteMember: (TeamMemberEntity) -> Unit,
    onOwnerIdCopied: (String) -> Unit
) {
    val spacesById = remember(spaces) { spaces.associateBy { it.id } }
    val clipboardManager = LocalClipboardManager.current
    val trimmedQuery = searchQuery.trim()
    val ownerDisplayTitle = if (!ownerProfile?.displayName.isNullOrBlank()) {
        "${ownerProfile!!.displayName} (Account Owner)"
    } else {
        "Account Owner (You)"
    }
    val ownerEmail = ownerProfile?.privateEmail.orEmpty()
    val resolvedOwnerCode = ownerProfile?.ownerCode?.ifBlank { UserProfileEntity.DEMO_OWNER_CODE }
        ?: UserProfileEntity.DEMO_OWNER_CODE
    val showAccountOwnerCard = trimmedQuery.isEmpty() ||
        "Account Owner".contains(trimmedQuery, ignoreCase = true) ||
        ownerDisplayTitle.contains(trimmedQuery, ignoreCase = true) ||
        ownerEmail.contains(trimmedQuery, ignoreCase = true) ||
        resolvedOwnerCode.contains(trimmedQuery, ignoreCase = true)

    Column(modifier = Modifier.fillMaxSize()) {
        ScopedSectionSearchBar(
            query = searchQuery,
            onQueryChange = onSearchQueryChange,
            placeholder = "Search by name, role name, or email…",
            inputTestTag = "people_search_input",
            clearTestTag = "people_search_clear_btn"
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .then(if (embeddedInShell) Modifier else Modifier.navigationBarsPadding()),
            contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (showAccountOwnerCard) {
                // Protected Account Owner card (cannot be removed) + Owner ID copy row
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_owner_protected_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = ownerDisplayTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (ownerEmail.isNotBlank()) {
                                        Text(
                                            text = ownerEmail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = "Full Administrative Authority • All Event Spaces • Protected (cannot be removed)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Badge,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Column {
                                            Text(
                                                text = "Owner ID: $resolvedOwnerCode",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = "Share this ID with team members for sign-in",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(resolvedOwnerCode))
                                            onOwnerIdCopied("Copied Owner ID: $resolvedOwnerCode")
                                        },
                                        modifier = Modifier.testTag("roles_people_copy_owner_id_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = "Copy Owner ID",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (members.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 28.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (trimmedQuery.isNotEmpty()) Icons.Default.Search else Icons.Default.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = if (allMembersCount > 0 && trimmedQuery.isNotEmpty()) {
                                "No matching team accounts"
                            } else {
                                "No team accounts created yet"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (allMembersCount > 0 && trimmedQuery.isNotEmpty()) {
                                "No team accounts matched \"$trimmedQuery\" by name, role name, or email."
                            } else {
                                "Manually create team member accounts with login credentials, assign roles, and choose which event spaces they can access."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (allMembersCount > 0 && trimmedQuery.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("people_empty_clear_search_btn")
                            ) {
                                Text("Clear Search")
                            }
                        }
                    }
                }
            } else {
                items(
                    items = members,
                    key = { it.id }
                ) { member ->
                    val isAccountActive = member.status == TeamMemberStatus.ACTIVE
                    val dimmedAlpha = if (isAccountActive) 1f else 0.58f
                    val (statusBg, statusFg, statusLabel) = if (isAccountActive) {
                        Triple(StatusActiveContainer, StatusActive, "Active")
                    } else {
                        Triple(StatusDisabledContainer, StatusDisabled, "Disabled")
                    }

                    val assignedIds = RolePermissionEngine.parseSpaceIds(member.assignedSpaceIdsJson)
                    val effectiveSpaceCount = if (member.scopeType == SpaceAccessScopeType.ALL_SPACES) {
                        spaces.size
                    } else {
                        assignedIds.size
                    }
                    val scopeSummary = if (member.scopeType == SpaceAccessScopeType.ALL_SPACES) {
                        "Event Spaces: +$effectiveSpaceCount"
                    } else {
                        val names = assignedIds.mapNotNull { spacesById[it]?.name }
                        if (names.isEmpty()) {
                            "Event Spaces: +$effectiveSpaceCount"
                        } else {
                            "Event Spaces (+$effectiveSpaceCount): ${names.joinToString(", ")}"
                        }
                    }

                    Card(
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isAccountActive) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            }
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onViewPerson(member) }
                            .testTag("team_member_card_${member.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val contactLine = listOfNotNull(
                                member.email.takeIf { it.isNotBlank() },
                                member.contactNumber.takeIf { it.isNotBlank() }
                            ).joinToString(" • ").ifBlank { member.contactEmailOrPhone }

                            // Header: Name + contact on left, Enable/Disable Switch toggle on right
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .graphicsLayer { alpha = dimmedAlpha },
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = member.fullName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = contactLine,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (canEditPerson) {
                                    Spacer(modifier = Modifier.width(8.dp))

                                    Switch(
                                        checked = isAccountActive,
                                        onCheckedChange = { checked ->
                                            onToggleMemberActive(member, checked)
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = StatusActive,
                                            checkedTrackColor = StatusActiveContainer
                                        ),
                                        modifier = Modifier
                                            .testTag("member_active_switch_${member.id}")
                                            .semantics {
                                                contentDescription = "Toggle ${member.fullName} account status"
                                            }
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.graphicsLayer { alpha = dimmedAlpha }
                            ) {
                                StatusBadgePill(
                                    label = statusLabel,
                                    containerColor = statusBg,
                                    contentColor = statusFg
                                )
                                StatusBadgePill(
                                    label = member.roleNameSnapshot.ifBlank { "Unassigned" },
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }

                            Text(
                                text = scopeSummary,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.graphicsLayer { alpha = dimmedAlpha }
                            )

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            // Action buttons: remove unauthorized Edit/Delete controls cleanly
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onViewPerson(member) },
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("view_member_btn_${member.id}")
                                ) {
                                    Text("View", maxLines = 1)
                                }
                                if (canEditPerson) {
                                    OutlinedButton(
                                        onClick = { onEditPerson(member) },
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("edit_member_btn_${member.id}")
                                    ) {
                                        Text("Edit", maxLines = 1)
                                    }
                                }
                                if (canDeletePerson) {
                                    OutlinedButton(
                                        onClick = { onRequestDeleteMember(member) },
                                        contentPadding = PaddingValues(horizontal = 8.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(
                                            contentColor = MaterialTheme.colorScheme.error
                                        ),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("delete_member_btn_${member.id}")
                                    ) {
                                        Text("Delete", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
