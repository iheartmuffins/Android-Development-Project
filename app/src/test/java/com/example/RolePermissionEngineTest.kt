package com.example

import com.example.data.model.RoleConfigMode
import com.example.data.model.SpaceAccessScopeType
import com.example.data.model.TeamMemberEntity
import com.example.data.model.TeamMemberStatus
import com.example.data.model.TeamRoleEntity
import com.example.data.roles.RoleDeletionCheck
import com.example.data.roles.RolePermissionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RolePermissionEngineTest {

    @Test
    fun `basic mode toggle grants ordinary permissions and excludes optional event space powers`() {
        val afterEnable = RolePermissionEngine.toggleSectionBasic(
            currentPermissions = emptySet(),
            sectionId = "EVENT_SPACES",
            enabled = true
        )

        assertTrue(RolePermissionEngine.ES_VIEW in afterEnable)
        assertTrue(RolePermissionEngine.ES_CREATE in afterEnable)
        assertTrue(RolePermissionEngine.ES_EDIT in afterEnable)
        assertTrue(RolePermissionEngine.ES_DISABLE in afterEnable)
        // Optional capabilities remain opt-in under Advanced mode
        assertFalse(RolePermissionEngine.ES_MANAGE_QUESTIONS in afterEnable)
        assertFalse(RolePermissionEngine.ES_MANAGE_FACILITIES in afterEnable)
        // Event Spaces must never have a Delete permission
        val allEventSpaceKeys = RolePermissionEngine.sections
            .first { it.id == "EVENT_SPACES" }
            .options.map { it.key }
        assertTrue(allEventSpaceKeys.none { it.contains("DELETE") })
    }

    @Test
    fun `advanced mode enforces complete-operation view dependencies automatically`() {
        val withManageBids = RolePermissionEngine.toggleSinglePermissionAdvanced(
            currentPermissions = emptySet(),
            permissionKey = RolePermissionEngine.BM_MANAGE,
            enabled = true
        )
        assertTrue(RolePermissionEngine.BM_MANAGE in withManageBids)
        assertTrue(RolePermissionEngine.BM_VIEW in withManageBids)

        // Removing View removes dependent Manage actions so users never get stranded without View
        val afterRemovingView = RolePermissionEngine.toggleSinglePermissionAdvanced(
            currentPermissions = withManageBids,
            permissionKey = RolePermissionEngine.BM_VIEW,
            enabled = false
        )
        assertFalse(RolePermissionEngine.BM_VIEW in afterRemovingView)
        assertFalse(RolePermissionEngine.BM_MANAGE in afterRemovingView)

        // Role Management People create account implies People View + Roles View
        val withCreateAccount = RolePermissionEngine.toggleSinglePermissionAdvanced(
            currentPermissions = emptySet(),
            permissionKey = RolePermissionEngine.RM_PEOPLE_INVITE,
            enabled = true
        )
        assertTrue(RolePermissionEngine.RM_PEOPLE_VIEW in withCreateAccount)
        assertTrue(RolePermissionEngine.RM_ROLES_VIEW in withCreateAccount)
    }

    @Test
    fun `role deletion blocks when assigned accounts exist and allows once reassigned or deleted`() {
        val activeMember = TeamMemberEntity(
            id = 1L,
            fullName = "Jordan Lee",
            email = "jordan@example.com",
            roleId = 7L,
            status = TeamMemberStatus.ACTIVE
        )
        val disabledMember = TeamMemberEntity(
            id = 2L,
            fullName = "Sam Patel",
            email = "sam@example.com",
            roleId = 7L,
            status = TeamMemberStatus.DISABLED
        )

        val blocked = RolePermissionEngine.checkRoleDeletion(
            roleId = 7L,
            allMembers = listOf(activeMember, disabledMember)
        )
        assertTrue(blocked is RoleDeletionCheck.Blocked)
        assertEquals(2, (blocked as RoleDeletionCheck.Blocked).assignedCount)

        val allowed = RolePermissionEngine.checkRoleDeletion(
            roleId = 7L,
            allMembers = emptyList()
        )
        assertTrue(allowed is RoleDeletionCheck.Allowed)
    }

    @Test
    fun `scoped search filters roles strictly by role name and people by name role name or email`() {
        val opsRole = TeamRoleEntity(
            id = 1L,
            name = "Venue Operations Manager",
            description = "Handles ballroom scheduling",
            configMode = RoleConfigMode.BASIC,
            isActive = true
        )
        val bidRole = TeamRoleEntity(
            id = 2L,
            name = "Bid Specialist",
            description = "Reviews pricing proposals",
            configMode = RoleConfigMode.ADVANCED,
            isActive = false
        )
        val rolesById = mapOf(1L to opsRole, 2L to bidRole)

        // Roles search matches role name only (NOT description)
        assertTrue(RolePermissionEngine.matchesRoleSearch(opsRole, "Operations"))
        assertFalse(RolePermissionEngine.matchesRoleSearch(opsRole, "ballroom"))
        assertTrue(RolePermissionEngine.matchesRoleSearch(bidRole, "bid"))

        val member = TeamMemberEntity(
            id = 10L,
            fullName = "Maya Lin",
            email = "maya.lin@venueops.com",
            contactNumber = "+1 415 890 2311",
            roleId = 1L,
            assignedRoleIdsJson = RolePermissionEngine.serializeRoleIds(setOf(1L)),
            roleNameSnapshot = "Venue Operations Manager",
            status = TeamMemberStatus.ACTIVE
        )

        // People search matches person name, role name, and email (NOT phone number)
        assertTrue(RolePermissionEngine.matchesMemberSearch(member, rolesById, "maya"))
        assertTrue(RolePermissionEngine.matchesMemberSearch(member, rolesById, "Operations"))
        assertTrue(RolePermissionEngine.matchesMemberSearch(member, rolesById, "@venueops.com"))
        assertFalse(RolePermissionEngine.matchesMemberSearch(member, rolesById, "890 2311"))
        assertFalse(RolePermissionEngine.matchesMemberSearch(member, rolesById, "Bid Specialist"))
    }

    @Test
    fun `person assignment validates email, contact number, password, multi-role selection, and venue scope`() {
        val missingSpaces = RolePermissionEngine.validatePersonAssignment(
            fullName = "Morgan Chen",
            email = "morgan@example.com",
            contactNumber = "+1 555 010 2233",
            password = "secret123",
            isNewMember = true,
            selectedRoleIds = setOf(1L, 2L),
            scopeType = SpaceAccessScopeType.SELECTED_SPACES,
            selectedSpaceIds = emptySet()
        )
        assertNotNull(missingSpaces)

        val shortPassword = RolePermissionEngine.validatePersonAssignment(
            fullName = "Morgan Chen",
            email = "morgan@example.com",
            contactNumber = "+1 555 010 2233",
            password = "123",
            isNewMember = true,
            selectedRoleIds = setOf(1L),
            scopeType = SpaceAccessScopeType.ALL_SPACES,
            selectedSpaceIds = emptySet()
        )
        assertNotNull(shortPassword)

        val validSelected = RolePermissionEngine.validatePersonAssignment(
            fullName = "Morgan Chen",
            email = "morgan@example.com",
            contactNumber = "+1 555 010 2233",
            password = "secret123",
            isNewMember = true,
            selectedRoleIds = setOf(1L, 2L),
            scopeType = SpaceAccessScopeType.SELECTED_SPACES,
            selectedSpaceIds = setOf(10L, 11L)
        )
        assertNull(validSelected)

        // Editing an existing member allows blank password to keep existing hash
        val validEditWithoutPasswordChange = RolePermissionEngine.validatePersonAssignment(
            fullName = "Morgan Chen",
            email = "morgan@example.com",
            contactNumber = "+1 555 010 2233",
            password = "",
            isNewMember = false,
            selectedRoleIds = setOf(1L),
            scopeType = SpaceAccessScopeType.ALL_SPACES,
            selectedSpaceIds = emptySet()
        )
        assertNull(validEditWithoutPasswordChange)

        // Role deletion must also block when role is referenced via multi-role JSON
        val multiRoleMember = TeamMemberEntity(
            id = 9L,
            fullName = "Taylor Cruz",
            email = "taylor@example.com",
            contactNumber = "5551234567",
            roleId = 1L,
            assignedRoleIdsJson = RolePermissionEngine.serializeRoleIds(setOf(1L, 42L)),
            status = TeamMemberStatus.ACTIVE
        )
        val blockedSecondary = RolePermissionEngine.checkRoleDeletion(
            roleId = 42L,
            allMembers = listOf(multiRoleMember)
        )
        assertTrue(blockedSecondary is RoleDeletionCheck.Blocked)

        // Custom role tab requires custom role name and at least one permission
        val missingCustomName = RolePermissionEngine.validatePersonAssignment(
            fullName = "Morgan Chen",
            email = "morgan@example.com",
            contactNumber = "+1 555 010 2233",
            password = "secret123",
            isNewMember = true,
            selectedRoleIds = emptySet(),
            scopeType = SpaceAccessScopeType.ALL_SPACES,
            selectedSpaceIds = emptySet(),
            useCustomRole = true,
            customRoleName = "",
            customPermissions = setOf(RolePermissionEngine.ES_VIEW)
        )
        assertNotNull(missingCustomName)

        val validCustomRole = RolePermissionEngine.validatePersonAssignment(
            fullName = "Morgan Chen",
            email = "morgan@example.com",
            contactNumber = "+1 555 010 2233",
            password = "secret123",
            isNewMember = true,
            selectedRoleIds = emptySet(),
            scopeType = SpaceAccessScopeType.ALL_SPACES,
            selectedSpaceIds = emptySet(),
            useCustomRole = true,
            customRoleName = "Weekend Lead",
            customPermissions = setOf(RolePermissionEngine.ES_VIEW, RolePermissionEngine.DM_VIEW)
        )
        assertNull(validCustomRole)
    }
}
