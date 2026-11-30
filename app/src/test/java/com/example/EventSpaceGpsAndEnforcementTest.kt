package com.example

import com.example.data.model.AuthAccountType
import com.example.data.model.AuthSessionEntity
import com.example.data.model.EventSpaceEntity
import com.example.data.model.RoleConfigMode
import com.example.data.model.SpaceAccessScopeType
import com.example.data.model.TeamMemberEntity
import com.example.data.model.TeamMemberStatus
import com.example.data.model.TeamRoleEntity
import com.example.data.roles.RolePermissionEngine
import com.example.ui.auth.AuthSessionUiState
import com.example.ui.eventspace.EventSpaceFormState
import com.example.ui.location.VenueLocationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EventSpaceGpsAndEnforcementTest {

    @Test
    fun ownerSession_hasUnrestrictedPermissions() {
        val ownerSession = AuthSessionUiState(
            isInitialized = true,
            session = AuthSessionEntity(
                isSignedIn = true,
                accountType = AuthAccountType.OWNER,
                email = "maya.lin@venuebay.com",
                displayName = "Meridian Hospitality Group"
            ),
            effectivePermissions = null,
            accessibleSpaceIds = null
        )

        assertTrue(ownerSession.hasPermission(RolePermissionEngine.RM_ROLES_VIEW))
        assertTrue(ownerSession.hasPermission(RolePermissionEngine.ES_CREATE))
        assertTrue(ownerSession.hasPermission(RolePermissionEngine.CB_MANAGE))
        assertTrue(
            ownerSession.hasAnyPermission(
                RolePermissionEngine.RM_ROLES_VIEW,
                RolePermissionEngine.RM_PEOPLE_VIEW
            )
        )
    }

    @Test
    fun devonBrooksBidSpecialist_hidesRolesTabAndBlocksUnauthorizedActions() {
        val bidSpecialistPerms = RolePermissionEngine.enforceDependencies(
            setOf(
                RolePermissionEngine.ES_VIEW,
                RolePermissionEngine.DM_VIEW,
                RolePermissionEngine.BM_VIEW,
                RolePermissionEngine.BM_MANAGE,
                RolePermissionEngine.CB_VIEW
            )
        )
        val bidRole = TeamRoleEntity(
            id = 2L,
            name = "Bid & Pricing Specialist",
            permissionsJson = RolePermissionEngine.serializePermissions(bidSpecialistPerms),
            configMode = RoleConfigMode.ADVANCED,
            isActive = true
        )
        val devon = TeamMemberEntity(
            id = 10L,
            fullName = "Devon Brooks",
            email = "devon.brooks@venuebay.com",
            roleId = 2L,
            assignedRoleIdsJson = RolePermissionEngine.serializeRoleIds(setOf(2L)),
            scopeType = SpaceAccessScopeType.SELECTED_SPACES,
            assignedSpaceIdsJson = RolePermissionEngine.serializeSpaceIds(setOf(1L)),
            status = TeamMemberStatus.ACTIVE
        )

        val effectivePerms = RolePermissionEngine.effectivePermissionsForMember(
            member = devon,
            rolesById = mapOf(2L to bidRole)
        )
        val devonSession = AuthSessionUiState(
            isInitialized = true,
            session = AuthSessionEntity(
                isSignedIn = true,
                accountType = AuthAccountType.TEAM_MEMBER,
                email = devon.email,
                displayName = devon.fullName,
                teamMemberId = devon.id
            ),
            activeTeamMember = devon,
            activeTeamRoleNames = bidRole.name,
            effectivePermissions = effectivePerms,
            accessibleSpaceIds = setOf(1L)
        )

        // Roles tab must be hidden completely
        assertFalse(
            devonSession.hasAnyPermission(
                RolePermissionEngine.RM_ROLES_VIEW,
                RolePermissionEngine.RM_PEOPLE_VIEW
            )
        )
        assertFalse(devonSession.hasPermission(RolePermissionEngine.RM_ROLES_VIEW))
        assertFalse(devonSession.hasPermission(RolePermissionEngine.RM_PEOPLE_VIEW))

        // Venues, Schedule view, Bids manage, Confirmed Bookings view are granted
        assertTrue(devonSession.hasPermission(RolePermissionEngine.ES_VIEW))
        assertTrue(devonSession.hasPermission(RolePermissionEngine.DM_VIEW))
        assertTrue(devonSession.hasPermission(RolePermissionEngine.BM_VIEW))
        assertTrue(devonSession.hasPermission(RolePermissionEngine.BM_MANAGE))
        assertTrue(devonSession.hasPermission(RolePermissionEngine.CB_VIEW))

        // Unauthorized mutations must be denied
        assertFalse(devonSession.hasPermission(RolePermissionEngine.ES_CREATE))
        assertFalse(devonSession.hasPermission(RolePermissionEngine.ES_EDIT))
        assertFalse(devonSession.hasPermission(RolePermissionEngine.ES_DISABLE))
        assertFalse(devonSession.hasPermission(RolePermissionEngine.ES_MANAGE_FACILITIES))
        assertFalse(devonSession.hasPermission(RolePermissionEngine.ES_MANAGE_SERVICES))
        assertFalse(devonSession.hasPermission(RolePermissionEngine.DM_DAY_ACTIVE))
        assertFalse(devonSession.hasPermission(RolePermissionEngine.DM_MANAGE_SLOTS))
        assertFalse(devonSession.hasPermission(RolePermissionEngine.CB_MANAGE))
    }

    @Test
    fun eventSpaceGpsCoordinates_helperAndFormDirtyStateWorkCorrectly() {
        val taggedSpace = EventSpaceEntity(
            id = 1L,
            name = "Grand Oak Ballroom",
            address = "1400 Grand Boulevard, San Francisco",
            latitude = 37.7946,
            longitude = -122.3999
        )
        val untaggedSpace = EventSpaceEntity(
            id = 2L,
            name = "Downtown Creative Loft",
            address = "240 Mercer Street, San Francisco",
            latitude = null,
            longitude = null
        )

        assertTrue(taggedSpace.hasGpsCoordinates)
        assertFalse(untaggedSpace.hasGpsCoordinates)
        assertEquals("37.79460, -122.39990", VenueLocationHelper.formatCoordinates(37.7946, -122.3999))

        val initialForm = EventSpaceFormState(name = "Loft", address = "240 Mercer St")
        val baseline = initialForm.copy(initialSnapshot = initialForm.toSnapshot())
        assertFalse(baseline.hasUnsavedChanges)

        val withGps = baseline.copy(latitude = 37.78, longitude = -122.40)
        assertTrue(withGps.hasUnsavedChanges)

        val clearedGps = withGps.copy(latitude = null, longitude = null)
        assertFalse(clearedGps.hasUnsavedChanges)
    }

    @Test
    fun teamMemberWithPartialOptionalEventSpacePermissions_enforcesGranularOptionalAccess() {
        val serviceOnlyEditorPerms = RolePermissionEngine.enforceDependencies(
            setOf(
                RolePermissionEngine.ES_EDIT,
                RolePermissionEngine.ES_MANAGE_SERVICES
            )
        )
        val role = TeamRoleEntity(
            id = 5L,
            name = "Services Coordinator",
            permissionsJson = RolePermissionEngine.serializePermissions(serviceOnlyEditorPerms),
            configMode = RoleConfigMode.ADVANCED,
            isActive = true
        )
        val member = TeamMemberEntity(
            id = 20L,
            fullName = "Jordan Lee",
            email = "jordan.lee@venuebay.com",
            roleId = 5L,
            assignedRoleIdsJson = RolePermissionEngine.serializeRoleIds(setOf(5L)),
            scopeType = SpaceAccessScopeType.ALL_SPACES,
            status = TeamMemberStatus.ACTIVE
        )

        val effectivePerms = RolePermissionEngine.effectivePermissionsForMember(
            member = member,
            rolesById = mapOf(5L to role)
        )
        val session = AuthSessionUiState(
            isInitialized = true,
            session = AuthSessionEntity(
                isSignedIn = true,
                accountType = AuthAccountType.TEAM_MEMBER,
                email = member.email,
                displayName = member.fullName,
                teamMemberId = member.id
            ),
            activeTeamMember = member,
            activeTeamRoleNames = role.name,
            effectivePermissions = effectivePerms,
            accessibleSpaceIds = null
        )

        // Core view/edit + Services granted
        assertTrue(session.hasPermission(RolePermissionEngine.ES_VIEW))
        assertTrue(session.hasPermission(RolePermissionEngine.ES_EDIT))
        assertTrue(session.hasPermission(RolePermissionEngine.ES_MANAGE_SERVICES))

        // Unpermitted optional sections remain strictly denied
        assertFalse(session.hasPermission(RolePermissionEngine.ES_MANAGE_QUESTIONS))
        assertFalse(session.hasPermission(RolePermissionEngine.ES_MANAGE_ADD_SPACES))
        assertFalse(session.hasPermission(RolePermissionEngine.ES_MANAGE_FACILITIES))
    }

    @Test
    fun evaluateTeamMemberSessionRevocation_triggersOnlyForDisabledOrRemovedTeamMember() {
        val activeMember = TeamMemberEntity(
            id = 30L,
            fullName = "Devon Brooks",
            email = "devon.brooks@venuebay.com",
            status = TeamMemberStatus.ACTIVE
        )
        val disabledMember = activeMember.copy(status = TeamMemberStatus.DISABLED)

        // Active Team Member stays signed in
        assertEquals(
            null,
            com.example.data.auth.AuthEngine.evaluateTeamMemberSessionRevocation(
                isSignedIn = true,
                accountType = AuthAccountType.TEAM_MEMBER,
                member = activeMember
            )
        )

        // Disabled Team Member is force-signed-out with clear disabled reason
        val disabledReason = com.example.data.auth.AuthEngine.evaluateTeamMemberSessionRevocation(
            isSignedIn = true,
            accountType = AuthAccountType.TEAM_MEMBER,
            member = disabledMember
        )
        assertTrue(disabledReason != null && disabledReason.contains("disabled", ignoreCase = true))

        // Deleted / missing Team Member is force-signed-out with clear removed reason
        val removedReason = com.example.data.auth.AuthEngine.evaluateTeamMemberSessionRevocation(
            isSignedIn = true,
            accountType = AuthAccountType.TEAM_MEMBER,
            member = null
        )
        assertTrue(removedReason != null && removedReason.contains("removed", ignoreCase = true))

        // Owner, Customer, and signed-out states are never revoked by Team Member check
        assertEquals(
            null,
            com.example.data.auth.AuthEngine.evaluateTeamMemberSessionRevocation(
                isSignedIn = true,
                accountType = AuthAccountType.OWNER,
                member = null
            )
        )
        assertEquals(
            null,
            com.example.data.auth.AuthEngine.evaluateTeamMemberSessionRevocation(
                isSignedIn = true,
                accountType = AuthAccountType.CUSTOMER,
                member = null
            )
        )
        assertEquals(
            null,
            com.example.data.auth.AuthEngine.evaluateTeamMemberSessionRevocation(
                isSignedIn = false,
                accountType = AuthAccountType.TEAM_MEMBER,
                member = null
            )
        )
    }

    @Test
    fun isSelfOwnedListing_blocksOwnerTeamMemberAndMatchingEmailOnly() {
        // Owner or Team Member session is blocked from bidding on own local listings
        assertTrue(
            com.example.data.auth.AuthEngine.isSelfOwnedListing(
                isSignedIn = true,
                accountType = AuthAccountType.OWNER,
                sessionEmail = "maya.lin@venuebay.com",
                ownerEmail = "maya.lin@venuebay.com"
            )
        )
        assertTrue(
            com.example.data.auth.AuthEngine.isSelfOwnedListing(
                isSignedIn = true,
                accountType = AuthAccountType.TEAM_MEMBER,
                sessionEmail = "devon.brooks@venuebay.com",
                ownerEmail = "maya.lin@venuebay.com"
            )
        )
        // Customer with same email as Owner is also blocked
        assertTrue(
            com.example.data.auth.AuthEngine.isSelfOwnedListing(
                isSignedIn = true,
                accountType = AuthAccountType.CUSTOMER,
                sessionEmail = "MAYA.LIN@VENUEBAY.COM",
                ownerEmail = "maya.lin@venuebay.com"
            )
        )
        // Regular Customer with distinct email is allowed to place bids
        assertFalse(
            com.example.data.auth.AuthEngine.isSelfOwnedListing(
                isSignedIn = true,
                accountType = AuthAccountType.CUSTOMER,
                sessionEmail = "alex.rivera@venuebay.com",
                ownerEmail = "maya.lin@venuebay.com"
            )
        )
    }
}
