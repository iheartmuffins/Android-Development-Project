package com.example.data.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Relation

object BidProposalStatus {
    const val PENDING_REVIEW = "PENDING_REVIEW"
    const val COUNTER_BY_OWNER = "COUNTER_BY_OWNER"
    const val COUNTER_BY_CUSTOMER = "COUNTER_BY_CUSTOMER"
    const val TERMS_AGREED = "TERMS_AGREED"
    const val AUTO_REJECTED = "AUTO_REJECTED"
    const val REJECTED = "REJECTED"
    const val CANCELLED = "CANCELLED"
    const val ACCEPTED_AWAITING_PAYMENT = "ACCEPTED_AWAITING_PAYMENT"
    const val ACCEPTED_AWAITING_AGREEMENT = "ACCEPTED_AWAITING_AGREEMENT"
    const val PAID = "PAID"
    const val RESERVED = "RESERVED"

    fun isActiveNegotiation(status: String): Boolean {
        return status == PENDING_REVIEW ||
            status == COUNTER_BY_OWNER ||
            status == COUNTER_BY_CUSTOMER ||
            status == TERMS_AGREED
    }

    fun isConfirmedOrHeld(status: String): Boolean {
        return status == ACCEPTED_AWAITING_PAYMENT ||
            status == ACCEPTED_AWAITING_AGREEMENT ||
            status == PAID ||
            status == RESERVED
    }

    fun isTerminalClosed(status: String): Boolean {
        return status == AUTO_REJECTED ||
            status == REJECTED ||
            status == CANCELLED
    }

    fun isConfirmedBooking(status: String): Boolean {
        return status == PAID || status == RESERVED
    }
}

object NegotiationActor {
    const val OWNER = "OWNER"
    const val CUSTOMER = "CUSTOMER"
    const val SYSTEM = "SYSTEM"
}

object PeriodPendingChangeType {
    const val NONE = "NONE"
    const val ALTER = "ALTER"
    const val REMOVE = "REMOVE"
}

/**
 * Room Entity storing a customer's multi-period booking proposal and its negotiation/gate lifecycle.
 */
@Entity(tableName = "bid_proposals")
data class BidProposalEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val spaceId: Long,
    val spaceNameSnapshot: String,
    val spaceCoverImageUriSnapshot: String? = null,
    val spaceTypeSnapshot: String = "Indoor",
    val bidderName: String = "Alex Rivera",
    val bidderEmail: String = "alex.rivera@example.com",
    val bidderPhone: String = "+1 415 555 0148",
    val ownerContactName: String = "Maya Lin",
    val ownerContactEmail: String = "maya.lin@venuebay.com",
    val ownerContactPhone: String = "+1 415 890 2311",
    val ownerContactSharingEnabled: Boolean = false,
    val customerContactSharingEnabled: Boolean = false,
    val currency: String = "USD",
    val activityName: String,
    val activityType: String,
    val plannedUseDescription: String,
    val expectedAttendees: Int? = null,
    val setupEquipmentNotes: String = "",
    val customQuestionAnswersJson: String = "[]", // Immutable JSON list of CustomQuestionAnswerSnapshot
    val totalStartingPrice: Double,
    val totalOfferAmount: Double,
    val isPlatformPaymentsSnapshot: Boolean = true,
    val paymentGateTimerMinutesSnapshot: Int = 30,
    val refundCutoffDaysSnapshot: Int = 7,
    val status: String = BidProposalStatus.PENDING_REVIEW,
    val currentVersion: Int = 1,
    val awaitingParty: String = NegotiationActor.OWNER,
    val submittedAt: Long = System.currentTimeMillis(),
    val autoRejectAtMillis: Long? = null,
    val gateExpiresAtMillis: Long? = null,
    val confirmedAtMillis: Long? = null,
    val updatedAt: Long = System.currentTimeMillis()
)

/**
 * Room Entity storing one continuous date/time booking period belonging to a BidProposalEntity,
 * plus any unapplied incoming alteration or removal request awaiting the counterparty's staged review.
 */
@Entity(tableName = "bid_periods")
data class BidPeriodEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val proposalId: Long = 0,
    val spaceId: Long,
    val blockKey: String = "",
    val dateIso: String, // YYYY-MM-DD
    val startTime: String, // HH:mm
    val endTime: String, // HH:mm
    val slotStartTimesJson: String, // JSON array of generated slot startTime strings
    val slotCount: Int,
    val startingPricePerSlot: Double,
    val startingPriceSubtotal: Double,
    val offerAmount: Double,
    val minRequiredTotalSnapshot: Double? = null,
    val attachedAddOnsJson: String = "[]", // Immutable JSON list of PeriodAddOnSelection attached to this period
    // Incoming staged change proposed by the counterparty (does not overwrite committed fields until accepted)
    val pendingChangeType: String = PeriodPendingChangeType.NONE,
    val pendingDateIso: String? = null,
    val pendingStartTime: String? = null,
    val pendingEndTime: String? = null,
    val pendingSlotStartTimesJson: String? = null,
    val pendingSlotCount: Int? = null,
    val pendingOfferAmount: Double? = null,
    val pendingProposedBy: String? = null,
    val pendingAddOnChangesJson: String = "[]", // JSON list of PendingAddOnAlteration
    val removedAddOnNoticesJson: String = "[]", // JSON list of RemovedAddOnNotice (read-only notices)
    val isDirectlyRemoved: Boolean = false,
    val removedByActor: String? = null
)

/**
 * Immutable audit log event for per-block and proposal-level negotiation history.
 */
@Entity(tableName = "negotiation_history_events")
data class NegotiationHistoryEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val proposalId: Long,
    val versionNumber: Int,
    val blockKey: String, // Specific period blockKey or "PROPOSAL" for whole-proposal events
    val blockLabel: String,
    val actor: String, // OWNER, CUSTOMER, SYSTEM
    val fieldName: String,
    val oldValue: String,
    val proposedValue: String,
    val outcome: String, // SUBMITTED, PROPOSED, ACCEPTED_APPLIED, REJECTED_KEPT, REMOVED, TERMS_AGREED, GATE_OPENED, CONFIRMED, PROPOSAL_REJECTED, PROPOSAL_CANCELLED
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Room relation pairing a proposal with all of its active booking periods.
 */
data class BidProposalWithPeriods(
    @Embedded val proposal: BidProposalEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "proposalId"
    )
    val periods: List<BidPeriodEntity>
)

/**
 * Room relation pairing a proposal with both its active periods and immutable history timeline.
 */
data class BidProposalFullDetails(
    @Embedded val proposal: BidProposalEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "proposalId"
    )
    val periods: List<BidPeriodEntity>,
    @Relation(
        parentColumn = "id",
        entityColumn = "proposalId"
    )
    val historyEvents: List<NegotiationHistoryEventEntity>
)
