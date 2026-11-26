package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.booking.BookingPolicyEngine
import com.example.data.model.ConfirmedBookingEntity
import com.example.data.model.ConfirmedBookingStatus
import com.example.data.model.PayoutStageStatus
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.booking.BookingListFilter
import com.example.ui.booking.BookingViewModel
import com.example.ui.components.BidSummaryCard
import com.example.ui.components.HelpTooltipButton
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusUpcoming
import com.example.ui.theme.StatusUpcomingContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import java.util.Locale

fun confirmedBookingStatusStyle(status: String): Triple<Color, Color, String> {
    return when (status) {
        ConfirmedBookingStatus.PAID -> Triple(StatusActiveContainer, StatusActive, "Paid")
        ConfirmedBookingStatus.RESERVED -> Triple(StatusUpcomingContainer, StatusUpcoming, "Reserved")
        ConfirmedBookingStatus.CLAIM_UNDER_REVIEW -> Triple(StatusWarningContainer, StatusWarning, "Claim Under Review")
        ConfirmedBookingStatus.COMPLETED -> Triple(StatusActiveContainer, StatusActive, "Completed")
        ConfirmedBookingStatus.CANCELLED_BY_CUSTOMER -> Triple(StatusDisabledContainer, StatusDisabled, "Cancelled (Customer)")
        ConfirmedBookingStatus.CANCELLED_BY_PROVIDER -> Triple(StatusErrorContainer, StatusError, "Cancelled (Provider)")
        ConfirmedBookingStatus.REFUNDED_UNUSABLE -> Triple(StatusErrorContainer, StatusError, "Refunded (Unusable)")
        else -> Triple(StatusDisabledContainer, StatusDisabled, status)
    }
}

fun payoutStageSummaryLabel(stage: String): String {
    return when (stage) {
        PayoutStageStatus.PENDING_CUTOFF -> "Payout: 0% released (awaiting cutoff confirmation)"
        PayoutStageStatus.STAGE_1_RELEASED -> "Payout: 50% released • 50% held (3-day post-event window)"
        PayoutStageStatus.STAGE_2_HELD_FOR_CLAIM -> "Payout: Stage 2 held pending unusability claim"
        PayoutStageStatus.STAGE_2_RELEASED -> "Payout: 100% released (50% + 50%)"
        PayoutStageStatus.CANCELLED_SETTLED -> "Payout: Settled per cancellation/refund policy"
        else -> "Direct agreement • Settled offline"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookingsListScreen(
    viewModel: BookingViewModel,
    onNavigateBack: () -> Unit,
    onOpenBooking: (Long) -> Unit,
    embeddedInShell: Boolean = false,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.bookingsListUiState.collectAsStateWithLifecycle()

    if (!embeddedInShell) {
        BackHandler {
            onNavigateBack()
        }
    }

    val bodyContent: @Composable (Modifier) -> Unit = { contentModifier ->
        Column(
            modifier = contentModifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(BookingListFilter.entries) { filter ->
                        val count = when (filter) {
                            BookingListFilter.ALL -> uiState.allBookings.size
                            BookingListFilter.RESERVED -> uiState.allBookings.count {
                                it.status == ConfirmedBookingStatus.RESERVED ||
                                    it.status == ConfirmedBookingStatus.PAID
                            }
                            BookingListFilter.CANCELLED -> uiState.allBookings.count {
                                ConfirmedBookingStatus.isCancelledOrRefunded(it.status)
                            }
                            BookingListFilter.COMPLETED -> uiState.allBookings.count {
                                it.status == ConfirmedBookingStatus.COMPLETED
                            }
                        }
                        FilterChip(
                            selected = uiState.selectedFilter == filter,
                            onClick = { viewModel.selectFilter(filter) },
                            label = { Text("${filter.label} ($count)") },
                            modifier = Modifier.testTag("bookings_filter_${filter.name.lowercase(Locale.US)}")
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (uiState.filteredBookings.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.EventAvailable,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (uiState.allBookings.isEmpty()) {
                            "No confirmed bookings yet"
                        } else {
                            "No ${uiState.selectedFilter.label.lowercase(Locale.US)} bookings"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Bookings appear here automatically once a negotiated proposal completes Two-Way Mutual Agreement (Reserved).",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (embeddedInShell) Modifier else Modifier.navigationBarsPadding()),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = uiState.filteredBookings,
                        key = { it.id }
                    ) { booking ->
                        ConfirmedBookingCard(
                            booking = booking,
                            isOwnerView = uiState.isOwnerView,
                            onClick = { onOpenBooking(booking.id) }
                        )
                    }
                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }

    if (embeddedInShell) {
        bodyContent(modifier.testTag("bookings_list_screen"))
    } else {
        Scaffold(
            modifier = modifier.testTag("bookings_list_screen"),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = if (uiState.isOwnerView) "Confirmed Bookings" else "My Bookings",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (uiState.isOwnerView) {
                                    "OWNER / SELLER MODE • Confirmed Records"
                                } else {
                                    "CUSTOMER MODE • Confirmed Bookings"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.isOwnerView) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                fontWeight = FontWeight.Medium
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("bookings_list_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    actions = {
                        HelpTooltipButton(
                            title = stringResource(R.string.help_bookings_list_title),
                            body = stringResource(R.string.help_bookings_list_body),
                            testTag = "bookings_list_help_btn"
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        ) { innerPadding ->
            bodyContent(Modifier.padding(innerPadding))
        }
    }
}

@Composable
private fun ConfirmedBookingCard(
    booking: ConfirmedBookingEntity,
    isOwnerView: Boolean,
    onClick: () -> Unit
) {
    val (statusBg, statusFg, statusLabel) = confirmedBookingStatusStyle(booking.status)
    val periods = BookingPolicyEngine.parsePeriodsSnapshot(booking.agreedPeriodsJson)
    val dateDisplay = if (periods.size > 1) {
        "${ScheduleSlotCalculator.formatFullDateDisplay(booking.firstDateIso)} +${periods.size - 1} more"
    } else {
        ScheduleSlotCalculator.formatFullDateDisplay(booking.firstDateIso)
    }
    val totalHoursDisplay = ScheduleSlotCalculator.formatHoursLabel(booking.totalBookedMinutes)

    val isClaimReview = booking.status == ConfirmedBookingStatus.CLAIM_UNDER_REVIEW
    val alertText = when {
        isClaimReview -> "Unusability refund claim submitted — Stage 2 payout held under review."
        isOwnerView && booking.isPlatformPaymentsSnapshot -> payoutStageSummaryLabel(booking.payoutStage)
        else -> null
    }

    BidSummaryCard(
        venueName = booking.spaceNameSnapshot,
        venueCoverImageUri = booking.spaceCoverImageUriSnapshot,
        venueSpaceType = booking.spaceTypeSnapshot,
        bidderName = booking.bidderName,
        dateDisplay = dateDisplay,
        totalHoursDisplay = "$totalHoursDisplay total",
        currency = booking.currency,
        totalPrice = booking.totalAgreedAmount,
        statusLabel = statusLabel,
        statusContainerColor = statusBg,
        statusContentColor = statusFg,
        highlightBorderColor = if (isClaimReview) StatusWarning else null,
        alertBannerText = alertText,
        alertBannerContainerColor = if (isClaimReview) {
            StatusWarningContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        },
        alertBannerContentColor = if (isClaimReview) {
            StatusWarning
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        onClick = onClick,
        cardTestTag = "confirmed_booking_card_${booking.id}"
    )
}
