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
import com.example.data.model.NegotiationChangeItem
import com.example.data.model.NegotiationChangeItemKind
import com.example.data.model.NegotiationChangeJsonCodec
import com.example.data.model.NegotiationChangeKeys
import com.example.data.model.NegotiationHistoryEventEntity
import com.example.data.model.PendingAddOnAlteration
import com.example.data.model.PeriodAddOnChangeType
import com.example.data.model.PeriodAddOnSelection
import com.example.data.model.PeriodAddOnType
import com.example.data.model.PeriodPendingChangeType
import com.example.data.model.RemovedAddOnNotice
import com.example.data.model.SlotOverrideEntity
import com.example.data.schedule.ScheduleSlotCalculator
import java.util.Locale
import kotlin.math.abs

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
    val incomingItemDecisions: Map<String, IncomingDecision> = emptyMap(),
    val initialDecision: IncomingDecision = IncomingDecision.UNDECIDED,
    val counterChangeType: String = PeriodPendingChangeType.NONE, // NONE, ALTER, REMOVE
    val counterDateIso: String? = null,
    val counterStartTime: String? = null,
    val counterEndTime: String? = null,
    val counterSlotStartTimes: List<String> = emptyList(),
    val counterOfferAmount: Double? = null,
    val counterAddOnChanges: List<PendingAddOnAlteration> = emptyList()
) {
    val initialAccepted: Boolean
        get() = initialDecision == IncomingDecision.ACCEPT

    fun decisionForItem(itemKey: String, legacyFallbackKey: String? = null): IncomingDecision {
        return when {
            incomingItemDecisions.containsKey(itemKey) ->
                incomingItemDecisions[itemKey] ?: IncomingDecision.UNDECIDED
            legacyFallbackKey != null && incomingItemDecisions.containsKey(legacyFallbackKey) ->
                incomingItemDecisions[legacyFallbackKey] ?: IncomingDecision.UNDECIDED
            else -> incomingDecision
        }
    }

    fun hasAnyRejection(): Boolean {
        return initialDecision == IncomingDecision.REJECT ||
            incomingDecision == IncomingDecision.REJECT ||
            incomingItemDecisions.values.any { it == IncomingDecision.REJECT }
    }

    fun hasAnyCounterChange(): Boolean {
        return counterChangeType != PeriodPendingChangeType.NONE || counterAddOnChanges.isNotEmpty()
    }
}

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
 * Pure domain engine implementing VenueOps's granular staged negotiation rules:
 * - Incoming alterations (Schedule, Main Price, and attached Add-Ons) and Owner removal requests
 *   are decomposed into individual From -> To change items with per-item Accept / Reject / Alter decisions.
 * - Customer direct removals of an attached add-on or an extra booking period apply immediately
 *   as read-only "Removed by Customer" notices (no Owner Accept/Reject buttons) while returning the
 *   updated proposal to the Owner's turn to review the remaining terms.
 * - Partial rejection or any counter-alteration never auto-finalizes to TERMS_AGREED.
 * - Counter-alterations to Date/Time are revalidated against live slot availability.
 * - Gate exclusivity prevents overlapping active holds/reservations on the same slots.
 */
object NegotiationEngine {

    fun hasIncomingPendingChange(period: BidPeriodEntity, currentActor: String): Boolean {
        if (period.isDirectlyRemoved) return false
        return period.pendingChangeType != PeriodPendingChangeType.NONE &&
            period.pendingProposedBy != null &&
            period.pendingProposedBy != currentActor
    }

