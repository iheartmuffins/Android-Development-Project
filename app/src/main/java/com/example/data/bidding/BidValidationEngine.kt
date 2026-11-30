package com.example.data.bidding

import com.example.data.model.AddOnJsonCodec
import com.example.data.model.BidPeriodEntity
import com.example.data.model.BidProposalEntity
import com.example.data.model.BidProposalStatus
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.CustomQuestionAnswerSnapshot
import com.example.data.model.CustomQuestionKind
import com.example.data.model.DateOverrideEntity
import com.example.data.model.EventSpaceEntity
import com.example.data.model.NegotiationActor
import com.example.data.model.NegotiationHistoryEventEntity
import com.example.data.model.OpenAnswerType
import com.example.data.model.PeriodAddOnSelection
import com.example.data.model.PeriodAddOnType
import com.example.data.model.SlotOverrideEntity
import com.example.data.schedule.GeneratedSlotItem
import com.example.data.schedule.ScheduleSlotCalculator
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

data class DraftBidPeriod(
    val dateIso: String,
    val startTime: String,
    val endTime: String,
    val slotStartTimes: List<String>,
    val startingPricePerSlot: Double,
    val minAcceptableBidPerSlot: Double?,
    val offerAmount: Double,
    val attachedAddOns: List<PeriodAddOnSelection> = emptyList()
) {
    val slotCount: Int get() = slotStartTimes.size
    val startingPriceSubtotal: Double get() = startingPricePerSlot * slotCount
    val addOnsStartingSubtotal: Double get() = attachedAddOns.sumOf { it.startingPriceSubtotal }
    val addOnsOfferSubtotal: Double get() = attachedAddOns.sumOf { it.offerAmount }
    val combinedStartingSubtotal: Double get() = startingPriceSubtotal + addOnsStartingSubtotal
    val combinedOfferTotal: Double get() = offerAmount + addOnsOfferSubtotal
    val minRequiredTotal: Double? get() = minAcceptableBidPerSlot?.let { it * slotCount }
}

sealed class BidValidationResult {
    data class Valid(
        val meetsPrivateMinimum: Boolean,
        val totalStartingPrice: Double,
        val totalOfferAmount: Double,
        val validatedPeriods: List<DraftBidPeriod>
    ) : BidValidationResult()

    data class Invalid(val message: String) : BidValidationResult()
}

/**
 * Pure domain validation and aggregation engine for multi-period customer proposals.
 */
object BidValidationEngine {

    const val AUTO_REJECT_DELAY_MILLIS: Long = 120_000L // 2 minutes per product spec

    private val stringListAdapter = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
        .adapter<List<String>>(Types.newParameterizedType(List::class.java, String::class.java))

    fun serializeSlotStartTimes(slotStartTimes: List<String>): String {
        return stringListAdapter.toJson(slotStartTimes)
    }

