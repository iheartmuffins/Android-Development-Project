package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AddOnJsonCodec
import com.example.data.model.BookingLifecycleEventEntity
import com.example.data.model.ConfirmedBookingStatus
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.booking.BookingViewModel
import com.example.ui.components.ContactInformationSharingCard
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.ReadOnlyCustomQuestionAnswersCard
import com.example.ui.components.ReadOnlyPeriodAddOnsList
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusUpcoming
import com.example.ui.theme.StatusUpcomingContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BookingSnapshotScreen(
    viewModel: BookingViewModel,
    onNavigateBack: () -> Unit,
    onOpenNegotiationHistory: (proposalId: Long, title: String) -> Unit,
    canManageBookings: Boolean = true,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.bookingDetailUiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showCancelDialog by remember { mutableStateOf(false) }
    var cancelReasonNote by remember { mutableStateOf("") }

    val booking = uiState.booking
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US) }

    BackHandler {
        onNavigateBack()
    }

    Scaffold(
        modifier = modifier.testTag("booking_snapshot_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = booking?.activityName ?: "Reservation Snapshot",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (uiState.isOwnerView) {
                                "OWNER VIEW • Read-Only Agreement Snapshot"
                            } else {
                                "CUSTOMER VIEW • Read-Only Agreement Snapshot"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.isOwnerView) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("booking_snapshot_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to bookings"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_booking_snapshot_title),
                        body = stringResource(R.string.help_booking_snapshot_body),
                        testTag = "booking_snapshot_help_btn"
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        if (booking == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Loading reservation snapshot...", style = MaterialTheme.typography.bodyMedium)
            }
            return@Scaffold
        }

        val (statusBg, statusFg, statusLabel) = confirmedBookingStatusStyle(booking.status)
        val customAnswers = remember(booking.customQuestionAnswersJson) {
            AddOnJsonCodec.parseQuestionAnswers(booking.customQuestionAnswersJson)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Immutable State-Morphing Header
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "IMMUTABLE AGREEMENT • VERSION #${booking.agreedVersionSnapshot}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusBadgePill(label = statusLabel, containerColor = statusBg, contentColor = statusFg)
                            StatusBadgePill(
                                label = "Two-Way Agreement",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }

                        Text(
                            text = "Confirmed on ${dateFormat.format(Date(booking.confirmedAt))}. Agreed terms are locked and cannot be edited; completions or cancellations are logged separately below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Full-width button -> Icon + descriptive words
                        OutlinedButton(
                            onClick = {
                                onOpenNegotiationHistory(
                                    booking.proposalId,
                                    "Negotiation History • ${booking.activityName}"
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("booking_view_negotiation_history_btn")
                        ) {
                            Icon(imageVector = Icons.Default.History, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("View Immutable Negotiation History")
                        }
                    }
                }
            }

            if (uiState.actionError != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusErrorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.actionError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusError,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // 2. Agreed Space & Intended Use Snapshot
            item {
                SectionSurfaceCard(title = "AGREED SPACE & INTENDED USE") {
                    Text(
                        text = booking.spaceNameSnapshot,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (booking.spaceAddressSnapshot.isNotBlank()) {
                        Text(
                            text = booking.spaceAddressSnapshot,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "${booking.activityName} • ${booking.activityType}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = booking.plannedUseDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (booking.expectedAttendees != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Expected attendees: ${booking.expectedAttendees}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (booking.setupNotes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Setup notes: ${booking.setupNotes}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 2b. Immutable Additional Question Answers Snapshot (Read-Only)
            if (customAnswers.isNotEmpty()) {
                item {
                    ReadOnlyCustomQuestionAnswersCard(answers = customAnswers)
                }
            }

            // 3. Agreed Booking Periods Snapshot
            item {
                SectionSurfaceCard(title = "AGREED BOOKING PERIODS (${uiState.periodsSnapshot.size})") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        uiState.periodsSnapshot.forEach { period ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${period.startTime} – ${period.endTime} (${period.slotCount} ${if (period.slotCount == 1) "slot" else "slots"})",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${booking.currency} ${String.format(Locale.US, "%.2f", period.agreedOfferAmount)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (period.attachedAddOns.isNotEmpty()) {
                                ReadOnlyPeriodAddOnsList(
                                    addOns = period.attachedAddOns,
                                    currency = booking.currency
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Total Agreed (${booking.totalBookedMinutes} mins)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${booking.currency} ${String.format(Locale.US, "%.2f", booking.totalAgreedAmount)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 3b. Enable Contact Information Section & Toggle (Owner & Customer)
            item {
                val isOwner = uiState.isOwnerView
                ContactInformationSharingCard(
                    isOwnerView = isOwner,
                    mySharingEnabled = if (isOwner) booking.ownerContactSharingEnabled else booking.customerContactSharingEnabled,
                    otherPartySharingEnabled = if (isOwner) booking.customerContactSharingEnabled else booking.ownerContactSharingEnabled,
                    myName = if (isOwner) booking.ownerContactName else booking.bidderName,
                    myEmail = if (isOwner) booking.ownerContactEmail else booking.bidderEmail,
                    myPhone = if (isOwner) booking.ownerContactPhone else booking.bidderPhone,
                    otherPartyName = if (isOwner) booking.bidderName else booking.ownerContactName,
                    otherPartyEmail = if (isOwner) booking.bidderEmail else booking.ownerContactEmail,
                    otherPartyPhone = if (isOwner) booking.bidderPhone else booking.ownerContactPhone,
                    onToggleSharing = { enabled ->
                        viewModel.toggleBookingContactSharing(enabled) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    onUpdateMyContact = { name, email, phone ->
                        viewModel.updateBookingContactDetails(name, email, phone) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    onFeedbackMessage = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    },
                    testTagPrefix = "booking_contact"
                )
            }

            // 4. Reservation Arrangement & Completion (Reservations-Only v1)
            item {
                SectionSurfaceCard(title = "RESERVATION ARRANGEMENT") {
                    Text(
                        text = "This reservation was confirmed via two-way mutual agreement. Settlement and logistics are arranged directly between the host and customer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (uiState.isOwnerView && booking.status == ConfirmedBookingStatus.RESERVED) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                            onClick = {
                                viewModel.markReservedCompleted { msg ->
                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                }
                            },
                            enabled = !uiState.isBusy,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("booking_mark_reserved_completed_btn")
                        ) {
                            Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mark Reservation Completed")
                        }
                    }
                }
            }

            // 5. Post-Confirmation Actions (Simple Complete-Booking Cancellation)
            if (ConfirmedBookingStatus.isActive(booking.status)) {
                item {
                if (!uiState.isOwnerView || canManageBookings) {
                    SectionSurfaceCard(title = "POST-CONFIRMATION ACTIONS") {
                        Text(
                            text = "Cancelling releases the reserved time slots back to available and logs the cancellation separately without rewriting the agreed snapshot.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = {
                                cancelReasonNote = ""
                                showCancelDialog = true
                            },
                            enabled = !uiState.isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("booking_cancel_complete_btn")
                        ) {
                            Icon(imageVector = Icons.Default.Cancel, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (uiState.isOwnerView) {
                                    "Cancel Reservation (Host-Initiated)"
                                } else {
                                    "Cancel Reservation"
                                }
                            )
                        }
                    }
                }
                }
            }

            // 6. Separate Post-Confirmation Activity & Audit Log
            item {
                SectionSurfaceCard(title = "POST-CONFIRMATION ACTIVITY LOG (${uiState.lifecycleEvents.size})") {
                    if (uiState.lifecycleEvents.isEmpty()) {
                        Text(
                            text = "No post-confirmation events recorded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            uiState.lifecycleEvents.forEach { event ->
                                LifecycleEventRow(
                                    event = event,
                                    dateFormat = dateFormat
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    if (showCancelDialog && booking != null) {
        ReservationCancellationDialog(
            isOwnerView = uiState.isOwnerView,
            reasonNote = cancelReasonNote,
            onReasonChange = { cancelReasonNote = it },
            onDismiss = { showCancelDialog = false },
            onConfirm = {
                showCancelDialog = false
                if (uiState.isOwnerView) {
                    viewModel.cancelBookingAsProvider(cancelReasonNote) { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                } else {
                    viewModel.cancelBookingAsCustomer(cancelReasonNote) { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    }
                }
            }
        )
    }
}

@Composable
private fun LifecycleEventRow(
    event: BookingLifecycleEventEntity,
    dateFormat: SimpleDateFormat
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadgePill(
                    label = event.actor,
                    containerColor = StatusUpcomingContainer,
                    contentColor = StatusUpcoming
                )
                Text(
                    text = dateFormat.format(Date(event.timestamp)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = event.summary,
                style = MaterialTheme.typography.bodySmall
            )
            if (event.reasonNote.isNotBlank()) {
                Text(
                    text = "Note: ${event.reasonNote}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ReservationCancellationDialog(
    isOwnerView: Boolean,
    reasonNote: String,
    onReasonChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isOwnerView) "Cancel Reservation as Host?" else "Cancel Reservation?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isOwnerView) {
                        "This cancels the complete reservation, notifies the customer, and releases the reserved time slots."
                    } else {
                        "This cancels the complete reservation, notifies the host, and releases the reserved time slots."
                    },
                    style = MaterialTheme.typography.bodySmall
                )

                OutlinedTextField(
                    value = reasonNote,
                    onValueChange = onReasonChange,
                    label = { Text("Reason / Note (Optional)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("booking_cancel_reason_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("booking_cancel_confirm_dialog_btn")
            ) {
                Text("Confirm Cancellation")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("booking_cancel_dismiss_dialog_btn")
            ) {
                Text("Keep Reservation")
            }
        }
    )
}
