package com.example.ui.negotiation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.bidding.AddOnAvailabilityEngine
import com.example.data.bidding.BidValidationEngine
import com.example.data.bidding.GateExclusivityResult
import com.example.data.bidding.IncomingDecision
import com.example.data.bidding.NegotiationEngine
import com.example.data.bidding.NegotiationRoundResult
import com.example.data.bidding.StagedBlockResponse
import com.example.data.booking.BookingPolicyEngine
import com.example.data.model.AddOnJsonCodec
import com.example.data.model.BidPeriodEntity
import com.example.data.model.BidProposalEntity
import com.example.data.model.BidProposalStatus
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.CatalogueCategory
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.DateOverrideEntity
import com.example.data.model.EventSpaceEntity
import com.example.data.model.NegotiationActor
import com.example.data.model.NegotiationChangeJsonCodec
import com.example.data.model.NegotiationChangeKeys
import com.example.data.model.NegotiationHistoryEventEntity
import com.example.data.model.PendingAddOnAlteration
import com.example.data.model.PeriodAddOnChangeType
import com.example.data.model.PeriodAddOnType
import com.example.data.model.PeriodPendingChangeType
import com.example.data.model.SlotOverrideEntity
import com.example.data.model.TeamActivityCategory
import com.example.data.repository.BidRepository
import com.example.data.repository.BookingRepository
import com.example.data.repository.CatalogueRepository
import com.example.data.repository.EventSpaceRepository
import com.example.data.repository.ScheduleRepository
import com.example.data.roles.RolePermissionEngine
import com.example.data.schedule.EffectiveDayConfig
import com.example.data.schedule.GeneratedSlotItem
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.customer.DraftAddOnSlotOption
import com.example.ui.customer.DraftAddOnUiItem
import java.util.Locale
import kotlin.math.abs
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

data class AlterAddOnDraft(
    val addOnKey: String,
    val addOnType: String,
    val targetId: Long,
    val nameSnapshot: String,
    val categoryLabel: String,
    val originalOfferAmount: Double,
    val originalSlotStartTimes: List<String>,
    val originalTimeRangesLabel: String,
    val selectedSlotStartTimes: List<String>,
    val offerText: String,
    val markedForRemoval: Boolean = false,
    val isNewAddition: Boolean = false,
    val startingPriceSubtotal: Double = originalOfferAmount,
    val openedSlotStartTimes: List<String> = selectedSlotStartTimes,
    val openedOfferText: String = offerText,
    val openedMarkedForRemoval: Boolean = markedForRemoval
)

data class AlterationSheetDraft(
    val blockKey: String = "",
    val originalDateIso: String = "",
    val originalStartTime: String = "",
    val originalEndTime: String = "",
    val originalSlotStartTimes: List<String> = emptyList(),
    val originalOfferAmount: Double = 0.0,
    val dateIso: String = "",
    val selectedSlotStartTimes: List<String> = emptyList(),
    val offerText: String = "",
    val addOnDrafts: List<AlterAddOnDraft> = emptyList(),
    val focusedItemKey: String? = null,
    val openedDateIso: String = dateIso,
    val openedSlotStartTimes: List<String> = selectedSlotStartTimes,
    val openedOfferText: String = offerText,
    val openedNewAddOnKeys: Set<String> = emptySet(),
    val error: String? = null
) {
    private fun isOfferNumericChanged(currentText: String, referenceAmount: Double): Boolean {
        val parsed = currentText.trim().toDoubleOrNull() ?: return false
        return abs(parsed - referenceAmount) > 0.005
    }

    private fun isOfferSessionChanged(currentText: String, openedText: String): Boolean {
        val cur = currentText.trim().toDoubleOrNull()
        val op = openedText.trim().toDoubleOrNull()
        return if (cur != null && op != null) {
            abs(cur - op) > 0.005
        } else {
            currentText.trim() != openedText.trim()
        }
    }

    /**
     * True strictly when at least one visible field has actually been changed.
     * - Focused single-section edit (focusedItemKey != null): checks strictly the focused section
     *   against its original active value so Save Edit stays greyed out until that item is edited.
     * - Overall edit (focusedItemKey == null): checks whether any field changed since opening the editor.
     */
    val hasAnyChange: Boolean
        get() {
            val focus = focusedItemKey
            if (focus == null) {
                val scheduleSessionChanged = dateIso != openedDateIso ||
                    selectedSlotStartTimes != openedSlotStartTimes
                val priceSessionChanged = isOfferSessionChanged(offerText, openedOfferText)
                val currentNewKeys = addOnDrafts.filter { it.isNewAddition }.map { it.addOnKey }.toSet()
                val newAddOnSetChanged = currentNewKeys != openedNewAddOnKeys
                val addOnSessionChanged = addOnDrafts.any { addOn ->
                    addOn.markedForRemoval != addOn.openedMarkedForRemoval ||
                        addOn.selectedSlotStartTimes != addOn.openedSlotStartTimes ||
                        isOfferSessionChanged(addOn.offerText, addOn.openedOfferText)
                }
                return scheduleSessionChanged || priceSessionChanged || newAddOnSetChanged || addOnSessionChanged
            }

            return when {
                focus == NegotiationChangeKeys.SCHEDULE ->
                    dateIso != originalDateIso || selectedSlotStartTimes != originalSlotStartTimes
                focus == NegotiationChangeKeys.MAIN_PRICE ->
                    isOfferNumericChanged(offerText, originalOfferAmount)
                focus == NegotiationChangeKeys.PERIOD_REMOVE ->
                    (dateIso != originalDateIso || selectedSlotStartTimes != originalSlotStartTimes) ||
                        isOfferNumericChanged(offerText, originalOfferAmount)
                focus.startsWith("ADDON_TIME_") -> {
                    val addOnId = focus.removePrefix("ADDON_TIME_")
                    val target = addOnDrafts.firstOrNull { it.addOnKey == addOnId }
                    target != null && target.selectedSlotStartTimes != target.originalSlotStartTimes
                }
                focus.startsWith("ADDON_PRICE_") -> {
                    val addOnId = focus.removePrefix("ADDON_PRICE_")
                    val target = addOnDrafts.firstOrNull { it.addOnKey == addOnId }
                    target != null && isOfferNumericChanged(target.offerText, target.originalOfferAmount)
                }
                focus.startsWith("ADDON_REMOVE_") || focus.startsWith("ADDON_ADD_") -> {
                    val addOnId = focus.removePrefix("ADDON_REMOVE_").removePrefix("ADDON_ADD_")
                    val target = addOnDrafts.firstOrNull { it.addOnKey == addOnId }
                    target != null && (
                        target.selectedSlotStartTimes != target.originalSlotStartTimes ||
                            isOfferNumericChanged(target.offerText, target.originalOfferAmount)
                        )
                }
                else -> false
            }
        }
}

