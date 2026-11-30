package com.example.ui.bookings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.bidding.BidValidationEngine
import com.example.data.model.BidProposalStatus
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.ConfirmedBookingEntity
import com.example.data.model.ConfirmedBookingStatus
import com.example.data.model.EventSpaceEntity
import com.example.data.model.NegotiationActor
import com.example.data.repository.BidRepository
import com.example.data.repository.BookingRepository
import com.example.data.repository.EventSpaceRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Multi-select checkbox filters for the unified Bookings tab (fused Bids + Confirmed Orders).
 */
enum class UnifiedBookingFilter(val label: String) {
    NEEDS_ACTION("Needs Action"),
    NEGOTIATING("Negotiating"),
    RESERVED("Reserved"),
    COMPLETED("Completed"),
    CLOSED("Closed")
}

sealed class UnifiedBookingListItem {
    abstract val stableKey: String
    abstract val sortTimestamp: Long

    data class BidItem(
        val item: BidProposalWithPeriods,
        val effectiveStatus: String,
        val space: EventSpaceEntity?
    ) : UnifiedBookingListItem() {
        override val stableKey: String = "bid_${item.proposal.id}"
        override val sortTimestamp: Long = item.proposal.updatedAt
    }

    data class ConfirmedItem(
        val booking: ConfirmedBookingEntity,
        val space: EventSpaceEntity?
    ) : UnifiedBookingListItem() {
        override val stableKey: String = "booking_${booking.id}"
        override val sortTimestamp: Long = booking.updatedAt
    }

    fun isNeedsAction(isOwnerView: Boolean): Boolean = when (this) {
        is BidItem -> {
            if (isOwnerView) {
                effectiveStatus == BidProposalStatus.PENDING_REVIEW ||
                    effectiveStatus == BidProposalStatus.COUNTER_BY_CUSTOMER ||
                    effectiveStatus == BidProposalStatus.TERMS_AGREED ||
                    (BidProposalStatus.isActiveNegotiation(effectiveStatus) &&
                        item.proposal.awaitingParty == NegotiationActor.OWNER)
            } else {
                effectiveStatus == BidProposalStatus.COUNTER_BY_OWNER ||
                    effectiveStatus == BidProposalStatus.ACCEPTED_AWAITING_PAYMENT ||
                    effectiveStatus == BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT ||
                    (BidProposalStatus.isActiveNegotiation(effectiveStatus) &&
                        item.proposal.awaitingParty == NegotiationActor.CUSTOMER)
            }
        }
        is ConfirmedItem -> false
    }

    fun matchesFilter(filter: UnifiedBookingFilter, isOwnerView: Boolean): Boolean = when (filter) {
        UnifiedBookingFilter.NEEDS_ACTION -> isNeedsAction(isOwnerView)
        UnifiedBookingFilter.NEGOTIATING -> when (this) {
            is BidItem -> effectiveStatus == BidProposalStatus.PENDING_REVIEW ||
                effectiveStatus == BidProposalStatus.COUNTER_BY_OWNER ||
                effectiveStatus == BidProposalStatus.COUNTER_BY_CUSTOMER ||
                effectiveStatus == BidProposalStatus.TERMS_AGREED ||
                effectiveStatus == BidProposalStatus.ACCEPTED_AWAITING_PAYMENT ||
                effectiveStatus == BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT
            is ConfirmedItem -> false
        }
        UnifiedBookingFilter.RESERVED -> when (this) {
            is ConfirmedItem -> booking.status == ConfirmedBookingStatus.RESERVED ||
                booking.status == ConfirmedBookingStatus.PAID
            is BidItem -> effectiveStatus == BidProposalStatus.RESERVED ||
                effectiveStatus == BidProposalStatus.PAID
        }
        UnifiedBookingFilter.COMPLETED -> when (this) {
            is ConfirmedItem -> booking.status == ConfirmedBookingStatus.COMPLETED
            is BidItem -> false
        }
        UnifiedBookingFilter.CLOSED -> when (this) {
            is BidItem -> effectiveStatus == BidProposalStatus.REJECTED ||
                effectiveStatus == BidProposalStatus.AUTO_REJECTED ||
                effectiveStatus == BidProposalStatus.CANCELLED
            is ConfirmedItem -> ConfirmedBookingStatus.isCancelledOrRefunded(booking.status)
        }
    }
}

