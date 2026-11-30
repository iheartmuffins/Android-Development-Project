package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.model.AuthSessionEntity
import com.example.data.model.UserProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserProfileDao {

    @Query("SELECT * FROM user_profiles WHERE id = :id LIMIT 1")
    fun observeProfile(id: Long): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles ORDER BY id ASC")
    fun observeAllProfiles(): Flow<List<UserProfileEntity>>

    @Query("SELECT * FROM user_profiles ORDER BY id ASC")
    suspend fun getAllProfilesOnce(): List<UserProfileEntity>

    @Query("SELECT * FROM user_profiles WHERE id = :id LIMIT 1")
    suspend fun getProfileOnce(id: Long): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("UPDATE user_profiles SET isVenueManagementEnabled = :enabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateVenueManagementEnabled(id: Long, enabled: Boolean, updatedAt: Long)

    @Query("SELECT * FROM auth_session WHERE id = 1 LIMIT 1")
    fun observeAuthSession(): Flow<AuthSessionEntity?>

    @Query("SELECT * FROM auth_session WHERE id = 1 LIMIT 1")
    suspend fun getAuthSessionOnce(): AuthSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAuthSession(session: AuthSessionEntity)

    @Query("DELETE FROM auth_session")
    suspend fun clearAuthSession()
}