data class ProposalReviewUiState(
    val isOwnerView: Boolean = true,
    val proposal: BidProposalEntity? = null,
    val space: EventSpaceEntity? = null,
    val periods: List<BidPeriodEntity> = emptyList(),
    val historyEvents: List<NegotiationHistoryEventEntity> = emptyList(),
    val stagedByBlockKey: Map<String, StagedBlockResponse> = emptyMap(),
    val actionError: String? = null,
    val isBusy: Boolean = false,
    // Alteration full-page helper state
    val alterationDraft: AlterationSheetDraft? = null,
    val alterationDayConfig: EffectiveDayConfig? = null,
    val alterationAvailableSlots: List<GeneratedSlotItem> = emptyList(),
    val alterationDateBlockedReason: String? = null,
    val alterationAvailableAddOns: List<DraftAddOnUiItem> = emptyList()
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
            it.hasAnyCounterChange() || it.hasAnyRejection()
        }

    val isInitialPendingReview: Boolean
        get() {
            val p = proposal ?: return false
            if (!isMyTurnToNegotiate || p.status == BidProposalStatus.TERMS_AGREED) return false
            val active = periods.filter { !it.isDirectlyRemoved }
            if (active.isEmpty()) return false
            return active.none { NegotiationEngine.hasIncomingPendingChange(it, currentActor) }
        }

    val allInitialPeriodsRejected: Boolean
        get() {
            if (!isInitialPendingReview) return false
            val active = periods.filter { !it.isDirectlyRemoved }
            if (active.isEmpty()) return false
            return active.all { period ->
                val staged = stagedByBlockKey[period.blockKey]
                staged?.initialDecision == IncomingDecision.REJECT && !staged.hasAnyCounterChange()
            }
        }

    /**
     * Button morphs from "Accept Terms" to "Send Proposal" whenever any edit, removal,
     * or partial rejection has been staged (unless every Version #1 period is rejected,
     * which routes to "Reject Entire Bid").
     */
    val isSendProposalMode: Boolean
        get() = hasAnyStagedCounter && !allInitialPeriodsRejected

    /**
     * - When every Version #1 period is marked Reject: enabled so the CTA opens Reject Entire Bid.
     * - In "Accept Terms" mode: enabled ONLY when all incoming alterations (or all initial
     *   Version #1 period proposals) have been explicitly accepted.
     * - In "Send Proposal" mode: enabled once every incoming decision-requiring item has
     *   a decision (Accept, Reject, or Edit/Counter) so no undecided incoming items remain.
     */
    val canSubmitPrimaryAction: Boolean
        get() {
            val p = proposal ?: return false
            if (!isMyTurnToNegotiate || p.status == BidProposalStatus.TERMS_AGREED) return false
            val active = periods.filter { !it.isDirectlyRemoved }
            if (active.isEmpty()) return false

            if (allInitialPeriodsRejected) {
                return true
            }

            if (isSendProposalMode) {
                return active.all { period ->
                    val staged = stagedByBlockKey[period.blockKey] ?: StagedBlockResponse()
                    val decisionItems = NegotiationEngine.extractIncomingChangeItems(
                        period = period,
                        spaceName = p.spaceNameSnapshot,
                        currency = p.currency,
                        currentActor = currentActor
                    ).filter { it.requiresDecision }

                    decisionItems.all { item ->
                        val legacyKey = item.addOnKey?.let { "ADDON_$it" }
                        val decision = staged.decisionForItem(item.itemKey, legacyKey)
                        decision != IncomingDecision.UNDECIDED ||
                            NegotiationEngine.isItemCountered(item, staged)
                    }
                }
            }

            if (isInitialPendingReview) {
                return active.all { period ->
                    val staged = stagedByBlockKey[period.blockKey]
                    staged?.initialDecision == IncomingDecision.ACCEPT && !staged.hasAnyCounterChange()
                }
            }

            // Active incoming changes: ALL decision-requiring items across all active periods must be ACCEPTED
            var totalDecisionItems = 0
            val allAccepted = active.all { period ->
                val staged = stagedByBlockKey[period.blockKey] ?: StagedBlockResponse()
                val decisionItems = NegotiationEngine.extractIncomingChangeItems(
                    period = period,
                    spaceName = p.spaceNameSnapshot,
                    currency = p.currency,
                    currentActor = currentActor
                ).filter { it.requiresDecision }
                totalDecisionItems += decisionItems.size
                decisionItems.all { item ->
                    val legacyKey = item.addOnKey?.let { "ADDON_$it" }
                    staged.decisionForItem(item.itemKey, legacyKey) == IncomingDecision.ACCEPT &&
                        !NegotiationEngine.isItemCountered(item, staged)
                }
            }
            return totalDecisionItems > 0 && allAccepted
        }
}