    /**
     * Extracts individual "From -> To" change items and read-only removal notices for a booking period.
     */
    fun extractIncomingChangeItems(
        period: BidPeriodEntity,
        spaceName: String,
        currency: String,
        currentActor: String
    ): List<NegotiationChangeItem> {
        val items = mutableListOf<NegotiationChangeItem>()

        if (period.isDirectlyRemoved) {
            items.add(
                NegotiationChangeItem(
                    itemKey = NegotiationChangeKeys.PERIOD_REMOVE,
                    kind = NegotiationChangeItemKind.PERIOD_REMOVE,
                    title = spaceName,
                    changeLines = listOf("This booking period was removed by ${actorLabel(period.removedByActor)}."),
                    requiresDecision = false
                )
            )
            return items
        }

        // Read-only notices for directly-removed add-ons (e.g., removed by Customer)
        val removedNotices = NegotiationChangeJsonCodec.parseRemovedAddOnNotices(period.removedAddOnNoticesJson)
        removedNotices.forEach { notice ->
            items.add(
                NegotiationChangeItem(
                    itemKey = "REMOVED_NOTICE_${notice.addOnKey}",
                    kind = NegotiationChangeItemKind.ADD_ON_REMOVE,
                    title = notice.nameSnapshot,
                    changeLines = listOf("Removed by ${actorLabel(notice.removedByActor)}"),
                    requiresDecision = false,
                    addOnKey = notice.addOnKey
                )
            )
        }

        if (!hasIncomingPendingChange(period, currentActor)) {
            return items
        }

        val proposer = actorLabel(period.pendingProposedBy)

        if (period.pendingChangeType == PeriodPendingChangeType.REMOVE) {
            items.add(
                NegotiationChangeItem(
                    itemKey = NegotiationChangeKeys.PERIOD_REMOVE,
                    kind = NegotiationChangeItemKind.PERIOD_REMOVE,
                    title = spaceName,
                    changeLines = listOf("$proposer proposed removing this booking period"),
                    requiresDecision = true
                )
            )
            return items
        }

        // Pending ALTER: split into coupled Schedule, separate Main Price, and per-Add-On items
        val dateChanged = period.pendingDateIso != null && period.pendingDateIso != period.dateIso
        val timeChanged = (period.pendingStartTime != null && period.pendingStartTime != period.startTime) ||
            (period.pendingEndTime != null && period.pendingEndTime != period.endTime) ||
            (period.pendingSlotStartTimesJson != null && period.pendingSlotStartTimesJson != period.slotStartTimesJson)

        if (dateChanged || timeChanged) {
            val lines = mutableListOf<String>()
            if (dateChanged) {
                lines.add(
                    "Date: ${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} ➔ ${ScheduleSlotCalculator.formatFullDateDisplay(period.pendingDateIso!!)}"
                )
            }
            if (timeChanged) {
                val targetStart = period.pendingStartTime ?: period.startTime
                val targetEnd = period.pendingEndTime ?: period.endTime
                lines.add("Time: ${period.startTime}–${period.endTime} ➔ $targetStart–$targetEnd")
            }
            items.add(
                NegotiationChangeItem(
                    itemKey = NegotiationChangeKeys.SCHEDULE,
                    kind = NegotiationChangeItemKind.SCHEDULE,
                    title = "$spaceName — Schedule",
                    changeLines = lines,
                    requiresDecision = true
                )
            )
        }

        val priceChanged = period.pendingOfferAmount != null &&
            abs(period.pendingOfferAmount - period.offerAmount) > 0.005
        if (priceChanged) {
            items.add(
                NegotiationChangeItem(
                    itemKey = NegotiationChangeKeys.MAIN_PRICE,
                    kind = NegotiationChangeItemKind.MAIN_PRICE,
                    title = "$spaceName — Price",
                    changeLines = listOf(
                        "Price: $currency ${formatMoney(period.offerAmount)} ➔ $currency ${formatMoney(period.pendingOfferAmount!!)}"
                    ),
                    requiresDecision = true
                )
            )
        }

        val attachedByKey = AddOnJsonCodec.parsePeriodAddOns(period.attachedAddOnsJson)
            .associateBy { NegotiationChangeKeys.addOnIdentityKey(it.addOnType, it.targetId) }
        val pendingAddOns = NegotiationChangeJsonCodec.parsePendingAddOnChanges(period.pendingAddOnChangesJson)

        pendingAddOns.forEach { change ->
            val existing = attachedByKey[change.addOnKey]
            if (change.changeType == PeriodAddOnChangeType.ADD) {
                val lines = mutableListOf<String>()
                val typeLabel = change.categoryLabel.ifBlank {
                    when (change.addOnType) {
                        PeriodAddOnType.LINKED_SPACE -> "Additional Space"
                        PeriodAddOnType.FACILITY -> "Facility"
                        else -> "Service"
                    }
                }
                lines.add("Addition: $proposer proposed adding this ${typeLabel.lowercase(Locale.US)}")
                if (change.proposedTimeRangesLabel.isNotBlank()) {
                    lines.add("Time: ${change.proposedTimeRangesLabel}")
                }
                if (change.proposedOfferAmount != null) {
                    lines.add("Price: $currency ${formatMoney(change.proposedOfferAmount)}")
                }
                items.add(
                    NegotiationChangeItem(
                        itemKey = NegotiationChangeKeys.forAddOnAdd(change.addOnType, change.targetId),
                        kind = NegotiationChangeItemKind.ADD_ON_ADD,
                        title = "${change.nameSnapshot} — Add",
                        changeLines = lines,
                        requiresDecision = true,
                        addOnKey = change.addOnKey
                    )
                )
            } else if (change.changeType == PeriodAddOnChangeType.REMOVE) {
                items.add(
                    NegotiationChangeItem(
                        itemKey = NegotiationChangeKeys.forAddOnRemove(change.addOnType, change.targetId),
                        kind = NegotiationChangeItemKind.ADD_ON_REMOVE,
                        title = "${change.nameSnapshot} — Removal",
                        changeLines = listOf("Removal: $proposer proposed removing this item"),
                        requiresDecision = true,
                        addOnKey = change.addOnKey
                    )
                )
            } else {
                val oldTimeLabel = existing?.selectedTimeRangesLabel
                    ?.ifBlank { "${period.startTime}–${period.endTime}" }
                    ?: "${period.startTime}–${period.endTime}"
                val timeChanged = change.proposedTimeRangesLabel.isNotBlank() &&
                    change.proposedTimeRangesLabel != oldTimeLabel
                val priceChanged = existing != null &&
                    change.proposedOfferAmount != null &&
                    abs(change.proposedOfferAmount - existing.offerAmount) > 0.005

                if (timeChanged) {
                    items.add(
                        NegotiationChangeItem(
                            itemKey = NegotiationChangeKeys.forAddOnTime(change.addOnType, change.targetId),
                            kind = NegotiationChangeItemKind.ADD_ON_TIME,
                            title = "${change.nameSnapshot} — Time",
                            changeLines = listOf("Time: $oldTimeLabel ➔ ${change.proposedTimeRangesLabel}"),
                            requiresDecision = true,
                            addOnKey = change.addOnKey
                        )
                    )
                }
                if (priceChanged) {
                    items.add(
                        NegotiationChangeItem(
                            itemKey = NegotiationChangeKeys.forAddOnPrice(change.addOnType, change.targetId),
                            kind = NegotiationChangeItemKind.ADD_ON_PRICE,
                            title = "${change.nameSnapshot} — Price",
                            changeLines = listOf(
                                "Price: $currency ${formatMoney(existing!!.offerAmount)} ➔ $currency ${formatMoney(change.proposedOfferAmount!!)}"
                            ),
                            requiresDecision = true,
                            addOnKey = change.addOnKey
                        )
                    )
                }
                if (!timeChanged && !priceChanged) {
                    items.add(
                        NegotiationChangeItem(
                            itemKey = NegotiationChangeKeys.forAddOnPrice(change.addOnType, change.targetId),
                            kind = NegotiationChangeItemKind.ADD_ON_PRICE,
                            title = change.nameSnapshot,
                            changeLines = listOf("Detail: Proposed updated terms"),
                            requiresDecision = true,
                            addOnKey = change.addOnKey
                        )
                    )
                }
            }
        }

        return items
    }