data class OwnerBookingsAccessScope(
    val allowedSpaceIds: Set<Long>? = null, // null = unrestricted (Owner or ALL_SPACES)
    val canViewBids: Boolean = true,
    val canViewConfirmedBookings: Boolean = true
)

data class UnifiedBookingsUiState(
    val isOwnerView: Boolean = true,
    val availableFilters: List<UnifiedBookingFilter> = UnifiedBookingFilter.entries,
    val selectedFilters: Set<UnifiedBookingFilter> = emptySet(),
    val allItems: List<UnifiedBookingListItem> = emptyList(),
    val filteredItems: List<UnifiedBookingListItem> = emptyList(),
    val filterCounts: Map<UnifiedBookingFilter, Int> = emptyMap(),
    val needsActionCount: Int = 0,
    val hasPendingAutoRejectTimers: Boolean = false
)

class UnifiedBookingsViewModel(
    private val bidRepository: BidRepository,
    private val bookingRepository: BookingRepository,
    private val spaceRepository: EventSpaceRepository
) : ViewModel() {

    private val _ownerSelectedFilters = MutableStateFlow<Set<UnifiedBookingFilter>>(emptySet())
    private val _customerSelectedFilters = MutableStateFlow<Set<UnifiedBookingFilter>>(emptySet())
    private val _ownerAccessScope = MutableStateFlow(OwnerBookingsAccessScope())

    val ownerUiState: StateFlow<UnifiedBookingsUiState> = combine(
        bidRepository.observeAllProposalsWithPeriods(),
        bookingRepository.observeAllBookings(),
        spaceRepository.allSpaces,
        _ownerSelectedFilters,
        _ownerAccessScope
    ) { proposals, bookings, spaces, selectedFilters, accessScope ->
        buildUnifiedState(
            isOwnerView = true,
            proposals = proposals,
            bookings = bookings,
            spaces = spaces,
            selectedFilters = selectedFilters,
            accessScope = accessScope
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UnifiedBookingsUiState(isOwnerView = true)
    )

    val customerUiState: StateFlow<UnifiedBookingsUiState> = combine(
        bidRepository.observeAllProposalsWithPeriods(),
        bookingRepository.observeAllBookings(),
        spaceRepository.allSpaces,
        _customerSelectedFilters
    ) { proposals, bookings, spaces, selectedFilters ->
        buildUnifiedState(
            isOwnerView = false,
            proposals = proposals,
            bookings = bookings,
            spaces = spaces,
            selectedFilters = selectedFilters,
            accessScope = OwnerBookingsAccessScope()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UnifiedBookingsUiState(isOwnerView = false)
    )

    fun updateOwnerAccessScope(
        allowedSpaceIds: Set<Long>?,
        canViewBids: Boolean,
        canViewConfirmedBookings: Boolean
    ) {
        val next = OwnerBookingsAccessScope(
            allowedSpaceIds = allowedSpaceIds,
            canViewBids = canViewBids,
            canViewConfirmedBookings = canViewConfirmedBookings
        )
        if (_ownerAccessScope.value != next) {
            _ownerAccessScope.value = next
        }
    }

    fun toggleFilter(isOwnerView: Boolean, filter: UnifiedBookingFilter) {
        val target = if (isOwnerView) _ownerSelectedFilters else _customerSelectedFilters
        val current = target.value
        target.value = if (filter in current) current - filter else current + filter
    }

    fun clearFilters(isOwnerView: Boolean) {
        val target = if (isOwnerView) _ownerSelectedFilters else _customerSelectedFilters
        target.value = emptySet()
    }

    fun refreshLifecycleTimers() {
        viewModelScope.launch {
            bidRepository.resolveDueAutoRejections()
            bidRepository.releaseExpiredGates()
        }
    }

    private fun buildUnifiedState(
        isOwnerView: Boolean,
        proposals: List<BidProposalWithPeriods>,
        bookings: List<ConfirmedBookingEntity>,
        spaces: List<EventSpaceEntity>,
        selectedFilters: Set<UnifiedBookingFilter>,
        accessScope: OwnerBookingsAccessScope
    ): UnifiedBookingsUiState {
        val now = System.currentTimeMillis()
        val spacesById = spaces.associateBy { it.id }

        val allowedIds = if (isOwnerView) accessScope.allowedSpaceIds else null
        val canViewBids = !isOwnerView || accessScope.canViewBids
        val canViewConfirmed = !isOwnerView || accessScope.canViewConfirmedBookings

        // Deduplicate: once a proposal becomes a ConfirmedBookingEntity, show ONLY the confirmed record
        val confirmedProposalIds = bookings.map { it.proposalId }.toSet()

        val confirmedItems = if (!canViewConfirmed) {
            emptyList()
        } else {
            bookings
                .filter { allowedIds == null || it.spaceId in allowedIds }
                .map { booking ->
                    UnifiedBookingListItem.ConfirmedItem(
                        booking = booking,
                        space = spacesById[booking.spaceId]
                    )
                }
        }

        val bidItems = if (!canViewBids) {
            emptyList()
        } else {
            proposals.mapNotNull { item ->
                if (item.proposal.id in confirmedProposalIds) return@mapNotNull null
                if (allowedIds != null && item.proposal.spaceId !in allowedIds) return@mapNotNull null

                val effectiveStatus = BidValidationEngine.effectiveCustomerStatus(item.proposal, now)
                // Owner inbox hides proposals queued for silent below-minimum auto-rejection
                if (isOwnerView &&
                    item.proposal.status == BidProposalStatus.PENDING_REVIEW &&
                    item.proposal.autoRejectAtMillis != null
                ) {
                    return@mapNotNull null
                }

                UnifiedBookingListItem.BidItem(
                    item = item,
                    effectiveStatus = effectiveStatus,
                    space = spacesById[item.proposal.spaceId]
                )
            }
        }

        val allItems = (confirmedItems + bidItems).sortedByDescending { it.sortTimestamp }

        val availableFilters = when {
            canViewBids && canViewConfirmed -> UnifiedBookingFilter.entries
            canViewBids -> listOf(
                UnifiedBookingFilter.NEEDS_ACTION,
                UnifiedBookingFilter.NEGOTIATING,
                UnifiedBookingFilter.CLOSED
            )
            canViewConfirmed -> listOf(
                UnifiedBookingFilter.RESERVED,
                UnifiedBookingFilter.COMPLETED,
                UnifiedBookingFilter.CLOSED
            )
            else -> emptyList()
        }

        val activeSelectedFilters = selectedFilters.filter { it in availableFilters }.toSet()

        val filterCounts = availableFilters.associateWith { filter ->
            allItems.count { it.matchesFilter(filter, isOwnerView) }
        }

        val filteredItems = if (activeSelectedFilters.isEmpty()) {
            allItems
        } else {
            allItems.filter { item ->
                activeSelectedFilters.any { filter -> item.matchesFilter(filter, isOwnerView) }
            }
        }

        val hasPendingAutoRejectTimers = canViewBids && proposals.any {
            (allowedIds == null || it.proposal.spaceId in allowedIds) &&
                it.proposal.status == BidProposalStatus.PENDING_REVIEW &&
                it.proposal.autoRejectAtMillis != null
        }

        return UnifiedBookingsUiState(
            isOwnerView = isOwnerView,
            availableFilters = availableFilters,
            selectedFilters = activeSelectedFilters,
            allItems = allItems,
            filteredItems = filteredItems,
            filterCounts = filterCounts,
            needsActionCount = filterCounts[UnifiedBookingFilter.NEEDS_ACTION] ?: 0,
            hasPendingAutoRejectTimers = hasPendingAutoRejectTimers
        )
    }
}