data class BlockHistoryUiState(
    val proposal: BidProposalEntity? = null,
    val isOwnerView: Boolean = true,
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

    var operationalAuditLogger: ((
        category: String,
        permissionKey: String,
        actionTitle: String,
        actionDetails: String,
        targetName: String
    ) -> Unit)? = null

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
        combine(_alterationDraft, globalAddOnContextState) { alt, ctx ->
            alt to ctx
        }
    ) { (full, spaces, ownerView), (staged, err, busy), (dateOverrides, slotOverrides, spaceProposals), (altDraft, addOnCtx) ->
        val proposal = full?.proposal
        val space = proposal?.let { p -> spaces.find { it.id == p.spaceId } }
        val sortedPeriods = full?.periods?.sortedBy { it.dateIso }.orEmpty()
        val sortedEvents = full?.historyEvents?.sortedByDescending { it.timestamp }.orEmpty()

        var altDayConfig: EffectiveDayConfig? = null
        var altSlots: List<GeneratedSlotItem> = emptyList()
        var altBlockedReason: String? = null
        var altAvailableAddOns: List<DraftAddOnUiItem> = emptyList()
        if (altDraft != null && space != null && proposal != null) {
            val todayIso = ScheduleSlotCalculator.todayUtcIso()
            val otherPeriodUsedSlotsOnDate = sortedPeriods
                .filter { !it.isDirectlyRemoved && it.blockKey != altDraft.blockKey && it.dateIso == altDraft.dateIso }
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

            val chosenMainSlots = altSlots.filter { it.startTime in altDraft.selectedSlotStartTimes }
            if (chosenMainSlots.isNotEmpty()) {
                altAvailableAddOns = buildAvailableAddOnsForAlteration(
                    primarySpace = space,
                    dateIso = altDraft.dateIso,
                    selectedMainSlots = chosenMainSlots,
                    currentAddOnDrafts = altDraft.addOnDrafts,
                    addOnCtx = addOnCtx
                )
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
            alterationDateBlockedReason = altBlockedReason,
            alterationAvailableAddOns = altAvailableAddOns
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ProposalReviewUiState()
    )

    val blockHistoryUiState: StateFlow<BlockHistoryUiState> = combine(
        activeProposalFullFlow,
        _isOwnerView,
        _historyFilterBlockKey,
        _historyTitle
    ) { full, ownerView, filterKey, title ->
        val allEvents = full?.historyEvents?.sortedByDescending { it.timestamp }.orEmpty()
        val filtered = if (filterKey == null) {
            allEvents
        } else {
            allEvents.filter { it.blockKey == filterKey }
        }
        BlockHistoryUiState(
            proposal = full?.proposal,
            isOwnerView = ownerView,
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
        val next = if (current.incomingDecision == decision) IncomingDecision.UNDECIDED else decision
        _stagedByBlockKey.value = _stagedByBlockKey.value + (blockKey to current.copy(incomingDecision = next))
        _actionError.value = null
    }

    /**
     * On/off toggle for a single granular incoming change card (Schedule, Main Price, Add-On, or Period Remove).
     * Mutually exclusive with a staged counter-alteration on that same item.
     */
    fun toggleIncomingItemDecision(blockKey: String, itemKey: String, decision: IncomingDecision) {
        val current = _stagedByBlockKey.value[blockKey] ?: StagedBlockResponse()
        val existingDecision = current.decisionForItem(itemKey)
        val nextDecision = if (existingDecision == decision) IncomingDecision.UNDECIDED else decision

        val updatedMap = current.incomingItemDecisions.toMutableMap()
        updatedMap[itemKey] = nextDecision

        var updated = current.copy(incomingItemDecisions = updatedMap)
        if (nextDecision != IncomingDecision.UNDECIDED) {
            updated = clearConflictingCounterForItem(updated, itemKey)
        }
        _stagedByBlockKey.value = _stagedByBlockKey.value + (blockKey to updated)
        _actionError.value = null
    }

    /**
     * On/off bulk toggle for Accept All / Reject All across all decision-requiring change cards in a period.
     * Pressing again when all are already in that state resets every item back to UNDECIDED.
     */
    fun toggleBulkIncomingDecision(
        blockKey: String,
        decision: IncomingDecision,
        decisionItemKeys: List<String>
    ) {
        if (decisionItemKeys.isEmpty()) return
        val current = _stagedByBlockKey.value[blockKey] ?: StagedBlockResponse()
        val allAlreadySelected = decisionItemKeys.all { current.decisionForItem(it) == decision }
        val targetDecision = if (allAlreadySelected) IncomingDecision.UNDECIDED else decision

        val updatedMap = current.incomingItemDecisions.toMutableMap()
        decisionItemKeys.forEach { key -> updatedMap[key] = targetDecision }

        var updated = current.copy(
            incomingDecision = targetDecision,
            incomingItemDecisions = updatedMap
        )
        if (targetDecision != IncomingDecision.UNDECIDED) {
            decisionItemKeys.forEach { key ->
                updated = clearConflictingCounterForItem(updated, key)
            }
        }
        _stagedByBlockKey.value = _stagedByBlockKey.value + (blockKey to updated)
        _actionError.value = null
    }

    /**
     * On/off toggle for accepting or rejecting an initial Version #1 booking period
     * (when no incoming alterations exist yet).
     */
    fun toggleInitialPeriodDecision(blockKey: String, decision: IncomingDecision) {
        val current = _stagedByBlockKey.value[blockKey] ?: StagedBlockResponse()
        val nextDecision = if (current.initialDecision == decision) {
            IncomingDecision.UNDECIDED
        } else {
            decision
        }
        val updated = if (nextDecision != IncomingDecision.UNDECIDED) {
            current.copy(
                initialDecision = nextDecision,
                counterChangeType = PeriodPendingChangeType.NONE,
                counterDateIso = null,
                counterStartTime = null,
                counterEndTime = null,
                counterSlotStartTimes = emptyList(),
                counterOfferAmount = null,
                counterAddOnChanges = emptyList()
            )
        } else {
            current.copy(initialDecision = IncomingDecision.UNDECIDED)
        }
        _stagedByBlockKey.value = _stagedByBlockKey.value + (blockKey to updated)
        _actionError.value = null
    }

    private fun clearConflictingCounterForItem(
        staged: StagedBlockResponse,
        itemKey: String
    ): StagedBlockResponse {
        var next = staged
        when {
            itemKey == NegotiationChangeKeys.PERIOD_REMOVE -> {
                next = next.copy(
                    counterChangeType = PeriodPendingChangeType.NONE,
                    counterDateIso = null,
                    counterStartTime = null,
                    counterEndTime = null,
                    counterSlotStartTimes = emptyList(),
                    counterOfferAmount = null,
                    counterAddOnChanges = emptyList()
                )
            }
            itemKey == NegotiationChangeKeys.SCHEDULE -> {
                next = next.copy(
                    counterDateIso = null,
                    counterStartTime = null,
                    counterEndTime = null,
                    counterSlotStartTimes = emptyList()
                )
            }
            itemKey == NegotiationChangeKeys.MAIN_PRICE -> {
                next = next.copy(counterOfferAmount = null)
            }
            itemKey.startsWith("ADDON_TIME_") -> {
                val addOnId = itemKey.removePrefix("ADDON_TIME_")
                val updatedAddOns = next.counterAddOnChanges.mapNotNull { change ->
                    if (change.addOnKey != addOnId) change
                    else if (change.changeType == PeriodAddOnChangeType.REMOVE) null
                    else if (change.proposedOfferAmount != null) {
                        change.copy(proposedSlotStartTimes = emptyList(), proposedTimeRangesLabel = "")
                    } else null
                }
                next = next.copy(counterAddOnChanges = updatedAddOns)
            }
            itemKey.startsWith("ADDON_PRICE_") -> {
                val addOnId = itemKey.removePrefix("ADDON_PRICE_")
                val updatedAddOns = next.counterAddOnChanges.mapNotNull { change ->
                    if (change.addOnKey != addOnId) change
                    else if (change.changeType == PeriodAddOnChangeType.REMOVE) null
                    else if (change.proposedSlotStartTimes.isNotEmpty() || change.proposedTimeRangesLabel.isNotBlank()) {
                        change.copy(proposedOfferAmount = null)
                    } else null
                }
                next = next.copy(counterAddOnChanges = updatedAddOns)
            }
            itemKey.startsWith("ADDON_REMOVE_") -> {
                val addOnId = itemKey.removePrefix("ADDON_REMOVE_")
                next = next.copy(
                    counterAddOnChanges = next.counterAddOnChanges.filterNot { it.addOnKey == addOnId }
                )
            }
            itemKey.startsWith("ADDON_ADD_") -> {
                val addOnId = itemKey.removePrefix("ADDON_ADD_")
                next = next.copy(
                    counterAddOnChanges = next.counterAddOnChanges.filterNot { it.addOnKey == addOnId }
                )
            }
            itemKey.startsWith("ADDON_") -> {
                val addOnId = itemKey.removePrefix("ADDON_")
                next = next.copy(
                    counterAddOnChanges = next.counterAddOnChanges.filterNot { it.addOnKey == addOnId }
                )
            }
        }
        if (next.counterChangeType == PeriodPendingChangeType.ALTER &&
            next.counterDateIso == null &&
            next.counterSlotStartTimes.isEmpty() &&
            next.counterOfferAmount == null &&
            next.counterAddOnChanges.isEmpty()
        ) {
            next = next.copy(counterChangeType = PeriodPendingChangeType.NONE)
        }
        return next
    }

    fun stageProposeRemove(blockKey: String) {
        val current = _stagedByBlockKey.value[blockKey] ?: StagedBlockResponse()
        val toggled = if (current.counterChangeType == PeriodPendingChangeType.REMOVE) {
            current.copy(counterChangeType = PeriodPendingChangeType.NONE)
        } else {
            current.copy(
                initialDecision = IncomingDecision.UNDECIDED,
                counterChangeType = PeriodPendingChangeType.REMOVE,
                counterDateIso = null,
                counterStartTime = null,
                counterEndTime = null,
                counterSlotStartTimes = emptyList(),
                counterOfferAmount = null,
                counterAddOnChanges = emptyList()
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
                counterOfferAmount = null,
                counterAddOnChanges = emptyList()
            )
        )
        _actionError.value = null
    }

    /**
     * Undoes a specific staged counter-edit item and returns that item cleanly
     * to its initial incoming state (UNDECIDED) showing what the other party changed.
     */
    fun undoStagedCounterItem(blockKey: String, itemKey: String) {
        val current = _stagedByBlockKey.value[blockKey] ?: return
        val cleared = clearConflictingCounterForItem(current, itemKey)
        val updatedDecisions = cleared.incomingItemDecisions.toMutableMap().apply {
            put(itemKey, IncomingDecision.UNDECIDED)
        }
        _stagedByBlockKey.value = _stagedByBlockKey.value + (
            blockKey to cleared.copy(incomingItemDecisions = updatedDecisions)
        )
        _actionError.value = null
    }

    // Full-Page Alteration Screen Interactions
    fun openAlterationSheet(period: BidPeriodEntity, focusedItemKey: String? = null) {
        val existingStaged = _stagedByBlockKey.value[period.blockKey]
        val originalSlots = BidValidationEngine.parseSlotStartTimes(period.slotStartTimesJson)
        val initialDate = existingStaged?.counterDateIso ?: period.dateIso
        val initialSlots = existingStaged?.counterSlotStartTimes?.ifEmpty { originalSlots } ?: originalSlots
        val initialOffer = existingStaged?.counterOfferAmount ?: period.offerAmount

        val stagedAddOnByKey = existingStaged?.counterAddOnChanges
            ?.associateBy { it.addOnKey }
            .orEmpty()
        val attachedAddOns = AddOnJsonCodec.parsePeriodAddOns(period.attachedAddOnsJson)
        val attachedKeys = attachedAddOns
            .map { NegotiationChangeKeys.addOnIdentityKey(it.addOnType, it.targetId) }
            .toSet()

        val existingDrafts = attachedAddOns.map { addOn ->
            val key = NegotiationChangeKeys.addOnIdentityKey(addOn.addOnType, addOn.targetId)
            val stagedChange = stagedAddOnByKey[key]
            val baseSlots = addOn.selectedSlotStartTimes.ifEmpty { originalSlots }
            val chosenSlots = if (stagedChange != null && stagedChange.proposedSlotStartTimes.isNotEmpty()) {
                stagedChange.proposedSlotStartTimes
            } else {
                baseSlots.filter { it in initialSlots }
            }
            val chosenOffer = stagedChange?.proposedOfferAmount ?: addOn.offerAmount
            val chosenOfferText = String.format(Locale.US, "%.2f", chosenOffer)
            val isMarkedRemove = stagedChange?.changeType == PeriodAddOnChangeType.REMOVE
            AlterAddOnDraft(
                addOnKey = key,
                addOnType = addOn.addOnType,
                targetId = addOn.targetId,
                nameSnapshot = addOn.nameSnapshot,
                categoryLabel = addOn.categoryLabel,
                originalOfferAmount = addOn.offerAmount,
                originalSlotStartTimes = baseSlots,
                originalTimeRangesLabel = addOn.selectedTimeRangesLabel.ifBlank { "${period.startTime}–${period.endTime}" },
                selectedSlotStartTimes = chosenSlots,
                offerText = chosenOfferText,
                markedForRemoval = isMarkedRemove,
                isNewAddition = false,
                startingPriceSubtotal = addOn.startingPriceSubtotal,
                openedSlotStartTimes = chosenSlots,
                openedOfferText = chosenOfferText,
                openedMarkedForRemoval = isMarkedRemove
            )
        }

        // Also include staged new additions AND any focused incoming ADD proposal being countered
        val stagedAdditions = existingStaged?.counterAddOnChanges
            ?.filter { it.changeType == PeriodAddOnChangeType.ADD && it.addOnKey !in attachedKeys }
            .orEmpty()
            .map { change ->
                val chosenSlots = change.proposedSlotStartTimes.ifEmpty { initialSlots }
                val chosenOffer = change.proposedOfferAmount ?: 0.0
                val chosenOfferText = String.format(Locale.US, "%.2f", chosenOffer)
                AlterAddOnDraft(
                    addOnKey = change.addOnKey,
                    addOnType = change.addOnType,
                    targetId = change.targetId,
                    nameSnapshot = change.nameSnapshot,
                    categoryLabel = change.categoryLabel.ifBlank {
                        when (change.addOnType) {
                            PeriodAddOnType.LINKED_SPACE -> "Additional Space"
                            PeriodAddOnType.FACILITY -> "Facility"
                            else -> "Service"
                        }
                    },
                    originalOfferAmount = chosenOffer,
                    originalSlotStartTimes = chosenSlots,
                    originalTimeRangesLabel = change.proposedTimeRangesLabel.ifBlank { "${period.startTime}–${period.endTime}" },
                    selectedSlotStartTimes = chosenSlots,
                    offerText = chosenOfferText,
                    markedForRemoval = false,
                    isNewAddition = true,
                    startingPriceSubtotal = change.proposedStartingPriceSubtotal.takeIf { it > 0.0 } ?: chosenOffer,
                    openedSlotStartTimes = chosenSlots,
                    openedOfferText = chosenOfferText,
                    openedMarkedForRemoval = false
                )
            }

        val stagedAdditionKeys = stagedAdditions.map { it.addOnKey }.toSet()
        val incomingFocusedAdd = if (focusedItemKey != null && focusedItemKey.startsWith("ADDON_ADD_")) {
            val targetAddOnId = focusedItemKey.removePrefix("ADDON_ADD_")
            if (targetAddOnId !in attachedKeys && targetAddOnId !in stagedAdditionKeys) {
                NegotiationChangeJsonCodec.parsePendingAddOnChanges(period.pendingAddOnChangesJson)
                    .firstOrNull { it.changeType == PeriodAddOnChangeType.ADD && it.addOnKey == targetAddOnId }
                    ?.let { change ->
                        val baseSlots = change.proposedSlotStartTimes.ifEmpty { initialSlots }
                        val baseOffer = change.proposedOfferAmount ?: 0.0
                        val baseOfferText = String.format(Locale.US, "%.2f", baseOffer)
                        AlterAddOnDraft(
                            addOnKey = change.addOnKey,
                            addOnType = change.addOnType,
                            targetId = change.targetId,
                            nameSnapshot = change.nameSnapshot,
                            categoryLabel = change.categoryLabel.ifBlank {
                                when (change.addOnType) {
                                    PeriodAddOnType.LINKED_SPACE -> "Additional Space"
                                    PeriodAddOnType.FACILITY -> "Facility"
                                    else -> "Service"
                                }
                            },
                            originalOfferAmount = baseOffer,
                            originalSlotStartTimes = baseSlots,
                            originalTimeRangesLabel = change.proposedTimeRangesLabel.ifBlank { "${period.startTime}–${period.endTime}" },
                            selectedSlotStartTimes = baseSlots,
                            offerText = baseOfferText,
                            markedForRemoval = false,
                            isNewAddition = true,
                            startingPriceSubtotal = change.proposedStartingPriceSubtotal.takeIf { it > 0.0 } ?: baseOffer,
                            openedSlotStartTimes = baseSlots,
                            openedOfferText = baseOfferText,
                            openedMarkedForRemoval = false
                        )
                    }
            } else null
        } else null

        val allDrafts = existingDrafts + stagedAdditions + listOfNotNull(incomingFocusedAdd)
        val initialOfferText = String.format(Locale.US, "%.2f", initialOffer)
        _alterationDraft.value = AlterationSheetDraft(
            blockKey = period.blockKey,
            originalDateIso = period.dateIso,
            originalStartTime = period.startTime,
            originalEndTime = period.endTime,
            originalSlotStartTimes = originalSlots,
            originalOfferAmount = period.offerAmount,
            dateIso = initialDate,
            selectedSlotStartTimes = initialSlots,
            offerText = initialOfferText,
            addOnDrafts = allDrafts,
            focusedItemKey = focusedItemKey,
            openedDateIso = initialDate,
            openedSlotStartTimes = initialSlots,
            openedOfferText = initialOfferText,
            openedNewAddOnKeys = stagedAdditionKeys,
            error = null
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
            addOnDrafts = draft.addOnDrafts.map { it.copy(selectedSlotStartTimes = emptyList()) },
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

        val updatedAddOns = draft.addOnDrafts.map { addOn ->
            addOn.copy(selectedSlotStartTimes = addOn.selectedSlotStartTimes.filter { it in nextSet })
        }

        _alterationDraft.value = draft.copy(
            selectedSlotStartTimes = nextSel,
            addOnDrafts = updatedAddOns,
            error = null
        )
    }

    fun updateAlterationOffer(value: String) {
        val draft = _alterationDraft.value ?: return
        _alterationDraft.value = draft.copy(offerText = value, error = null)
    }

    fun toggleAlterationAddOnSlot(addOnKey: String, startTime: String) {
        val draft = _alterationDraft.value ?: return
        if (startTime !in draft.selectedSlotStartTimes) return
        val updatedAddOns = draft.addOnDrafts.map { item ->
            if (item.addOnKey != addOnKey) item
            else {
                val nextSet = item.selectedSlotStartTimes.toMutableSet()
                if (!nextSet.add(startTime)) nextSet.remove(startTime)
                val ordered = draft.selectedSlotStartTimes.filter { it in nextSet }
                item.copy(selectedSlotStartTimes = ordered)
            }
        }
        _alterationDraft.value = draft.copy(addOnDrafts = updatedAddOns, error = null)
    }

    fun updateAlterationAddOnOffer(addOnKey: String, value: String) {
        val draft = _alterationDraft.value ?: return
        val updatedAddOns = draft.addOnDrafts.map { item ->
            if (item.addOnKey == addOnKey) item.copy(offerText = value) else item
        }
        _alterationDraft.value = draft.copy(addOnDrafts = updatedAddOns, error = null)
    }

    fun toggleAlterationAddOnRemove(addOnKey: String) {
        val draft = _alterationDraft.value ?: return
        val target = draft.addOnDrafts.firstOrNull { it.addOnKey == addOnKey } ?: return
        val updatedAddOns = if (target.isNewAddition) {
            draft.addOnDrafts.filterNot { it.addOnKey == addOnKey }
        } else {
            draft.addOnDrafts.map { item ->
                if (item.addOnKey == addOnKey) item.copy(markedForRemoval = !item.markedForRemoval) else item
            }
        }
        _alterationDraft.value = draft.copy(addOnDrafts = updatedAddOns, error = null)
    }

    fun calculateAlterationAddOnStartingPrice(key: String, selectedSlotStarts: List<String>): Double {
        val state = reviewUiState.value
        val draft = state.alterationDraft ?: return 0.0
        val item = state.alterationAvailableAddOns.firstOrNull { it.key == key } ?: return 0.0
        if (selectedSlotStarts.isEmpty()) return 0.0
        val addOnCtx = globalAddOnContextState.value
        val chosenSlots = state.alterationAvailableSlots.filter { it.startTime in selectedSlotStarts.toSet() }
        if (chosenSlots.isEmpty()) return 0.0
        return if (item.addOnType == PeriodAddOnType.LINKED_SPACE) {
            val linkedSpace = addOnCtx.allSpacesById[item.targetId] ?: return 0.0
            AddOnAvailabilityEngine.evaluateLinkedSpaceForSlots(
                linkedSpace = linkedSpace,
                dateIso = draft.dateIso,
                selectedSlots = chosenSlots,
                dateOverridesForLinkedSpace = addOnCtx.allDateOverridesBySpace[linkedSpace.id].orEmpty(),
                slotOverridesForLinkedSpace = addOnCtx.allSlotOverridesBySpace[linkedSpace.id].orEmpty(),
                allProposals = addOnCtx.allProposals
            ).startingPriceSubtotal
        } else {
            val catItem = addOnCtx.allCatalogueById[item.targetId] ?: return 0.0
            AddOnAvailabilityEngine.evaluateCatalogueItemForSlots(
                item = catItem,
                dateIso = draft.dateIso,
                selectedSlots = chosenSlots,
                allProposals = addOnCtx.allProposals
            ).startingPriceSubtotal
        }
    }

    /**
     * Adds a new Additional Event Space / Facility / Service into the active Edit Booking Period draft,
     * or updates an existing draft entry if already present. Returns an error message if invalid.
     */
    fun saveAlterationAddOnFromPicker(
        key: String,
        selectedSlotStartTimes: List<String>,
        offerText: String
    ): String? {
        val state = reviewUiState.value
        val draft = state.alterationDraft ?: return "No active edit draft."
        val item = state.alterationAvailableAddOns.firstOrNull { it.key == key }
            ?: return "Selected option is no longer available."
        val validSlots = selectedSlotStartTimes.filter { it in draft.selectedSlotStartTimes }
        if (validSlots.isEmpty()) {
            return "Select at least one time slot for ${item.name}."
        }
        val startingSubtotal = calculateAlterationAddOnStartingPrice(key, validSlots)
        val parsedOffer = offerText.trim().toDoubleOrNull()
        val effectiveOffer = if (!item.isBiddingEnabled) {
            startingSubtotal
        } else {
            if (parsedOffer == null || parsedOffer < 0.0) {
                return "Enter a valid non-negative total amount for ${item.name}."
            }
            parsedOffer
        }
        val slotLookup = state.alterationAvailableSlots.associateBy { it.startTime }
        val timeLabel = formatContiguousSlotRanges(validSlots, slotLookup)
        val formattedOfferText = String.format(Locale.US, "%.2f", effectiveOffer)
        val categoryLabel = when (item.addOnType) {
            PeriodAddOnType.LINKED_SPACE -> "Additional Space"
            PeriodAddOnType.FACILITY -> "Facility"
            else -> "Service"
        }

        val existingIdx = draft.addOnDrafts.indexOfFirst { it.addOnKey == key }
        val updatedDrafts = draft.addOnDrafts.toMutableList()
        if (existingIdx >= 0) {
            val existing = updatedDrafts[existingIdx]
            updatedDrafts[existingIdx] = existing.copy(
                selectedSlotStartTimes = validSlots,
                offerText = formattedOfferText,
                markedForRemoval = false,
                startingPriceSubtotal = startingSubtotal
            )
        } else {
            updatedDrafts.add(
                AlterAddOnDraft(
                    addOnKey = key,
                    addOnType = item.addOnType,
                    targetId = item.targetId,
                    nameSnapshot = item.name,
                    categoryLabel = categoryLabel,
                    originalOfferAmount = effectiveOffer,
                    originalSlotStartTimes = validSlots,
                    originalTimeRangesLabel = timeLabel,
                    selectedSlotStartTimes = validSlots,
                    offerText = formattedOfferText,
                    markedForRemoval = false,
                    isNewAddition = true,
                    startingPriceSubtotal = startingSubtotal,
                    openedSlotStartTimes = validSlots,
                    openedOfferText = formattedOfferText,
                    openedMarkedForRemoval = false
                )
            )
        }
        _alterationDraft.value = draft.copy(addOnDrafts = updatedDrafts, error = null)
        return null
    }

    fun removeAlterationAddOnFromPicker(key: String) {
        val draft = _alterationDraft.value ?: return
        val existing = draft.addOnDrafts.firstOrNull { it.addOnKey == key } ?: return
        val updated = if (existing.isNewAddition) {
            draft.addOnDrafts.filterNot { it.addOnKey == key }
        } else {
            draft.addOnDrafts.map {
                if (it.addOnKey == key) it.copy(markedForRemoval = true) else it
            }
        }
        _alterationDraft.value = draft.copy(addOnDrafts = updated, error = null)
    }

    fun confirmAlterationDraft(onSaved: () -> Unit = {}) {
        val state = reviewUiState.value
        val draft = state.alterationDraft ?: return
        val focus = draft.focusedItemKey
        val current = _stagedByBlockKey.value[draft.blockKey] ?: StagedBlockResponse()

        // Focused single-section save paths: validate & merge strictly the focused item
        // without disturbing unrelated staged edits on the same booking period.
        if (focus != null) {
            when {
                focus == NegotiationChangeKeys.MAIN_PRICE -> {
                    val offer = draft.offerText.trim().toDoubleOrNull()
                    if (offer == null || offer <= 0.0) {
                        _alterationDraft.value = draft.copy(error = "Enter a valid positive offer amount.")
                        return
                    }
                    if (abs(offer - draft.originalOfferAmount) <= 0.005) {
                        _alterationDraft.value = draft.copy(error = "Change the Main Space offer price before saving.")
                        return
                    }
                    val updatedDecisions = current.incomingItemDecisions.toMutableMap().apply {
                        put(NegotiationChangeKeys.MAIN_PRICE, IncomingDecision.UNDECIDED)
                    }
                    _stagedByBlockKey.value = _stagedByBlockKey.value + (
                        draft.blockKey to current.copy(
                            initialDecision = IncomingDecision.UNDECIDED,
                            incomingDecision = IncomingDecision.UNDECIDED,
                            incomingItemDecisions = updatedDecisions,
                            counterChangeType = PeriodPendingChangeType.ALTER,
                            counterOfferAmount = offer
                        )
                    )
                    _alterationDraft.value = null
                    _actionError.value = null
                    onSaved()
                    return
                }

                focus == NegotiationChangeKeys.SCHEDULE || focus == NegotiationChangeKeys.PERIOD_REMOVE -> {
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
                            error = "A single edited booking block must use adjacent slots without gaps."
                        )
                        return
                    }
                    val selectedStartTimes = slots.map { it.startTime }
                    val scheduleChanged = draft.dateIso != draft.originalDateIso ||
                        selectedStartTimes != draft.originalSlotStartTimes

                    val offer = draft.offerText.trim().toDoubleOrNull()
                    if (focus == NegotiationChangeKeys.PERIOD_REMOVE && (offer == null || offer <= 0.0)) {
                        _alterationDraft.value = draft.copy(error = "Enter a valid positive offer amount.")
                        return
                    }
                    val priceChanged = focus == NegotiationChangeKeys.PERIOD_REMOVE &&
                        offer != null && abs(offer - draft.originalOfferAmount) > 0.005

                    if (focus == NegotiationChangeKeys.SCHEDULE && !scheduleChanged) {
                        _alterationDraft.value = draft.copy(error = "Change the Date or Time slots before saving.")
                        return
                    }
                    if (focus == NegotiationChangeKeys.PERIOD_REMOVE && !scheduleChanged && !priceChanged) {
                        _alterationDraft.value = draft.copy(error = "Adjust Date, Time, or Price before saving.")
                        return
                    }

                    // Auto-align attached add-ons whose slots fell outside the updated main window
                    val slotLookup = slots.associateBy { it.startTime }
                    val mergedAddOns = current.counterAddOnChanges.associateBy { it.addOnKey }.toMutableMap()
                    if (scheduleChanged) {
                        draft.addOnDrafts.forEach { addOn ->
                            if (!addOn.markedForRemoval) {
                                val existingCounter = mergedAddOns[addOn.addOnKey]
                                if (existingCounter?.changeType != PeriodAddOnChangeType.REMOVE) {
                                    val baseSlots = existingCounter?.proposedSlotStartTimes?.ifEmpty { addOn.originalSlotStartTimes }
                                        ?: addOn.originalSlotStartTimes
                                    val overlapping = baseSlots.filter { it in slotLookup }
                                    val clipped = draft.dateIso != draft.originalDateIso || overlapping.size != baseSlots.size
                                    if (clipped) {
                                        val alignedSlots = overlapping.ifEmpty { selectedStartTimes }
                                        val alignedLabel = formatContiguousSlotRanges(alignedSlots, slotLookup)
                                        mergedAddOns[addOn.addOnKey] = PendingAddOnAlteration(
                                            addOnKey = addOn.addOnKey,
                                            addOnType = addOn.addOnType,
                                            targetId = addOn.targetId,
                                            nameSnapshot = addOn.nameSnapshot,
                                            changeType = PeriodAddOnChangeType.ALTER,
                                            proposedOfferAmount = existingCounter?.proposedOfferAmount,
                                            proposedSlotStartTimes = alignedSlots,
                                            proposedTimeRangesLabel = alignedLabel
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val updatedDecisions = current.incomingItemDecisions.toMutableMap().apply {
                        if (scheduleChanged) put(NegotiationChangeKeys.SCHEDULE, IncomingDecision.UNDECIDED)
                        if (priceChanged) put(NegotiationChangeKeys.MAIN_PRICE, IncomingDecision.UNDECIDED)
                        if (focus == NegotiationChangeKeys.PERIOD_REMOVE) {
                            put(NegotiationChangeKeys.PERIOD_REMOVE, IncomingDecision.UNDECIDED)
                        }
                    }
                    _stagedByBlockKey.value = _stagedByBlockKey.value + (
                        draft.blockKey to current.copy(
                            initialDecision = IncomingDecision.UNDECIDED,
                            incomingDecision = IncomingDecision.UNDECIDED,
                            incomingItemDecisions = updatedDecisions,
                            counterChangeType = PeriodPendingChangeType.ALTER,
                            counterDateIso = if (scheduleChanged) draft.dateIso else current.counterDateIso,
                            counterStartTime = if (scheduleChanged) slots.first().startTime else current.counterStartTime,
                            counterEndTime = if (scheduleChanged) slots.last().endTime else current.counterEndTime,
                            counterSlotStartTimes = if (scheduleChanged) selectedStartTimes else current.counterSlotStartTimes,
                            counterOfferAmount = if (priceChanged) offer else current.counterOfferAmount,
                            counterAddOnChanges = mergedAddOns.values.toList()
                        )
                    )
                    _alterationDraft.value = null
                    _actionError.value = null
                    onSaved()
                    return
                }

                focus.startsWith("ADDON_TIME_") -> {
                    val addOnId = focus.removePrefix("ADDON_TIME_")
                    val addOn = draft.addOnDrafts.firstOrNull { it.addOnKey == addOnId } ?: return
                    val slotLookup = state.alterationAvailableSlots.associateBy { it.startTime }
                    val validSelectedSlots = addOn.selectedSlotStartTimes.filter { it in slotLookup }
                    if (validSelectedSlots.isEmpty()) {
                        _alterationDraft.value = draft.copy(
                            error = "Select at least one time slot for ${addOn.nameSnapshot}."
                        )
                        return
                    }
                    val newTimeLabel = formatContiguousSlotRanges(validSelectedSlots, slotLookup)
                    if (validSelectedSlots == addOn.originalSlotStartTimes || newTimeLabel == addOn.originalTimeRangesLabel) {
                        _alterationDraft.value = draft.copy(
                            error = "Change the time slots for ${addOn.nameSnapshot} before saving."
                        )
                        return
                    }
                    val mergedAddOns = current.counterAddOnChanges.associateBy { it.addOnKey }.toMutableMap()
                    val existing = mergedAddOns[addOn.addOnKey]
                    mergedAddOns[addOn.addOnKey] = PendingAddOnAlteration(
                        addOnKey = addOn.addOnKey,
                        addOnType = addOn.addOnType,
                        targetId = addOn.targetId,
                        nameSnapshot = addOn.nameSnapshot,
                        changeType = PeriodAddOnChangeType.ALTER,
                        proposedOfferAmount = existing?.takeIf { it.changeType != PeriodAddOnChangeType.REMOVE }?.proposedOfferAmount,
                        proposedSlotStartTimes = validSelectedSlots,
                        proposedTimeRangesLabel = newTimeLabel
                    )
                    val updatedDecisions = current.incomingItemDecisions.toMutableMap().apply {
                        put(focus, IncomingDecision.UNDECIDED)
                    }
                    _stagedByBlockKey.value = _stagedByBlockKey.value + (
                        draft.blockKey to current.copy(
                            initialDecision = IncomingDecision.UNDECIDED,
                            incomingDecision = IncomingDecision.UNDECIDED,
                            incomingItemDecisions = updatedDecisions,
                            counterChangeType = PeriodPendingChangeType.ALTER,
                            counterAddOnChanges = mergedAddOns.values.toList()
                        )
                    )
                    _alterationDraft.value = null
                    _actionError.value = null
                    onSaved()
                    return
                }

                focus.startsWith("ADDON_PRICE_") -> {
                    val addOnId = focus.removePrefix("ADDON_PRICE_")
                    val addOn = draft.addOnDrafts.firstOrNull { it.addOnKey == addOnId } ?: return
                    val addOnOffer = addOn.offerText.trim().toDoubleOrNull()
                    if (addOnOffer == null || addOnOffer <= 0.0) {
                        _alterationDraft.value = draft.copy(
                            error = "Enter a valid positive total amount for ${addOn.nameSnapshot}."
                        )
                        return
                    }
                    if (abs(addOnOffer - addOn.originalOfferAmount) <= 0.005) {
                        _alterationDraft.value = draft.copy(
                            error = "Change the total amount for ${addOn.nameSnapshot} before saving."
                        )
                        return
                    }
                    val mergedAddOns = current.counterAddOnChanges.associateBy { it.addOnKey }.toMutableMap()
                    val existing = mergedAddOns[addOn.addOnKey]
                    mergedAddOns[addOn.addOnKey] = PendingAddOnAlteration(
                        addOnKey = addOn.addOnKey,
                        addOnType = addOn.addOnType,
                        targetId = addOn.targetId,
                        nameSnapshot = addOn.nameSnapshot,
                        changeType = PeriodAddOnChangeType.ALTER,
                        proposedOfferAmount = addOnOffer,
                        proposedSlotStartTimes = existing?.takeIf { it.changeType != PeriodAddOnChangeType.REMOVE }?.proposedSlotStartTimes.orEmpty(),
                        proposedTimeRangesLabel = existing?.takeIf { it.changeType != PeriodAddOnChangeType.REMOVE }?.proposedTimeRangesLabel.orEmpty()
                    )
                    val updatedDecisions = current.incomingItemDecisions.toMutableMap().apply {
                        put(focus, IncomingDecision.UNDECIDED)
                    }
                    _stagedByBlockKey.value = _stagedByBlockKey.value + (
                        draft.blockKey to current.copy(
                            initialDecision = IncomingDecision.UNDECIDED,
                            incomingDecision = IncomingDecision.UNDECIDED,
                            incomingItemDecisions = updatedDecisions,
                            counterChangeType = PeriodPendingChangeType.ALTER,
                            counterAddOnChanges = mergedAddOns.values.toList()
                        )
                    )
                    _alterationDraft.value = null
                    _actionError.value = null
                    onSaved()
                    return
                }

                focus.startsWith("ADDON_REMOVE_") -> {
                    val addOnId = focus.removePrefix("ADDON_REMOVE_")
                    val addOn = draft.addOnDrafts.firstOrNull { it.addOnKey == addOnId } ?: return
                    val addOnOffer = addOn.offerText.trim().toDoubleOrNull()
                    if (addOnOffer == null || addOnOffer <= 0.0) {
                        _alterationDraft.value = draft.copy(
                            error = "Enter a valid positive total amount for ${addOn.nameSnapshot}."
                        )
                        return
                    }
                    val slotLookup = state.alterationAvailableSlots.associateBy { it.startTime }
                    val validSelectedSlots = addOn.selectedSlotStartTimes.filter { it in slotLookup }
                    if (validSelectedSlots.isEmpty()) {
                        _alterationDraft.value = draft.copy(
                            error = "Select at least one time slot for ${addOn.nameSnapshot}."
                        )
                        return
                    }
                    val newTimeLabel = formatContiguousSlotRanges(validSelectedSlots, slotLookup)
                    val priceChanged = abs(addOnOffer - addOn.originalOfferAmount) > 0.005
                    val slotsChanged = validSelectedSlots != addOn.originalSlotStartTimes &&
                        newTimeLabel != addOn.originalTimeRangesLabel
                    if (!priceChanged && !slotsChanged) {
                        _alterationDraft.value = draft.copy(
                            error = "Adjust time or price for ${addOn.nameSnapshot} to counter removal."
                        )
                        return
                    }
                    val mergedAddOns = current.counterAddOnChanges.associateBy { it.addOnKey }.toMutableMap()
                    mergedAddOns[addOn.addOnKey] = PendingAddOnAlteration(
                        addOnKey = addOn.addOnKey,
                        addOnType = addOn.addOnType,
                        targetId = addOn.targetId,
                        nameSnapshot = addOn.nameSnapshot,
                        changeType = PeriodAddOnChangeType.ALTER,
                        proposedOfferAmount = if (priceChanged) addOnOffer else null,
                        proposedSlotStartTimes = if (slotsChanged) validSelectedSlots else emptyList(),
                        proposedTimeRangesLabel = if (slotsChanged) newTimeLabel else ""
                    )
                    val updatedDecisions = current.incomingItemDecisions.toMutableMap().apply {
                        put(focus, IncomingDecision.UNDECIDED)
                    }
                    _stagedByBlockKey.value = _stagedByBlockKey.value + (
                        draft.blockKey to current.copy(
                            initialDecision = IncomingDecision.UNDECIDED,
                            incomingDecision = IncomingDecision.UNDECIDED,
                            incomingItemDecisions = updatedDecisions,
                            counterChangeType = PeriodPendingChangeType.ALTER,
                            counterAddOnChanges = mergedAddOns.values.toList()
                        )
                    )
                    _alterationDraft.value = null
                    _actionError.value = null
                    onSaved()
                    return
                }
                focus.startsWith("ADDON_ADD_") -> {
                    val addOnId = focus.removePrefix("ADDON_ADD_")
                    val addOn = draft.addOnDrafts.firstOrNull { it.addOnKey == addOnId } ?: return
                    val addOnOffer = addOn.offerText.trim().toDoubleOrNull()
                    if (addOnOffer == null || addOnOffer < 0.0) {
                        _alterationDraft.value = draft.copy(
                            error = "Enter a valid non-negative total amount for ${addOn.nameSnapshot}."
                        )
                        return
                    }
                    val slotLookup = state.alterationAvailableSlots.associateBy { it.startTime }
                    val validSelectedSlots = addOn.selectedSlotStartTimes.filter { it in slotLookup }
                    if (validSelectedSlots.isEmpty()) {
                        _alterationDraft.value = draft.copy(
                            error = "Select at least one time slot for ${addOn.nameSnapshot}."
                        )
                        return
                    }
                    val newTimeLabel = formatContiguousSlotRanges(validSelectedSlots, slotLookup)
                    val priceChanged = abs(addOnOffer - addOn.originalOfferAmount) > 0.005
                    val slotsChanged = validSelectedSlots != addOn.originalSlotStartTimes &&
                        newTimeLabel != addOn.originalTimeRangesLabel
                    if (!priceChanged && !slotsChanged) {
                        _alterationDraft.value = draft.copy(
                            error = "Adjust time or price for ${addOn.nameSnapshot} before saving."
                        )
                        return
                    }
                    val mergedAddOns = current.counterAddOnChanges.associateBy { it.addOnKey }.toMutableMap()
                    mergedAddOns[addOn.addOnKey] = PendingAddOnAlteration(
                        addOnKey = addOn.addOnKey,
                        addOnType = addOn.addOnType,
                        targetId = addOn.targetId,
                        nameSnapshot = addOn.nameSnapshot,
                        categoryLabel = addOn.categoryLabel,
                        changeType = PeriodAddOnChangeType.ADD,
                        proposedOfferAmount = addOnOffer,
                        proposedStartingPriceSubtotal = addOn.startingPriceSubtotal,
                        proposedSlotStartTimes = validSelectedSlots,
                        proposedTimeRangesLabel = newTimeLabel
                    )
                    val updatedDecisions = current.incomingItemDecisions.toMutableMap().apply {
                        put(focus, IncomingDecision.UNDECIDED)
                    }
                    _stagedByBlockKey.value = _stagedByBlockKey.value + (
                        draft.blockKey to current.copy(
                            initialDecision = IncomingDecision.UNDECIDED,
                            incomingDecision = IncomingDecision.UNDECIDED,
                            incomingItemDecisions = updatedDecisions,
                            counterChangeType = PeriodPendingChangeType.ALTER,
                            counterAddOnChanges = mergedAddOns.values.toList()
                        )
                    )
                    _alterationDraft.value = null
                    _actionError.value = null
                    onSaved()
                    return
                }
            }
        }

        // Overall Edit path (focusedItemKey == null via top-right Tune icon):
        // validates all fields on this booking period and routes every edited item cleanly.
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
                error = "A single edited booking block must use adjacent slots without gaps."
            )
            return
        }
        val offer = draft.offerText.trim().toDoubleOrNull()
        if (offer == null || offer <= 0.0) {
            _alterationDraft.value = draft.copy(error = "Enter a valid positive offer amount.")
            return
        }

        val slotLookup = slots.associateBy { it.startTime }
        val addOnChanges = mutableListOf<PendingAddOnAlteration>()
        for (addOn in draft.addOnDrafts) {
            if (addOn.isNewAddition) {
                if (addOn.markedForRemoval) continue
                val addOnOffer = addOn.offerText.trim().toDoubleOrNull()
                if (addOnOffer == null || addOnOffer < 0.0) {
                    _alterationDraft.value = draft.copy(
                        error = "Enter a valid non-negative total amount for ${addOn.nameSnapshot}."
                    )
                    return
                }
                val validSelectedSlots = addOn.selectedSlotStartTimes.filter { it in slotLookup }
                if (validSelectedSlots.isEmpty()) {
                    _alterationDraft.value = draft.copy(
                        error = "Select at least one time slot for ${addOn.nameSnapshot} or remove it."
                    )
                    return
                }
                val newTimeLabel = formatContiguousSlotRanges(validSelectedSlots, slotLookup)
                addOnChanges.add(
                    PendingAddOnAlteration(
                        addOnKey = addOn.addOnKey,
                        addOnType = addOn.addOnType,
                        targetId = addOn.targetId,
                        nameSnapshot = addOn.nameSnapshot,
                        categoryLabel = addOn.categoryLabel,
                        changeType = PeriodAddOnChangeType.ADD,
                        proposedOfferAmount = addOnOffer,
                        proposedStartingPriceSubtotal = addOn.startingPriceSubtotal,
                        proposedSlotStartTimes = validSelectedSlots,
                        proposedTimeRangesLabel = newTimeLabel
                    )
                )
            } else if (addOn.markedForRemoval) {
                addOnChanges.add(
                    PendingAddOnAlteration(
                        addOnKey = addOn.addOnKey,
                        addOnType = addOn.addOnType,
                        targetId = addOn.targetId,
                        nameSnapshot = addOn.nameSnapshot,
                        categoryLabel = addOn.categoryLabel,
                        changeType = PeriodAddOnChangeType.REMOVE
                    )
                )
            } else {
                val addOnOffer = addOn.offerText.trim().toDoubleOrNull()
                if (addOnOffer == null || addOnOffer < 0.0) {
                    _alterationDraft.value = draft.copy(
                        error = "Enter a valid non-negative total amount for ${addOn.nameSnapshot}."
                    )
                    return
                }
                val validSelectedSlots = addOn.selectedSlotStartTimes.filter { it in slotLookup }
                if (validSelectedSlots.isEmpty()) {
                    _alterationDraft.value = draft.copy(
                        error = "Select at least one time slot for ${addOn.nameSnapshot} or reject/remove it."
                    )
                    return
                }
                val newTimeLabel = formatContiguousSlotRanges(validSelectedSlots, slotLookup)
                val priceChanged = abs(addOnOffer - addOn.originalOfferAmount) > 0.005
                val slotsChanged = validSelectedSlots != addOn.originalSlotStartTimes &&
                    newTimeLabel != addOn.originalTimeRangesLabel
                if (priceChanged || slotsChanged) {
                    addOnChanges.add(
                        PendingAddOnAlteration(
                            addOnKey = addOn.addOnKey,
                            addOnType = addOn.addOnType,
                            targetId = addOn.targetId,
                            nameSnapshot = addOn.nameSnapshot,
                            categoryLabel = addOn.categoryLabel,
                            changeType = PeriodAddOnChangeType.ALTER,
                            proposedOfferAmount = if (priceChanged) addOnOffer else null,
                            proposedSlotStartTimes = if (slotsChanged) validSelectedSlots else emptyList(),
                            proposedTimeRangesLabel = if (slotsChanged) newTimeLabel else ""
                        )
                    )
                }
            }
        }

        val selectedStartTimes = slots.map { it.startTime }
        val scheduleChanged = draft.dateIso != draft.originalDateIso ||
            selectedStartTimes != draft.originalSlotStartTimes
        val priceChanged = abs(offer - draft.originalOfferAmount) > 0.005

        if (!scheduleChanged && !priceChanged && addOnChanges.isEmpty()) {
            // If the user reverted previously staged edits back to original values, clear staged counter cleanly
            if (current.hasAnyCounterChange()) {
                clearStagedCounter(draft.blockKey)
                _alterationDraft.value = null
                onSaved()
                return
            }
            _alterationDraft.value = draft.copy(
                error = "Make at least one change to Date, Time, Price, or an Add-On before saving."
            )
            return
        }

        // Mutually exclusive: clear Accept/Reject decisions strictly on whichever atomic items were edited
        // so overlapping edits cleanly replace incoming Change Cards with "Undo Change"
        val updatedItemDecisions = current.incomingItemDecisions.toMutableMap()
        if (scheduleChanged) {
            updatedItemDecisions[NegotiationChangeKeys.SCHEDULE] = IncomingDecision.UNDECIDED
            updatedItemDecisions[NegotiationChangeKeys.PERIOD_REMOVE] = IncomingDecision.UNDECIDED
        }
        if (priceChanged) {
            updatedItemDecisions[NegotiationChangeKeys.MAIN_PRICE] = IncomingDecision.UNDECIDED
            updatedItemDecisions[NegotiationChangeKeys.PERIOD_REMOVE] = IncomingDecision.UNDECIDED
        }
        addOnChanges.forEach { change ->
            when (change.changeType) {
                PeriodAddOnChangeType.REMOVE -> {
                    updatedItemDecisions[NegotiationChangeKeys.forAddOnTime(change.addOnType, change.targetId)] = IncomingDecision.UNDECIDED
                    updatedItemDecisions[NegotiationChangeKeys.forAddOnPrice(change.addOnType, change.targetId)] = IncomingDecision.UNDECIDED
                    updatedItemDecisions[NegotiationChangeKeys.forAddOnRemove(change.addOnType, change.targetId)] = IncomingDecision.UNDECIDED
                }
                PeriodAddOnChangeType.ADD -> {
                    updatedItemDecisions[NegotiationChangeKeys.forAddOnAdd(change.addOnType, change.targetId)] = IncomingDecision.UNDECIDED
                }
                else -> {
                    if (change.proposedSlotStartTimes.isNotEmpty() || change.proposedTimeRangesLabel.isNotBlank()) {
                        updatedItemDecisions[NegotiationChangeKeys.forAddOnTime(change.addOnType, change.targetId)] = IncomingDecision.UNDECIDED
                    }
                    if (change.proposedOfferAmount != null) {
                        updatedItemDecisions[NegotiationChangeKeys.forAddOnPrice(change.addOnType, change.targetId)] = IncomingDecision.UNDECIDED
                    }
                    updatedItemDecisions[NegotiationChangeKeys.forAddOnRemove(change.addOnType, change.targetId)] = IncomingDecision.UNDECIDED
                }
            }
        }

        _stagedByBlockKey.value = _stagedByBlockKey.value + (
            draft.blockKey to current.copy(
                initialDecision = IncomingDecision.UNDECIDED,
                incomingDecision = IncomingDecision.UNDECIDED,
                incomingItemDecisions = updatedItemDecisions,
                counterChangeType = PeriodPendingChangeType.ALTER,
                counterDateIso = if (scheduleChanged) draft.dateIso else null,
                counterStartTime = if (scheduleChanged) slots.first().startTime else null,
                counterEndTime = if (scheduleChanged) slots.last().endTime else null,
                counterSlotStartTimes = if (scheduleChanged) selectedStartTimes else emptyList(),
                counterOfferAmount = if (priceChanged) offer else null,
                counterAddOnChanges = addOnChanges
            )
        )
        _alterationDraft.value = null
        _actionError.value = null
        onSaved()
    }

    private fun formatContiguousSlotRanges(
        orderedStarts: List<String>,
        slotLookup: Map<String, GeneratedSlotItem>
    ): String {
        val matched = orderedStarts.mapNotNull { slotLookup[it] }
        if (matched.isEmpty()) return ""
        val ranges = mutableListOf<String>()
        var rangeStart = matched.first().startTime
        var rangeEnd = matched.first().endTime
        for (i in 1 until matched.size) {
            val s = matched[i]
            if (s.startTime == rangeEnd) {
                rangeEnd = s.endTime
            } else {
                ranges.add("$rangeStart–$rangeEnd")
                rangeStart = s.startTime
                rangeEnd = s.endTime
            }
        }
        ranges.add("$rangeStart–$rangeEnd")
        return ranges.joinToString(", ")
    }

    private fun buildAvailableAddOnsForAlteration(
        primarySpace: EventSpaceEntity,
        dateIso: String,
        selectedMainSlots: List<GeneratedSlotItem>,
        currentAddOnDrafts: List<AlterAddOnDraft>,
        addOnCtx: GlobalAddOnContext
    ): List<DraftAddOnUiItem> {
        val result = mutableListOf<DraftAddOnUiItem>()
        val activeDraftByKey = currentAddOnDrafts
            .filter { !it.markedForRemoval }
            .associateBy { it.addOnKey }
        val slotOptions = selectedMainSlots.map { slot ->
            DraftAddOnSlotOption(
                startTime = slot.startTime,
                endTime = slot.endTime,
                isAvailable = true,
                unavailableReason = null
            )
        }
        val availableSlotStarts = slotOptions.map { it.startTime }.toSet()

        // 1. Linked Additional Event Spaces
        if (primarySpace.additionalSpacesEnabled) {
            primarySpace.linkedAdditionalSpaceIds()
                .mapNotNull { addOnCtx.allSpacesById[it] }
                .filter { !it.isDisabled }
                .forEach { linkedSpace ->
                    val key = NegotiationChangeKeys.addOnIdentityKey(PeriodAddOnType.LINKED_SPACE, linkedSpace.id)
                    val activeDraft = activeDraftByKey[key]
                    val savedSlots = activeDraft?.selectedSlotStartTimes
                        ?.filter { it in availableSlotStarts }
                        .orEmpty()
                    val slotsForPricing = if (savedSlots.isNotEmpty()) {
                        selectedMainSlots.filter { it.startTime in savedSlots.toSet() }
                    } else {
                        selectedMainSlots
                    }
                    val eval = AddOnAvailabilityEngine.evaluateLinkedSpaceForSlots(
                        linkedSpace = linkedSpace,
                        dateIso = dateIso,
                        selectedSlots = slotsForPricing,
                        dateOverridesForLinkedSpace = addOnCtx.allDateOverridesBySpace[linkedSpace.id].orEmpty(),
                        slotOverridesForLinkedSpace = addOnCtx.allSlotOverridesBySpace[linkedSpace.id].orEmpty(),
                        allProposals = addOnCtx.allProposals
                    )
                    val startingSubtotal = eval.startingPriceSubtotal
                    val selectedTimesLabel = if (savedSlots.isNotEmpty()) {
                        AddOnAvailabilityEngine.formatSlotRunsLabel(
                            selectedMainSlots.filter { it.startTime in savedSlots.toSet() }
                        )
                    } else ""
                    val offerText = activeDraft?.offerText
                        ?: String.format(Locale.US, "%.2f", startingSubtotal)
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
                        selectedSlotStartTimes = savedSlots,
                        selectedTimesLabel = selectedTimesLabel,
                        isAvailable = true,
                        unavailableReason = null,
                        isBiddingEnabled = linkedSpace.isBiddingEnabled,
                        startingPriceSubtotal = startingSubtotal,
                        pricingSummary = "${linkedSpace.currency} ${String.format(Locale.US, "%.2f", startingSubtotal)}",
                        isEnabledByCustomer = activeDraft != null,
                        offerText = offerText
                    )
                }
        }

        // 2. Space-Owned Facilities & Services (strictly isolated to primarySpace)
        if (primarySpace.facilitiesEnabled) {
            addOnCtx.allCatalogueById.values
                .filter { it.spaceId == primarySpace.id && !it.isDisabled }
                .sortedBy { it.name.lowercase(Locale.US) }
                .forEach { item ->
                    val addOnType = if (item.category == CatalogueCategory.FACILITY) {
                        PeriodAddOnType.FACILITY
                    } else {
                        PeriodAddOnType.SERVICE
                    }
                    val key = NegotiationChangeKeys.addOnIdentityKey(addOnType, item.id)
                    val activeDraft = activeDraftByKey[key]
                    val savedSlots = activeDraft?.selectedSlotStartTimes
                        ?.filter { it in availableSlotStarts }
                        .orEmpty()
                    val slotsForPricing = if (savedSlots.isNotEmpty()) {
                        selectedMainSlots.filter { it.startTime in savedSlots.toSet() }
                    } else {
                        selectedMainSlots
                    }
                    val eval = AddOnAvailabilityEngine.evaluateCatalogueItemForSlots(
                        item = item,
                        dateIso = dateIso,
                        selectedSlots = slotsForPricing,
                        allProposals = addOnCtx.allProposals
                    )
                    val startingSubtotal = eval.startingPriceSubtotal
                    val selectedTimesLabel = if (savedSlots.isNotEmpty()) {
                        AddOnAvailabilityEngine.formatSlotRunsLabel(
                            selectedMainSlots.filter { it.startTime in savedSlots.toSet() }
                        )
                    } else ""
                    val offerText = activeDraft?.offerText
                        ?: String.format(Locale.US, "%.2f", startingSubtotal)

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
                        selectedSlotStartTimes = savedSlots,
                        selectedTimesLabel = selectedTimesLabel,
                        isAvailable = true,
                        unavailableReason = null,
                        isBiddingEnabled = primarySpace.isBiddingEnabled,
                        startingPriceSubtotal = startingSubtotal,
                        pricingSummary = "${item.currency} ${String.format(Locale.US, "%.2f", startingSubtotal)}",
                        isEnabledByCustomer = activeDraft != null,
                        offerText = offerText
                    )
                }
        }

        return result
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
                    if (state.isOwnerView) {
                        operationalAuditLogger?.invoke(
                            TeamActivityCategory.BID_MANAGEMENT,
                            RolePermissionEngine.BM_MANAGE,
                            if (result.updatedProposal.status == BidProposalStatus.TERMS_AGREED) {
                                "Accepted Bid Terms"
                            } else {
                                "Sent Bid Counterproposal"
                            },
                            "Submitted Version #${result.updatedProposal.currentVersion} for \"${result.updatedProposal.activityName}\" (${result.updatedProposal.spaceNameSnapshot}).",
                            result.updatedProposal.activityName
                        )
                    }
                    onCommitted(msg)
                }
            }
        }
    }

    /**
     * Reopens a TERMS_AGREED proposal back into active Owner review so the Owner can
     * adjust terms before sending the agreement invitation.
     */
    fun reopenNegotiationFromTermsAgreed(onReopened: (String) -> Unit = {}) {
        val state = reviewUiState.value
        val proposal = state.proposal ?: return
        if (!state.isOwnerView || proposal.status != BidProposalStatus.TERMS_AGREED) return

        val now = System.currentTimeMillis()
        _isBusy.value = true
        _actionError.value = null
        viewModelScope.launch {
            bidRepository.updateProposalAndLogEvent(
                updatedProposal = proposal.copy(
                    status = BidProposalStatus.PENDING_REVIEW,
                    awaitingParty = NegotiationActor.OWNER,
                    updatedAt = now
                ),
                event = NegotiationHistoryEventEntity(
                    proposalId = proposal.id,
                    versionNumber = proposal.currentVersion,
                    blockKey = "PROPOSAL",
                    blockLabel = "Proposal Status",
                    actor = NegotiationActor.OWNER,
                    fieldName = "Negotiation Review",
                    oldValue = "Terms Agreed",
                    proposedValue = "Reopened for Owner review",
                    outcome = "REOPENED",
                    timestamp = now
                )
            )
            _stagedByBlockKey.value = emptyMap()
            _isBusy.value = false
            onReopened("Returned to editing. You can review or edit terms before sending the invitation.")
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
            operationalAuditLogger?.invoke(
                TeamActivityCategory.BID_MANAGEMENT,
                RolePermissionEngine.BM_MANAGE,
                "Rejected Bid Proposal",
                "Rejected bid \"${proposal.activityName}\" for ${proposal.spaceNameSnapshot}.",
                proposal.activityName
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
