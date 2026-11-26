package com.example

import com.example.data.model.BidPeriodEntity
import com.example.data.model.BidProposalEntity
import com.example.data.model.BidProposalStatus
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.EventSpaceEntity
import com.example.data.model.OperatingWindow
import com.example.data.model.SlotOverrideEntity
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.customer.MarketplaceFilterEngine
import com.example.ui.customer.MarketplaceFilterState
import com.example.ui.customer.MarketplaceScheduleSnapshot
import org.junit.Assert.assertEquals
import org.junit.Test

class MarketplaceFilterEngineTest {

    private fun sampleSpaces(): List<EventSpaceEntity> {
        val weekdayWindows = ScheduleSlotCalculator.serializeWindowsJson(
            listOf(
                OperatingWindow(
                    startTime = "09:00",
                    endTime = "17:00",
                    daysOfWeek = listOf("MON", "TUE", "WED", "THU", "FRI")
                )
            )
        )
        val eveningWindows = ScheduleSlotCalculator.serializeWindowsJson(
            listOf(
                OperatingWindow(
                    startTime = "14:00",
                    endTime = "22:00",
                    daysOfWeek = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
                )
            )
        )

        return listOf(
            EventSpaceEntity(
                id = 1L,
                name = "Grand Oak Ballroom",
                description = "Elegant hall",
                tags = listOf("Weddings", "Corporate"),
                spaceType = "Indoor",
                capacity = 250,
                customSpecifications = mapOf("Audio/Visual" to "4K Projector", "Parking" to "Valet"),
                address = "420 Pine St, Financial District, San Francisco",
                operatingWindowsJson = weekdayWindows,
                slotDurationAmount = 1,
                slotDurationUnit = "HOURS",
                startingPricePerSlot = 150.0,
                isBiddingEnabled = true,
                isPlatformPaymentsEnabled = true
            ),
            EventSpaceEntity(
                id = 2L,
                name = "Downtown Creative Studio",
                description = "Bright loft",
                tags = listOf("Workshops", "Photography"),
                spaceType = "Hybrid",
                capacity = 80,
                customSpecifications = mapOf("Lighting" to "Skylights"),
                address = "88 Howard St, SoMa, San Francisco",
                operatingWindowsJson = eveningWindows,
                slotDurationAmount = 1,
                slotDurationUnit = "HOURS",
                startingPricePerSlot = 95.0,
                isBiddingEnabled = true,
                isPlatformPaymentsEnabled = false
            )
        )
    }

    @Test
    fun filtersByMinMaxGuestsAndMinMaxPrice() {
        val spaces = sampleSpaces()
        val guestFiltered = MarketplaceFilterEngine.filterAndSortSpaces(
            activeSpaces = spaces,
            filter = MarketplaceFilterState(minGuests = 50, maxGuests = 100)
        )
        assertEquals(listOf(2L), guestFiltered.map { it.id })

        val priceFiltered = MarketplaceFilterEngine.filterAndSortSpaces(
            activeSpaces = spaces,
            filter = MarketplaceFilterState(minPricePerSlot = 100.0, maxPricePerSlot = 200.0)
        )
        assertEquals(listOf(1L), priceFiltered.map { it.id })
    }

    @Test
    fun filtersBySpaceTypeTagsAndSpecifications() {
        val spaces = sampleSpaces()
        val indoorOnly = MarketplaceFilterEngine.filterAndSortSpaces(
            activeSpaces = spaces,
            filter = MarketplaceFilterState(selectedSpaceTypes = setOf("Indoor"))
        )
        assertEquals(listOf(1L), indoorOnly.map { it.id })

        val lightingSpecOnly = MarketplaceFilterEngine.filterAndSortSpaces(
            activeSpaces = spaces,
            filter = MarketplaceFilterState(selectedAttributeKeys = setOf("Lighting"))
        )
        assertEquals(listOf(2L), lightingSpecOnly.map { it.id })

        val workshopTagOnly = MarketplaceFilterEngine.filterAndSortSpaces(
            activeSpaces = spaces,
            filter = MarketplaceFilterState(selectedTags = setOf("Workshops"))
        )
        assertEquals(listOf(2L), workshopTagOnly.map { it.id })
    }