    /**
     * Single source of truth determining whether a specific incoming change card
     * has been superseded/countered by the reviewing party's staged edit or removal.
     */
    fun isItemCountered(item: NegotiationChangeItem, staged: StagedBlockResponse): Boolean {
        val counteredPeriodRemove = staged.counterChangeType == PeriodPendingChangeType.REMOVE
        if (counteredPeriodRemove) return item.kind == NegotiationChangeItemKind.PERIOD_REMOVE

        val hasAlterCounter = staged.counterChangeType == PeriodPendingChangeType.ALTER ||
            staged.counterAddOnChanges.isNotEmpty()
        if (!hasAlterCounter) return false

        return when (item.kind) {
            NegotiationChangeItemKind.SCHEDULE ->
                staged.counterDateIso != null || staged.counterSlotStartTimes.isNotEmpty()
            NegotiationChangeItemKind.MAIN_PRICE ->
                staged.counterOfferAmount != null
            NegotiationChangeItemKind.ADD_ON_TIME ->
                staged.counterAddOnChanges.any { c ->
                    c.addOnKey == item.addOnKey &&
                        (c.changeType == PeriodAddOnChangeType.REMOVE ||
                            c.proposedSlotStartTimes.isNotEmpty() ||
                            c.proposedTimeRangesLabel.isNotBlank())
                }
            NegotiationChangeItemKind.ADD_ON_PRICE ->
                staged.counterAddOnChanges.any { c ->
                    c.addOnKey == item.addOnKey &&
                        (c.changeType == PeriodAddOnChangeType.REMOVE || c.proposedOfferAmount != null)
                }
            NegotiationChangeItemKind.ADD_ON_REMOVE ->
                staged.counterAddOnChanges.any { c -> c.addOnKey == item.addOnKey }
            NegotiationChangeItemKind.ADD_ON_ADD ->
                staged.counterAddOnChanges.any { c -> c.addOnKey == item.addOnKey }
            NegotiationChangeItemKind.PERIOD_REMOVE ->
                staged.counterDateIso != null ||
                    staged.counterSlotStartTimes.isNotEmpty() ||
                    staged.counterOfferAmount != null ||
                    staged.counterAddOnChanges.isNotEmpty()
        }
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
            // Already directly removed in a prior round -> keep as read-only notice card
            if (period.isDirectlyRemoved) {
                resultingPeriods.add(period)
                continue
            }

            val staged = stagedByBlockKey[period.blockKey] ?: StagedBlockResponse()
            val hasIncoming = hasIncomingPendingChange(period, actor)
            val blockLabel = "${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} (${period.startTime}–${period.endTime})"
            val incomingItems = extractIncomingChangeItems(
                period = period,
                spaceName = space.name,
                currency = proposal.currency,
                currentActor = actor
            ).filter { it.requiresDecision }

            val counteredPeriodRemove = staged.counterChangeType == PeriodPendingChangeType.REMOVE

            // Validate every incoming decision-requiring item is either Accepted, Rejected, or superseded by Edit/Remove
            if (hasIncoming) {
                if (incomingItems.isEmpty()) {
                    if (staged.incomingDecision == IncomingDecision.UNDECIDED && !staged.hasAnyCounterChange()) {
                        return NegotiationRoundResult.Invalid(
                            "Please Accept or Reject the proposed change on $blockLabel before sending your response."
                        )
                    }
                } else {
                    for (item in incomingItems) {
                        val legacyKey = item.addOnKey?.let { "ADDON_$it" }
                        val decision = staged.decisionForItem(item.itemKey, legacyKey)
                        val isSuperseded = counteredPeriodRemove || isItemCountered(item, staged)
                        if (decision == IncomingDecision.UNDECIDED && !isSuperseded) {
                            return NegotiationRoundResult.Invalid(
                                "Please Accept, Reject, or Edit \"${item.title}\" on $blockLabel before sending your response."
                            )
                        }
                    }
                }
            }

            // 1. Resolve incoming REMOVE request (proposed by Owner; Customer can Accept, Reject, or Edit)
            if (hasIncoming && period.pendingChangeType == PeriodPendingChangeType.REMOVE) {
                val decision = staged.decisionForItem(NegotiationChangeKeys.PERIOD_REMOVE)
                val customerEditedToKeep = staged.counterChangeType == PeriodPendingChangeType.ALTER ||
                    staged.counterAddOnChanges.isNotEmpty()
                if (decision == IncomingDecision.ACCEPT || counteredPeriodRemove) {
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
                } else if (!customerEditedToKeep) {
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
                // If customerEditedToKeep, keep the period and fall through to Step 3 to attach Customer's counter-edit
            }

            // 2. Resolve incoming ALTER items granularly (Schedule, Main Price, and per-Add-On)
            var workingPeriod = period.copy(
                pendingChangeType = PeriodPendingChangeType.NONE,
                pendingDateIso = null,
                pendingStartTime = null,
                pendingEndTime = null,
                pendingSlotStartTimesJson = null,
                pendingSlotCount = null,
                pendingOfferAmount = null,
                pendingProposedBy = null,
                pendingAddOnChangesJson = "[]"
            )

            if (hasIncoming && period.pendingChangeType == PeriodPendingChangeType.ALTER) {
                val scheduleItem = incomingItems.firstOrNull { it.kind == NegotiationChangeItemKind.SCHEDULE }
                val priceItem = incomingItems.firstOrNull { it.kind == NegotiationChangeItemKind.MAIN_PRICE }

                // 2a. Schedule item
                if (scheduleItem != null) {
                    val decision = staged.decisionForItem(scheduleItem.itemKey)
                    val oldSchedule = "${period.dateIso} ${period.startTime}–${period.endTime}"
                    val newDate = period.pendingDateIso ?: period.dateIso
                    val newStart = period.pendingStartTime ?: period.startTime
                    val newEnd = period.pendingEndTime ?: period.endTime
                    val newSchedule = "$newDate $newStart–$newEnd"

                    when {
                        decision == IncomingDecision.ACCEPT -> {
                            val newSlotsJson = period.pendingSlotStartTimesJson ?: period.slotStartTimesJson
                            val newSlots = BidValidationEngine.parseSlotStartTimes(newSlotsJson)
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
                                startingPriceSubtotal = subtotal
                            )
                            events.add(
                                NegotiationHistoryEventEntity(
                                    proposalId = proposal.id,
                                    versionNumber = nextVersion,
                                    blockKey = period.blockKey,
                                    blockLabel = blockLabel,
                                    actor = actor,
                                    fieldName = "Schedule",
                                    oldValue = oldSchedule,
                                    proposedValue = newSchedule,
                                    outcome = "ACCEPTED_APPLIED",
                                    timestamp = nowMillis
                                )
                            )
                        }
                        decision == IncomingDecision.REJECT -> {
                            anyIncomingRejected = true
                            events.add(
                                NegotiationHistoryEventEntity(
                                    proposalId = proposal.id,
                                    versionNumber = nextVersion,
                                    blockKey = period.blockKey,
                                    blockLabel = blockLabel,
                                    actor = actor,
                                    fieldName = "Schedule",
                                    oldValue = oldSchedule,
                                    proposedValue = newSchedule,
                                    outcome = "REJECTED_KEPT",
                                    timestamp = nowMillis
                                )
                            )
                        }
                        // else superseded by counterSchedule / counterPeriodRemove -> handled in Step 3
                    }
                }

                // 2b. Main Price item
                if (priceItem != null) {
                    val decision = staged.decisionForItem(priceItem.itemKey)
                    val oldPrice = "${proposal.currency} ${formatMoney(period.offerAmount)}"
                    val newOffer = period.pendingOfferAmount ?: period.offerAmount
                    val newPrice = "${proposal.currency} ${formatMoney(newOffer)}"

                    when {
                        decision == IncomingDecision.ACCEPT -> {
                            workingPeriod = workingPeriod.copy(offerAmount = newOffer)
                            events.add(
                                NegotiationHistoryEventEntity(
                                    proposalId = proposal.id,
                                    versionNumber = nextVersion,
                                    blockKey = period.blockKey,
                                    blockLabel = blockLabel,
                                    actor = actor,
                                    fieldName = "Main Space Price",
                                    oldValue = oldPrice,
                                    proposedValue = newPrice,
                                    outcome = "ACCEPTED_APPLIED",
                                    timestamp = nowMillis
                                )
                            )
                        }
                        decision == IncomingDecision.REJECT -> {
                            anyIncomingRejected = true
                            events.add(
                                NegotiationHistoryEventEntity(
                                    proposalId = proposal.id,
                                    versionNumber = nextVersion,
                                    blockKey = period.blockKey,
                                    blockLabel = blockLabel,
                                    actor = actor,
                                    fieldName = "Main Space Price",
                                    oldValue = oldPrice,
                                    proposedValue = newPrice,
                                    outcome = "REJECTED_KEPT",
                                    timestamp = nowMillis
                                )
                            )
                        }
                    }
                }

                // 2c. Pending Add-On items (Time and Price resolved independently!)
                val pendingAddOnChanges = NegotiationChangeJsonCodec.parsePendingAddOnChanges(period.pendingAddOnChangesJson)
                if (pendingAddOnChanges.isNotEmpty()) {
                    val mutableAddOns = AddOnJsonCodec.parsePeriodAddOns(workingPeriod.attachedAddOnsJson).toMutableList()
                    for (addOnChange in pendingAddOnChanges) {
                        val legacyKey = NegotiationChangeKeys.forAddOn(addOnChange.addOnType, addOnChange.targetId)
                        val existingIdx = mutableAddOns.indexOfFirst {
                            NegotiationChangeKeys.addOnIdentityKey(it.addOnType, it.targetId) == addOnChange.addOnKey
                        }

                        if (addOnChange.changeType == PeriodAddOnChangeType.ADD) {
                            val addKey = NegotiationChangeKeys.forAddOnAdd(addOnChange.addOnType, addOnChange.targetId)
                            val decision = staged.decisionForItem(addKey, legacyKey)
                            val proposedAmt = addOnChange.proposedOfferAmount ?: 0.0
                            val proposedSummary = "${addOnChange.proposedTimeRangesLabel.ifBlank { "${workingPeriod.startTime}–${workingPeriod.endTime}" }} • ${proposal.currency} ${formatMoney(proposedAmt)}"
                            when (decision) {
                                IncomingDecision.ACCEPT -> {
                                    val newAddOn = PeriodAddOnSelection(
                                        addOnType = addOnChange.addOnType,
                                        targetId = addOnChange.targetId,
                                        nameSnapshot = addOnChange.nameSnapshot,
                                        categoryLabel = addOnChange.categoryLabel.ifBlank {
                                            when (addOnChange.addOnType) {
                                                PeriodAddOnType.LINKED_SPACE -> "Additional Space"
                                                PeriodAddOnType.FACILITY -> "Facility"
                                                else -> "Service"
                                            }
                                        },
                                        startingPriceSubtotal = addOnChange.proposedStartingPriceSubtotal.takeIf { it > 0.0 }
                                            ?: proposedAmt,
                                        offerAmount = proposedAmt,
                                        selectedSlotStartTimes = addOnChange.proposedSlotStartTimes,
                                        selectedTimeRangesLabel = addOnChange.proposedTimeRangesLabel.ifBlank {
                                            "${workingPeriod.startTime}–${workingPeriod.endTime}"
                                        }
                                    )
                                    if (existingIdx >= 0) {
                                        mutableAddOns[existingIdx] = newAddOn
                                    } else {
                                        mutableAddOns.add(newAddOn)
                                    }
                                    events.add(
                                        NegotiationHistoryEventEntity(
                                            proposalId = proposal.id,
                                            versionNumber = nextVersion,
                                            blockKey = period.blockKey,
                                            blockLabel = blockLabel,
                                            actor = actor,
                                            fieldName = "${addOnChange.nameSnapshot} (Added)",
                                            oldValue = "Not included",
                                            proposedValue = proposedSummary,
                                            outcome = "ACCEPTED_APPLIED",
                                            timestamp = nowMillis
                                        )
                                    )
                                }
                                IncomingDecision.REJECT -> {
                                    anyIncomingRejected = true
                                    events.add(
                                        NegotiationHistoryEventEntity(
                                            proposalId = proposal.id,
                                            versionNumber = nextVersion,
                                            blockKey = period.blockKey,
                                            blockLabel = blockLabel,
                                            actor = actor,
                                            fieldName = "${addOnChange.nameSnapshot} (Add)",
                                            oldValue = "Not included",
                                            proposedValue = proposedSummary,
                                            outcome = "REJECTED_KEPT",
                                            timestamp = nowMillis
                                        )
                                    )
                                }
                                IncomingDecision.UNDECIDED -> Unit // Superseded by counter-edit
                            }
                            continue
                        }

                        if (existingIdx < 0) continue
                        var existing = mutableAddOns[existingIdx]

                        if (addOnChange.changeType == PeriodAddOnChangeType.REMOVE) {
                            val removeKey = NegotiationChangeKeys.forAddOnRemove(addOnChange.addOnType, addOnChange.targetId)
                            val decision = staged.decisionForItem(removeKey, legacyKey)
                            when (decision) {
                                IncomingDecision.ACCEPT -> {
                                    mutableAddOns.removeAt(existingIdx)
                                    events.add(
                                        NegotiationHistoryEventEntity(
                                            proposalId = proposal.id,
                                            versionNumber = nextVersion,
                                            blockKey = period.blockKey,
                                            blockLabel = blockLabel,
                                            actor = actor,
                                            fieldName = "${addOnChange.nameSnapshot} (Removal)",
                                            oldValue = "${proposal.currency} ${formatMoney(existing.offerAmount)}",
                                            proposedValue = "Removed",
                                            outcome = "REMOVED",
                                            timestamp = nowMillis
                                        )
                                    )
                                }
                                IncomingDecision.REJECT -> {
                                    anyIncomingRejected = true
                                    events.add(
                                        NegotiationHistoryEventEntity(
                                            proposalId = proposal.id,
                                            versionNumber = nextVersion,
                                            blockKey = period.blockKey,
                                            blockLabel = blockLabel,
                                            actor = actor,
                                            fieldName = "${addOnChange.nameSnapshot} (Removal)",
                                            oldValue = "${proposal.currency} ${formatMoney(existing.offerAmount)}",
                                            proposedValue = "Remove item",
                                            outcome = "REJECTED_KEPT",
                                            timestamp = nowMillis
                                        )
                                    )
                                }
                                IncomingDecision.UNDECIDED -> Unit // Superseded by Customer counter-edit
                            }
                        } else {
                            val oldTime = existing.selectedTimeRangesLabel.ifBlank { "${period.startTime}–${period.endTime}" }
                            val newTime = addOnChange.proposedTimeRangesLabel.ifBlank { existing.selectedTimeRangesLabel }
                            val timeChanged = addOnChange.proposedTimeRangesLabel.isNotBlank() &&
                                addOnChange.proposedTimeRangesLabel != oldTime

                            val newOffer = addOnChange.proposedOfferAmount ?: existing.offerAmount
                            val priceChanged = addOnChange.proposedOfferAmount != null &&
                                abs(addOnChange.proposedOfferAmount - existing.offerAmount) > 0.005

                            if (timeChanged) {
                                val timeKey = NegotiationChangeKeys.forAddOnTime(addOnChange.addOnType, addOnChange.targetId)
                                when (staged.decisionForItem(timeKey, legacyKey)) {
                                    IncomingDecision.ACCEPT -> {
                                        existing = existing.copy(
                                            selectedSlotStartTimes = addOnChange.proposedSlotStartTimes.ifEmpty {
                                                existing.selectedSlotStartTimes
                                            },
                                            selectedTimeRangesLabel = newTime
                                        )
                                        mutableAddOns[existingIdx] = existing
                                        events.add(
                                            NegotiationHistoryEventEntity(
                                                proposalId = proposal.id,
                                                versionNumber = nextVersion,
                                                blockKey = period.blockKey,
                                                blockLabel = blockLabel,
                                                actor = actor,
                                                fieldName = "${addOnChange.nameSnapshot} (Time)",
                                                oldValue = oldTime,
                                                proposedValue = newTime,
                                                outcome = "ACCEPTED_APPLIED",
                                                timestamp = nowMillis
                                            )
                                        )
                                    }
                                    IncomingDecision.REJECT -> {
                                        anyIncomingRejected = true
                                        events.add(
                                            NegotiationHistoryEventEntity(
                                                proposalId = proposal.id,
                                                versionNumber = nextVersion,
                                                blockKey = period.blockKey,
                                                blockLabel = blockLabel,
                                                actor = actor,
                                                fieldName = "${addOnChange.nameSnapshot} (Time)",
                                                oldValue = oldTime,
                                                proposedValue = newTime,
                                                outcome = "REJECTED_KEPT",
                                                timestamp = nowMillis
                                            )
                                        )
                                    }
                                    IncomingDecision.UNDECIDED -> Unit // Superseded by counter
                                }
                            }

                            if (priceChanged) {
                                val priceKey = NegotiationChangeKeys.forAddOnPrice(addOnChange.addOnType, addOnChange.targetId)
                                val oldPriceStr = "${proposal.currency} ${formatMoney(existing.offerAmount)}"
                                val newPriceStr = "${proposal.currency} ${formatMoney(newOffer)}"
                                when (staged.decisionForItem(priceKey, legacyKey)) {
                                    IncomingDecision.ACCEPT -> {
                                        existing = existing.copy(offerAmount = newOffer)
                                        mutableAddOns[existingIdx] = existing
                                        events.add(
                                            NegotiationHistoryEventEntity(
                                                proposalId = proposal.id,
                                                versionNumber = nextVersion,
                                                blockKey = period.blockKey,
                                                blockLabel = blockLabel,
                                                actor = actor,
                                                fieldName = "${addOnChange.nameSnapshot} (Price)",
                                                oldValue = oldPriceStr,
                                                proposedValue = newPriceStr,
                                                outcome = "ACCEPTED_APPLIED",
                                                timestamp = nowMillis
                                            )
                                        )
                                    }
                                    IncomingDecision.REJECT -> {
                                        anyIncomingRejected = true
                                        events.add(
                                            NegotiationHistoryEventEntity(
                                                proposalId = proposal.id,
                                                versionNumber = nextVersion,
                                                blockKey = period.blockKey,
                                                blockLabel = blockLabel,
                                                actor = actor,
                                                fieldName = "${addOnChange.nameSnapshot} (Price)",
                                                oldValue = oldPriceStr,
                                                proposedValue = newPriceStr,
                                                outcome = "REJECTED_KEPT",
                                                timestamp = nowMillis
                                            )
                                        )
                                    }
                                    IncomingDecision.UNDECIDED -> Unit // Superseded by counter
                                }
                            }
                        }
                    }
                    workingPeriod = workingPeriod.copy(
                        attachedAddOnsJson = AddOnJsonCodec.serializePeriodAddOns(mutableAddOns)
                    )
                }
            }

            // 3. Attach any NEW counter-alteration, counter-removal, Version #1 period reject, or Customer direct removal
            val stagedInitialPeriodReject = !hasIncoming &&
                staged.initialDecision == IncomingDecision.REJECT &&
                staged.counterChangeType == PeriodPendingChangeType.NONE &&
                staged.counterAddOnChanges.isEmpty()

            when {
                staged.counterChangeType == PeriodPendingChangeType.REMOVE || stagedInitialPeriodReject -> {
                    anyNewCounterProposed = true
                    if (actor == NegotiationActor.CUSTOMER) {
                        // Customer direct removal applies immediately as read-only notice for Owner
                        workingPeriod = workingPeriod.copy(
                            isDirectlyRemoved = true,
                            removedByActor = NegotiationActor.CUSTOMER,
                            pendingChangeType = PeriodPendingChangeType.NONE,
                            pendingDateIso = null,
                            pendingStartTime = null,
                            pendingEndTime = null,
                            pendingSlotStartTimesJson = null,
                            pendingSlotCount = null,
                            pendingOfferAmount = null,
                            pendingProposedBy = null,
                            pendingAddOnChangesJson = "[]"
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
                                proposedValue = "Removed by Customer",
                                outcome = "DIRECTLY_REMOVED",
                                timestamp = nowMillis
                            )
                        )
                    } else {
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
                }

                staged.counterChangeType == PeriodPendingChangeType.ALTER || staged.counterAddOnChanges.isNotEmpty() -> {
                    var pendingDateIso: String? = null
                    var pendingStartTime: String? = null
                    var pendingEndTime: String? = null
                    var pendingSlotStartTimesJson: String? = null
                    var pendingSlotCount: Int? = null
                    var pendingOfferAmount: Double? = null

                    val currentSlots = BidValidationEngine.parseSlotStartTimes(workingPeriod.slotStartTimesJson)
                    val scheduleEdited = staged.counterDateIso != null || staged.counterSlotStartTimes.isNotEmpty()
                    val priceEdited = staged.counterOfferAmount != null

                    if (priceEdited) {
                        val targetOffer = staged.counterOfferAmount!!
                        if (targetOffer <= 0.0) {
                            return NegotiationRoundResult.Invalid("Proposed bid offer must be greater than zero.")
                        }
                        pendingOfferAmount = targetOffer
                    }

                    if (scheduleEdited) {
                        val targetDate = staged.counterDateIso ?: workingPeriod.dateIso
                        val targetSlots = staged.counterSlotStartTimes.ifEmpty { currentSlots }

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

                        // Re-check remaining non-removed attached add-ons against the proposed new date/time range
                        val removingAddOnKeys = staged.counterAddOnChanges
                            .filter { it.changeType == PeriodAddOnChangeType.REMOVE }
                            .map { it.addOnKey }
                            .toSet()
                        val attachedAddOns = AddOnJsonCodec.parsePeriodAddOns(workingPeriod.attachedAddOnsJson)
                            .filterNot { NegotiationChangeKeys.addOnIdentityKey(it.addOnType, it.targetId) in removingAddOnKeys }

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

                        pendingDateIso = targetDate
                        pendingStartTime = newStart
                        pendingEndTime = newEnd
                        pendingSlotStartTimesJson = BidValidationEngine.serializeSlotStartTimes(matched.map { it.startTime })
                        pendingSlotCount = matched.size
                    }

                    // Process attached add-on changes (Customer REMOVE applies immediately as read-only notice)
                    val mutableAddOns = AddOnJsonCodec.parsePeriodAddOns(workingPeriod.attachedAddOnsJson).toMutableList()
                    val existingNotices = NegotiationChangeJsonCodec
                        .parseRemovedAddOnNotices(workingPeriod.removedAddOnNoticesJson)
                        .toMutableList()
                    val pendingAddOnList = mutableListOf<PendingAddOnAlteration>()

                    for (addOnChange in staged.counterAddOnChanges) {
                        val existingIdx = mutableAddOns.indexOfFirst {
                            NegotiationChangeKeys.addOnIdentityKey(it.addOnType, it.targetId) == addOnChange.addOnKey
                        }
                        if (addOnChange.changeType == PeriodAddOnChangeType.ADD) {
                            val amt = addOnChange.proposedOfferAmount
                            if (amt == null || amt < 0.0) {
                                return NegotiationRoundResult.Invalid(
                                    "Proposed amount for ${addOnChange.nameSnapshot} must be zero or greater."
                                )
                            }
                            pendingAddOnList.add(addOnChange)
                            anyNewCounterProposed = true
                            val timeSummary = addOnChange.proposedTimeRangesLabel.ifBlank {
                                "${pendingStartTime ?: workingPeriod.startTime}–${pendingEndTime ?: workingPeriod.endTime}"
                            }
                            events.add(
                                NegotiationHistoryEventEntity(
                                    proposalId = proposal.id,
                                    versionNumber = nextVersion,
                                    blockKey = period.blockKey,
                                    blockLabel = blockLabel,
                                    actor = actor,
                                    fieldName = "${addOnChange.nameSnapshot} (Add)",
                                    oldValue = "Not included",
                                    proposedValue = "$timeSummary • ${proposal.currency} ${formatMoney(amt)}",
                                    outcome = "PROPOSED",
                                    timestamp = nowMillis
                                )
                            )
                            continue
                        }
                        if (existingIdx < 0) continue
                        val existing = mutableAddOns[existingIdx]

                        if (addOnChange.changeType == PeriodAddOnChangeType.REMOVE &&
                            actor == NegotiationActor.CUSTOMER
                        ) {
                            // Customer direct removal of add-on: apply immediately & add read-only notice
                            mutableAddOns.removeAt(existingIdx)
                            existingNotices.removeAll { it.addOnKey == addOnChange.addOnKey }
                            existingNotices.add(
                                RemovedAddOnNotice(
                                    addOnKey = addOnChange.addOnKey,
                                    nameSnapshot = addOnChange.nameSnapshot.ifBlank { existing.nameSnapshot },
                                    removedByActor = NegotiationActor.CUSTOMER,
                                    removedAtVersion = nextVersion
                                )
                            )
                            anyNewCounterProposed = true
                            events.add(
                                NegotiationHistoryEventEntity(
                                    proposalId = proposal.id,
                                    versionNumber = nextVersion,
                                    blockKey = period.blockKey,
                                    blockLabel = blockLabel,
                                    actor = actor,
                                    fieldName = existing.nameSnapshot,
                                    oldValue = "${proposal.currency} ${formatMoney(existing.offerAmount)}",
                                    proposedValue = "Removed by Customer",
                                    outcome = "DIRECTLY_REMOVED",
                                    timestamp = nowMillis
                                )
                            )
                        } else {
                            if (addOnChange.changeType == PeriodAddOnChangeType.ALTER) {
                                val amt = addOnChange.proposedOfferAmount
                                if (amt != null && amt <= 0.0) {
                                    return NegotiationRoundResult.Invalid(
                                        "Proposed amount for ${existing.nameSnapshot} must be greater than zero."
                                    )
                                }
                            }
                            pendingAddOnList.add(addOnChange)
                            anyNewCounterProposed = true
                            val oldTime = existing.selectedTimeRangesLabel.ifBlank { "${workingPeriod.startTime}–${workingPeriod.endTime}" }
                            if (addOnChange.changeType == PeriodAddOnChangeType.REMOVE) {
                                events.add(
                                    NegotiationHistoryEventEntity(
                                        proposalId = proposal.id,
                                        versionNumber = nextVersion,
                                        blockKey = period.blockKey,
                                        blockLabel = blockLabel,
                                        actor = actor,
                                        fieldName = "${existing.nameSnapshot} (Removal)",
                                        oldValue = "${proposal.currency} ${formatMoney(existing.offerAmount)}",
                                        proposedValue = "Proposed removal",
                                        outcome = "PROPOSED",
                                        timestamp = nowMillis
                                    )
                                )
                            } else {
                                if (addOnChange.proposedTimeRangesLabel.isNotBlank() &&
                                    addOnChange.proposedTimeRangesLabel != oldTime
                                ) {
                                    events.add(
                                        NegotiationHistoryEventEntity(
                                            proposalId = proposal.id,
                                            versionNumber = nextVersion,
                                            blockKey = period.blockKey,
                                            blockLabel = blockLabel,
                                            actor = actor,
                                            fieldName = "${existing.nameSnapshot} (Time)",
                                            oldValue = oldTime,
                                            proposedValue = addOnChange.proposedTimeRangesLabel,
                                            outcome = "PROPOSED",
                                            timestamp = nowMillis
                                        )
                                    )
                                }
                                if (addOnChange.proposedOfferAmount != null &&
                                    abs(addOnChange.proposedOfferAmount - existing.offerAmount) > 0.005
                                ) {
                                    events.add(
                                        NegotiationHistoryEventEntity(
                                            proposalId = proposal.id,
                                            versionNumber = nextVersion,
                                            blockKey = period.blockKey,
                                            blockLabel = blockLabel,
                                            actor = actor,
                                            fieldName = "${existing.nameSnapshot} (Price)",
                                            oldValue = "${proposal.currency} ${formatMoney(existing.offerAmount)}",
                                            proposedValue = "${proposal.currency} ${formatMoney(addOnChange.proposedOfferAmount)}",
                                            outcome = "PROPOSED",
                                            timestamp = nowMillis
                                        )
                                    )
                                }
                            }
                        }
                    }

                    val hasPendingAlterForCounterparty =
                        pendingDateIso != null || pendingOfferAmount != null || pendingAddOnList.isNotEmpty()

                    if (scheduleEdited) {
                        anyNewCounterProposed = true
                        events.add(
                            NegotiationHistoryEventEntity(
                                proposalId = proposal.id,
                                versionNumber = nextVersion,
                                blockKey = period.blockKey,
                                blockLabel = blockLabel,
                                actor = actor,
                                fieldName = "${space.name} (Schedule)",
                                oldValue = "${workingPeriod.dateIso} ${workingPeriod.startTime}–${workingPeriod.endTime}",
                                proposedValue = "${pendingDateIso ?: workingPeriod.dateIso} ${pendingStartTime ?: workingPeriod.startTime}–${pendingEndTime ?: workingPeriod.endTime}",
                                outcome = "PROPOSED",
                                timestamp = nowMillis
                            )
                        )
                    }
                    if (priceEdited) {
                        anyNewCounterProposed = true
                        events.add(
                            NegotiationHistoryEventEntity(
                                proposalId = proposal.id,
                                versionNumber = nextVersion,
                                blockKey = period.blockKey,
                                blockLabel = blockLabel,
                                actor = actor,
                                fieldName = "${space.name} (Price)",
                                oldValue = "${proposal.currency} ${formatMoney(workingPeriod.offerAmount)}",
                                proposedValue = "${proposal.currency} ${formatMoney(pendingOfferAmount!!)}",
                                outcome = "PROPOSED",
                                timestamp = nowMillis
                            )
                        )
                    }

                    workingPeriod = workingPeriod.copy(
                        attachedAddOnsJson = AddOnJsonCodec.serializePeriodAddOns(mutableAddOns),
                        removedAddOnNoticesJson = NegotiationChangeJsonCodec.serializeRemovedAddOnNotices(existingNotices),
                        pendingChangeType = if (hasPendingAlterForCounterparty) PeriodPendingChangeType.ALTER else PeriodPendingChangeType.NONE,
                        pendingDateIso = pendingDateIso,
                        pendingStartTime = pendingStartTime,
                        pendingEndTime = pendingEndTime,
                        pendingSlotStartTimesJson = pendingSlotStartTimesJson,
                        pendingSlotCount = pendingSlotCount,
                        pendingOfferAmount = pendingOfferAmount,
                        pendingProposedBy = if (hasPendingAlterForCounterparty) actor else null,
                        pendingAddOnChangesJson = NegotiationChangeJsonCodec.serializePendingAddOnChanges(pendingAddOnList)
                    )
                }
            }

            resultingPeriods.add(workingPeriod)
        }

