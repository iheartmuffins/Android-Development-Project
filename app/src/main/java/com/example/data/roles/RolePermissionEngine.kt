package com.example.data.roles

import com.example.data.model.SpaceAccessScopeType
import com.example.data.model.TeamMemberEntity
import com.example.data.model.TeamMemberStatus
import com.example.data.model.TeamRoleEntity
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.security.MessageDigest

data class PermissionOption(
    val key: String,
    val label: String,
    val description: String,
    val isOptional: Boolean = false,
    val impliedViewKeys: Set<String> = emptySet()
)

data class PermissionSectionSpec(
    val id: String,
    val title: String,
    val basicSummary: String,
    val options: List<PermissionOption>
) {
    /**
     * Ordinary permissions granted automatically when enabling this section in Basic mode.
     * Optional Event Space capabilities remain opt-in under Advanced mode unless explicitly enabled.
     */
    val ordinaryKeys: Set<String>
        get() = options.filterNot { it.isOptional }.map { it.key }.toSet()

    val allKeys: Set<String>
        get() = options.map { it.key }.toSet()
}

sealed class RoleDeletionCheck {
    object Allowed : RoleDeletionCheck()
    data class Blocked(val assignedCount: Int, val message: String) : RoleDeletionCheck()
}

/**
 * Pure JVM permission catalog and validation engine implementing VenueBay's locked
 * Role Management specification (Sections G, H, and I):
 * - Basic vs. Advanced configuration preserving current permissions across mode switches.
 * - Complete-operation view dependencies (Manage actions always include required View access).
 * - No Delete permission for Event Spaces (Disable only).
 * - Role deletion safeguard requiring assigned team member accounts to be reassigned or deleted first.
 * - Separation of action permissions (Role) from venue access scope (Person assignment).
 */
object RolePermissionEngine {

    // 1. Event Spaces (Locked Section G: 4 core + 4 optional; no Delete)
    const val ES_VIEW = "ES_VIEW"
    const val ES_CREATE = "ES_CREATE"
    const val ES_EDIT = "ES_EDIT"
    const val ES_DISABLE = "ES_DISABLE"
    const val ES_MANAGE_QUESTIONS = "ES_MANAGE_QUESTIONS"
    const val ES_MANAGE_ADD_SPACES = "ES_MANAGE_ADD_SPACES"
    const val ES_MANAGE_FACILITIES = "ES_MANAGE_FACILITIES"
    const val ES_MANAGE_SERVICES = "ES_MANAGE_SERVICES"

    // 2. Date Management (Approved Proposal)
    const val DM_VIEW = "DM_VIEW"
    const val DM_DAY_ACTIVE = "DM_DAY_ACTIVE"
    const val DM_DAY_WINDOWS = "DM_DAY_WINDOWS"
    const val DM_DAY_SLOTS_CONFIG = "DM_DAY_SLOTS_CONFIG"
    const val DM_DAY_PRICING = "DM_DAY_PRICING"
    const val DM_DAY_RESET = "DM_DAY_RESET"
    const val DM_MANAGE_SLOTS = "DM_MANAGE_SLOTS"

    // 3. Bid Management (Locked Section H: 2 permissions)
    const val BM_VIEW = "BM_VIEW"
    const val BM_MANAGE = "BM_MANAGE"

    // 4. Confirmed Bookings & Payouts
    const val CB_VIEW = "CB_VIEW"
    const val CB_MANAGE = "CB_MANAGE"

    // 5. Role Management Administration (Locked Section I: 4 Roles + 4 People)
    const val RM_ROLES_VIEW = "RM_ROLES_VIEW"
    const val RM_ROLES_CREATE = "RM_ROLES_CREATE"
    const val RM_ROLES_EDIT = "RM_ROLES_EDIT"
    const val RM_ROLES_DELETE = "RM_ROLES_DELETE"
    const val RM_PEOPLE_VIEW = "RM_PEOPLE_VIEW"
    const val RM_PEOPLE_INVITE = "RM_PEOPLE_INVITE"
    const val RM_PEOPLE_CHANGE = "RM_PEOPLE_CHANGE"
    const val RM_PEOPLE_REMOVE = "RM_PEOPLE_REMOVE"

