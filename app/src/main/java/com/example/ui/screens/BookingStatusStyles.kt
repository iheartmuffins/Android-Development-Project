package com.example.ui.screens

import androidx.compose.ui.graphics.Color
import com.example.data.model.BidProposalStatus
import com.example.data.model.ConfirmedBookingStatus
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusNegotiation
import com.example.ui.theme.StatusNegotiationContainer
import com.example.ui.theme.StatusUpcoming
import com.example.ui.theme.StatusUpcomingContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import java.util.Locale

fun proposalStatusStyle(status: String): Triple<Color, Color, String> {
    return when (status) {
        BidProposalStatus.PENDING_REVIEW -> Triple(StatusNegotiationContainer, StatusNegotiation, "Pending Review")
        BidProposalStatus.COUNTER_BY_OWNER -> Triple(StatusUpcomingContainer, StatusUpcoming, "Countered by Owner")
        BidProposalStatus.COUNTER_BY_CUSTOMER -> Triple(StatusNegotiationContainer, StatusNegotiation, "Countered by Customer")
        BidProposalStatus.TERMS_AGREED -> Triple(StatusActiveContainer, StatusActive, "Terms Agreed")
        BidProposalStatus.ACCEPTED_AWAITING_PAYMENT -> Triple(StatusWarningContainer, StatusWarning, "Awaiting Payment")
        BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT -> Triple(StatusUpcomingContainer, StatusUpcoming, "Awaiting Agreement")
        BidProposalStatus.PAID -> Triple(StatusActiveContainer, StatusActive, "Paid")
        BidProposalStatus.RESERVED -> Triple(StatusActiveContainer, StatusActive, "Reserved")
        BidProposalStatus.REJECTED,
        BidProposalStatus.AUTO_REJECTED -> Triple(StatusErrorContainer, StatusError, "Rejected")
        BidProposalStatus.CANCELLED -> Triple(StatusDisabledContainer, StatusDisabled, "Cancelled")
        else -> Triple(StatusNegotiationContainer, StatusNegotiation, status)
    }
}

fun formatRemainingGateCountdown(expiresAtMillis: Long?, nowMillis: Long): String {
    if (expiresAtMillis == null) return "Active"
    val diff = (expiresAtMillis - nowMillis).coerceAtLeast(0L)
    if (diff == 0L) return "Expired"
    val totalSeconds = diff / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02dm %02ds left", minutes, seconds)
}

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
