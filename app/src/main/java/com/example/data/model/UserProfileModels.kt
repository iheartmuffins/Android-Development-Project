package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

object ProfileRole {
    const val OWNER = "OWNER"
    const val CUSTOMER = "CUSTOMER"
}

object HostTypeOptions {
    const val INDIVIDUAL = "Individual Owner"
    const val BUSINESS = "Registered Business / Venue Group"

    val all: List<String> = listOf(INDIVIDUAL, BUSINESS)
}

/**
 * Persistent profile record for the Venue Owner (id = 1L) and Customer (id = 2L).
 *
 * Public fields (displayName, hostType, bio, city, photoUri, memberSinceLabel) may be displayed
 * on public host cards and the read-only Owner Public Profile screen.
 * Private fields (privateEmail, privatePhone) are kept strictly private until mutual
 * Contact Information Sharing is enabled on a specific bid or booking.
 */
@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey
    val id: Long,
    val profileRole: String,
    val displayName: String,
    val hostType: String = "",
    val bio: String = "",
    val city: String = "",
    val photoUri: String? = null,
    val memberSinceLabel: String = "2025",
    val privateEmail: String = "",
    val privatePhone: String = "",
    val isVenueManagementEnabled: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val OWNER_PROFILE_ID: Long = 1L
        const val CUSTOMER_PROFILE_ID: Long = 2L
    }
}
