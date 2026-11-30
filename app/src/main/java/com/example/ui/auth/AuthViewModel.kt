package com.example.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.auth.AuthAttemptResult
import com.example.data.auth.AuthEngine
import com.example.data.model.AuthAccountType
import com.example.data.model.AuthSessionEntity
import com.example.data.model.ProfileRole
import com.example.data.model.SpaceAccessScopeType
import com.example.data.model.TeamMemberEntity
import com.example.data.model.UserProfileEntity
import com.example.data.repository.RoleManagementRepository
import com.example.data.repository.UserProfileRepository
import com.example.data.roles.RolePermissionEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Year

data class ActiveActorContext(
    val actorMemberId: Long? = null,
    val actorName: String = "Account Owner",
    val roleId: Long? = null,
    val roleNameSnapshot: String = ""
)

data class AuthSessionUiState(
    val isInitialized: Boolean = false,
    val session: AuthSessionEntity? = null,
    val activeTeamMember: TeamMemberEntity? = null,
    val activeTeamRoleNames: String = "",
    val effectivePermissions: Set<String>? = null, // null = unrestricted Account Owner
    val accessibleSpaceIds: Set<Long>? = null, // null = unrestricted (Owner or ALL_SPACES)
    val actorContext: ActiveActorContext = ActiveActorContext(),
    val teamMemberRevocationReason: String? = null
) {
    val isSignedIn: Boolean
        get() = session?.isSignedIn == true

    val accountType: String
        get() = session?.accountType ?: AuthAccountType.CUSTOMER

    val isTeamMemberSession: Boolean
        get() = isSignedIn && accountType == AuthAccountType.TEAM_MEMBER

    fun hasPermission(permissionKey: String): Boolean {
        return effectivePermissions == null || permissionKey in effectivePermissions
    }

    fun hasAnyPermission(vararg permissionKeys: String): Boolean {
        return effectivePermissions == null || permissionKeys.any { it in effectivePermissions }
    }
}

data class AuthFormUiState(
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null
)

