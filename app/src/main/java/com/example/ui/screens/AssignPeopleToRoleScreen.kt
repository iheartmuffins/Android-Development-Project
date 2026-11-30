package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.TeamMemberEntity
import com.example.data.model.TeamMemberStatus
import com.example.data.model.TeamRoleEntity
import com.example.data.roles.RolePermissionEngine
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.StatusBadgePill
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer

/**
 * Full-page picker opened from Owner / Seller View -> Role Details -> People tab (+ Person FAB).
 * Displays all existing team members so the owner can select one, several, or all eligible people
 * to assign to this role and immediately grant its permissions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssignPeopleToRoleScreen(
    role: TeamRoleEntity,
    allMembers: List<TeamMemberEntity>,
    onNavigateBack: () -> Unit,
    onConfirmAssign: (Set<Long>) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedMemberIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val alreadyAssignedIds = remember(allMembers, role.id) {
        allMembers
            .filter { role.id in RolePermissionEngine.memberAssignedRoleIds(it) }
            .map { it.id }
            .toSet()
    }

    val eligibleMemberIds = remember(allMembers, alreadyAssignedIds) {
        allMembers.filter { it.id !in alreadyAssignedIds }.map { it.id }.toSet()
    }

    val filteredMembers = remember(allMembers, searchQuery) {
        allMembers
            .filter { RolePermissionEngine.matchesPersonNameOnly(it, searchQuery) }
            .sortedWith(
                compareBy<TeamMemberEntity> { it.id in alreadyAssignedIds }
                    .thenBy { it.fullName.lowercase() }
            )
    }

    val allEligibleSelected = eligibleMemberIds.isNotEmpty() && selectedMemberIds.containsAll(eligibleMemberIds)

    BackHandler { onNavigateBack() }

    Scaffold(
        modifier = modifier.testTag("assign_people_to_role_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Assign People",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "OWNER / SELLER MODE • ${role.name}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("assign_people_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_assign_people_title),
                        body = stringResource(R.string.help_assign_people_body),
                        testTag = "assign_people_help_btn"
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 8.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                // 1/2-width buttons -> text words only (Tier 2 uniformity rule)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("assign_people_cancel_btn")
                    ) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    Button(
                        onClick = { onConfirmAssign(selectedMemberIds) },
                        enabled = selectedMemberIds.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("assign_people_confirm_btn")
                    ) {
                        Text(
                            text = if (selectedMemberIds.isEmpty()) {
                                "Assign"
                            } else {
                                "Assign (${selectedMemberIds.size})"
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Sticky Search + Select All Controls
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
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search people by name…") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Default.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.testTag("assign_people_clear_search")
                                ) {
                                    Icon(imageVector = Icons.Default.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("assign_people_search_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${eligibleMemberIds.size} available to assign",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (eligibleMemberIds.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    selectedMemberIds = if (allEligibleSelected) {
                                        emptySet()
                                    } else {
                                        eligibleMemberIds
                                    }
                                },
                                modifier = Modifier.testTag("assign_people_select_all_btn")
                            ) {
                                Text(
                                    text = if (allEligibleSelected) "Reset" else "Select All",
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            if (filteredMembers.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (allMembers.isEmpty()) {
                            "No Team Members Yet"
                        } else {
                            "No Matching People"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (allMembers.isEmpty()) {
                            "Create team accounts in Role Management -> People first."
                        } else {
                            "Try a different name search."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(items = filteredMembers, key = { it.id }) { member ->
                        val isAlreadyAssigned = member.id in alreadyAssignedIds
                        val isSelected = isAlreadyAssigned || member.id in selectedMemberIds
                        val isAccountActive = member.status == TeamMemberStatus.ACTIVE

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (!isAlreadyAssigned && isSelected) 1.5.dp else 1.dp,
                                color = if (!isAlreadyAssigned && isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (isAlreadyAssigned) 0.65f else 1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = !isAlreadyAssigned) {
                                    selectedMemberIds = if (member.id in selectedMemberIds) {
                                        selectedMemberIds - member.id
                                    } else {
                                        selectedMemberIds + member.id
                                    }
                                }
                                .testTag("assign_people_member_row_${member.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = if (isAlreadyAssigned) {
                                        null
                                    } else {
                                        { checked ->
                                            selectedMemberIds = if (checked) {
                                                selectedMemberIds + member.id
                                            } else {
                                                selectedMemberIds - member.id
                                            }
                                        }
                                    },
                                    enabled = !isAlreadyAssigned,
                                    modifier = Modifier.testTag("assign_people_checkbox_${member.id}")
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = member.fullName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (member.email.isNotBlank()) {
                                        Text(
                                            text = member.email,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (member.roleNameSnapshot.isNotBlank()) {
                                        Text(
                                            text = "Current roles: ${member.roleNameSnapshot}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                if (isAlreadyAssigned) {
                                    StatusBadgePill(
                                        label = "Assigned",
                                        containerColor = StatusActiveContainer,
                                        contentColor = StatusActive
                                    )
                                } else if (!isAccountActive) {
                                    StatusBadgePill(
                                        label = "Disabled",
                                        containerColor = StatusDisabledContainer,
                                        contentColor = StatusDisabled
                                    )
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }
}
