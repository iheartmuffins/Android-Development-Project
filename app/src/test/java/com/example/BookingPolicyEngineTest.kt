package com.example

import com.example.data.bidding.BidValidationEngine
import com.example.data.booking.BookingPolicyEngine
import com.example.data.booking.ClaimValidationResult
import com.example.data.model.BidPeriodEntity
import com.example.data.model.BidProposalEntity
import com.example.data.model.BidProposalStatus
import com.example.data.model.ConfirmedBookingEntity
import com.example.data.model.ConfirmedBookingStatus
import com.example.data.model.EventSpaceEntity
import com.example.data.model.PayoutStageStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookingPolicyEngineTest {

    private fun sampleBooking(
        isPlatformPayments: Boolean = true,
        status: String = if (isPlatformPayments) ConfirmedBookingStatus.PAID else ConfirmedBookingStatus.RESERVED,
        firstDateIso: String = "2026-12-10",
        lastDateIso: String = "2026-12-11",
        refundCutoffDays: Int = 7,
        totalBookedMinutes: Int = 240,
        totalAgreedAmount: Double = 400.0
    ): ConfirmedBookingEntity {
        return ConfirmedBookingEntity(
            id = 1L,
            proposalId = 10L,
            spaceId = 1L,
            spaceNameSnapshot = "Grand Oak Ballroom",
            spaceAddressSnapshot = "100 Main St",
            currency = "USD",
            isPlatformPaymentsSnapshot = isPlatformPayments,
            refundCutoffDaysSnapshot = refundCutoffDays,
            agreedVersionSnapshot = 3,
            activityName = "Annual Summit",
            activityType = "Conference",
            plannedUseDescription = "Full day conference",
            agreedPeriodsJson = "[]",
            firstDateIso = firstDateIso,
            lastDateIso = lastDateIso,
            totalBookedMinutes = totalBookedMinutes,
            totalAgreedAmount = totalAgreedAmount,
            status = status,
            payoutStage = if (isPlatformPayments) PayoutStageStatus.PENDING_CUTOFF else PayoutStageStatus.NOT_APPLICABLE
        )
    }

    @Test
    fun `buildConfirmedBookingFromProposal captures immutable snapshot and booked minutes accurately`() {
        val proposal = BidProposalEntity(
            id = 55L,
            spaceId = 1L,
            spaceNameSnapshot = "Grand Oak Ballroom",
            currency = "USD",
            activityName = "Design Expo",
            activityType = "Exhibition",
            plannedUseDescription = "Two-day showcase",
            totalStartingPrice = 500.0,
            totalOfferAmount = 480.0,
            isPlatformPaymentsSnapshot = true,
            refundCutoffDaysSnapshot = 5,
            status = BidProposalStatus.PAID,
            currentVersion = 4
        )
        val periods = listOf(
            BidPeriodEntity(
                proposalId = 55L,
                spaceId = 1L,
                blockKey = "b2",
                dateIso = "2026-12-12",
                startTime = "13:00",
                endTime = "15:00",
                slotStartTimesJson = BidValidationEngine.serializeSlotStartTimes(listOf("13:00", "14:00")),
                slotCount = 2,
                startingPricePerSlot = 100.0,
                startingPriceSubtotal = 200.0,
                offerAmount = 200.0
            ),
            BidPeriodEntity(
                proposalId = 55L,
                spaceId = 1L,
                blockKey = "b1",
                dateIso = "2026-12-10",
                startTime = "09:00",
                endTime = "12:00",
                slotStartTimesJson = BidValidationEngine.serializeSlotStartTimes(listOf("09:00", "10:00", "11:00")),
                slotCount = 3,
                startingPricePerSlot = 100.0,
                startingPriceSubtotal = 300.0,
                offerAmount = 280.0
            )
        )
        val space = EventSpaceEntity(id = 1L, name = "Grand Oak Ballroom", address = "100 Main St")

        val (booking, initialEvent) = BookingPolicyEngine.buildConfirmedBookingFromProposal(
            proposal = proposal,
            periods = periods,
            space = space,
            confirmedAtMillis = 9_999L
        )

        assertEquals(ConfirmedBookingStatus.PAID, booking.status)
        assertEquals(PayoutStageStatus.PENDING_CUTOFF, booking.payoutStage)
        assertEquals("2026-12-10", booking.firstDateIso)
        assertEquals("2026-12-12", booking.lastDateIso)
        assertEquals(300, booking.totalBookedMinutes) // 180 + 120 mins
        assertEquals(4, booking.agreedVersionSnapshot)
        assertEquals(2, BookingPolicyEngine.parsePeriodsSnapshot(booking.agreedPeriodsJson).size)
        assertTrue(initialEvent.summary.contains("Paid"))
    }

    @Test
    fun `customer voluntary cancellation before cutoff grants 100 percent refund`() {
        val booking = sampleBooking(
            firstDateIso = "2026-12-10",
            refundCutoffDays = 7, // Cutoff = 2026-12-03
            totalAgreedAmount = 400.0
        )

        val breakdown = BookingPolicyEngine.calculateCustomerCancellation(
            booking = booking,
            todayIso = "2026-12-01"
        )

        assertTrue(breakdown.isBeforeCutoff)
        assertEquals("2026-12-03", breakdown.cutoffDateIso)
        assertEquals(400.0, breakdown.customerRefundAmount, 0.001)
        assertEquals(0.0, breakdown.providerPayoutAmount, 0.001)
        assertEquals(0.0, breakdown.holdingCostAmount, 0.001)
    }

    @Test
    fun `customer voluntary cancellation after cutoff returns 50 percent less holding costs and 50 percent to provider`() {
        val booking = sampleBooking(
            firstDateIso = "2026-12-10",
            refundCutoffDays = 7, // Cutoff = 2026-12-03
            totalAgreedAmount = 400.0
        )

        val breakdown = BookingPolicyEngine.calculateCustomerCancellation(
            booking = booking,
            todayIso = "2026-12-05"
        )

        assertFalse(breakdown.isBeforeCutoff)
        // 50% provider = 200.0; 50% customer = 200.0 minus 5% holding cost (20.0) = 180.0
        assertEquals(200.0, breakdown.providerPayoutAmount, 0.001)
        assertEquals(20.0, breakdown.holdingCostAmount, 0.001)
        assertEquals(180.0, breakdown.customerRefundAmount, 0.001)
    }

    @Test
    fun `no-payment reserved booking cancellation computes zero platform transfer with offline notice`() {
        val booking = sampleBooking(isPlatformPayments = false)

        val breakdown = BookingPolicyEngine.calculateCustomerCancellation(
            booking = booking,
            todayIso = "2026-12-09"
        )

        assertFalse(breakdown.isPlatformPayment)
        assertEquals(0.0, breakdown.customerRefundAmount, 0.001)
        assertEquals(0.0, breakdown.providerPayoutAmount, 0.001)
        assertTrue(breakdown.summaryMessage.contains("outside the platform"))
    }

    @Test
    fun `unusability claim enforces 20 percent time lost, space unused, and 3-day evidence window`() {
        val booking = sampleBooking(
            firstDateIso = "2026-12-10",
            lastDateIso = "2026-12-11", // 3-day deadline = 2026-12-14
            totalBookedMinutes = 240,
            totalAgreedAmount = 400.0
        )

        // Valid: 60 / 240 = 25% >= 20%, space unused, within deadline (2026-12-14)
        val valid = BookingPolicyEngine.evaluateUnusabilityClaim(
            booking = booking,
            minutesLost = 60,
            confirmedSpaceUnused = true,
            providerFailureDescription = "Venue doors remained locked for over an hour.",
            todayIso = "2026-12-14"
        )
        assertTrue(valid is ClaimValidationResult.Valid)
        val validResult = valid as ClaimValidationResult.Valid
        assertEquals(25.0, validResult.lostPercentage, 0.01)
        assertEquals(400.0, validResult.fullRefundAmount, 0.001)

        // Invalid: < 20% time lost (30 / 240 = 12.5%)
        val tooShort = BookingPolicyEngine.evaluateUnusabilityClaim(
            booking = booking,
            minutesLost = 30,
            confirmedSpaceUnused = true,
            providerFailureDescription = "Late opening by 30 minutes.",
            todayIso = "2026-12-12"
        )
        assertTrue(tooShort is ClaimValidationResult.Invalid)

        // Invalid: space was used
        val spaceUsed = BookingPolicyEngine.evaluateUnusabilityClaim(
            booking = booking,
            minutesLost = 60,
            confirmedSpaceUnused = false,
            providerFailureDescription = "Power flickered but we held the event.",
            todayIso = "2026-12-12"
        )
        assertTrue(spaceUsed is ClaimValidationResult.Invalid)

        // Invalid: submitted past 3-day evidence window (2026-12-15 > 2026-12-14)
        val expiredWindow = BookingPolicyEngine.evaluateUnusabilityClaim(
            booking = booking,
            minutesLost = 60,
            confirmedSpaceUnused = true,
            providerFailureDescription = "Venue unusable.",
            todayIso = "2026-12-15"
        )
        assertTrue(expiredWindow is ClaimValidationResult.Invalid)
    }
}
