package com.example

import com.example.data.bidding.BidValidationEngine
import com.example.data.bidding.BidValidationResult
import com.example.data.bidding.DraftBidPeriod
import com.example.data.model.BidProposalStatus
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.DateOverrideEntity
import com.example.data.model.EventSpaceEntity
import com.example.data.model.OperatingWindow
import com.example.data.model.SlotOverrideEntity
import com.example.data.schedule.ScheduleSlotCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BidValidationEngineTest {

    private fun sampleSpace(
        isBiddingEnabled: Boolean = true,
        startingPrice: Double = 100.0,
        minBid: Double? = 80.0
    ): EventSpaceEntity {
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
            startingPricePerSlot = startingPrice,
            currency = "USD",
            isBiddingEnabled = isBiddingEnabled,
            minAcceptableBidPerSlot = minBid
        )
    }

    @Test
    fun `valid multi-period proposal meeting minimums sets no auto-reject timer and sums date-level pricing`() {
        val space = sampleSpace(startingPrice = 100.0, minBid = 80.0)
        // 2026-11-17 (Tue) default $100/slot, 2026-11-18 (Wed) overridden to $150/slot (min $120)
        val wedOverride = DateOverrideEntity(
            id = "1_2026-11-18",
            spaceId = 1L,
            dateIso = "2026-11-18",
            startingPriceOverride = 150.0,
            minAcceptableBidOverride = 120.0
        )
        val periods = listOf(
            DraftBidPeriod(
                dateIso = "2026-11-17",
                startTime = "09:00",
                endTime = "11:00",
                slotStartTimes = listOf("09:00", "10:00"),
                startingPricePerSlot = 100.0,
                minAcceptableBidPerSlot = 80.0,
                offerAmount = 180.0
            ),
            DraftBidPeriod(
                dateIso = "2026-11-18",
                startTime = "13:00",
                endTime = "15:00",
                slotStartTimes = listOf("13:00", "14:00"),
                startingPricePerSlot = 150.0,
                minAcceptableBidPerSlot = 120.0,
                offerAmount = 260.0
            )
        )

        val result = BidValidationEngine.validateAndEvaluateProposal(
            space = space,
            draftPeriods = periods,
            activityName = "Design Summit",
            activityType = "Conference",
            plannedUseDescription = "Two-day team workshop",
            dateOverridesByDate = mapOf("2026-11-18" to wedOverride),
            slotOverridesByDate = emptyMap()
        )

        assertTrue(result is BidValidationResult.Valid)
        val valid = result as BidValidationResult.Valid
        assertTrue(valid.meetsPrivateMinimum)
        assertEquals(500.0, valid.totalStartingPrice, 0.001)
        assertEquals(440.0, valid.totalOfferAmount, 0.001)

        val (proposal, periodEntities) = BidValidationEngine.buildEntitiesForSubmission(
            space = space,
            validation = valid,
            activityName = "Design Summit",
            activityType = "Conference",
            plannedUseDescription = "Two-day team workshop",
            expectedAttendees = 40,
            setupEquipmentNotes = "",
            submittedAtMillis = 1_000_000L
        )
        assertNull(proposal.autoRejectAtMillis)
        assertTrue(BidValidationEngine.isVisibleInOwnerSchedule(proposal))
        assertEquals(2, periodEntities.size)
    }

    @Test
    fun `below-minimum offer on any single period schedules 2-minute whole-proposal auto-rejection and hides from owner`() {
        val space = sampleSpace(startingPrice = 100.0, minBid = 80.0)
        val periods = listOf(
            DraftBidPeriod(
                dateIso = "2026-11-17",
                startTime = "09:00",
                endTime = "11:00",
                slotStartTimes = listOf("09:00", "10:00"),
                startingPricePerSlot = 100.0,
                minAcceptableBidPerSlot = 80.0,
                offerAmount = 200.0 // above $160 minimum
            ),
            DraftBidPeriod(
                dateIso = "2026-11-18",
                startTime = "09:00",
                endTime = "11:00",
                slotStartTimes = listOf("09:00", "10:00"),
                startingPricePerSlot = 100.0,
                minAcceptableBidPerSlot = 80.0,
                offerAmount = 140.0 // below $160 minimum
            )
        )

        val result = BidValidationEngine.validateAndEvaluateProposal(
            space = space,
            draftPeriods = periods,
            activityName = "Budget Meetup",
            activityType = "Meetup",
            plannedUseDescription = "Networking session",
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap()
        ) as BidValidationResult.Valid

        assertFalse(result.meetsPrivateMinimum)

        val submittedAt = 5_000_000L
        val (proposal, _) = BidValidationEngine.buildEntitiesForSubmission(
            space = space,
            validation = result,
            activityName = "Budget Meetup",
            activityType = "Meetup",
            plannedUseDescription = "Networking session",
            expectedAttendees = null,
            setupEquipmentNotes = "",
            submittedAtMillis = submittedAt
        )
        assertNotNull(proposal.autoRejectAtMillis)
        assertEquals(submittedAt + 120_000L, proposal.autoRejectAtMillis)
        assertFalse(BidValidationEngine.isVisibleInOwnerSchedule(proposal))

        // Before 2 minutes -> still pending for customer
        assertEquals(
            BidProposalStatus.PENDING_REVIEW,
            BidValidationEngine.effectiveCustomerStatus(proposal, submittedAt + 60_000L)
        )
        // At 2 minutes -> auto-rejected
        assertEquals(
            BidProposalStatus.AUTO_REJECTED,
            BidValidationEngine.effectiveCustomerStatus(proposal, submittedAt + 120_000L)
        )
    }

    @Test
    fun `live slot revalidation rejects proposal if a selected slot was disabled by owner`() {
        val space = sampleSpace()
        val disabledSlot = SlotOverrideEntity(
            id = "1_2026-11-17_10:00",
            spaceId = 1L,
            dateIso = "2026-11-17",
            startTime = "10:00",
            endTime = "11:00",
            isEnabled = false
        )
        val periods = listOf(
            DraftBidPeriod(
                dateIso = "2026-11-17",
                startTime = "09:00",
                endTime = "11:00",
                slotStartTimes = listOf("09:00", "10:00"),
                startingPricePerSlot = 100.0,
                minAcceptableBidPerSlot = 80.0,
                offerAmount = 200.0
            )
        )

        val result = BidValidationEngine.validateAndEvaluateProposal(
            space = space,
            draftPeriods = periods,
            activityName = "Workshop",
            activityType = "Workshop",
            plannedUseDescription = "Hands-on training",
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = mapOf("2026-11-17" to mapOf("10:00" to disabledSlot))
        )

        assertTrue(result is BidValidationResult.Invalid)
        assertTrue((result as BidValidationResult.Invalid).message.contains("turned Off"))
    }

    @Test
    fun `allows multiple non-overlapping booking periods on the same date and rejects overlapping slots`() {
        val space = sampleSpace()
        val p1 = DraftBidPeriod("2026-11-17", "09:00", "10:00", listOf("09:00"), 100.0, 80.0, 100.0)
        val p2 = DraftBidPeriod("2026-11-17", "15:00", "16:00", listOf("15:00"), 100.0, 80.0, 100.0)

        val validResult = BidValidationEngine.validateAndEvaluateProposal(
            space = space,
            draftPeriods = listOf(p1, p2),
            activityName = "Split Event",
            activityType = "Seminar",
            plannedUseDescription = "Morning and afternoon sessions",
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap()
        )
        assertTrue(validResult is BidValidationResult.Valid)
        val valid = validResult as BidValidationResult.Valid
        assertEquals(2, valid.validatedPeriods.size)
        assertEquals(200.0, valid.totalOfferAmount, 0.001)

        // Overlapping slot on the same date must still be rejected
        val overlapping = DraftBidPeriod("2026-11-17", "09:00", "11:00", listOf("09:00", "10:00"), 100.0, 80.0, 200.0)
        val invalidResult = BidValidationEngine.validateAndEvaluateProposal(
            space = space,
            draftPeriods = listOf(p1, overlapping),
            activityName = "Overlap Event",
            activityType = "Seminar",
            plannedUseDescription = "Duplicate slot attempt",
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap()
        )
        assertTrue(invalidResult is BidValidationResult.Invalid)
    }

    @Test
    fun `groupContiguousSlots splits disconnected selections into clean blocks and merges adjacent slots`() {
        val space = sampleSpace()
        val config = ScheduleSlotCalculator.resolveEffectiveConfig(space, "2026-11-17", null)
        val allSlots = ScheduleSlotCalculator.generateSlotsForDay(config, emptyMap(), emptyMap())
        val selected = allSlots.filter { it.startTime in setOf("09:00", "10:00", "15:00") }

        val groups = BidValidationEngine.groupContiguousSlots(selected)
        assertEquals(2, groups.size)
        assertEquals(listOf("09:00", "10:00"), groups[0].map { it.startTime })
        assertEquals(listOf("15:00"), groups[1].map { it.startTime })
    }

    @Test
    fun `owner slot proposal index maps multi-slot proposals across every covered slot`() {
        val space = sampleSpace()
        val periods = listOf(
            DraftBidPeriod("2026-11-17", "09:00", "12:00", listOf("09:00", "10:00", "11:00"), 100.0, 80.0, 300.0)
        )
        val valid = BidValidationEngine.validateAndEvaluateProposal(
            space = space,
            draftPeriods = periods,
            activityName = "Town Hall",
            activityType = "Conference",
            plannedUseDescription = "Company all-hands",
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap()
        ) as BidValidationResult.Valid

        val (proposal, periodEntities) = BidValidationEngine.buildEntitiesForSubmission(
            space = space,
            validation = valid,
            activityName = "Town Hall",
            activityType = "Conference",
            plannedUseDescription = "Company all-hands",
            expectedAttendees = 60,
            setupEquipmentNotes = ""
        )
        val withPeriods = BidProposalWithPeriods(proposal.copy(id = 42L), periodEntities)
        val index = BidValidationEngine.buildOwnerSlotProposalIndex(listOf(withPeriods))

        assertEquals(1, index["2026-11-17"]?.get("09:00")?.size)
        assertEquals(1, index["2026-11-17"]?.get("10:00")?.size)
        assertEquals(1, index["2026-11-17"]?.get("11:00")?.size)
        assertNull(index["2026-11-17"]?.get("12:00"))
    }
}
