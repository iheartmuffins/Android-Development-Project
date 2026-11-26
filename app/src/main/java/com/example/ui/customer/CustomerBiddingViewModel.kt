package com.example.ui.customer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.bidding.AddOnAvailabilityEngine
import com.example.data.bidding.BidValidationEngine
import com.example.data.bidding.BidValidationResult
import com.example.data.bidding.DraftBidPeriod
import com.example.data.model.BidProposalStatus
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.CatalogueCategory
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.CustomQuestionAnswerSnapshot
import com.example.data.model.CustomQuestionConfig
import com.example.data.model.CustomQuestionKind
import com.example.data.model.DateOverrideEntity
import com.example.data.model.EventSpaceEntity
import com.example.data.model.PeriodAddOnSelection
import com.example.data.model.PeriodAddOnType
import com.example.data.model.SlotOverrideEntity
import com.example.data.repository.BidRepository
import com.example.data.repository.CatalogueRepository
import com.example.data.repository.EventSpaceRepository
import com.example.data.repository.ScheduleRepository
import com.example.data.repository.UserProfileRepository
import com.example.data.schedule.EffectiveDayConfig
import com.example.data.schedule.GeneratedSlotItem
import com.example.data.schedule.ScheduleSlotCalculator
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MarketplaceSortOption(val label: String) {
    RECOMMENDED("Recommended"),
    PRICE_LOW_TO_HIGH("Price: Low to High"),
    PRICE_HIGH_TO_LOW("Price: High to Low"),
    CAPACITY_HIGH_TO_LOW("Capacity: High to Low")
}

object MarketplaceFilterOptions {
    val spaceTypes = listOf("Indoor", "Outdoor", "Hybrid")
}

data class MarketplaceScheduleSnapshot(
    val dateOverridesBySpace: Map<Long, Map<String, DateOverrideEntity>> = emptyMap(),
    val slotOverridesBySpace: Map<Long, Map<String, Map<String, SlotOverrideEntity>>> = emptyMap(),
    val proposalsBySpace: Map<Long, List<BidProposalWithPeriods>> = emptyMap()
)

data class MarketplaceFilterState(
    val searchQuery: String = "",
    val selectedSpaceTypes: Set<String> = emptySet(),
    val selectedTags: Set<String> = emptySet(),
    val selectedAttributeKeys: Set<String> = emptySet(),
    val minGuests: Int? = null,
    val maxGuests: Int? = null,
    val minPricePerSlot: Double? = null,
    val maxPricePerSlot: Double? = null,
    val dateFromIso: String? = null,
    val dateToIso: String? = null,
    val timeFrom: String? = null,
    val timeTo: String? = null,
    val sortOption: MarketplaceSortOption = MarketplaceSortOption.RECOMMENDED
) {
    /** Count of deep filters shown inside the Filter Event Spaces screen (badge on filter button). */
    val deepFilterCount: Int
        get() = selectedSpaceTypes.size +
            selectedAttributeKeys.size +
            (if (minGuests != null || maxGuests != null) 1 else 0) +
            (if (minPricePerSlot != null || maxPricePerSlot != null) 1 else 0) +
            (if (dateFromIso != null || dateToIso != null) 1 else 0) +
            (if (timeFrom != null || timeTo != null) 1 else 0) +
            (if (sortOption != MarketplaceSortOption.RECOMMENDED) 1 else 0)

    /** Total active filters including quick homepage event tag filters. */
    val totalActiveFilterCount: Int
        get() = deepFilterCount + selectedTags.size

    val hasAnyFilterOrSearch: Boolean
        get() = searchQuery.isNotBlank() || totalActiveFilterCount > 0
}

object MarketplaceFilterEngine {

    fun extractAvailableTags(activeSpaces: List<EventSpaceEntity>): List<String> {
        return activeSpaces
            .flatMap { it.tags }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.US) }
            .sorted()
    }

    fun extractAvailableAttributeKeys(activeSpaces: List<EventSpaceEntity>): List<String> {
        return activeSpaces
            .flatMap { it.customSpecifications.keys }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.US) }
            .sorted()
    }

    fun filterAndSortSpaces(
        activeSpaces: List<EventSpaceEntity>,
        filter: MarketplaceFilterState,
        scheduleSnapshot: MarketplaceScheduleSnapshot = MarketplaceScheduleSnapshot(),
        todayUtcIso: String = ScheduleSlotCalculator.todayUtcIso()
    ): List<EventSpaceEntity> {
        val searchTokens = filter.searchQuery
            .trim()
            .lowercase(Locale.US)
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }

        if (filter.minGuests != null && filter.maxGuests != null && filter.minGuests > filter.maxGuests) {
            return emptyList()
        }
        if (filter.minPricePerSlot != null && filter.maxPricePerSlot != null && filter.minPricePerSlot > filter.maxPricePerSlot) {
            return emptyList()
        }
        if (filter.dateFromIso != null && filter.dateToIso != null && filter.dateFromIso > filter.dateToIso) {
            return emptyList()
        }

        val filtered = activeSpaces.filter { space ->
            val matchesSearch = if (searchTokens.isEmpty()) {
                true
            } else {
                val searchableText = buildString {
                    append(space.name.lowercase(Locale.US))
                    append(' ')
                    append(space.address.lowercase(Locale.US))
                    append(' ')
                    append(space.spaceType.lowercase(Locale.US))
                    append(' ')
                    append(space.description.lowercase(Locale.US))
                    space.tags.forEach { tag ->
                        append(' ')
                        append(tag.lowercase(Locale.US))
                    }
                    space.customSpecifications.forEach { (key, value) ->
                        append(' ')
                        append(key.lowercase(Locale.US))
                        append(' ')
                        append(value.lowercase(Locale.US))
                    }
                }
                searchTokens.all { token -> searchableText.contains(token) }
            }

            val matchesSpaceTypes = if (filter.selectedSpaceTypes.isEmpty()) {
                true
            } else {
                filter.selectedSpaceTypes.any { type ->
                    space.spaceType.equals(type, ignoreCase = true)
                }
            }

            val matchesTags = if (filter.selectedTags.isEmpty()) {
                true
            } else {
                filter.selectedTags.any { selectedTag ->
                    space.tags.any { it.equals(selectedTag, ignoreCase = true) }
                }
            }

            val matchesAttributes = if (filter.selectedAttributeKeys.isEmpty()) {
                true
            } else {
                filter.selectedAttributeKeys.all { requiredAttr ->
                    space.customSpecifications.keys.any { key ->
                        key.trim().equals(requiredAttr, ignoreCase = true)
                    }
                }
            }

            val matchesMinGuests = filter.minGuests == null || space.capacity >= filter.minGuests
            val matchesMaxGuests = filter.maxGuests == null || space.capacity <= filter.maxGuests

            val matchesMinPrice = filter.minPricePerSlot == null ||
                space.startingPricePerSlot >= filter.minPricePerSlot
            val matchesMaxPrice = filter.maxPricePerSlot == null ||
                space.startingPricePerSlot <= filter.maxPricePerSlot

            val matchesAvailability = matchesDateAndTimeAvailability(
                space = space,
                filter = filter,
                scheduleSnapshot = scheduleSnapshot,
                todayUtcIso = todayUtcIso
            )

            matchesSearch &&
                matchesSpaceTypes &&
                matchesTags &&
                matchesAttributes &&
                matchesMinGuests &&
                matchesMaxGuests &&
                matchesMinPrice &&
                matchesMaxPrice &&
                matchesAvailability
        }

        return when (filter.sortOption) {
            MarketplaceSortOption.RECOMMENDED -> filtered
            MarketplaceSortOption.PRICE_LOW_TO_HIGH -> filtered.sortedBy { it.startingPricePerSlot }
            MarketplaceSortOption.PRICE_HIGH_TO_LOW -> filtered.sortedByDescending { it.startingPricePerSlot }
            MarketplaceSortOption.CAPACITY_HIGH_TO_LOW -> filtered.sortedByDescending { it.capacity }
        }
    }

    private fun matchesDateAndTimeAvailability(
        space: EventSpaceEntity,
        filter: MarketplaceFilterState,
        scheduleSnapshot: MarketplaceScheduleSnapshot,
        todayUtcIso: String
    ): Boolean {
        val dateFrom = filter.dateFromIso
        val dateTo = filter.dateToIso
        val fromMin = filter.timeFrom?.let { ScheduleSlotCalculator.parseMinutes(it) }
        val toMin = filter.timeTo?.let { ScheduleSlotCalculator.parseMinutes(it) }

        if (dateFrom == null && dateTo == null && fromMin == null && toMin == null) return true
        if (fromMin != null && toMin != null && toMin <= fromMin) return false
        if (dateFrom != null && dateTo != null && dateFrom > dateTo) return false

        if (dateFrom != null || dateTo != null) {
            val tomorrowIso = ScheduleSlotCalculator.addDaysIso(todayUtcIso, 1)
            val candidateDates = when {
                dateFrom != null && dateTo != null -> {
                    val effectiveStart = maxOf(dateFrom, tomorrowIso)
                    if (effectiveStart > dateTo) emptyList()
                    else ScheduleSlotCalculator.enumerateDateRange(effectiveStart, dateTo, maxDays = 90)
                }
                dateFrom != null -> {
                    if (dateFrom <= todayUtcIso) emptyList() else listOf(dateFrom)
                }
                else -> {
                    val end = dateTo!!
                    if (end <= todayUtcIso) emptyList()
                    else ScheduleSlotCalculator.enumerateDateRange(tomorrowIso, end, maxDays = 90)
                }
            }
            if (candidateDates.isEmpty()) return false

            val proposals = scheduleSnapshot.proposalsBySpace[space.id].orEmpty()
            val ownerIndex = BidValidationEngine.buildOwnerSlotProposalIndex(proposals)

            // Match if the venue has live open bookable slots on at least one date in the selected range
            return candidateDates.any { dateIso ->
                val override = scheduleSnapshot.dateOverridesBySpace[space.id]?.get(dateIso)
                val effective = ScheduleSlotCalculator.resolveEffectiveConfig(space, dateIso, override)
                if (!effective.isOpen) return@any false

                val slotOverrides = scheduleSnapshot.slotOverridesBySpace[space.id]?.get(dateIso).orEmpty()
                val generatedSlots = ScheduleSlotCalculator.generateSlotsForDay(
                    config = effective,
                    slotOverrides = slotOverrides,
                    slotProposalsByStartTime = ownerIndex[dateIso].orEmpty()
                )
                val bookableSlots = generatedSlots.filter {
                    it.isEnabled && it.canToggleOff && !it.hasAcceptedBid
                }
                if (bookableSlots.isEmpty()) return@any false
                if (fromMin == null && toMin == null) return@any true

                val continuousIntervals = mergeIntervals(
                    bookableSlots.mapNotNull { slot ->
                        val s = ScheduleSlotCalculator.parseMinutes(slot.startTime)
                        val e = ScheduleSlotCalculator.parseMinutes(slot.endTime)
                        if (s != null && e != null && s < e) s to e else null
                    }
                )
                intervalsSatisfyTimeRange(continuousIntervals, fromMin, toMin)
            }
        } else {
            // Only From/To time hours specified without a date: check regular weekly operating windows
            val windows = ScheduleSlotCalculator.parseWindowsJson(space.operatingWindowsJson)
            if (windows.isEmpty()) return false
            val weekdays = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
            return weekdays.any { day ->
                val dayWindows = windows.filter { it.daysOfWeek.contains(day) }
                if (dayWindows.isEmpty()) {
                    false
                } else {
                    val mergedDay = ScheduleSlotCalculator.mergeOperatingWindows(dayWindows)
                    intervalsSatisfyTimeRange(mergedDay, fromMin, toMin)
                }
            }
        }
    }

    private fun intervalsSatisfyTimeRange(
        intervals: List<Pair<Int, Int>>,
        fromMin: Int?,
        toMin: Int?
    ): Boolean {
        return when {
            fromMin != null && toMin != null -> intervals.any { (s, e) -> s <= fromMin && e >= toMin }
            fromMin != null -> intervals.any { (_, e) -> e > fromMin }
            toMin != null -> intervals.any { (s, _) -> s < toMin }
            else -> intervals.isNotEmpty()
        }
    }

    private fun mergeIntervals(raw: List<Pair<Int, Int>>): List<Pair<Int, Int>> {
        if (raw.isEmpty()) return emptyList()
        val sorted = raw.sortedBy { it.first }
        val merged = mutableListOf<Pair<Int, Int>>()
        var curStart = sorted[0].first
        var curEnd = sorted[0].second
        for (i in 1 until sorted.size) {
            val (nextStart, nextEnd) = sorted[i]
            if (nextStart <= curEnd) {
                if (nextEnd > curEnd) curEnd = nextEnd
            } else {
                merged.add(curStart to curEnd)
                curStart = nextStart
                curEnd = nextEnd
            }
        }
        merged.add(curStart to curEnd)
        return merged
    }
}

