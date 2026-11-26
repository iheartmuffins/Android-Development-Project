package com.example.data.bidding

import com.example.data.model.AddOnJsonCodec
import com.example.data.model.BidPeriodEntity
import com.example.data.model.BidProposalEntity
import com.example.data.model.BidProposalStatus
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.DateOverrideEntity
import com.example.data.model.EventSpaceEntity
import com.example.data.model.NegotiationActor
import com.example.data.model.NegotiationHistoryEventEntity
import com.example.data.model.PeriodAddOnType
import com.example.data.model.PeriodPendingChangeType
import com.example.data.model.SlotOverrideEntity
import com.example.data.schedule.ScheduleSlotCalculator
import java.util.Locale

enum class IncomingDecision {
    UNDECIDED,
    ACCEPT,
    REJECT
}

/**
 * Local draft response staged by the currently reviewing party for a single booking-period block.
 * Active proposal values remain untouched until submitNegotiationRound() commits a new version.
 */
data class StagedBlockResponse(
    val incomingDecision: IncomingDecision = IncomingDecision.UNDECIDED,
    val counterChangeType: String = PeriodPendingChangeType.NONE, // NONE, ALTER, REMOVE
    val counterDateIso: String? = null,
    val counterStartTime: String? = null,
    val counterEndTime: String? = null,
    val counterSlotStartTimes: List<String> = emptyList(),
    val counterOfferAmount: Double? = null
)

sealed class NegotiationRoundResult {
    data class Success(
        val updatedProposal: BidProposalEntity,
        val updatedPeriods: List<BidPeriodEntity>,
        val historyEvents: List<NegotiationHistoryEventEntity>
    ) : NegotiationRoundResult()

    data class Invalid(val message: String) : NegotiationRoundResult()
}

sealed class GateExclusivityResult {
    object Clear : GateExclusivityResult()
    data class Blocked(val reason: String) : GateExclusivityResult()
}

/**
 * Pure domain engine implementing VenueOps's staged negotiation rules:
 * - Incoming alterations and removal requests are staged locally (Accept / Reject)
 *   and applied only when a new immutable version is submitted.
 * - Accepting a removal removes the block in the new version while keeping immutable history.
 * - Rejecting a removal retains the block; rejecting an alteration retains the prior value.
 * - Counter-alterations to Date/Time are revalidated against live slot availability.
 * - Gate exclusivity prevents overlapping active holds/reservations on the same slots.
 */
object NegotiationEngine {

    fun hasIncomingPendingChange(period: BidPeriodEntity, currentActor: String): Boolean {
        return period.pendingChangeType != PeriodPendingChangeType.NONE &&
            period.pendingProposedBy != null &&
            period.pendingProposedBy != currentActor
    }