    val sections: List<PermissionSectionSpec> = listOf(
        PermissionSectionSpec(
            id = "EVENT_SPACES",
            title = "Event Spaces",
            basicSummary = "View, Create, Edit, and Disable event space listings (no Delete).",
            options = listOf(
                PermissionOption(
                    key = ES_VIEW,
                    label = "View event spaces",
                    description = "View provider listings and configuration details."
                ),
                PermissionOption(
                    key = ES_CREATE,
                    label = "Create event space",
                    description = "Complete the standard event-space creation workflow.",
                    impliedViewKeys = setOf(ES_VIEW)
                ),
                PermissionOption(
                    key = ES_EDIT,
                    label = "Edit event space",
                    description = "Update core event-space details, schedule defaults, and pricing.",
                    impliedViewKeys = setOf(ES_VIEW)
                ),
                PermissionOption(
                    key = ES_DISABLE,
                    label = "Disable event space",
                    description = "Toggle marketplace visibility (Active/Disabled) while preserving records.",
                    impliedViewKeys = setOf(ES_VIEW)
                ),
                PermissionOption(
                    key = ES_MANAGE_QUESTIONS,
                    label = "Manage customer questions",
                    description = "Configure optional custom questions shown during bidding.",
                    isOptional = true,
                    impliedViewKeys = setOf(ES_VIEW)
                ),
                PermissionOption(
                    key = ES_MANAGE_ADD_SPACES,
                    label = "Manage additional event spaces",
                    description = "Link or unlink optional additional spaces on a listing.",
                    isOptional = true,
                    impliedViewKeys = setOf(ES_VIEW)
                ),
                PermissionOption(
                    key = ES_MANAGE_FACILITIES,
                    label = "Manage facilities",
                    description = "Configure optional facilities offered with a space.",
                    isOptional = true,
                    impliedViewKeys = setOf(ES_VIEW)
                ),
                PermissionOption(
                    key = ES_MANAGE_SERVICES,
                    label = "Manage services",
                    description = "Configure optional services offered with a space.",
                    isOptional = true,
                    impliedViewKeys = setOf(ES_VIEW)
                )
            )
        ),
        PermissionSectionSpec(
            id = "DATE_MANAGEMENT",
            title = "Date & Schedule Management",
            basicSummary = "View 7-day schedules, edit day overrides, reset defaults, and toggle individual time slots.",
            options = listOf(
                PermissionOption(
                    key = DM_VIEW,
                    label = "View date management",
                    description = "View 7-day calendar overview, search dates, and inspect slots."
                ),
                PermissionOption(
                    key = DM_DAY_ACTIVE,
                    label = "Manage day open/closed status",
                    description = "Override whether a specific date is Open or Closed.",
                    impliedViewKeys = setOf(DM_VIEW)
                ),
                PermissionOption(
                    key = DM_DAY_WINDOWS,
                    label = "Manage day operating windows",
                    description = "Override operating time windows for a specific date.",
                    impliedViewKeys = setOf(DM_VIEW)
                ),
                PermissionOption(
                    key = DM_DAY_SLOTS_CONFIG,
                    label = "Manage day slot size",
                    description = "Override slot duration and unit for a specific date.",
                    impliedViewKeys = setOf(DM_VIEW)
                ),
                PermissionOption(
                    key = DM_DAY_PRICING,
                    label = "Manage day pricing & min bid",
                    description = "Override starting price and private minimum bid for a specific date.",
                    impliedViewKeys = setOf(DM_VIEW)
                ),
                PermissionOption(
                    key = DM_DAY_RESET,
                    label = "Reset day configuration",
                    description = "Restore a date's overrides back to space defaults.",
                    impliedViewKeys = setOf(DM_VIEW)
                ),
                PermissionOption(
                    key = DM_MANAGE_SLOTS,
                    label = "Manage individual time slots",
                    description = "Turn individual slots ON/OFF with typed-CONFIRM safeguards.",
                    impliedViewKeys = setOf(DM_VIEW)
                )
            )
        ),
        PermissionSectionSpec(
            id = "BID_MANAGEMENT",
            title = "Bid Management",
            basicSummary = "View incoming bids, negotiate alterations, run Final Review, and open Payment/Agreement gates.",
            options = listOf(
                PermissionOption(
                    key = BM_VIEW,
                    label = "View Bid Management",
                    description = "Read-only access to bids, staged statuses, and immutable histories."
                ),
                PermissionOption(
                    key = BM_MANAGE,
                    label = "Manage Bids",
                    description = "Complete workflow: negotiate blocks, reject bids, and open confirmation gates.",
                    impliedViewKeys = setOf(BM_VIEW)
                )
            )
        ),
        PermissionSectionSpec(
            id = "CONFIRMED_BOOKINGS",
            title = "Confirmed Bookings & Payouts",
            basicSummary = "View confirmed snapshots, confirm availability for staged payouts, resolve claims, and cancel bookings.",
            options = listOf(
                PermissionOption(
                    key = CB_VIEW,
                    label = "View confirmed bookings",
                    description = "Inspect read-only booking snapshots, payout progress, and activity logs."
                ),
                PermissionOption(
                    key = CB_MANAGE,
                    label = "Manage confirmed bookings",
                    description = "Confirm availability for Stage 1/2 payouts, approve claims, or cancel bookings.",
                    impliedViewKeys = setOf(CB_VIEW)
                )
            )
        ),
        PermissionSectionSpec(
            id = "ROLE_MANAGEMENT",
            title = "Role Management (Roles & People)",
            basicSummary = "View, create, edit, activate/deactivate, and delete roles; view, create, edit, enable/disable, and delete team accounts.",
            options = listOf(
                PermissionOption(
                    key = RM_ROLES_VIEW,
                    label = "Roles: View roles",
                    description = "View reusable roles, permissions, and assigned team members."
                ),
                PermissionOption(
                    key = RM_ROLES_CREATE,
                    label = "Roles: Create role",
                    description = "Create reusable roles (also required for inline custom role creation).",
                    impliedViewKeys = setOf(RM_ROLES_VIEW)
                ),
                PermissionOption(
                    key = RM_ROLES_EDIT,
                    label = "Roles: Edit role",
                    description = "Edit reusable roles and toggle active/inactive status.",
                    impliedViewKeys = setOf(RM_ROLES_VIEW)
                ),
                PermissionOption(
                    key = RM_ROLES_DELETE,
                    label = "Roles: Delete role",
                    description = "Delete unused roles after existing assignments are resolved.",
                    impliedViewKeys = setOf(RM_ROLES_VIEW)
                ),
                PermissionOption(
                    key = RM_PEOPLE_VIEW,
                    label = "People: View people",
                    description = "View team accounts, active/disabled status, assigned roles, and venue scope."
                ),
                PermissionOption(
                    key = RM_PEOPLE_INVITE,
                    label = "People: Create team account",
                    description = "Manually provision new team member accounts with credentials, role, and venue scope.",
                    impliedViewKeys = setOf(RM_PEOPLE_VIEW, RM_ROLES_VIEW)
                ),
                PermissionOption(
                    key = RM_PEOPLE_CHANGE,
                    label = "People: Edit access / toggle status",
                    description = "Update a team member's credentials, role, venue scope, or enabled/disabled status.",
                    impliedViewKeys = setOf(RM_PEOPLE_VIEW, RM_ROLES_VIEW)
                ),
                PermissionOption(
                    key = RM_PEOPLE_REMOVE,
                    label = "People: Delete team account",
                    description = "Permanently delete a team member's account.",
                    impliedViewKeys = setOf(RM_PEOPLE_VIEW)
                )
            )
        )
    )

