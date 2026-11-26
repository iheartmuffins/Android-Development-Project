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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.customer.CustomerBiddingViewModel
import com.example.ui.customer.MarketplaceFilterEngine
import com.example.ui.customer.MarketplaceFilterOptions
import com.example.ui.customer.MarketplaceFilterState
import com.example.ui.customer.MarketplaceSortOption
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomerMarketplaceFilterScreen(
    viewModel: CustomerBiddingViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.marketplaceUiState.collectAsStateWithLifecycle()
    val initial = uiState.filterState

    var dateFromIso by remember(initial) { mutableStateOf(initial.dateFromIso) }
    var dateToIso by remember(initial) { mutableStateOf(initial.dateToIso) }
    var timeFrom by remember(initial) { mutableStateOf(initial.timeFrom) }
    var timeTo by remember(initial) { mutableStateOf(initial.timeTo) }
    var minGuestsText by remember(initial) { mutableStateOf(initial.minGuests?.toString() ?: "") }
    var maxGuestsText by remember(initial) { mutableStateOf(initial.maxGuests?.toString() ?: "") }
    var minPriceText by remember(initial) { mutableStateOf(formatPriceInput(initial.minPricePerSlot)) }
    var maxPriceText by remember(initial) { mutableStateOf(formatPriceInput(initial.maxPricePerSlot)) }
    var selectedAttributeKeys by remember(initial) { mutableStateOf(initial.selectedAttributeKeys) }
    var selectedSpaceTypes by remember(initial) { mutableStateOf(initial.selectedSpaceTypes) }
    var sortOption by remember(initial) { mutableStateOf(initial.sortOption) }

    var activeDatePicker by remember { mutableStateOf<String?>(null) } // "FROM" | "TO" | null
    var activeTimePicker by remember { mutableStateOf<String?>(null) } // "FROM" | "TO" | null

    val dateRangeError = dateFromIso != null && dateToIso != null && dateFromIso!! > dateToIso!!

    val parsedMinGuests = minGuestsText.trim().toIntOrNull()?.takeIf { it > 0 }
    val parsedMaxGuests = maxGuestsText.trim().toIntOrNull()?.takeIf { it > 0 }
    val guestsRangeError = parsedMinGuests != null && parsedMaxGuests != null && parsedMinGuests > parsedMaxGuests

    val parsedMinPrice = minPriceText.trim().toDoubleOrNull()?.takeIf { it >= 0.0 }
    val parsedMaxPrice = maxPriceText.trim().toDoubleOrNull()?.takeIf { it >= 0.0 }
    val priceRangeError = parsedMinPrice != null && parsedMaxPrice != null && parsedMinPrice > parsedMaxPrice

    val fromMinutes = timeFrom?.let { ScheduleSlotCalculator.parseMinutes(it) }
    val toMinutes = timeTo?.let { ScheduleSlotCalculator.parseMinutes(it) }
    val timeRangeError = fromMinutes != null && toMinutes != null && toMinutes <= fromMinutes

    val hasValidationError = dateRangeError || guestsRangeError || priceRangeError || timeRangeError

    val draftFilterState by remember(
        uiState.searchQuery,
        initial.selectedTags,
        dateFromIso,
        dateToIso,
        timeFrom,
        timeTo,
        parsedMinGuests,
        parsedMaxGuests,
        parsedMinPrice,
        parsedMaxPrice,
        selectedAttributeKeys,
        selectedSpaceTypes,
        sortOption
    ) {
        derivedStateOf {
            MarketplaceFilterState(
                searchQuery = uiState.searchQuery,
                selectedSpaceTypes = selectedSpaceTypes,
                selectedTags = initial.selectedTags,
                selectedAttributeKeys = selectedAttributeKeys,
                minGuests = parsedMinGuests,
                maxGuests = parsedMaxGuests,
                minPricePerSlot = parsedMinPrice,
                maxPricePerSlot = parsedMaxPrice,
                dateFromIso = dateFromIso,
                dateToIso = dateToIso,
                timeFrom = timeFrom,
                timeTo = timeTo,
                sortOption = sortOption
            )
        }
    }

    val liveMatchCount by remember(uiState.allActiveSpaces, draftFilterState, uiState.scheduleSnapshot) {
        derivedStateOf {
            MarketplaceFilterEngine.filterAndSortSpaces(
                activeSpaces = uiState.allActiveSpaces,
                filter = draftFilterState,
                scheduleSnapshot = uiState.scheduleSnapshot
            ).size
        }
    }

    BackHandler(onBack = onNavigateBack)

    Scaffold(
        modifier = modifier.testTag("customer_marketplace_filter_screen"),
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = "Filter Event Spaces",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("filter_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to Explore"
                            )
                        }
                    },
                    actions = {
                        HelpTooltipButton(
                            title = stringResource(R.string.help_customer_filter_title),
                            body = stringResource(R.string.help_customer_filter_body),
                            testTag = "filter_help_btn"
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    // 1/2-width buttons -> Text words only (Tier 2 uniformity rule)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                dateFromIso = null
                                dateToIso = null
                                timeFrom = null
                                timeTo = null
                                minGuestsText = ""
                                maxGuestsText = ""
                                minPriceText = ""
                                maxPriceText = ""
                                selectedAttributeKeys = emptySet()
                                selectedSpaceTypes = emptySet()
                                sortOption = MarketplaceSortOption.RECOMMENDED
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("filter_reset_btn")
                        ) {
                            Text("Reset", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                viewModel.applyMarketplaceFilter(draftFilterState)
                                onNavigateBack()
                            },
                            enabled = !hasValidationError,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("filter_apply_btn")
                        ) {
                            Text("Apply ($liveMatchCount)", maxLines = 1)
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // SECTION 1: Date Range (From Date & To Date) & Time Slots (From – To)
            item {
                SectionSurfaceCard(title = "DATES & TIME SLOTS") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Date Range",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (dateFromIso != null || dateToIso != null) {
                            TextButton(
                                onClick = {
                                    dateFromIso = null
                                    dateToIso = null
                                },
                                modifier = Modifier.testTag("filter_dates_clear_btn")
                            ) {
                                Text("Clear Dates")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        DatePickerTriggerField(
                            label = "From Date",
                            dateIso = dateFromIso,
                            isError = dateRangeError,
                            onClick = { activeDatePicker = "FROM" },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("filter_date_from_btn")
                        )
                        DatePickerTriggerField(
                            label = "To Date",
                            dateIso = dateToIso,
                            isError = dateRangeError,
                            onClick = { activeDatePicker = "TO" },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("filter_date_to_btn")
                        )
                    }

                    if (dateRangeError) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "To Date must be on or after From Date.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Time Slot Hours",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (timeFrom != null || timeTo != null) {
                            TextButton(
                                onClick = {
                                    timeFrom = null
                                    timeTo = null
                                },
                                modifier = Modifier.testTag("filter_time_clear_btn")
                            ) {
                                Text("Clear Hours")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        TimePickerTriggerField(
                            label = stringResource(R.string.picker_from),
                            timeValue = timeFrom ?: "Any",
                            onClick = { activeTimePicker = "FROM" },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("filter_time_from_btn")
                        )
                        TimePickerTriggerField(
                            label = stringResource(R.string.picker_to),
                            timeValue = timeTo ?: "Any",
                            onClick = { activeTimePicker = "TO" },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("filter_time_to_btn")
                        )
                    }

                    if (timeRangeError) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "End time must be later than start time.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // SECTION 2: Guest Capacity (Dedicated Numeric Row: Min Guests | Max Guests)
            item {
                SectionSurfaceCard(title = "GUEST CAPACITY") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = minGuestsText,
                            onValueChange = { input -> minGuestsText = input.filter { it.isDigit() } },
                            label = { Text("Min Guests") },
                            placeholder = { Text("e.g. 50") },
                            singleLine = true,
                            isError = guestsRangeError,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("filter_min_guests_input")
                        )
                        OutlinedTextField(
                            value = maxGuestsText,
                            onValueChange = { input -> maxGuestsText = input.filter { it.isDigit() } },
                            label = { Text("Max Guests") },
                            placeholder = { Text("e.g. 300") },
                            singleLine = true,
                            isError = guestsRangeError,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("filter_max_guests_input")
                        )
                    }
                    if (guestsRangeError) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Min guests cannot exceed max guests.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // SECTION 3: Price per Slot (Dedicated Numeric Row: Min Price | Max Price)
            item {
                SectionSurfaceCard(title = "PRICE PER SLOT") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = minPriceText,
                            onValueChange = { input ->
                                val filtered = input.filter { it.isDigit() || it == '.' }
                                if (filtered.count { it == '.' } <= 1) minPriceText = filtered
                            },
                            label = { Text("Min Price") },
                            placeholder = { Text("e.g. 50") },
                            singleLine = true,
                            isError = priceRangeError,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("filter_min_price_input")
                        )
                        OutlinedTextField(
                            value = maxPriceText,
                            onValueChange = { input ->
                                val filtered = input.filter { it.isDigit() || it == '.' }
                                if (filtered.count { it == '.' } <= 1) maxPriceText = filtered
                            },
                            label = { Text("Max Price") },
                            placeholder = { Text("e.g. 250") },
                            singleLine = true,
                            isError = priceRangeError,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("filter_max_price_input")
                        )
                    }
                    if (priceRangeError) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Min price cannot exceed max price.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            // SECTION 4: Space Attributes & Specifications (synced with homepage tags)
            item {
                SectionSurfaceCard(title = "SPACE ATTRIBUTES & SPECIFICATIONS") {
                    if (uiState.availableAttributeKeys.isEmpty()) {
                        Text(
                            text = "No custom specification attributes listed on active venues yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = "Select attributes that the venue must include.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            uiState.availableAttributeKeys.forEach { attr ->
                                val isSelected = attr in selectedAttributeKeys
                                HighlightTagFilterChip(
                                    label = attr,
                                    selected = isSelected,
                                    onClick = {
                                        selectedAttributeKeys = if (isSelected) {
                                            selectedAttributeKeys - attr
                                        } else {
                                            selectedAttributeKeys + attr
                                        }
                                    },
                                    testTag = "filter_attr_$attr"
                                )
                            }
                        }
                    }
                }
            }

            // SECTION 6: Space Type
            item {
                SectionSurfaceCard(title = "SPACE TYPE") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MarketplaceFilterOptions.spaceTypes.forEach { type ->
                            val isSelected = type in selectedSpaceTypes
                            HighlightTagFilterChip(
                                label = type,
                                selected = isSelected,
                                onClick = {
                                    selectedSpaceTypes = if (isSelected) {
                                        selectedSpaceTypes - type
                                    } else {
                                        selectedSpaceTypes + type
                                    }
                                },
                                testTag = "filter_type_$type"
                            )
                        }
                    }
                }
            }

            // SECTION 7: Sort Order
            item {
                SectionSurfaceCard(title = "SORT BY") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        MarketplaceSortOption.entries.forEach { option ->
                            HighlightTagFilterChip(
                                label = option.label,
                                selected = sortOption == option,
                                onClick = { sortOption = option },
                                testTag = "filter_sort_${option.name}"
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }

    // Native Material 3 DatePickerDialog (future dates only) for From Date / To Date
    if (activeDatePicker != null) {
        val isFrom = activeDatePicker == "FROM"
        val todayIso = remember { ScheduleSlotCalculator.todayUtcIso() }
        val initialMillis = remember(activeDatePicker, dateFromIso, dateToIso, todayIso) {
            val targetIso = if (isFrom) {
                dateFromIso ?: ScheduleSlotCalculator.addDaysIso(todayIso, 1)
            } else {
                dateToIso ?: dateFromIso ?: ScheduleSlotCalculator.addDaysIso(todayIso, 1)
            }
            parseIsoToUtcMillis(targetIso)
        }
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    return formatUtcMillisToIso(utcTimeMillis) > todayIso
                }
            }
        )

        DatePickerDialog(
            onDismissRequest = { activeDatePicker = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = formatUtcMillisToIso(millis)
                            if (isFrom) {
                                dateFromIso = picked
                            } else {
                                dateToIso = picked
                            }
                        }
                        activeDatePicker = null
                    },
                    modifier = Modifier.testTag("filter_date_picker_confirm")
                ) {
                    Text(stringResource(R.string.picker_confirm))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { activeDatePicker = null },
                    modifier = Modifier.testTag("filter_date_picker_cancel")
                ) {
                    Text(stringResource(R.string.picker_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Native Material 3 TimePickerDialogModal (reused from EventSpaceStepComponents)
    if (activeTimePicker != null) {
        val isFrom = activeTimePicker == "FROM"
        TimePickerDialogModal(
            title = if (isFrom) "Select Start Hour (From)" else "Select End Hour (To)",
            initialTime = if (isFrom) (timeFrom ?: "09:00") else (timeTo ?: "17:00"),
            onDismiss = { activeTimePicker = null },
            onConfirm = { formatted ->
                if (isFrom) {
                    timeFrom = formatted
                } else {
                    timeTo = formatted
                }
                activeTimePicker = null
            }
        )
    }
}

@Composable
private fun DatePickerTriggerField(
    label: String,
    dateIso: String?,
    isError: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            width = 1.dp,
            color = when {
                isError -> MaterialTheme.colorScheme.error
                dateIso != null -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.outline
            }
        ),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = dateIso?.let { formatShortDate(it) } ?: "Any",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (dateIso != null) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (dateIso != null) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Default.CalendarToday,
                contentDescription = "$label ${dateIso ?: "Any"}",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun HighlightTagFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            selectedBorderColor = MaterialTheme.colorScheme.primary,
            selectedBorderWidth = 1.dp
        ),
        modifier = Modifier.testTag(testTag)
    )
}

private fun formatShortDate(dateIso: String): String {
    return try {
        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val outFmt = SimpleDateFormat("dd MMM yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val parsed = inFmt.parse(dateIso) ?: return dateIso
        outFmt.format(parsed)
    } catch (_: Exception) {
        dateIso
    }
}

private fun formatPriceInput(value: Double?): String {
    if (value == null) return ""
    return if (value % 1.0 == 0.0) {
        value.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", value)
    }
}

private fun parseIsoToUtcMillis(dateIso: String): Long? {
    return try {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        fmt.parse(dateIso)?.time
    } catch (_: Exception) {
        null
    }
}

private fun formatUtcMillisToIso(millis: Long): String {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return fmt.format(Date(millis))
}