    fun applyNegotiationRound(
        proposal: BidProposalEntity,
        periods: List<BidPeriodEntity>,
        space: EventSpaceEntity,
        actor: String, // NegotiationActor.OWNER or NegotiationActor.CUSTOMER
        stagedByBlockKey: Map<String, StagedBlockResponse>,
        dateOverridesByDate: Map<String, DateOverrideEntity>,
        slotOverridesByDate: Map<String, Map<String, SlotOverrideEntity>>,
        otherProposalsForSpace: List<BidProposalWithPeriods> = emptyList(),
        allSpacesById: Map<Long, EventSpaceEntity> = emptyMap(),
        allCatalogueById: Map<Long, CatalogueItemEntity> = emptyMap(),
        allDateOverridesBySpace: Map<Long, Map<String, DateOverrideEntity>> = emptyMap(),
        allSlotOverridesBySpace: Map<Long, Map<String, Map<String, SlotOverrideEntity>>> = emptyMap(),
        allProposals: List<BidProposalWithPeriods> = otherProposalsForSpace,
        nowMillis: Long = System.currentTimeMillis()
    ): NegotiationRoundResult {
        if (!BidProposalStatus.isActiveNegotiation(proposal.status)) {
            return NegotiationRoundResult.Invalid("This proposal is no longer in active negotiation.")
        }
        if (proposal.awaitingParty != actor && proposal.status != BidProposalStatus.TERMS_AGREED) {
            return NegotiationRoundResult.Invalid("Waiting for the other party to respond first.")
        }

        val nextVersion = proposal.currentVersion + 1
        val resultingPeriods = mutableListOf<BidPeriodEntity>()
        val events = mutableListOf<NegotiationHistoryEventEntity>()
        val activeSlotProposals = BidValidationEngine.buildOwnerSlotProposalIndex(
            proposals = otherProposalsForSpace.filter { it.proposal.id != proposal.id },
            nowMillis = nowMillis
        )

        var anyNewCounterProposed = false
        var anyIncomingRejected = false

        for (period in periods) {
            val staged = stagedByBlockKey[period.blockKey] ?: StagedBlockResponse()
            val hasIncoming = hasIncomingPendingChange(period, actor)
            val blockLabel = "${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} (${period.startTime}–${period.endTime})"

            if (hasIncoming && staged.incomingDecision == IncomingDecision.UNDECIDED) {
                return NegotiationRoundResult.Invalid(
                    "Please Accept or Reject the proposed change on $blockLabel before sending your response."
                )
            }

            // 1. Resolve incoming REMOVE request
            if (hasIncoming && period.pendingChangeType == PeriodPendingChangeType.REMOVE) {
                if (staged.incomingDecision == IncomingDecision.ACCEPT) {
                    events.add(
                        NegotiationHistoryEventEntity(
                            proposalId = proposal.id,
                            versionNumber = nextVersion,
                            blockKey = period.blockKey,
                            blockLabel = blockLabel,
                            actor = actor,
                            fieldName = "Booking Period Block",
                            oldValue = "${period.dateIso} ${period.startTime}–${period.endTime}",
                            proposedValue = "Remove period",
                            outcome = "REMOVED",
                            timestamp = nowMillis
                        )
                    )
                    continue // Block is omitted from the active proposal in the new version
                } else {
                    anyIncomingRejected = true
                    events.add(
                        NegotiationHistoryEventEntity(
                            proposalId = proposal.id,
                            versionNumber = nextVersion,
                            blockKey = period.blockKey,
                            blockLabel = blockLabel,
                            actor = actor,
                            fieldName = "Booking Period Block",
                            oldValue = "${period.dateIso} ${period.startTime}–${period.endTime}",
                            proposedValue = "Remove period",
                            outcome = "REJECTED_KEPT",
                            timestamp = nowMillis
                        )
                    )
                }
            }

            // 2. Resolve incoming ALTER request
            var workingPeriod = period.copy(
                pendingChangeType = PeriodPendingChangeType.NONE,
                pendingDateIso = null,
                pendingStartTime = null,
                pendingEndTime = null,
                pendingSlotStartTimesJson = null,
                pendingSlotCount = null,
                pendingOfferAmount = null,
                pendingProposedBy = null
            )

            if (hasIncoming && period.pendingChangeType == PeriodPendingChangeType.ALTER) {
                val proposedSummary = formatPeriodSummary(
                    dateIso = period.pendingDateIso ?: period.dateIso,
                    startTime = period.pendingStartTime ?: period.startTime,
                    endTime = period.pendingEndTime ?: period.endTime,
                    offer = period.pendingOfferAmount ?: period.offerAmount,
                    currency = proposal.currency
                )
                val oldSummary = formatPeriodSummary(
                    dateIso = period.dateIso,
                    startTime = period.startTime,
                    endTime = period.endTime,
                    offer = period.offerAmount,
                    currency = proposal.currency
                )

                if (staged.incomingDecision == IncomingDecision.ACCEPT) {
                    val newDate = period.pendingDateIso ?: period.dateIso
                    val newStart = period.pendingStartTime ?: period.startTime
                    val newEnd = period.pendingEndTime ?: period.endTime
                    val newSlotsJson = period.pendingSlotStartTimesJson ?: period.slotStartTimesJson
                    val newSlots = BidValidationEngine.parseSlotStartTimes(newSlotsJson)
                    val newOffer = period.pendingOfferAmount ?: period.offerAmount

                    val dayConfig = ScheduleSlotCalculator.resolveEffectiveConfig(
                        space = space,
                        dateIso = newDate,
                        override = dateOverridesByDate[newDate]
                    )
                    val subtotal = dayConfig.startingPricePerSlot * newSlots.size

                    workingPeriod = workingPeriod.copy(
                        dateIso = newDate,
                        startTime = newStart,
                        endTime = newEnd,
                        slotStartTimesJson = newSlotsJson,
                        slotCount = newSlots.size,
                        startingPricePerSlot = dayConfig.startingPricePerSlot,
                        startingPriceSubtotal = subtotal,
                        offerAmount = newOffer
                    )

                    events.add(
                        NegotiationHistoryEventEntity(
                            proposalId = proposal.id,
                            versionNumber = nextVersion,
                            blockKey = period.blockKey,
                            blockLabel = blockLabel,
                            actor = actor,
                            fieldName = "Date / Time / Price",
                            oldValue = oldSummary,
                            proposedValue = proposedSummary,
                            outcome = "ACCEPTED_APPLIED",
                            timestamp = nowMillis
                        )
                    )
                } else {
                    anyIncomingRejected = true
                    events.add(
                        NegotiationHistoryEventEntity(
                            proposalId = proposal.id,
                            versionNumber = nextVersion,
                            blockKey = period.blockKey,
                            blockLabel = blockLabel,
                            actor = actor,
                            fieldName = "Date / Time / Price",
                            oldValue = oldSummary,
                            proposedValue = proposedSummary,
                            outcome = "REJECTED_KEPT",
                            timestamp = nowMillis
                        )
                    )
                }
            }

            // 3. Attach any NEW counter-alteration or counter-removal proposed by current actor
            when (staged.counterChangeType) {
                PeriodPendingChangeType.REMOVE -> {
                    anyNewCounterProposed = true
                    workingPeriod = workingPeriod.copy(
                        pendingChangeType = PeriodPendingChangeType.REMOVE,
                        pendingProposedBy = actor
                    )
                    events.add(
                        NegotiationHistoryEventEntity(
                            proposalId = proposal.id,
                            versionNumber = nextVersion,
                            blockKey = period.blockKey,
                            blockLabel = blockLabel,
                            actor = actor,
                            fieldName = "Booking Period Block",
                            oldValue = "${workingPeriod.dateIso} ${workingPeriod.startTime}–${workingPeriod.endTime}",
                            proposedValue = "Proposed removal",
                            outcome = "PROPOSED",
                            timestamp = nowMillis
                        )
                    )
                }
                PeriodPendingChangeType.ALTER -> {
                    val targetDate = staged.counterDateIso ?: workingPeriod.dateIso
                    val targetSlots = staged.counterSlotStartTimes.ifEmpty {
                        BidValidationEngine.parseSlotStartTimes(workingPeriod.slotStartTimesJson)
                    }
                    val targetOffer = staged.counterOfferAmount ?: workingPeriod.offerAmount

                    if (targetOffer <= 0.0) {
                        return NegotiationRoundResult.Invalid("Proposed bid offer must be greater than zero.")
                    }

                    // Validate proposed date/time against live space schedule
                    val dateConfig = ScheduleSlotCalculator.resolveEffectiveConfig(
                        space = space,
                        dateIso = targetDate,
                        override = dateOverridesByDate[targetDate]
                    )
                    if (!dateConfig.isOpen) {
                        return NegotiationRoundResult.Invalid(
                            "${ScheduleSlotCalculator.formatFullDateDisplay(targetDate)} is closed."
                        )
                    }
                    val liveSlots = ScheduleSlotCalculator.generateSlotsForDay(
                        config = dateConfig,
                        slotOverrides = slotOverridesByDate[targetDate].orEmpty(),
                        slotProposalsByStartTime = activeSlotProposals[targetDate].orEmpty()
                    ).associateBy { it.startTime }

                    val matched = targetSlots.map { start ->
                        val slot = liveSlots[start]
                            ?: return NegotiationRoundResult.Invalid("Selected slots on $targetDate are unavailable.")
                        if (!slot.isEnabled || !slot.canToggleOff) {
                            return NegotiationRoundResult.Invalid("Slot ${slot.startTime}–${slot.endTime} on $targetDate is disabled or held.")
                        }
                        slot
                    }.sortedBy { it.startTime }

                    if (matched.isEmpty()) {
                        return NegotiationRoundResult.Invalid("Select at least one open slot for the altered period.")
                    }
                    for (i in 0 until matched.size - 1) {
                        if (matched[i].endTime != matched[i + 1].startTime) {
                            return NegotiationRoundResult.Invalid("Altered slots on $targetDate must form a continuous period.")
                        }
                    }

                    val newStart = matched.first().startTime
                    val newEnd = matched.last().endTime

                    // Automatically re-check any attached add-ons against the proposed new date & time range
                    val attachedAddOns = AddOnJsonCodec.parsePeriodAddOns(workingPeriod.attachedAddOnsJson)
                    for (addOn in attachedAddOns) {
                        if (addOn.addOnType == PeriodAddOnType.LINKED_SPACE) {
                            val linked = allSpacesById[addOn.targetId]
                            if (linked != null) {
                                val check = AddOnAvailabilityEngine.checkLinkedSpaceAvailability(
                                    linkedSpace = linked,
                                    dateIso = targetDate,
                                    startTime = newStart,
                                    endTime = newEnd,
                                    dateOverridesForLinkedSpace = allDateOverridesBySpace[linked.id].orEmpty(),
                                    slotOverridesForLinkedSpace = allSlotOverridesBySpace[linked.id].orEmpty(),
                                    allProposals = allProposals,
                                    excludeProposalId = proposal.id,
                                    nowMillis = nowMillis
                                )
                                if (!check.isAvailable) {
                                    return NegotiationRoundResult.Invalid(
                                        "Cannot alter period to $targetDate $newStart–$newEnd: ${check.reason ?: "${addOn.nameSnapshot} is unavailable."}"
                                    )
                                }
                            }
                        } else {
                            val catItem = allCatalogueById[addOn.targetId]
                            if (catItem != null) {
                                val check = AddOnAvailabilityEngine.checkCatalogueItemAvailability(
                                    item = catItem,
                                    dateIso = targetDate,
                                    startTime = newStart,
                                    endTime = newEnd,
                                    allProposals = allProposals,
                                    excludeProposalId = proposal.id,
                                    nowMillis = nowMillis
                                )
                                if (!check.isAvailable) {
                                    return NegotiationRoundResult.Invalid(
                                        "Cannot alter period to $targetDate $newStart–$newEnd: ${check.reason ?: "${addOn.nameSnapshot} is unavailable."}"
                                    )
                                }
                            }
                        }
                    }

                    val oldSummary = formatPeriodSummary(
                        workingPeriod.dateIso,
                        workingPeriod.startTime,
                        workingPeriod.endTime,
                        workingPeriod.offerAmount,
                        proposal.currency
                    )
                    val newSummary = formatPeriodSummary(
                        targetDate,
                        newStart,
                        newEnd,
                        targetOffer,
                        proposal.currency
                    )

                    anyNewCounterProposed = true
                    workingPeriod = workingPeriod.copy(
                        pendingChangeType = PeriodPendingChangeType.ALTER,
                        pendingDateIso = targetDate,
                        pendingStartTime = newStart,
                        pendingEndTime = newEnd,
                        pendingSlotStartTimesJson = BidValidationEngine.serializeSlotStartTimes(matched.map { it.startTime }),
                        pendingSlotCount = matched.size,
                        pendingOfferAmount = targetOffer,
                        pendingProposedBy = actor
                    )
                    events.add(
                        NegotiationHistoryEventEntity(
                            proposalId = proposal.id,
                            versionNumber = nextVersion,
                            blockKey = period.blockKey,
                            blockLabel = blockLabel,
                            actor = actor,
                            fieldName = "Date / Time / Price",
                            oldValue = oldSummary,
                            proposedValue = newSummary,
                            outcome = "PROPOSED",
                            timestamp = nowMillis
                        )
                    )
                }
            }

            resultingPeriods.add(workingPeriod)
        }

        if (resultingPeriods.isEmpty()) {
            return NegotiationRoundResult.Invalid(
                "A proposal must keep at least one booking period. Use Reject Bid or Cancel Bid to end the entire proposal."
            )
        }

        // Prevent proposing removal of every single remaining period
        if (resultingPeriods.all { it.pendingChangeType == PeriodPendingChangeType.REMOVE }) {
            return NegotiationRoundResult.Invalid(
                "Cannot propose removing every booking period. Reject or Cancel the whole proposal instead."
            )
        }

        // Prevent duplicate / overlapping slots across active committed periods on the same date
        val seenActiveSlots = mutableSetOf<String>()
        for (period in resultingPeriods) {
            val starts = BidValidationEngine.parseSlotStartTimes(period.slotStartTimesJson)
            for (slotStart in starts) {
                val key = "${period.dateIso}|$slotStart"
                if (!seenActiveSlots.add(key)) {
                    return NegotiationRoundResult.Invalid(
                        "Time slot $slotStart on ${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} is duplicated across two booking periods."
                    )
                }
            }
        }

        val otherParty = if (actor == NegotiationActor.OWNER) NegotiationActor.CUSTOMER else NegotiationActor.OWNER

        val (nextStatus, nextAwaitingParty) = when {
            anyNewCounterProposed || anyIncomingRejected -> {
                val counterStatus = if (actor == NegotiationActor.OWNER) {
                    BidProposalStatus.COUNTER_BY_OWNER
                } else {
                    BidProposalStatus.COUNTER_BY_CUSTOMER
                }
                counterStatus to otherParty
            }
            else -> {
                // Zero new counter-changes and all incoming changes accepted -> Terms mutually agreed!
                events.add(
                    NegotiationHistoryEventEntity(
                        proposalId = proposal.id,
                        versionNumber = nextVersion,
                        blockKey = "PROPOSAL",
                        blockLabel = "Complete Proposal",
                        actor = actor,
                        fieldName = "All Negotiable Terms",
                        oldValue = "Under Negotiation",
                        proposedValue = "Version #$nextVersion Accepted",
                        outcome = "TERMS_AGREED",
                        timestamp = nowMillis
                    )
                )
                // Always return agreed terms to Owner so Owner opens Payment Gate or sends Agreement Invitation
                BidProposalStatus.TERMS_AGREED to NegotiationActor.OWNER
            }
        }

        val updatedProposal = proposal.copy(
            currentVersion = nextVersion,
            status = nextStatus,
            awaitingParty = nextAwaitingParty,
            totalStartingPrice = resultingPeriods.sumOf { p ->
                p.startingPriceSubtotal + AddOnJsonCodec.parsePeriodAddOns(p.attachedAddOnsJson).sumOf { it.startingPriceSubtotal }
            },
            totalOfferAmount = resultingPeriods.sumOf { p ->
                p.offerAmount + AddOnJsonCodec.parsePeriodAddOns(p.attachedAddOnsJson).sumOf { it.offerAmount }
            },
            updatedAt = nowMillis
        )

        return NegotiationRoundResult.Success(
            updatedProposal = updatedProposal,
            updatedPeriods = resultingPeriods,
            historyEvents = events
        )
    }

