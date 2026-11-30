package com.example.ui.booking

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.booking.BookingPeriodSnapshot
import com.example.data.booking.BookingPolicyEngine
import com.example.data.booking.CancellationBreakdown
import com.example.data.booking.ClaimValidationResult
import com.example.data.model.BidProposalStatus
import com.example.data.model.BookingLifecycleEventEntity
import com.example.data.model.BookingLifecycleEventType
import com.example.data.model.ConfirmedBookingEntity
import com.example.data.model.ConfirmedBookingStatus
import com.example.data.model.NegotiationActor
import com.example.data.model.PayoutStageStatus
import com.example.data.model.TeamActivityCategory
import com.example.data.model.UnusabilityClaimEntity
import com.example.data.model.UnusabilityClaimStatus
import com.example.data.repository.BidRepository
import com.example.data.repository.BookingRepository
import com.example.data.roles.RolePermissionEngine
import com.example.data.schedule.ScheduleSlotCalculator
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class BookingListFilter(val label: String) {
    ALL("All"),
    RESERVED("Reserved"),
    CANCELLED("Cancelled"),
    COMPLETED("Completed")
}

data class BookingsListUiState(
    val isOwnerView: Boolean = true,
    val selectedFilter: BookingListFilter = BookingListFilter.ALL,
    val allBookings: List<ConfirmedBookingEntity> = emptyList(),
    val filteredBookings: List<ConfirmedBookingEntity> = emptyList(),
    val activeBookingsCount: Int = 0
)

data class BookingDetailUiState(
    val isOwnerView: Boolean = true,
    val booking: ConfirmedBookingEntity? = null,
    val periodsSnapshot: List<BookingPeriodSnapshot> = emptyList(),
    val lifecycleEvents: List<BookingLifecycleEventEntity> = emptyList(),
    val claims: List<UnusabilityClaimEntity> = emptyList(),
    val customerCancellationPreview: CancellationBreakdown? = null,
    val providerCancellationPreview: CancellationBreakdown? = null,
    val evidenceDeadlineIso: String = "",
    val isWithinEvidenceWindow: Boolean = false,
    val actionError: String? = null,
    val isBusy: Boolean = false
)

