package com.example.ui.negotiation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.bidding.BidValidationEngine
import com.example.data.bidding.GateExclusivityResult
import com.example.data.bidding.IncomingDecision
import com.example.data.bidding.NegotiationEngine
import com.example.data.bidding.NegotiationRoundResult
import com.example.data.bidding.StagedBlockResponse
import com.example.data.booking.BookingPolicyEngine
import com.example.data.model.BidPeriodEntity
import com.example.data.model.BidProposalEntity
import com.example.data.model.BidProposalStatus
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.DateOverrideEntity
import com.example.data.model.EventSpaceEntity
import com.example.data.model.NegotiationActor
import com.example.data.model.NegotiationHistoryEventEntity
import com.example.data.model.PeriodPendingChangeType
import com.example.data.model.SlotOverrideEntity
import com.example.data.repository.BidRepository
import com.example.data.repository.BookingRepository
import com.example.data.repository.CatalogueRepository
import com.example.data.repository.EventSpaceRepository
import com.example.data.repository.ScheduleRepository
import com.example.data.schedule.EffectiveDayConfig
import com.example.data.schedule.GeneratedSlotItem
import com.example.data.schedule.ScheduleSlotCalculator
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class OwnerBidFilter(val label: String) {
    ALL("All"),
    NEEDS_ACTION("Needs Action"),
    WAITING("Waiting"),
    CONFIRMED("Confirmed"),
    CLOSED("Closed")
}

data class OwnerBidsListUiState(
    val selectedFilter: OwnerBidFilter = OwnerBidFilter.ALL,
    val allOwnerVisibleBids: List<BidProposalWithPeriods> = emptyList(),
    val filteredBids: List<BidProposalWithPeriods> = emptyList(),
    val spacesById: Map<Long, EventSpaceEntity> = emptyMap(),
    val needsActionCount: Int = 0
)

data class AlterationSheetDraft(
    val blockKey: String = "",
    val dateIso: String = "",
    val selectedSlotStartTimes: List<String> = emptyList(),
    val offerText: String = "",
    val error: String? = null
)

data class ProposalReviewUiState(
    val isOwnerView: Boolean = true,
    val proposal: BidProposalEntity? = null,
    val space: EventSpaceEntity? = null,
    val periods: List<BidPeriodEntity> = emptyList(),
    val historyEvents: List<NegotiationHistoryEventEntity> = emptyList(),
    val stagedByBlockKey: Map<String, StagedBlockResponse> = emptyMap(),
    val actionError: String? = null,
    val isBusy: Boolean = false,
    // Alteration modal helper state
    val alterationDraft: AlterationSheetDraft? = null,
    val alterationDayConfig: EffectiveDayConfig? = null,
    val alterationAvailableSlots: List<GeneratedSlotItem> = emptyList(),
    val alterationDateBlockedReason: String? = null
) {
    val currentActor: String
        get() = if (isOwnerView) NegotiationActor.OWNER else NegotiationActor.CUSTOMER

    val isMyTurnToNegotiate: Boolean
        get() {
            val p = proposal ?: return false
            if (!BidProposalStatus.isActiveNegotiation(p.status)) return false
            if (p.status == BidProposalStatus.TERMS_AGREED) return isOwnerView
            return p.awaitingParty == currentActor
        }

    val hasAnyStagedCounter: Boolean
        get() = stagedByBlockKey.values.any {
            it.counterChangeType != PeriodPendingChangeType.NONE ||
                it.incomingDecision == IncomingDecision.REJECT
        }
}