    /**
     * Enforces slot exclusivity before opening a Payment Gate or Agreement Invitation:
     * no other active gate hold or confirmed booking on the same space may share any requested slot.
     */
    fun checkGateExclusivity(
        proposal: BidProposalEntity,
        periods: List<BidPeriodEntity>,
        allProposalsForSpace: List<BidProposalWithPeriods>,
        nowMillis: Long = System.currentTimeMillis()
    ): GateExclusivityResult {
        val targetSlotKeys = periods.flatMap { p ->
            BidValidationEngine.parseSlotStartTimes(p.slotStartTimesJson).map { start ->
                "${p.dateIso}|$start"
            }
        }.toSet()

        for (other in allProposalsForSpace) {
            if (other.proposal.id == proposal.id) continue
            val isGateActive = (other.proposal.status == BidProposalStatus.ACCEPTED_AWAITING_PAYMENT ||
                other.proposal.status == BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT) &&
                (other.proposal.gateExpiresAtMillis == null || other.proposal.gateExpiresAtMillis > nowMillis)
            val isConfirmed = BidProposalStatus.isConfirmedBooking(other.proposal.status)

            if (!isGateActive && !isConfirmed) continue

            for (otherPeriod in other.periods) {
                val otherStarts = BidValidationEngine.parseSlotStartTimes(otherPeriod.slotStartTimesJson)
                val conflictSlot = otherStarts.firstOrNull { start ->
                    "${otherPeriod.dateIso}|$start" in targetSlotKeys
                }
                if (conflictSlot != null) {
                    val label = if (isConfirmed) "confirmed booking" else "active confirmation hold"
                    return GateExclusivityResult.Blocked(
                        "Cannot open confirmation gate: slot $conflictSlot on ${ScheduleSlotCalculator.formatFullDateDisplay(otherPeriod.dateIso)} already has an overlapping $label (${other.proposal.activityName})."
                    )
                }
            }
        }
        return GateExclusivityResult.Clear
    }

    private fun formatPeriodSummary(
        dateIso: String,
        startTime: String,
        endTime: String,
        offer: Double,
        currency: String
    ): String {
        return "$dateIso $startTime–$endTime • $currency ${String.format(Locale.US, "%.2f", offer)}"
    }
}