    private val optionsByKey: Map<String, PermissionOption> = sections
        .flatMap { it.options }
        .associateBy { it.key }

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val stringListType = Types.newParameterizedType(List::class.java, String::class.java)
    private val stringListAdapter = moshi.adapter<List<String>>(stringListType)

    private val longListType = Types.newParameterizedType(List::class.java, Long::class.javaObjectType)
    private val longListAdapter = moshi.adapter<List<Long>>(longListType)

    fun serializePermissions(keys: Set<String>): String {
        return stringListAdapter.toJson(keys.sorted())
    }

    fun parsePermissions(json: String): Set<String> {
        if (json.isBlank()) return emptySet()
        return try {
            stringListAdapter.fromJson(json).orEmpty().toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun serializeSpaceIds(ids: Set<Long>): String {
        return longListAdapter.toJson(ids.sorted())
    }

    fun parseSpaceIds(json: String): Set<Long> {
        if (json.isBlank()) return emptySet()
        return try {
            longListAdapter.fromJson(json).orEmpty().toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun serializeRoleIds(ids: Set<Long>): String {
        return longListAdapter.toJson(ids.sorted())
    }

    fun parseRoleIds(json: String): Set<Long> {
        if (json.isBlank()) return emptySet()
        return try {
            longListAdapter.fromJson(json).orEmpty().toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun memberAssignedRoleIds(member: TeamMemberEntity): Set<Long> {
        val parsed = parseRoleIds(member.assignedRoleIdsJson)
        return if (parsed.isNotEmpty()) parsed else setOfNotNull(member.roleId)
    }

    fun memberDisabledRoleIds(member: TeamMemberEntity): Set<Long> {
        return parseRoleIds(member.disabledRoleIdsJson)
    }

    fun isRoleEnabledForMember(member: TeamMemberEntity, roleId: Long): Boolean {
        return roleId in memberAssignedRoleIds(member) && roleId !in memberDisabledRoleIds(member)
    }

    fun effectiveAssignedRoleIds(
        member: TeamMemberEntity,
        rolesById: Map<Long, TeamRoleEntity>
    ): Set<Long> {
        if (member.status != TeamMemberStatus.ACTIVE) return emptySet()
        val disabledIds = memberDisabledRoleIds(member)
        return memberAssignedRoleIds(member).filter { roleId ->
            roleId !in disabledIds && (rolesById[roleId]?.isActive != false)
        }.toSet()
    }

    fun effectivePermissionsForMember(
        member: TeamMemberEntity,
        rolesById: Map<Long, TeamRoleEntity>
    ): Set<String> {
        if (member.status != TeamMemberStatus.ACTIVE) return emptySet()
        val effectiveRoleIds = effectiveAssignedRoleIds(member, rolesById)
        if (effectiveRoleIds.isEmpty()) return emptySet()
        return effectiveRoleIds
            .mapNotNull { rolesById[it] }
            .flatMap { parsePermissions(it.permissionsJson) }
            .toSet()
    }

    fun hashPassword(rawPassword: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest(rawPassword.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Toggles a whole section in Basic mode.
     * Enabling grants all ordinary permissions in that section; disabling removes all keys in that section.
     */
    fun toggleSectionBasic(
        currentPermissions: Set<String>,
        sectionId: String,
        enabled: Boolean
    ): Set<String> {
        val section = sections.firstOrNull { it.id == sectionId } ?: return currentPermissions
        return if (enabled) {
            enforceDependencies(currentPermissions + section.ordinaryKeys)
        } else {
            currentPermissions - section.allKeys
        }
    }

    /**
     * Toggles a single granular permission in Advanced mode while enforcing complete-operation view dependencies.
     */
    fun toggleSinglePermissionAdvanced(
        currentPermissions: Set<String>,
        permissionKey: String,
        enabled: Boolean
    ): Set<String> {
        return if (enabled) {
            enforceDependencies(currentPermissions + permissionKey)
        } else {
            // If removing a View key, also remove any permissions that depend on that View key
            val dependents = optionsByKey.values
                .filter { permissionKey in it.impliedViewKeys }
                .map { it.key }
                .toSet()
            currentPermissions - permissionKey - dependents
        }
    }

    fun enforceDependencies(keys: Set<String>): Set<String> {
        val result = keys.toMutableSet()
        var changed = true
        while (changed) {
            changed = false
            for (k in result.toList()) {
                val implied = optionsByKey[k]?.impliedViewKeys.orEmpty()
                for (dep in implied) {
                    if (result.add(dep)) changed = true
                }
            }
        }
        return result
    }

    /**
     * Summarizes how many sections have active permissions for compact display on Role cards.
     */
    fun summarizeSectionBadges(permissions: Set<String>): List<String> {
        return sections.mapNotNull { section ->
            val count = permissions.count { it in section.allKeys }
            if (count == 0) {
                null
            } else if (section.ordinaryKeys.all { it in permissions }) {
                "${section.title.substringBefore(" (")} ($count)"
            } else {
                "${section.title.substringBefore(" (")} ($count/${section.options.size})"
            }
        }
    }

    /**
     * Scoped role search: matches strictly by role name.
     */
    fun matchesRoleSearch(role: TeamRoleEntity, query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        return role.name.contains(trimmed, ignoreCase = true)
    }

    /**
     * Scoped people search: matches strictly by person name, assigned role name(s), or email.
     */
    fun matchesMemberSearch(
        member: TeamMemberEntity,
        rolesById: Map<Long, TeamRoleEntity>,
        query: String
    ): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        if (member.fullName.contains(trimmed, ignoreCase = true)) return true
        if (member.email.contains(trimmed, ignoreCase = true)) return true
        if (member.roleNameSnapshot.contains(trimmed, ignoreCase = true)) return true
        val liveRoleNamesMatch = memberAssignedRoleIds(member)
            .mapNotNull { rolesById[it]?.name }
            .any { it.contains(trimmed, ignoreCase = true) }
        return liveRoleNamesMatch
    }

    /**
     * Scoped person-name-only search used inside Role Details -> People tab.
     */
    fun matchesPersonNameOnly(member: TeamMemberEntity, query: String): Boolean {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return true
        return member.fullName.contains(trimmed, ignoreCase = true)
    }

    /**
     * Role deletion safeguard: a role currently assigned to any team member cannot be deleted
     * until those accounts are reassigned to another role or deleted.
     */
    fun checkRoleDeletion(
        roleId: Long,
        allMembers: List<TeamMemberEntity>
    ): RoleDeletionCheck {
        val blocking = allMembers.filter { roleId in memberAssignedRoleIds(it) }
        return if (blocking.isEmpty()) {
            RoleDeletionCheck.Allowed
        } else {
            val names = blocking.joinToString(", ") { it.fullName }
            RoleDeletionCheck.Blocked(
                assignedCount = blocking.size,
                message = "Cannot delete this role while assigned to ${blocking.size} team ${if (blocking.size == 1) "member" else "members"} ($names). Reassign or delete their account first."
            )
        }
    }

    fun validatePersonAssignment(
        fullName: String,
        email: String,
        contactNumber: String,
        password: String,
        isNewMember: Boolean,
        selectedRoleIds: Set<Long>,
        scopeType: String,
        selectedSpaceIds: Set<Long>,
        useCustomRole: Boolean = false,
        customRoleName: String = "",
        customPermissions: Set<String> = emptySet()
    ): String? {
        if (fullName.trim().isBlank()) return "Enter the person's full name."
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank() || !trimmedEmail.contains("@") || !trimmedEmail.substringAfter("@").contains(".")) {
            return "Enter a valid email address."
        }
        val digitsCount = contactNumber.count { it.isDigit() }
        if (contactNumber.trim().isBlank() || digitsCount < 6) {
            return "Enter a valid contact number."
        }
        if (isNewMember) {
            if (password.length < 6) return "Enter a password with at least 6 characters."
        } else if (password.isNotEmpty() && password.length < 6) {
            return "New password must be at least 6 characters (or leave blank to keep current password)."
        }
        if (useCustomRole) {
            if (customRoleName.trim().isBlank()) {
                return "Enter a name for the custom role."
            }
            if (customPermissions.isEmpty()) {
                return "Enable at least one permission for the custom role."
            }
        } else if (selectedRoleIds.isEmpty()) {
            return "Select at least one predefined role or switch to Custom."
        }
        if (scopeType == SpaceAccessScopeType.SELECTED_SPACES && selectedSpaceIds.isEmpty()) {
            return "Select at least one event space or choose All Event Spaces."
        }
        return null
    }
}
