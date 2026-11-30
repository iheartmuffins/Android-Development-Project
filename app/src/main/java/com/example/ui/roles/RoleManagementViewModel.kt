package com.example.ui.roles

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.auth.AuthEngine
import com.example.data.model.EventSpaceEntity
import com.example.data.model.RoleConfigMode
import com.example.data.model.SpaceAccessScopeType
import com.example.data.model.TeamActivityCategory
import com.example.data.model.TeamActivityLogEntity
import com.example.data.model.TeamActivityScope
import com.example.data.model.TeamMemberEntity
import com.example.data.model.TeamMemberStatus
import com.example.data.model.TeamRoleEntity
import com.example.data.repository.EventSpaceRepository
import com.example.data.repository.RoleManagementRepository
import com.example.data.roles.RoleActivityFilterEngine
import com.example.data.roles.RoleDeletionCheck
import com.example.data.roles.RolePermissionEngine
import com.example.data.roles.TeamActivityFilterState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RoleListItemUi(
    val role: TeamRoleEntity,
    val permissions: Set<String>,
    val assignedCount: Int
)

data class RoleManagementUiState(
    val selectedTab: Int = 0, // 0 = Roles, 1 = People
    val roles: List<RoleListItemUi> = emptyList(),
    val filteredRoles: List<RoleListItemUi> = emptyList(),
    val members: List<TeamMemberEntity> = emptyList(),
    val filteredMembers: List<TeamMemberEntity> = emptyList(),
    val spaces: List<EventSpaceEntity> = emptyList(),
    val activityLogs: List<TeamActivityLogEntity> = emptyList(),
    val roleSearchQuery: String = "",
    val peopleSearchQuery: String = "",
    val actionError: String? = null
)

data class RoleEditorSnapshot(
    val name: String,
    val description: String,
    val configMode: String,
    val selectedPermissions: Set<String>
)

data class RoleEditorUiState(
    val editingRoleId: Long? = null,
    val name: String = "",
    val description: String = "",
    val configMode: String = RoleConfigMode.BASIC,
    val selectedPermissions: Set<String> = emptySet(),
    val impactedMembers: List<TeamMemberEntity> = emptyList(),
    val isInlineFromPersonFlow: Boolean = false,
    val validationError: String? = null,
    val isSaving: Boolean = false,
    val initialSnapshot: RoleEditorSnapshot? = null
) {
    fun toSnapshot(): RoleEditorSnapshot = RoleEditorSnapshot(
        name = name,
        description = description,
        configMode = configMode,
        selectedPermissions = selectedPermissions
    )

    val hasUnsavedChanges: Boolean
        get() = initialSnapshot != null && toSnapshot() != initialSnapshot
}

data class PersonFormSnapshot(
    val fullName: String,
    val email: String,
    val contactNumber: String,
    val password: String,
    val roleAssignmentTab: Int,
    val selectedRoleIds: Set<Long>,
    val customRoleName: String,
    val customRoleDescription: String,
    val customAdvancedEnabled: Boolean,
    val customPermissions: Set<String>,
    val scopeType: String,
    val selectedSpaceIds: Set<Long>
)

data class PersonInviteEditUiState(
    val editingMemberId: Long? = null,
    val fullName: String = "",
    val email: String = "",
    val contactNumber: String = "",
    val password: String = "",
    val roleAssignmentTab: Int = 0, // 0 = Predefined, 1 = Custom
    val selectedRoleIds: Set<Long> = emptySet(),
    val customRoleName: String = "",
    val customRoleDescription: String = "",
    val customAdvancedEnabled: Boolean = false,
    val customPermissions: Set<String> = emptySet(),
    val scopeType: String = SpaceAccessScopeType.ALL_SPACES,
    val selectedSpaceIds: Set<Long> = emptySet(),
    val validationError: String? = null,
    val isSaving: Boolean = false,
    val initialSnapshot: PersonFormSnapshot? = null
) {
    fun toSnapshot(): PersonFormSnapshot = PersonFormSnapshot(
        fullName = fullName,
        email = email,
        contactNumber = contactNumber,
        password = password,
        roleAssignmentTab = roleAssignmentTab,
        selectedRoleIds = selectedRoleIds,
        customRoleName = customRoleName,
        customRoleDescription = customRoleDescription,
        customAdvancedEnabled = customAdvancedEnabled,
        customPermissions = customPermissions,
        scopeType = scopeType,
        selectedSpaceIds = selectedSpaceIds
    )

    val hasUnsavedChanges: Boolean
        get() = initialSnapshot != null && toSnapshot() != initialSnapshot
}

private data class RoleManagementControlState(
    val selectedTab: Int,
    val actionError: String?,
    val roleSearchQuery: String,
    val peopleSearchQuery: String
)

