package com.example

import com.example.data.auth.AuthAttemptResult
import com.example.data.auth.AuthEngine
import com.example.data.model.AuthAccountType
import com.example.data.model.ProfileRole
import com.example.data.model.TeamMemberEntity
import com.example.data.model.TeamMemberStatus
import com.example.data.model.UserProfileEntity
import com.example.data.roles.RolePermissionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthEngineTest {

    @Test
    fun `password hashing uses unique salts and verifies both PBKDF2 and legacy SHA-256 hashes`() {
        val hashA = AuthEngine.hashPasswordSecure("VenueBay#101")
        val hashB = AuthEngine.hashPasswordSecure("VenueBay#101")

        assertTrue(hashA.startsWith("pbkdf2$"))
        assertNotEquals(hashA, hashB)
        assertTrue(AuthEngine.verifyPassword("VenueBay#101", hashA))
        assertTrue(AuthEngine.verifyPassword("VenueBay#101", hashB))
        assertFalse(AuthEngine.verifyPassword("WrongPass#999", hashA))
        assertFalse(AuthEngine.verifyPassword("VenueBay#101", ""))

        // Legacy SHA-256 compatibility check
        val legacyHash = RolePermissionEngine.hashPassword("LegacyPass#77")
        assertTrue(AuthEngine.verifyPassword("LegacyPass#77", legacyHash))
        assertFalse(AuthEngine.verifyPassword("OtherPass#77", legacyHash))
    }

    @Test
    fun `generateOwnerCode produces readable VB-XXXX codes`() {
        val code = AuthEngine.generateOwnerCode()
        assertTrue(code.matches(Regex("^VB-\\d{4}$")))
        assertEquals("VB-1042", AuthEngine.normalizeOwnerCode("  vb-1042 "))
    }

    @Test
    fun `sign up makes City optional for Customer, required for Owner, and blocks Team Member`() {
        val blockedTeamMember = AuthEngine.validateSignUp(
            accountType = AuthAccountType.TEAM_MEMBER,
            fullName = "Jordan Lee",
            email = "jordan@venuebay.com",
            phone = "+1 415 555 0101",
            city = "San Francisco, CA",
            password = "Password#1",
            confirmPassword = "Password#1"
        )
        assertNotNull(blockedTeamMember)

        // Customer can sign up with blank City (optional)
        val validCustomerNoCity = AuthEngine.validateSignUp(
            accountType = AuthAccountType.CUSTOMER,
            fullName = "Alex Rivera",
            email = "alex@example.com",
            phone = "+1 415 555 0198",
            city = "",
            password = "Password#1",
            confirmPassword = "Password#1"
        )
        assertNull(validCustomerNoCity)

        // Owner requires City / Location
        val ownerMissingCity = AuthEngine.validateSignUp(
            accountType = AuthAccountType.OWNER,
            fullName = "Maya Lin",
            email = "maya@venuebay.com",
            phone = "+1 415 555 0142",
            city = "",
            password = "Password#1",
            confirmPassword = "Password#1"
        )
        assertNotNull(ownerMissingCity)

        val validOwnerWithCity = AuthEngine.validateSignUp(
            accountType = AuthAccountType.OWNER,
            fullName = "Maya Lin",
            email = "maya@venuebay.com",
            phone = "+1 415 555 0142",
            city = "San Francisco, CA",
            password = "Password#1",
            confirmPassword = "Password#1"
        )
        assertNull(validOwnerWithCity)

        val mismatchedPasswords = AuthEngine.validateSignUp(
            accountType = AuthAccountType.OWNER,
            fullName = "Maya Lin",
            email = "maya@venuebay.com",
            phone = "+1 415 555 0142",
            city = "San Francisco, CA",
            password = "Password#1",
            confirmPassword = "Password#2"
        )
        assertNotNull(mismatchedPasswords)
    }

    @Test
    fun `login authenticates Customer, Owner, and Team Member with Owner ID while blocking wrong Owner ID or disabled account`() {
        val ownerProfile = UserProfileEntity(
            id = UserProfileEntity.OWNER_PROFILE_ID,
            profileRole = ProfileRole.OWNER,
            displayName = "Maya Lin",
            privateEmail = "maya.lin@venuebay.com",
            privatePhone = "+1 415 555 0142",
            ownerCode = "VB-1042",
            passwordHash = AuthEngine.hashPasswordSecure("VenueBay#101")
        )
        val customerProfile = UserProfileEntity(
            id = UserProfileEntity.CUSTOMER_PROFILE_ID,
            profileRole = ProfileRole.CUSTOMER,
            displayName = "Alex Rivera",
            privateEmail = "alex.rivera@example.com",
            privatePhone = "+1 415 555 0198",
            passwordHash = AuthEngine.hashPasswordSecure("VenueBay#101")
        )

        val ownerResult = AuthEngine.authenticateProfile(
            profiles = listOf(ownerProfile, customerProfile),
            accountType = AuthAccountType.OWNER,
            email = "MAYA.LIN@VENUEBAY.COM",
            password = "VenueBay#101"
        )
        assertTrue(ownerResult is AuthAttemptResult.Success)
        assertEquals("Maya Lin", (ownerResult as AuthAttemptResult.Success).displayName)

        // Wrong role tab must fail authentication
        val wrongTabResult = AuthEngine.authenticateProfile(
            profiles = listOf(ownerProfile, customerProfile),
            accountType = AuthAccountType.CUSTOMER,
            email = "maya.lin@venuebay.com",
            password = "VenueBay#101"
        )
        assertTrue(wrongTabResult is AuthAttemptResult.Error)

        val activeMember = TeamMemberEntity(
            id = 10L,
            fullName = "Devon Brooks",
            email = "devon.brooks@venuebay.com",
            ownerCode = "VB-1042",
            passwordHash = AuthEngine.hashPasswordSecure("VenueBay#202"),
            status = TeamMemberStatus.ACTIVE
        )
        val disabledMember = TeamMemberEntity(
            id = 11L,
            fullName = "Sam Patel",
            email = "sam.patel@venuebay.com",
            ownerCode = "VB-1042",
            passwordHash = AuthEngine.hashPasswordSecure("VenueBay#303"),
            status = TeamMemberStatus.DISABLED
        )

        // Valid Owner ID (case-insensitive) + Email + Password succeeds
        val activeResult = AuthEngine.authenticateTeamMember(
            members = listOf(activeMember, disabledMember),
            ownerCode = "vb-1042",
            email = "devon.brooks@venuebay.com",
            password = "VenueBay#202"
        )
        assertTrue(activeResult is AuthAttemptResult.Success)
        assertEquals(10L, (activeResult as AuthAttemptResult.Success).teamMemberId)

        // Missing or wrong Owner ID must fail
        val wrongOwnerIdResult = AuthEngine.authenticateTeamMember(
            members = listOf(activeMember, disabledMember),
            ownerCode = "VB-9999",
            email = "devon.brooks@venuebay.com",
            password = "VenueBay#202"
        )
        assertTrue(wrongOwnerIdResult is AuthAttemptResult.Error)

        val blankOwnerIdResult = AuthEngine.authenticateTeamMember(
            members = listOf(activeMember, disabledMember),
            ownerCode = "",
            email = "devon.brooks@venuebay.com",
            password = "VenueBay#202"
        )
        assertTrue(blankOwnerIdResult is AuthAttemptResult.Error)

        // Disabled Team Member must still be blocked even with valid Owner ID
        val disabledResult = AuthEngine.authenticateTeamMember(
            members = listOf(activeMember, disabledMember),
            ownerCode = "VB-1042",
            email = "sam.patel@venuebay.com",
            password = "VenueBay#303"
        )
        assertTrue(disabledResult is AuthAttemptResult.Error)
        assertTrue((disabledResult as AuthAttemptResult.Error).message.contains("disabled", ignoreCase = true))
    }
}