data class CustomerMarketplaceUiState(
    val isLoading: Boolean = true,
    val filterState: MarketplaceFilterState = MarketplaceFilterState(),
    val scheduleSnapshot: MarketplaceScheduleSnapshot = MarketplaceScheduleSnapshot(),
    val availableTags: List<String> = emptyList(),
    val availableAttributeKeys: List<String> = emptyList(),
    val allActiveSpaces: List<EventSpaceEntity> = emptyList(),
    val totalActiveSpaces: Int = 0,
    val filteredSpaces: List<EventSpaceEntity> = emptyList(),
    val myBidsCount: Int = 0
) {
    val searchQuery: String get() = filterState.searchQuery
    val activeFilterCount: Int get() = filterState.deepFilterCount
}

data class DraftAddOnSlotOption(
    val startTime: String,
    val endTime: String,
    val isAvailable: Boolean,
    val unavailableReason: String? = null
)

data class DraftAddOnUiItem(
    val key: String,
    val addOnType: String,
    val targetId: Long,
    val name: String,
    val subtitle: String,
    val description: String,
    val imageUris: List<String>,
    val customSpecs: Map<String, String>,
    val currency: String,
    val spaceType: String = "Indoor",
    val capacity: Int? = null,
    val address: String = "",
    val tags: List<String> = emptyList(),
    val unitPricingSummary: String = "",
    val slotOptions: List<DraftAddOnSlotOption> = emptyList(),
    val selectedSlotStartTimes: List<String> = emptyList(),
    val selectedTimesLabel: String = "",
    val isAvailable: Boolean,
    val unavailableReason: String?,
    val isBiddingEnabled: Boolean,
    val startingPriceSubtotal: Double,
    val pricingSummary: String,
    val isEnabledByCustomer: Boolean,
    val offerText: String
)

private data class GlobalAddOnAvailabilityBundle(
    val spacesById: Map<Long, EventSpaceEntity> = emptyMap(),
    val catalogueById: Map<Long, CatalogueItemEntity> = emptyMap(),
    val dateOverridesBySpace: Map<Long, Map<String, DateOverrideEntity>> = emptyMap(),
    val slotOverridesBySpace: Map<Long, Map<String, Map<String, SlotOverrideEntity>>> = emptyMap(),
    val allProposals: List<BidProposalWithPeriods> = emptyList()
)

private data class BidFormDraft(
    val draftDateIso: String = ScheduleSlotCalculator.addDaysIso(ScheduleSlotCalculator.todayUtcIso(), 1),
    val selectedSlotStartTimes: List<String> = emptyList(),
    val draftOfferAmount: String = "",
    val draftAddOnEnabledKeys: Set<String> = emptySet(),
    val draftAddOnSlotStartTimesByKey: Map<String, List<String>> = emptyMap(),
    val draftAddOnOfferTextByKey: Map<String, String> = emptyMap(),
    val periodError: String? = null,
    val confirmedPeriods: List<DraftBidPeriod> = emptyList(),
    val activityName: String = "",
    val activityType: String = "",
    val plannedUseDescription: String = "",
    val expectedAttendees: String = "",
    val setupEquipmentNotes: String = "",
    val customQuestionAnswers: Map<String, CustomQuestionAnswerSnapshot> = emptyMap(),
    val bidderName: String = "Alex Rivera",
    val bidderEmail: String = "alex.rivera@example.com",
    val bidderPhone: String = "+1 415 555 0148",
    val shareContactInfo: Boolean = false,
    val submitError: String? = null,
    val isSubmitting: Boolean = false
)

data class BidSubmissionUiState(
    val space: EventSpaceEntity? = null,
    val draftDateIso: String = ScheduleSlotCalculator.addDaysIso(ScheduleSlotCalculator.todayUtcIso(), 1),
    val draftDateDisplay: String = "",
    val effectiveDayConfig: EffectiveDayConfig? = null,
    val slotsForDraftDate: List<GeneratedSlotItem> = emptyList(),
    val dateUnavailableMessage: String? = null,
    val selectedSlotStartTimes: List<String> = emptyList(),
    val selectedRangeSummary: String? = null,
    val selectedStartingSubtotal: Double = 0.0,
    val draftOfferAmount: String = "",
    val hasConfiguredLinkedSpaces: Boolean = false,
    val hasConfiguredFacilities: Boolean = false,
    val draftAddOns: List<DraftAddOnUiItem> = emptyList(),
    val periodError: String? = null,
    val confirmedPeriods: List<DraftBidPeriod> = emptyList(),
    val totalStartingPrice: Double = 0.0,
    val totalOfferAmount: Double = 0.0,
    val activityName: String = "",
    val activityType: String = "",
    val plannedUseDescription: String = "",
    val expectedAttendees: String = "",
    val setupEquipmentNotes: String = "",
    val customQuestions: List<CustomQuestionConfig> = emptyList(),
    val customQuestionAnswers: Map<String, CustomQuestionAnswerSnapshot> = emptyMap(),
    val bidderName: String = "Alex Rivera",
    val bidderEmail: String = "alex.rivera@example.com",
    val bidderPhone: String = "+1 415 555 0148",
    val shareContactInfo: Boolean = false,
    val submitError: String? = null,
    val isSubmitting: Boolean = false
)

