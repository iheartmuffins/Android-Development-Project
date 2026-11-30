package com.example.data.roles

import com.example.data.model.TeamActivityCategory
import com.example.data.model.TeamActivityLogEntity
import com.example.data.model.TeamActivityScope
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class TeamActivityFilterState(
    val fromDateIso: String? = null,
    val toDateIso: String? = null,
    val selectedPermissionKeys: Set<String> = emptySet(),
    val actorSearchQuery: String = ""
) {
    /**
     * Count of criteria configured inside the dedicated Filter History screen
     * (From date, To date, and specific permission checkboxes).
     */
    val activeFilterCount: Int
        get() = (if (!fromDateIso.isNullOrBlank()) 1 else 0) +
            (if (!toDateIso.isNullOrBlank()) 1 else 0) +
            selectedPermissionKeys.size

    val hasActiveFilters: Boolean
        get() = activeFilterCount > 0

    val hasAnyFilterOrSearch: Boolean
        get() = hasActiveFilters || actorSearchQuery.isNotBlank()
}

data class ScopedPermissionFilterOption(
    val key: String,
    val label: String,
    val isHistoricalOnly: Boolean = false
)

data class ScopedPermissionFilterSection(
    val id: String,
    val title: String,
    val options: List<ScopedPermissionFilterOption>
) {
    val allKeys: Set<String>
        get() = options.map { it.key }.toSet()
}

/**
 * Pure JVM scoping, filtering, and formatting engine for Person History and Role History timelines.
 * Supports:
 * - Role/Person-scoped collapsible permission sections (Option B: currently enabled permissions
 *   plus any permission keys present in existing logs, hiding sections with zero applicable options)
 * - From / To inclusive date range
 * - Strict actor-name search for Role History
 */
object RoleActivityFilterEngine {

    val allSections: List<PermissionSectionSpec>
        get() = RolePermissionEngine.sections

    private val timestampFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d, yyyy • HH:mm", Locale.US)

    private val dateDisplayFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

    private val permissionLabelLookup: Map<String, String> = RolePermissionEngine.sections
        .flatMap { it.options }
        .associate { it.key to it.label }

    fun categoryLabel(category: String): String = when (category) {
        TeamActivityCategory.EVENT_SPACES -> "Event Spaces"
        TeamActivityCategory.DATE_MANAGEMENT -> "Schedules"
        TeamActivityCategory.BID_MANAGEMENT -> "Bids"
        TeamActivityCategory.CONFIRMED_BOOKINGS -> "Bookings"
        TeamActivityCategory.ROLE_MANAGEMENT -> "Roles & People"
        else -> category
    }

    fun scopeLabel(scope: String): String = when (scope) {
        TeamActivityScope.ROLE_ADMIN -> "Role Changes"
        TeamActivityScope.MEMBER_ACTION -> "Member Actions"
        else -> scope
    }

    fun permissionLabelForKey(permissionKey: String?): String {
        if (permissionKey.isNullOrBlank()) return ""
        return permissionLabelLookup[permissionKey] ?: permissionKey
    }

    fun toDateIso(timestamp: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochMilli(timestamp).atZone(zoneId).toLocalDate().toString()
    }

    fun formatTimestamp(timestamp: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        return Instant.ofEpochMilli(timestamp).atZone(zoneId).format(timestampFormatter)
    }

    fun formatIsoDateShort(dateIso: String): String {
        return try {
            java.time.LocalDate.parse(dateIso).format(dateDisplayFormatter)
        } catch (_: Exception) {
            dateIso
        }
    }

    /**
     * Option B: returns ONLY the operational sections that have at least one permission
     * either currently enabled for the Role/Person OR recorded in their historical activity logs.
     * Inside each returned section, only those applicable permissions are listed in canonical order.
     */
    fun scopedSectionsFor(
        enabledPermissionKeys: Set<String>,
        logs: List<TeamActivityLogEntity>
    ): List<ScopedPermissionFilterSection> {
        val loggedKeys = logs.mapNotNull { it.permissionKey?.takeIf(String::isNotBlank) }.toSet()
        val combinedKeys = enabledPermissionKeys + loggedKeys

        return allSections.mapNotNull { section ->
            val matchingOptions = section.options
                .filter { it.key in combinedKeys }
                .map { option ->
                    ScopedPermissionFilterOption(
                        key = option.key,
                        label = option.label,
                        isHistoricalOnly = option.key !in enabledPermissionKeys
                    )
                }
            if (matchingOptions.isEmpty()) {
                null
            } else {
                ScopedPermissionFilterSection(
                    id = section.id,
                    title = section.title,
                    options = matchingOptions
                )
            }
        }
    }

    fun toggleSectionPermissions(
        currentSelectedKeys: Set<String>,
        sectionId: String,
        selectAll: Boolean
    ): Set<String> {
        val section = allSections.firstOrNull { it.id == sectionId } ?: return currentSelectedKeys
        return if (selectAll) {
            currentSelectedKeys + section.allKeys
        } else {
            currentSelectedKeys - section.allKeys
        }
    }

    fun toggleScopedSectionPermissions(
        currentSelectedKeys: Set<String>,
        section: ScopedPermissionFilterSection,
        selectAll: Boolean
    ): Set<String> {
        return if (selectAll) {
            currentSelectedKeys + section.allKeys
        } else {
            currentSelectedKeys - section.allKeys
        }
    }

    /**
     * Person History: returns every logged action performed by this team member.
     */
    fun logsForMember(
        allLogs: List<TeamActivityLogEntity>,
        memberId: Long
    ): List<TeamActivityLogEntity> {
        return allLogs
            .filter { it.actorMemberId == memberId }
            .sortedByDescending { it.timestamp }
    }

    /**
     * Role History: returns both role-definition/assignment events for this role
     * AND operational actions performed by team members assigned to this role.
     */
    fun logsForRole(
        allLogs: List<TeamActivityLogEntity>,
        roleId: Long,
        assignedMemberIds: Set<Long>
    ): List<TeamActivityLogEntity> {
        return allLogs
            .filter { log ->
                log.roleId == roleId ||
                    (log.actorMemberId != null && log.actorMemberId in assignedMemberIds)
            }
            .sortedByDescending { it.timestamp }
    }

    /**
     * Applies inclusive Date Range (From / To), specific permission keys, and strict actor-name search.
     */
    fun filterLogs(
        logs: List<TeamActivityLogEntity>,
        filter: TeamActivityFilterState,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): List<TeamActivityLogEntity> {
        val fromIso = filter.fromDateIso?.trim()?.takeIf { it.isNotEmpty() }
        val toIso = filter.toDateIso?.trim()?.takeIf { it.isNotEmpty() }
        val actorQuery = filter.actorSearchQuery.trim()

        return logs.filter { log ->
            val logDateIso = toDateIso(log.timestamp, zoneId)
            val matchesFrom = fromIso == null || logDateIso >= fromIso
            val matchesTo = toIso == null || logDateIso <= toIso
            val matchesPermission = filter.selectedPermissionKeys.isEmpty() ||
                (log.permissionKey != null && log.permissionKey in filter.selectedPermissionKeys)
            val matchesActor = actorQuery.isEmpty() ||
                log.actorName.contains(actorQuery, ignoreCase = true)

            matchesFrom && matchesTo && matchesPermission && matchesActor
        }.sortedByDescending { it.timestamp }
    }
}
