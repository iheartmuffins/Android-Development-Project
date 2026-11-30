package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

object ProfileRole {
    const val OWNER = "OWNER"
    const val CUSTOMER = "CUSTOMER"
}

object AuthAccountType {
    const val CUSTOMER = "CUSTOMER"
    const val OWNER = "OWNER"
    const val TEAM_MEMBER = "TEAM_MEMBER"
}

/**
 * Persistent profile record for the Venue Owner (id = 1L) and Customer (id = 2L).
 *
 * Public fields (displayName, bio, city, photoUri, memberSinceLabel) may be displayed
 * on public host cards and the read-only Owner Public Profile screen.
 * Private fields (privateEmail, privatePhone) are kept strictly private until mutual
 * Contact Information Sharing is enabled on a specific bid or booking.
 * ownerCode stores the unique Owner ID (e.g., "VB-1042") used by team members to log in.
 */
@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey
    val id: Long,
    val profileRole: String,
    val displayName: String,
    val bio: String = "",
    val city: String = "",
    val photoUri: String? = null,
    val memberSinceLabel: String = "2025",
    val privateEmail: String = "",
    val privatePhone: String = "",
    val ownerCode: String = "",
    val passwordHash: String = "",
    val isVenueManagementEnabled: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val OWNER_PROFILE_ID: Long = 1L
        const val CUSTOMER_PROFILE_ID: Long = 2L
        const val DEMO_OWNER_CODE: String = "VB-1042"
    }
}

/**
 * Singleton local session record (id = 1L) tracking the currently signed-in account
 * across Customer, Owner, and Team Member login modes.
 */
@Entity(tableName = "auth_session")
data class AuthSessionEntity(
    @PrimaryKey
    val id: Long = SINGLETON_ID,
    val isSignedIn: Boolean = false,
    val accountType: String = AuthAccountType.CUSTOMER,
    val email: String = "",
    val displayName: String = "",
    val teamMemberId: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val SINGLETON_ID: Long = 1L
    }
}
