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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.PeriodAddOnType
import com.example.data.schedule.GeneratedSlotItem
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.negotiation.AlterAddOnDraft
import com.example.ui.negotiation.NegotiationViewModel
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusError
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Full-page screen for altering a booking period's Date, Time slots, Main Space Price,
 * and already-attached Additional Event Spaces / Facilities & Services during negotiation.
 * Shared uniformly across Owner / Seller View and Customer View.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlterPeriodScreen(
    viewModel: NegotiationViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.reviewUiState.collectAsStateWithLifecycle()
    val draft = uiState.alterationDraft
    val proposal = uiState.proposal
    var showDatePicker by remember { mutableStateOf(false) }
    var activeAddOnPickerMode by remember { mutableStateOf<BidAddOnPickerMode?>(null) }

    if (activeAddOnPickerMode != null) {
        NegotiationAddOnSelectionScreen(
            viewModel = viewModel,
            mode = activeAddOnPickerMode!!,
            onNavigateBack = { activeAddOnPickerMode = null },
            modifier = modifier
        )
        return
    }

    BackHandler {
        viewModel.dismissAlterationSheet()
        onNavigateBack()
    }

    if (draft == null || proposal == null) {
        LaunchedEffect(Unit) {
            onNavigateBack()
        }
        return
    }

    val currency = proposal.currency
    val focus = draft.focusedItemKey
    val focusedAddOnKey = when {
        focus == null -> null
        focus.startsWith("ADDON_TIME_") -> focus.removePrefix("ADDON_TIME_")
        focus.startsWith("ADDON_PRICE_") -> focus.removePrefix("ADDON_PRICE_")
        focus.startsWith("ADDON_REMOVE_") -> focus.removePrefix("ADDON_REMOVE_")
        focus.startsWith("ADDON_ADD_") -> focus.removePrefix("ADDON_ADD_")
        else -> null
    }
    val focusedAddOn = remember(draft.addOnDrafts, focusedAddOnKey) {
        focusedAddOnKey?.let { key -> draft.addOnDrafts.firstOrNull { it.addOnKey == key } }
    }
    val showDateAndTime = focus == null ||
        focus == com.example.data.model.NegotiationChangeKeys.SCHEDULE ||
        focus == com.example.data.model.NegotiationChangeKeys.PERIOD_REMOVE
    val showMainPrice = focus == null ||
        focus == com.example.data.model.NegotiationChangeKeys.MAIN_PRICE ||
        focus == com.example.data.model.NegotiationChangeKeys.PERIOD_REMOVE
    val showAllAddOns = focus == null
    val screenTitle = when {
        focus == null -> "Edit Booking Period"
        focus == com.example.data.model.NegotiationChangeKeys.SCHEDULE -> "Edit Schedule"
        focus == com.example.data.model.NegotiationChangeKeys.MAIN_PRICE -> "Edit Main Space Price"
        focus == com.example.data.model.NegotiationChangeKeys.PERIOD_REMOVE -> "Edit Period Terms"
        focus.startsWith("ADDON_TIME_") -> "Edit ${focusedAddOn?.nameSnapshot ?: "Item"} — Time"
        focus.startsWith("ADDON_PRICE_") -> "Edit ${focusedAddOn?.nameSnapshot ?: "Item"} — Price"
        focus.startsWith("ADDON_REMOVE_") -> "Edit ${focusedAddOn?.nameSnapshot ?: "Item"}"
        focus.startsWith("ADDON_ADD_") -> "Edit ${focusedAddOn?.nameSnapshot ?: "Item"} — Add"
        else -> "Edit Booking Period"
    }

    val slotLookup = remember(uiState.alterationAvailableSlots) {
        uiState.alterationAvailableSlots.associateBy { it.startTime }
    }
    val chosenMainSlots: List<GeneratedSlotItem> = remember(draft.selectedSlotStartTimes, slotLookup) {
        draft.selectedSlotStartTimes.mapNotNull { slotLookup[it] }
    }
    val scheduleClippedAddOnNames = remember(
        focus,
        draft.dateIso,
        draft.originalDateIso,
        draft.selectedSlotStartTimes,
        draft.originalSlotStartTimes,
        draft.addOnDrafts
    ) {
        if ((focus == com.example.data.model.NegotiationChangeKeys.SCHEDULE ||
                focus == com.example.data.model.NegotiationChangeKeys.PERIOD_REMOVE) &&
            (draft.dateIso != draft.originalDateIso || draft.selectedSlotStartTimes != draft.originalSlotStartTimes)
        ) {
            draft.addOnDrafts
                .filter { addOn ->
                    !addOn.markedForRemoval && (
                        draft.dateIso != draft.originalDateIso ||
                            addOn.originalSlotStartTimes.any { it !in draft.selectedSlotStartTimes }
                        )
                }
                .map { it.nameSnapshot }
        } else {
            emptyList()
        }
    }

    Scaffold(
        modifier = modifier.testTag("alter_period_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = screenTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (uiState.isOwnerView) {
                                "OWNER / SELLER MODE • ${proposal.spaceNameSnapshot}"
                            } else {
                                "CUSTOMER MODE • ${proposal.spaceNameSnapshot}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.isOwnerView) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            viewModel.dismissAlterationSheet()
                            onNavigateBack()
                        },
                        modifier = Modifier.testTag("alter_period_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Proposal Review"
                        )
                    }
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
                // 1/2-width buttons -> Words ONLY
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            viewModel.dismissAlterationSheet()
                            onNavigateBack()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("alter_period_cancel_btn")
                    ) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = {
                            viewModel.confirmAlterationDraft(onSaved = onNavigateBack)
                        },
                        enabled = draft.hasAnyChange,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("stage_alteration_confirm_btn")
                    ) {
                        Text("Save Edit", fontWeight = FontWeight.Bold)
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
            if (draft.error != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("alter_period_error_banner")
                    ) {
                        Text(
                            text = draft.error,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Current Configuration Summary Card (scoped to focused item when opened from a specific Change Card)
            item {
                SectionSurfaceCard(title = "CURRENT CONFIGURATION") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (focusedAddOn != null) {
                            Text(
                                text = focusedAddOn.nameSnapshot,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Date: ${ScheduleSlotCalculator.formatFullDateDisplay(draft.dateIso)} • Main Window: ${draft.originalStartTime}–${draft.originalEndTime}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (focus != null && (focus.startsWith("ADDON_TIME_") || focus.startsWith("ADDON_REMOVE_") || focus.startsWith("ADDON_ADD_"))) {
                                Text(
                                    text = "Current Time: ${focusedAddOn.originalTimeRangesLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (focus != null && (focus.startsWith("ADDON_PRICE_") || focus.startsWith("ADDON_REMOVE_") || focus.startsWith("ADDON_ADD_"))) {
                                Text(
                                    text = "Current Total: $currency ${String.format(Locale.US, "%.2f", focusedAddOn.originalOfferAmount)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (focus != null && focus.startsWith("ADDON_REMOVE_")) {
                                Text(
                                    text = "Adjust time or total amount to counter removal and keep this item.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (focus != null && focus.startsWith("ADDON_ADD_")) {
                                Text(
                                    text = "Adjust time or total amount to counter this proposed addition.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Text(
                                text = "Date: ${ScheduleSlotCalculator.formatFullDateDisplay(draft.originalDateIso)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Time: ${draft.originalStartTime}–${draft.originalEndTime}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (showMainPrice) {
                                Text(
                                    text = "Main Space Offer: $currency ${String.format(Locale.US, "%.2f", draft.originalOfferAmount)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (showAllAddOns && draft.addOnDrafts.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(modifier = Modifier.height(4.dp))
                                draft.addOnDrafts.forEach { addOn ->
                                    Text(
                                        text = "${addOn.nameSnapshot}: ${addOn.originalTimeRangesLabel} • $currency ${String.format(Locale.US, "%.2f", addOn.originalOfferAmount)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Main Space Date & Time Slots
            if (showDateAndTime) {
                item {
                    SectionSurfaceCard(title = "DATE & TIME SLOTS") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showDatePicker = true }
                                .testTag("alter_date_picker_trigger")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Proposed Date",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = ScheduleSlotCalculator.formatFullDateDisplay(draft.dateIso),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = "Pick date",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (uiState.alterationAvailableSlots.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = uiState.alterationDateBlockedReason
                                        ?: "No available time slots on this date. Pick another date.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "Tap time slots to toggle on or off (must stay continuous):",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                uiState.alterationAvailableSlots.forEach { slot ->
                                    val isSelected = slot.startTime in draft.selectedSlotStartTimes
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = { viewModel.onAlterationSlotTapped(slot.startTime) },
                                        label = {
                                            Text(
                                                text = "${slot.startTime}–${slot.endTime}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        leadingIcon = null,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.testTag("alter_slot_chip_${slot.startTime}")
                                    )
                                }
                            }
                        }

                        if (scheduleClippedAddOnNames.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("alter_schedule_addon_notice")
                            ) {
                                Text(
                                    text = "Note: Attached add-ons (${scheduleClippedAddOnNames.joinToString(", ")}) will automatically align to your updated schedule window.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Main Space Offer Price
            if (showMainPrice) {
                item {
                    SectionSurfaceCard(title = "MAIN SPACE OFFER PRICE") {
                        OutlinedTextField(
                            value = draft.offerText,
                            onValueChange = { viewModel.updateAlterationOffer(it) },
                            label = { Text("Proposed Main Space Offer ($currency)") },
                            prefix = { Text("$currency ") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("alter_offer_input")
                        )
                    }
                }
            }

            // Focused single Add-On editor (Time only, Price only, or Time + Price for Removal/Add counter)
            if (focusedAddOn != null && focus != null) {
                val showFocusedSlots = focus.startsWith("ADDON_TIME_") ||
                    focus.startsWith("ADDON_REMOVE_") ||
                    focus.startsWith("ADDON_ADD_")
                val showFocusedPrice = focus.startsWith("ADDON_PRICE_") ||
                    focus.startsWith("ADDON_REMOVE_") ||
                    focus.startsWith("ADDON_ADD_")
                item(key = "focused_${focusedAddOn.addOnKey}") {
                    AlterAttachedAddOnCard(
                        addOn = focusedAddOn,
                        chosenMainSlots = chosenMainSlots,
                        currency = currency,
                        isOwnerView = uiState.isOwnerView,
                        showSlotsSection = showFocusedSlots,
                        showPriceSection = showFocusedPrice,
                        showRemoveAction = false,
                        onToggleSlot = { startTime ->
                            viewModel.toggleAlterationAddOnSlot(focusedAddOn.addOnKey, startTime)
                        },
                        onOfferChanged = { text ->
                            viewModel.updateAlterationAddOnOffer(focusedAddOn.addOnKey, text)
                        },
                        onToggleRemove = {
                            viewModel.toggleAlterationAddOnRemove(focusedAddOn.addOnKey)
                        }
                    )
                }
            }

            // Separated Additional Event Spaces & Facilities/Services Sections (Overall Edit mode ONLY)
            if (showAllAddOns) {
                val attachedSpaces = draft.addOnDrafts.filter { it.addOnType == PeriodAddOnType.LINKED_SPACE }
                val attachedFacilitiesAndServices = draft.addOnDrafts.filter { it.addOnType != PeriodAddOnType.LINKED_SPACE }
                val availableLinkedSpacesCount = uiState.alterationAvailableAddOns.count {
                    it.addOnType == PeriodAddOnType.LINKED_SPACE
                }
                val availableFacilitiesCount = uiState.alterationAvailableAddOns.count {
                    it.addOnType != PeriodAddOnType.LINKED_SPACE
                }

                // SECTION 1: ADDITIONAL EVENT SPACES
                item(key = "header_additional_spaces") {
                    Text(
                        text = "ADDITIONAL EVENT SPACES (${attachedSpaces.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (attachedSpaces.isEmpty()) {
                    item(key = "empty_additional_spaces") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No additional event spaces attached to this period.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(attachedSpaces, key = { it.addOnKey }) { addOn ->
                        AlterAttachedAddOnCard(
                            addOn = addOn,
                            chosenMainSlots = chosenMainSlots,
                            currency = currency,
                            isOwnerView = uiState.isOwnerView,
                            showSlotsSection = true,
                            showPriceSection = true,
                            showRemoveAction = true,
                            onToggleSlot = { startTime ->
                                viewModel.toggleAlterationAddOnSlot(addOn.addOnKey, startTime)
                            },
                            onOfferChanged = { text ->
                                viewModel.updateAlterationAddOnOffer(addOn.addOnKey, text)
                            },
                            onToggleRemove = {
                                viewModel.toggleAlterationAddOnRemove(addOn.addOnKey)
                            }
                        )
                    }
                }

                item(key = "add_additional_space_btn") {
                    OutlinedButton(
                        onClick = { activeAddOnPickerMode = BidAddOnPickerMode.ADDITIONAL_SPACES },
                        enabled = availableLinkedSpacesCount > 0 && chosenMainSlots.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("alter_add_space_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (availableLinkedSpacesCount > 0) {
                                "Add Additional Event Space"
                            } else {
                                "No Additional Event Spaces Available"
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // SECTION 2: FACILITIES & SERVICES
                item(key = "header_facilities_services") {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "FACILITIES & SERVICES (${attachedFacilitiesAndServices.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (attachedFacilitiesAndServices.isEmpty()) {
                    item(key = "empty_facilities_services") {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No facilities or services attached to this period.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(attachedFacilitiesAndServices, key = { it.addOnKey }) { addOn ->
                        AlterAttachedAddOnCard(
                            addOn = addOn,
                            chosenMainSlots = chosenMainSlots,
                            currency = currency,
                            isOwnerView = uiState.isOwnerView,
                            showSlotsSection = true,
                            showPriceSection = true,
                            showRemoveAction = true,
                            onToggleSlot = { startTime ->
                                viewModel.toggleAlterationAddOnSlot(addOn.addOnKey, startTime)
                            },
                            onOfferChanged = { text ->
                                viewModel.updateAlterationAddOnOffer(addOn.addOnKey, text)
                            },
                            onToggleRemove = {
                                viewModel.toggleAlterationAddOnRemove(addOn.addOnKey)
                            }
                        )
                    }
                }

                item(key = "add_facility_service_btn") {
                    OutlinedButton(
                        onClick = { activeAddOnPickerMode = BidAddOnPickerMode.FACILITIES_AND_SERVICES },
                        enabled = availableFacilitiesCount > 0 && chosenMainSlots.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("alter_add_facility_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (availableFacilitiesCount > 0) {
                                "Add Facility / Service"
                            } else {
                                "No Facilities or Services Available"
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            viewModel.updateAlterationDate(fmt.format(Date(millis)))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.picker_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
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
private fun AlterAttachedAddOnCard(
    addOn: AlterAddOnDraft,
    chosenMainSlots: List<GeneratedSlotItem>,
    currency: String,
    isOwnerView: Boolean,
    showSlotsSection: Boolean,
    showPriceSection: Boolean,
    showRemoveAction: Boolean,
    onToggleSlot: (String) -> Unit,
    onOfferChanged: (String) -> Unit,
    onToggleRemove: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (addOn.markedForRemoval) 1.5.dp else 1.dp,
            color = if (addOn.markedForRemoval) StatusError.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("alter_addon_card_${addOn.addOnKey}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = addOn.nameSnapshot,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            textDecoration = if (addOn.markedForRemoval) TextDecoration.LineThrough else TextDecoration.None
                        )
                        if (addOn.isNewAddition) {
                            StatusBadgePill(
                                label = "New",
                                containerColor = StatusActive,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    Text(
                        text = if (addOn.isNewAddition) {
                            "${addOn.categoryLabel} • Proposed Addition"
                        } else {
                            "${addOn.categoryLabel} • Current: ${addOn.originalTimeRangesLabel} • $currency ${String.format(Locale.US, "%.2f", addOn.originalOfferAmount)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (showRemoveAction) {
                    TextButton(
                        onClick = onToggleRemove,
                        modifier = Modifier.testTag("alter_addon_remove_btn_${addOn.addOnKey}")
                    ) {
                        Text(
                            text = when {
                                addOn.isNewAddition -> "Remove"
                                addOn.markedForRemoval && isOwnerView -> "Undo Reject"
                                addOn.markedForRemoval -> "Undo Remove"
                                isOwnerView -> "Reject"
                                else -> "Remove"
                            },
                            color = if (addOn.markedForRemoval) MaterialTheme.colorScheme.primary else StatusError,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (addOn.markedForRemoval && showRemoveAction) {
                StatusBadgePill(
                    label = if (isOwnerView) {
                        "Rejected — will propose removing this item"
                    } else {
                        "Will be removed immediately"
                    },
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer
                )
            } else {
                if (showSlotsSection) {
                    if (chosenMainSlots.isNotEmpty()) {
                        Text(
                            text = "Time slots for this item:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            chosenMainSlots.forEach { slot ->
                                val selected = slot.startTime in addOn.selectedSlotStartTimes
                                FilterChip(
                                    selected = selected,
                                    onClick = { onToggleSlot(slot.startTime) },
                                    label = {
                                        Text(
                                            text = "${slot.startTime}–${slot.endTime}",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    leadingIcon = null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("alter_addon_slot_${addOn.addOnKey}_${slot.startTime}")
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Select main space time slots above to assign slots for this item.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (showPriceSection) {
                    OutlinedTextField(
                        value = addOn.offerText,
                        onValueChange = onOfferChanged,
                        label = { Text("Total Amount ($currency)") },
                        prefix = { Text("$currency ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("alter_addon_offer_${addOn.addOnKey}")
                    )
                }
            }
        }
    }
}
