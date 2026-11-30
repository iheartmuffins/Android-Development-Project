package com.example.data.booking

import com.example.data.model.AddOnJsonCodec
import com.example.data.model.BidPeriodEntity
import com.example.data.model.BidProposalEntity
import com.example.data.model.BidProposalStatus
import com.example.data.model.BookingLifecycleEventEntity
import com.example.data.model.BookingLifecycleEventType
import com.example.data.model.ConfirmedBookingEntity
import com.example.data.model.ConfirmedBookingStatus
import com.example.data.model.EventSpaceEntity
import com.example.data.model.NegotiationActor
import com.example.data.model.PayoutStageStatus
import com.example.data.model.PeriodAddOnSelection
import com.example.data.schedule.ScheduleSlotCalculator
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.max
import kotlin.math.round

data class BookingPeriodSnapshot(
    val blockKey: String,
    val dateIso: String,
    val startTime: String,
    val endTime: String,
    val slotCount: Int,
    val agreedOfferAmount: Double,
    val attachedAddOns: List<PeriodAddOnSelection> = emptyList()
)

data class CancellationBreakdown(
    val isPlatformPayment: Boolean,
    val isBeforeCutoff: Boolean,
    val cutoffDateIso: String,
    val daysUntilFirstDate: Int,
    val totalAgreedAmount: Double,
    val holdingCostRatePercent: Double,
    val holdingCostAmount: Double,
    val customerRefundAmount: Double,
    val providerPayoutAmount: Double,
    val summaryMessage: String
)

sealed class ClaimValidationResult {
    data class Valid(
        val lostPercentage: Double,
        val fullRefundAmount: Double
    ) : ClaimValidationResult()

    data class Invalid(val message: String) : ClaimValidationResult()
}

/**
 * Pure JVM domain policy engine for Feature 5 (Confirmed Booking Management):
 * - Materializes immutable agreement snapshots from confirmed proposals.
 * - Computes complete-booking cancellation outcomes (pre-cutoff vs. locked post-cutoff 50% less holding costs).
 * - Computes 50% + 50% staged provider payout amounts.
 * - Validates provider-caused unusability claims (>= 20% time lost, space unused, 3-day post-function evidence window).
 */
object BookingPolicyEngine {

    const val POST_CUTOFF_HOLDING_COST_RATE_PERCENT = 5.0
    const val UNUSABILITY_MIN_TIME_LOST_PERCENT = 20.0
    const val EVIDENCE_WINDOW_DAYS = 3

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val periodSnapshotListType = Types.newParameterizedType(
        List::class.java,
        BookingPeriodSnapshot::class.java
    )
    private val periodSnapshotAdapter = moshi.adapter<List<BookingPeriodSnapshot>>(periodSnapshotListType)

    private val stringListType = Types.newParameterizedType(List::class.java, String::class.java)
    private val stringListAdapter = moshi.adapter<List<String>>(stringListType)

    fun serializePeriodsSnapshot(periods: List<BookingPeriodSnapshot>): String {
        return periodSnapshotAdapter.toJson(periods)
    }

