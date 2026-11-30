package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.TeamActivityLogEntity
import com.example.data.roles.RoleActivityFilterEngine
import com.example.data.roles.TeamActivityFilterState
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.StatusBadgePill
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private enum class FilterHistoryDateTarget {
    FROM,
    TO
}

/**
 * Dedicated full-page Filter History screen shared by:
 * - Owner / Seller View -> Role Details -> History tab (opened via Filter icon)
 * - Owner / Seller View -> Person Details -> History tab (opened via sticky Filter History button)
 *
 * Implements Option B scoped single-row checkbox design:
 * - From / To native DatePickerDialog fields
 * - Collapsible operational dropdown sections strictly scoped to sections that have at least
 *   one permission enabled for that Role/Person OR present in their historical logs
 * - Inside each dropdown, each applicable permission renders on its own full-width Checkbox row
 * - Sticky bottom bar with Reset | Apply (live match count)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilterHistoryScreen(
    subtitle: String,
    logs: List<TeamActivityLogEntity>,
    enabledPermissionKeys: Set<String>,
    initialFilter: TeamActivityFilterState,
    onNavigateBack: () -> Unit,
    onApplyFilter: (TeamActivityFilterState) -> Unit,
    modifier: Modifier = Modifier
) {
    val scopedSections = remember(enabledPermissionKeys, logs) {
        RoleActivityFilterEngine.scopedSectionsFor(
            enabledPermissionKeys = enabledPermissionKeys,
            logs = logs
        )
    }
    val validPermissionKeys = remember(scopedSections) {
        scopedSections.flatMap { it.allKeys }.toSet()
    }

    var fromDateIso by remember(initialFilter) { mutableStateOf(initialFilter.fromDateIso) }
    var toDateIso by remember(initialFilter) { mutableStateOf(initialFilter.toDateIso) }
    var selectedPermissionKeys by remember(initialFilter, validPermissionKeys) {
        mutableStateOf(initialFilter.selectedPermissionKeys.intersect(validPermissionKeys))
    }
    var expandedSectionIds by remember(scopedSections, initialFilter) {
        mutableStateOf(
            scopedSections
                .filter { section -> section.allKeys.any { it in initialFilter.selectedPermissionKeys } }
                .map { it.id }
                .toSet()
        )
    }
    var activeDatePicker by remember { mutableStateOf<FilterHistoryDateTarget?>(null) }

    val dateRangeError = fromDateIso != null && toDateIso != null && fromDateIso!! > toDateIso!!

    val draftFilter by remember(fromDateIso, toDateIso, selectedPermissionKeys, initialFilter.actorSearchQuery) {
        derivedStateOf {
            TeamActivityFilterState(
                fromDateIso = fromDateIso,
                toDateIso = toDateIso,
                selectedPermissionKeys = selectedPermissionKeys,
                actorSearchQuery = initialFilter.actorSearchQuery
            )
        }
    }

    val liveMatchCount by remember(logs, draftFilter) {
        derivedStateOf {
            RoleActivityFilterEngine.filterLogs(logs = logs, filter = draftFilter).size
        }
    }

    BackHandler { onNavigateBack() }

    activeDatePicker?.let { target ->
        val currentIso = if (target == FilterHistoryDateTarget.FROM) fromDateIso else toDateIso
        val initialMillis = remember(currentIso) {
            try {
                if (!currentIso.isNullOrBlank()) {
                    LocalDate.parse(currentIso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
                } else {
                    null
                }
            } catch (_: Exception) {
                null
            }
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

        DatePickerDialog(
            onDismissRequest = { activeDatePicker = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val selectedMillis = datePickerState.selectedDateMillis
                        if (selectedMillis != null) {
                            val pickedIso = Instant.ofEpochMilli(selectedMillis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                                .toString()
                            if (target == FilterHistoryDateTarget.FROM) {
                                fromDateIso = pickedIso
                            } else {
                                toDateIso = pickedIso
                            }
                        }
                        activeDatePicker = null
                    },
                    modifier = Modifier.testTag("filter_history_date_picker_confirm")
                ) {
                    Text("Confirm")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { activeDatePicker = null },
                    modifier = Modifier.testTag("filter_history_date_picker_cancel")
                ) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Scaffold(
        modifier = modifier.testTag("filter_history_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Filter History",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = subtitle,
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
                        modifier = Modifier.testTag("filter_history_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_filter_history_title),
                        body = stringResource(R.string.help_filter_history_body),
                        testTag = "filter_history_help_btn"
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
                        onClick = {
                            fromDateIso = null
                            toDateIso = null
                            selectedPermissionKeys = emptySet()
                        },
                        enabled = fromDateIso != null || toDateIso != null || selectedPermissionKeys.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("filter_history_reset_btn")
                    ) {
                        Text("Reset", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    Button(
                        onClick = { onApplyFilter(draftFilter) },
                        enabled = !dateRangeError,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("filter_history_apply_btn")
                    ) {
                        Text(
                            text = "Apply ($liveMatchCount)",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // SECTION 1: Date Range (From / To)
            item(key = "date_range") {
                SectionSurfaceCard(title = "1. DATE RANGE") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilterHistoryDateField(
                            label = "From",
                            dateIso = fromDateIso,
                            onClick = { activeDatePicker = FilterHistoryDateTarget.FROM },
                            onClear = { fromDateIso = null },
                            testTag = "filter_history_from_date_btn",
                            modifier = Modifier.weight(1f)
                        )
                        FilterHistoryDateField(
                            label = "To",
                            dateIso = toDateIso,
                            onClick = { activeDatePicker = FilterHistoryDateTarget.TO },
                            onClear = { toDateIso = null },
                            testTag = "filter_history_to_date_btn",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (dateRangeError) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "\"From\" date must be on or before \"To\" date.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // SECTION 2: Scoped Collapsible Permission Checkbox Rows
            item(key = "actions_header") {
                Text(
                    text = "2. SPECIFIC PERMISSIONS & ACTIONS",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }

            if (scopedSections.isEmpty()) {
                item(key = "no_scoped_sections") {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No permissions or recorded actions are available to filter yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            } else {
                scopedSections.forEach { section ->
                    item(key = "section_${section.id}") {
                        val isExpanded = section.id in expandedSectionIds
                        val selectedInSection = section.allKeys.count { it in selectedPermissionKeys }
                        val allSelectedInSection = selectedInSection == section.options.size

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (selectedInSection > 0) 1.5.dp else 1.dp,
                                color = if (selectedInSection > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                }
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            expandedSectionIds = if (isExpanded) {
                                                expandedSectionIds - section.id
                                            } else {
                                                expandedSectionIds + section.id
                                            }
                                        }
                                        .padding(vertical = 2.dp)
                                        .testTag("filter_history_section_${section.id.lowercase()}"),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = section.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${section.options.size} ${if (section.options.size == 1) "permission" else "permissions"}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (selectedInSection > 0) {
                                            StatusBadgePill(
                                                label = "$selectedInSection/${section.options.size}",
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                            contentDescription = if (isExpanded) "Collapse ${section.title}" else "Expand ${section.title}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = isExpanded) {
                                    Column(modifier = Modifier.padding(top = 8.dp)) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            TextButton(
                                                onClick = {
                                                    selectedPermissionKeys = RoleActivityFilterEngine.toggleScopedSectionPermissions(
                                                        currentSelectedKeys = selectedPermissionKeys,
                                                        section = section,
                                                        selectAll = !allSelectedInSection
                                                    )
                                                },
                                                modifier = Modifier.testTag("filter_history_section_toggle_all_${section.id.lowercase()}")
                                            ) {
                                                Text(
                                                    text = if (allSelectedInSection) "Reset" else "Select All",
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }

                                        section.options.forEachIndexed { index, option ->
                                            val isSelected = option.key in selectedPermissionKeys
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable {
                                                        selectedPermissionKeys = if (isSelected) {
                                                            selectedPermissionKeys - option.key
                                                        } else {
                                                            selectedPermissionKeys + option.key
                                                        }
                                                    }
                                                    .padding(vertical = 6.dp, horizontal = 2.dp)
                                                    .testTag("filter_history_perm_${option.key.lowercase()}"),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = isSelected,
                                                    onCheckedChange = { checked ->
                                                        selectedPermissionKeys = if (checked) {
                                                            selectedPermissionKeys + option.key
                                                        } else {
                                                            selectedPermissionKeys - option.key
                                                        }
                                                    },
                                                    modifier = Modifier.testTag("filter_history_perm_checkbox_${option.key.lowercase()}")
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = option.label,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    if (option.isHistoricalOnly) {
                                                        Text(
                                                            text = "From past activity",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                            if (index < section.options.lastIndex) {
                                                HorizontalDivider(
                                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(32.dp)) }
        }
    }
}

@Composable
private fun FilterHistoryDateField(
    label: String,
    dateIso: String?,
    onClick: () -> Unit,
    onClear: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (dateIso != null) 1.5.dp else 1.dp,
            color = if (dateIso != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarToday,
                    contentDescription = null,
                    tint = if (dateIso != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (dateIso != null) {
                            RoleActivityFilterEngine.formatIsoDateShort(dateIso)
                        } else {
                            "Any date"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (dateIso != null) FontWeight.Bold else FontWeight.Normal,
                        color = if (dateIso != null) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (dateIso != null) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear $label date",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
