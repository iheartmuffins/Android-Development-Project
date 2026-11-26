package com.example

import com.example.data.bidding.AddOnAvailabilityEngine
import com.example.data.bidding.BidValidationEngine
import com.example.data.bidding.BidValidationResult
import com.example.data.bidding.DraftBidPeriod
import com.example.data.bidding.NegotiationEngine
import com.example.data.bidding.NegotiationRoundResult
import com.example.data.bidding.StagedBlockResponse
import com.example.data.model.AddOnJsonCodec
import com.example.data.model.BidPeriodEntity
import com.example.data.model.BidProposalEntity
import com.example.data.model.BidProposalStatus
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.CatalogueCategory
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.CataloguePricingMode
import com.example.data.model.CustomQuestionAnswerSnapshot
import com.example.data.model.CustomQuestionConfig
import com.example.data.model.CustomQuestionKind
import com.example.data.model.EventSpaceEntity
import com.example.data.model.NegotiationActor
import com.example.data.model.OpenAnswerType
import com.example.data.model.PeriodAddOnSelection
import com.example.data.model.PeriodAddOnType
import com.example.data.model.PeriodPendingChangeType
import com.example.data.schedule.ScheduleSlotCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AddOnAvailabilityEngineTest {

    private val futureDate = ScheduleSlotCalculator.addDaysIso(ScheduleSlotCalculator.todayUtcIso(), 7)
    private val futureDate2 = ScheduleSlotCalculator.addDaysIso(ScheduleSlotCalculator.todayUtcIso(), 8)
    private val allDaysJson = """[{"startTime":"08:00","endTime":"20:00","daysOfWeek":["MON","TUE","WED","THU","FRI","SAT","SUN"]}]"""

    private fun sampleSpace(
        id: Long,
        name: String,
        startingPrice: Double = 100.0,
        minBid: Double? = 80.0,
        questions: List<CustomQuestionConfig> = emptyList(),
        linkedSpaceIds: List<Long> = emptyList(),
        linkedCatalogueIds: List<Long> = emptyList(),
        isDisabled: Boolean = false
    ) = EventSpaceEntity(
        id = id,
        name = name,
        description = "Test venue",
        spaceType = "Indoor",
        capacity = 100,
        address = "100 Main St",
        operatingWindowsJson = allDaysJson,
        slotDurationAmount = 60,
        slotDurationUnit = "MINUTES",
        startingPricePerSlot = startingPrice,
        currency = "USD",
        isBiddingEnabled = true,
        minAcceptableBidPerSlot = minBid,
        isPlatformPaymentsEnabled = true,
        isDisabled = isDisabled,
        customQuestionsJson = AddOnJsonCodec.serializeQuestions(questions),
        linkedAdditionalSpaceIdsJson = AddOnJsonCodec.serializeLongList(linkedSpaceIds),
        linkedCatalogueItemIdsJson = AddOnJsonCodec.serializeLongList(linkedCatalogueIds)
    )

    private fun sampleCatalogueItem(
        id: Long,
        name: String,
        category: String = CatalogueCategory.FACILITY,
        pricingMode: String = CataloguePricingMode.FIXED_RATE,
        timeRateAmount: Int = 60,
        timeRateUnit: String = "MINUTES",
        startingPrice: Double = 120.0,
        minPrice: Double? = 90.0,
        isDisabled: Boolean = false
    ) = CatalogueItemEntity(
        id = id,
        name = name,
        category = category,
        description = "Test add-on",
        pricingMode = pricingMode,
        timeRateAmount = timeRateAmount,
        timeRateUnit = timeRateUnit,
        startingPrice = startingPrice,
        minAcceptablePrice = minPrice,
        currency = "USD",
        isDisabled = isDisabled
    )

    @Test
    fun linkedSpaceAvailability_blocksPrimaryBookingAndLinkedAddOnConflicts() {
        val linkedSpace = sampleSpace(id = 2L, name = "VIP Green Room", startingPrice = 60.0, minBid = 45.0)

        // 1. Free when no proposals exist
        val freeStatus = AddOnAvailabilityEngine.checkLinkedSpaceAvailability(
            linkedSpace = linkedSpace,
            dateIso = futureDate,
            startTime = "10:00",
            endTime = "12:00",
            dateOverridesForLinkedSpace = emptyMap(),
            slotOverridesForLinkedSpace = emptyMap(),
            allProposals = emptyList()
        )
        assertTrue(freeStatus.isAvailable)
        assertEquals(120.0, freeStatus.startingPriceSubtotal, 0.01)
        assertEquals(90.0, freeStatus.minRequiredTotal ?: 0.0, 0.01)

        // 2. Blocked by a confirmed primary booking on linkedSpace
        val primaryBooking = BidProposalWithPeriods(
            proposal = BidProposalEntity(
                id = 50L,
                spaceId = 2L,
                spaceNameSnapshot = "VIP Green Room",
                status = BidProposalStatus.PAID,
                activityName = "Podcast",
                activityType = "Media",
                plannedUseDescription = "Recording",
                totalStartingPrice = 60.0,
                totalOfferAmount = 60.0
            ),
            periods = listOf(
                BidPeriodEntity(
                    proposalId = 50L,
                    spaceId = 2L,
                    blockKey = "b1",
                    dateIso = futureDate,
                    startTime = "11:00",
                    endTime = "12:00",
                    slotStartTimesJson = BidValidationEngine.serializeSlotStartTimes(listOf("11:00")),
                    slotCount = 1,
                    startingPricePerSlot = 60.0,
                    startingPriceSubtotal = 60.0,
                    offerAmount = 60.0
                )
            )
        )
        val primaryConflict = AddOnAvailabilityEngine.checkLinkedSpaceAvailability(
            linkedSpace = linkedSpace,
            dateIso = futureDate,
            startTime = "10:00",
            endTime = "12:00",
            dateOverridesForLinkedSpace = emptyMap(),
            slotOverridesForLinkedSpace = emptyMap(),
            allProposals = listOf(primaryBooking)
        )
        assertFalse(primaryConflict.isAvailable)

        // 3. Blocked when booked as a linked add-on on a different primary venue
        val linkedAttachment = listOf(
            PeriodAddOnSelection(
                addOnType = PeriodAddOnType.LINKED_SPACE,
                targetId = 2L,
                nameSnapshot = "VIP Green Room",
                startingPriceSubtotal = 60.0,
                offerAmount = 60.0
            )
        )
        val otherPrimaryWithLinked = BidProposalWithPeriods(
            proposal = BidProposalEntity(
                id = 51L,
                spaceId = 99L,
                spaceNameSnapshot = "Main Hall",
                status = BidProposalStatus.RESERVED,
                activityName = "Gala",
                activityType = "Banquet",
                plannedUseDescription = "Dinner",
                totalStartingPrice = 160.0,
                totalOfferAmount = 160.0
            ),
            periods = listOf(
                BidPeriodEntity(
                    proposalId = 51L,
                    spaceId = 99L,
                    blockKey = "b2",
                    dateIso = futureDate,
                    startTime = "10:00",
                    endTime = "11:00",
                    slotStartTimesJson = BidValidationEngine.serializeSlotStartTimes(listOf("10:00")),
                    slotCount = 1,
                    startingPricePerSlot = 100.0,
                    startingPriceSubtotal = 100.0,
                    offerAmount = 100.0,
                    attachedAddOnsJson = AddOnJsonCodec.serializePeriodAddOns(linkedAttachment)
                )
            )
        )
        val linkedConflict = AddOnAvailabilityEngine.checkLinkedSpaceAvailability(
            linkedSpace = linkedSpace,
            dateIso = futureDate,
            startTime = "10:00",
            endTime = "12:00",
            dateOverridesForLinkedSpace = emptyMap(),
            slotOverridesForLinkedSpace = emptyMap(),
            allProposals = listOf(otherPrimaryWithLinked)
        )
        assertFalse(linkedConflict.isAvailable)
    }

    @Test
    fun catalogueItemAvailability_calculatesFixedAndTimeRatesAndDetectsConflicts() {
        val fixedKitchen = sampleCatalogueItem(
            id = 10L,
            name = "Prep Kitchen",
            category = CatalogueCategory.FACILITY,
            pricingMode = CataloguePricingMode.FIXED_RATE,
            startingPrice = 150.0,
            minPrice = 110.0
        )
        val hourlyAv = sampleCatalogueItem(
            id = 11L,
            name = "AV Engineer",
            category = CatalogueCategory.SERVICE,
            pricingMode = CataloguePricingMode.TIME_RATE,
            timeRateAmount = 60,
            timeRateUnit = "MINUTES",
            startingPrice = 75.0,
            minPrice = 50.0
        )

        val kitchenFree = AddOnAvailabilityEngine.checkCatalogueItemAvailability(
            item = fixedKitchen,
            dateIso = futureDate,
            startTime = "09:00",
            endTime = "12:00",
            allProposals = emptyList()
        )
        assertTrue(kitchenFree.isAvailable)
        assertEquals(150.0, kitchenFree.startingPriceSubtotal, 0.01)
        assertEquals(110.0, kitchenFree.minRequiredTotal ?: 0.0, 0.01)

        val avFree = AddOnAvailabilityEngine.checkCatalogueItemAvailability(
            item = hourlyAv,
            dateIso = futureDate,
            startTime = "09:00",
            endTime = "12:00",
            allProposals = emptyList()
        )
        assertTrue(avFree.isAvailable)
        assertEquals(225.0, avFree.startingPriceSubtotal, 0.01) // 3 hours * 75
        assertEquals(150.0, avFree.minRequiredTotal ?: 0.0, 0.01) // 3 hours * 50

        // Conflict when AV Engineer is already reserved in overlapping window
        val bookedAv = BidProposalWithPeriods(
            proposal = BidProposalEntity(
                id = 60L,
                spaceId = 1L,
                spaceNameSnapshot = "Grand Hall",
                status = BidProposalStatus.PAID,
                activityName = "Concert",
                activityType = "Performance",
                plannedUseDescription = "Live show",
                totalStartingPrice = 350.0,
                totalOfferAmount = 350.0
            ),
            periods = listOf(
                BidPeriodEntity(
                    proposalId = 60L,
                    spaceId = 1L,
                    blockKey = "b1",
                    dateIso = futureDate,
                    startTime = "11:00",
                    endTime = "13:00",
                    slotStartTimesJson = BidValidationEngine.serializeSlotStartTimes(listOf("11:00", "12:00")),
                    slotCount = 2,
                    startingPricePerSlot = 100.0,
                    startingPriceSubtotal = 200.0,
                    offerAmount = 200.0,
                    attachedAddOnsJson = AddOnJsonCodec.serializePeriodAddOns(
                        listOf(
                            PeriodAddOnSelection(
                                addOnType = PeriodAddOnType.SERVICE,
                                targetId = 11L,
                                nameSnapshot = "AV Engineer",
                                startingPriceSubtotal = 150.0,
                                offerAmount = 150.0
                            )
                        )
                    )
                )
            )
        )
        val avConflict = AddOnAvailabilityEngine.checkCatalogueItemAvailability(
            item = hourlyAv,
            dateIso = futureDate,
            startTime = "09:00",
            endTime = "12:00",
            allProposals = listOf(bookedAv)
        )
        assertFalse(avConflict.isAvailable)
    }

    @Test
    fun bidValidation_enforcesCustomQuestionsAndAddOnMinimums() {
        val qReqNum = CustomQuestionConfig(
            id = "q_num",
            questionText = "Estimated VIP cars needing valet?",
            kind = CustomQuestionKind.OPEN,
            openAnswerType = OpenAnswerType.NUMBER,
            isRequired = true
        )
        val qReqFixed = CustomQuestionConfig(
            id = "q_fix",
            questionText = "Seating layout?",
            kind = CustomQuestionKind.FIXED,
            fixedOptions = listOf("Theater", "Banquet"),
            allowMultipleSelections = false,
            isRequired = true
        )
        val kitchen = sampleCatalogueItem(id = 10L, name = "Prep Kitchen", startingPrice = 150.0, minPrice = 120.0)
        val primary = sampleSpace(
            id = 1L,
            name = "Grand Hall",
            startingPrice = 100.0,
            minBid = 80.0,
            questions = listOf(qReqNum, qReqFixed),
            linkedCatalogueIds = listOf(10L)
        )

        val periodWithLowKitchenOffer = DraftBidPeriod(
            dateIso = futureDate,
            startTime = "10:00",
            endTime = "11:00",
            slotStartTimes = listOf("10:00"),
            startingPricePerSlot = 100.0,
            minAcceptableBidPerSlot = 80.0,
            offerAmount = 100.0,
            attachedAddOns = listOf(
                PeriodAddOnSelection(
                    addOnType = PeriodAddOnType.FACILITY,
                    targetId = 10L,
                    nameSnapshot = "Prep Kitchen",
                    startingPriceSubtotal = 150.0,
                    offerAmount = 90.0 // Below 120.0 private minimum!
                )
            )
        )

        // Missing required questions -> Invalid
        val missingRes = BidValidationEngine.validateAndEvaluateProposal(
            space = primary,
            draftPeriods = listOf(periodWithLowKitchenOffer),
            activityName = "Summit",
            activityType = "Conference",
            plannedUseDescription = "Talks",
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap(),
            customQuestionAnswers = emptyList(),
            allSpacesById = mapOf(1L to primary),
            allCatalogueById = mapOf(10L to kitchen)
        )
        assertTrue(missingRes is BidValidationResult.Invalid)

        // Non-numeric input on NUMBER question -> Invalid
        val badNumRes = BidValidationEngine.validateAndEvaluateProposal(
            space = primary,
            draftPeriods = listOf(periodWithLowKitchenOffer),
            activityName = "Summit",
            activityType = "Conference",
            plannedUseDescription = "Talks",
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap(),
            customQuestionAnswers = listOf(
                CustomQuestionAnswerSnapshot(questionId = "q_num", questionText = qReqNum.questionText, kind = CustomQuestionKind.OPEN, openAnswerType = OpenAnswerType.NUMBER, openAnswerText = "abc"),
                CustomQuestionAnswerSnapshot(questionId = "q_fix", questionText = qReqFixed.questionText, kind = CustomQuestionKind.FIXED, selectedOptions = listOf("Theater"))
            ),
            allSpacesById = mapOf(1L to primary),
            allCatalogueById = mapOf(10L to kitchen)
        )
        assertTrue(badNumRes is BidValidationResult.Invalid)

        // Valid answers, but kitchen offer < private min -> Valid with meetsPrivateMinimum = false
        val lowMinRes = BidValidationEngine.validateAndEvaluateProposal(
            space = primary,
            draftPeriods = listOf(periodWithLowKitchenOffer),
            activityName = "Summit",
            activityType = "Conference",
            plannedUseDescription = "Talks",
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap(),
            customQuestionAnswers = listOf(
                CustomQuestionAnswerSnapshot(questionId = "q_num", questionText = qReqNum.questionText, kind = CustomQuestionKind.OPEN, openAnswerType = OpenAnswerType.NUMBER, openAnswerText = "15"),
                CustomQuestionAnswerSnapshot(questionId = "q_fix", questionText = qReqFixed.questionText, kind = CustomQuestionKind.FIXED, selectedOptions = listOf("Theater"))
            ),
            allSpacesById = mapOf(1L to primary),
            allCatalogueById = mapOf(10L to kitchen)
        )
        assertTrue(lowMinRes is BidValidationResult.Valid)
        val validResult = lowMinRes as BidValidationResult.Valid
        assertFalse(validResult.meetsPrivateMinimum)
        assertEquals(190.0, validResult.totalOfferAmount, 0.01) // 100 space + 90 kitchen
    }

    @Test
    fun negotiationEngine_rechecksAttachedAddOnsWhenPeriodDateOrTimeAlters() {
        val primary = sampleSpace(id = 1L, name = "Main Hall", linkedCatalogueIds = listOf(10L))
        val kitchen = sampleCatalogueItem(id = 10L, name = "Prep Kitchen", startingPrice = 150.0)

        val proposal = BidProposalEntity(
            id = 100L,
            spaceId = 1L,
            spaceNameSnapshot = "Main Hall",
            status = BidProposalStatus.PENDING_REVIEW,
            awaitingParty = NegotiationActor.OWNER,
            currentVersion = 1,
            activityName = "Banquet",
            activityType = "Dining",
            plannedUseDescription = "Evening dinner",
            totalStartingPrice = 250.0,
            totalOfferAmount = 250.0
        )
        val period = BidPeriodEntity(
            id = 1L,
            proposalId = 100L,
            spaceId = 1L,
            blockKey = "blk_1",
            dateIso = futureDate,
            startTime = "10:00",
            endTime = "11:00",
            slotStartTimesJson = BidValidationEngine.serializeSlotStartTimes(listOf("10:00")),
            slotCount = 1,
            startingPricePerSlot = 100.0,
            startingPriceSubtotal = 100.0,
            offerAmount = 100.0,
            attachedAddOnsJson = AddOnJsonCodec.serializePeriodAddOns(
                listOf(
                    PeriodAddOnSelection(
                        addOnType = PeriodAddOnType.FACILITY,
                        targetId = 10L,
                        nameSnapshot = "Prep Kitchen",
                        startingPriceSubtotal = 150.0,
                        offerAmount = 150.0
                    )
                )
            )
        )

        // Another confirmed booking holds Prep Kitchen on futureDate2 14:00-15:00
        val conflictingBooking = BidProposalWithPeriods(
            proposal = BidProposalEntity(
                id = 200L,
                spaceId = 99L,
                spaceNameSnapshot = "Other Room",
                status = BidProposalStatus.PAID,
                activityName = "Catering Prep",
                activityType = "Dining",
                plannedUseDescription = "Prep",
                totalStartingPrice = 250.0,
                totalOfferAmount = 250.0
            ),
            periods = listOf(
                BidPeriodEntity(
                    proposalId = 200L,
                    spaceId = 99L,
                    blockKey = "other_1",
                    dateIso = futureDate2,
                    startTime = "14:00",
                    endTime = "15:00",
                    slotStartTimesJson = BidValidationEngine.serializeSlotStartTimes(listOf("14:00")),
                    slotCount = 1,
                    startingPricePerSlot = 100.0,
                    startingPriceSubtotal = 100.0,
                    offerAmount = 100.0,
                    attachedAddOnsJson = AddOnJsonCodec.serializePeriodAddOns(
                        listOf(
                            PeriodAddOnSelection(
                                addOnType = PeriodAddOnType.FACILITY,
                                targetId = 10L,
                                nameSnapshot = "Prep Kitchen",
                                startingPriceSubtotal = 150.0,
                                offerAmount = 150.0
                            )
                        )
                    )
                )
            )
        )

        // Owner tries to move period to futureDate2 14:00-15:00 -> Blocked because attached Prep Kitchen is unavailable!
        val blockedMove = NegotiationEngine.applyNegotiationRound(
            proposal = proposal,
            periods = listOf(period),
            space = primary,
            actor = NegotiationActor.OWNER,
            stagedByBlockKey = mapOf(
                "blk_1" to StagedBlockResponse(
                    counterChangeType = PeriodPendingChangeType.ALTER,
                    counterDateIso = futureDate2,
                    counterStartTime = "14:00",
                    counterEndTime = "15:00",
                    counterSlotStartTimes = listOf("14:00"),
                    counterOfferAmount = 110.0
                )
            ),
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap(),
            otherProposalsForSpace = emptyList(),
            allSpacesById = mapOf(1L to primary),
            allCatalogueById = mapOf(10L to kitchen),
            allProposals = listOf(conflictingBooking)
        )
        assertTrue(blockedMove is NegotiationRoundResult.Invalid)
        assertTrue((blockedMove as NegotiationRoundResult.Invalid).message.contains("Prep Kitchen"))

        // Owner moves period to futureDate2 16:00-17:00 where Prep Kitchen is free -> Succeeds!
        val cleanMove = NegotiationEngine.applyNegotiationRound(
            proposal = proposal,
            periods = listOf(period),
            space = primary,
            actor = NegotiationActor.OWNER,
            stagedByBlockKey = mapOf(
                "blk_1" to StagedBlockResponse(
                    counterChangeType = PeriodPendingChangeType.ALTER,
                    counterDateIso = futureDate2,
                    counterStartTime = "16:00",
                    counterEndTime = "17:00",
                    counterSlotStartTimes = listOf("16:00"),
                    counterOfferAmount = 110.0
                )
            ),
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap(),
            otherProposalsForSpace = emptyList(),
            allSpacesById = mapOf(1L to primary),
            allCatalogueById = mapOf(10L to kitchen),
            allProposals = listOf(conflictingBooking)
        )
        assertTrue(cleanMove is NegotiationRoundResult.Success)
    }

    @Test
    fun subsetTimeSlotAddOns_calculatePricingAndValidateOnlySelectedSubset() {
        val linkedRoom = sampleSpace(id = 2L, name = "VIP Green Room", startingPrice = 50.0, minBid = 40.0)
        val hourlyAv = sampleCatalogueItem(
            id = 11L,
            name = "AV Engineer",
            category = CatalogueCategory.SERVICE,
            pricingMode = CataloguePricingMode.TIME_RATE,
            timeRateAmount = 60,
            timeRateUnit = "MINUTES",
            startingPrice = 75.0,
            minPrice = 50.0
        )
        val primary = sampleSpace(
            id = 1L,
            name = "Grand Hall",
            startingPrice = 100.0,
            minBid = 80.0,
            linkedSpaceIds = listOf(2L),
            linkedCatalogueIds = listOf(11L)
        )

        // Existing confirmed booking holds VIP Green Room ONLY from 11:00–12:00
        val busyMiddleHour = BidProposalWithPeriods(
            proposal = BidProposalEntity(
                id = 70L,
                spaceId = 2L,
                spaceNameSnapshot = "VIP Green Room",
                status = BidProposalStatus.RESERVED,
                activityName = "Panel",
                activityType = "Talk",
                plannedUseDescription = "Prep",
                totalStartingPrice = 50.0,
                totalOfferAmount = 50.0
            ),
            periods = listOf(
                BidPeriodEntity(
                    proposalId = 70L,
                    spaceId = 2L,
                    blockKey = "b70",
                    dateIso = futureDate,
                    startTime = "11:00",
                    endTime = "12:00",
                    slotStartTimesJson = BidValidationEngine.serializeSlotStartTimes(listOf("11:00")),
                    slotCount = 1,
                    startingPricePerSlot = 50.0,
                    startingPriceSubtotal = 50.0,
                    offerAmount = 50.0
                )
            )
        )

        val effectivePrimary = ScheduleSlotCalculator.resolveEffectiveConfig(primary, futureDate, null)
        val allMainSlots = ScheduleSlotCalculator.generateSlotsForDay(effectivePrimary, emptyMap(), emptyMap())
        val slot09 = allMainSlots.first { it.startTime == "09:00" }
        val slot10 = allMainSlots.first { it.startTime == "10:00" }
        val slot11 = allMainSlots.first { it.startTime == "11:00" }
        val slot12 = allMainSlots.first { it.startTime == "12:00" }

        // 1. Selecting separated subset (09:00–10:00 and 12:00–13:00) avoids the 11:00–12:00 conflict
        val linkedSubsetOk = AddOnAvailabilityEngine.evaluateLinkedSpaceForSlots(
            linkedSpace = linkedRoom,
            dateIso = futureDate,
            selectedSlots = listOf(slot09, slot12),
            dateOverridesForLinkedSpace = emptyMap(),
            slotOverridesForLinkedSpace = emptyMap(),
            allProposals = listOf(busyMiddleHour)
        )
        assertTrue(linkedSubsetOk.isAvailable)
        assertEquals(100.0, linkedSubsetOk.startingPriceSubtotal, 0.01) // 2 slots * 50
        assertEquals(80.0, linkedSubsetOk.minRequiredTotal ?: 0.0, 0.01) // 2 slots * 40
        assertEquals("09:00–10:00, 12:00–13:00", linkedSubsetOk.coveredUnitsLabel)

        // 2. Including the busy 11:00 slot marks it unavailable
        val linkedSubsetConflict = AddOnAvailabilityEngine.evaluateLinkedSpaceForSlots(
            linkedSpace = linkedRoom,
            dateIso = futureDate,
            selectedSlots = listOf(slot10, slot11),
            dateOverridesForLinkedSpace = emptyMap(),
            slotOverridesForLinkedSpace = emptyMap(),
            allProposals = listOf(busyMiddleHour)
        )
        assertFalse(linkedSubsetConflict.isAvailable)

        // 3. Time-rate service evaluated strictly on 2-hour subset (09:00–11:00) inside a 4-hour main period
        val serviceSubset = AddOnAvailabilityEngine.evaluateCatalogueItemForSlots(
            item = hourlyAv,
            dateIso = futureDate,
            selectedSlots = listOf(slot09, slot10),
            allProposals = emptyList()
        )
        assertTrue(serviceSubset.isAvailable)
        assertEquals(150.0, serviceSubset.startingPriceSubtotal, 0.01) // 2h * 75
        assertEquals("09:00–11:00", AddOnAvailabilityEngine.formatSlotRunsLabel(listOf(slot09, slot10)))

        // 4. BidValidationEngine validates a 4-hour main period (09:00–13:00) with VIP Green Room attached ONLY for 09:00–10:00 & 12:00–13:00
        val draftPeriod = DraftBidPeriod(
            dateIso = futureDate,
            startTime = "09:00",
            endTime = "13:00",
            slotStartTimes = listOf("09:00", "10:00", "11:00", "12:00"),
            startingPricePerSlot = 100.0,
            minAcceptableBidPerSlot = 80.0,
            offerAmount = 400.0,
            attachedAddOns = listOf(
                PeriodAddOnSelection(
                    addOnType = PeriodAddOnType.LINKED_SPACE,
                    targetId = 2L,
                    nameSnapshot = "VIP Green Room",
                    startingPriceSubtotal = 100.0,
                    offerAmount = 95.0,
                    selectedTimeRangesLabel = "09:00–10:00, 12:00–13:00",
                    selectedSlotStartTimes = listOf("09:00", "12:00")
                )
            )
        )
        val validation = BidValidationEngine.validateAndEvaluateProposal(
            space = primary,
            draftPeriods = listOf(draftPeriod),
            activityName = "Conference",
            activityType = "Workshop",
            plannedUseDescription = "Full morning session",
            dateOverridesByDate = emptyMap(),
            slotOverridesByDate = emptyMap(),
            allSpacesById = mapOf(1L to primary, 2L to linkedRoom),
            allCatalogueById = mapOf(11L to hourlyAv),
            allProposals = listOf(busyMiddleHour)
        )
        assertTrue(validation is BidValidationResult.Valid)
        val valid = validation as BidValidationResult.Valid
        assertTrue(valid.meetsPrivateMinimum)
        assertEquals(495.0, valid.totalOfferAmount, 0.01)
    }
}
