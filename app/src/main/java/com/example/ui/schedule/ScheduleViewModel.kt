package com.example.ui.schedule

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.bidding.BidValidationEngine
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.DateOverrideEntity
import com.example.data.model.EventSpaceEntity
import com.example.data.model.OperatingWindow
import com.example.data.model.SlotOverrideEntity
import com.example.data.model.TeamActivityCategory
import com.example.data.repository.BidRepository
import com.example.data.repository.EventSpaceRepository
import com.example.data.repository.ScheduleRepository
import com.example.data.roles.RolePermissionEngine
import com.example.data.schedule.DaySummaryCardModel
import com.example.data.schedule.EffectiveDayConfig
import com.example.data.schedule.GeneratedSlotItem
import com.example.data.schedule.ScheduleSlotCalculator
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

enum class DateQuickRange(val label: String) {
    NEXT_7_DAYS("Next 7 days"),
    THIS_MONTH("This month"),
    NEXT_MONTH("Next month"),
    FULL_YEAR("Full year"),
    CUSTOM("Custom range")
}

private data class SearchCriteria(
    val quickRange: DateQuickRange = DateQuickRange.NEXT_7_DAYS,
    val fromDateIso: String = ScheduleSlotCalculator.todayUtcIso(),
    val toDateIso: String = ScheduleSlotCalculator.addDaysIso(ScheduleSlotCalculator.todayUtcIso(), 6),
    val executedFromIso: String? = null,
    val executedToIso: String? = null,
    val rangeError: String? = null
)

private data class DayConfigDraft(
    val isOpen: Boolean = true,
    val windows: List<OperatingWindow> = emptyList(),
    val slotDurationAmount: String = "60",
    val slotDurationUnit: String = "MINUTES",
    val startingPrice: String = "50.0",
    val minBid: String = "",
    val slotDurationError: String? = null,
    val priceError: String? = null,
    val minBidError: String? = null,
    val windowsError: String? = null,
    val isSaving: Boolean = false
)

data class DateManagementOverviewUiState(
    val space: EventSpaceEntity? = null,
    val nextSevenDays: List<DaySummaryCardModel> = emptyList(),
    val quickRange: DateQuickRange = DateQuickRange.NEXT_7_DAYS,
    val fromDateIso: String = ScheduleSlotCalculator.todayUtcIso(),
    val toDateIso: String = ScheduleSlotCalculator.addDaysIso(ScheduleSlotCalculator.todayUtcIso(), 6),
    val rangeError: String? = null,
    val hasSearched: Boolean = false,
    val searchResultsGroupedByMonth: List<Pair<String, List<DaySummaryCardModel>>> = emptyList()
)

data class SelectedDateUiState(
    val space: EventSpaceEntity? = null,
    val dateIso: String = "",
    val dateDisplay: String = "",
    val selectedTab: Int = 0,
    val effectiveConfig: EffectiveDayConfig? = null,
    val draftIsOpen: Boolean = true,
    val draftWindows: List<OperatingWindow> = emptyList(),
    val draftSlotDurationAmount: String = "60",
    val draftSlotDurationUnit: String = "MINUTES",
    val draftStartingPrice: String = "50.0",
    val draftMinBid: String = "",
    val slotDurationError: String? = null,
    val priceError: String? = null,
    val minBidError: String? = null,
    val windowsError: String? = null,
    val isSaving: Boolean = false,
    val slots: List<GeneratedSlotItem> = emptyList()
)

