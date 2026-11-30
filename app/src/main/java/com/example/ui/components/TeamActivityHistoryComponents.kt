package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.TeamActivityCategory
import com.example.data.model.TeamActivityLogEntity
import com.example.data.model.TeamActivityScope
import com.example.data.roles.RoleActivityFilterEngine
import com.example.data.roles.TeamActivityFilterState
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusUpcoming
import com.example.ui.theme.StatusUpcomingContainer

/**
 * Activity History timeline panel with hidden-filter UX:
 * - Role History (showActorSearch = true): sticky top row with actor-name-only Search Bar + Filter icon button
 *   opening FilterHistoryScreen.
 * - Person History (showActorSearch = false): NO search bar; sticky full-width Filter History button on top
 *   opening FilterHistoryScreen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeamActivityHistoryPanel(
    logs: List<TeamActivityLogEntity>,
    filterState: TeamActivityFilterState,
    showActorSearch: Boolean,
    showScopeBadge: Boolean,
    onActorSearchChange: (String) -> Unit,
    onOpenFilterScreen: () -> Unit,
    onUpdateFilterState: (TeamActivityFilterState) -> Unit,
    emptySubtitle: String,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    val filteredLogs = remember(logs, filterState) {
        RoleActivityFilterEngine.filterLogs(logs = logs, filter = filterState)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Sticky Top Control Bar (anchored above scrolling list)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showActorSearch) {
                    // Role History: Actor-name-only Search Bar + right-end icon-only Filter button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = filterState.actorSearchQuery,
                            onValueChange = onActorSearchChange,
                            placeholder = { Text("Search by person…") },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null
                                )
                            },
                            trailingIcon = {
                                if (filterState.actorSearchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { onActorSearchChange("") },
                                        modifier = Modifier.testTag("${testTagPrefix}_clear_search")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear search"
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("${testTagPrefix}_actor_search_input")
                        )

                        // Compact icon button -> icon only (Tier 1 uniformity rule) with badge if filters active
                        BadgedBox(
                            badge = {
                                if (filterState.activeFilterCount > 0) {
                                    Badge(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Text("${filterState.activeFilterCount}")
                                    }
                                }
                            }
                        ) {
                            FilledTonalIconButton(
                                onClick = onOpenFilterScreen,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("${testTagPrefix}_open_filter_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FilterList,
                                    contentDescription = "Filter history"
                                )
                            }
                        }
                    }
                } else {
                    // Person History: NO search bar; full-width sticky Filter History button (Tier 3: icon + words)
                    OutlinedButton(
                        onClick = onOpenFilterScreen,
                        border = BorderStroke(
                            width = if (filterState.activeFilterCount > 0) 1.5.dp else 1.dp,
                            color = if (filterState.activeFilterCount > 0) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outline
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("${testTagPrefix}_open_filter_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FilterList,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (filterState.activeFilterCount > 0) {
                                "Filter History (${filterState.activeFilterCount})"
                            } else {
                                "Filter History"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Removable Active Filter Chips Strip
                if (filterState.hasActiveFilters) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        filterState.fromDateIso?.let { fromIso ->
                            InputChip(
                                selected = true,
                                onClick = { onUpdateFilterState(filterState.copy(fromDateIso = null)) },
                                label = { Text("From: ${RoleActivityFilterEngine.formatIsoDateShort(fromIso)}") },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove From date",
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                modifier = Modifier.testTag("${testTagPrefix}_active_from_chip")
                            )
                        }
                        filterState.toDateIso?.let { toIso ->
                            InputChip(
                                selected = true,
                                onClick = { onUpdateFilterState(filterState.copy(toDateIso = null)) },
                                label = { Text("To: ${RoleActivityFilterEngine.formatIsoDateShort(toIso)}") },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove To date",
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                modifier = Modifier.testTag("${testTagPrefix}_active_to_chip")
                            )
                        }
                        filterState.selectedPermissionKeys.sorted().forEach { permKey ->
                            InputChip(
                                selected = true,
                                onClick = {
                                    onUpdateFilterState(
                                        filterState.copy(
                                            selectedPermissionKeys = filterState.selectedPermissionKeys - permKey
                                        )
                                    )
                                },
                                label = { Text(RoleActivityFilterEngine.permissionLabelForKey(permKey)) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove permission filter",
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                modifier = Modifier.testTag("${testTagPrefix}_active_perm_${permKey.lowercase()}")
                            )
                        }
                        TextButton(
                            onClick = {
                                onUpdateFilterState(
                                    TeamActivityFilterState(actorSearchQuery = filterState.actorSearchQuery)
                                )
                            },
                            modifier = Modifier.testTag("${testTagPrefix}_clear_active_filters")
                        ) {
                            Text("Clear", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .weight(1f)
                .testTag("${testTagPrefix}_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "history_count_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (filterState.hasAnyFilterOrSearch) {
                            "Showing ${filteredLogs.size} of ${logs.size} events"
                        } else {
                            "${logs.size} recorded ${if (logs.size == 1) "event" else "events"}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (filteredLogs.isEmpty()) {
                item(key = "history_empty") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Text(
                                text = if (logs.isEmpty()) {
                                    "No Activity Yet"
                                } else {
                                    "No Matching Activity"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (logs.isEmpty()) {
                                    emptySubtitle
                                } else {
                                    "Try adjusting or clearing your filters."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (filterState.hasAnyFilterOrSearch) {
                                Spacer(modifier = Modifier.height(4.dp))
                                OutlinedButton(
                                    onClick = { onUpdateFilterState(TeamActivityFilterState()) },
                                    modifier = Modifier.testTag("${testTagPrefix}_empty_clear_filters_btn")
                                ) {
                                    Text("Clear Filters")
                                }
                            }
                        }
                    }
                }
            } else {
                items(items = filteredLogs, key = { it.id }) { log ->
                    TeamActivityLogCard(
                        log = log,
                        showScopeBadge = showScopeBadge,
                        modifier = Modifier.testTag("${testTagPrefix}_log_${log.id}")
                    )
                }
            }

            item(key = "history_bottom_spacer") {
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamActivityLogCard(
    log: TeamActivityLogEntity,
    showScopeBadge: Boolean,
    modifier: Modifier = Modifier
) {
    val timestampLabel = remember(log.timestamp) {
        RoleActivityFilterEngine.formatTimestamp(log.timestamp)
    }
    val categoryLabel = remember(log.category) {
        RoleActivityFilterEngine.categoryLabel(log.category)
    }
    val permissionText = remember(log.permissionKey, log.permissionLabel) {
        log.permissionLabel.ifBlank { RoleActivityFilterEngine.permissionLabelForKey(log.permissionKey) }
    }
    val isRoleAdmin = log.activityScope == TeamActivityScope.ROLE_ADMIN

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = log.actionTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = timestampLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (showScopeBadge) {
                    StatusBadgePill(
                        label = if (isRoleAdmin) "Role Change" else "Member Action",
                        containerColor = if (isRoleAdmin) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            StatusActiveContainer
                        },
                        contentColor = if (isRoleAdmin) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            StatusActive
                        }
                    )
                }
                StatusBadgePill(
                    label = categoryLabel,
                    containerColor = if (log.category == TeamActivityCategory.ROLE_MANAGEMENT) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        StatusUpcomingContainer
                    },
                    contentColor = if (log.category == TeamActivityCategory.ROLE_MANAGEMENT) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        StatusUpcoming
                    }
                )
                if (permissionText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = permissionText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Text(
                text = log.actionDetails,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = log.actorName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (log.targetName.isNotBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = log.targetName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
