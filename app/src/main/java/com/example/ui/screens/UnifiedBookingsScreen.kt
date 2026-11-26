package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventNote
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.booking.BookingPolicyEngine
import com.example.data.model.BidProposalStatus
import com.example.data.model.ConfirmedBookingStatus
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.bookings.UnifiedBookingFilter
import com.example.ui.bookings.UnifiedBookingListItem
import com.example.ui.bookings.UnifiedBookingsViewModel
import com.example.ui.components.BidSummaryCard
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusNegotiation
import com.example.ui.theme.StatusNegotiationContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * Unified Bookings screen fusing active Bids and Confirmed Orders into a single deduplicated feed
 * with multi-select checkbox-style filter chips, shared across Owner / Seller View and Customer View.
 */
@Composable
fun UnifiedBookingsScreen(
    viewModel: UnifiedBookingsViewModel,
    isOwnerView: Boolean,
    onOpenProposal: (Long) -> Unit,
    onOpenBooking: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by (if (isOwnerView) viewModel.ownerUiState else viewModel.customerUiState)
        .collectAsStateWithLifecycle()

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(isOwnerView) {
        viewModel.refreshLifecycleTimers()
    }

    LaunchedEffect(uiState.hasPendingAutoRejectTimers, uiState.allItems.size) {
        val hasActiveGateTimers = uiState.allItems.any { item ->
            item is UnifiedBookingListItem.BidItem &&
                (item.effectiveStatus == BidProposalStatus.ACCEPTED_AWAITING_PAYMENT ||
                    item.effectiveStatus == BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT)
        }
        if (uiState.hasPendingAutoRejectTimers || hasActiveGateTimers) {
            while (true) {
                delay(1_000L)
                nowMillis = System.currentTimeMillis()
                viewModel.refreshLifecycleTimers()
            }
        }
    }

    val rolePrefix = if (isOwnerView) "owner" else "customer"

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("${rolePrefix}_unified_bookings_screen")
    ) {
        // Multi-select checkbox-style filter row
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (uiState.selectedFilters.isNotEmpty()) {
                    item(key = "clear_filters") {
                        AssistChip(
                            onClick = { viewModel.clearFilters(isOwnerView) },
                            label = {
                                Text(
                                    text = "Clear (${uiState.selectedFilters.size})",
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Clear selected booking filters",
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            modifier = Modifier.testTag("${rolePrefix}_bookings_clear_filters_chip")
                        )
                    }
                }

                items(
                    items = UnifiedBookingFilter.entries,
                    key = { it.name }
                ) { filter ->
                    val isSelected = filter in uiState.selectedFilters
                    val count = uiState.filterCounts[filter] ?: 0
                    FilterChip(
                        selected = isSelected,
                        onClick = { viewModel.toggleFilter(isOwnerView, filter) },
                        label = {
                            Text(
                                text = "${filter.label} ($count)",
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = isSelected,
                            selectedBorderColor = MaterialTheme.colorScheme.primary,
                            selectedBorderWidth = 1.dp
                        ),
                        modifier = Modifier.testTag(
                            "${rolePrefix}_bookings_filter_${filter.name.lowercase(Locale.US)}"
                        )
                    )
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (uiState.filteredItems.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.EventNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (uiState.allItems.isEmpty()) {
                        if (isOwnerView) "No bookings or incoming bids yet" else "No bookings or bids yet"
                    } else {
                        "No bookings match your selected filters"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = if (uiState.allItems.isEmpty()) {
                        if (isOwnerView) {
                            "Incoming customer proposals, active negotiations, and confirmed Reserved bookings will appear together here."
                        } else {
                            "Your submitted venue bids, counteroffers, and confirmed Reserved bookings will appear together here."
                        }
                    } else {
                        "Try selecting another status filter above or clear your active filters to view all items."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (uiState.selectedFilters.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = { viewModel.clearFilters(isOwnerView) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("${rolePrefix}_bookings_empty_clear_filters_btn")
                    ) {
                        Text("Clear Filters")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = uiState.filteredItems,
                    key = { it.stableKey }
                ) { entry ->
                    when (entry) {
                        is UnifiedBookingListItem.BidItem -> {
                            UnifiedBidEntryCard(
                                entry = entry,
                                isOwnerView = isOwnerView,
                                nowMillis = nowMillis,
                                onClick = { onOpenProposal(entry.item.proposal.id) }
                            )
                        }
                        is UnifiedBookingListItem.ConfirmedItem -> {
                            UnifiedConfirmedEntryCard(
                                entry = entry,
                                isOwnerView = isOwnerView,
                                onClick = { onOpenBooking(entry.booking.id) }
                            )
                        }
                    }
                }
                item { Spacer(modifier = Modifier.height(16.dp)) }
            }
        }
    }
}

@Composable
private fun UnifiedBidEntryCard(
    entry: UnifiedBookingListItem.BidItem,
    isOwnerView: Boolean,
    nowMillis: Long,
    onClick: () -> Unit
) {
    val proposal = entry.item.proposal
    val effectiveStatus = entry.effectiveStatus
    val (statusBg, statusFg, statusLabel) = proposalStatusStyle(effectiveStatus)

    val coverImageUri = entry.space?.allImageUris()?.firstOrNull()
        ?: proposal.spaceCoverImageUriSnapshot
    val spaceType = entry.space?.spaceType ?: proposal.spaceTypeSnapshot

    val firstPeriod = entry.item.periods.minByOrNull { it.dateIso }
    val dateDisplay = if (firstPeriod != null) {
        val extra = if (entry.item.periods.size > 1) " +${entry.item.periods.size - 1} more" else ""
        "${ScheduleSlotCalculator.formatFullDateDisplay(firstPeriod.dateIso)}$extra"
    } else {
        "No dates"
    }
    val totalMinutes = ScheduleSlotCalculator.calculateTotalProposalMinutes(entry.item.periods)
    val totalHoursDisplay = ScheduleSlotCalculator.formatHoursLabel(totalMinutes)

    val needsAction = entry.isNeedsAction(isOwnerView)
    val isRejected = effectiveStatus == BidProposalStatus.REJECTED ||
        effectiveStatus == BidProposalStatus.AUTO_REJECTED
    val isGateOpen = effectiveStatus == BidProposalStatus.ACCEPTED_AWAITING_PAYMENT ||
        effectiveStatus == BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT

    val (alertText, alertBg, alertFg) = when {
        isGateOpen -> {
            val countdown = formatRemainingGateCountdown(proposal.gateExpiresAtMillis, nowMillis)
            val msg = if (isOwnerView) {
                "Agreement invitation open — waiting for customer ($countdown)"
            } else {
                "Action required: Press Agree to confirm ($countdown)"
            }
            Triple(msg, StatusWarningContainer, StatusWarning)
        }
        needsAction && isOwnerView -> {
            val msg = when (effectiveStatus) {
                BidProposalStatus.TERMS_AGREED -> "Terms agreed — ready for Final Review"
                BidProposalStatus.COUNTER_BY_CUSTOMER -> "Customer sent a counteroffer — review changes"
                else -> "Action needed — review incoming proposal"
            }
            Triple(msg, StatusNegotiationContainer, StatusNegotiation)
        }
        needsAction && !isOwnerView -> {
            Triple("Owner sent a counteroffer — tap to review", StatusNegotiationContainer, StatusNegotiation)
        }
        isRejected -> {
            Triple("Your bid has been rejected.", StatusErrorContainer, StatusError)
        }
        else -> Triple(null, MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
    }

    val highlightBorder = when {
        isGateOpen -> StatusWarning
        needsAction -> StatusNegotiation
        else -> null
    }

    BidSummaryCard(
        venueName = proposal.spaceNameSnapshot,
        venueCoverImageUri = coverImageUri,
        venueSpaceType = spaceType,
        bidderName = proposal.bidderName,
        dateDisplay = dateDisplay,
        totalHoursDisplay = "$totalHoursDisplay total",
        currency = proposal.currency,
        totalPrice = proposal.totalOfferAmount,
        statusLabel = statusLabel,
        statusContainerColor = statusBg,
        statusContentColor = statusFg,
        highlightBorderColor = highlightBorder,
        alertBannerText = alertText,
        alertBannerContainerColor = alertBg,
        alertBannerContentColor = alertFg,
        onClick = onClick,
        cardTestTag = "unified_bid_card_${proposal.id}"
    )
}

@Composable
private fun UnifiedConfirmedEntryCard(
    entry: UnifiedBookingListItem.ConfirmedItem,
    isOwnerView: Boolean,
    onClick: () -> Unit
) {
    val booking = entry.booking
    val (statusBg, statusFg, statusLabel) = confirmedBookingStatusStyle(booking.status)
    val coverImageUri = entry.space?.allImageUris()?.firstOrNull()
        ?: booking.spaceCoverImageUriSnapshot
    val spaceType = entry.space?.spaceType ?: booking.spaceTypeSnapshot

    val periods = BookingPolicyEngine.parsePeriodsSnapshot(booking.agreedPeriodsJson)
    val dateDisplay = if (periods.size > 1) {
        "${ScheduleSlotCalculator.formatFullDateDisplay(booking.firstDateIso)} +${periods.size - 1} more"
    } else {
        ScheduleSlotCalculator.formatFullDateDisplay(booking.firstDateIso)
    }
    val totalHoursDisplay = ScheduleSlotCalculator.formatHoursLabel(booking.totalBookedMinutes)

    BidSummaryCard(
        venueName = booking.spaceNameSnapshot,
        venueCoverImageUri = coverImageUri,
        venueSpaceType = spaceType,
        bidderName = booking.bidderName,
        dateDisplay = dateDisplay,
        totalHoursDisplay = "$totalHoursDisplay total",
        currency = booking.currency,
        totalPrice = booking.totalAgreedAmount,
        statusLabel = statusLabel,
        statusContainerColor = statusBg,
        statusContentColor = statusFg,
        highlightBorderColor = null,
        alertBannerText = null,
        alertBannerContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
        alertBannerContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        onClick = onClick,
        cardTestTag = "unified_booking_card_${booking.id}"
    )
}