data class CustomerBidsUiState(
    val proposals: List<BidProposalWithPeriods> = emptyList(),
    val spacesById: Map<Long, EventSpaceEntity> = emptyMap(),
    val hasPendingAutoRejectTimers: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class CustomerBiddingViewModel(
    private val spaceRepository: EventSpaceRepository,
    private val scheduleRepository: ScheduleRepository,
    private val bidRepository: BidRepository,
    private val userProfileRepository: UserProfileRepository? = null,
    private val catalogueRepository: CatalogueRepository? = null
) : ViewModel() {

    val allCatalogueItems: StateFlow<List<CatalogueItemEntity>> =
        (catalogueRepository?.allItems ?: flowOf(emptyList())).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val globalAvailabilityBundle: StateFlow<GlobalAddOnAvailabilityBundle> = combine(
        spaceRepository.allSpaces,
        catalogueRepository?.allItems ?: flowOf(emptyList()),
        scheduleRepository.observeAllDateOverrides(),
        scheduleRepository.observeAllSlotOverrides(),
        bidRepository.observeAllProposalsWithPeriods()
    ) { allSpaces, allCatalogue, allDateOverrides, allSlotOverrides, allProposals ->
        GlobalAddOnAvailabilityBundle(
            spacesById = allSpaces.associateBy { it.id },
            catalogueById = allCatalogue.associateBy { it.id },
            dateOverridesBySpace = allDateOverrides
                .groupBy { it.spaceId }
                .mapValues { (_, list) -> list.associateBy { it.dateIso } },
            slotOverridesBySpace = allSlotOverrides
                .groupBy { it.spaceId }
                .mapValues { (_, list) ->
                    list.groupBy { it.dateIso }
                        .mapValues { (_, dList) -> dList.associateBy { it.startTime } }
                },
            allProposals = allProposals
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = GlobalAddOnAvailabilityBundle()
    )

    private val _filterState = MutableStateFlow(MarketplaceFilterState())
    private val _selectedSpaceId = MutableStateFlow<Long?>(null)
    private val _bidFormDraft = MutableStateFlow(BidFormDraft())

    val marketplaceUiState: StateFlow<CustomerMarketplaceUiState> = combine(
        spaceRepository.allSpaces,
        _filterState,
        scheduleRepository.observeAllDateOverrides(),
        scheduleRepository.observeAllSlotOverrides(),
        bidRepository.observeAllProposalsWithPeriods()
    ) { allSpaces, filter, allDateOverrides, allSlotOverrides, allBids ->
        val activeSpaces = allSpaces.filter { !it.isDisabled }
        val scheduleSnapshot = MarketplaceScheduleSnapshot(
            dateOverridesBySpace = allDateOverrides
                .groupBy { it.spaceId }
                .mapValues { (_, list) -> list.associateBy { it.dateIso } },
            slotOverridesBySpace = allSlotOverrides
                .groupBy { it.spaceId }
                .mapValues { (_, list) ->
                    list.groupBy { it.dateIso }
                        .mapValues { (_, dateList) -> dateList.associateBy { it.startTime } }
                },
            proposalsBySpace = allBids.groupBy { it.proposal.spaceId }
        )

        val availableTags = MarketplaceFilterEngine.extractAvailableTags(activeSpaces)
        val availableAttributeKeys = MarketplaceFilterEngine.extractAvailableAttributeKeys(activeSpaces)
        val filtered = MarketplaceFilterEngine.filterAndSortSpaces(
            activeSpaces = activeSpaces,
            filter = filter,
            scheduleSnapshot = scheduleSnapshot
        )

        CustomerMarketplaceUiState(
            isLoading = false,
            filterState = filter,
            scheduleSnapshot = scheduleSnapshot,
            availableTags = availableTags,
            availableAttributeKeys = availableAttributeKeys,
            allActiveSpaces = activeSpaces,
            totalActiveSpaces = activeSpaces.size,
            filteredSpaces = filtered,
            myBidsCount = allBids.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CustomerMarketplaceUiState()
    )

    val selectedSpace: StateFlow<EventSpaceEntity?> = combine(
        spaceRepository.allSpaces,
        _selectedSpaceId
    ) { allSpaces, id ->
        id?.let { targetId -> allSpaces.find { it.id == targetId && !it.isDisabled } }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    private val dateOverridesForSelectedSpace: StateFlow<Map<String, DateOverrideEntity>> =
        _selectedSpaceId.flatMapLatest { spaceId ->
            if (spaceId == null) {
                flowOf(emptyMap())
            } else {
                combine(scheduleRepository.observeDateOverrides(spaceId)) { arr ->
                    arr[0].associateBy { it.dateIso }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val slotOverridesForSelectedSpace: StateFlow<Map<String, Map<String, SlotOverrideEntity>>> =
        _selectedSpaceId.flatMapLatest { spaceId ->
            if (spaceId == null) {
                flowOf(emptyMap())
            } else {
                combine(scheduleRepository.observeSlotOverrides(spaceId)) { arr ->
                    arr[0].groupBy { it.dateIso }
                        .mapValues { (_, list) -> list.associateBy { it.startTime } }
                }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val proposalsForSelectedSpace: StateFlow<List<BidProposalWithPeriods>> =
        _selectedSpaceId.flatMapLatest { spaceId ->
            if (spaceId == null) flowOf(emptyList()) else bidRepository.observeProposalsForSpace(spaceId)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val bidSubmissionUiState: StateFlow<BidSubmissionUiState> = combine(
        combine(selectedSpace, dateOverridesForSelectedSpace, slotOverridesForSelectedSpace) { sp, dOv, sOv ->
            Triple(sp, dOv, sOv)
        },
        proposalsForSelectedSpace,
        globalAvailabilityBundle,
        _bidFormDraft
    ) { (space, dateOverrides, slotOverrides), existingProposals, globalBundle, draft ->
        if (space == null) {
            BidSubmissionUiState()
        } else {
            val todayIso = ScheduleSlotCalculator.todayUtcIso()
            val alreadyAddedSlotStartsOnDate = draft.confirmedPeriods
                .filter { it.dateIso == draft.draftDateIso }
                .flatMap { it.slotStartTimes }
                .toSet()
            val effective = ScheduleSlotCalculator.resolveEffectiveConfig(
                space = space,
                dateIso = draft.draftDateIso,
                override = dateOverrides[draft.draftDateIso]
            )
            var dateBlockedMessage: String? = null
            val visibleBookableSlots: List<GeneratedSlotItem> = when {
                draft.draftDateIso <= todayIso -> {
                    dateBlockedMessage = "Same-day and past slots are unavailable. Please pick a future date."
                    emptyList()
                }
                !effective.isOpen -> {
                    dateBlockedMessage = "No bookable time slots are available on this date. Pick another date above."
                    emptyList()
                }
                else -> {
                    val ownerIndex = BidValidationEngine.buildOwnerSlotProposalIndex(existingProposals)
                    val generatedSlots = ScheduleSlotCalculator.generateSlotsForDay(
                        config = effective,
                        slotOverrides = slotOverrides[draft.draftDateIso].orEmpty(),
                        slotProposalsByStartTime = ownerIndex[draft.draftDateIso].orEmpty()
                    )
                    // Hide slots that already have accepted/held/confirmed bids, are turned off, or are already added in this bid
                    val bookable = generatedSlots.filter {
                        it.isEnabled && it.canToggleOff && !it.hasAcceptedBid && it.startTime !in alreadyAddedSlotStartsOnDate
                    }
                    if (bookable.isEmpty()) {
                        dateBlockedMessage = if (alreadyAddedSlotStartsOnDate.isNotEmpty()) {
                            "All remaining available slots on this date have already been added to your bid. Pick another date or remove a period below."
                        } else {
                            "No available slots remain on this date (accepted bids and closed slots are hidden). Pick another date."
                        }
                    }
                    bookable
                }
            }
            val selectedItems = visibleBookableSlots.filter {
                it.startTime in draft.selectedSlotStartTimes && it.isEnabled && it.canToggleOff && !it.hasAcceptedBid
            }
            val selectedSubtotal = selectedItems.size * effective.startingPricePerSlot
            val groupedRuns = BidValidationEngine.groupContiguousSlots(selectedItems)
            val rangeSummary = if (groupedRuns.isNotEmpty()) {
                val rangesText = groupedRuns.joinToString(", ") { run ->
                    "${run.first().startTime}–${run.last().endTime}"
                }
                if (groupedRuns.size == 1) {
                    "$rangesText (${selectedItems.size} ${if (selectedItems.size == 1) "slot" else "slots"})"
                } else {
                    "$rangesText (${groupedRuns.size} blocks • ${selectedItems.size} slots)"
                }
            } else {
                null
            }
            val effectiveOfferText = if (!space.isBiddingEnabled) {
                if (selectedItems.isEmpty()) "" else String.format(Locale.US, "%.2f", selectedSubtotal)
            } else {
                draft.draftOfferAmount
            }

            val hasConfiguredLinkedSpaces = space.additionalSpacesEnabled &&
                space.linkedAdditionalSpaceIds()
                    .filter { it != space.id }
                    .mapNotNull { globalBundle.spacesById[it] }
                    .any { !it.isDisabled }

            val hasConfiguredFacilities = space.facilitiesEnabled &&
                globalBundle.catalogueById.values.any { it.spaceId == space.id && !it.isDisabled }

            // Compute live slot-by-slot availability for linked Additional Event Spaces &
            // space-owned Facilities/Services specifically against the selected date & main time slots
            val draftAddOns = buildDraftAddOnItems(
                primarySpace = space,
                dateIso = draft.draftDateIso,
                selectedMainSlots = selectedItems,
                draft = draft,
                globalBundle = globalBundle
            )

            BidSubmissionUiState(
                space = space,
                draftDateIso = draft.draftDateIso,
                draftDateDisplay = ScheduleSlotCalculator.formatFullDateDisplay(draft.draftDateIso),
                effectiveDayConfig = effective,
                slotsForDraftDate = visibleBookableSlots,
                dateUnavailableMessage = dateBlockedMessage,
                selectedSlotStartTimes = selectedItems.map { it.startTime },
                selectedRangeSummary = rangeSummary,
                selectedStartingSubtotal = selectedSubtotal,
                draftOfferAmount = effectiveOfferText,
                hasConfiguredLinkedSpaces = hasConfiguredLinkedSpaces,
                hasConfiguredFacilities = hasConfiguredFacilities,
                draftAddOns = draftAddOns,
                periodError = draft.periodError,
                confirmedPeriods = draft.confirmedPeriods,
                totalStartingPrice = draft.confirmedPeriods.sumOf { it.combinedStartingSubtotal },
                totalOfferAmount = draft.confirmedPeriods.sumOf { it.combinedOfferTotal },
                activityName = draft.activityName,
                activityType = draft.activityType,
                plannedUseDescription = draft.plannedUseDescription,
                expectedAttendees = draft.expectedAttendees,
                setupEquipmentNotes = draft.setupEquipmentNotes,
                customQuestions = space.customQuestions(),
                customQuestionAnswers = draft.customQuestionAnswers,
                bidderName = draft.bidderName,
                bidderEmail = draft.bidderEmail,
                bidderPhone = draft.bidderPhone,
                shareContactInfo = draft.shareContactInfo,
                submitError = draft.submitError,
                isSubmitting = draft.isSubmitting
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BidSubmissionUiState()
    )

    val customerBidsUiState: StateFlow<CustomerBidsUiState> = combine(
        bidRepository.observeAllProposalsWithPeriods(),
        spaceRepository.allSpaces
    ) { list, allSpaces ->
        val hasPendingTimers = list.any {
            it.proposal.status == BidProposalStatus.PENDING_REVIEW && it.proposal.autoRejectAtMillis != null
        }
        CustomerBidsUiState(
            proposals = list,
            spacesById = allSpaces.associateBy { it.id },
            hasPendingAutoRejectTimers = hasPendingTimers
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CustomerBidsUiState()
    )

    // Marketplace Filter Actions
    fun updateSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun toggleTagFilter(tag: String) {
        val current = _filterState.value.selectedTags
        _filterState.value = _filterState.value.copy(
            selectedTags = if (tag in current) current - tag else current + tag
        )
    }

    fun toggleAttributeFilter(attributeKey: String) {
        val current = _filterState.value.selectedAttributeKeys
        _filterState.value = _filterState.value.copy(
            selectedAttributeKeys = if (attributeKey in current) current - attributeKey else current + attributeKey
        )
    }

    fun clearHomepageQuickChips() {
        _filterState.value = _filterState.value.copy(
            selectedTags = emptySet(),
            selectedAttributeKeys = emptySet()
        )
    }

    fun applyMarketplaceFilter(updatedFilter: MarketplaceFilterState) {
        _filterState.value = updatedFilter.copy(
            searchQuery = _filterState.value.searchQuery,
            selectedTags = _filterState.value.selectedTags
        )
    }

    fun removeSpaceTypeFilter(type: String) {
        _filterState.value = _filterState.value.copy(
            selectedSpaceTypes = _filterState.value.selectedSpaceTypes - type
        )
    }

    fun removeAttributeFilter(attributeKey: String) {
        _filterState.value = _filterState.value.copy(
            selectedAttributeKeys = _filterState.value.selectedAttributeKeys - attributeKey
        )
    }

    fun clearGuestsRange() {
        _filterState.value = _filterState.value.copy(minGuests = null, maxGuests = null)
    }

    fun clearPriceRange() {
        _filterState.value = _filterState.value.copy(minPricePerSlot = null, maxPricePerSlot = null)
    }

    fun clearDateRangeFilter() {
        _filterState.value = _filterState.value.copy(dateFromIso = null, dateToIso = null)
    }

    fun clearTimeWindowFilter() {
        _filterState.value = _filterState.value.copy(timeFrom = null, timeTo = null)
    }

    fun resetSortOption() {
        _filterState.value = _filterState.value.copy(sortOption = MarketplaceSortOption.RECOMMENDED)
    }

    fun clearAllFilters() {
        _filterState.value = MarketplaceFilterState()
    }

    fun selectSpaceForDetail(spaceId: Long?) {
        _selectedSpaceId.value = spaceId
    }

    // Bid Form Actions
    fun startNewBidForSpace(spaceId: Long) {
        _selectedSpaceId.value = spaceId
        val defaultDateIso = ScheduleSlotCalculator.addDaysIso(ScheduleSlotCalculator.todayUtcIso(), 2)
        _bidFormDraft.value = BidFormDraft(draftDateIso = defaultDateIso)

        viewModelScope.launch {
            val customerProfile = userProfileRepository?.getCustomerProfileOnce()
            val space = spaceRepository.getSpaceByIdOnce(spaceId)
            val bundle = globalAvailabilityBundle.value

            val baseBidderName = customerProfile?.displayName?.ifBlank { null } ?: _bidFormDraft.value.bidderName
            val baseBidderEmail = customerProfile?.privateEmail?.ifBlank { null } ?: _bidFormDraft.value.bidderEmail
            val baseBidderPhone = customerProfile?.privatePhone?.ifBlank { null } ?: _bidFormDraft.value.bidderPhone

            // Pre-populate an interactive design preview on Grand Oak Ballroom so the customer
            // immediately sees saved Additional Space & Facility summary cards, enabled Add buttons,
            // and the Added Booking Periods carousel without manual setup (other spaces open clean).
            if (space != null && space.name.contains("Ballroom", ignoreCase = true)) {
                val linkedIds = com.example.data.model.AddOnJsonCodec.parseLongList(space.linkedAdditionalSpaceIdsJson)
                val linkedSpaces = mutableListOf<EventSpaceEntity>()
                for (linkedId in linkedIds) {
                    spaceRepository.getSpaceByIdOnce(linkedId)?.let { linkedSpaces.add(it) }
                }
                val linkedSpace = linkedSpaces.firstOrNull { it.name.contains("Courtyard", ignoreCase = true) }
                    ?: linkedSpaces.firstOrNull()

                val spaceFacilities = catalogueRepository?.getItemsForSpaceOnce(space.id).orEmpty()
                    .filter { !it.isDisabled }
                val greenRoom = spaceFacilities.firstOrNull { it.name.contains("Green Room", ignoreCase = true) }
                    ?: spaceFacilities.firstOrNull()
                val avTech = spaceFacilities.firstOrNull { it.name.contains("Technician", ignoreCase = true) }

                val enabledKeys = mutableSetOf<String>()
                val slotsByKey = mutableMapOf<String, List<String>>()
                val offersByKey = mutableMapOf<String, String>()

                if (linkedSpace != null) {
                    val key = "${PeriodAddOnType.LINKED_SPACE}_${linkedSpace.id}"
                    enabledKeys.add(key)
                    slotsByKey[key] = listOf("10:00", "11:00")
                    offersByKey[key] = String.format(Locale.US, "%.2f", linkedSpace.startingPricePerSlot * 2)
                }
                if (greenRoom != null) {
                    val type = if (greenRoom.category == CatalogueCategory.SERVICE) {
                        PeriodAddOnType.SERVICE
                    } else {
                        PeriodAddOnType.FACILITY
                    }
                    val key = "${type}_${greenRoom.id}"
                    enabledKeys.add(key)
                    slotsByKey[key] = listOf("10:00", "11:00", "12:00")
                    offersByKey[key] = String.format(Locale.US, "%.2f", greenRoom.startingPrice)
                }

                val previewAddedDate = ScheduleSlotCalculator.addDaysIso(ScheduleSlotCalculator.todayUtcIso(), 4)
                val previewAddedPeriodAddOns = buildList {
                    if (avTech != null) {
                        add(
                            PeriodAddOnSelection(
                                addOnType = PeriodAddOnType.SERVICE,
                                targetId = avTech.id,
                                nameSnapshot = avTech.name,
                                startingPriceSubtotal = avTech.startingPrice * 2,
                                offerAmount = avTech.startingPrice * 2,
                                selectedTimeRangesLabel = "15:00–17:00",
                                selectedSlotStartTimes = listOf("15:00", "16:00"),
                                coverImageUri = avTech.allImageUris().firstOrNull()
                            )
                        )
                    }
                }

                val previewPeriod = DraftBidPeriod(
                    dateIso = previewAddedDate,
                    startTime = "14:00",
                    endTime = "17:00",
                    slotStartTimes = listOf("14:00", "15:00", "16:00"),
                    startingPricePerSlot = space.startingPricePerSlot,
                    minAcceptableBidPerSlot = space.minAcceptableBidPerSlot,
                    offerAmount = space.startingPricePerSlot * 3,
                    attachedAddOns = previewAddedPeriodAddOns
                )

                _bidFormDraft.value = _bidFormDraft.value.copy(
                    draftDateIso = defaultDateIso,
                    selectedSlotStartTimes = listOf("10:00", "11:00", "12:00"),
                    draftOfferAmount = String.format(Locale.US, "%.2f", space.startingPricePerSlot * 3),
                    draftAddOnEnabledKeys = enabledKeys,
                    draftAddOnSlotStartTimesByKey = slotsByKey,
                    draftAddOnOfferTextByKey = offersByKey,
                    confirmedPeriods = listOf(previewPeriod),
                    bidderName = baseBidderName,
                    bidderEmail = baseBidderEmail,
                    bidderPhone = baseBidderPhone
                )
            } else {
                _bidFormDraft.value = _bidFormDraft.value.copy(
                    bidderName = baseBidderName,
                    bidderEmail = baseBidderEmail,
                    bidderPhone = baseBidderPhone
                )
            }
        }
    }

    fun selectBidDate(dateIso: String) {
        _bidFormDraft.value = _bidFormDraft.value.copy(
            draftDateIso = dateIso,
            selectedSlotStartTimes = emptyList(),
            draftOfferAmount = "",
            draftAddOnEnabledKeys = emptySet(),
            draftAddOnSlotStartTimesByKey = emptyMap(),
            draftAddOnOfferTextByKey = emptyMap(),
            periodError = null,
            submitError = null
        )
    }

    /**
     * Independently toggles any available slot chip ON or OFF on the currently chosen date.
     * Supports selecting arbitrary non-contiguous slots (e.g., 08:00–09:00 and 18:00–19:00)
     * without auto-filling slots in between or resetting previous selections.
     */
    fun onSlotChipTapped(tappedStartTime: String) {
        val state = bidSubmissionUiState.value
        val slots = state.slotsForDraftDate
        val tappedSlot = slots.find { it.startTime == tappedStartTime } ?: return
        if (!tappedSlot.isEnabled || !tappedSlot.canToggleOff || tappedSlot.hasAcceptedBid) return

        val currentSelectedSet = state.selectedSlotStartTimes.toMutableSet()
        if (!currentSelectedSet.add(tappedSlot.startTime)) {
            currentSelectedSet.remove(tappedSlot.startTime)
        }
        val nextSelection = slots
            .filter { it.startTime in currentSelectedSet }
            .map { it.startTime }
        val nextSelectionSet = nextSelection.toSet()

        val effectivePrice = state.effectiveDayConfig?.startingPricePerSlot ?: 0.0
        val suggestedOffer = if (nextSelection.isEmpty()) {
            ""
        } else {
            String.format(Locale.US, "%.2f", nextSelection.size * effectivePrice)
        }

        // Prune any saved add-on slot selections so they stay strictly within the main space's chosen slots
        val currentDraft = _bidFormDraft.value
        val prunedSlotsByKey = currentDraft.draftAddOnSlotStartTimesByKey
            .mapValues { (_, list) -> list.filter { it in nextSelectionSet } }
            .filterValues { it.isNotEmpty() }
        val prunedEnabledKeys = currentDraft.draftAddOnEnabledKeys.filter { it in prunedSlotsByKey }.toSet()

        _bidFormDraft.value = currentDraft.copy(
            selectedSlotStartTimes = nextSelection,
            draftOfferAmount = suggestedOffer,
            draftAddOnEnabledKeys = prunedEnabledKeys,
            draftAddOnSlotStartTimesByKey = prunedSlotsByKey,
            periodError = null,
            submitError = null
        )
    }

    fun updateDraftOfferAmount(value: String) {
        _bidFormDraft.value = _bidFormDraft.value.copy(
            draftOfferAmount = value,
            periodError = null,
            submitError = null
        )
    }

    /**
     * Live starting-price calculator for an add-on given a chosen subset of main-space slots.
     */
    fun calculateAddOnStartingPrice(key: String, selectedSlotStartTimes: List<String>): Double {
        val state = bidSubmissionUiState.value
        val item = state.draftAddOns.find { it.key == key } ?: return 0.0
        val chosenSlots = state.slotsForDraftDate.filter { it.startTime in selectedSlotStartTimes.toSet() }
        if (chosenSlots.isEmpty()) return 0.0
        val bundle = globalAvailabilityBundle.value
        return if (item.addOnType == PeriodAddOnType.LINKED_SPACE) {
            val linkedSpace = bundle.spacesById[item.targetId] ?: return 0.0
            val eval = AddOnAvailabilityEngine.evaluateLinkedSpaceForSlots(
                linkedSpace = linkedSpace,
                dateIso = state.draftDateIso,
                selectedSlots = chosenSlots,
                dateOverridesForLinkedSpace = bundle.dateOverridesBySpace[linkedSpace.id].orEmpty(),
                slotOverridesForLinkedSpace = bundle.slotOverridesBySpace[linkedSpace.id].orEmpty(),
                allProposals = bundle.allProposals
            )
            if (eval.isAvailable) eval.startingPriceSubtotal else 0.0
        } else {
            val catItem = bundle.catalogueById[item.targetId] ?: return 0.0
            val eval = AddOnAvailabilityEngine.evaluateCatalogueItemForSlots(
                item = catItem,
                dateIso = state.draftDateIso,
                selectedSlots = chosenSlots,
                allProposals = bundle.allProposals
            )
            if (eval.isAvailable) eval.startingPriceSubtotal else 0.0
        }
    }

    /**
     * Validates and saves the customer's chosen subset of time slots and total offer amount
     * for a specific Additional Event Space or Facility/Service. Returns an error message or null on success.
     */
    fun saveDraftAddOnSelection(
        key: String,
        selectedSlotStartTimes: List<String>,
        offerText: String
    ): String? {
        val state = bidSubmissionUiState.value
        val item = state.draftAddOns.find { it.key == key } ?: return "Selected add-on was not found."
        val orderedSelected = item.slotOptions
            .filter { it.startTime in selectedSlotStartTimes.toSet() }
        if (orderedSelected.isEmpty()) {
            return "Select at least one available time slot for ${item.name}."
        }
        val firstUnavailable = orderedSelected.firstOrNull { !it.isAvailable }
        if (firstUnavailable != null) {
            return firstUnavailable.unavailableReason
                ?: "Slot ${firstUnavailable.startTime}–${firstUnavailable.endTime} is unavailable for ${item.name}."
        }

        val liveStarting = calculateAddOnStartingPrice(key, orderedSelected.map { it.startTime })
        val resolvedOffer = if (item.isBiddingEnabled) {
            offerText.trim().toDoubleOrNull()
        } else {
            liveStarting
        }
        if (resolvedOffer == null || resolvedOffer <= 0.0) {
            return "Enter a valid positive total amount for ${item.name}."
        }

        val current = _bidFormDraft.value
        _bidFormDraft.value = current.copy(
            draftAddOnEnabledKeys = current.draftAddOnEnabledKeys + key,
            draftAddOnSlotStartTimesByKey = current.draftAddOnSlotStartTimesByKey + (key to orderedSelected.map { it.startTime }),
            draftAddOnOfferTextByKey = current.draftAddOnOfferTextByKey + (key to String.format(Locale.US, "%.2f", resolvedOffer)),
            periodError = null,
            submitError = null
        )
        return null
    }

    fun removeDraftAddOnSelection(key: String) {
        val current = _bidFormDraft.value
        _bidFormDraft.value = current.copy(
            draftAddOnEnabledKeys = current.draftAddOnEnabledKeys - key,
            draftAddOnSlotStartTimesByKey = current.draftAddOnSlotStartTimesByKey - key,
            draftAddOnOfferTextByKey = current.draftAddOnOfferTextByKey - key,
            periodError = null,
            submitError = null
        )
    }

    fun toggleDraftAddOn(key: String, enabled: Boolean) {
        val item = bidSubmissionUiState.value.draftAddOns.find { it.key == key } ?: return
        if (!enabled) {
            removeDraftAddOnSelection(key)
        } else {
            val availSlots = item.slotOptions.filter { it.isAvailable }.map { it.startTime }
            if (availSlots.isEmpty()) return
            val starting = calculateAddOnStartingPrice(key, availSlots)
            saveDraftAddOnSelection(key, availSlots, String.format(Locale.US, "%.2f", starting))
        }
    }

    fun updateDraftAddOnOffer(key: String, offerText: String) {
        val current = _bidFormDraft.value
        _bidFormDraft.value = current.copy(
            draftAddOnOfferTextByKey = current.draftAddOnOfferTextByKey + (key to offerText),
            periodError = null,
            submitError = null
        )
    }

    fun updateCustomQuestionOpenAnswer(question: CustomQuestionConfig, text: String) {
        val current = _bidFormDraft.value
        val snapshot = CustomQuestionAnswerSnapshot(
            questionId = question.id,
            questionText = question.questionText,
            kind = question.kind,
            openAnswerType = question.openAnswerType,
            isRequired = question.isRequired,
            openAnswerText = text
        )
        _bidFormDraft.value = current.copy(
            customQuestionAnswers = current.customQuestionAnswers + (question.id to snapshot),
            submitError = null
        )
    }

    fun toggleCustomQuestionFixedOption(question: CustomQuestionConfig, option: String) {
        val current = _bidFormDraft.value
        val existingSelected = current.customQuestionAnswers[question.id]?.selectedOptions.orEmpty()
        val updatedSelected = if (question.allowMultipleSelections) {
            if (option in existingSelected) existingSelected - option else existingSelected + option
        } else {
            if (option in existingSelected) emptyList() else listOf(option)
        }
        val snapshot = CustomQuestionAnswerSnapshot(
            questionId = question.id,
            questionText = question.questionText,
            kind = CustomQuestionKind.FIXED,
            fixedOptions = question.fixedOptions,
            allowMultipleSelections = question.allowMultipleSelections,
            isRequired = question.isRequired,
            selectedOptions = updatedSelected
        )
        _bidFormDraft.value = current.copy(
            customQuestionAnswers = current.customQuestionAnswers + (question.id to snapshot),
            submitError = null
        )
    }

    fun addConfirmedBookingPeriod() {
        val state = bidSubmissionUiState.value
        val space = state.space ?: return
        val effective = state.effectiveDayConfig ?: return
        val bundle = globalAvailabilityBundle.value

        val selectedSlots = state.slotsForDraftDate.filter {
            it.startTime in state.selectedSlotStartTimes && it.isEnabled && it.canToggleOff && !it.hasAcceptedBid
        }
        if (selectedSlots.isEmpty()) {
            _bidFormDraft.value = _bidFormDraft.value.copy(
                periodError = "Select at least one available time slot for this date."
            )
            return
        }

        val offerValue = if (space.isBiddingEnabled) {
            state.draftOfferAmount.trim().toDoubleOrNull()
        } else {
            selectedSlots.size * effective.startingPricePerSlot
        }

        if (offerValue == null || offerValue <= 0.0) {
            _bidFormDraft.value = _bidFormDraft.value.copy(
                periodError = "Enter a valid positive bid amount for the selected slots."
            )
            return
        }

        // Validate enabled add-on offers & selected subsets before creating booking periods
        val enabledAddOns = state.draftAddOns.filter { it.isEnabledByCustomer && it.selectedSlotStartTimes.isNotEmpty() }
        val validatedAddOnOffersByKey = mutableMapOf<String, Double>()
        for (addOn in enabledAddOns) {
            val parsed = if (addOn.isBiddingEnabled) {
                addOn.offerText.trim().toDoubleOrNull()
            } else {
                addOn.startingPriceSubtotal
            }
            if (parsed == null || parsed <= 0.0) {
                _bidFormDraft.value = _bidFormDraft.value.copy(
                    periodError = "Enter a valid positive total amount for ${addOn.name}."
                )
                return
            }
            validatedAddOnOffersByKey[addOn.key] = parsed
        }

        val contiguousGroups = BidValidationEngine.groupContiguousSlots(selectedSlots)
        val totalSelectedCount = selectedSlots.size
        val totalOfferCents = kotlin.math.round(offerValue * 100.0).toLong()
        var allocatedCents = 0L

        // Track exact cent allocation per add-on if an add-on spans multiple disconnected blocks
        val addOnAllocatedCents = mutableMapOf<String, Long>()
        val addOnLastBlockIdx = mutableMapOf<String, Int>()
        enabledAddOns.forEach { addOn ->
            val selSet = addOn.selectedSlotStartTimes.toSet()
            contiguousGroups.forEachIndexed { idx, group ->
                if (group.any { it.startTime in selSet }) {
                    addOnLastBlockIdx[addOn.key] = idx
                }
            }
        }

        val newPeriods = contiguousGroups.mapIndexed { idx, group ->
            val groupOfferCents = if (idx == contiguousGroups.lastIndex) {
                totalOfferCents - allocatedCents
            } else {
                kotlin.math.round(totalOfferCents * (group.size.toDouble() / totalSelectedCount.toDouble())).toLong()
            }
            allocatedCents += groupOfferCents

            val blockStart = group.first().startTime
            val blockEnd = group.last().endTime

            val attachedForBlock = enabledAddOns.mapNotNull { addOn ->
                val addOnSelectedSet = addOn.selectedSlotStartTimes.toSet()
                val intersectedSlots = group.filter { it.startTime in addOnSelectedSet }
                if (intersectedSlots.isEmpty()) return@mapNotNull null

                val totalAddOnCents = kotlin.math.round((validatedAddOnOffersByKey[addOn.key] ?: 0.0) * 100.0).toLong()
                val alreadyAlloc = addOnAllocatedCents[addOn.key] ?: 0L
                val blockAddOnCents = if (idx == addOnLastBlockIdx[addOn.key]) {
                    totalAddOnCents - alreadyAlloc
                } else {
                    kotlin.math.round(
                        totalAddOnCents * (intersectedSlots.size.toDouble() / addOn.selectedSlotStartTimes.size.coerceAtLeast(1).toDouble())
                    ).toLong()
                }
                addOnAllocatedCents[addOn.key] = alreadyAlloc + blockAddOnCents
                val blockOffer = blockAddOnCents / 100.0
                val rangeLabel = AddOnAvailabilityEngine.formatSlotRunsLabel(intersectedSlots)
                val slotStarts = intersectedSlots.map { it.startTime }

                if (addOn.addOnType == PeriodAddOnType.LINKED_SPACE) {
                    val linkedSpace = bundle.spacesById[addOn.targetId] ?: return@mapNotNull null
                    val check = AddOnAvailabilityEngine.evaluateLinkedSpaceForSlots(
                        linkedSpace = linkedSpace,
                        dateIso = state.draftDateIso,
                        selectedSlots = intersectedSlots,
                        dateOverridesForLinkedSpace = bundle.dateOverridesBySpace[linkedSpace.id].orEmpty(),
                        slotOverridesForLinkedSpace = bundle.slotOverridesBySpace[linkedSpace.id].orEmpty(),
                        allProposals = bundle.allProposals
                    )
                    PeriodAddOnSelection(
                        addOnType = PeriodAddOnType.LINKED_SPACE,
                        targetId = linkedSpace.id,
                        nameSnapshot = linkedSpace.name,
                        categoryLabel = "Additional Space",
                        startingPriceSubtotal = check.startingPriceSubtotal,
                        minRequiredTotalSnapshot = check.minRequiredTotal,
                        offerAmount = blockOffer,
                        selectedTimeRangesLabel = rangeLabel,
                        selectedSlotStartTimes = slotStarts,
                        coverImageUri = linkedSpace.allImageUris().firstOrNull()
                    )
                } else {
                    val item = bundle.catalogueById[addOn.targetId] ?: return@mapNotNull null
                    val check = AddOnAvailabilityEngine.evaluateCatalogueItemForSlots(
                        item = item,
                        dateIso = state.draftDateIso,
                        selectedSlots = intersectedSlots,
                        allProposals = bundle.allProposals
                    )
                    PeriodAddOnSelection(
                        addOnType = addOn.addOnType,
                        targetId = item.id,
                        nameSnapshot = item.name,
                        categoryLabel = if (item.category == CatalogueCategory.SERVICE) "Service" else "Facility",
                        pricingMode = item.pricingMode,
                        startingPriceSubtotal = check.startingPriceSubtotal,
                        minRequiredTotalSnapshot = check.minRequiredTotal,
                        offerAmount = blockOffer,
                        selectedTimeRangesLabel = rangeLabel,
                        selectedSlotStartTimes = slotStarts,
                        coverImageUri = item.allImageUris().firstOrNull()
                    )
                }
            }

            DraftBidPeriod(
                dateIso = state.draftDateIso,
                startTime = blockStart,
                endTime = blockEnd,
                slotStartTimes = group.map { it.startTime },
                startingPricePerSlot = effective.startingPricePerSlot,
                minAcceptableBidPerSlot = if (space.isBiddingEnabled) effective.minAcceptableBidPerSlot else null,
                offerAmount = groupOfferCents / 100.0,
                attachedAddOns = attachedForBlock
            )
        }

        val updatedPeriods = (_bidFormDraft.value.confirmedPeriods + newPeriods)
            .sortedWith(compareBy<DraftBidPeriod> { it.dateIso }.thenBy { it.startTime })

        _bidFormDraft.value = _bidFormDraft.value.copy(
            confirmedPeriods = updatedPeriods,
            selectedSlotStartTimes = emptyList(),
            draftOfferAmount = "",
            draftAddOnEnabledKeys = emptySet(),
            draftAddOnSlotStartTimesByKey = emptyMap(),
            draftAddOnOfferTextByKey = emptyMap(),
            periodError = null,
            submitError = null
        )
    }

    fun removeConfirmedBookingPeriod(dateIso: String, startTime: String) {
        _bidFormDraft.value = _bidFormDraft.value.copy(
            confirmedPeriods = _bidFormDraft.value.confirmedPeriods.filterNot {
                it.dateIso == dateIso && it.startTime == startTime
            },
            periodError = null,
            submitError = null
        )
    }

    fun updateActivityName(value: String) {
        _bidFormDraft.value = _bidFormDraft.value.copy(activityName = value, submitError = null)
    }

    fun updateActivityType(value: String) {
        _bidFormDraft.value = _bidFormDraft.value.copy(activityType = value, submitError = null)
    }

    fun updatePlannedUseDescription(value: String) {
        _bidFormDraft.value = _bidFormDraft.value.copy(plannedUseDescription = value, submitError = null)
    }

    fun updateExpectedAttendees(value: String) {
        _bidFormDraft.value = _bidFormDraft.value.copy(expectedAttendees = value, submitError = null)
    }

    fun updateSetupEquipmentNotes(value: String) {
        _bidFormDraft.value = _bidFormDraft.value.copy(setupEquipmentNotes = value, submitError = null)
    }

    fun updateBidderName(value: String) {
        _bidFormDraft.value = _bidFormDraft.value.copy(bidderName = value, submitError = null)
    }

    fun updateBidderEmail(value: String) {
        _bidFormDraft.value = _bidFormDraft.value.copy(bidderEmail = value, submitError = null)
    }

    fun updateBidderPhone(value: String) {
        _bidFormDraft.value = _bidFormDraft.value.copy(bidderPhone = value, submitError = null)
    }

    fun updateShareContactInfo(enabled: Boolean) {
        _bidFormDraft.value = _bidFormDraft.value.copy(shareContactInfo = enabled, submitError = null)
    }

    fun submitBidProposal(onSuccess: () -> Unit) {
        val state = bidSubmissionUiState.value
        val space = state.space ?: return
        val draft = _bidFormDraft.value

        val attendeesText = draft.expectedAttendees.trim()
        val parsedAttendees = if (attendeesText.isEmpty()) {
            null
        } else {
            val count = attendeesText.toIntOrNull()
            if (count == null || count <= 0) {
                _bidFormDraft.value = draft.copy(
                    submitError = "Expected attendees must be a positive number."
                )
                return
            }
            count
        }

        val bundle = globalAvailabilityBundle.value
        val orderedAnswers = space.customQuestions().map { q ->
            draft.customQuestionAnswers[q.id] ?: CustomQuestionAnswerSnapshot(
                questionId = q.id,
                questionText = q.questionText,
                kind = q.kind,
                openAnswerType = q.openAnswerType,
                fixedOptions = q.fixedOptions,
                allowMultipleSelections = q.allowMultipleSelections,
                isRequired = q.isRequired
            )
        }

        val validation = BidValidationEngine.validateAndEvaluateProposal(
            space = space,
            draftPeriods = draft.confirmedPeriods,
            activityName = draft.activityName,
            activityType = draft.activityType,
            plannedUseDescription = draft.plannedUseDescription,
            dateOverridesByDate = dateOverridesForSelectedSpace.value,
            slotOverridesByDate = slotOverridesForSelectedSpace.value,
            existingProposalsForSpace = proposalsForSelectedSpace.value,
            customQuestionAnswers = orderedAnswers,
            allSpacesById = bundle.spacesById,
            allCatalogueById = bundle.catalogueById,
            allDateOverridesBySpace = bundle.dateOverridesBySpace,
            allSlotOverridesBySpace = bundle.slotOverridesBySpace,
            allProposals = bundle.allProposals
        )

        when (validation) {
            is BidValidationResult.Invalid -> {
                _bidFormDraft.value = draft.copy(submitError = validation.message)
            }
            is BidValidationResult.Valid -> {
                _bidFormDraft.value = draft.copy(isSubmitting = true, submitError = null)
                viewModelScope.launch {
                    val ownerProfile = userProfileRepository?.getOwnerProfileOnce()
                    val (rawProposalEntity, periodEntities) = BidValidationEngine.buildEntitiesForSubmission(
                        space = space,
                        validation = validation,
                        activityName = draft.activityName,
                        activityType = draft.activityType,
                        plannedUseDescription = draft.plannedUseDescription,
                        expectedAttendees = parsedAttendees,
                        setupEquipmentNotes = draft.setupEquipmentNotes,
                        bidderName = draft.bidderName,
                        bidderEmail = draft.bidderEmail,
                        bidderPhone = draft.bidderPhone,
                        customerContactSharingEnabled = draft.shareContactInfo,
                        ownerContactName = ownerProfile?.displayName ?: "Meridian Hospitality Group",
                        ownerContactEmail = ownerProfile?.privateEmail ?: "maya.lin@venueops.com",
                        ownerContactPhone = ownerProfile?.privatePhone ?: "+1 415 890 2311",
                        customQuestionAnswers = orderedAnswers.filter { it.formattedAnswer().isNotBlank() }
                    )
                    // Reservations-Only v1: always confirm via Two-Way Mutual Agreement
                    val proposalEntity = rawProposalEntity.copy(isPlatformPaymentsSnapshot = false)
                    val initialEvents = BidValidationEngine.buildInitialHistoryEvents(proposalEntity, periodEntities)
                    bidRepository.submitProposal(proposalEntity, periodEntities, initialEvents)
                    _bidFormDraft.value = BidFormDraft()
                    onSuccess()
                }
            }
        }
    }

    fun refreshDueAutoRejections() {
        viewModelScope.launch {
            bidRepository.resolveDueAutoRejections()
            bidRepository.releaseExpiredGates()
        }
    }

    private fun buildDraftAddOnItems(
        primarySpace: EventSpaceEntity,
        dateIso: String,
        selectedMainSlots: List<GeneratedSlotItem>,
        draft: BidFormDraft,
        globalBundle: GlobalAddOnAvailabilityBundle
    ): List<DraftAddOnUiItem> {
        if (selectedMainSlots.isEmpty()) return emptyList()
        val result = mutableListOf<DraftAddOnUiItem>()

        // 1. Linked Additional Event Spaces (only when enabled on primary space)
        if (primarySpace.additionalSpacesEnabled) {
            primarySpace.linkedAdditionalSpaceIds()
                .filter { it != primarySpace.id }
                .mapNotNull { globalBundle.spacesById[it] }
                .filter { !it.isDisabled }
                .forEach { linkedSpace ->
                    val slotOptions = selectedMainSlots.map { slot ->
                        val check = AddOnAvailabilityEngine.checkLinkedSpaceAvailability(
                            linkedSpace = linkedSpace,
                            dateIso = dateIso,
                            startTime = slot.startTime,
                            endTime = slot.endTime,
                            dateOverridesForLinkedSpace = globalBundle.dateOverridesBySpace[linkedSpace.id].orEmpty(),
                            slotOverridesForLinkedSpace = globalBundle.slotOverridesBySpace[linkedSpace.id].orEmpty(),
                            allProposals = globalBundle.allProposals
                        )
                        DraftAddOnSlotOption(
                            startTime = slot.startTime,
                            endTime = slot.endTime,
                            isAvailable = check.isAvailable,
                            unavailableReason = check.reason
                        )
                    }
                    val availableSlotStarts = slotOptions.filter { it.isAvailable }.map { it.startTime }.toSet()
                    val anyAvailable = availableSlotStarts.isNotEmpty()
                    val firstUnavailableReason = slotOptions.firstOrNull { !it.isAvailable }?.unavailableReason

                    val key = "${PeriodAddOnType.LINKED_SPACE}_${linkedSpace.id}"
                    val savedSlotStarts = draft.draftAddOnSlotStartTimesByKey[key]
                        .orEmpty()
                        .filter { it in availableSlotStarts }
                    val isEnabled = anyAvailable && key in draft.draftAddOnEnabledKeys && savedSlotStarts.isNotEmpty()

                    val slotsForPricing = if (savedSlotStarts.isNotEmpty()) {
                        selectedMainSlots.filter { it.startTime in savedSlotStarts.toSet() }
                    } else {
                        selectedMainSlots.filter { it.startTime in availableSlotStarts }
                    }
                    val eval = if (slotsForPricing.isNotEmpty()) {
                        AddOnAvailabilityEngine.evaluateLinkedSpaceForSlots(
                            linkedSpace = linkedSpace,
                            dateIso = dateIso,
                            selectedSlots = slotsForPricing,
                            dateOverridesForLinkedSpace = globalBundle.dateOverridesBySpace[linkedSpace.id].orEmpty(),
                            slotOverridesForLinkedSpace = globalBundle.slotOverridesBySpace[linkedSpace.id].orEmpty(),
                            allProposals = globalBundle.allProposals
                        )
                    } else null
                    val startingSubtotal = eval?.startingPriceSubtotal ?: 0.0
                    val selectedTimesLabel = if (savedSlotStarts.isNotEmpty()) {
                        AddOnAvailabilityEngine.formatSlotRunsLabel(
                            selectedMainSlots.filter { it.startTime in savedSlotStarts.toSet() }
                        )
                    } else ""
                    val offerText = if (!linkedSpace.isBiddingEnabled) {
                        String.format(Locale.US, "%.2f", startingSubtotal)
                    } else {
                        draft.draftAddOnOfferTextByKey[key] ?: String.format(Locale.US, "%.2f", startingSubtotal)
                    }
                    val unitRate = "${linkedSpace.currency} ${String.format(Locale.US, "%.2f", linkedSpace.startingPricePerSlot)} / ${linkedSpace.slotDurationAmount} ${linkedSpace.slotDurationUnit.lowercase(Locale.US)}"

                    result += DraftAddOnUiItem(
                        key = key,
                        addOnType = PeriodAddOnType.LINKED_SPACE,
                        targetId = linkedSpace.id,
                        name = linkedSpace.name,
                        subtitle = "${linkedSpace.spaceType} • Up to ${linkedSpace.capacity} guests",
                        description = linkedSpace.description,
                        imageUris = linkedSpace.allImageUris(),
                        customSpecs = linkedSpace.customSpecifications,
                        currency = linkedSpace.currency,
                        spaceType = linkedSpace.spaceType,
                        capacity = linkedSpace.capacity,
                        address = linkedSpace.address,
                        tags = linkedSpace.tags,
                        unitPricingSummary = unitRate,
                        slotOptions = slotOptions,
                        selectedSlotStartTimes = savedSlotStarts,
                        selectedTimesLabel = selectedTimesLabel,
                        isAvailable = anyAvailable,
                        unavailableReason = if (anyAvailable) null else firstUnavailableReason,
                        isBiddingEnabled = linkedSpace.isBiddingEnabled,
                        startingPriceSubtotal = startingSubtotal,
                        pricingSummary = "${linkedSpace.currency} ${String.format(Locale.US, "%.2f", startingSubtotal)}",
                        isEnabledByCustomer = isEnabled,
                        offerText = offerText
                    )
                }
        }

        // 2. Space-Owned Facilities & Services (STRICT ISOLATION: primarySpace ONLY; never inherited from linked spaces)
        if (primarySpace.facilitiesEnabled) {
            globalBundle.catalogueById.values
                .filter { it.spaceId == primarySpace.id && !it.isDisabled }
                .sortedBy { it.name.lowercase(Locale.US) }
                .forEach { item ->
                    val slotOptions = selectedMainSlots.map { slot ->
                        val check = AddOnAvailabilityEngine.checkCatalogueItemAvailability(
                            item = item,
                            dateIso = dateIso,
                            startTime = slot.startTime,
                            endTime = slot.endTime,
                            allProposals = globalBundle.allProposals
                        )
                        DraftAddOnSlotOption(
                            startTime = slot.startTime,
                            endTime = slot.endTime,
                            isAvailable = check.isAvailable,
                            unavailableReason = check.reason
                        )
                    }
                    val availableSlotStarts = slotOptions.filter { it.isAvailable }.map { it.startTime }.toSet()
                    val anyAvailable = availableSlotStarts.isNotEmpty()
                    val firstUnavailableReason = slotOptions.firstOrNull { !it.isAvailable }?.unavailableReason

                    val addOnType = if (item.category == CatalogueCategory.FACILITY) {
                        PeriodAddOnType.FACILITY
                    } else {
                        PeriodAddOnType.SERVICE
                    }
                    val key = "${addOnType}_${item.id}"
                    val savedSlotStarts = draft.draftAddOnSlotStartTimesByKey[key]
                        .orEmpty()
                        .filter { it in availableSlotStarts }
                    val isEnabled = anyAvailable && key in draft.draftAddOnEnabledKeys && savedSlotStarts.isNotEmpty()

                    val slotsForPricing = if (savedSlotStarts.isNotEmpty()) {
                        selectedMainSlots.filter { it.startTime in savedSlotStarts.toSet() }
                    } else {
                        selectedMainSlots.filter { it.startTime in availableSlotStarts }
                    }
                    val eval = if (slotsForPricing.isNotEmpty()) {
                        AddOnAvailabilityEngine.evaluateCatalogueItemForSlots(
                            item = item,
                            dateIso = dateIso,
                            selectedSlots = slotsForPricing,
                            allProposals = globalBundle.allProposals
                        )
                    } else null
                    val startingSubtotal = eval?.startingPriceSubtotal ?: 0.0
                    val selectedTimesLabel = if (savedSlotStarts.isNotEmpty()) {
                        AddOnAvailabilityEngine.formatSlotRunsLabel(
                            selectedMainSlots.filter { it.startTime in savedSlotStarts.toSet() }
                        )
                    } else ""
                    val offerText = if (!primarySpace.isBiddingEnabled) {
                        String.format(Locale.US, "%.2f", startingSubtotal)
                    } else {
                        draft.draftAddOnOfferTextByKey[key] ?: String.format(Locale.US, "%.2f", startingSubtotal)
                    }

                    result += DraftAddOnUiItem(
                        key = key,
                        addOnType = addOnType,
                        targetId = item.id,
                        name = item.name,
                        subtitle = "${if (item.category == CatalogueCategory.FACILITY) "Facility" else "Service"} • ${item.pricingSummaryLabel()}",
                        description = item.description,
                        imageUris = item.allImageUris(),
                        customSpecs = item.customSpecificationsMap(),
                        currency = item.currency,
                        unitPricingSummary = item.pricingSummaryLabel(),
                        slotOptions = slotOptions,
                        selectedSlotStartTimes = savedSlotStarts,
                        selectedTimesLabel = selectedTimesLabel,
                        isAvailable = anyAvailable,
                        unavailableReason = if (anyAvailable) null else firstUnavailableReason,
                        isBiddingEnabled = primarySpace.isBiddingEnabled,
                        startingPriceSubtotal = startingSubtotal,
                        pricingSummary = "${item.currency} ${String.format(Locale.US, "%.2f", startingSubtotal)}",
                        isEnabledByCustomer = isEnabled,
                        offerText = offerText
                    )
                }
        }

        return result
    }
}
