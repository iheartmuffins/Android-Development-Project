package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.OperatingWindow
import com.example.data.schedule.GeneratedSlotItem
import com.example.data.schedule.SlotBidStatus
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.schedule.ScheduleViewModel
import com.example.ui.schedule.SelectedDateUiState
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer
import com.example.ui.theme.StatusNegotiation
import com.example.ui.theme.StatusNegotiationContainer
import com.example.ui.theme.StatusUpcoming
import com.example.ui.theme.StatusUpcomingContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateManagementScreen(
    viewModel: ScheduleViewModel,
    onNavigateBack: () -> Unit,
    onOpenSlotDetails: (String) -> Unit,
    canManageDayActive: Boolean = true,
    canManageDayWindows: Boolean = true,
    canManageDaySlotsConfig: Boolean = true,
    canManageDayPricing: Boolean = true,
    canResetDay: Boolean = true,
    canManageSlots: Boolean = true,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.selectedDateUiState.collectAsStateWithLifecycle()
    val canSaveAnyDayConfig = canManageDayActive || canManageDayWindows || canManageDaySlotsConfig || canManageDayPricing
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showResetDialog by remember { mutableStateOf(false) }
    var pendingDisableSlot by remember { mutableStateOf<GeneratedSlotItem?>(null) }

    BackHandler {
        onNavigateBack()
    }

    Scaffold(
        modifier = modifier.testTag("date_management_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = uiState.dateDisplay,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${uiState.space?.name ?: ""} • Day Schedule",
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
                        modifier = Modifier.testTag("date_mgmt_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_date_management_title),
                        body = stringResource(R.string.help_date_management_body),
                        testTag = "date_mgmt_help_btn"
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            if (uiState.selectedTab == 0 && canSaveAnyDayConfig) {
                Surface(
                    tonalElevation = 8.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        // Full-width primary action -> Icon + descriptive words
                        Button(
                            onClick = {
                                val ok = viewModel.saveDayConfiguration {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Schedule saved for ${uiState.dateDisplay}.")
                                    }
                                }
                                if (!ok) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Please fix configuration errors before saving.")
                                    }
                                }
                            },
                            enabled = !uiState.isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_day_config_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            if (uiState.isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.action_save_day_config),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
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
            TabRow(
                selectedTabIndex = uiState.selectedTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = uiState.selectedTab == 0,
                    onClick = { viewModel.selectTab(0) },
                    text = { Text(stringResource(R.string.tab_day_configuration)) },
                    modifier = Modifier.testTag("tab_day_configuration")
                )
                Tab(
                    selected = uiState.selectedTab == 1,
                    onClick = { viewModel.selectTab(1) },
                    text = { Text("${stringResource(R.string.tab_time_slots)} (${uiState.slots.size})") },
                    modifier = Modifier.testTag("tab_time_slots")
                )
            }

            if (uiState.selectedTab == 0) {
                DayConfigurationTab(
                    uiState = uiState,
                    viewModel = viewModel,
                    canManageDayActive = canManageDayActive,
                    canManageDayWindows = canManageDayWindows,
                    canManageDaySlotsConfig = canManageDaySlotsConfig,
                    canManageDayPricing = canManageDayPricing,
                    canResetDay = canResetDay,
                    onRequestReset = { showResetDialog = true }
                )
            } else {
                TimeSlotsTab(
                    uiState = uiState,
                    canManageSlots = canManageSlots,
                    canEditDayConfig = canSaveAnyDayConfig,
                    onSwitchToConfigTab = { viewModel.selectTab(0) },
                    onToggleSlot = { slot, enableNow ->
                        if (enableNow) {
                            viewModel.setSlotEnabled(slot.startTime, slot.endTime, true)
                            scope.launch {
                                snackbarHostState.currentSnackbarData?.dismiss()
                                val res = snackbarHostState.showSnackbar(
                                    message = "Slot ${slot.startTime}–${slot.endTime} enabled.",
                                    actionLabel = "Undo",
                                    duration = SnackbarDuration.Short
                                )
                                if (res == SnackbarResult.ActionPerformed) {
                                    viewModel.setSlotEnabled(slot.startTime, slot.endTime, false)
                                }
                            }
                        } else {
                            pendingDisableSlot = slot
                        }
                    },
                    onViewSlotDetails = { slot ->
                        onOpenSlotDetails(slot.startTime)
                    }
                )
            }
        }
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = {
                Text(
                    text = "Reset Date to Space Defaults?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "This removes all date-specific configuration and slot ON/OFF overrides for ${uiState.dateDisplay}, restoring the parent event space's defaults.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetDialog = false
                        viewModel.resetDayConfigurationToDefaults {
                            scope.launch {
                                snackbarHostState.showSnackbar("Restored space defaults for ${uiState.dateDisplay}.")
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_reset_defaults_btn")
                ) {
                    Text(stringResource(R.string.action_reset_defaults), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.picker_cancel))
                }
            }
        )
    }

    pendingDisableSlot?.let { slot ->
        ConfirmDisableSlotDialog(
            slotTimeRange = "${slot.startTime} – ${slot.endTime}",
            onDismiss = { pendingDisableSlot = null },
            onConfirmDisable = {
                viewModel.setSlotEnabled(slot.startTime, slot.endTime, false)
                pendingDisableSlot = null
                scope.launch {
                    snackbarHostState.showSnackbar("Slot ${slot.startTime}–${slot.endTime} turned Off.")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DayConfigurationTab(
    uiState: SelectedDateUiState,
    viewModel: ScheduleViewModel,
    canManageDayActive: Boolean,
    canManageDayWindows: Boolean,
    canManageDaySlotsConfig: Boolean,
    canManageDayPricing: Boolean,
    canResetDay: Boolean,
    onRequestReset: () -> Unit
) {
    val effective = uiState.effectiveConfig
    val currency = uiState.space?.currency ?: "USD"

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("day_configuration_tab_content"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Inheritance vs Override Banner
        item {
            val hasOverrides = effective?.hasAnyOverride == true
            Surface(
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                color = if (hasOverrides) StatusWarningContainer else MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasOverrides) {
                                stringResource(R.string.badge_custom_override)
                            } else {
                                stringResource(R.string.badge_inherited)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (hasOverrides) StatusWarning else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (hasOverrides) {
                                "This date overrides one or more parent space defaults."
                            } else {
                                "Using recurring rules and pricing from parent space."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (hasOverrides) StatusWarning else MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    if (hasOverrides && canResetDay) {
                        TextButton(
                            onClick = onRequestReset,
                            modifier = Modifier.testTag("reset_defaults_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Restore,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }
                }
            }
        }

        // 1. Date Active / Inactive Card
        item {
            SectionSurfaceCard(title = "1. DATE AVAILABILITY") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (uiState.draftIsOpen) "Open for Booking" else "Closed / Inactive",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        val defaultNote = if (effective?.isDefaultOpen == true) {
                            "Space default: Open on ${effective.weekdayCode}"
                        } else {
                            "Space default: Closed or Unavailable"
                        }
                        Text(
                            text = defaultNote,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Switch(
                        checked = uiState.draftIsOpen,
                        onCheckedChange = { viewModel.toggleDraftOpen(it) },
                        enabled = canManageDayActive,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StatusActive,
                            checkedTrackColor = StatusActiveContainer
                        ),
                        modifier = Modifier
                            .testTag("toggle_date_open_switch")
                            .semantics { contentDescription = "Toggle date open or closed" }
                    )
                }
            }
        }

        // 2. Date-Specific Operating Time Windows (Pattern 2 + Pattern 8)
        item {
            AnimatedVisibility(visible = uiState.draftIsOpen) {
                SectionSurfaceCard(title = "2. OPERATING TIME WINDOWS") {
                    var draftStart by remember { mutableStateOf("09:00") }
                    var draftEnd by remember { mutableStateOf("17:00") }
                    var activeTimePicker by remember { mutableStateOf<String?>(null) } // "FROM" | "TO" | null
                    val canAdd = draftStart < draftEnd

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Windows for ${uiState.dateDisplay}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        OverrideIndicatorChip(isOverridden = effective?.isWindowsOverridden == true)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Two-column drafting box (only shown when permitted to manage operating windows)
                    if (canManageDayWindows) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TimePickerTriggerField(
                                        label = stringResource(R.string.picker_from),
                                        timeValue = draftStart,
                                        onClick = { activeTimePicker = "FROM" },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("day_window_draft_from")
                                    )
                                    TimePickerTriggerField(
                                        label = stringResource(R.string.picker_to),
                                        timeValue = draftEnd,
                                        onClick = { activeTimePicker = "TO" },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("day_window_draft_to")
                                    )
                                }
                                if (draftStart >= draftEnd) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "End time must be after start time.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            FilledIconButton(
                                onClick = { viewModel.addDraftWindow(draftStart, draftEnd) },
                                enabled = canAdd,
                                shape = CircleShape,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("day_window_confirm_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Add operating window"
                                )
                            }
                        }
                    }
                    }

                    if (uiState.windowsError != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = uiState.windowsError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (activeTimePicker != null) {
                        val isFrom = activeTimePicker == "FROM"
                        TimePickerDialogModal(
                            title = if (isFrom) "Select Start Time" else "Select End Time",
                            initialTime = if (isFrom) draftStart else draftEnd,
                            onDismiss = { activeTimePicker = null },
                            onConfirm = { picked ->
                                if (isFrom) draftStart = picked else draftEnd = picked
                                activeTimePicker = null
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (uiState.draftWindows.isEmpty()) {
                        Text(
                            text = "No operating windows configured for this date. Tap + above to add a window.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        var lastDayWindowCount by remember { mutableIntStateOf(uiState.draftWindows.size) }
                        val dayWindowPagerState = rememberPagerState(pageCount = { uiState.draftWindows.size })
                        val dayWindowScope = rememberCoroutineScope()

                        LaunchedEffect(uiState.draftWindows.size) {
                            if (uiState.draftWindows.size > lastDayWindowCount && uiState.draftWindows.isNotEmpty()) {
                                dayWindowPagerState.animateScrollToPage(uiState.draftWindows.lastIndex)
                            } else if (dayWindowPagerState.currentPage >= uiState.draftWindows.size && uiState.draftWindows.isNotEmpty()) {
                                dayWindowPagerState.scrollToPage(uiState.draftWindows.lastIndex)
                            }
                            lastDayWindowCount = uiState.draftWindows.size
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("day_operating_windows_carousel")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Configured Windows",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = {
                                                dayWindowScope.launch {
                                                    dayWindowPagerState.animateScrollToPage(
                                                        (dayWindowPagerState.currentPage - 1).coerceAtLeast(0)
                                                    )
                                                }
                                            },
                                            enabled = dayWindowPagerState.currentPage > 0,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("day_window_carousel_prev_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                                contentDescription = "Previous operating window"
                                            )
                                        }
                                        Text(
                                            text = "${dayWindowPagerState.currentPage + 1} / ${uiState.draftWindows.size}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                        IconButton(
                                            onClick = {
                                                dayWindowScope.launch {
                                                    dayWindowPagerState.animateScrollToPage(
                                                        (dayWindowPagerState.currentPage + 1).coerceAtMost(uiState.draftWindows.lastIndex)
                                                    )
                                                }
                                            },
                                            enabled = dayWindowPagerState.currentPage < uiState.draftWindows.lastIndex,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("day_window_carousel_next_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = "Next operating window"
                                            )
                                        }
                                    }
                                }

                                HorizontalPager(
                                    state = dayWindowPagerState,
                                    modifier = Modifier.fillMaxWidth()
                                ) { page ->
                                    val win = uiState.draftWindows.getOrNull(page) ?: return@HorizontalPager
                                    SingleDateWindowCard(
                                        index = page,
                                        window = win,
                                        canEdit = canManageDayWindows,
                                        onUpdate = { viewModel.updateDraftWindow(it) },
                                        onRemove = { viewModel.removeDraftWindow(win.id) }
                                    )
                                }

                                if (uiState.draftWindows.size > 1) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        repeat(uiState.draftWindows.size) { idx ->
                                            val isCurrent = idx == dayWindowPagerState.currentPage
                                            Box(
                                                modifier = Modifier
                                                    .padding(horizontal = 3.dp)
                                                    .size(if (isCurrent) 8.dp else 6.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isCurrent) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            MaterialTheme.colorScheme.outlineVariant
                                                        }
                                                    )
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

        // 3. Slot Size & Pricing Overrides
        item {
            SectionSurfaceCard(title = "3. SLOT SIZE & PRICING") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Time Slot Duration",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OverrideIndicatorChip(isOverridden = effective?.isSlotDurationOverridden == true)
                }
                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = uiState.draftSlotDurationAmount,
                        onValueChange = { viewModel.updateDraftSlotAmount(it) },
                        enabled = canManageDaySlotsConfig,
                        label = { Text("Amount *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = uiState.slotDurationError != null,
                        supportingText = uiState.slotDurationError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("day_slot_amount_input"),
                        singleLine = true
                    )

                    var unitExpanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = canManageDaySlotsConfig && unitExpanded,
                        onExpandedChange = { if (canManageDaySlotsConfig) unitExpanded = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = uiState.draftSlotDurationUnit,
                            onValueChange = {},
                            readOnly = true,
                            enabled = canManageDaySlotsConfig,
                            label = { Text("Type") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = canManageDaySlotsConfig && unitExpanded,
                            onDismissRequest = { unitExpanded = false }
                        ) {
                            listOf("MINUTES", "HOURS").forEach { unit ->
                                DropdownMenuItem(
                                    text = { Text(unit) },
                                    onClick = {
                                        viewModel.updateDraftSlotUnit(unit)
                                        unitExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Starting Price per Slot ($currency)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    OverrideIndicatorChip(isOverridden = effective?.isPriceOverridden == true)
                }
                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = uiState.draftStartingPrice,
                    onValueChange = { viewModel.updateDraftStartingPrice(it) },
                    enabled = canManageDayPricing,
                    label = { Text("Starting Price ($currency) *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = uiState.priceError != null,
                    supportingText = uiState.priceError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("day_starting_price_input"),
                    singleLine = true
                )

                if (uiState.space?.isBiddingEnabled == true) {
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Minimum Acceptable Bid ($currency)",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        OverrideIndicatorChip(isOverridden = effective?.isMinBidOverridden == true)
                    }
                    Spacer(modifier = Modifier.height(6.dp))

                    OutlinedTextField(
                        value = uiState.draftMinBid,
                        onValueChange = { viewModel.updateDraftMinBid(it) },
                        enabled = canManageDayPricing,
                        label = { Text("Private Minimum Bid ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = uiState.minBidError != null,
                        supportingText = {
                            if (uiState.minBidError != null) {
                                Text(uiState.minBidError!!, color = MaterialTheme.colorScheme.error)
                            } else {
                                Text("Private rejection threshold for this specific date.")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("day_min_bid_input"),
                        singleLine = true
                    )
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SingleDateWindowCard(
    index: Int,
    window: OperatingWindow,
    canEdit: Boolean = true,
    onUpdate: (OperatingWindow) -> Unit,
    onRemove: () -> Unit
) {
    var editingTimeField by remember { mutableStateOf<String?>(null) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Window ${index + 1}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (canEdit) {
                    IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove window ${index + 1}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimePickerTriggerField(
                    label = stringResource(R.string.picker_from),
                    timeValue = window.startTime,
                    onClick = { if (canEdit) editingTimeField = "FROM" },
                    modifier = Modifier.weight(1f)
                )
                TimePickerTriggerField(
                    label = stringResource(R.string.picker_to),
                    timeValue = window.endTime,
                    onClick = { if (canEdit) editingTimeField = "TO" },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (canEdit && editingTimeField != null) {
        val isFrom = editingTimeField == "FROM"
        TimePickerDialogModal(
            title = if (isFrom) "Update Start Time" else "Update End Time",
            initialTime = if (isFrom) window.startTime else window.endTime,
            onDismiss = { editingTimeField = null },
            onConfirm = { picked ->
                onUpdate(if (isFrom) window.copy(startTime = picked) else window.copy(endTime = picked))
                editingTimeField = null
            }
        )
    }
}

@Composable
private fun TimeSlotsTab(
    uiState: SelectedDateUiState,
    canManageSlots: Boolean = true,
    canEditDayConfig: Boolean = true,
    onSwitchToConfigTab: () -> Unit,
    onToggleSlot: (GeneratedSlotItem, Boolean) -> Unit,
    onViewSlotDetails: (GeneratedSlotItem) -> Unit
) {
    val effective = uiState.effectiveConfig
    val currency = uiState.space?.currency ?: "USD"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .testTag("time_slots_tab_content")
    ) {
        // Single Top Summary Banner for effective slot size & starting price
        if (effective != null) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${effective.slotDurationAmount} ${effective.slotDurationUnit} • $currency ${effective.startingPricePerSlot}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Effective slot size & advertised price for ${uiState.dateDisplay}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OverrideIndicatorChip(
                        isOverridden = effective.isSlotDurationOverridden || effective.isPriceOverridden
                    )
                }
            }
        }

        if (uiState.slots.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.EventBusy,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = if (effective?.isOpen == false) {
                        "This date is marked Closed"
                    } else {
                        "No complete slots generated"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (effective?.isOpen == false) {
                        "Switch this date to Open in Day configuration to generate bookable time slots."
                    } else {
                        "Only complete slots that fit inside an operating window are generated; leftover minutes stay unbookable."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (canEditDayConfig) {
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onSwitchToConfigTab,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("empty_slots_open_config_btn")
                    ) {
                        Icon(imageVector = Icons.Default.Schedule, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Edit Day Configuration")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                items(
                    items = uiState.slots,
                    key = { it.startTime }
                ) { slot ->
                    TimeSlotRowCard(
                        slot = slot,
                        canManageSlots = canManageSlots,
                        onToggle = { enabledNow -> onToggleSlot(slot, enabledNow) },
                        onViewDetails = { onViewSlotDetails(slot) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TimeSlotRowCard(
    slot: GeneratedSlotItem,
    canManageSlots: Boolean = true,
    onToggle: (Boolean) -> Unit,
    onViewDetails: () -> Unit
) {
    val dimmedAlpha = if (slot.isEnabled) 1f else 0.62f
    val (badgeBg, badgeFg, badgeLabel) = slotStatusStyle(slot)

    Surface(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = if (slot.isEnabled) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("slot_card_${slot.startTime}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = dimmedAlpha }
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "${slot.startTime} – ${slot.endTime}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (canManageSlots) {
                    Switch(
                        checked = slot.isEnabled,
                        onCheckedChange = onToggle,
                        enabled = !slot.isEnabled || slot.canToggleOff,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StatusActive,
                            checkedTrackColor = StatusActiveContainer
                        ),
                        modifier = Modifier
                            .testTag("slot_toggle_${slot.startTime}")
                            .semantics { contentDescription = "Toggle slot ${slot.startTime} availability" }
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadgePill(
                    label = badgeLabel,
                    containerColor = badgeBg,
                    contentColor = badgeFg
                )

                // Compact/secondary row action -> words only
                OutlinedButton(
                    onClick = onViewDetails,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("slot_view_details_btn_${slot.startTime}")
                ) {
                    Text(
                        text = stringResource(R.string.action_view_details),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun OverrideIndicatorChip(isOverridden: Boolean) {
    StatusBadgePill(
        label = if (isOverridden) {
            stringResource(R.string.badge_custom_override)
        } else {
            stringResource(R.string.badge_inherited)
        },
        containerColor = if (isOverridden) StatusWarningContainer else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (isOverridden) StatusWarning else MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
fun ConfirmDisableSlotDialog(
    slotTimeRange: String,
    onDismiss: () -> Unit,
    onConfirmDisable: () -> Unit
) {
    var typedConfirm by remember { mutableStateOf("") }
    val isMatch = typedConfirm.trim() == "CONFIRM"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Turn Off Slot ($slotTimeRange)?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                Text(
                    text = "Disabling an individual time slot stops new proposals for this period, automatically rejects pending bids requiring this slot, and cancels eligible un-locked reservations per booking rules.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = typedConfirm,
                    onValueChange = { typedConfirm = it },
                    label = { Text("Type CONFIRM to proceed") },
                    placeholder = { Text("CONFIRM") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("confirm_disable_slot_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirmDisable,
                enabled = isMatch,
                modifier = Modifier.testTag("confirm_disable_slot_btn")
            ) {
                Text(
                    text = "Turn Off Slot",
                    color = if (isMatch) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.picker_cancel))
            }
        }
    )
}

fun slotStatusStyle(slot: GeneratedSlotItem): Triple<Color, Color, String> {
    if (!slot.isEnabled) {
        return Triple(StatusDisabledContainer, StatusDisabled, "Off")
    }
    return when (slot.bidStatus) {
        SlotBidStatus.NO_BIDS -> Triple(StatusActiveContainer, StatusActive, slot.bidStatus.label)
        SlotBidStatus.PENDING_BIDS -> Triple(
            StatusNegotiationContainer,
            StatusNegotiation,
            "${slot.bidStatus.label} (${slot.bidCount})"
        )
        SlotBidStatus.ACCEPTED_AWAITING_PAYMENT -> Triple(
            StatusWarningContainer,
            StatusWarning,
            slot.bidStatus.label
        )
        SlotBidStatus.ACCEPTED_AWAITING_AGREEMENT -> Triple(
            StatusUpcomingContainer,
            StatusUpcoming,
            slot.bidStatus.label
        )
        SlotBidStatus.ACCEPTED_RESERVED -> Triple(
            StatusActiveContainer,
            StatusActive,
            slot.bidStatus.label
        )
    }
}
