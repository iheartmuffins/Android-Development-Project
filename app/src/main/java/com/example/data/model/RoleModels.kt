package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

object RoleConfigMode {
    const val BASIC = "BASIC"
    const val ADVANCED = "ADVANCED"
}

object TeamMemberStatus {
    const val ACTIVE = "ACTIVE"
    const val DISABLED = "DISABLED"
}

object SpaceAccessScopeType {
    const val ALL_SPACES = "ALL_SPACES"
    const val SELECTED_SPACES = "SELECTED_SPACES"
}

/**
 * Reusable named role definition storing configured permissions independently of venue access scope.
 */
@Entity(tableName = "team_roles")
data class TeamRoleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val description: String = "",
    val permissionsJson: String = "[]",
    val configMode: String = RoleConfigMode.BASIC,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Manually provisioned team member account linking a person to one or more reusable roles
 * and an independent event-space scope. Accounts can be enabled/disabled or permanently deleted.
 */
@Entity(tableName = "team_members")
data class TeamMemberEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val fullName: String,
    val contactEmailOrPhone: String = "",
    val email: String = "",
    val contactNumber: String = "",
    val ownerCode: String = "",
    val passwordHash: String = "",
    val roleId: Long? = null,
    val assignedRoleIdsJson: String = "[]",
    val disabledRoleIdsJson: String = "[]",
    val roleNameSnapshot: String = "",
    val permissionsSnapshotJson: String = "[]",
    val scopeType: String = SpaceAccessScopeType.ALL_SPACES,
    val assignedSpaceIdsJson: String = "[]",
    val status: String = TeamMemberStatus.ACTIVE,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

object TeamActivityCategory {
    const val EVENT_SPACES = "EVENT_SPACES"
    const val DATE_MANAGEMENT = "DATE_MANAGEMENT"
    const val BID_MANAGEMENT = "BID_MANAGEMENT"
    const val CONFIRMED_BOOKINGS = "CONFIRMED_BOOKINGS"
    const val ROLE_MANAGEMENT = "ROLE_MANAGEMENT"
}

object TeamActivityScope {
    const val ROLE_ADMIN = "ROLE_ADMIN"
    const val MEMBER_ACTION = "MEMBER_ACTION"
}

/**
 * Persistent audit trail entry recording both role-administration events (created, edited,
 * activated/deactivated, team assignments) and operational actions performed by team members.
 */
@Entity(tableName = "team_activity_logs")
data class TeamActivityLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val actorMemberId: Long? = null,
    val actorName: String,
    val roleId: Long? = null,
    val roleNameSnapshot: String = "",
    val activityScope: String = TeamActivityScope.MEMBER_ACTION,
    val category: String,
    val permissionKey: String? = null,
    val permissionLabel: String = "",
    val actionTitle: String,
    val actionDetails: String,
    val targetName: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
