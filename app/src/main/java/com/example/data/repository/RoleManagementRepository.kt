package com.example.data.repository

import com.example.data.local.RoleManagementDao
import com.example.data.model.TeamMemberEntity
import com.example.data.model.TeamRoleEntity
import kotlinx.coroutines.flow.Flow

class RoleManagementRepository(private val dao: RoleManagementDao) {

    fun observeAllRoles(): Flow<List<TeamRoleEntity>> = dao.observeAllRoles()

    fun observeAllMembers(): Flow<List<TeamMemberEntity>> = dao.observeAllMembers()

    suspend fun getRoleById(roleId: Long): TeamRoleEntity? = dao.getRoleById(roleId)

    suspend fun insertRole(role: TeamRoleEntity): Long = dao.insertRole(role)

    suspend fun updateRole(role: TeamRoleEntity) = dao.updateRole(role)

    suspend fun updateRoleAndSyncAssignedMembers(role: TeamRoleEntity) {
        dao.updateRoleAndSyncAssignedMembers(role)
    }

    suspend fun deleteRole(role: TeamRoleEntity) = dao.deleteRole(role)

    suspend fun insertMember(member: TeamMemberEntity): Long = dao.insertMember(member)

    suspend fun updateMember(member: TeamMemberEntity) = dao.updateMember(member)

    suspend fun deleteMember(member: TeamMemberEntity) = dao.deleteMember(member)
}
