package com.example.data.repository

import com.example.data.local.UserProfileDao
import com.example.data.model.AuthSessionEntity
import com.example.data.model.UserProfileEntity
import kotlinx.coroutines.flow.Flow

class UserProfileRepository(
    private val userProfileDao: UserProfileDao
) {
    fun observeOwnerProfile(): Flow<UserProfileEntity?> =
        userProfileDao.observeProfile(UserProfileEntity.OWNER_PROFILE_ID)

    fun observeCustomerProfile(): Flow<UserProfileEntity?> =
        userProfileDao.observeProfile(UserProfileEntity.CUSTOMER_PROFILE_ID)

    fun observeAuthSession(): Flow<AuthSessionEntity?> =
        userProfileDao.observeAuthSession()

    suspend fun getOwnerProfileOnce(): UserProfileEntity? =
        userProfileDao.getProfileOnce(UserProfileEntity.OWNER_PROFILE_ID)

    suspend fun getCustomerProfileOnce(): UserProfileEntity? =
        userProfileDao.getProfileOnce(UserProfileEntity.CUSTOMER_PROFILE_ID)

    suspend fun getAllProfilesOnce(): List<UserProfileEntity> =
        userProfileDao.getAllProfilesOnce()

    suspend fun getAuthSessionOnce(): AuthSessionEntity? =
        userProfileDao.getAuthSessionOnce()

    suspend fun saveProfile(profile: UserProfileEntity) {
        userProfileDao.upsertProfile(
            profile.copy(updatedAt = System.currentTimeMillis())
        )
    }

    suspend fun setVenueManagementEnabled(enabled: Boolean) {
        userProfileDao.updateVenueManagementEnabled(
            id = UserProfileEntity.CUSTOMER_PROFILE_ID,
            enabled = enabled,
            updatedAt = System.currentTimeMillis()
        )
    }

    suspend fun saveAuthSession(session: AuthSessionEntity) {
        userProfileDao.upsertAuthSession(
            session.copy(id = AuthSessionEntity.SINGLETON_ID, updatedAt = System.currentTimeMillis())
        )
    }

    suspend fun clearAuthSession() {
        userProfileDao.clearAuthSession()
    }
}
