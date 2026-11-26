package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.bidding.DraftBidPeriod
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.ReadOnlyPeriodAddOnsList
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.StatusBadgePill
import com.example.data.model.PeriodAddOnType
import com.example.ui.customer.CustomerBiddingViewModel
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BidSubmissionScreen(
    viewModel: CustomerBiddingViewModel,
    onNavigateBack: () -> Unit,
    onBidSubmitted: () -> Unit,
    onOpenAddOnSelection: (mode: BidAddOnPickerMode, initialItemKey: String?, initialTabIndex: Int) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.bidSubmissionUiState.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }

    val space = uiState.space
    val effective = uiState.effectiveDayConfig
    val currency = space?.currency ?: "USD"
    val isBidding = space?.isBiddingEnabled ?: true

    BackHandler {
        onNavigateBack()
    }

    Scaffold(
        modifier = modifier.testTag("bid_submission_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = space?.name ?: "Booking Proposal",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isBidding) {
                                "CUSTOMER MODE • Place a Bid"
                            } else {
                                "CUSTOMER MODE • Request Booking"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("bid_form_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to space details"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_bid_submission_title),
                        body = stringResource(R.string.help_bid_submission_body),
                        testTag = "bid_form_help_btn"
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
                // 1/2-width buttons -> Text words ONLY (3-tier Button Labelling Uniformity Rule)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onNavigateBack,
                        enabled = !uiState.isSubmitting,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("bid_form_cancel_btn")
                    ) {
                        Text("Cancel", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { viewModel.submitBidProposal(onBidSubmitted) },
                        enabled = !uiState.isSubmitting && space != null,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("bid_form_submit_btn")
                    ) {
                        Text(
                            text = if (isBidding) {
                                stringResource(R.string.action_submit_bid)
                            } else {
                                stringResource(R.string.action_submit_request)
                            },
                            fontWeight = FontWeight.Bold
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
            if (uiState.submitError != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bid_form_submit_error")
                    ) {
                        Text(
                            text = uiState.submitError!!,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // SECTION 1: Repeatable Booking Periods (Date + Individual Toggleable Slots + Offer)
            item {
                SectionSurfaceCard(title = "1. BOOKING PERIODS & TIME SLOTS") {
                    Text(
                        text = "Pick a date, tap any available time slots to toggle them on or off, then add them to your proposal. Separated slots are automatically grouped into clean blocks.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Read-only Native DatePicker trigger (Pattern 8)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showDatePicker = true }
                            .testTag("bid_date_picker_trigger")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Booking Date",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = uiState.draftDateDisplay.ifBlank { uiState.draftDateIso },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = "Choose booking date",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Live Day Status & Public Starting Rate Banner
                    if (effective != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusBadgePill(
                                label = if (effective.isOpen) {
                                    stringResource(R.string.badge_open)
                                } else {
                                    stringResource(R.string.badge_closed)
                                },
                                containerColor = if (effective.isOpen) StatusActiveContainer else StatusDisabledContainer,
                                contentColor = if (effective.isOpen) StatusActive else StatusDisabled
                            )
                            Text(
                                text = "Starting: $currency ${String.format(Locale.US, "%.2f", effective.startingPricePerSlot)} / ${effective.slotDurationAmount} ${effective.slotDurationUnit.lowercase(Locale.US)}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Generated Tappable Continuous Slot Chips (highlight only, accepted/same-day hidden)
                    if (uiState.slotsForDraftDate.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = uiState.dateUnavailableMessage
                                    ?: "No bookable time slots are available on this date. Pick another date above.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        Text(
                            text = "Tap any time slots to toggle them on or off:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            uiState.slotsForDraftDate.forEach { slot ->
                                val isSelected = slot.startTime in uiState.selectedSlotStartTimes
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { viewModel.onSlotChipTapped(slot.startTime) },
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
                                    modifier = Modifier.testTag("bid_slot_chip_${slot.startTime}")
                                )
                            }
                        }
                    }

                    // Derived Period Summary + Offer Input
                    if (uiState.selectedRangeSummary != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Selected: ${uiState.selectedRangeSummary}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Starting-price subtotal: $currency ${String.format(Locale.US, "%.2f", uiState.selectedStartingSubtotal)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = uiState.draftOfferAmount,
                            onValueChange = { viewModel.updateDraftOfferAmount(it) },
                            enabled = isBidding,
                            label = {
                                Text(
                                    if (isBidding) {
                                        "Your Bid Offer for This Period ($currency)"
                                    } else {
                                        "Fixed Period Rate ($currency)"
                                    }
                                )
                            },
                            prefix = { Text("$currency ") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bid_period_offer_input")
                        )
                    }

                    // Separate Section A: Additional Event Spaces (for current selected slots)
                    if (uiState.hasConfiguredLinkedSpaces) {
                        val savedSpaces = uiState.draftAddOns.filter {
                            it.addOnType == PeriodAddOnType.LINKED_SPACE && it.isEnabledByCustomer
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        BidSavedAddOnsSectionCard(
                            title = "Additional Event Spaces",
                            emptyStateText = "No additional event spaces selected yet.",
                            slotsRequiredText = "Select one or more time slots above to view and add available additional event spaces.",
                            addButtonLabel = "Add Additional Event Space",
                            hasSelectedMainSlots = uiState.selectedSlotStartTimes.isNotEmpty(),
                            savedItems = savedSpaces,
                            onAddClick = {
                                onOpenAddOnSelection(BidAddOnPickerMode.ADDITIONAL_SPACES, null, 0)
                            },
                            onOpenSavedItem = { item ->
                                onOpenAddOnSelection(BidAddOnPickerMode.ADDITIONAL_SPACES, item.key, 1)
                            },
                            onRemoveSavedItem = viewModel::removeDraftAddOnSelection,
                            testTagPrefix = "bid_additional_spaces"
                        )
                    }

                    // Separate Section B: Additional Facilities & Services (space-owned, strict isolation)
                    if (uiState.hasConfiguredFacilities) {
                        val savedFacilities = uiState.draftAddOns.filter {
                            it.addOnType != PeriodAddOnType.LINKED_SPACE && it.isEnabledByCustomer
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        BidSavedAddOnsSectionCard(
                            title = "Additional Facilities & Services",
                            emptyStateText = "No additional facilities or services selected yet.",
                            slotsRequiredText = "Select one or more time slots above to view and add available facilities or services.",
                            addButtonLabel = "Add Facility / Service",
                            hasSelectedMainSlots = uiState.selectedSlotStartTimes.isNotEmpty(),
                            savedItems = savedFacilities,
                            onAddClick = {
                                onOpenAddOnSelection(BidAddOnPickerMode.FACILITIES_AND_SERVICES, null, 0)
                            },
                            onOpenSavedItem = { item ->
                                onOpenAddOnSelection(BidAddOnPickerMode.FACILITIES_AND_SERVICES, item.key, 1)
                            },
                            onRemoveSavedItem = viewModel::removeDraftAddOnSelection,
                            testTagPrefix = "bid_additional_facilities"
                        )
                    }

                    if (uiState.periodError != null) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = uiState.periodError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Full-width button -> Icon + descriptive words
                    Button(
                        onClick = { viewModel.addConfirmedBookingPeriod() },
                        enabled = uiState.selectedSlotStartTimes.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("bid_add_period_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_add_booking_period),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            // SECTION 2: Standalone Read-Only Added Booking Periods Carousel (Bid Creation Only)
            item {
                AddedBookingPeriodsSection(
                    confirmedPeriods = uiState.confirmedPeriods,
                    currency = currency,
                    totalStartingPrice = uiState.totalStartingPrice,
                    totalOfferAmount = uiState.totalOfferAmount,
                    onRemovePeriod = { period ->
                        viewModel.removeConfirmedBookingPeriod(period.dateIso, period.startTime)
                    }
                )
            }

            // SECTION 3: Standard Intended Use / Customer Information (Completed Once)
            item {
                SectionSurfaceCard(title = "3. INTENDED USE & EVENT DETAILS") {
                    Text(
                        text = "Completed once for your entire proposal so the venue owner can evaluate suitability.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = uiState.activityName,
                        onValueChange = { viewModel.updateActivityName(it) },
                        label = { Text("Activity / Event Name *") },
                        placeholder = { Text("e.g., Annual Design Summit") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bid_activity_name_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = uiState.activityType,
                        onValueChange = { viewModel.updateActivityType(it) },
                        label = { Text("Intended Activity / Type *") },
                        placeholder = { Text("e.g., Workshop, Conference, Wedding") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bid_activity_type_input")
                    )

                    if (space != null && space.tags.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            space.tags.take(6).forEach { tag ->
                                FilterChip(
                                    selected = uiState.activityType.equals(tag, ignoreCase = true),
                                    onClick = { viewModel.updateActivityType(tag) },
                                    label = { Text(tag, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = uiState.plannedUseDescription,
                        onValueChange = { viewModel.updatePlannedUseDescription(it) },
                        label = { Text("How You Plan to Use the Space *") },
                        placeholder = { Text("Describe the schedule, layout, catering, or activities planned.") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bid_planned_use_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = uiState.expectedAttendees,
                        onValueChange = { viewModel.updateExpectedAttendees(it) },
                        label = { Text("Expected Attendees (Optional)") },
                        placeholder = { Text("Space capacity: up to ${space?.capacity ?: 50}") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bid_attendees_input")
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = uiState.setupEquipmentNotes,
                        onValueChange = { viewModel.updateSetupEquipmentNotes(it) },
                        label = { Text("Setup, Equipment & Special Requests (Optional)") },
                        placeholder = { Text("e.g., Projector, chairs in theater layout, early load-in") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bid_setup_notes_input")
                    )
                }
            }

            // SECTION 4 (optional): Provider-Defined Additional Questions (Answered Once, Locked After Submission)
            val hasCustomQuestions = uiState.customQuestions.isNotEmpty()
            if (hasCustomQuestions) {
                item {
                    BidCustomQuestionsSection(
                        sectionNumber = 4,
                        questions = uiState.customQuestions,
                        answers = uiState.customQuestionAnswers,
                        onOpenAnswerChanged = viewModel::updateCustomQuestionOpenAnswer,
                        onFixedOptionToggled = viewModel::toggleCustomQuestionFixedOption
                    )
                }
            }

            // Contact Information & Sharing Toggle
            item {
                SectionSurfaceCard(title = "${if (hasCustomQuestions) 5 else 4}. CONTACT INFORMATION") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Enable Contact Information",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Allow direct communication with the venue owner using your personal contact details once both parties enable it.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = uiState.shareContactInfo,
                            onCheckedChange = { viewModel.updateShareContactInfo(it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StatusActive,
                                checkedTrackColor = StatusActiveContainer
                            ),
                            modifier = Modifier
                                .testTag("bid_contact_sharing_toggle")
                                .semantics { contentDescription = "Enable contact information sharing" }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = uiState.bidderName,
                        onValueChange = { viewModel.updateBidderName(it) },
                        label = { Text("Your Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bid_bidder_name_input")
                    )

                    if (uiState.shareContactInfo) {
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = uiState.bidderEmail,
                            onValueChange = { viewModel.updateBidderEmail(it) },
                            label = { Text("Personal Email") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bid_bidder_email_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        OutlinedTextField(
                            value = uiState.bidderPhone,
                            onValueChange = { viewModel.updateBidderPhone(it) },
                            label = { Text("Personal Phone") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("bid_bidder_phone_input")
                        )
                    }
                }
            }

            // Confirmation Path Notice (Reservations-Only v1)
            item {
                SectionSurfaceCard(title = "${if (hasCustomQuestions) 6 else 5}. RESERVATION CONFIRMATION") {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Submitting this proposal does not reserve slots yet. Final confirmation uses the two-way mutual Agree step, and payment is settled directly with the venue owner.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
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
                            viewModel.selectBidDate(fmt.format(Date(millis)))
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

@Composable
private fun AddedBookingPeriodsSection(
    confirmedPeriods: List<DraftBidPeriod>,
    currency: String,
    totalStartingPrice: Double,
    totalOfferAmount: Double,
    onRemovePeriod: (DraftBidPeriod) -> Unit
) {
    val sectionTitle = if (confirmedPeriods.isEmpty()) {
        "2. ADDED BOOKING PERIODS"
    } else {
        "2. ADDED BOOKING PERIODS (${confirmedPeriods.size})"
    }

    SectionSurfaceCard(title = sectionTitle) {
        if (confirmedPeriods.isEmpty()) {
            Text(
                text = "No booking periods added yet. Select a date and toggle one or more time slots above, then tap Add Booking Period.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("added_periods_empty_state")
            )
        } else {
            val pagerState = rememberPagerState(pageCount = { confirmedPeriods.size })
            val carouselScope = rememberCoroutineScope()
            var lastCount by remember { mutableIntStateOf(confirmedPeriods.size) }

            LaunchedEffect(confirmedPeriods.size) {
                if (confirmedPeriods.size > lastCount && confirmedPeriods.isNotEmpty()) {
                    pagerState.animateScrollToPage(confirmedPeriods.lastIndex)
                } else if (pagerState.currentPage >= confirmedPeriods.size && confirmedPeriods.isNotEmpty()) {
                    pagerState.scrollToPage(confirmedPeriods.lastIndex)
                }
                lastCount = confirmedPeriods.size
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("added_periods_carousel")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Carousel Navigation Header: Left arrow | X / N | Right arrow | Remove
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    carouselScope.launch {
                                        pagerState.animateScrollToPage(
                                            (pagerState.currentPage - 1).coerceAtLeast(0)
                                        )
                                    }
                                },
                                enabled = pagerState.currentPage > 0,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("added_periods_carousel_prev_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Previous booking period"
                                )
                            }
                            Text(
                                text = "${pagerState.currentPage + 1} / ${confirmedPeriods.size}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(
                                onClick = {
                                    carouselScope.launch {
                                        pagerState.animateScrollToPage(
                                            (pagerState.currentPage + 1).coerceAtMost(confirmedPeriods.lastIndex)
                                        )
                                    }
                                },
                                enabled = pagerState.currentPage < confirmedPeriods.lastIndex,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("added_periods_carousel_next_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Next booking period"
                                )
                            }
                        }

                        val currentPeriod = confirmedPeriods.getOrNull(pagerState.currentPage)
                        IconButton(
                            onClick = { currentPeriod?.let(onRemovePeriod) },
                            enabled = currentPeriod != null,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("remove_bid_period_${currentPeriod?.dateIso}_${currentPeriod?.startTime}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove this booking period",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    // Single-period read-only HorizontalPager
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxWidth()
                    ) { page ->
                        val period = confirmedPeriods.getOrNull(page) ?: return@HorizontalPager
                        ReadOnlyConfirmedBidPeriodCard(
                            period = period,
                            currency = currency
                        )
                    }

                    if (confirmedPeriods.size > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(confirmedPeriods.size) { idx ->
                                val active = idx == pagerState.currentPage
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 3.dp)
                                        .size(if (active) 8.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (active) {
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

            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Starting-Price Total",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "$currency ${String.format(Locale.US, "%.2f", totalStartingPrice)}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Your Total Proposal Offer",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "$currency ${String.format(Locale.US, "%.2f", totalOfferAmount)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadOnlyConfirmedBidPeriodCard(
    period: DraftBidPeriod,
    currency: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("confirmed_bid_period_${period.dateIso}_${period.startTime}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${period.startTime} – ${period.endTime} (${period.slotCount} ${if (period.slotCount == 1) "slot" else "slots"})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (period.attachedAddOns.isEmpty()) {
                        "Offer: $currency ${String.format(Locale.US, "%.2f", period.offerAmount)}"
                    } else {
                        "Combined Offer: $currency ${String.format(Locale.US, "%.2f", period.combinedOfferTotal)}"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (period.attachedAddOns.isEmpty()) {
                        "Starting: $currency ${String.format(Locale.US, "%.2f", period.startingPriceSubtotal)}"
                    } else {
                        "Space: $currency ${String.format(Locale.US, "%.2f", period.offerAmount)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (period.attachedAddOns.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                ReadOnlyPeriodAddOnsList(
                    addOns = period.attachedAddOns,
                    currency = currency
                )
            }
        }
    }
}