data class BlockHistoryUiState(
    val proposal: BidProposalEntity? = null,
    val filterBlockKey: String? = null, // null = full proposal timeline
    val title: String = "Negotiation History",
    val events: List<NegotiationHistoryEventEntity> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
class NegotiationViewModel(
    private val spaceRepository: EventSpaceRepository,
    private val scheduleRepository: ScheduleRepository,
    private val bidRepository: BidRepository,
    private val bookingRepository: BookingRepository,
    private val catalogueRepository: CatalogueRepository? = null
) : ViewModel() {

    private data class GlobalAddOnContext(
        val allSpacesById: Map<Long, EventSpaceEntity> = emptyMap(),
        val allCatalogueById: Map<Long, CatalogueItemEntity> = emptyMap(),
        val allDateOverridesBySpace: Map<Long, Map<String, DateOverrideEntity>> = emptyMap(),
        val allSlotOverridesBySpace: Map<Long, Map<String, Map<String, SlotOverrideEntity>>> = emptyMap(),
        val allProposals: List<BidProposalWithPeriods> = emptyList()
    )

    private val globalAddOnContextState: StateFlow<GlobalAddOnContext> = combine(
        spaceRepository.allSpaces,
        catalogueRepository?.allItems ?: flowOf(emptyList()),
        scheduleRepository.observeAllDateOverrides(),
        scheduleRepository.observeAllSlotOverrides(),
        bidRepository.observeAllProposalsWithPeriods()
    ) { spaces, catalogue, dateOverrides, slotOverrides, proposals ->
        GlobalAddOnContext(
            allSpacesById = spaces.associateBy { it.id },
            allCatalogueById = catalogue.associateBy { it.id },
            allDateOverridesBySpace = dateOverrides
                .groupBy { it.spaceId }
                .mapValues { (_, list) -> list.associateBy { it.dateIso } },
            allSlotOverridesBySpace = slotOverrides
                .groupBy { it.spaceId }
                .mapValues { (_, list) ->
                    list.groupBy { it.dateIso }.mapValues { (_, slotList) ->
                        slotList.associateBy { it.startTime }
                    }
                },
            allProposals = proposals
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, GlobalAddOnContext())

    private val _ownerFilter = MutableStateFlow(OwnerBidFilter.ALL)
    private val _activeProposalId = MutableStateFlow<Long?>(null)
    private val _isOwnerView = MutableStateFlow(true)
    private val _stagedByBlockKey = MutableStateFlow<Map<String, StagedBlockResponse>>(emptyMap())
    private val _actionError = MutableStateFlow<String?>(null)
    private val _isBusy = MutableStateFlow(false)
    private val _alterationDraft = MutableStateFlow<AlterationSheetDraft?>(null)
    private val _historyFilterBlockKey = MutableStateFlow<String?>(null)
    private val _historyTitle = MutableStateFlow("Negotiation History")

    val ownerBidsListUiState: StateFlow<OwnerBidsListUiState> = combine(
        bidRepository.observeAllProposalsWithPeriods(),
        spaceRepository.allSpaces,
        _ownerFilter
    ) { allProposals, allSpaces, filter ->
        // Exclude hidden below-minimum auto-reject pending proposals from owner view
        val ownerVisible = allProposals.filter { item ->
            val p = item.proposal
            !(p.status == BidProposalStatus.PENDING_REVIEW && p.autoRejectAtMillis != null) &&
                p.status != BidProposalStatus.AUTO_REJECTED
        }

        val needsActionCount = ownerVisible.count { item ->
            val s = item.proposal.status
            (BidProposalStatus.isActiveNegotiation(s) && item.proposal.awaitingParty == NegotiationActor.OWNER) ||
                s == BidProposalStatus.TERMS_AGREED
        }

        val filtered = when (filter) {
            OwnerBidFilter.ALL -> ownerVisible
            OwnerBidFilter.NEEDS_ACTION -> ownerVisible.filter { item ->
                val s = item.proposal.status
                (BidProposalStatus.isActiveNegotiation(s) && item.proposal.awaitingParty == NegotiationActor.OWNER) ||
                    s == BidProposalStatus.TERMS_AGREED
            }
            OwnerBidFilter.WAITING -> ownerVisible.filter { item ->
                val s = item.proposal.status
                (BidProposalStatus.isActiveNegotiation(s) && item.proposal.awaitingParty == NegotiationActor.CUSTOMER) ||
                    s == BidProposalStatus.ACCEPTED_AWAITING_PAYMENT ||
                    s == BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT
            }
            OwnerBidFilter.CONFIRMED -> ownerVisible.filter {
                BidProposalStatus.isConfirmedBooking(it.proposal.status)
            }
            OwnerBidFilter.CLOSED -> ownerVisible.filter {
                BidProposalStatus.isTerminalClosed(it.proposal.status)
            }
        }

        OwnerBidsListUiState(
            selectedFilter = filter,
            allOwnerVisibleBids = ownerVisible,
            filteredBids = filtered,
            spacesById = allSpaces.associateBy { it.id },
            needsActionCount = needsActionCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = OwnerBidsListUiState()
    )

    private val activeProposalFullFlow = _activeProposalId.flatMapLatest { id ->
        if (id == null) flowOf(null) else bidRepository.observeProposalFullDetails(id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val activeSpaceIdFlow = combine(activeProposalFullFlow) { arr ->
        arr[0]?.proposal?.spaceId
    }

    private val dateOverridesState: StateFlow<Map<String, DateOverrideEntity>> =
        activeSpaceIdFlow.flatMapLatest { spaceId ->
            if (spaceId == null) flowOf(emptyMap())
            else combine(scheduleRepository.observeDateOverrides(spaceId)) { arr ->
                arr[0].associateBy { it.dateIso }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val slotOverridesState: StateFlow<Map<String, Map<String, SlotOverrideEntity>>> =
        activeSpaceIdFlow.flatMapLatest { spaceId ->
            if (spaceId == null) flowOf(emptyMap())
            else combine(scheduleRepository.observeSlotOverrides(spaceId)) { arr ->
                arr[0].groupBy { it.dateIso }.mapValues { (_, list) -> list.associateBy { it.startTime } }
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val spaceProposalsState: StateFlow<List<BidProposalWithPeriods>> =
        activeSpaceIdFlow.flatMapLatest { spaceId ->
            if (spaceId == null) flowOf(emptyList()) else bidRepository.observeProposalsForSpace(spaceId)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val reviewUiState: StateFlow<ProposalReviewUiState> = combine(
        combine(activeProposalFullFlow, spaceRepository.allSpaces, _isOwnerView) { full, spaces, ownerView ->
            Triple(full, spaces, ownerView)
        },
        combine(_stagedByBlockKey, _actionError, _isBusy) { staged, err, busy ->
            Triple(staged, err, busy)
        },
        combine(dateOverridesState, slotOverridesState, spaceProposalsState) { dOv, sOv, spProps ->
            Triple(dOv, sOv, spProps)
        },
        _alterationDraft
    ) { (full, spaces, ownerView), (staged, err, busy), (dateOverrides, slotOverrides, spaceProposals), altDraft ->
        val proposal = full?.proposal
        val space = proposal?.let { p -> spaces.find { it.id == p.spaceId } }
        val sortedPeriods = full?.periods?.sortedBy { it.dateIso }.orEmpty()
        val sortedEvents = full?.historyEvents?.sortedByDescending { it.timestamp }.orEmpty()

        var altDayConfig: EffectiveDayConfig? = null
        var altSlots: List<GeneratedSlotItem> = emptyList()
        var altBlockedReason: String? = null
        if (altDraft != null && space != null && proposal != null) {
            val todayIso = ScheduleSlotCalculator.todayUtcIso()
            val otherPeriodUsedSlotsOnDate = sortedPeriods
                .filter { it.blockKey != altDraft.blockKey && it.dateIso == altDraft.dateIso }
                .flatMap { BidValidationEngine.parseSlotStartTimes(it.slotStartTimesJson) }
                .toSet()
            altDayConfig = ScheduleSlotCalculator.resolveEffectiveConfig(
                space = space,
                dateIso = altDraft.dateIso,
                override = dateOverrides[altDraft.dateIso]
            )
            when {
                altDraft.dateIso <= todayIso -> {
                    altSlots = emptyList()
                    altBlockedReason = "Same-day and past slots are unavailable. Please choose a future date."
                }
                !altDayConfig.isOpen -> {
                    altSlots = emptyList()
                    altBlockedReason = "This venue is closed on the selected date. Pick another date."
                }
                else -> {
                    val otherProposals = spaceProposals.filter { it.proposal.id != proposal.id }
                    val index = BidValidationEngine.buildOwnerSlotProposalIndex(otherProposals)
                    val allGenerated = ScheduleSlotCalculator.generateSlotsForDay(
                        config = altDayConfig,
                        slotOverrides = slotOverrides[altDraft.dateIso].orEmpty(),
                        slotProposalsByStartTime = index[altDraft.dateIso].orEmpty()
                    )
                    // Hide time slots that already have accepted/held/confirmed bids, are turned off, or belong to another block in this bid
                    altSlots = allGenerated.filter {
                        it.isEnabled && it.canToggleOff && !it.hasAcceptedBid && it.startTime !in otherPeriodUsedSlotsOnDate
                    }
                    if (altSlots.isEmpty()) {
                        altBlockedReason = "No available slots remain on this date (accepted bids, closed slots, and slots used by other blocks in this bid are hidden). Pick another date."
                    }
                }
            }
        }

        ProposalReviewUiState(
            isOwnerView = ownerView,
            proposal = proposal,
            space = space,
            periods = sortedPeriods,
            historyEvents = sortedEvents,
            stagedByBlockKey = staged,
            actionError = err,
            isBusy = busy,
            alterationDraft = altDraft,
            alterationDayConfig = altDayConfig,
            alterationAvailableSlots = altSlots,
            alterationDateBlockedReason = altBlockedReason
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProposalReviewUiState()
    )

    val blockHistoryUiState: StateFlow<BlockHistoryUiState> = combine(
        activeProposalFullFlow,
        _historyFilterBlockKey,
        _historyTitle
    ) { full, filterKey, title ->
        val allEvents = full?.historyEvents?.sortedByDescending { it.timestamp }.orEmpty()
        val filtered = if (filterKey == null) {
            allEvents
        } else {
            allEvents.filter { it.blockKey == filterKey }
        }
        BlockHistoryUiState(
            proposal = full?.proposal,
            filterBlockKey = filterKey,
            title = title,
            events = filtered
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BlockHistoryUiState()
    )

    fun selectOwnerFilter(filter: OwnerBidFilter) {
        _ownerFilter.value = filter
    }

    fun refreshLifecycleTimers() {
        viewModelScope.launch {
            bidRepository.resolveDueAutoRejections()
            bidRepository.releaseExpiredGates()
        }
    }

    fun openProposal(proposalId: Long, isOwnerView: Boolean) {
        _activeProposalId.value = proposalId
        _isOwnerView.value = isOwnerView
        _stagedByBlockKey.value = emptyMap()
        _actionError.value = null
        _alterationDraft.value = null
        refreshLifecycleTimers()
    }

    fun openBlockHistory(blockKey: String?, title: String) {
        _historyFilterBlockKey.value = blockKey
        _historyTitle.value = title
    }

    fun stageIncomingDecision(blockKey: String, decision: IncomingDecision) {
        val current = _stagedByBlockKey.value[blockKey] ?: StagedBlockResponse()
        _stagedByBlockKey.value = _stagedByBlockKey.value + (blockKey to current.copy(incomingDecision = decision))
        _actionError.value = null
    }

    fun stageProposeRemove(blockKey: String) {
        val current = _stagedByBlockKey.value[blockKey] ?: StagedBlockResponse()
        val toggled = if (current.counterChangeType == PeriodPendingChangeType.REMOVE) {
            current.copy(counterChangeType = PeriodPendingChangeType.NONE)
        } else {
            current.copy(
                counterChangeType = PeriodPendingChangeType.REMOVE,
                counterDateIso = null,
                counterStartTime = null,
                counterEndTime = null,
                counterSlotStartTimes = emptyList(),
                counterOfferAmount = null
            )
        }
        _stagedByBlockKey.value = _stagedByBlockKey.value + (blockKey to toggled)
        _actionError.value = null
    }

    fun clearStagedCounter(blockKey: String) {
        val current = _stagedByBlockKey.value[blockKey] ?: return
        _stagedByBlockKey.value = _stagedByBlockKey.value + (
            blockKey to current.copy(
                counterChangeType = PeriodPendingChangeType.NONE,
                counterDateIso = null,
                counterStartTime = null,
                counterEndTime = null,
                counterSlotStartTimes = emptyList(),
                counterOfferAmount = null
            )
        )
        _actionError.value = null
    }

    // Alteration Sheet Interactions
    fun openAlterationSheet(period: BidPeriodEntity) {
        val existingStaged = _stagedByBlockKey.value[period.blockKey]
        val initialDate = existingStaged?.counterDateIso ?: period.dateIso
        val initialSlots = existingStaged?.counterSlotStartTimes?.ifEmpty {
            BidValidationEngine.parseSlotStartTimes(period.slotStartTimesJson)
        } ?: BidValidationEngine.parseSlotStartTimes(period.slotStartTimesJson)
        val initialOffer = existingStaged?.counterOfferAmount ?: period.offerAmount

        _alterationDraft.value = AlterationSheetDraft(
            blockKey = period.blockKey,
            dateIso = initialDate,
            selectedSlotStartTimes = initialSlots,
            offerText = String.format(java.util.Locale.US, "%.2f", initialOffer)
        )
    }

    fun dismissAlterationSheet() {
        _alterationDraft.value = null
    }

    fun updateAlterationDate(dateIso: String) {
        val draft = _alterationDraft.value ?: return
        _alterationDraft.value = draft.copy(
            dateIso = dateIso,
            selectedSlotStartTimes = emptyList(),
            error = null
        )
    }

    fun onAlterationSlotTapped(startTime: String) {
        val state = reviewUiState.value
        val draft = state.alterationDraft ?: return
        val slots = state.alterationAvailableSlots
        val tapped = slots.find { it.startTime == startTime } ?: return
        if (!tapped.isEnabled || !tapped.canToggleOff || tapped.hasAcceptedBid) return

        val nextSet = draft.selectedSlotStartTimes.toMutableSet()
        if (!nextSet.add(tapped.startTime)) {
            nextSet.remove(tapped.startTime)
        }
        val nextSel = slots
            .filter { it.startTime in nextSet }
            .map { it.startTime }

        _alterationDraft.value = draft.copy(selectedSlotStartTimes = nextSel, error = null)
    }

    fun updateAlterationOffer(value: String) {
        val draft = _alterationDraft.value ?: return
        _alterationDraft.value = draft.copy(offerText = value, error = null)
    }

    fun confirmAlterationDraft() {
        val state = reviewUiState.value
        val draft = state.alterationDraft ?: return
        val slots = state.alterationAvailableSlots.filter {
            it.startTime in draft.selectedSlotStartTimes && it.isEnabled && it.canToggleOff && !it.hasAcceptedBid
        }
        if (slots.isEmpty()) {
            _alterationDraft.value = draft.copy(error = "Select at least one available time slot.")
            return
        }
        val contiguous = (0 until slots.size - 1).all { i -> slots[i].endTime == slots[i + 1].startTime }
        if (!contiguous) {
            _alterationDraft.value = draft.copy(
                error = "A single altered booking block must use adjacent slots without gaps."
            )
            return
        }
        val offer = draft.offerText.trim().toDoubleOrNull()
        if (offer == null || offer <= 0.0) {
            _alterationDraft.value = draft.copy(error = "Enter a valid positive offer amount.")
            return
        }

        val current = _stagedByBlockKey.value[draft.blockKey] ?: StagedBlockResponse()
        _stagedByBlockKey.value = _stagedByBlockKey.value + (
            draft.blockKey to current.copy(
                counterChangeType = PeriodPendingChangeType.ALTER,
                counterDateIso = draft.dateIso,
                counterStartTime = slots.first().startTime,
                counterEndTime = slots.last().endTime,
                counterSlotStartTimes = slots.map { it.startTime },
                counterOfferAmount = offer
            )
        )
        _alterationDraft.value = null
        _actionError.value = null
    }

    fun submitNegotiationResponse(onCommitted: (String) -> Unit) {
        val state = reviewUiState.value
        val proposal = state.proposal ?: return
        val space = state.space ?: return

        val addOnCtx = globalAddOnContextState.value
        val result = NegotiationEngine.applyNegotiationRound(
            proposal = proposal,
            periods = state.periods,
            space = space,
            actor = state.currentActor,
            stagedByBlockKey = state.stagedByBlockKey,
            dateOverridesByDate = dateOverridesState.value,
            slotOverridesByDate = slotOverridesState.value,
            otherProposalsForSpace = spaceProposalsState.value,
            allSpacesById = addOnCtx.allSpacesById,
            allCatalogueById = addOnCtx.allCatalogueById,
            allDateOverridesBySpace = addOnCtx.allDateOverridesBySpace,
            allSlotOverridesBySpace = addOnCtx.allSlotOverridesBySpace,
            allProposals = addOnCtx.allProposals
        )

        when (result) {
            is NegotiationRoundResult.Invalid -> {
                _actionError.value = result.message
            }
            is NegotiationRoundResult.Success -> {
                _isBusy.value = true
                _actionError.value = null
                viewModelScope.launch {
                    bidRepository.commitNegotiationVersion(
                        updatedProposal = result.updatedProposal,
                        updatedPeriods = result.updatedPeriods,
                        historyEvents = result.historyEvents
                    )
                    _stagedByBlockKey.value = emptyMap()
                    _isBusy.value = false
                    val msg = if (result.updatedProposal.status == BidProposalStatus.TERMS_AGREED) {
                        "Version #${result.updatedProposal.currentVersion} agreed! Ready for Final Review."
                    } else {
                        "Sent Version #${result.updatedProposal.currentVersion} to the other party."
                    }
                    onCommitted(msg)
                }
            }
        }
    }

    fun openConfirmationGate(onGateOpened: (String) -> Unit) {
        val state = reviewUiState.value
        val proposal = state.proposal ?: return
        if (proposal.status != BidProposalStatus.TERMS_AGREED) {
            _actionError.value = "All negotiation terms must be agreed before opening the confirmation gate."
            return
        }

        val now = System.currentTimeMillis()
        when (val exclusivity = NegotiationEngine.checkGateExclusivity(proposal, state.periods, spaceProposalsState.value, now)) {
            is GateExclusivityResult.Blocked -> {
                _actionError.value = exclusivity.reason
                return
            }
            GateExclusivityResult.Clear -> Unit
        }

        val timerMinutes = proposal.paymentGateTimerMinutesSnapshot.coerceAtLeast(5)
        val expiresAt = now + timerMinutes * 60_000L
        val nextStatus = BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT
        val gateLabel = "Two-Way Agreement invitation sent ($timerMinutes-min timer)"

        _isBusy.value = true
        _actionError.value = null
        viewModelScope.launch {
            bidRepository.updateProposalAndLogEvent(
                updatedProposal = proposal.copy(
                    status = nextStatus,
                    isPlatformPaymentsSnapshot = false,
                    awaitingParty = NegotiationActor.CUSTOMER,
                    gateExpiresAtMillis = expiresAt,
                    updatedAt = now
                ),
                event = NegotiationHistoryEventEntity(
                    proposalId = proposal.id,
                    versionNumber = proposal.currentVersion,
                    blockKey = "PROPOSAL",
                    blockLabel = "Confirmation Gate",
                    actor = NegotiationActor.OWNER,
                    fieldName = "Confirmation Path",
                    oldValue = "Terms Agreed",
                    proposedValue = gateLabel,
                    outcome = "GATE_OPENED",
                    timestamp = now
                )
            )
            _isBusy.value = false
            onGateOpened(gateLabel)
        }
    }

    fun completeCustomerGateConfirmation(onConfirmed: (String) -> Unit) {
        val state = reviewUiState.value
        val proposal = state.proposal ?: return
        val now = System.currentTimeMillis()

        if (proposal.gateExpiresAtMillis != null && now >= proposal.gateExpiresAtMillis) {
            refreshLifecycleTimers()
            _actionError.value = "This confirmation gate has expired. The provider must reopen it."
            return
        }

        if (proposal.status != BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT &&
            proposal.status != BidProposalStatus.ACCEPTED_AWAITING_PAYMENT
        ) {
            _actionError.value = "No active agreement invitation is open for this proposal."
            return
        }

        val nextStatus = BidProposalStatus.RESERVED
        val confirmMessage = "Agreement completed — booking confirmed (Reserved)."

        _isBusy.value = true
        _actionError.value = null
        viewModelScope.launch {
            val confirmedProposal = proposal.copy(
                status = nextStatus,
                isPlatformPaymentsSnapshot = false,
                gateExpiresAtMillis = null,
                confirmedAtMillis = now,
                updatedAt = now
            )
            bidRepository.updateProposalAndLogEvent(
                updatedProposal = confirmedProposal,
                event = NegotiationHistoryEventEntity(
                    proposalId = proposal.id,
                    versionNumber = proposal.currentVersion,
                    blockKey = "PROPOSAL",
                    blockLabel = "Booking Confirmed",
                    actor = NegotiationActor.CUSTOMER,
                    fieldName = "Final Confirmation",
                    oldValue = "Awaiting Agreement",
                    proposedValue = "Reserved",
                    outcome = "CONFIRMED",
                    timestamp = now
                )
            )
            // Materialize immutable Confirmed Reservation Snapshot
            val (bookingEntity, initialBookingEvent) = BookingPolicyEngine.buildConfirmedBookingFromProposal(
                proposal = confirmedProposal,
                periods = state.periods,
                space = state.space,
                confirmedAtMillis = now
            )
            bookingRepository.createBookingWithInitialEvent(
                booking = bookingEntity,
                initialEvent = initialBookingEvent
            )
            _isBusy.value = false
            onConfirmed(confirmMessage)
        }
    }

    fun rejectProposalAsOwner(onDone: () -> Unit) {
        val proposal = reviewUiState.value.proposal ?: return
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            bidRepository.updateProposalAndLogEvent(
                updatedProposal = proposal.copy(
                    status = BidProposalStatus.REJECTED,
                    gateExpiresAtMillis = null,
                    updatedAt = now
                ),
                event = NegotiationHistoryEventEntity(
                    proposalId = proposal.id,
                    versionNumber = proposal.currentVersion,
                    blockKey = "PROPOSAL",
                    blockLabel = "Complete Proposal",
                    actor = NegotiationActor.OWNER,
                    fieldName = "Proposal Outcome",
                    oldValue = proposal.status,
                    proposedValue = "Rejected by Owner",
                    outcome = "PROPOSAL_REJECTED",
                    timestamp = now
                )
            )
            onDone()
        }
    }

    fun cancelProposalAsCustomer(onDone: () -> Unit) {
        val proposal = reviewUiState.value.proposal ?: return
        val now = System.currentTimeMillis()
        viewModelScope.launch {
            bidRepository.updateProposalAndLogEvent(
                updatedProposal = proposal.copy(
                    status = BidProposalStatus.CANCELLED,
                    gateExpiresAtMillis = null,
                    updatedAt = now
                ),
                event = NegotiationHistoryEventEntity(
                    proposalId = proposal.id,
                    versionNumber = proposal.currentVersion,
                    blockKey = "PROPOSAL",
                    blockLabel = "Complete Proposal",
                    actor = NegotiationActor.CUSTOMER,
                    fieldName = "Proposal Outcome",
                    oldValue = proposal.status,
                    proposedValue = "Cancelled by Customer",
                    outcome = "PROPOSAL_CANCELLED",
                    timestamp = now
                )
            )
            onDone()
        }
    }

    fun toggleContactSharing(enabled: Boolean, onDone: (String) -> Unit = {}) {
        val state = reviewUiState.value
        val proposal = state.proposal ?: return
        viewModelScope.launch {
            if (state.isOwnerView) {
                bidRepository.updateOwnerContactSharing(proposal.id, enabled)
                bookingRepository.updateOwnerContactSharingByProposal(proposal.id, enabled)
            } else {
                bidRepository.updateCustomerContactSharing(proposal.id, enabled)
                bookingRepository.updateCustomerContactSharingByProposal(proposal.id, enabled)
            }
            val msg = if (enabled) {
                "Contact information sharing enabled."
            } else {
                "Contact information sharing disabled."
            }
            onDone(msg)
        }
    }

    fun updateMyContactDetails(
        name: String,
        email: String,
        phone: String,
        onDone: (String) -> Unit = {}
    ) {
        val state = reviewUiState.value
        val proposal = state.proposal ?: return
        viewModelScope.launch {
            if (state.isOwnerView) {
                bidRepository.updateOwnerContactDetails(proposal.id, name, email, phone)
                bookingRepository.updateOwnerContactDetailsByProposal(proposal.id, name, email, phone)
            } else {
                bidRepository.updateCustomerContactDetails(proposal.id, name, email, phone)
                bookingRepository.updateCustomerContactDetailsByProposal(proposal.id, name, email, phone)
            }
            onDone("Personal contact information updated.")
        }
    }
}
