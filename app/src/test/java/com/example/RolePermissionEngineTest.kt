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

    @Test
    fun `activity filter engine scopes role vs member history and filters by date range, scope, category, and permission`() {
        val zone = java.time.ZoneOffset.UTC
        fun utcMillis(isoDate: String, hour: Int): Long =
            java.time.LocalDate.parse(isoDate).atTime(hour, 0).toInstant(zone).toEpochMilli()

        val logRoleCreate = com.example.data.model.TeamActivityLogEntity(
            id = 1L,
            actorMemberId = null,
            actorName = "Account Owner",
            roleId = 10L,
            roleNameSnapshot = "Bid Specialist",
            activityScope = com.example.data.model.TeamActivityScope.ROLE_ADMIN,
            category = com.example.data.model.TeamActivityCategory.ROLE_MANAGEMENT,
            permissionKey = RolePermissionEngine.RM_ROLES_CREATE,
            permissionLabel = "Roles: Create role",
            actionTitle = "Created Role",
            actionDetails = "Created Bid Specialist",
            targetName = "Bid Specialist",
            timestamp = utcMillis("2026-11-20", 10)
        )
        val logMemberBid = com.example.data.model.TeamActivityLogEntity(
            id = 2L,
            actorMemberId = 100L,
            actorName = "Devon Brooks",
            roleId = 10L,
            roleNameSnapshot = "Bid Specialist",
            activityScope = com.example.data.model.TeamActivityScope.MEMBER_ACTION,
            category = com.example.data.model.TeamActivityCategory.BID_MANAGEMENT,
            permissionKey = RolePermissionEngine.BM_MANAGE,
            permissionLabel = "Manage Bids",
            actionTitle = "Sent Counter-Proposal",
            actionDetails = "Updated offer on Indie Pop-Up",
            targetName = "Indie Pop-Up",
            timestamp = utcMillis("2026-11-25", 14)
        )
        val logOtherMember = com.example.data.model.TeamActivityLogEntity(
            id = 3L,
            actorMemberId = 200L,
            actorName = "Maya Lin",
            roleId = 20L,
            roleNameSnapshot = "Ops Manager",
            activityScope = com.example.data.model.TeamActivityScope.MEMBER_ACTION,
            category = com.example.data.model.TeamActivityCategory.DATE_MANAGEMENT,
            permissionKey = RolePermissionEngine.DM_MANAGE_SLOTS,
            permissionLabel = "Manage individual time slots",
            actionTitle = "Toggled Slot",
            actionDetails = "Closed 18:00 slot",
            targetName = "Ballroom",
            timestamp = utcMillis("2026-11-27", 9)
        )
        val allLogs = listOf(logRoleCreate, logMemberBid, logOtherMember)

        // Person History only returns actions performed by that member
        val devonLogs = com.example.data.roles.RoleActivityFilterEngine.logsForMember(allLogs, 100L)
        assertEquals(listOf(2L), devonLogs.map { it.id })

        // Role History returns BOTH role-admin events for that role AND actions by members assigned to that role
        val bidRoleLogs = com.example.data.roles.RoleActivityFilterEngine.logsForRole(
            allLogs = allLogs,
            roleId = 10L,
            assignedMemberIds = setOf(100L)
        )
        assertEquals(listOf(2L, 1L), bidRoleLogs.map { it.id })

        // Date Range filter (inclusive)
        val dateFiltered = com.example.data.roles.RoleActivityFilterEngine.filterLogs(
            logs = bidRoleLogs,
            filter = com.example.data.roles.TeamActivityFilterState(
                fromDateIso = "2026-11-24",
                toDateIso = "2026-11-26"
            ),
            zoneId = zone
        )
        assertEquals(listOf(2L), dateFiltered.map { it.id })

        // Permission filter across static collapsible sections
        val permissionFiltered = com.example.data.roles.RoleActivityFilterEngine.filterLogs(
            logs = bidRoleLogs,
            filter = com.example.data.roles.TeamActivityFilterState(
                selectedPermissionKeys = setOf(RolePermissionEngine.RM_ROLES_CREATE)
            ),
            zoneId = zone
        )
        assertEquals(listOf(1L), permissionFiltered.map { it.id })

        // Actor-name-only search matches actor name and does NOT match target venue or details
        val actorMatched = com.example.data.roles.RoleActivityFilterEngine.filterLogs(
            logs = allLogs,
            filter = com.example.data.roles.TeamActivityFilterState(
                actorSearchQuery = "Maya"
            ),
            zoneId = zone
        )
        assertEquals(listOf(3L), actorMatched.map { it.id })

        val targetNotMatched = com.example.data.roles.RoleActivityFilterEngine.filterLogs(
            logs = allLogs,
            filter = com.example.data.roles.TeamActivityFilterState(
                actorSearchQuery = "Ballroom"
            ),
            zoneId = zone
        )
        assertTrue(targetNotMatched.isEmpty())

        // Static section toggle selects and clears all permissions in a section
        val allFiveSections = com.example.data.roles.RoleActivityFilterEngine.allSections
        assertEquals(5, allFiveSections.size)
        val withDateSection = com.example.data.roles.RoleActivityFilterEngine.toggleSectionPermissions(
            currentSelectedKeys = emptySet(),
            sectionId = "DATE_MANAGEMENT",
            selectAll = true
        )
        assertTrue(RolePermissionEngine.DM_MANAGE_SLOTS in withDateSection)
        val dateSectionLogs = com.example.data.roles.RoleActivityFilterEngine.filterLogs(
            logs = allLogs,
            filter = com.example.data.roles.TeamActivityFilterState(
                selectedPermissionKeys = withDateSection
            ),
            zoneId = zone
        )
        assertEquals(listOf(3L), dateSectionLogs.map { it.id })
    }

    @Test
    fun `per-role disable pauses privileges for that role only and name-only search ignores email and role`() {
        val bidRole = TeamRoleEntity(
            id = 1L,
            name = "Bid Specialist",
            permissionsJson = RolePermissionEngine.serializePermissions(
                setOf(RolePermissionEngine.BM_VIEW, RolePermissionEngine.BM_MANAGE)
            ),
            isActive = true
        )
        val opsRole = TeamRoleEntity(
            id = 2L,
            name = "Venue Operations",
            permissionsJson = RolePermissionEngine.serializePermissions(
                setOf(RolePermissionEngine.ES_VIEW, RolePermissionEngine.ES_EDIT)
            ),
            isActive = true
        )
        val rolesById = mapOf(1L to bidRole, 2L to opsRole)

        val memberWithPausedBidRole = TeamMemberEntity(
            id = 5L,
            fullName = "Devon Brooks",
            email = "devon.brooks@venuebay.com",
            roleId = 1L,
            assignedRoleIdsJson = RolePermissionEngine.serializeRoleIds(setOf(1L, 2L)),
            disabledRoleIdsJson = RolePermissionEngine.serializeRoleIds(setOf(1L)),
            status = TeamMemberStatus.ACTIVE
        )

        assertFalse(RolePermissionEngine.isRoleEnabledForMember(memberWithPausedBidRole, 1L))
        assertTrue(RolePermissionEngine.isRoleEnabledForMember(memberWithPausedBidRole, 2L))
        assertEquals(
            setOf(2L),
            RolePermissionEngine.effectiveAssignedRoleIds(memberWithPausedBidRole, rolesById)
        )

        val effectivePerms = RolePermissionEngine.effectivePermissionsForMember(
            member = memberWithPausedBidRole,
            rolesById = rolesById
        )
        assertFalse(RolePermissionEngine.BM_MANAGE in effectivePerms)
        assertTrue(RolePermissionEngine.ES_EDIT in effectivePerms)

        // Disabled account revokes all permissions regardless of role enablement
        val disabledAccount = memberWithPausedBidRole.copy(status = TeamMemberStatus.DISABLED)
        assertTrue(
            RolePermissionEngine.effectivePermissionsForMember(disabledAccount, rolesById).isEmpty()
        )

        // Role Details -> People search matches person name strictly (ignores email domain & role name)
        assertTrue(RolePermissionEngine.matchesPersonNameOnly(memberWithPausedBidRole, "Devon"))
        assertFalse(RolePermissionEngine.matchesPersonNameOnly(memberWithPausedBidRole, "venuebay.com"))
        assertFalse(RolePermissionEngine.matchesPersonNameOnly(memberWithPausedBidRole, "Bid Specialist"))
    }

    @Test
    fun `option B scopedSectionsFor hides unused sections and lists only enabled plus historical log permissions`() {
        val enabledPermissions = setOf(
            RolePermissionEngine.BM_VIEW,
            RolePermissionEngine.BM_MANAGE
        )
        val roleAdminLog = com.example.data.model.TeamActivityLogEntity(
            id = 50L,
            actorMemberId = null,
            actorName = "Account Owner",
            roleId = 1L,
            roleNameSnapshot = "Bid Specialist",
            activityScope = com.example.data.model.TeamActivityScope.ROLE_ADMIN,
            category = com.example.data.model.TeamActivityCategory.ROLE_MANAGEMENT,
            permissionKey = RolePermissionEngine.RM_ROLES_CREATE,
            permissionLabel = "Roles: Create role",
            actionTitle = "Created Role",
            actionDetails = "Created Bid Specialist",
            targetName = "Bid Specialist",
            timestamp = 1_700_000_000_000L
        )

        val scopedSections = com.example.data.roles.RoleActivityFilterEngine.scopedSectionsFor(
            enabledPermissionKeys = enabledPermissions,
            logs = listOf(roleAdminLog)
        )

        // Event Spaces, Date Management, Confirmed Bookings have zero enabled & zero logged permissions -> HIDDEN!
        assertEquals(listOf("BID_MANAGEMENT", "ROLE_MANAGEMENT"), scopedSections.map { it.id })

        val bidSection = scopedSections.first { it.id == "BID_MANAGEMENT" }
        assertEquals(
            listOf(RolePermissionEngine.BM_VIEW, RolePermissionEngine.BM_MANAGE),
            bidSection.options.map { it.key }
        )
        assertTrue(bidSection.options.none { it.isHistoricalOnly })

        val roleSection = scopedSections.first { it.id == "ROLE_MANAGEMENT" }
        assertEquals(listOf(RolePermissionEngine.RM_ROLES_CREATE), roleSection.options.map { it.key })
        assertTrue(roleSection.options.first().isHistoricalOnly)
    }
}
