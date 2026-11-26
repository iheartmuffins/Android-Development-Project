package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.schedule.DaySummaryCardModel
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.schedule.DateQuickRange
import com.example.ui.schedule.ScheduleViewModel
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer
import com.example.ui.theme.StatusNegotiation
import com.example.ui.theme.StatusNegotiationContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DateManagementOverviewScreen(
    viewModel: ScheduleViewModel,
    onNavigateBack: () -> Unit,
    onOpenDate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.overviewUiState.collectAsStateWithLifecycle()
    var activeDatePickerField by remember { mutableStateOf<String?>(null) } // "FROM" | "TO" | null

    BackHandler {
        onNavigateBack()
    }

    Scaffold(
        modifier = modifier.testTag("date_management_overview_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = uiState.space?.name ?: "Schedule",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "OWNER / SELLER MODE • Date Management",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("schedule_overview_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_schedule_overview_title),
                        body = stringResource(R.string.help_schedule_overview_body),
                        testTag = "schedule_overview_help_btn"
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Next 7 Calendar Days Horizontal Carousel
            item {
                Column {
                    Text(
                        text = "NEXT 7 CALENDAR DAYS",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.testTag("next_7_days_carousel")
                    ) {
                        items(
                            items = uiState.nextSevenDays,
                            key = { it.dateIso }
                        ) { dayCard ->
                            DaySummaryCard(
                                summary = dayCard,
                                onClick = { onOpenDate(dayCard.dateIso) },
                                modifier = Modifier
                                    .width(236.dp)
                                    .testTag("day_card_${dayCard.dateIso}")
                            )
                        }
                    }
                }
            }

            // 2. From / To Date Range Search Card
            item {
                SectionSurfaceCard(title = "SEARCH DATES") {
                    Text(
                        text = "Select a quick preset or pick a custom From / To range. Searching a single day opens that date directly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DateQuickRange.entries.forEach { preset ->
                            FilterChip(
                                selected = uiState.quickRange == preset,
                                onClick = { viewModel.selectQuickRange(preset) },
                                label = { Text(preset.label) },
                                modifier = Modifier.testTag("quick_range_${preset.name}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DatePickerTriggerBox(
                            label = stringResource(R.string.picker_from),
                            dateIso = uiState.fromDateIso,
                            onClick = { activeDatePickerField = "FROM" },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("search_from_date_btn")
                        )
                        DatePickerTriggerBox(
                            label = stringResource(R.string.picker_to),
                            dateIso = uiState.toDateIso,
                            onClick = { activeDatePickerField = "TO" },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("search_to_date_btn")
                        )
                    }

                    if (uiState.rangeError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = uiState.rangeError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Full-width row button -> Icon + descriptive words
                    Button(
                        onClick = {
                            val singleDate = viewModel.runDateSearch()
                            if (singleDate != null) {
                                onOpenDate(singleDate)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("search_dates_submit_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_search_dates),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // 3. Search Results Grouped by Month
            if (uiState.hasSearched) {
                item {
                    val totalDays = uiState.searchResultsGroupedByMonth.sumOf { it.second.size }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "SEARCH RESULTS ($totalDays DAYS)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        TextButton(onClick = { viewModel.clearSearchResults() }) {
                            Text("Clear")
                        }
                    }
                }

                uiState.searchResultsGroupedByMonth.forEach { (monthLabel, daysInMonth) ->
                    item(key = "month_$monthLabel") {
                        Text(
                            text = monthLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(
                        items = daysInMonth,
                        key = { "result_${it.dateIso}" }
                    ) { dayCard ->
                        DaySummaryCard(
                            summary = dayCard,
                            onClick = { onOpenDate(dayCard.dateIso) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("search_result_day_${dayCard.dateIso}")
                        )
                    }
                }
            }
        }
    }

    if (activeDatePickerField != null) {
        val datePickerState = rememberDatePickerState()
        val isFrom = activeDatePickerField == "FROM"
        DatePickerDialog(
            onDismissRequest = { activeDatePickerField = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val millis = datePickerState.selectedDateMillis
                        if (millis != null) {
                            val formatted = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }.format(Date(millis))
                            if (isFrom) viewModel.updateFromDate(formatted) else viewModel.updateToDate(formatted)
                        }
                        activeDatePickerField = null
                    },
                    enabled = datePickerState.selectedDateMillis != null
                ) {
                    Text(stringResource(R.string.picker_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { activeDatePickerField = null }) {
                    Text(stringResource(R.string.picker_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DaySummaryCard(
    summary: DaySummaryCardModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (summary.hasOverrides) {
                MaterialTheme.colorScheme.secondary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (summary.isOpen) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${summary.weekdayShort}, ${summary.dateShortLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Schedule,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = summary.hoursSummary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                StatusBadgePill(
                    label = if (summary.isOpen) stringResource(R.string.badge_open) else stringResource(R.string.badge_closed),
                    containerColor = if (summary.isOpen) StatusActiveContainer else StatusDisabledContainer,
                    contentColor = if (summary.isOpen) StatusActive else StatusDisabled
                )
                if (summary.hasOverrides) {
                    StatusBadgePill(
                        label = stringResource(R.string.badge_custom_override),
                        containerColor = StatusWarningContainer,
                        contentColor = StatusWarning
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Slot inventory & bid breakdown
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricMiniColumn(label = "Total", value = "${summary.totalSlots}")
                MetricMiniColumn(label = "Avail", value = "${summary.availableSlots}")
                MetricMiniColumn(label = "Reserved", value = "${summary.reservedSlots}")
                MetricMiniColumn(label = "Held", value = "${summary.pendingHeldSlots}")
            }

            Spacer(modifier = Modifier.height(8.dp))

            val bidsText = if (summary.pendingBidCount == 0) {
                "No pending bids"
            } else {
                "${summary.pendingBidCount} bids across ${summary.slotsWithPendingBids} slots"
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (summary.pendingBidCount > 0) {
                    StatusNegotiationContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = bidsText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = if (summary.pendingBidCount > 0) {
                        StatusNegotiation
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MetricMiniColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DatePickerTriggerBox(
    label: String,
    dateIso: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = dateIso,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(
                imageVector = Icons.Default.CalendarToday,
                contentDescription = "$label $dateIso",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