class RoleManagementViewModel(
    private val roleRepository: RoleManagementRepository,
    private val spaceRepository: EventSpaceRepository
) : ViewModel() {

    var activeOwnerCode: String = com.example.data.model.UserProfileEntity.DEMO_OWNER_CODE

    private val _selectedTab = MutableStateFlow(0)
    private val _actionError = MutableStateFlow<String?>(null)
    private val _roleSearchQuery = MutableStateFlow("")
    private val _peopleSearchQuery = MutableStateFlow("")
    private val _roleEditor = MutableStateFlow(RoleEditorUiState())
    private val _personForm = MutableStateFlow(PersonInviteEditUiState())
    private val _roleHistoryFilters = MutableStateFlow<Map<Long, TeamActivityFilterState>>(emptyMap())
    private val _personHistoryFilters = MutableStateFlow<Map<Long, TeamActivityFilterState>>(emptyMap())

    val roleEditorUiState: StateFlow<RoleEditorUiState> = _roleEditor
    val personFormUiState: StateFlow<PersonInviteEditUiState> = _personForm
    val roleHistoryFilters: StateFlow<Map<Long, TeamActivityFilterState>> = _roleHistoryFilters.asStateFlow()
    val personHistoryFilters: StateFlow<Map<Long, TeamActivityFilterState>> = _personHistoryFilters.asStateFlow()

    fun updateRoleHistoryFilter(roleId: Long, filter: TeamActivityFilterState) {
        _roleHistoryFilters.value = _roleHistoryFilters.value + (roleId to filter)
    }

    fun updatePersonHistoryFilter(memberId: Long, filter: TeamActivityFilterState) {
        _personHistoryFilters.value = _personHistoryFilters.value + (memberId to filter)
    }

    private val controlStateFlow = combine(
        _selectedTab,
        _actionError,
        _roleSearchQuery,
        _peopleSearchQuery
    ) { tab, error, roleQuery, peopleQuery ->
        RoleManagementControlState(
            selectedTab = tab,
            actionError = error,
            roleSearchQuery = roleQuery,
            peopleSearchQuery = peopleQuery
        )
    }

    val uiState: StateFlow<RoleManagementUiState> = combine(
        roleRepository.observeAllRoles(),
        roleRepository.observeAllMembers(),
        spaceRepository.allSpaces,
        roleRepository.observeAllActivityLogs(),
        controlStateFlow
    ) { roles, members, spaces, activityLogs, controls ->
        val rolesById = roles.associateBy { it.id }
        val roleItems = roles.map { role ->
            val perms = RolePermissionEngine.parsePermissions(role.permissionsJson)
            val assignedCount = members.count {
                role.id in RolePermissionEngine.memberAssignedRoleIds(it)
            }
            RoleListItemUi(
                role = role,
                permissions = perms,
                assignedCount = assignedCount
            )
        }
        val filteredRoles = roleItems.filter { item ->
            RolePermissionEngine.matchesRoleSearch(item.role, controls.roleSearchQuery)
        }
        val filteredMembers = members.filter { member ->
            RolePermissionEngine.matchesMemberSearch(
                member = member,
                rolesById = rolesById,
                query = controls.peopleSearchQuery
            )
        }
        RoleManagementUiState(
            selectedTab = controls.selectedTab,
            roles = roleItems,
            filteredRoles = filteredRoles,
            members = members,
            filteredMembers = filteredMembers,
            spaces = spaces,
            activityLogs = activityLogs,
            roleSearchQuery = controls.roleSearchQuery,
            peopleSearchQuery = controls.peopleSearchQuery,
            actionError = controls.actionError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = RoleManagementUiState()
    )

    fun selectTab(tabIndex: Int) {
        _selectedTab.value = tabIndex
        _actionError.value = null
    }

    fun onRoleSearchQueryChange(query: String) {
        _roleSearchQuery.value = query
    }

    fun onPeopleSearchQueryChange(query: String) {
        _peopleSearchQuery.value = query
    }

    fun clearActionError() {
        _actionError.value = null
    }

    // --- Flow 6.1: Roles Definition Management ---

    fun startCreateRole(inlineFromPersonFlow: Boolean = false) {
        _actionError.value = null
        val initial = RoleEditorUiState(
            editingRoleId = null,
            name = "",
            description = "",
            configMode = RoleConfigMode.BASIC,
            selectedPermissions = emptySet(),
            impactedMembers = emptyList(),
            isInlineFromPersonFlow = inlineFromPersonFlow
        )
        _roleEditor.value = initial.copy(initialSnapshot = initial.toSnapshot())
    }

    fun startEditRole(role: TeamRoleEntity) {
        _actionError.value = null
        val impacted = uiState.value.members.filter {
            role.id in RolePermissionEngine.memberAssignedRoleIds(it)
        }
        val initial = RoleEditorUiState(
            editingRoleId = role.id,
            name = role.name,
            description = role.description,
            configMode = role.configMode,
            selectedPermissions = RolePermissionEngine.parsePermissions(role.permissionsJson),
            impactedMembers = impacted,
            isInlineFromPersonFlow = false
        )
        _roleEditor.value = initial.copy(initialSnapshot = initial.toSnapshot())
    }

    fun onRoleNameChange(value: String) {
        _roleEditor.value = _roleEditor.value.copy(name = value, validationError = null)
    }

    fun onRoleDescriptionChange(value: String) {
        _roleEditor.value = _roleEditor.value.copy(description = value, validationError = null)
    }

    /**
     * Preserves exact current permission selections across Basic <-> Advanced switches.
     */
    fun onRoleConfigModeChange(mode: String) {
        _roleEditor.value = _roleEditor.value.copy(configMode = mode, validationError = null)
    }

    fun onToggleSectionBasic(sectionId: String, enabled: Boolean) {
        val current = _roleEditor.value
        val updated = RolePermissionEngine.toggleSectionBasic(
            currentPermissions = current.selectedPermissions,
            sectionId = sectionId,
            enabled = enabled
        )
        _roleEditor.value = current.copy(selectedPermissions = updated, validationError = null)
    }

    fun onToggleSinglePermissionAdvanced(permissionKey: String, enabled: Boolean) {
        val current = _roleEditor.value
        val updated = RolePermissionEngine.toggleSinglePermissionAdvanced(
            currentPermissions = current.selectedPermissions,
            permissionKey = permissionKey,
            enabled = enabled
        )
        _roleEditor.value = current.copy(selectedPermissions = updated, validationError = null)
    }

    fun setRoleActive(role: TeamRoleEntity, isActive: Boolean) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            roleRepository.updateRole(
                role.copy(
                    isActive = isActive,
                    updatedAt = now
                )
            )
            roleRepository.logActivity(
                TeamActivityLogEntity(
                    actorMemberId = null,
                    actorName = "Account Owner",
                    roleId = role.id,
                    roleNameSnapshot = role.name,
                    activityScope = TeamActivityScope.ROLE_ADMIN,
                    category = TeamActivityCategory.ROLE_MANAGEMENT,
                    permissionKey = RolePermissionEngine.RM_ROLES_EDIT,
                    permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_ROLES_EDIT),
                    actionTitle = if (isActive) "Activated Role" else "Deactivated Role",
                    actionDetails = if (isActive) {
                        "Set role \"${role.name}\" status to Active."
                    } else {
                        "Set role \"${role.name}\" status to Inactive."
                    },
                    targetName = role.name,
                    timestamp = now
                )
            )
        }
    }

    fun saveRole(onSaved: (savedRoleId: Long, wasInlineFromPersonFlow: Boolean) -> Unit) {
        val form = _roleEditor.value
        val trimmedName = form.name.trim()
        if (trimmedName.isBlank()) {
            _roleEditor.value = form.copy(validationError = "Enter a role name (e.g., Front Desk, Venue Manager).")
            return
        }
        if (form.selectedPermissions.isEmpty()) {
            _roleEditor.value = form.copy(validationError = "Enable at least one permission before saving this role.")
            return
        }

        val normalizedPerms = RolePermissionEngine.enforceDependencies(form.selectedPermissions)
        val permsJson = RolePermissionEngine.serializePermissions(normalizedPerms)
        val now = System.currentTimeMillis()

        _roleEditor.value = form.copy(isSaving = true, validationError = null)
        viewModelScope.launch {
            val savedId = if (form.editingRoleId == null) {
                val createdId = roleRepository.insertRole(
                    TeamRoleEntity(
                        name = trimmedName,
                        description = form.description.trim(),
                        permissionsJson = permsJson,
                        configMode = form.configMode,
                        isActive = true,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                roleRepository.logActivity(
                    TeamActivityLogEntity(
                        actorMemberId = null,
                        actorName = "Account Owner",
                        roleId = createdId,
                        roleNameSnapshot = trimmedName,
                        activityScope = TeamActivityScope.ROLE_ADMIN,
                        category = TeamActivityCategory.ROLE_MANAGEMENT,
                        permissionKey = RolePermissionEngine.RM_ROLES_CREATE,
                        permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_ROLES_CREATE),
                        actionTitle = "Created Role",
                        actionDetails = "Created role \"$trimmedName\" with ${normalizedPerms.size} enabled permissions (${form.configMode.lowercase().replaceFirstChar { it.uppercase() }} mode).",
                        targetName = trimmedName,
                        timestamp = now
                    )
                )
                createdId
            } else {
                val existing = roleRepository.getRoleById(form.editingRoleId)
                val oldPermsCount = existing?.let { RolePermissionEngine.parsePermissions(it.permissionsJson).size } ?: 0
                val updated = TeamRoleEntity(
                    id = form.editingRoleId,
                    name = trimmedName,
                    description = form.description.trim(),
                    permissionsJson = permsJson,
                    configMode = form.configMode,
                    isActive = existing?.isActive ?: true,
                    createdAt = existing?.createdAt ?: now,
                    updatedAt = now
                )
                roleRepository.updateRoleAndSyncAssignedMembers(updated)

                // Also resync any multi-role members referencing this role
                val allRolesById = uiState.value.roles.associate { it.role.id to it.role }.toMutableMap()
                allRolesById[updated.id] = updated
                uiState.value.members
                    .filter { updated.id in RolePermissionEngine.memberAssignedRoleIds(it) }
                    .forEach { member ->
                        val assignedRoles = RolePermissionEngine.memberAssignedRoleIds(member)
                            .mapNotNull { allRolesById[it] }
                        val mergedNames = assignedRoles.joinToString(", ") { it.name }
                        val mergedPerms = assignedRoles
                            .flatMap { RolePermissionEngine.parsePermissions(it.permissionsJson) }
                            .toSet()
                        roleRepository.updateMember(
                            member.copy(
                                roleNameSnapshot = mergedNames,
                                permissionsSnapshotJson = RolePermissionEngine.serializePermissions(mergedPerms),
                                updatedAt = now
                            )
                        )
                    }
                val changeNote = if (existing != null && existing.name != trimmedName) {
                    "Renamed from \"${existing.name}\" to \"$trimmedName\" and updated permissions ($oldPermsCount -> ${normalizedPerms.size})."
                } else {
                    "Updated role details and permissions ($oldPermsCount -> ${normalizedPerms.size} enabled)."
                }
                roleRepository.logActivity(
                    TeamActivityLogEntity(
                        actorMemberId = null,
                        actorName = "Account Owner",
                        roleId = updated.id,
                        roleNameSnapshot = trimmedName,
                        activityScope = TeamActivityScope.ROLE_ADMIN,
                        category = TeamActivityCategory.ROLE_MANAGEMENT,
                        permissionKey = RolePermissionEngine.RM_ROLES_EDIT,
                        permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_ROLES_EDIT),
                        actionTitle = "Updated Role Definition",
                        actionDetails = changeNote,
                        targetName = trimmedName,
                        timestamp = now
                    )
                )
                form.editingRoleId
            }

            if (form.isInlineFromPersonFlow) {
                _personForm.value = _personForm.value.copy(
                    selectedRoleIds = _personForm.value.selectedRoleIds + savedId,
                    validationError = null
                )
            }

            _roleEditor.value = form.copy(isSaving = false)
            onSaved(savedId, form.isInlineFromPersonFlow)
        }
    }

    fun deleteRole(role: TeamRoleEntity, onResult: (String) -> Unit) {
        when (val check = RolePermissionEngine.checkRoleDeletion(role.id, uiState.value.members)) {
            is RoleDeletionCheck.Blocked -> {
                _actionError.value = check.message
                onResult(check.message)
                return
            }
            RoleDeletionCheck.Allowed -> {
                _actionError.value = null
                viewModelScope.launch {
                    roleRepository.deleteRole(role)
                    roleRepository.logActivity(
                        TeamActivityLogEntity(
                            actorMemberId = null,
                            actorName = "Account Owner",
                            roleId = role.id,
                            roleNameSnapshot = role.name,
                            activityScope = TeamActivityScope.ROLE_ADMIN,
                            category = TeamActivityCategory.ROLE_MANAGEMENT,
                            permissionKey = RolePermissionEngine.RM_ROLES_DELETE,
                            permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_ROLES_DELETE),
                            actionTitle = "Deleted Role",
                            actionDetails = "Deleted unused role \"${role.name}\".",
                            targetName = role.name,
                            timestamp = System.currentTimeMillis()
                        )
                    )
                    onResult("Role \"${role.name}\" deleted.")
                }
            }
        }
    }

    // --- Flow 6.2: Manual Team Accounts & Access Assignment (Full Page) ---

    fun startAddPerson() {
        _actionError.value = null
        val initial = PersonInviteEditUiState(
            editingMemberId = null,
            fullName = "",
            email = "",
            contactNumber = "",
            password = "",
            selectedRoleIds = emptySet(),
            scopeType = SpaceAccessScopeType.ALL_SPACES,
            selectedSpaceIds = emptySet()
        )
        _personForm.value = initial.copy(initialSnapshot = initial.toSnapshot())
    }

    fun startEditPerson(member: TeamMemberEntity) {
        _actionError.value = null
        val initial = PersonInviteEditUiState(
            editingMemberId = member.id,
            fullName = member.fullName,
            email = member.email.ifBlank { member.contactEmailOrPhone },
            contactNumber = member.contactNumber,
            password = "",
            selectedRoleIds = RolePermissionEngine.memberAssignedRoleIds(member),
            scopeType = member.scopeType,
            selectedSpaceIds = RolePermissionEngine.parseSpaceIds(member.assignedSpaceIdsJson)
        )
        _personForm.value = initial.copy(initialSnapshot = initial.toSnapshot())
    }

    fun onPersonNameChange(value: String) {
        _personForm.value = _personForm.value.copy(fullName = value, validationError = null)
    }

    fun onPersonEmailChange(value: String) {
        _personForm.value = _personForm.value.copy(email = value, validationError = null)
    }

    fun onPersonContactNumberChange(value: String) {
        _personForm.value = _personForm.value.copy(contactNumber = value, validationError = null)
    }

    fun onPersonPasswordChange(value: String) {
        _personForm.value = _personForm.value.copy(password = value, validationError = null)
    }

    fun onPersonRoleAssignmentTabChange(tabIndex: Int) {
        _personForm.value = _personForm.value.copy(
            roleAssignmentTab = tabIndex.coerceIn(0, 1),
            validationError = null
        )
    }

    fun onPersonToggleRole(roleId: Long) {
        val current = _personForm.value.selectedRoleIds
        val updated = if (roleId in current) current - roleId else current + roleId
        _personForm.value = _personForm.value.copy(selectedRoleIds = updated, validationError = null)
    }

    fun onPersonCustomRoleNameChange(value: String) {
        _personForm.value = _personForm.value.copy(customRoleName = value, validationError = null)
    }

    fun onPersonCustomRoleDescriptionChange(value: String) {
        _personForm.value = _personForm.value.copy(customRoleDescription = value, validationError = null)
    }

    fun onPersonCustomAdvancedToggle(enabled: Boolean) {
        _personForm.value = _personForm.value.copy(customAdvancedEnabled = enabled, validationError = null)
    }

    fun onPersonCustomToggleSectionBasic(sectionId: String, enabled: Boolean) {
        val current = _personForm.value
        val updated = RolePermissionEngine.toggleSectionBasic(
            currentPermissions = current.customPermissions,
            sectionId = sectionId,
            enabled = enabled
        )
        _personForm.value = current.copy(customPermissions = updated, validationError = null)
    }

    fun onPersonCustomTogglePermissionAdvanced(permissionKey: String, enabled: Boolean) {
        val current = _personForm.value
        val updated = RolePermissionEngine.toggleSinglePermissionAdvanced(
            currentPermissions = current.customPermissions,
            permissionKey = permissionKey,
            enabled = enabled
        )
        _personForm.value = current.copy(customPermissions = updated, validationError = null)
    }

    fun onPersonToggleAllSpaces(selectAll: Boolean) {
        _personForm.value = if (selectAll) {
            _personForm.value.copy(
                scopeType = SpaceAccessScopeType.ALL_SPACES,
                selectedSpaceIds = emptySet(),
                validationError = null
            )
        } else {
            _personForm.value.copy(
                scopeType = SpaceAccessScopeType.SELECTED_SPACES,
                selectedSpaceIds = emptySet(),
                validationError = null
            )
        }
    }

    fun onPersonToggleSpaceScope(spaceId: Long, allSpaceIds: Set<Long>) {
        val form = _personForm.value
        val currentEffective = if (form.scopeType == SpaceAccessScopeType.ALL_SPACES) {
            allSpaceIds
        } else {
            form.selectedSpaceIds
        }
        val updated = if (spaceId in currentEffective) {
            currentEffective - spaceId
        } else {
            currentEffective + spaceId
        }
        val isAllSelected = allSpaceIds.isNotEmpty() && updated.containsAll(allSpaceIds)
        _personForm.value = if (isAllSelected) {
            form.copy(
                scopeType = SpaceAccessScopeType.ALL_SPACES,
                selectedSpaceIds = emptySet(),
                validationError = null
            )
        } else {
            form.copy(
                scopeType = SpaceAccessScopeType.SELECTED_SPACES,
                selectedSpaceIds = updated,
                validationError = null
            )
        }
    }

    fun savePersonAssignment(onSaved: (String) -> Unit) {
        val form = _personForm.value
        val isNew = form.editingMemberId == null
        val useCustomRole = form.roleAssignmentTab == 1
        val error = RolePermissionEngine.validatePersonAssignment(
            fullName = form.fullName,
            email = form.email,
            contactNumber = form.contactNumber,
            password = form.password,
            isNewMember = isNew,
            selectedRoleIds = form.selectedRoleIds,
            scopeType = form.scopeType,
            selectedSpaceIds = form.selectedSpaceIds,
            useCustomRole = useCustomRole,
            customRoleName = form.customRoleName,
            customPermissions = form.customPermissions
        )
        if (error != null) {
            _personForm.value = form.copy(validationError = error)
            return
        }

        val now = System.currentTimeMillis()
        val scopeJson = if (form.scopeType == SpaceAccessScopeType.SELECTED_SPACES) {
            RolePermissionEngine.serializeSpaceIds(form.selectedSpaceIds)
        } else {
            "[]"
        }
        val trimmedEmail = form.email.trim()
        val trimmedContact = form.contactNumber.trim()
        val summaryContact = "$trimmedEmail • $trimmedContact"

        _personForm.value = form.copy(isSaving = true, validationError = null)
        viewModelScope.launch {
            val resolvedRoles: List<TeamRoleEntity> = if (useCustomRole) {
                val normalizedPerms = RolePermissionEngine.enforceDependencies(form.customPermissions)
                val permsJson = RolePermissionEngine.serializePermissions(normalizedPerms)
                val customRole = TeamRoleEntity(
                    name = form.customRoleName.trim(),
                    description = form.customRoleDescription.trim(),
                    permissionsJson = permsJson,
                    configMode = if (form.customAdvancedEnabled) RoleConfigMode.ADVANCED else RoleConfigMode.BASIC,
                    isActive = true,
                    createdAt = now,
                    updatedAt = now
                )
                val newRoleId = roleRepository.insertRole(customRole)
                listOf(customRole.copy(id = newRoleId))
            } else {
                uiState.value.roles
                    .map { it.role }
                    .filter { it.id in form.selectedRoleIds }
            }

            if (resolvedRoles.isEmpty()) {
                _personForm.value = form.copy(
                    isSaving = false,
                    validationError = "Selected role(s) could not be found."
                )
                return@launch
            }

            val mergedRoleNames = resolvedRoles.joinToString(", ") { it.name }
            val mergedPermissions = resolvedRoles
                .flatMap { RolePermissionEngine.parsePermissions(it.permissionsJson) }
                .toSet()
            val mergedPermissionsJson = RolePermissionEngine.serializePermissions(mergedPermissions)
            val assignedRoleIdsJson = RolePermissionEngine.serializeRoleIds(resolvedRoles.map { it.id }.toSet())
            val primaryRoleId = resolvedRoles.first().id

            if (isNew) {
                roleRepository.insertMember(
                    TeamMemberEntity(
                        fullName = form.fullName.trim(),
                        contactEmailOrPhone = summaryContact,
                        email = trimmedEmail,
                        contactNumber = trimmedContact,
                        ownerCode = activeOwnerCode.ifBlank { com.example.data.model.UserProfileEntity.DEMO_OWNER_CODE },
                        passwordHash = AuthEngine.hashPasswordSecure(form.password),
                        roleId = primaryRoleId,
                        assignedRoleIdsJson = assignedRoleIdsJson,
                        roleNameSnapshot = mergedRoleNames,
                        permissionsSnapshotJson = mergedPermissionsJson,
                        scopeType = form.scopeType,
                        assignedSpaceIdsJson = scopeJson,
                        status = TeamMemberStatus.ACTIVE,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                resolvedRoles.forEach { assignedRole ->
                    roleRepository.logActivity(
                        TeamActivityLogEntity(
                            actorMemberId = null,
                            actorName = "Account Owner",
                            roleId = assignedRole.id,
                            roleNameSnapshot = assignedRole.name,
                            activityScope = TeamActivityScope.ROLE_ADMIN,
                            category = TeamActivityCategory.ROLE_MANAGEMENT,
                            permissionKey = RolePermissionEngine.RM_PEOPLE_INVITE,
                            permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_PEOPLE_INVITE),
                            actionTitle = "Assigned Team Member",
                            actionDetails = "Created account for ${form.fullName.trim()} and assigned role \"${assignedRole.name}\".",
                            targetName = form.fullName.trim(),
                            timestamp = now
                        )
                    )
                }
                _personForm.value = PersonInviteEditUiState()
                onSaved("Created account for ${form.fullName.trim()} ($mergedRoleNames).")
            } else {
                val existing = uiState.value.members.firstOrNull { it.id == form.editingMemberId }
                if (existing != null) {
                    val nextPasswordHash = if (form.password.isNotBlank()) {
                        AuthEngine.hashPasswordSecure(form.password)
                    } else {
                        existing.passwordHash
                    }
                    roleRepository.updateMember(
                        existing.copy(
                            fullName = form.fullName.trim(),
                            contactEmailOrPhone = summaryContact,
                            email = trimmedEmail,
                            contactNumber = trimmedContact,
                            passwordHash = nextPasswordHash,
                            roleId = primaryRoleId,
                            assignedRoleIdsJson = assignedRoleIdsJson,
                            roleNameSnapshot = mergedRoleNames,
                            permissionsSnapshotJson = mergedPermissionsJson,
                            scopeType = form.scopeType,
                            assignedSpaceIdsJson = scopeJson,
                            updatedAt = now
                        )
                    )
                    resolvedRoles.forEach { assignedRole ->
                        roleRepository.logActivity(
                            TeamActivityLogEntity(
                                actorMemberId = null,
                                actorName = "Account Owner",
                                roleId = assignedRole.id,
                                roleNameSnapshot = assignedRole.name,
                                activityScope = TeamActivityScope.ROLE_ADMIN,
                                category = TeamActivityCategory.ROLE_MANAGEMENT,
                                permissionKey = RolePermissionEngine.RM_PEOPLE_CHANGE,
                                permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_PEOPLE_CHANGE),
                                actionTitle = "Updated Member Access",
                                actionDetails = "Updated account details, role assignment ($mergedRoleNames), or venue scope for ${form.fullName.trim()}.",
                                targetName = form.fullName.trim(),
                                timestamp = now
                            )
                        )
                    }
                }
                _personForm.value = PersonInviteEditUiState()
                onSaved("Updated access for ${form.fullName.trim()} ($mergedRoleNames).")
            }
        }
    }

    fun setMemberActive(member: TeamMemberEntity, isActive: Boolean) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            roleRepository.updateMember(
                member.copy(
                    status = if (isActive) TeamMemberStatus.ACTIVE else TeamMemberStatus.DISABLED,
                    updatedAt = now
                )
            )
            val roleIds = RolePermissionEngine.memberAssignedRoleIds(member)
            val targetRoleId = roleIds.firstOrNull() ?: member.roleId
            roleRepository.logActivity(
                TeamActivityLogEntity(
                    actorMemberId = null,
                    actorName = "Account Owner",
                    roleId = targetRoleId,
                    roleNameSnapshot = member.roleNameSnapshot,
                    activityScope = TeamActivityScope.ROLE_ADMIN,
                    category = TeamActivityCategory.ROLE_MANAGEMENT,
                    permissionKey = RolePermissionEngine.RM_PEOPLE_CHANGE,
                    permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_PEOPLE_CHANGE),
                    actionTitle = if (isActive) "Enabled Team Account" else "Disabled Team Account",
                    actionDetails = if (isActive) {
                        "Re-enabled account access for ${member.fullName}."
                    } else {
                        "Disabled account access for ${member.fullName}."
                    },
                    targetName = member.fullName,
                    timestamp = now
                )
            )
        }
    }

    fun deleteMember(member: TeamMemberEntity, onDone: (String) -> Unit) {
        _actionError.value = null
        viewModelScope.launch {
            roleRepository.deleteMember(member)
            val targetRoleId = RolePermissionEngine.memberAssignedRoleIds(member).firstOrNull() ?: member.roleId
            roleRepository.logActivity(
                TeamActivityLogEntity(
                    actorMemberId = null,
                    actorName = "Account Owner",
                    roleId = targetRoleId,
                    roleNameSnapshot = member.roleNameSnapshot,
                    activityScope = TeamActivityScope.ROLE_ADMIN,
                    category = TeamActivityCategory.ROLE_MANAGEMENT,
                    permissionKey = RolePermissionEngine.RM_PEOPLE_REMOVE,
                    permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_PEOPLE_REMOVE),
                    actionTitle = "Deleted Team Account",
                    actionDetails = "Permanently removed team account for ${member.fullName}.",
                    targetName = member.fullName,
                    timestamp = System.currentTimeMillis()
                )
            )
            onDone("Deleted account for ${member.fullName}.")
        }
    }

    /**
     * Toggles whether a specific role's privileges are active or paused for one assigned person
     * without affecting their overall account status or other assigned roles.
     */
    fun setMemberRoleEnabled(member: TeamMemberEntity, role: TeamRoleEntity, enabled: Boolean) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val currentDisabled = RolePermissionEngine.memberDisabledRoleIds(member)
            val nextDisabled = if (enabled) currentDisabled - role.id else currentDisabled + role.id
            val rolesById = uiState.value.roles.associate { it.role.id to it.role }
            val previewMember = member.copy(
                disabledRoleIdsJson = RolePermissionEngine.serializeRoleIds(nextDisabled),
                updatedAt = now
            )
            val effectivePerms = RolePermissionEngine.effectivePermissionsForMember(previewMember, rolesById)
            roleRepository.updateMember(
                previewMember.copy(
                    permissionsSnapshotJson = RolePermissionEngine.serializePermissions(effectivePerms)
                )
            )
            roleRepository.logActivity(
                TeamActivityLogEntity(
                    actorMemberId = null,
                    actorName = "Account Owner",
                    roleId = role.id,
                    roleNameSnapshot = role.name,
                    activityScope = TeamActivityScope.ROLE_ADMIN,
                    category = TeamActivityCategory.ROLE_MANAGEMENT,
                    permissionKey = RolePermissionEngine.RM_PEOPLE_CHANGE,
                    permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_PEOPLE_CHANGE),
                    actionTitle = if (enabled) "Enabled Role Privileges" else "Disabled Role Privileges",
                    actionDetails = if (enabled) {
                        "Re-enabled \"${role.name}\" privileges for ${member.fullName}."
                    } else {
                        "Paused \"${role.name}\" privileges for ${member.fullName} while keeping their account active."
                    },
                    targetName = member.fullName,
                    timestamp = now
                )
            )
        }
    }

    /**
     * Removes (unassigns) a person from a specific role without deleting their team account.
     */
    fun removeMemberFromRole(member: TeamMemberEntity, role: TeamRoleEntity, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val remainingRoleIds = RolePermissionEngine.memberAssignedRoleIds(member) - role.id
            val remainingDisabled = RolePermissionEngine.memberDisabledRoleIds(member) - role.id
            val rolesById = uiState.value.roles.associate { it.role.id to it.role }
            val remainingRoles = remainingRoleIds.mapNotNull { rolesById[it] }
            val nextRoleNameSnapshot = if (remainingRoles.isEmpty()) {
                "Unassigned"
            } else {
                remainingRoles.joinToString(", ") { it.name }
            }
            val updatedMember = member.copy(
                roleId = remainingRoleIds.firstOrNull(),
                assignedRoleIdsJson = RolePermissionEngine.serializeRoleIds(remainingRoleIds),
                disabledRoleIdsJson = RolePermissionEngine.serializeRoleIds(remainingDisabled),
                roleNameSnapshot = nextRoleNameSnapshot,
                updatedAt = now
            )
            val effectivePerms = RolePermissionEngine.effectivePermissionsForMember(updatedMember, rolesById)
            roleRepository.updateMember(
                updatedMember.copy(
                    permissionsSnapshotJson = RolePermissionEngine.serializePermissions(effectivePerms)
                )
            )
            roleRepository.logActivity(
                TeamActivityLogEntity(
                    actorMemberId = null,
                    actorName = "Account Owner",
                    roleId = role.id,
                    roleNameSnapshot = role.name,
                    activityScope = TeamActivityScope.ROLE_ADMIN,
                    category = TeamActivityCategory.ROLE_MANAGEMENT,
                    permissionKey = RolePermissionEngine.RM_PEOPLE_CHANGE,
                    permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_PEOPLE_CHANGE),
                    actionTitle = "Removed Person from Role",
                    actionDetails = "Removed ${member.fullName} from role \"${role.name}\".",
                    targetName = member.fullName,
                    timestamp = now
                )
            )
            onDone("Removed ${member.fullName} from ${role.name}.")
        }
    }

    /**
     * Assigns one or more existing team members to this role, immediately granting its permissions.
     */
    fun assignMembersToRole(role: TeamRoleEntity, memberIds: Set<Long>, onDone: (String) -> Unit) {
        if (memberIds.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val rolesById = uiState.value.roles.associate { it.role.id to it.role }
            val targets = uiState.value.members.filter { it.id in memberIds }
            var addedCount = 0
            targets.forEach { member ->
                val currentAssigned = RolePermissionEngine.memberAssignedRoleIds(member)
                val nextAssigned = currentAssigned + role.id
                val nextDisabled = RolePermissionEngine.memberDisabledRoleIds(member) - role.id
                val assignedRoles = nextAssigned.mapNotNull { rolesById[it] }
                val mergedNames = assignedRoles.joinToString(", ") { it.name }.ifBlank { role.name }
                val updatedMember = member.copy(
                    roleId = member.roleId ?: role.id,
                    assignedRoleIdsJson = RolePermissionEngine.serializeRoleIds(nextAssigned),
                    disabledRoleIdsJson = RolePermissionEngine.serializeRoleIds(nextDisabled),
                    roleNameSnapshot = mergedNames,
                    updatedAt = now
                )
                val effectivePerms = RolePermissionEngine.effectivePermissionsForMember(updatedMember, rolesById)
                roleRepository.updateMember(
                    updatedMember.copy(
                        permissionsSnapshotJson = RolePermissionEngine.serializePermissions(effectivePerms)
                    )
                )
                roleRepository.logActivity(
                    TeamActivityLogEntity(
                        actorMemberId = null,
                        actorName = "Account Owner",
                        roleId = role.id,
                        roleNameSnapshot = role.name,
                        activityScope = TeamActivityScope.ROLE_ADMIN,
                        category = TeamActivityCategory.ROLE_MANAGEMENT,
                        permissionKey = RolePermissionEngine.RM_PEOPLE_CHANGE,
                        permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(RolePermissionEngine.RM_PEOPLE_CHANGE),
                        actionTitle = "Assigned Person to Role",
                        actionDetails = "Assigned ${member.fullName} to role \"${role.name}\" with full role permissions.",
                        targetName = member.fullName,
                        timestamp = now
                    )
                )
                addedCount++
            }
            onDone(
                if (addedCount == 1) {
                    "Assigned ${targets.first().fullName} to ${role.name}."
                } else {
                    "Assigned $addedCount people to ${role.name}."
                }
            )
        }
    }

    /**
     * Records a live operational activity entry attributed to the currently signed-in owner or team member.
     */
    fun recordOperationalActivity(
        actorMemberId: Long?,
        actorName: String,
        roleId: Long?,
        roleNameSnapshot: String,
        category: String,
        permissionKey: String,
        actionTitle: String,
        actionDetails: String,
        targetName: String
    ) {
        viewModelScope.launch {
            roleRepository.logActivity(
                TeamActivityLogEntity(
                    actorMemberId = actorMemberId,
                    actorName = actorName.ifBlank { "Account Owner" },
                    roleId = roleId,
                    roleNameSnapshot = roleNameSnapshot,
                    activityScope = TeamActivityScope.MEMBER_ACTION,
                    category = category,
                    permissionKey = permissionKey,
                    permissionLabel = RoleActivityFilterEngine.permissionLabelForKey(permissionKey),
                    actionTitle = actionTitle,
                    actionDetails = actionDetails,
                    targetName = targetName,
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }
}