        val activePeriods = resultingPeriods.filter { !it.isDirectlyRemoved }

        if (activePeriods.isEmpty()) {
            return NegotiationRoundResult.Invalid(
                "A proposal must keep at least one booking period. Use Reject Bid or Cancel Bid to end the entire proposal."
            )
        }

        // Prevent proposing removal of every single remaining active period
        if (activePeriods.all { it.pendingChangeType == PeriodPendingChangeType.REMOVE }) {
            return NegotiationRoundResult.Invalid(
                "Cannot propose removing every booking period. Reject or Cancel the whole proposal instead."
            )
        }

        // Prevent duplicate / overlapping slots across active committed periods on the same date
        val seenActiveSlots = mutableSetOf<String>()
        for (period in activePeriods) {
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
            totalStartingPrice = activePeriods.sumOf { p ->
                p.startingPriceSubtotal + AddOnJsonCodec.parsePeriodAddOns(p.attachedAddOnsJson).sumOf { it.startingPriceSubtotal }
            },
            totalOfferAmount = activePeriods.sumOf { p ->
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
        val targetSlotKeys = periods.filter { !it.isDirectlyRemoved }.flatMap { p ->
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

            for (otherPeriod in other.periods.filter { !it.isDirectlyRemoved }) {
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

    private fun actorLabel(actor: String?): String = when (actor) {
        NegotiationActor.OWNER -> "Owner"
        NegotiationActor.CUSTOMER -> "Customer"
        else -> "Other party"
    }

    private fun formatMoney(amount: Double): String = String.format(Locale.US, "%.2f", amount)

    private fun formatPeriodSummary(
        dateIso: String,
        startTime: String,
        endTime: String,
        offer: Double,
        currency: String
    ): String {
        return "$dateIso $startTime–$endTime • $currency ${formatMoney(offer)}"
    }

    private fun formatAddOnSummary(
        timeLabel: String,
        offer: Double,
        currency: String
    ): String {
        return if (timeLabel.isNotBlank()) {
            "$timeLabel • $currency ${formatMoney(offer)}"
        } else {
            "$currency ${formatMoney(offer)}"
        }
    }
}