data class SelectedSlotUiState(
    val space: EventSpaceEntity? = null,
    val dateIso: String = "",
    val dateDisplay: String = "",
    val effectiveConfig: EffectiveDayConfig? = null,
    val slot: GeneratedSlotItem? = null,
    val proposals: List<BidProposalWithPeriods> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleViewModel(
    private val spaceRepository: EventSpaceRepository,
    private val scheduleRepository: ScheduleRepository,
    private val bidRepository: BidRepository
) : ViewModel() {

    var operationalAuditLogger: ((
        category: String,
        permissionKey: String,
        actionTitle: String,
        actionDetails: String,
        targetName: String
    ) -> Unit)? = null

    private val _activeSpaceId = MutableStateFlow<Long?>(null)
    private val _selectedDateIso = MutableStateFlow(ScheduleSlotCalculator.todayUtcIso())
    private val _selectedTab = MutableStateFlow(0)
    private val _selectedSlotStartTime = MutableStateFlow<String?>(null)
    private val _searchCriteria = MutableStateFlow(SearchCriteria())
    private val _dayConfigDraft = MutableStateFlow(DayConfigDraft())

    private val activeSpaceFlow: Flow<EventSpaceEntity?> = combine(
        _activeSpaceId,
        spaceRepository.allSpaces
    ) { spaceId, spaces ->
        spaceId?.let { id -> spaces.find { it.id == id } }
    }

    private val dateOverridesMapState: StateFlow<Map<String, DateOverrideEntity>> =
        _activeSpaceId.flatMapLatest { spaceId ->
            if (spaceId == null) {
                flowOf(emptyMap())
            } else {
                combine(scheduleRepository.observeDateOverrides(spaceId)) { array ->
                    array[0].associateBy { it.dateIso }
                }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = emptyMap()
        )

    private val slotOverridesByDateFlow: Flow<Map<String, Map<String, SlotOverrideEntity>>> =
        _activeSpaceId.flatMapLatest { spaceId ->
            if (spaceId == null) {
                flowOf(emptyMap())
            } else {
                combine(scheduleRepository.observeSlotOverrides(spaceId)) { array ->
                    array[0].groupBy { it.dateIso }
                        .mapValues { (_, list) -> list.associateBy { it.startTime } }
                }
            }
        }

    private val ownerSlotProposalsByDateFlow: Flow<Map<String, Map<String, List<BidProposalWithPeriods>>>> =
        _activeSpaceId.flatMapLatest { spaceId ->
            if (spaceId == null) {
                flowOf(emptyMap())
            } else {
                combine(bidRepository.observeProposalsForSpace(spaceId)) { array ->
                    BidValidationEngine.buildOwnerSlotProposalIndex(array[0])
                }
            }
        }

    val overviewUiState: StateFlow<DateManagementOverviewUiState> = combine(
        activeSpaceFlow,
        dateOverridesMapState,
        slotOverridesByDateFlow,
        ownerSlotProposalsByDateFlow,
        _searchCriteria
    ) { space, dateOverrides, slotOverridesByDate, proposalsByDate, search ->
        if (space == null) {
            DateManagementOverviewUiState()
        } else {
            val today = ScheduleSlotCalculator.todayUtcIso()
            val next7Dates = (0..6).map { ScheduleSlotCalculator.addDaysIso(today, it) }
            val next7Summaries = next7Dates.map { iso ->
                ScheduleSlotCalculator.buildDaySummary(
                    space = space,
                    dateIso = iso,
                    dateOverride = dateOverrides[iso],
                    slotOverridesForDate = slotOverridesByDate[iso].orEmpty(),
                    slotProposalsByStartTime = proposalsByDate[iso].orEmpty()
                )
            }

            val groupedResults = if (search.executedFromIso != null && search.executedToIso != null) {
                val rangeDates = ScheduleSlotCalculator.enumerateDateRange(
                    search.executedFromIso,
                    search.executedToIso
                )
                rangeDates.map { iso ->
                    ScheduleSlotCalculator.buildDaySummary(
                        space = space,
                        dateIso = iso,
                        dateOverride = dateOverrides[iso],
                        slotOverridesForDate = slotOverridesByDate[iso].orEmpty(),
                        slotProposalsByStartTime = proposalsByDate[iso].orEmpty()
                    )
                }.groupBy { it.monthLabel }.toList()
            } else {
                emptyList()
            }

            DateManagementOverviewUiState(
                space = space,
                nextSevenDays = next7Summaries,
                quickRange = search.quickRange,
                fromDateIso = search.fromDateIso,
                toDateIso = search.toDateIso,
                rangeError = search.rangeError,
                hasSearched = search.executedFromIso != null,
                searchResultsGroupedByMonth = groupedResults
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = DateManagementOverviewUiState()
    )

    val selectedDateUiState: StateFlow<SelectedDateUiState> = combine(
        combine(activeSpaceFlow, _selectedDateIso, _selectedTab) { space, dateIso, tab ->
            Triple(space, dateIso, tab)
        },
        dateOverridesMapState,
        slotOverridesByDateFlow,
        ownerSlotProposalsByDateFlow,
        _dayConfigDraft
    ) { (space, dateIso, tab), dateOverrides, slotOverridesByDate, proposalsByDate, draft ->
        if (space == null || dateIso.isBlank()) {
            SelectedDateUiState()
        } else {
            val override = dateOverrides[dateIso]
            val slotMap = slotOverridesByDate[dateIso].orEmpty()
            val slotProposals = proposalsByDate[dateIso].orEmpty()
            val effective = ScheduleSlotCalculator.resolveEffectiveConfig(space, dateIso, override)
            val generatedSlots = ScheduleSlotCalculator.generateSlotsForDay(effective, slotMap, slotProposals)
            SelectedDateUiState(
                space = space,
                dateIso = dateIso,
                dateDisplay = ScheduleSlotCalculator.formatFullDateDisplay(dateIso),
                selectedTab = tab,
                effectiveConfig = effective,
                draftIsOpen = draft.isOpen,
                draftWindows = draft.windows,
                draftSlotDurationAmount = draft.slotDurationAmount,
                draftSlotDurationUnit = draft.slotDurationUnit,
                draftStartingPrice = draft.startingPrice,
                draftMinBid = draft.minBid,
                slotDurationError = draft.slotDurationError,
                priceError = draft.priceError,
                minBidError = draft.minBidError,
                windowsError = draft.windowsError,
                isSaving = draft.isSaving,
                slots = generatedSlots
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SelectedDateUiState()
    )

    val selectedSlotUiState: StateFlow<SelectedSlotUiState> = combine(
        selectedDateUiState,
        ownerSlotProposalsByDateFlow,
        _selectedSlotStartTime
    ) { dateState, proposalsByDate, startTime ->
        val slot = startTime?.let { st -> dateState.slots.find { it.startTime == st } }
        val slotProposals = if (startTime != null && dateState.dateIso.isNotBlank()) {
            proposalsByDate[dateState.dateIso]?.get(startTime).orEmpty()
        } else {
            emptyList()
        }
        SelectedSlotUiState(
            space = dateState.space,
            dateIso = dateState.dateIso,
            dateDisplay = dateState.dateDisplay,
            effectiveConfig = dateState.effectiveConfig,
            slot = slot,
            proposals = slotProposals
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SelectedSlotUiState()
    )

    fun openSpaceSchedule(spaceId: Long) {
        _activeSpaceId.value = spaceId
        viewModelScope.launch {
            bidRepository.resolveDueAutoRejections()
        }
        val today = ScheduleSlotCalculator.todayUtcIso()
        _searchCriteria.value = SearchCriteria(
            quickRange = DateQuickRange.NEXT_7_DAYS,
            fromDateIso = today,
            toDateIso = ScheduleSlotCalculator.addDaysIso(today, 6)
        )
    }

    fun selectQuickRange(range: DateQuickRange) {
        val today = ScheduleSlotCalculator.todayUtcIso()
        val (from, to) = when (range) {
            DateQuickRange.NEXT_7_DAYS -> today to ScheduleSlotCalculator.addDaysIso(today, 6)
            DateQuickRange.THIS_MONTH -> ScheduleSlotCalculator.monthBoundsForOffset(0)
            DateQuickRange.NEXT_MONTH -> ScheduleSlotCalculator.monthBoundsForOffset(1)
            DateQuickRange.FULL_YEAR -> ScheduleSlotCalculator.fullYearBounds()
            DateQuickRange.CUSTOM -> _searchCriteria.value.fromDateIso to _searchCriteria.value.toDateIso
        }
        _searchCriteria.value = _searchCriteria.value.copy(
            quickRange = range,
            fromDateIso = from,
            toDateIso = to,
            rangeError = null
        )
    }

    fun updateFromDate(dateIso: String) {
        _searchCriteria.value = _searchCriteria.value.copy(
            quickRange = DateQuickRange.CUSTOM,
            fromDateIso = dateIso,
            rangeError = null
        )
    }

    fun updateToDate(dateIso: String) {
        _searchCriteria.value = _searchCriteria.value.copy(
            quickRange = DateQuickRange.CUSTOM,
            toDateIso = dateIso,
            rangeError = null
        )
    }

    /**
     * Validates and applies the date search.
     * Returns the single date ISO string if From == To so the caller can open that date directly,
     * or null if a multi-date list is displayed (or validation fails).
     */
    fun runDateSearch(): String? {
        val current = _searchCriteria.value
        if (current.fromDateIso > current.toDateIso) {
            _searchCriteria.value = current.copy(
                rangeError = "From date cannot be later than To date."
            )
            return null
        }
        if (current.fromDateIso == current.toDateIso) {
            _searchCriteria.value = current.copy(rangeError = null)
            return current.fromDateIso
        }
        _searchCriteria.value = current.copy(
            executedFromIso = current.fromDateIso,
            executedToIso = current.toDateIso,
            rangeError = null
        )
        return null
    }

    fun clearSearchResults() {
        _searchCriteria.value = _searchCriteria.value.copy(
            executedFromIso = null,
            executedToIso = null,
            rangeError = null
        )
    }

    fun openDate(dateIso: String, initialTab: Int = 0) {
        _selectedDateIso.value = dateIso
        _selectedTab.value = initialTab
        hydrateDraftForDate(dateIso)
    }

    fun selectTab(tabIndex: Int) {
        _selectedTab.value = tabIndex
    }

    fun selectSlot(startTime: String) {
        _selectedSlotStartTime.value = startTime
    }

    fun toggleDraftOpen(isOpen: Boolean) {
        val current = _dayConfigDraft.value
        val fallbackWindows = if (isOpen && current.windows.isEmpty()) {
            listOf(OperatingWindow(startTime = "09:00", endTime = "17:00", daysOfWeek = emptyList()))
        } else {
            current.windows
        }
        _dayConfigDraft.value = current.copy(
            isOpen = isOpen,
            windows = fallbackWindows,
            windowsError = null
        )
    }

    fun addDraftWindow(startTime: String, endTime: String) {
        val dateWeekday = ScheduleSlotCalculator.weekdayCodeForIso(_selectedDateIso.value)
        val newWin = OperatingWindow(
            startTime = startTime,
            endTime = endTime,
            daysOfWeek = listOf(dateWeekday)
        )
        _dayConfigDraft.value = _dayConfigDraft.value.copy(
            windows = _dayConfigDraft.value.windows + newWin,
            windowsError = null
        )
    }

    fun updateDraftWindow(window: OperatingWindow) {
        _dayConfigDraft.value = _dayConfigDraft.value.copy(
            windows = _dayConfigDraft.value.windows.map { if (it.id == window.id) window else it },
            windowsError = null
        )
    }

    fun removeDraftWindow(windowId: String) {
        _dayConfigDraft.value = _dayConfigDraft.value.copy(
            windows = _dayConfigDraft.value.windows.filter { it.id != windowId },
            windowsError = null
        )
    }

    fun updateDraftSlotAmount(amount: String) {
        _dayConfigDraft.value = _dayConfigDraft.value.copy(
            slotDurationAmount = amount,
            slotDurationError = null
        )
    }

    fun updateDraftSlotUnit(unit: String) {
        _dayConfigDraft.value = _dayConfigDraft.value.copy(
            slotDurationUnit = unit,
            slotDurationError = null
        )
    }

    fun updateDraftStartingPrice(price: String) {
        _dayConfigDraft.value = _dayConfigDraft.value.copy(
            startingPrice = price,
            priceError = null
        )
    }

    fun updateDraftMinBid(bid: String) {
        _dayConfigDraft.value = _dayConfigDraft.value.copy(
            minBid = bid,
            minBidError = null
        )
    }

    fun saveDayConfiguration(onSaved: () -> Unit): Boolean {
        val currentState = selectedDateUiState.value
        val space = currentState.space ?: return false
        val dateIso = currentState.dateIso
        val draft = _dayConfigDraft.value

        var hasError = false

        if (draft.isOpen && draft.windows.isEmpty()) {
            _dayConfigDraft.value = _dayConfigDraft.value.copy(
                windowsError = "Add at least one operating window while date is Open."
            )
            hasError = true
        }

        val slotAmount = draft.slotDurationAmount.toIntOrNull()
        if (slotAmount == null || slotAmount <= 0) {
            _dayConfigDraft.value = _dayConfigDraft.value.copy(
                slotDurationError = "Enter a valid positive duration"
            )
            hasError = true
        } else if (draft.slotDurationUnit == "MINUTES" && slotAmount > 1440) {
            _dayConfigDraft.value = _dayConfigDraft.value.copy(
                slotDurationError = "Minutes cannot exceed 1,440 (24 hours)"
            )
            hasError = true
        } else if (draft.slotDurationUnit == "HOURS" && slotAmount > 24) {
            _dayConfigDraft.value = _dayConfigDraft.value.copy(
                slotDurationError = "Hours cannot exceed 24"
            )
            hasError = true
        }

        val price = draft.startingPrice.toDoubleOrNull()
        if (price == null || price < 0.0) {
            _dayConfigDraft.value = _dayConfigDraft.value.copy(
                priceError = "Enter a valid non-negative starting price"
            )
            hasError = true
        }

        var minBidValue: Double? = null
        if (space.isBiddingEnabled && draft.minBid.isNotBlank()) {
            minBidValue = draft.minBid.toDoubleOrNull()
            if (minBidValue == null || minBidValue < 0.0) {
                _dayConfigDraft.value = _dayConfigDraft.value.copy(
                    minBidError = "Enter a valid non-negative minimum bid"
                )
                hasError = true
            } else if (price != null && minBidValue > price) {
                _dayConfigDraft.value = _dayConfigDraft.value.copy(
                    minBidError = "Minimum bid should not exceed starting price"
                )
                hasError = true
            }
        }

        if (hasError) return false

        val defaultConfig = ScheduleSlotCalculator.resolveEffectiveConfig(space, dateIso, null)
        val activeOverride = if (draft.isOpen == defaultConfig.isDefaultOpen) null else draft.isOpen

        val defaultWindowsJson = ScheduleSlotCalculator.serializeWindowsJson(defaultConfig.operatingWindows)
        val draftWindowsJson = ScheduleSlotCalculator.serializeWindowsJson(draft.windows)
        val windowsOverride = if (draftWindowsJson == defaultWindowsJson) null else draftWindowsJson

        val isDurationSameAsDefault =
            slotAmount == space.slotDurationAmount && draft.slotDurationUnit == space.slotDurationUnit
        val slotAmountOverride = if (isDurationSameAsDefault) null else slotAmount
        val slotUnitOverride = if (isDurationSameAsDefault) null else draft.slotDurationUnit

        val priceOverride = if (price == space.startingPricePerSlot) null else price
        val minBidOverride = if (!space.isBiddingEnabled || minBidValue == space.minAcceptableBidPerSlot) {
            null
        } else {
            minBidValue
        }

        val hasAnyOverride = activeOverride != null ||
            windowsOverride != null ||
            slotAmountOverride != null ||
            priceOverride != null ||
            minBidOverride != null

        _dayConfigDraft.value = _dayConfigDraft.value.copy(isSaving = true)

        viewModelScope.launch {
            if (!hasAnyOverride) {
                scheduleRepository.resetDateOverride(space.id, dateIso)
            } else {
                scheduleRepository.saveDateOverride(
                    DateOverrideEntity(
                        id = "${space.id}_$dateIso",
                        spaceId = space.id,
                        dateIso = dateIso,
                        isActiveOverride = activeOverride,
                        operatingWindowsJson = windowsOverride,
                        slotDurationAmountOverride = slotAmountOverride,
                        slotDurationUnitOverride = slotUnitOverride,
                        startingPriceOverride = priceOverride,
                        minAcceptableBidOverride = minBidOverride
                    )
                )
            }
            _dayConfigDraft.value = _dayConfigDraft.value.copy(isSaving = false)
            operationalAuditLogger?.invoke(
                TeamActivityCategory.DATE_MANAGEMENT,
                if (priceOverride != null || minBidOverride != null) {
                    RolePermissionEngine.DM_DAY_PRICING
                } else if (windowsOverride != null) {
                    RolePermissionEngine.DM_DAY_WINDOWS
                } else if (slotAmountOverride != null) {
                    RolePermissionEngine.DM_DAY_SLOTS_CONFIG
                } else {
                    RolePermissionEngine.DM_DAY_ACTIVE
                },
                "Updated Day Schedule",
                "Saved schedule configuration for ${space.name} on $dateIso (${if (draft.isOpen) "Open" else "Closed"}).",
                "${space.name} • $dateIso"
            )
            onSaved()
        }
        return true
    }

    fun resetDayConfigurationToDefaults(onResetComplete: () -> Unit) {
        val space = selectedDateUiState.value.space ?: return
        val dateIso = selectedDateUiState.value.dateIso
        viewModelScope.launch {
            scheduleRepository.resetDateOverride(space.id, dateIso)
            val defaultConfig = ScheduleSlotCalculator.resolveEffectiveConfig(space, dateIso, null)
            applyConfigToDraft(defaultConfig)
            operationalAuditLogger?.invoke(
                TeamActivityCategory.DATE_MANAGEMENT,
                RolePermissionEngine.DM_DAY_RESET,
                "Reset Day Schedule",
                "Restored ${space.name} schedule on $dateIso back to space defaults.",
                "${space.name} • $dateIso"
            )
            onResetComplete()
        }
    }

    fun setSlotEnabled(startTime: String, endTime: String, enabled: Boolean) {
        val space = selectedDateUiState.value.space ?: return
        val dateIso = selectedDateUiState.value.dateIso
        viewModelScope.launch {
            scheduleRepository.setSlotEnabled(
                spaceId = space.id,
                dateIso = dateIso,
                startTime = startTime,
                endTime = endTime,
                isEnabled = enabled
            )
            operationalAuditLogger?.invoke(
                TeamActivityCategory.DATE_MANAGEMENT,
                RolePermissionEngine.DM_MANAGE_SLOTS,
                if (enabled) "Enabled Time Slot" else "Disabled Time Slot",
                "${if (enabled) "Enabled" else "Disabled"} slot $startTime–$endTime for ${space.name} on $dateIso.",
                "${space.name} • $dateIso"
            )
        }
    }

    private fun hydrateDraftForDate(dateIso: String) {
        val space = overviewUiState.value.space ?: return
        val override = dateOverridesMapState.value[dateIso]
        val effective = ScheduleSlotCalculator.resolveEffectiveConfig(space, dateIso, override)
        applyConfigToDraft(effective)
    }

    private fun applyConfigToDraft(config: EffectiveDayConfig) {
        _dayConfigDraft.value = DayConfigDraft(
            isOpen = config.isOpen,
            windows = config.operatingWindows,
            slotDurationAmount = config.slotDurationAmount.toString(),
            slotDurationUnit = config.slotDurationUnit,
            startingPrice = config.startingPricePerSlot.toString(),
            minBid = config.minAcceptableBidPerSlot?.toString() ?: ""
        )
    }
}