data class ClaimFormUiState(
    val minutesLostText: String = "",
    val confirmedSpaceUnused: Boolean = false,
    val failureDescription: String = "",
    val evidenceUris: List<String> = emptyList(),
    val validationError: String? = null,
    val isSubmitting: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class BookingViewModel(
    private val bookingRepository: BookingRepository,
    private val bidRepository: BidRepository
) : ViewModel() {

    var operationalAuditLogger: ((
        category: String,
        permissionKey: String,
        actionTitle: String,
        actionDetails: String,
        targetName: String
    ) -> Unit)? = null

    private val _isOwnerView = MutableStateFlow(true)
    private val _selectedFilter = MutableStateFlow(BookingListFilter.ALL)
    private val _activeBookingId = MutableStateFlow<Long?>(null)
    private val _actionError = MutableStateFlow<String?>(null)
    private val _isBusy = MutableStateFlow(false)
    private val _claimForm = MutableStateFlow(ClaimFormUiState())

    val claimFormUiState: StateFlow<ClaimFormUiState> = _claimForm

    val bookingsListUiState: StateFlow<BookingsListUiState> = combine(
        bookingRepository.observeAllBookings(),
        _isOwnerView,
        _selectedFilter
    ) { allBookings, isOwnerView, filter ->
        val filtered = when (filter) {
            BookingListFilter.ALL -> allBookings
            BookingListFilter.RESERVED -> allBookings.filter {
                it.status == ConfirmedBookingStatus.RESERVED ||
                    it.status == ConfirmedBookingStatus.PAID
            }
            BookingListFilter.CANCELLED -> allBookings.filter {
                ConfirmedBookingStatus.isCancelledOrRefunded(it.status)
            }
            BookingListFilter.COMPLETED -> allBookings.filter {
                it.status == ConfirmedBookingStatus.COMPLETED
            }
        }

        BookingsListUiState(
            isOwnerView = isOwnerView,
            selectedFilter = filter,
            allBookings = allBookings,
            filteredBookings = filtered,
            activeBookingsCount = allBookings.count { ConfirmedBookingStatus.isActive(it.status) }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BookingsListUiState()
    )

    private val activeBookingFullFlow = _activeBookingId.flatMapLatest { id ->
        if (id == null) flowOf(null) else bookingRepository.observeBookingFullDetails(id)
    }

    val bookingDetailUiState: StateFlow<BookingDetailUiState> = combine(
        activeBookingFullFlow,
        _isOwnerView,
        _actionError,
        _isBusy
    ) { full, isOwnerView, error, isBusy ->
        val booking = full?.booking
        val todayIso = BookingPolicyEngine.todayIso()
        BookingDetailUiState(
            isOwnerView = isOwnerView,
            booking = booking,
            periodsSnapshot = booking?.let { BookingPolicyEngine.parsePeriodsSnapshot(it.agreedPeriodsJson) }.orEmpty(),
            lifecycleEvents = full?.lifecycleEvents?.sortedByDescending { it.timestamp }.orEmpty(),
            claims = full?.claims?.sortedByDescending { it.submittedAt }.orEmpty(),
            customerCancellationPreview = booking?.let { BookingPolicyEngine.calculateCustomerCancellation(it, todayIso) },
            providerCancellationPreview = booking?.let { BookingPolicyEngine.calculateProviderCancellation(it, todayIso) },
            evidenceDeadlineIso = booking?.let { BookingPolicyEngine.evidenceDeadlineIso(it.lastDateIso) }.orEmpty(),
            isWithinEvidenceWindow = booking?.let { BookingPolicyEngine.isWithinEvidenceWindow(it.lastDateIso, todayIso) } ?: false,
            actionError = error,
            isBusy = isBusy
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BookingDetailUiState()
    )

    fun openBookingsList(isOwnerView: Boolean) {
        _isOwnerView.value = isOwnerView
        _actionError.value = null
    }

    fun selectFilter(filter: BookingListFilter) {
        _selectedFilter.value = filter
    }

    fun openBooking(bookingId: Long, isOwnerView: Boolean) {
        _activeBookingId.value = bookingId
        _isOwnerView.value = isOwnerView
        _actionError.value = null
    }

    fun openBookingByProposalId(
        proposalId: Long,
        isOwnerView: Boolean,
        onFound: (Long) -> Unit,
        onNotFound: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val existing = bookingRepository.getBookingByProposalId(proposalId)
            if (existing != null) {
                openBooking(existing.id, isOwnerView)
                onFound(existing.id)
            } else {
                onNotFound()
            }
        }
    }

    fun clearActionError() {
        _actionError.value = null
    }

    /**
     * Owner confirms availability commitment at the refund-cutoff stage -> releases Stage 1 (50%) payout.
     */
    fun confirmProviderAvailabilityStage1(onDone: (String) -> Unit) {
        val booking = bookingDetailUiState.value.booking ?: return
        if (!booking.isPlatformPaymentsSnapshot || booking.status != ConfirmedBookingStatus.PAID) {
            _actionError.value = "Stage 1 payout release is only available for active Paid bookings."
            return
        }
        if (booking.payoutStage != PayoutStageStatus.PENDING_CUTOFF) {
            _actionError.value = "Stage 1 availability confirmation has already been completed."
            return
        }

        val now = System.currentTimeMillis()
        val stage1Amount = BookingPolicyEngine.stageHalfAmount(booking.totalAgreedAmount)
        _isBusy.value = true
        _actionError.value = null
        viewModelScope.launch {
            bookingRepository.updateBookingAndLogEvent(
                updatedBooking = booking.copy(
                    payoutStage = PayoutStageStatus.STAGE_1_RELEASED,
                    providerAvailabilityConfirmedAt = now,
                    stage1ReleasedAmount = stage1Amount,
                    updatedAt = now
                ),
                event = BookingLifecycleEventEntity(
                    bookingId = booking.id,
                    eventType = BookingLifecycleEventType.AVAILABILITY_CONFIRMED_STAGE_1,
                    actor = NegotiationActor.OWNER,
                    summary = "Provider confirmed availability at refund cutoff. Stage 1 payout (50% = ${booking.currency} ${formatAmount(stage1Amount)}) released; remaining 50% held until the 3-day post-function evidence window closes.",
                    providerPayoutAmount = stage1Amount,
                    timestamp = now
                )
            )
            _isBusy.value = false
            onDone("Stage 1 payout (${booking.currency} ${formatAmount(stage1Amount)}) released.")
        }
    }

    /**
     * Releases Stage 2 (remaining 50%) after the 3-day post-function evidence period elapses with no open claim,
     * transitioning the Paid booking to Completed.
     */
    fun releaseStage2AndCompleteBooking(onDone: (String) -> Unit) {
        val booking = bookingDetailUiState.value.booking ?: return
        if (!booking.isPlatformPaymentsSnapshot || booking.status != ConfirmedBookingStatus.PAID) {
            _actionError.value = "Stage 2 release requires an active Paid booking with no open unusability claim."
            return
        }
        if (booking.payoutStage != PayoutStageStatus.STAGE_1_RELEASED) {
            _actionError.value = "Complete Stage 1 availability confirmation before releasing the final 50%."
            return
        }

        val now = System.currentTimeMillis()
        val stage2Amount = BookingPolicyEngine.stageHalfAmount(booking.totalAgreedAmount)
        _isBusy.value = true
        _actionError.value = null
        viewModelScope.launch {
            bookingRepository.updateBookingAndLogEvent(
                updatedBooking = booking.copy(
                    status = ConfirmedBookingStatus.COMPLETED,
                    payoutStage = PayoutStageStatus.STAGE_2_RELEASED,
                    stage2ReleasedAmount = stage2Amount,
                    updatedAt = now
                ),
                event = BookingLifecycleEventEntity(
                    bookingId = booking.id,
                    eventType = BookingLifecycleEventType.STAGE_2_PAYOUT_RELEASED,
                    actor = NegotiationActor.OWNER,
                    summary = "3-day post-function evidence window closed with no qualifying claim. Remaining Stage 2 payout (50% = ${booking.currency} ${formatAmount(stage2Amount)}) released and booking marked Completed.",
                    providerPayoutAmount = stage2Amount,
                    timestamp = now
                )
            )
            _isBusy.value = false
            onDone("Final 50% payout released. Booking marked Completed.")
        }
    }

    fun markReservedCompleted(onDone: (String) -> Unit) {
        val booking = bookingDetailUiState.value.booking ?: return
        if (booking.status != ConfirmedBookingStatus.RESERVED) return
        val now = System.currentTimeMillis()
        _isBusy.value = true
        viewModelScope.launch {
            bookingRepository.updateBookingAndLogEvent(
                updatedBooking = booking.copy(
                    status = ConfirmedBookingStatus.COMPLETED,
                    updatedAt = now
                ),
                event = BookingLifecycleEventEntity(
                    bookingId = booking.id,
                    eventType = BookingLifecycleEventType.BOOKING_COMPLETED,
                    actor = NegotiationActor.OWNER,
                    summary = "Direct agreement reservation marked Completed.",
                    timestamp = now
                )
            )
            _isBusy.value = false
            operationalAuditLogger?.invoke(
                TeamActivityCategory.CONFIRMED_BOOKINGS,
                RolePermissionEngine.CB_MANAGE,
                "Marked Booking Completed",
                "Marked reservation \"${booking.activityName}\" at ${booking.spaceNameSnapshot} as Completed.",
                booking.activityName
            )
            onDone("Reservation marked Completed.")
        }
    }

    /**
     * Flow 5.3: Complete-booking voluntary cancellation by Customer.
     * Preserves immutable agreement snapshot & negotiation history; records cancellation separately
     * and frees the underlying schedule slots.
     */
    fun cancelBookingAsCustomer(reasonNote: String, onDone: (String) -> Unit) {
        val booking = bookingDetailUiState.value.booking ?: return
        if (!ConfirmedBookingStatus.isActive(booking.status)) {
            _actionError.value = "Only active reservations can be cancelled."
            return
        }

        val now = System.currentTimeMillis()
        _isBusy.value = true
        _actionError.value = null
        viewModelScope.launch {
            bookingRepository.updateBookingAndLogEvent(
                updatedBooking = booking.copy(
                    status = ConfirmedBookingStatus.CANCELLED_BY_CUSTOMER,
                    payoutStage = PayoutStageStatus.NOT_APPLICABLE,
                    updatedAt = now
                ),
                event = BookingLifecycleEventEntity(
                    bookingId = booking.id,
                    eventType = BookingLifecycleEventType.CUSTOMER_CANCELLED,
                    actor = NegotiationActor.CUSTOMER,
                    summary = "Reservation cancelled by customer. Schedule slots released back to available.",
                    reasonNote = reasonNote.trim(),
                    timestamp = now
                )
            )
            // Free schedule slots without altering negotiation history
            bidRepository.updateProposalStatus(booking.proposalId, BidProposalStatus.CANCELLED)
            _isBusy.value = false
            onDone("Reservation cancelled. Host notified and slots released.")
        }
    }

    /**
     * Provider-initiated cancellation of the complete reservation.
     */
    fun cancelBookingAsProvider(reasonNote: String, onDone: (String) -> Unit) {
        val booking = bookingDetailUiState.value.booking ?: return
        if (!ConfirmedBookingStatus.isActive(booking.status)) {
            _actionError.value = "Only active reservations can be cancelled."
            return
        }

        val now = System.currentTimeMillis()
        _isBusy.value = true
        _actionError.value = null
        viewModelScope.launch {
            bookingRepository.updateBookingAndLogEvent(
                updatedBooking = booking.copy(
                    status = ConfirmedBookingStatus.CANCELLED_BY_PROVIDER,
                    payoutStage = PayoutStageStatus.NOT_APPLICABLE,
                    updatedAt = now
                ),
                event = BookingLifecycleEventEntity(
                    bookingId = booking.id,
                    eventType = BookingLifecycleEventType.PROVIDER_CANCELLED,
                    actor = NegotiationActor.OWNER,
                    summary = "Reservation cancelled by host. Customer notified and schedule slots released.",
                    reasonNote = reasonNote.trim(),
                    timestamp = now
                )
            )
            // Free schedule slots without altering negotiation history
            bidRepository.updateProposalStatus(booking.proposalId, BidProposalStatus.CANCELLED)
            _isBusy.value = false
            operationalAuditLogger?.invoke(
                TeamActivityCategory.CONFIRMED_BOOKINGS,
                RolePermissionEngine.CB_MANAGE,
                "Cancelled Confirmed Booking",
                "Cancelled reservation \"${booking.activityName}\" at ${booking.spaceNameSnapshot}.",
                booking.activityName
            )
            onDone("Reservation cancelled by host. Customer notified.")
        }
    }

    // Flow 5.4: Space Unusability Claim & Evidence Submission

    fun initClaimForm() {
        _claimForm.value = ClaimFormUiState()
    }

    fun onClaimMinutesLostChange(value: String) {
        val cleaned = value.filter { it.isDigit() }
        _claimForm.value = _claimForm.value.copy(minutesLostText = cleaned, validationError = null)
    }

    fun onClaimSpaceUnusedChange(checked: Boolean) {
        _claimForm.value = _claimForm.value.copy(confirmedSpaceUnused = checked, validationError = null)
    }

    fun onClaimDescriptionChange(value: String) {
        _claimForm.value = _claimForm.value.copy(failureDescription = value, validationError = null)
    }

    fun addClaimEvidenceUri(uriString: String) {
        val current = _claimForm.value.evidenceUris
        if (uriString.isNotBlank() && uriString !in current && current.size < 6) {
            _claimForm.value = _claimForm.value.copy(evidenceUris = current + uriString)
        }
    }

    fun removeClaimEvidenceUri(uriString: String) {
        _claimForm.value = _claimForm.value.copy(
            evidenceUris = _claimForm.value.evidenceUris.filterNot { it == uriString }
        )
    }

    fun submitUnusabilityClaim(onSubmitted: (String) -> Unit) {
        val booking = bookingDetailUiState.value.booking ?: return
        val form = _claimForm.value
        val minutesLost = form.minutesLostText.toIntOrNull() ?: 0

        when (
            val validation = BookingPolicyEngine.evaluateUnusabilityClaim(
                booking = booking,
                minutesLost = minutesLost,
                confirmedSpaceUnused = form.confirmedSpaceUnused,
                providerFailureDescription = form.failureDescription
            )
        ) {
            is ClaimValidationResult.Invalid -> {
                _claimForm.value = form.copy(validationError = validation.message)
                return
            }
            is ClaimValidationResult.Valid -> {
                val now = System.currentTimeMillis()
                _claimForm.value = form.copy(isSubmitting = true, validationError = null)
                viewModelScope.launch {
                    val claim = UnusabilityClaimEntity(
                        bookingId = booking.id,
                        minutesLost = minutesLost,
                        lostPercentage = validation.lostPercentage,
                        confirmedSpaceUnused = true,
                        providerFailureDescription = form.failureDescription.trim(),
                        evidenceImageUrisJson = BookingPolicyEngine.serializeEvidenceUris(form.evidenceUris),
                        claimedRefundAmount = validation.fullRefundAmount,
                        status = UnusabilityClaimStatus.SUBMITTED,
                        submittedAt = now
                    )
                    bookingRepository.submitClaimAndUpdateBooking(
                        updatedBooking = booking.copy(
                            status = ConfirmedBookingStatus.CLAIM_UNDER_REVIEW,
                            payoutStage = PayoutStageStatus.STAGE_2_HELD_FOR_CLAIM,
                            updatedAt = now
                        ),
                        claim = claim,
                        event = BookingLifecycleEventEntity(
                            bookingId = booking.id,
                            eventType = BookingLifecycleEventType.UNUSABILITY_CLAIM_SUBMITTED,
                            actor = NegotiationActor.CUSTOMER,
                            summary = "Space unusability claim submitted (${String.format(Locale.US, "%.1f", validation.lostPercentage)}% booked time lost, space unused, ${form.evidenceUris.size} photo(s)). Stage 2 payout held pending 100% refund review (${booking.currency} ${formatAmount(validation.fullRefundAmount)}).",
                            customerRefundAmount = validation.fullRefundAmount,
                            reasonNote = form.failureDescription.trim(),
                            timestamp = now
                        )
                    )
                    _claimForm.value = ClaimFormUiState()
                    onSubmitted("Unusability claim submitted for 100% refund review.")
                }
            }
        }
    }

    /**
     * Allows Owner / Seller in prototype mode to acknowledge & approve a qualifying unusability claim,
     * completing the 100% refund lifecycle.
     */
    fun approveUnusabilityClaimAsOwner(claim: UnusabilityClaimEntity, onApproved: (String) -> Unit) {
        val booking = bookingDetailUiState.value.booking ?: return
        val now = System.currentTimeMillis()
        _isBusy.value = true
        viewModelScope.launch {
            bookingRepository.resolveClaimAndUpdateBooking(
                updatedBooking = booking.copy(
                    status = ConfirmedBookingStatus.REFUNDED_UNUSABLE,
                    payoutStage = PayoutStageStatus.CANCELLED_SETTLED,
                    updatedAt = now
                ),
                updatedClaim = claim.copy(status = UnusabilityClaimStatus.APPROVED_FULL_REFUND),
                event = BookingLifecycleEventEntity(
                    bookingId = booking.id,
                    eventType = BookingLifecycleEventType.UNUSABILITY_CLAIM_APPROVED,
                    actor = NegotiationActor.OWNER,
                    summary = "Provider-caused unusability claim approved. 100% full refund (${booking.currency} ${formatAmount(claim.claimedRefundAmount)}) issued to customer.",
                    customerRefundAmount = claim.claimedRefundAmount,
                    providerPayoutAmount = 0.0,
                    holdingCostAmount = 0.0,
                    timestamp = now
                )
            )
            bidRepository.updateProposalStatus(booking.proposalId, BidProposalStatus.CANCELLED)
            _isBusy.value = false
            onApproved("100% refund issued for approved unusability claim.")
        }
    }

    fun toggleBookingContactSharing(enabled: Boolean, onDone: (String) -> Unit = {}) {
        val state = bookingDetailUiState.value
        val booking = state.booking ?: return
        viewModelScope.launch {
            if (state.isOwnerView) {
                bookingRepository.updateOwnerContactSharingByProposal(booking.proposalId, enabled)
                bidRepository.updateOwnerContactSharing(booking.proposalId, enabled)
            } else {
                bookingRepository.updateCustomerContactSharingByProposal(booking.proposalId, enabled)
                bidRepository.updateCustomerContactSharing(booking.proposalId, enabled)
            }
            onDone(
                if (enabled) "Contact information sharing enabled."
                else "Contact information sharing disabled."
            )
        }
    }

    fun updateBookingContactDetails(
        name: String,
        email: String,
        phone: String,
        onDone: (String) -> Unit = {}
    ) {
        val state = bookingDetailUiState.value
        val booking = state.booking ?: return
        viewModelScope.launch {
            if (state.isOwnerView) {
                bookingRepository.updateOwnerContactDetailsByProposal(booking.proposalId, name, email, phone)
                bidRepository.updateOwnerContactDetails(booking.proposalId, name, email, phone)
            } else {
                bookingRepository.updateCustomerContactDetailsByProposal(booking.proposalId, name, email, phone)
                bidRepository.updateCustomerContactDetails(booking.proposalId, name, email, phone)
            }
            onDone("Personal contact information updated.")
        }
    }

    private fun formatAmount(value: Double): String = String.format(Locale.US, "%.2f", value)
}
