package com.example.data.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

object ConfirmedBookingStatus {
    const val PAID = "PAID"
    const val RESERVED = "RESERVED"
    const val CLAIM_UNDER_REVIEW = "CLAIM_UNDER_REVIEW"
    const val COMPLETED = "COMPLETED"
    const val CANCELLED_BY_CUSTOMER = "CANCELLED_BY_CUSTOMER"
    const val CANCELLED_BY_PROVIDER = "CANCELLED_BY_PROVIDER"
    const val REFUNDED_UNUSABLE = "REFUNDED_UNUSABLE"

    fun isActive(status: String): Boolean =
        status == PAID || status == RESERVED || status == CLAIM_UNDER_REVIEW

    fun isCancelledOrRefunded(status: String): Boolean =
        status == CANCELLED_BY_CUSTOMER || status == CANCELLED_BY_PROVIDER || status == REFUNDED_UNUSABLE
}

object PayoutStageStatus {
    const val NOT_APPLICABLE = "NOT_APPLICABLE" // No-payment RESERVED booking
    const val PENDING_CUTOFF = "PENDING_CUTOFF" // 0% released; waiting for Owner availability confirmation at refund cutoff
    const val STAGE_1_RELEASED = "STAGE_1_RELEASED" // 50% released; remaining 50% held until 3-day post-function window elapses
    const val STAGE_2_HELD_FOR_CLAIM = "STAGE_2_HELD_FOR_CLAIM" // Stage 2 held while customer unusability claim is under review
    const val STAGE_2_RELEASED = "STAGE_2_RELEASED" // 100% released (50% + 50%)
    const val CANCELLED_SETTLED = "CANCELLED_SETTLED" // Settled via cancellation/refund policy
}

object BookingLifecycleEventType {
    const val BOOKING_CONFIRMED = "BOOKING_CONFIRMED"
    const val AVAILABILITY_CONFIRMED_STAGE_1 = "AVAILABILITY_CONFIRMED_STAGE_1"
    const val STAGE_2_PAYOUT_RELEASED = "STAGE_2_PAYOUT_RELEASED"
    const val BOOKING_COMPLETED = "BOOKING_COMPLETED"
    const val CUSTOMER_CANCELLED = "CUSTOMER_CANCELLED"
    const val PROVIDER_CANCELLED = "PROVIDER_CANCELLED"
    const val UNUSABILITY_CLAIM_SUBMITTED = "UNUSABILITY_CLAIM_SUBMITTED"
    const val UNUSABILITY_CLAIM_APPROVED = "UNUSABILITY_CLAIM_APPROVED"
}

object UnusabilityClaimStatus {
    const val SUBMITTED = "SUBMITTED"
    const val APPROVED_FULL_REFUND = "APPROVED_FULL_REFUND"
}

/**
 * Immutable confirmed booking agreement snapshot handed over from Bid Management
 * once payment succeeds (PAID) or two-way agreement completes (RESERVED).
 *
 * The agreed terms (agreedPeriodsJson, totalAgreedAmount, agreedVersionSnapshot, intended use)
 * are never overwritten by post-confirmation cancellations, refunds, or claims.
 */
@Entity(
    tableName = "confirmed_bookings",
    indices = [Index(value = ["proposalId"], unique = true)]
)
data class ConfirmedBookingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val proposalId: Long,
    val spaceId: Long,
    val spaceNameSnapshot: String,
    val spaceCoverImageUriSnapshot: String? = null,
    val spaceTypeSnapshot: String = "Indoor",
    val spaceAddressSnapshot: String = "",
    val bidderName: String = "Alex Rivera",
    val bidderEmail: String = "alex.rivera@example.com",
    val bidderPhone: String = "+1 415 555 0148",
    val ownerContactName: String = "Maya Lin",
    val ownerContactEmail: String = "maya.lin@venuebay.com",
    val ownerContactPhone: String = "+1 415 890 2311",
    val ownerContactSharingEnabled: Boolean = false,
    val customerContactSharingEnabled: Boolean = false,
    val currency: String = "USD",
    val isPlatformPaymentsSnapshot: Boolean = true,
    val refundCutoffDaysSnapshot: Int = 7,
    val agreedVersionSnapshot: Int = 1,
    val activityName: String,
    val activityType: String,
    val plannedUseDescription: String,
    val expectedAttendees: Int? = null,
    val setupNotes: String = "",
    val customQuestionAnswersJson: String = "[]", // Immutable JSON list of CustomQuestionAnswerSnapshot
    val agreedPeriodsJson: String, // Immutable JSON array of BookingPeriodSnapshot
    val firstDateIso: String, // YYYY-MM-DD earliest booked date
    val lastDateIso: String, // YYYY-MM-DD latest booked date
    val totalBookedMinutes: Int,
    val totalAgreedAmount: Double,
    val status: String = ConfirmedBookingStatus.PAID,
    val payoutStage: String = PayoutStageStatus.PENDING_CUTOFF,
    val providerAvailabilityConfirmedAt: Long? = null,
    val stage1ReleasedAmount: Double = 0.0,
    val stage2ReleasedAmount: Double = 0.0,
    val confirmedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Separate post-confirmation audit record for payouts, cancellations, refunds, and claims.
 * Strictly separated from NegotiationHistoryEventEntity so accepted negotiation history is never altered.
 */
@Entity(tableName = "booking_lifecycle_events")
data class BookingLifecycleEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val bookingId: Long,
    val eventType: String,
    val actor: String, // OWNER, CUSTOMER, SYSTEM
    val summary: String,
    val customerRefundAmount: Double? = null,
    val providerPayoutAmount: Double? = null,
    val holdingCostAmount: Double? = null,
    val reasonNote: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Customer space unusability claim (provider failure causing >=20% booked time lost + space unused,
 * submitted within 3 days after the final booking date).
 */
@Entity(tableName = "unusability_claims")
data class UnusabilityClaimEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val bookingId: Long,
    val minutesLost: Int,
    val lostPercentage: Double,
    val confirmedSpaceUnused: Boolean,
    val providerFailureDescription: String,
    val evidenceImageUrisJson: String = "[]",
    val claimedRefundAmount: Double,
    val status: String = UnusabilityClaimStatus.SUBMITTED,
    val submittedAt: Long = System.currentTimeMillis()
)

data class ConfirmedBookingFullDetails(
    @Embedded val booking: ConfirmedBookingEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "bookingId"
    )
    val lifecycleEvents: List<BookingLifecycleEventEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "bookingId"
    )
    val claims: List<UnusabilityClaimEntity>
)