class AuthViewModel(
    private val userProfileRepository: UserProfileRepository,
    private val roleManagementRepository: RoleManagementRepository
) : ViewModel() {

    private val _loginUiState = MutableStateFlow(AuthFormUiState())
    val loginUiState: StateFlow<AuthFormUiState> = _loginUiState.asStateFlow()

    private val _signUpUiState = MutableStateFlow(AuthFormUiState())
    val signUpUiState: StateFlow<AuthFormUiState> = _signUpUiState.asStateFlow()

    private val _sessionEndedNotice = MutableStateFlow<String?>(null)
    val sessionEndedNotice: StateFlow<String?> = _sessionEndedNotice.asStateFlow()

    val sessionUiState: StateFlow<AuthSessionUiState> = combine(
        userProfileRepository.observeAuthSession(),
        roleManagementRepository.observeAllMembers(),
        roleManagementRepository.observeAllRoles()
    ) { session, members, roles ->
        if (session == null || !session.isSignedIn) {
            AuthSessionUiState(
                isInitialized = true,
                session = null,
                activeTeamMember = null,
                activeTeamRoleNames = "",
                effectivePermissions = null,
                accessibleSpaceIds = null,
                actorContext = ActiveActorContext()
            )
        } else if (session.accountType == AuthAccountType.TEAM_MEMBER) {
            val member = members.firstOrNull { it.id == session.teamMemberId }
                ?: members.firstOrNull { it.email.equals(session.email, ignoreCase = true) }
            val rolesById = roles.associateBy { it.id }
            val assignedIds = member?.let { RolePermissionEngine.memberAssignedRoleIds(it) }.orEmpty()
            val roleNames = assignedIds.mapNotNull { rolesById[it]?.name }
                .joinToString(", ")
                .ifBlank { member?.roleNameSnapshot.orEmpty() }
            val effectivePerms = if (member != null) {
                RolePermissionEngine.effectivePermissionsForMember(member, rolesById)
            } else {
                emptySet()
            }
            val scopedSpaceIds = if (member != null && member.scopeType == SpaceAccessScopeType.SELECTED_SPACES) {
                RolePermissionEngine.parseSpaceIds(member.assignedSpaceIdsJson)
            } else {
                null
            }
            val primaryRoleId = assignedIds.firstOrNull() ?: member?.roleId
            val revocationReason = AuthEngine.evaluateTeamMemberSessionRevocation(
                isSignedIn = session.isSignedIn,
                accountType = session.accountType,
                member = member
            )
            AuthSessionUiState(
                isInitialized = true,
                session = session,
                activeTeamMember = member,
                activeTeamRoleNames = roleNames,
                effectivePermissions = effectivePerms,
                accessibleSpaceIds = scopedSpaceIds,
                actorContext = ActiveActorContext(
                    actorMemberId = member?.id,
                    actorName = member?.fullName ?: session.displayName.ifBlank { "Team Member" },
                    roleId = primaryRoleId,
                    roleNameSnapshot = roleNames
                ),
                teamMemberRevocationReason = revocationReason
            )
        } else {
            AuthSessionUiState(
                isInitialized = true,
                session = session,
                activeTeamMember = null,
                activeTeamRoleNames = "",
                effectivePermissions = null,
                accessibleSpaceIds = null,
                actorContext = ActiveActorContext(
                    actorMemberId = null,
                    actorName = if (session.accountType == AuthAccountType.OWNER) {
                        "Account Owner"
                    } else {
                        session.displayName.ifBlank { "Customer" }
                    },
                    roleId = null,
                    roleNameSnapshot = ""
                )
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AuthSessionUiState(isInitialized = false)
    )

    fun clearLoginError() {
        _loginUiState.value = _loginUiState.value.copy(errorMessage = null)
    }

    fun clearSignUpError() {
        _signUpUiState.value = _signUpUiState.value.copy(errorMessage = null)
    }

    fun clearSessionEndedNotice() {
        _sessionEndedNotice.value = null
    }

    fun login(
        accountType: String,
        ownerCode: String = "",
        email: String,
        password: String,
        onSuccess: (String) -> Unit
    ) {
        val validationError = if (accountType == AuthAccountType.TEAM_MEMBER) {
            AuthEngine.validateTeamMemberLogin(ownerCode, email, password)
        } else {
            AuthEngine.validateLogin(email, password)
        }
        if (validationError != null) {
            _loginUiState.value = AuthFormUiState(isSubmitting = false, errorMessage = validationError)
            return
        }

        _sessionEndedNotice.value = null
        _loginUiState.value = AuthFormUiState(isSubmitting = true, errorMessage = null)
        viewModelScope.launch {
            val result = when (accountType) {
                AuthAccountType.TEAM_MEMBER -> {
                    val members = roleManagementRepository.getAllMembersOnce()
                    val ownerProfile = userProfileRepository.getOwnerProfileOnce()
                    val activeOwnerCode = ownerProfile?.ownerCode?.ifBlank { UserProfileEntity.DEMO_OWNER_CODE }
                        ?: UserProfileEntity.DEMO_OWNER_CODE
                    AuthEngine.authenticateTeamMember(
                        members = members,
                        ownerCode = ownerCode,
                        email = email,
                        password = password,
                        activeOwnerCode = activeOwnerCode
                    )
                }
                AuthAccountType.OWNER, AuthAccountType.CUSTOMER -> {
                    val profiles = userProfileRepository.getAllProfilesOnce()
                    AuthEngine.authenticateProfile(profiles, accountType, email, password)
                }
                else -> AuthAttemptResult.Error("Select Customer, Owner, or Team Member.")
            }

            when (result) {
                is AuthAttemptResult.Error -> {
                    _loginUiState.value = AuthFormUiState(isSubmitting = false, errorMessage = result.message)
                }
                is AuthAttemptResult.Success -> {
                    if (result.accountType == AuthAccountType.OWNER) {
                        userProfileRepository.setVenueManagementEnabled(true)
                    }
                    userProfileRepository.saveAuthSession(
                        AuthSessionEntity(
                            isSignedIn = true,
                            accountType = result.accountType,
                            email = result.email,
                            displayName = result.displayName,
                            teamMemberId = result.teamMemberId,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    _loginUiState.value = AuthFormUiState(isSubmitting = false, errorMessage = null)
                    onSuccess(result.accountType)
                }
            }
        }
    }

    fun signUp(
        accountType: String,
        fullName: String,
        email: String,
        phone: String,
        city: String,
        password: String,
        confirmPassword: String,
        onSuccess: (String) -> Unit
    ) {
        val validationError = AuthEngine.validateSignUp(
            accountType = accountType,
            fullName = fullName,
            email = email,
            phone = phone,
            city = city,
            password = password,
            confirmPassword = confirmPassword
        )
        if (validationError != null) {
            _signUpUiState.value = AuthFormUiState(isSubmitting = false, errorMessage = validationError)
            return
        }

        _signUpUiState.value = AuthFormUiState(isSubmitting = true, errorMessage = null)
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val trimmedName = fullName.trim()
            val trimmedEmail = email.trim()
            val trimmedPhone = phone.trim()
            val trimmedCity = city.trim()
            val hashedPassword = AuthEngine.hashPasswordSecure(password)
            val currentYear = try {
                Year.now().value.toString()
            } catch (_: Exception) {
                "2026"
            }

            if (accountType == AuthAccountType.OWNER) {
                val existingOwner = userProfileRepository.getOwnerProfileOnce()
                val resolvedOwnerCode = existingOwner?.ownerCode?.ifBlank { AuthEngine.generateOwnerCode() }
                    ?: AuthEngine.generateOwnerCode()
                val updatedOwner = UserProfileEntity(
                    id = UserProfileEntity.OWNER_PROFILE_ID,
                    profileRole = ProfileRole.OWNER,
                    displayName = trimmedName,
                    bio = existingOwner?.bio.orEmpty(),
                    city = trimmedCity,
                    photoUri = existingOwner?.photoUri,
                    memberSinceLabel = currentYear,
                    privateEmail = trimmedEmail,
                    privatePhone = trimmedPhone,
                    ownerCode = resolvedOwnerCode,
                    passwordHash = hashedPassword,
                    isVenueManagementEnabled = true,
                    updatedAt = now
                )
                userProfileRepository.saveProfile(updatedOwner)
                userProfileRepository.setVenueManagementEnabled(true)
            } else {
                val existingCustomer = userProfileRepository.getCustomerProfileOnce()
                val updatedCustomer = UserProfileEntity(
                    id = UserProfileEntity.CUSTOMER_PROFILE_ID,
                    profileRole = ProfileRole.CUSTOMER,
                    displayName = trimmedName,
                    bio = existingCustomer?.bio.orEmpty(),
                    city = trimmedCity,
                    photoUri = existingCustomer?.photoUri,
                    memberSinceLabel = currentYear,
                    privateEmail = trimmedEmail,
                    privatePhone = trimmedPhone,
                    ownerCode = "",
                    passwordHash = hashedPassword,
                    isVenueManagementEnabled = existingCustomer?.isVenueManagementEnabled ?: false,
                    updatedAt = now
                )
                userProfileRepository.saveProfile(updatedCustomer)
            }

            userProfileRepository.saveAuthSession(
                AuthSessionEntity(
                    isSignedIn = true,
                    accountType = accountType,
                    email = trimmedEmail,
                    displayName = trimmedName,
                    teamMemberId = null,
                    updatedAt = now
                )
            )
            _signUpUiState.value = AuthFormUiState(isSubmitting = false, errorMessage = null)
            onSuccess(accountType)
        }
    }

    fun signOut(onSignedOut: () -> Unit) {
        viewModelScope.launch {
            userProfileRepository.clearAuthSession()
            _sessionEndedNotice.value = null
            _loginUiState.value = AuthFormUiState()
            _signUpUiState.value = AuthFormUiState()
            onSignedOut()
        }
    }

    fun forceSignOutWithNotice(reason: String, onSignedOut: () -> Unit) {
        viewModelScope.launch {
            userProfileRepository.clearAuthSession()
            _sessionEndedNotice.value = reason
            _loginUiState.value = AuthFormUiState()
            _signUpUiState.value = AuthFormUiState()
            onSignedOut()
        }
    }
}