    @Test
    fun filtersByLiveDateAndContinuousTimeSlotsExcludingAcceptedBidsAndDisabledSlots() {
        val spaces = sampleSpaces()
        // 2026-12-07 is a Monday
        val targetMonday = "2026-12-07"
        val today = "2026-12-01"

        // Block 14:00-15:00 on space 1 via an accepted PAID bid
        val blockingProposal = BidProposalWithPeriods(
            proposal = BidProposalEntity(
                id = 99L,
                spaceId = 1L,
                spaceNameSnapshot = "Grand Oak Ballroom",
                activityName = "Booked",
                activityType = "Corporate",
                plannedUseDescription = "Booked",
                bidderName = "Alex",
                totalStartingPrice = 150.0,
                totalOfferAmount = 150.0,
                status = BidProposalStatus.PAID,
                isPlatformPaymentsSnapshot = true
            ),
            periods = listOf(
                BidPeriodEntity(
                    id = 1L,
                    proposalId = 99L,
                    spaceId = 1L,
                    dateIso = targetMonday,
                    startTime = "14:00",
                    endTime = "15:00",
                    slotStartTimesJson = "[\"14:00\"]",
                    slotCount = 1,
                    startingPricePerSlot = 150.0,
                    startingPriceSubtotal = 150.0,
                    offerAmount = 150.0
                )
            )
        )

        val snapshot = MarketplaceScheduleSnapshot(
            slotOverridesBySpace = mapOf(
                1L to mapOf(
                    targetMonday to mapOf(
                        "11:00" to SlotOverrideEntity(
                            id = "1_${targetMonday}_11:00",
                            spaceId = 1L,
                            dateIso = targetMonday,
                            startTime = "11:00",
                            endTime = "12:00",
                            isEnabled = false
                        )
                    )
                )
            ),
            proposalsBySpace = mapOf(1L to listOf(blockingProposal))
        )

        // Searching 14:00 - 16:00 on Monday (single From Date): space 1 has 14:00 booked, space 2 is open 14:00-22:00
        val afternoonMatches = MarketplaceFilterEngine.filterAndSortSpaces(
            activeSpaces = spaces,
            filter = MarketplaceFilterState(
                dateFromIso = targetMonday,
                timeFrom = "14:00",
                timeTo = "16:00"
            ),
            scheduleSnapshot = snapshot,
            todayUtcIso = today
        )
        assertEquals(listOf(2L), afternoonMatches.map { it.id })

        // Searching 14:00 - 16:00 across Monday to Tuesday (From Date -> To Date):
        // space 1 is booked Monday 14:00 but open Tuesday 14:00-16:00, so BOTH spaces match the range!
        val twoDayRangeMatches = MarketplaceFilterEngine.filterAndSortSpaces(
            activeSpaces = spaces,
            filter = MarketplaceFilterState(
                dateFromIso = targetMonday,
                dateToIso = "2026-12-08",
                timeFrom = "14:00",
                timeTo = "16:00"
            ),
            scheduleSnapshot = snapshot,
            todayUtcIso = today
        )
        assertEquals(listOf(1L, 2L), twoDayRangeMatches.map { it.id })

        // Searching 10:00 - 13:00 on Monday: space 1 has 11:00 disabled so no continuous span; space 2 opens at 14:00
        val gapMatches = MarketplaceFilterEngine.filterAndSortSpaces(
            activeSpaces = spaces,
            filter = MarketplaceFilterState(
                dateFromIso = targetMonday,
                dateToIso = targetMonday,
                timeFrom = "10:00",
                timeTo = "13:00"
            ),
            scheduleSnapshot = snapshot,
            todayUtcIso = today
        )
        assertEquals(emptyList<Long>(), gapMatches.map { it.id })

        // Searching 12:00 - 14:00 on Monday: space 1 is open 12:00-14:00 continuously
        val middayMatches = MarketplaceFilterEngine.filterAndSortSpaces(
            activeSpaces = spaces,
            filter = MarketplaceFilterState(
                dateFromIso = targetMonday,
                timeFrom = "12:00",
                timeTo = "14:00"
            ),
            scheduleSnapshot = snapshot,
            todayUtcIso = today
        )
        assertEquals(listOf(1L), middayMatches.map { it.id })
    }
}
