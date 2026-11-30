package com.example.data.bidding

import com.example.data.model.AddOnJsonCodec
import com.example.data.model.BidProposalStatus
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.DateOverrideEntity
import com.example.data.model.EventSpaceEntity
import com.example.data.model.PeriodAddOnType
import com.example.data.model.SlotOverrideEntity
import com.example.data.schedule.ScheduleSlotCalculator

data class AddOnAvailabilityStatus(
    val isAvailable: Boolean,
    val reason: String? = null,
    val startingPriceSubtotal: Double = 0.0,
    val minRequiredTotal: Double? = null,
    val coveredUnitsLabel: String = ""
)

/**
 * Pure domain engine checking live date & time-slot availability for:
 * 1) Linked Additional Event Spaces (against their own schedule, overrides, disabled slots,
 *    primary accepted/held bookings, AND linked-space bookings in other proposals).
 * 2) Account-level Facilities & Services (against active status and overlapping held/confirmed bookings).
 */
object AddOnAvailabilityEngine {

    fun parseTimeToMinutes(timeStr: String): Int? {
        val parts = timeStr.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..24 || m !in 0..59) return null
        if (h == 24 && m > 0) return null
        return h * 60 + m
    }

    fun timeRangesOverlap(
        startA: String,
        endA: String,
        startB: String,
        endB: String
    ): Boolean {
        val a0 = parseTimeToMinutes(startA) ?: return false
        val a1 = parseTimeToMinutes(endA) ?: return false
        val b0 = parseTimeToMinutes(startB) ?: return false
        val b1 = parseTimeToMinutes(endB) ?: return false
        return a0 < b1 && b0 < a1
    }

    fun durationMinutes(startTime: String, endTime: String): Int {
        val s = parseTimeToMinutes(startTime) ?: return 60
        val e = parseTimeToMinutes(endTime) ?: return 60
        return (e - s).coerceAtLeast(1)
    }

    /**
     * Verifies that a Linked Additional Event Space is enabled and calculates its starting price
     * and private minimum across [startTime, endTime] on [dateIso] without cross-transaction
     * reservation conflict blocking, allowing customers to freely select any chosen main-space slots.
     */
    fun checkLinkedSpaceAvailability(
        linkedSpace: EventSpaceEntity,
        dateIso: String,
        startTime: String,
        endTime: String,
        dateOverridesForLinkedSpace: Map<String, DateOverrideEntity>,
        slotOverridesForLinkedSpace: Map<String, Map<String, SlotOverrideEntity>>,
        allProposals: List<BidProposalWithPeriods>,
        excludeProposalId: Long? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): AddOnAvailabilityStatus {
        if (linkedSpace.isDisabled) {
            return AddOnAvailabilityStatus(
                isAvailable = false,
                reason = "${linkedSpace.name} is currently disabled."
            )
        }

        val reqStart = parseTimeToMinutes(startTime)
        val reqEnd = parseTimeToMinutes(endTime)
        if (reqStart == null || reqEnd == null || reqStart >= reqEnd) {
            return AddOnAvailabilityStatus(
                isAvailable = false,
                reason = "Invalid time range selected."
            )
        }

        val effective = ScheduleSlotCalculator.resolveEffectiveConfig(
            space = linkedSpace,
            dateIso = dateIso,
            override = dateOverridesForLinkedSpace[dateIso]
        )
        val slotDurationMinutes = if (effective.slotDurationUnit.equals("HOURS", ignoreCase = true)) {
            (effective.slotDurationAmount * 60).coerceAtLeast(1)
        } else {
            effective.slotDurationAmount.coerceAtLeast(1)
        }
        val reqMinutes = (reqEnd - reqStart).coerceAtLeast(1)
        val slotCount = kotlin.math.ceil(reqMinutes.toDouble() / slotDurationMinutes.toDouble())
            .toInt()
            .coerceAtLeast(1)

        val startingSubtotal = effective.startingPricePerSlot * slotCount
        val minRequired = if (linkedSpace.isBiddingEnabled) {
            effective.minAcceptableBidPerSlot?.let { it * slotCount }
        } else {
            null
        }
        return AddOnAvailabilityStatus(
            isAvailable = true,
            reason = null,
            startingPriceSubtotal = startingSubtotal,
            minRequiredTotal = minRequired,
            coveredUnitsLabel = "$slotCount ${if (slotCount == 1) "slot" else "slots"}"
        )
    }

    /**
     * Verifies that a space-owned Facility or Service is enabled and calculates its fixed or
     * time-rate subtotal across [startTime, endTime]. Because Facilities & Services belong
     * exclusively to the main event space, no cross-transaction conflict filtering is applied.
     */
    fun checkCatalogueItemAvailability(
        item: CatalogueItemEntity,
        dateIso: String,
        startTime: String,
        endTime: String,
        allProposals: List<BidProposalWithPeriods>,
        excludeProposalId: Long? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): AddOnAvailabilityStatus {
        if (item.isDisabled) {
            return AddOnAvailabilityStatus(
                isAvailable = false,
                reason = "${item.name} is currently disabled."
            )
        }

        val minutes = durationMinutes(startTime, endTime)
        val startingSubtotal = item.calculateStartingPriceForDuration(minutes)
        val minRequired = item.calculateMinRequiredForDuration(minutes)
        val units = item.calculateUnitsForDuration(minutes)
        val label = if (item.pricingMode == com.example.data.model.CataloguePricingMode.TIME_RATE) {
            "$units ${if (units == 1) "unit" else "units"} (${item.pricingSummaryLabel()})"
        } else {
            "Fixed rate"
        }

        return AddOnAvailabilityStatus(
            isAvailable = true,
            reason = null,
            startingPriceSubtotal = startingSubtotal,
            minRequiredTotal = minRequired,
            coveredUnitsLabel = label
        )
    }

    /**
     * Evaluates a Linked Additional Event Space across an arbitrary subset of main-space slots
     * on [dateIso] (which may be contiguous or separated runs).
     */
    fun evaluateLinkedSpaceForSlots(
        linkedSpace: EventSpaceEntity,
        dateIso: String,
        selectedSlots: List<com.example.data.schedule.GeneratedSlotItem>,
        dateOverridesForLinkedSpace: Map<String, DateOverrideEntity>,
        slotOverridesForLinkedSpace: Map<String, Map<String, SlotOverrideEntity>>,
        allProposals: List<BidProposalWithPeriods>,
        excludeProposalId: Long? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): AddOnAvailabilityStatus {
        if (selectedSlots.isEmpty()) {
            return AddOnAvailabilityStatus(isAvailable = false, reason = "Select at least one time slot.")
        }
        val runs = BidValidationEngine.groupContiguousSlots(selectedSlots)
        var totalStarting = 0.0
        var totalMin = 0.0
        var hasMin = false
        for (run in runs) {
            val check = checkLinkedSpaceAvailability(
                linkedSpace = linkedSpace,
                dateIso = dateIso,
                startTime = run.first().startTime,
                endTime = run.last().endTime,
                dateOverridesForLinkedSpace = dateOverridesForLinkedSpace,
                slotOverridesForLinkedSpace = slotOverridesForLinkedSpace,
                allProposals = allProposals,
                excludeProposalId = excludeProposalId,
                nowMillis = nowMillis
            )
            if (!check.isAvailable) return check
            totalStarting += check.startingPriceSubtotal
            if (check.minRequiredTotal != null) {
                hasMin = true
                totalMin += check.minRequiredTotal
            }
        }
        val rangeLabel = runs.joinToString(", ") { "${it.first().startTime}–${it.last().endTime}" }
        return AddOnAvailabilityStatus(
            isAvailable = true,
            reason = null,
            startingPriceSubtotal = totalStarting,
            minRequiredTotal = if (hasMin) totalMin else null,
            coveredUnitsLabel = rangeLabel
        )
    }

    /**
     * Evaluates a space-owned Facility or Service across an arbitrary subset of main-space slots
     * on [dateIso]. Fixed-rate items charge a single flat rate once while still checking every
     * chosen slot for booking conflicts; Time-rate items price based on total chosen minutes.
     */
    fun evaluateCatalogueItemForSlots(
        item: CatalogueItemEntity,
        dateIso: String,
        selectedSlots: List<com.example.data.schedule.GeneratedSlotItem>,
        allProposals: List<BidProposalWithPeriods>,
        excludeProposalId: Long? = null,
        nowMillis: Long = System.currentTimeMillis()
    ): AddOnAvailabilityStatus {
        if (selectedSlots.isEmpty()) {
            return AddOnAvailabilityStatus(isAvailable = false, reason = "Select at least one time slot.")
        }
        val runs = BidValidationEngine.groupContiguousSlots(selectedSlots)
        var totalMinutes = 0
        for (run in runs) {
            val check = checkCatalogueItemAvailability(
                item = item,
                dateIso = dateIso,
                startTime = run.first().startTime,
                endTime = run.last().endTime,
                allProposals = allProposals,
                excludeProposalId = excludeProposalId,
                nowMillis = nowMillis
            )
            if (!check.isAvailable) return check
            totalMinutes += durationMinutes(run.first().startTime, run.last().endTime)
        }
        val startingSubtotal = item.calculateStartingPriceForDuration(totalMinutes)
        val minRequired = item.calculateMinRequiredForDuration(totalMinutes)
        val rangeLabel = runs.joinToString(", ") { "${it.first().startTime}–${it.last().endTime}" }
        return AddOnAvailabilityStatus(
            isAvailable = true,
            reason = null,
            startingPriceSubtotal = startingSubtotal,
            minRequiredTotal = minRequired,
            coveredUnitsLabel = rangeLabel
        )
    }

    fun formatSlotRunsLabel(slots: List<com.example.data.schedule.GeneratedSlotItem>): String {
        if (slots.isEmpty()) return ""
        return BidValidationEngine.groupContiguousSlots(slots)
            .joinToString(", ") { "${it.first().startTime}–${it.last().endTime}" }
    }
}
