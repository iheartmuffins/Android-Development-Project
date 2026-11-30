package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.model.TeamActivityLogEntity
import com.example.data.model.TeamMemberEntity
import com.example.data.model.TeamRoleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RoleManagementDao {

    @Query("SELECT * FROM team_roles ORDER BY updatedAt DESC")
    fun observeAllRoles(): Flow<List<TeamRoleEntity>>

    @Query("SELECT * FROM team_members ORDER BY updatedAt DESC")
    fun observeAllMembers(): Flow<List<TeamMemberEntity>>

    @Query("SELECT * FROM team_activity_logs ORDER BY timestamp DESC")
    fun observeAllActivityLogs(): Flow<List<TeamActivityLogEntity>>

    @Query("SELECT * FROM team_roles WHERE id = :roleId LIMIT 1")
    suspend fun getRoleById(roleId: Long): TeamRoleEntity?

    @Query("SELECT * FROM team_members ORDER BY updatedAt DESC")
    suspend fun getAllMembersOnce(): List<TeamMemberEntity>

    @Query("SELECT COUNT(*) FROM team_roles")
    suspend fun countRoles(): Int

    @Query("SELECT COUNT(*) FROM team_members")
    suspend fun countMembers(): Int

    @Query("SELECT COUNT(*) FROM team_activity_logs")
    suspend fun countActivityLogs(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRole(role: TeamRoleEntity): Long

    @Update
    suspend fun updateRole(role: TeamRoleEntity)

    @Delete
    suspend fun deleteRole(role: TeamRoleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: TeamMemberEntity): Long

    @Update
    suspend fun updateMember(member: TeamMemberEntity)

    @Delete
    suspend fun deleteMember(member: TeamMemberEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivityLog(log: TeamActivityLogEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivityLogs(logs: List<TeamActivityLogEntity>)

    @Query(
        "UPDATE team_members SET roleNameSnapshot = :roleName, permissionsSnapshotJson = :permissionsJson, updatedAt = :updatedAt " +
            "WHERE roleId = :roleId"
    )
    suspend fun syncMemberSnapshotsForRole(
        roleId: Long,
        roleName: String,
        permissionsJson: String,
        updatedAt: Long
    )

    @Transaction
    suspend fun updateRoleAndSyncAssignedMembers(role: TeamRoleEntity) {
        updateRole(role)
        syncMemberSnapshotsForRole(
            roleId = role.id,
            roleName = role.name,
            permissionsJson = role.permissionsJson,
            updatedAt = role.updatedAt
        )
    }
}