    fun parseSlotStartTimes(json: String): List<String> {
        if (json.isBlank()) return emptyList()
        return try {
            stringListAdapter.fromJson(json).orEmpty()
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Splits an arbitrary set of selected slots on the same date into clean contiguous runs
     * (e.g., 08:00–09:00 + 09:00–10:00 + 18:00–19:00 -> [08:00–10:00], [18:00–19:00]).
     */
    fun groupContiguousSlots(slots: List<GeneratedSlotItem>): List<List<GeneratedSlotItem>> {
        if (slots.isEmpty()) return emptyList()
        val sorted = slots.sortedBy { it.startTime }
        val groups = mutableListOf<MutableList<GeneratedSlotItem>>()
        for (slot in sorted) {
            val current = groups.lastOrNull()
            if (current != null && current.last().endTime == slot.startTime) {
                current.add(slot)
            } else {
                groups.add(mutableListOf(slot))
            }
        }
        return groups
    }

    /**
     * Revalidates every requested booking period against live space/date/slot availability
     * and evaluates the provider's private minimum threshold across all periods.
     */
    fun validateAndEvaluateProposal(
        space: EventSpaceEntity,
        draftPeriods: List<DraftBidPeriod>,
        activityName: String,
        activityType: String,
        plannedUseDescription: String,
        dateOverridesByDate: Map<String, DateOverrideEntity>,
        slotOverridesByDate: Map<String, Map<String, SlotOverrideEntity>>,
        existingProposalsForSpace: List<BidProposalWithPeriods> = emptyList(),
        customQuestionAnswers: List<CustomQuestionAnswerSnapshot> = emptyList(),
        allSpacesById: Map<Long, EventSpaceEntity> = emptyMap(),
        allCatalogueById: Map<Long, CatalogueItemEntity> = emptyMap(),
        allDateOverridesBySpace: Map<Long, Map<String, DateOverrideEntity>> = emptyMap(),
        allSlotOverridesBySpace: Map<Long, Map<String, Map<String, SlotOverrideEntity>>> = emptyMap(),
        allProposals: List<BidProposalWithPeriods> = existingProposalsForSpace,
        nowMillis: Long = System.currentTimeMillis()
    ): BidValidationResult {
        if (space.isDisabled) {
            return BidValidationResult.Invalid("This event space is currently disabled and not accepting proposals.")
        }
        if (draftPeriods.isEmpty()) {
            return BidValidationResult.Invalid("Add at least one booking period before submitting.")
        }
        if (activityName.isBlank()) {
            return BidValidationResult.Invalid("Enter an activity or event name.")
        }
        if (activityType.isBlank()) {
            return BidValidationResult.Invalid("Select or enter an intended activity type.")
        }
        if (plannedUseDescription.isBlank()) {
            return BidValidationResult.Invalid("Describe how you plan to use the space.")
        }

        // Validate provider-defined custom questions (required fields & numeric type)
        for (q in space.customQuestions()) {
            val answer = customQuestionAnswers.find { it.questionId == q.id }
            if (q.kind == CustomQuestionKind.FIXED) {
                val chosen = answer?.selectedOptions.orEmpty()
                if (q.isRequired && chosen.isEmpty()) {
                    return BidValidationResult.Invalid("Please select an answer for required question: \"${q.questionText}\".")
                }
                if (!q.allowMultipleSelections && chosen.size > 1) {
                    return BidValidationResult.Invalid("Only one option can be selected for \"${q.questionText}\".")
                }
            } else {
                val text = answer?.openAnswerText?.trim().orEmpty()
                if (q.isRequired && text.isBlank()) {
                    return BidValidationResult.Invalid("Please answer the required question: \"${q.questionText}\".")
                }
                if (text.isNotBlank() && q.openAnswerType == OpenAnswerType.NUMBER && text.toDoubleOrNull() == null) {
                    return BidValidationResult.Invalid("Please enter a valid number for \"${q.questionText}\".")
                }
            }
        }

        // Prevent duplicate / overlapping slots across periods on the same date
        val seenDateSlots = mutableSetOf<String>()
        for (period in draftPeriods) {
            for (slotStart in period.slotStartTimes) {
                val key = "${period.dateIso}|$slotStart"
                if (!seenDateSlots.add(key)) {
                    return BidValidationResult.Invalid(
                        "Time slot $slotStart on ${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} appears more than once in this proposal."
                    )
                }
            }
        }

        val activeSlotProposals = buildOwnerSlotProposalIndex(existingProposalsForSpace, nowMillis)
        val revalidatedPeriods = mutableListOf<DraftBidPeriod>()
        var allPeriodsMeetMinimum = true

        for (period in draftPeriods) {
            if (period.slotStartTimes.isEmpty()) {
                return BidValidationResult.Invalid("Booking period on ${period.dateIso} has no selected slots.")
            }
            if (period.offerAmount <= 0.0) {
                return BidValidationResult.Invalid("Enter a valid positive offer amount for ${period.dateIso}.")
            }

            val config = ScheduleSlotCalculator.resolveEffectiveConfig(
                space = space,
                dateIso = period.dateIso,
                override = dateOverridesByDate[period.dateIso]
            )
            if (!config.isOpen) {
                return BidValidationResult.Invalid(
                    "${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} is no longer open for booking."
                )
            }

            val liveSlots = ScheduleSlotCalculator.generateSlotsForDay(
                config = config,
                slotOverrides = slotOverridesByDate[period.dateIso].orEmpty(),
                slotProposalsByStartTime = activeSlotProposals[period.dateIso].orEmpty()
            )
            val liveSlotsByStart = liveSlots.associateBy { it.startTime }

            val matchedLiveSlots = period.slotStartTimes.map { start ->
                val live = liveSlotsByStart[start]
                    ?: return BidValidationResult.Invalid(
                        "One or more selected slots on ${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} are no longer available."
                    )
                if (!live.isEnabled) {
                    return BidValidationResult.Invalid(
                        "Slot ${live.startTime}–${live.endTime} on ${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} was turned Off by the owner."
                    )
                }
                if (!live.canToggleOff) {
                    return BidValidationResult.Invalid(
                        "Slot ${live.startTime}–${live.endTime} on ${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} is already held or reserved."
                    )
                }
                live
            }.sortedBy { it.startTime }

            // Ensure selected slots are still contiguous
            for (i in 0 until matchedLiveSlots.size - 1) {
                if (matchedLiveSlots[i].endTime != matchedLiveSlots[i + 1].startTime) {
                    return BidValidationResult.Invalid(
                        "Selected slots on ${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} must form a continuous period."
                    )
                }
            }

            val liveSubtotal = config.startingPricePerSlot * matchedLiveSlots.size
            val effectiveOffer = if (space.isBiddingEnabled) period.offerAmount else liveSubtotal
            val minPerSlot = if (space.isBiddingEnabled) config.minAcceptableBidPerSlot else null

            if (minPerSlot != null && effectiveOffer + 0.0001 < minPerSlot * matchedLiveSlots.size) {
                allPeriodsMeetMinimum = false
            }

            // Revalidate live availability and minimum thresholds for any attached add-ons on this period
            val periodStart = matchedLiveSlots.first().startTime
            val periodEnd = matchedLiveSlots.last().endTime
            val validatedAddOns = mutableListOf<PeriodAddOnSelection>()
            for (addOn in period.attachedAddOns) {
                if (addOn.offerAmount <= 0.0) {
                    return BidValidationResult.Invalid("Enter a valid positive offer for attached add-on \"${addOn.nameSnapshot}\".")
                }
                val subsetSlots = if (addOn.selectedSlotStartTimes.isNotEmpty()) {
                    val requestedSet = addOn.selectedSlotStartTimes.toSet()
                    val filtered = matchedLiveSlots.filter { it.startTime in requestedSet }
                    if (filtered.size != requestedSet.size) {
                        return BidValidationResult.Invalid(
                            "One or more chosen time slots for \"${addOn.nameSnapshot}\" are outside the main booking period."
                        )
                    }
                    filtered
                } else {
                    matchedLiveSlots
                }
                val resolvedRangeLabel = AddOnAvailabilityEngine.formatSlotRunsLabel(subsetSlots)

                when (addOn.addOnType) {
                    PeriodAddOnType.LINKED_SPACE -> {
                        val linked = allSpacesById[addOn.targetId]
                        if (linked != null) {
                            val avail = AddOnAvailabilityEngine.evaluateLinkedSpaceForSlots(
                                linkedSpace = linked,
                                dateIso = period.dateIso,
                                selectedSlots = subsetSlots,
                                dateOverridesForLinkedSpace = allDateOverridesBySpace[linked.id].orEmpty(),
                                slotOverridesForLinkedSpace = allSlotOverridesBySpace[linked.id].orEmpty(),
                                allProposals = allProposals,
                                nowMillis = nowMillis
                            )
                            if (!avail.isAvailable) {
                                return BidValidationResult.Invalid(
                                    avail.reason ?: "${addOn.nameSnapshot} is unavailable on ${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} ($resolvedRangeLabel)."
                                )
                            }
                            if (avail.minRequiredTotal != null && addOn.offerAmount + 0.0001 < avail.minRequiredTotal) {
                                allPeriodsMeetMinimum = false
                            }
                            validatedAddOns.add(
                                addOn.copy(
                                    startingPriceSubtotal = avail.startingPriceSubtotal,
                                    minRequiredTotalSnapshot = avail.minRequiredTotal,
                                    selectedTimeRangesLabel = addOn.selectedTimeRangesLabel.ifBlank { resolvedRangeLabel },
                                    selectedSlotStartTimes = subsetSlots.map { it.startTime }
                                )
                            )
                        } else {
                            validatedAddOns.add(addOn)
                        }
                    }
                    else -> {
                        val item = allCatalogueById[addOn.targetId]
                        if (item != null) {
                            val avail = AddOnAvailabilityEngine.evaluateCatalogueItemForSlots(
                                item = item,
                                dateIso = period.dateIso,
                                selectedSlots = subsetSlots,
                                allProposals = allProposals,
                                nowMillis = nowMillis
                            )
                            if (!avail.isAvailable) {
                                return BidValidationResult.Invalid(
                                    avail.reason ?: "${addOn.nameSnapshot} is unavailable on ${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} ($resolvedRangeLabel)."
                                )
                            }
                            if (avail.minRequiredTotal != null && addOn.offerAmount + 0.0001 < avail.minRequiredTotal) {
                                allPeriodsMeetMinimum = false
                            }
                            validatedAddOns.add(
                                addOn.copy(
                                    startingPriceSubtotal = avail.startingPriceSubtotal,
                                    minRequiredTotalSnapshot = avail.minRequiredTotal,
                                    selectedTimeRangesLabel = addOn.selectedTimeRangesLabel.ifBlank { resolvedRangeLabel },
                                    selectedSlotStartTimes = subsetSlots.map { it.startTime }
                                )
                            )
                        } else {
                            validatedAddOns.add(addOn)
                        }
                    }
                }
            }

            revalidatedPeriods.add(
                DraftBidPeriod(
                    dateIso = period.dateIso,
                    startTime = periodStart,
                    endTime = periodEnd,
                    slotStartTimes = matchedLiveSlots.map { it.startTime },
                    startingPricePerSlot = config.startingPricePerSlot,
                    minAcceptableBidPerSlot = minPerSlot,
                    offerAmount = effectiveOffer,
                    attachedAddOns = validatedAddOns
                )
            )
        }

        val totalStarting = revalidatedPeriods.sumOf { it.combinedStartingSubtotal }
        val totalOffer = revalidatedPeriods.sumOf { it.combinedOfferTotal }

        return BidValidationResult.Valid(
            meetsPrivateMinimum = allPeriodsMeetMinimum,
            totalStartingPrice = totalStarting,
            totalOfferAmount = totalOffer,
            validatedPeriods = revalidatedPeriods
        )
    }

    /**
     * Creates Room entities for a validated proposal.
     * Below-minimum proposals remain PENDING_REVIEW for the customer during the 2-minute window
     * and carry autoRejectAtMillis = submittedAt + 2 minutes.
     */
    fun buildEntitiesForSubmission(
        space: EventSpaceEntity,
        validation: BidValidationResult.Valid,
        activityName: String,
        activityType: String,
        plannedUseDescription: String,
        expectedAttendees: Int?,
        setupEquipmentNotes: String,
        submittedAtMillis: Long = System.currentTimeMillis(),
        bidderName: String = "Alex Rivera",
        bidderEmail: String = "alex.rivera@example.com",
        bidderPhone: String = "+1 415 555 0148",
        customerContactSharingEnabled: Boolean = false,
        ownerContactName: String = "Meridian Hospitality Group",
        ownerContactEmail: String = "maya.lin@venuebay.com",
        ownerContactPhone: String = "+1 415 890 2311",
        customQuestionAnswers: List<CustomQuestionAnswerSnapshot> = emptyList()
    ): Pair<BidProposalEntity, List<BidPeriodEntity>> {
        val autoRejectAt = if (validation.meetsPrivateMinimum) {
            null
        } else {
            submittedAtMillis + AUTO_REJECT_DELAY_MILLIS
        }

        val primaryCoverUri = space.allImageUris().firstOrNull() ?: space.coverImageUri

        val proposal = BidProposalEntity(
            spaceId = space.id,
            spaceNameSnapshot = space.name,
            spaceCoverImageUriSnapshot = primaryCoverUri,
            spaceTypeSnapshot = space.spaceType,
            bidderName = bidderName.trim().ifBlank { "Alex Rivera" },
            bidderEmail = bidderEmail.trim().ifBlank { "alex.rivera@example.com" },
            bidderPhone = bidderPhone.trim().ifBlank { "+1 415 555 0148" },
            ownerContactName = ownerContactName.trim().ifBlank { "Meridian Hospitality Group" },
            ownerContactEmail = ownerContactEmail.trim().ifBlank { "maya.lin@venuebay.com" },
            ownerContactPhone = ownerContactPhone.trim().ifBlank { "+1 415 890 2311" },
            customerContactSharingEnabled = customerContactSharingEnabled,
            currency = space.currency,
            activityName = activityName.trim(),
            activityType = activityType.trim(),
            plannedUseDescription = plannedUseDescription.trim(),
            expectedAttendees = expectedAttendees,
            setupEquipmentNotes = setupEquipmentNotes.trim(),
            customQuestionAnswersJson = AddOnJsonCodec.serializeQuestionAnswers(customQuestionAnswers),
            totalStartingPrice = validation.totalStartingPrice,
            totalOfferAmount = validation.totalOfferAmount,
            isPlatformPaymentsSnapshot = space.isPlatformPaymentsEnabled,
            paymentGateTimerMinutesSnapshot = space.paymentGateTimerMinutes,
            refundCutoffDaysSnapshot = space.refundCutoffDays,
            status = BidProposalStatus.PENDING_REVIEW,
            currentVersion = 1,
            awaitingParty = NegotiationActor.OWNER,
            submittedAt = submittedAtMillis,
            autoRejectAtMillis = autoRejectAt,
            updatedAt = submittedAtMillis
        )

        val periods = validation.validatedPeriods.mapIndexed { index, period ->
            BidPeriodEntity(
                spaceId = space.id,
                blockKey = "period_${index + 1}",
                dateIso = period.dateIso,
                startTime = period.startTime,
                endTime = period.endTime,
                slotStartTimesJson = serializeSlotStartTimes(period.slotStartTimes),
                slotCount = period.slotCount,
                startingPricePerSlot = period.startingPricePerSlot,
                startingPriceSubtotal = period.startingPriceSubtotal,
                offerAmount = period.offerAmount,
                minRequiredTotalSnapshot = period.minRequiredTotal,
                attachedAddOnsJson = AddOnJsonCodec.serializePeriodAddOns(period.attachedAddOns)
            )
        }

        return proposal to periods
    }

    fun buildInitialHistoryEvents(
        proposal: BidProposalEntity,
        periods: List<BidPeriodEntity>
    ): List<NegotiationHistoryEventEntity> {
        return periods.map { period ->
            NegotiationHistoryEventEntity(
                proposalId = proposal.id,
                versionNumber = 1,
                blockKey = period.blockKey,
                blockLabel = "${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} (${period.startTime}–${period.endTime})",
                actor = NegotiationActor.CUSTOMER,
                fieldName = "Initial Booking Period",
                oldValue = "—",
                proposedValue = "${period.dateIso} ${period.startTime}–${period.endTime} • ${proposal.currency} ${String.format(java.util.Locale.US, "%.2f", period.offerAmount)}",
                outcome = "SUBMITTED",
                timestamp = proposal.submittedAt
            )
        }
    }

    /**
     * Returns whether a proposal should appear as an active owner-visible bid/hold/reservation.
     * Proposals queued for below-minimum auto-rejection are excluded from the owner's active queue.
     */
    fun isVisibleInOwnerSchedule(proposal: BidProposalEntity): Boolean {
        if (proposal.autoRejectAtMillis != null && proposal.status == BidProposalStatus.PENDING_REVIEW) {
            return false
        }
        return BidProposalStatus.isActiveNegotiation(proposal.status) ||
            BidProposalStatus.isConfirmedOrHeld(proposal.status)
    }

    /**
     * Resolves the effective customer-facing status of a proposal at a given timestamp.
     */
    fun effectiveCustomerStatus(
        proposal: BidProposalEntity,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        if (proposal.status == BidProposalStatus.PENDING_REVIEW &&
            proposal.autoRejectAtMillis != null &&
            nowMillis >= proposal.autoRejectAtMillis
        ) {
            return BidProposalStatus.AUTO_REJECTED
        }
        return proposal.status
    }

    /**
     * Indexes owner-visible proposals by dateIso -> slotStartTime -> proposals covering that slot.
     */
    fun buildOwnerSlotProposalIndex(
        proposals: List<BidProposalWithPeriods>,
        nowMillis: Long = System.currentTimeMillis()
    ): Map<String, Map<String, List<BidProposalWithPeriods>>> {
        val result = mutableMapOf<String, MutableMap<String, MutableList<BidProposalWithPeriods>>>()
        for (item in proposals) {
            val effectiveStatus = effectiveCustomerStatus(item.proposal, nowMillis)
            val normalizedProposal = if (effectiveStatus != item.proposal.status) {
                item.proposal.copy(status = effectiveStatus)
            } else {
                item.proposal
            }
            if (!isVisibleInOwnerSchedule(normalizedProposal)) continue

            for (period in item.periods) {
                val dateMap = result.getOrPut(period.dateIso) { mutableMapOf() }
                val startTimes = parseSlotStartTimes(period.slotStartTimesJson)
                for (slotStart in startTimes) {
                    val slotList = dateMap.getOrPut(slotStart) { mutableListOf() }
                    if (slotList.none { it.proposal.id == item.proposal.id }) {
                        slotList.add(item)
                    }
                }
            }
        }
        return result
    }
}
