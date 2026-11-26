package com.example

import com.example.data.bidding.BidValidationEngine
import com.example.data.bidding.GateExclusivityResult
import com.example.data.bidding.IncomingDecision
import com.example.data.bidding.NegotiationEngine
import com.example.data.bidding.NegotiationRoundResult
import com.example.data.bidding.StagedBlockResponse
import com.example.data.model.BidPeriodEntity
import com.example.data.model.BidProposalEntity
import com.example.data.model.BidProposalStatus
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.EventSpaceEntity
import com.example.data.model.NegotiationActor
import com.example.data.model.OperatingWindow
import com.example.data.model.PeriodPendingChangeType
import com.example.data.schedule.ScheduleSlotCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NegotiationEngineTest {

    private fun sampleSpace(): EventSpaceEntity {
        val windows = listOf(
            OperatingWindow(
                startTime = "09:00",
                endTime = "17:00",
                daysOfWeek = listOf("MON", "TUE", "WED", "THU", "FRI")
            )
        )
        return EventSpaceEntity(
            id = 1L,
            name = "Grand Oak Ballroom",
            operatingWindowsJson = ScheduleSlotCalculator.serializeWindowsJson(windows),
            slotDurationAmount = 1,
            slotDurationUnit = "HOURS",
            startingPricePerSlot = 100.0,
            currency = "USD",
            isBiddingEnabled = true,
            minAcceptableBidPerSlot = 80.0
        )
    }

    private fun sampleProposal(
        id: Long = 10L,
        status: String = BidProposalStatus.PENDING_REVIEW,
        awaitingParty: String = NegotiationActor.OWNER,
        currentVersion: Int = 1,
        gateExpiresAtMillis: Long? = null
    ): BidProposalEntity {
        return BidProposalEntity(
            id = id,
            spaceId = 1L,
            spaceNameSnapshot = "Grand Oak Ballroom",
            currency = "USD",
            isPlatformPaymentsSnapshot = true,
            paymentGateTimerMinutesSnapshot = 30,
            refundCutoffDaysSnapshot = 7,
            activityName = "Product Summit",
            activityType = "Conference",
            plannedUseDescription = "Two-day team summit",
            totalStartingPrice = 400.0,
            totalOfferAmount = 380.0,
            status = status,
            currentVersion = currentVersion,
            awaitingParty = awaitingParty,
            gateExpiresAtMillis = gateExpiresAtMillis
        )
    }

    private fun samplePeriod(
        id: Long,
        proposalId: Long = 10L,
        blockKey: String,
        dateIso: String,
        startTime: String = "09:00",
        endTime: String = "11:00",
        slots: List<String> = listOf("09:00", "10:00"),
        offerAmount: Double = 190.0
    ): BidPeriodEntity {
        return BidPeriodEntity(
            id = id,
            proposalId = proposalId,
            spaceId = 1L,
            blockKey = blockKey,
            dateIso = dateIso,
            startTime = startTime,
            endTime = endTime,
            slotStartTimesJson = BidValidationEngine.serializeSlotStartTimes(slots),
            slotCount = slots.size,
            startingPricePerSlot = 100.0,
            startingPriceSubtotal = slots.size * 100.0,
            offerAmount = offerAmount,
            minRequiredTotalSnapshot = slots.size * 80.0
        )
    }

    @Test
    fun `owner alteration stays non-destructive until customer accepts and transitions to TERMS_AGREED`() {
        val space = sampleSpace()
        val proposal = sampleProposal()
        val period1 = samplePeriod(id = 1L, blockKey = "block_1", dateIso = "2026-11-17", offerAmount = 180.0)

        // Round 1 -> 2: Owner proposes shifting 09:00-11:00 to 13:00-15:00 at $220
        val ownerRound = NegotiationEngine.applyNegotiationRound(
            proposal = proposal,
            periods = listOf(period1),
            space = space,
            actor = NegotiationActor.OWNER,
            stagedByBlockKey = mapOf(
                "block_1" to StagedBlockResponse(
                    counterChangeType = PeriodPendingChangeType.ALTER,
                    counterDateIso = "2026-11-17",
                    counterSlotStartTimes = listOf("13:00", "14:00"),
                    counterOfferAmount = 220.0
                )
            ),
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap(),
            nowMillis = 1_000L
        )
        assertTrue(ownerRound is NegotiationRoundResult.Success)
        val v2 = ownerRound as NegotiationRoundResult.Success

        assertEquals(2, v2.updatedProposal.currentVersion)
        assertEquals(BidProposalStatus.COUNTER_BY_OWNER, v2.updatedProposal.status)
        assertEquals(NegotiationActor.CUSTOMER, v2.updatedProposal.awaitingParty)
        // Active period values must remain untouched until accepted
        val v2Period = v2.updatedPeriods.single()
        assertEquals("09:00", v2Period.startTime)
        assertEquals(180.0, v2Period.offerAmount, 0.001)
        assertEquals(PeriodPendingChangeType.ALTER, v2Period.pendingChangeType)
        assertEquals("13:00", v2Period.pendingStartTime)
        assertEquals(220.0, v2Period.pendingOfferAmount!!, 0.001)
        assertEquals("PROPOSED", v2.historyEvents.single().outcome)

        // Round 2 -> 3: Customer accepts the incoming alteration
        val customerRound = NegotiationEngine.applyNegotiationRound(
            proposal = v2.updatedProposal,
            periods = v2.updatedPeriods,
            space = space,
            actor = NegotiationActor.CUSTOMER,
            stagedByBlockKey = mapOf(
                "block_1" to StagedBlockResponse(incomingDecision = IncomingDecision.ACCEPT)
            ),
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap(),
            nowMillis = 2_000L
        )
        assertTrue(customerRound is NegotiationRoundResult.Success)
        val v3 = customerRound as NegotiationRoundResult.Success

        assertEquals(3, v3.updatedProposal.currentVersion)
        assertEquals(BidProposalStatus.TERMS_AGREED, v3.updatedProposal.status)
        assertEquals(NegotiationActor.OWNER, v3.updatedProposal.awaitingParty)
        assertEquals(220.0, v3.updatedProposal.totalOfferAmount, 0.001)

        val v3Period = v3.updatedPeriods.single()
        assertEquals("13:00", v3Period.startTime)
        assertEquals("15:00", v3Period.endTime)
        assertEquals(220.0, v3Period.offerAmount, 0.001)
        assertEquals(PeriodPendingChangeType.NONE, v3Period.pendingChangeType)
        assertTrue(v3.historyEvents.any { it.outcome == "ACCEPTED_APPLIED" })
        assertTrue(v3.historyEvents.any { it.outcome == "TERMS_AGREED" })
    }

    @Test
    fun `customer rejecting owner alteration preserves original values and logs REJECTED_KEPT`() {
        val space = sampleSpace()
        val proposal = sampleProposal()
        val period1 = samplePeriod(id = 1L, blockKey = "block_1", dateIso = "2026-11-17", offerAmount = 180.0)

        val v2 = NegotiationEngine.applyNegotiationRound(
            proposal = proposal,
            periods = listOf(period1),
            space = space,
            actor = NegotiationActor.OWNER,
            stagedByBlockKey = mapOf(
                "block_1" to StagedBlockResponse(
                    counterChangeType = PeriodPendingChangeType.ALTER,
                    counterDateIso = "2026-11-17",
                    counterSlotStartTimes = listOf("09:00", "10:00"),
                    counterOfferAmount = 250.0
                )
            ),
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap(),
            nowMillis = 1_000L
        ) as NegotiationRoundResult.Success

        val v3 = NegotiationEngine.applyNegotiationRound(
            proposal = v2.updatedProposal,
            periods = v2.updatedPeriods,
            space = space,
            actor = NegotiationActor.CUSTOMER,
            stagedByBlockKey = mapOf(
                "block_1" to StagedBlockResponse(incomingDecision = IncomingDecision.REJECT)
            ),
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap(),
            nowMillis = 2_000L
        ) as NegotiationRoundResult.Success

        assertEquals(BidProposalStatus.COUNTER_BY_CUSTOMER, v3.updatedProposal.status)
        assertEquals(NegotiationActor.OWNER, v3.updatedProposal.awaitingParty)
        assertEquals(180.0, v3.updatedPeriods.single().offerAmount, 0.001)
        assertEquals(PeriodPendingChangeType.NONE, v3.updatedPeriods.single().pendingChangeType)
        assertEquals("REJECTED_KEPT", v3.historyEvents.single().outcome)
    }

    @Test
    fun `accepting block removal omits block from active periods while preserving immutable history`() {
        val space = sampleSpace()
        val proposal = sampleProposal()
        val p1 = samplePeriod(id = 1L, blockKey = "block_1", dateIso = "2026-11-17", offerAmount = 190.0)
        val p2 = samplePeriod(id = 2L, blockKey = "block_2", dateIso = "2026-11-18", offerAmount = 190.0)

        val v2 = NegotiationEngine.applyNegotiationRound(
            proposal = proposal,
            periods = listOf(p1, p2),
            space = space,
            actor = NegotiationActor.OWNER,
            stagedByBlockKey = mapOf(
                "block_2" to StagedBlockResponse(counterChangeType = PeriodPendingChangeType.REMOVE)
            ),
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap(),
            nowMillis = 1_000L
        ) as NegotiationRoundResult.Success

        assertEquals(2, v2.updatedPeriods.size)

        // Accepting removal removes block_2 cleanly
        val v3Accepted = NegotiationEngine.applyNegotiationRound(
            proposal = v2.updatedProposal,
            periods = v2.updatedPeriods,
            space = space,
            actor = NegotiationActor.CUSTOMER,
            stagedByBlockKey = mapOf(
                "block_2" to StagedBlockResponse(incomingDecision = IncomingDecision.ACCEPT)
            ),
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap(),
            nowMillis = 2_000L
        ) as NegotiationRoundResult.Success

        assertEquals(1, v3Accepted.updatedPeriods.size)
        assertEquals("block_1", v3Accepted.updatedPeriods.single().blockKey)
        assertEquals(190.0, v3Accepted.updatedProposal.totalOfferAmount, 0.001)
        assertEquals(BidProposalStatus.TERMS_AGREED, v3Accepted.updatedProposal.status)
        assertTrue(v3Accepted.historyEvents.any { it.blockKey == "block_2" && it.outcome == "REMOVED" })

        // Rejecting removal keeps block_2 intact
        val v3Rejected = NegotiationEngine.applyNegotiationRound(
            proposal = v2.updatedProposal,
            periods = v2.updatedPeriods,
            space = space,
            actor = NegotiationActor.CUSTOMER,
            stagedByBlockKey = mapOf(
                "block_2" to StagedBlockResponse(incomingDecision = IncomingDecision.REJECT)
            ),
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap(),
            nowMillis = 2_000L
        ) as NegotiationRoundResult.Success

        assertEquals(2, v3Rejected.updatedPeriods.size)
        assertTrue(v3Rejected.historyEvents.any { it.blockKey == "block_2" && it.outcome == "REJECTED_KEPT" })
    }

    @Test
    fun `cannot propose removing the last remaining booking period`() {
        val space = sampleSpace()
        val proposal = sampleProposal()
        val onlyPeriod = samplePeriod(id = 1L, blockKey = "block_1", dateIso = "2026-11-17")

        val result = NegotiationEngine.applyNegotiationRound(
            proposal = proposal,
            periods = listOf(onlyPeriod),
            space = space,
            actor = NegotiationActor.OWNER,
            stagedByBlockKey = mapOf(
                "block_1" to StagedBlockResponse(counterChangeType = PeriodPendingChangeType.REMOVE)
            ),
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap(),
            nowMillis = 1_000L
        )

        assertTrue(result is NegotiationRoundResult.Invalid)
    }

    @Test
    fun `gate exclusivity blocks overlapping active holds and confirmed bookings but allows expired or non-overlapping slots`() {
        val targetProposal = sampleProposal(id = 10L, status = BidProposalStatus.TERMS_AGREED)
        val targetPeriods = listOf(
            samplePeriod(id = 1L, proposalId = 10L, blockKey = "b1", dateIso = "2026-11-17", slots = listOf("09:00", "10:00"))
        )

        val competingActiveGate = BidProposalWithPeriods(
            proposal = sampleProposal(
                id = 11L,
                status = BidProposalStatus.ACCEPTED_AWAITING_PAYMENT,
                gateExpiresAtMillis = 50_000L
            ),
            periods = listOf(
                samplePeriod(id = 2L, proposalId = 11L, blockKey = "c1", dateIso = "2026-11-17", slots = listOf("10:00", "11:00"))
            )
        )

        val blockedByActiveGate = NegotiationEngine.checkGateExclusivity(
            proposal = targetProposal,
            periods = targetPeriods,
            allProposalsForSpace = listOf(competingActiveGate),
            nowMillis = 10_000L
        )
        assertTrue(blockedByActiveGate is GateExclusivityResult.Blocked)

        // Once the competing gate expires, exclusivity is Clear
        val clearAfterExpiry = NegotiationEngine.checkGateExclusivity(
            proposal = targetProposal,
            periods = targetPeriods,
            allProposalsForSpace = listOf(competingActiveGate),
            nowMillis = 60_000L
        )
        assertTrue(clearAfterExpiry is GateExclusivityResult.Clear)

        // Confirmed PAID booking overlapping slot blocks unconditionally
        val competingPaid = BidProposalWithPeriods(
            proposal = sampleProposal(id = 12L, status = BidProposalStatus.PAID),
            periods = listOf(
                samplePeriod(id = 3L, proposalId = 12L, blockKey = "d1", dateIso = "2026-11-17", slots = listOf("09:00"))
            )
        )
        val blockedByPaid = NegotiationEngine.checkGateExclusivity(
            proposal = targetProposal,
            periods = targetPeriods,
            allProposalsForSpace = listOf(competingPaid),
            nowMillis = 60_000L
        )
        assertTrue(blockedByPaid is GateExclusivityResult.Blocked)

        // Non-overlapping slots are Clear
        val nonOverlappingPaid = BidProposalWithPeriods(
            proposal = sampleProposal(id = 13L, status = BidProposalStatus.RESERVED),
            periods = listOf(
                samplePeriod(id = 4L, proposalId = 13L, blockKey = "e1", dateIso = "2026-11-17", slots = listOf("13:00", "14:00"))
            )
        )
        val clearNonOverlapping = NegotiationEngine.checkGateExclusivity(
            proposal = targetProposal,
            periods = targetPeriods,
            allProposalsForSpace = listOf(nonOverlappingPaid),
            nowMillis = 60_000L
        )
        assertTrue(clearNonOverlapping is GateExclusivityResult.Clear)
    }
}