    fun parsePeriodsSnapshot(json: String): List<BookingPeriodSnapshot> {
        if (json.isBlank()) return emptyList()
        return try {
            periodSnapshotAdapter.fromJson(json).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializeEvidenceUris(uris: List<String>): String {
        return stringListAdapter.toJson(uris)
    }

    fun parseEvidenceUris(json: String): List<String> {
        if (json.isBlank()) return emptyList()
        return try {
            stringListAdapter.fromJson(json).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun buildConfirmedBookingFromProposal(
        proposal: BidProposalEntity,
        periods: List<BidPeriodEntity>,
        space: EventSpaceEntity?,
        confirmedAtMillis: Long = System.currentTimeMillis()
    ): Pair<ConfirmedBookingEntity, BookingLifecycleEventEntity> {
        val sortedPeriods = periods.filter { !it.isDirectlyRemoved }.sortedBy { it.dateIso }
        val snapshots = sortedPeriods.map { p ->
            BookingPeriodSnapshot(
                blockKey = p.blockKey,
                dateIso = p.dateIso,
                startTime = p.startTime,
                endTime = p.endTime,
                slotCount = p.slotCount,
                agreedOfferAmount = p.offerAmount,
                attachedAddOns = AddOnJsonCodec.parsePeriodAddOns(p.attachedAddOnsJson)
            )
        }

        val totalMinutes = sortedPeriods.sumOf { p ->
            val startMin = parseTimeToMinutes(p.startTime)
            val endMin = parseTimeToMinutes(p.endTime)
            max(0, endMin - startMin)
        }.coerceAtLeast(30)

        val firstDate = sortedPeriods.firstOrNull()?.dateIso ?: todayIso()
        val lastDate = sortedPeriods.lastOrNull()?.dateIso ?: firstDate

        val isPaid = proposal.status == BidProposalStatus.PAID || proposal.isPlatformPaymentsSnapshot
        val initialStatus = if (isPaid) ConfirmedBookingStatus.PAID else ConfirmedBookingStatus.RESERVED
        val initialPayoutStage = if (isPaid) PayoutStageStatus.PENDING_CUTOFF else PayoutStageStatus.NOT_APPLICABLE

        val primaryCoverUri = space?.allImageUris()?.firstOrNull()
            ?: space?.coverImageUri
            ?: proposal.spaceCoverImageUriSnapshot

        val booking = ConfirmedBookingEntity(
            proposalId = proposal.id,
            spaceId = proposal.spaceId,
            spaceNameSnapshot = proposal.spaceNameSnapshot,
            spaceCoverImageUriSnapshot = primaryCoverUri,
            spaceTypeSnapshot = space?.spaceType ?: proposal.spaceTypeSnapshot,
            spaceAddressSnapshot = space?.address.orEmpty(),
            bidderName = proposal.bidderName,
            bidderEmail = proposal.bidderEmail,
            bidderPhone = proposal.bidderPhone,
            ownerContactName = proposal.ownerContactName,
            ownerContactEmail = proposal.ownerContactEmail,
            ownerContactPhone = proposal.ownerContactPhone,
            ownerContactSharingEnabled = proposal.ownerContactSharingEnabled,
            customerContactSharingEnabled = proposal.customerContactSharingEnabled,
            currency = proposal.currency,
            isPlatformPaymentsSnapshot = proposal.isPlatformPaymentsSnapshot,
            refundCutoffDaysSnapshot = proposal.refundCutoffDaysSnapshot,
            agreedVersionSnapshot = proposal.currentVersion,
            activityName = proposal.activityName,
            activityType = proposal.activityType,
            plannedUseDescription = proposal.plannedUseDescription,
            expectedAttendees = proposal.expectedAttendees,
            setupNotes = proposal.setupEquipmentNotes,
            customQuestionAnswersJson = proposal.customQuestionAnswersJson,
            agreedPeriodsJson = serializePeriodsSnapshot(snapshots),
            firstDateIso = firstDate,
            lastDateIso = lastDate,
            totalBookedMinutes = totalMinutes,
            totalAgreedAmount = proposal.totalOfferAmount,
            status = initialStatus,
            payoutStage = initialPayoutStage,
            confirmedAt = confirmedAtMillis,
            updatedAt = confirmedAtMillis
        )

        val confirmSummary = if (isPaid) {
            "Booking confirmed as Paid (Version #${proposal.currentVersion}). Platform payment captured; 50% + 50% staged payout schedule initialized."
        } else {
            "Booking confirmed as Reserved (Version #${proposal.currentVersion}). Direct two-way agreement completed; offline settlement applies."
        }

        val initialEvent = BookingLifecycleEventEntity(
            bookingId = 0L,
            eventType = BookingLifecycleEventType.BOOKING_CONFIRMED,
            actor = NegotiationActor.SYSTEM,
            summary = confirmSummary,
            timestamp = confirmedAtMillis
        )

        return booking to initialEvent
    }

    /**
     * Computes complete-booking voluntary customer cancellation outcome.
     * Locked Rule (Spec F.8): After the refund cutoff, returns 50% of booking payment less applicable
     * holding costs, with the other 50% going to the provider.
     */
    fun calculateCustomerCancellation(
        booking: ConfirmedBookingEntity,
        todayIso: String = todayIso()
    ): CancellationBreakdown {
        val cutoffDateIso = addDaysIso(booking.firstDateIso, -booking.refundCutoffDaysSnapshot)
        val daysUntilFirst = daysBetweenIso(todayIso, booking.firstDateIso)
        val isBeforeCutoff = todayIso <= cutoffDateIso

        if (!booking.isPlatformPaymentsSnapshot) {
            return CancellationBreakdown(
                isPlatformPayment = false,
                isBeforeCutoff = isBeforeCutoff,
                cutoffDateIso = cutoffDateIso,
                daysUntilFirstDate = daysUntilFirst,
                totalAgreedAmount = booking.totalAgreedAmount,
                holdingCostRatePercent = 0.0,
                holdingCostAmount = 0.0,
                customerRefundAmount = 0.0,
                providerPayoutAmount = 0.0,
                summaryMessage = "Direct no-payment reservation will be cancelled and the provider notified. Any money exchanged outside the platform is settled directly between you and the provider."
            )
        }

        val total = booking.totalAgreedAmount
        return if (isBeforeCutoff) {
            CancellationBreakdown(
                isPlatformPayment = true,
                isBeforeCutoff = true,
                cutoffDateIso = cutoffDateIso,
                daysUntilFirstDate = daysUntilFirst,
                totalAgreedAmount = total,
                holdingCostRatePercent = 0.0,
                holdingCostAmount = 0.0,
                customerRefundAmount = roundCurrency(total),
                providerPayoutAmount = 0.0,
                summaryMessage = "Cancelling on or before the refund cutoff (${ScheduleSlotCalculator.formatFullDateDisplay(cutoffDateIso)}) qualifies for a 100% refund of ${booking.currency} ${formatAmount(total)}."
            )
        } else {
            val providerShare = roundCurrency(total * 0.50)
            val grossCustomerShare = roundCurrency(total * 0.50)
            val holdingCost = roundCurrency(total * (POST_CUTOFF_HOLDING_COST_RATE_PERCENT / 100.0))
            val netCustomerRefund = roundCurrency(max(0.0, grossCustomerShare - holdingCost))

            CancellationBreakdown(
                isPlatformPayment = true,
                isBeforeCutoff = false,
                cutoffDateIso = cutoffDateIso,
                daysUntilFirstDate = daysUntilFirst,
                totalAgreedAmount = total,
                holdingCostRatePercent = POST_CUTOFF_HOLDING_COST_RATE_PERCENT,
                holdingCostAmount = holdingCost,
                customerRefundAmount = netCustomerRefund,
                providerPayoutAmount = providerShare,
                summaryMessage = "Post-cutoff cancellation (cutoff was ${ScheduleSlotCalculator.formatFullDateDisplay(cutoffDateIso)}): returns 50% (${booking.currency} ${formatAmount(grossCustomerShare)}) less ${POST_CUTOFF_HOLDING_COST_RATE_PERCENT.toInt()}% holding costs (${booking.currency} ${formatAmount(holdingCost)}) = ${booking.currency} ${formatAmount(netCustomerRefund)} to you, with 50% (${booking.currency} ${formatAmount(providerShare)}) going to the provider."
            )
        }
    }

    fun calculateProviderCancellation(
        booking: ConfirmedBookingEntity,
        todayIso: String = todayIso()
    ): CancellationBreakdown {
        val cutoffDateIso = addDaysIso(booking.firstDateIso, -booking.refundCutoffDaysSnapshot)
        val daysUntilFirst = daysBetweenIso(todayIso, booking.firstDateIso)
        return if (booking.isPlatformPaymentsSnapshot) {
            CancellationBreakdown(
                isPlatformPayment = true,
                isBeforeCutoff = true,
                cutoffDateIso = cutoffDateIso,
                daysUntilFirstDate = daysUntilFirst,
                totalAgreedAmount = booking.totalAgreedAmount,
                holdingCostRatePercent = 0.0,
                holdingCostAmount = 0.0,
                customerRefundAmount = roundCurrency(booking.totalAgreedAmount),
                providerPayoutAmount = 0.0,
                summaryMessage = "Provider-initiated cancellation notifies the customer and issues a 100% full refund of ${booking.currency} ${formatAmount(booking.totalAgreedAmount)}."
            )
        } else {
            CancellationBreakdown(
                isPlatformPayment = false,
                isBeforeCutoff = true,
                cutoffDateIso = cutoffDateIso,
                daysUntilFirstDate = daysUntilFirst,
                totalAgreedAmount = booking.totalAgreedAmount,
                holdingCostRatePercent = 0.0,
                holdingCostAmount = 0.0,
                customerRefundAmount = 0.0,
                providerPayoutAmount = 0.0,
                summaryMessage = "Provider-initiated cancellation ends this no-payment reservation and notifies the customer. Any offline payments are settled directly between the parties."
            )
        }
    }

    fun evidenceDeadlineIso(lastDateIso: String): String {
        return addDaysIso(lastDateIso, EVIDENCE_WINDOW_DAYS)
    }

    fun isWithinEvidenceWindow(
        lastDateIso: String,
        todayIso: String = todayIso()
    ): Boolean {
        val deadline = evidenceDeadlineIso(lastDateIso)
        return todayIso <= deadline
    }

    /**
     * Validates a Customer Space Unusability Claim:
     * - Applies to Paid platform-payment bookings.
     * - Submitted within the 3-day evidence window after the final booking date.
     * - Customer confirms the space was not used.
     * - At least 20% of total booked time was lost due to provider failure.
     */
    fun evaluateUnusabilityClaim(
        booking: ConfirmedBookingEntity,
        minutesLost: Int,
        confirmedSpaceUnused: Boolean,
        providerFailureDescription: String,
        todayIso: String = todayIso()
    ): ClaimValidationResult {
        if (!booking.isPlatformPaymentsSnapshot) {
            return ClaimValidationResult.Invalid(
                "Platform 100% refund claims apply only to online-payment bookings. Direct agreement bookings are settled offline."
            )
        }
        if (booking.status != ConfirmedBookingStatus.PAID) {
            return ClaimValidationResult.Invalid(
                "A space unusability claim can only be submitted for an active Paid booking."
            )
        }
        val deadline = evidenceDeadlineIso(booking.lastDateIso)
        if (todayIso > deadline) {
            return ClaimValidationResult.Invalid(
                "The 3-day evidence window expired on ${ScheduleSlotCalculator.formatFullDateDisplay(deadline)}."
            )
        }
        if (!confirmedSpaceUnused) {
            return ClaimValidationResult.Invalid(
                "You must confirm that the rented space was not used for your event to qualify for a full unusability refund."
            )
        }
        if (minutesLost <= 0) {
            return ClaimValidationResult.Invalid("Enter the number of booked minutes lost due to provider failure.")
        }
        val totalMinutes = booking.totalBookedMinutes.coerceAtLeast(1)
        val lostPercent = round((minutesLost.toDouble() / totalMinutes.toDouble()) * 1000.0) / 10.0
        if (lostPercent < UNUSABILITY_MIN_TIME_LOST_PERCENT) {
            return ClaimValidationResult.Invalid(
                "Time lost is ${String.format(Locale.US, "%.1f", lostPercent)}% ($minutesLost of $totalMinutes mins), which is below the required 20.0% minimum threshold."
            )
        }
        if (providerFailureDescription.isBlank()) {
            return ClaimValidationResult.Invalid(
                "Describe the provider-caused failure that made the space unusable."
            )
        }
        return ClaimValidationResult.Valid(
            lostPercentage = lostPercent.coerceAtMost(100.0),
            fullRefundAmount = roundCurrency(booking.totalAgreedAmount)
        )
    }

    fun todayIso(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Calendar.getInstance().time)
    }

    fun parseTimeToMinutes(hhmm: String): Int {
        val parts = hhmm.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return h * 60 + m
    }

    fun stageHalfAmount(totalAgreedAmount: Double): Double = roundCurrency(totalAgreedAmount * 0.50)

    fun addDaysIso(dateIso: String, deltaDays: Int): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        cal.time = sdf.parse(dateIso) ?: return dateIso
        cal.add(Calendar.DAY_OF_MONTH, deltaDays)
        return sdf.format(cal.time)
    }

    fun daysBetweenIso(fromIso: String, toIso: String): Int {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val d1 = sdf.parse(fromIso)?.time ?: return 0
        val d2 = sdf.parse(toIso)?.time ?: return 0
        return ((d2 - d1) / (24L * 60L * 60L * 1000L)).toInt()
    }

    private fun roundCurrency(value: Double): Double = round(value * 100.0) / 100.0

    private fun formatAmount(value: Double): String = String.format(Locale.US, "%.2f", value)
}
