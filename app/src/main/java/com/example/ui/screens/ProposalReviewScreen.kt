package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.FactCheck
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.bidding.IncomingDecision
import com.example.data.bidding.NegotiationEngine
import com.example.data.bidding.StagedBlockResponse
import com.example.data.model.AddOnJsonCodec
import com.example.data.model.BidPeriodEntity
import com.example.data.model.BidProposalEntity
import com.example.data.model.BidProposalStatus
import com.example.data.model.PeriodPendingChangeType
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.components.ContactInformationSharingCard
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.ReadOnlyCustomQuestionAnswersCard
import com.example.ui.components.ReadOnlyPeriodAddOnsList
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.negotiation.NegotiationViewModel
import com.example.ui.negotiation.ProposalReviewUiState
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusNegotiation
import com.example.ui.theme.StatusNegotiationContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProposalReviewScreen(
    viewModel: NegotiationViewModel,
    onNavigateBack: () -> Unit,
    onOpenBlockHistory: (blockKey: String?, title: String) -> Unit,
    onOpenFinalReview: () -> Unit,
    onOpenConfirmedBooking: (proposalId: Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.reviewUiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showConfirmEndDialog by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val proposal = uiState.proposal

    BackHandler {
        onNavigateBack()
    }

    LaunchedEffect(proposal?.status, proposal?.gateExpiresAtMillis) {
        viewModel.refreshLifecycleTimers()
        if (proposal?.gateExpiresAtMillis != null &&
            (proposal.status == BidProposalStatus.ACCEPTED_AWAITING_PAYMENT ||
                proposal.status == BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT)
        ) {
            while (true) {
                nowMillis = System.currentTimeMillis()
                if (nowMillis >= proposal.gateExpiresAtMillis) {
                    viewModel.refreshLifecycleTimers()
                    break
                }
                delay(1_000L)
            }
        }
    }

    Scaffold(
        modifier = modifier.testTag("proposal_review_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = proposal?.activityName ?: "Proposal Review",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (uiState.isOwnerView) {
                                "OWNER / SELLER MODE • Version #${proposal?.currentVersion ?: 1}"
                            } else {
                                "CUSTOMER MODE • Version #${proposal?.currentVersion ?: 1}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.isOwnerView) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("proposal_review_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    // Icon-only full proposal timeline trigger
                    IconButton(
                        onClick = { onOpenBlockHistory(null, "Full Proposal History") },
                        modifier = Modifier.testTag("proposal_full_history_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "View full negotiation history"
                        )
                    }
                    HelpTooltipButton(
                        title = stringResource(R.string.help_proposal_review_title),
                        body = stringResource(R.string.help_proposal_review_body),
                        testTag = "proposal_review_help_btn"
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            if (proposal != null) {
                ProposalReviewBottomBar(
                    uiState = uiState,
                    proposal = proposal,
                    onRequestEndProposal = { showConfirmEndDialog = true },
                    onSubmitNegotiation = {
                        viewModel.submitNegotiationResponse { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    onOpenFinalReview = onOpenFinalReview
                )
            }
        }
    ) { innerPadding ->
        if (proposal == null) {
            return@Scaffold
        }

        val customAnswers = remember(proposal.customQuestionAnswersJson) {
            AddOnJsonCodec.parseQuestionAnswers(proposal.customQuestionAnswersJson)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Pattern 9: State-Morphing Top Status Header
            item {
                StateMorphingProposalHeader(
                    proposal = proposal,
                    isOwnerView = uiState.isOwnerView,
                    isMyTurn = uiState.isMyTurnToNegotiate,
                    nowMillis = nowMillis,
                    onOpenFinalReview = onOpenFinalReview
                )
            }

            if (BidProposalStatus.isConfirmedBooking(proposal.status)) {
                item {
                    Button(
                        onClick = { onOpenConfirmedBooking(proposal.id) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("proposal_open_confirmed_booking_btn")
                    ) {
                        Icon(imageVector = Icons.Default.EventAvailable, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Confirmed Booking Record")
                    }
                }
            }

            if (uiState.actionError != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusErrorContainer,
                        border = BorderStroke(1.dp, StatusError.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("proposal_review_error_banner")
                    ) {
                        Text(
                            text = uiState.actionError!!,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusError,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Negotiable Booking Period Blocks
            item {
                Text(
                    text = "BOOKING PERIODS (${uiState.periods.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            items(uiState.periods, key = { it.blockKey }) { period ->
                NegotiablePeriodCard(
                    period = period,
                    currency = proposal.currency,
                    canEditThisTurn = uiState.isMyTurnToNegotiate &&
                        proposal.status != BidProposalStatus.TERMS_AGREED,
                    canProposeRemove = uiState.periods.size > 1,
                    currentActor = uiState.currentActor,
                    staged = uiState.stagedByBlockKey[period.blockKey] ?: StagedBlockResponse(),
                    onIncomingDecision = { viewModel.stageIncomingDecision(period.blockKey, it) },
                    onAlterClick = { viewModel.openAlterationSheet(period) },
                    onToggleProposeRemove = { viewModel.stageProposeRemove(period.blockKey) },
                    onClearCounter = { viewModel.clearStagedCounter(period.blockKey) },
                    onViewHistory = {
                        onOpenBlockHistory(
                            period.blockKey,
                            "History • ${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)}"
                        )
                    }
                )
            }

            // Supporting Customer Information (Read-only per spec)
            item {
                SectionSurfaceCard(title = "INTENDED USE (SUPPORTING INFO)") {
                    Text(
                        text = "${proposal.activityName} (${proposal.activityType})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = proposal.plannedUseDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (proposal.expectedAttendees != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Expected attendees: ${proposal.expectedAttendees}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (proposal.setupEquipmentNotes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Setup / Equipment: ${proposal.setupEquipmentNotes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Current Total Offer",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${proposal.currency} ${String.format(Locale.US, "%.2f", proposal.totalOfferAmount)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Provider-Defined Additional Question Answers (Strictly Read-Only during Negotiation)
            if (customAnswers.isNotEmpty()) {
                item {
                    ReadOnlyCustomQuestionAnswersCard(answers = customAnswers)
                }
            }

            // Enable Contact Information Section & Toggle (Owner & Customer)
            item {
                val isOwner = uiState.isOwnerView
                ContactInformationSharingCard(
                    isOwnerView = isOwner,
                    mySharingEnabled = if (isOwner) proposal.ownerContactSharingEnabled else proposal.customerContactSharingEnabled,
                    otherPartySharingEnabled = if (isOwner) proposal.customerContactSharingEnabled else proposal.ownerContactSharingEnabled,
                    myName = if (isOwner) proposal.ownerContactName else proposal.bidderName,
                    myEmail = if (isOwner) proposal.ownerContactEmail else proposal.bidderEmail,
                    myPhone = if (isOwner) proposal.ownerContactPhone else proposal.bidderPhone,
                    otherPartyName = if (isOwner) proposal.bidderName else proposal.ownerContactName,
                    otherPartyEmail = if (isOwner) proposal.bidderEmail else proposal.ownerContactEmail,
                    otherPartyPhone = if (isOwner) proposal.bidderPhone else proposal.ownerContactPhone,
                    onToggleSharing = { enabled ->
                        viewModel.toggleContactSharing(enabled) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    onUpdateMyContact = { name, email, phone ->
                        viewModel.updateMyContactDetails(name, email, phone) { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    onFeedbackMessage = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    },
                    testTagPrefix = "proposal_contact"
                )
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Inline Alteration Bottom Sheet (DatePicker + Live Slot Chips + Offer Price)
    if (uiState.alterationDraft != null && proposal != null) {
        AlterPeriodBottomSheet(
            uiState = uiState,
            currency = proposal.currency,
            onDismiss = { viewModel.dismissAlterationSheet() },
            onDateSelected = { viewModel.updateAlterationDate(it) },
            onSlotTapped = { viewModel.onAlterationSlotTapped(it) },
            onOfferChanged = { viewModel.updateAlterationOffer(it) },
            onConfirmDraft = { viewModel.confirmAlterationDraft() }
        )
    }

    if (showConfirmEndDialog && proposal != null) {
        val isOwner = uiState.isOwnerView
        AlertDialog(
            onDismissRequest = { showConfirmEndDialog = false },
            title = {
                Text(
                    text = if (isOwner) "Reject Entire Proposal?" else "Cancel Entire Bid?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isOwner) {
                        "This rejects the complete proposal across all booking periods and notifies the customer."
                    } else {
                        "This withdraws your complete proposal across all booking periods."
                    }
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showConfirmEndDialog = false
                        if (isOwner) {
                            viewModel.rejectProposalAsOwner(onNavigateBack)
                        } else {
                            viewModel.cancelProposalAsCustomer(onNavigateBack)
                        }
                    },
                    modifier = Modifier.testTag("confirm_end_proposal_btn")
                ) {
                    Text(
                        text = if (isOwner) "Reject Bid" else "Cancel Bid",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmEndDialog = false }) {
                    Text("Keep Reviewing")
                }
            }
        )
    }
}

@Composable
private fun StateMorphingProposalHeader(
    proposal: BidProposalEntity,
    isOwnerView: Boolean,
    isMyTurn: Boolean,
    nowMillis: Long,
    onOpenFinalReview: () -> Unit
) {
    val (bg, fg, statusLabel) = proposalStatusStyle(proposal.status)
    val isGateOpen = proposal.status == BidProposalStatus.ACCEPTED_AWAITING_PAYMENT ||
        proposal.status == BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT
    val isConfirmed = BidProposalStatus.isConfirmedBooking(proposal.status)

    val borderColor = when {
        isConfirmed -> StatusActive
        isGateOpen -> StatusWarning
        BidProposalStatus.isActiveNegotiation(proposal.status) -> StatusNegotiation
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, borderColor.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("proposal_state_morphing_header")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusBadgePill(label = statusLabel, containerColor = bg, contentColor = fg)
                Text(
                    text = "Version #${proposal.currentVersion}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = proposal.spaceNameSnapshot,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )

            val guidance = when {
                proposal.status == BidProposalStatus.AUTO_REJECTED ||
                    proposal.status == BidProposalStatus.REJECTED ->
                    if (!isOwnerView) stringResource(R.string.bid_rejected_generic_message) else "This proposal has been rejected."
                proposal.status == BidProposalStatus.CANCELLED ->
                    "This proposal was cancelled by the customer."
                proposal.status == BidProposalStatus.PAID ->
                    "Confirmed booking (Paid). Terms are locked in read-only mode."
                proposal.status == BidProposalStatus.RESERVED ->
                    "Confirmed booking (Reserved via two-way agreement). Terms are locked in read-only mode."
                isGateOpen -> {
                    val remaining = formatRemainingGateCountdown(proposal.gateExpiresAtMillis, nowMillis)
                    if (isOwnerView) {
                        "Confirmation gate is open ($remaining). Waiting for customer action."
                    } else {
                        "Action required ($remaining): Review the agreed snapshot and complete confirmation."
                    }
                }
                proposal.status == BidProposalStatus.TERMS_AGREED -> {
                    if (isOwnerView) {
                        "All negotiation terms are mutually agreed. Proceed to Final Review to verify accuracy and open the confirmation gate."
                    } else {
                        "All negotiation terms are agreed. Waiting for the owner to verify Final Review and open the confirmation gate."
                    }
                }
                isMyTurn ->
                    "Your turn: Stage Accept/Reject on any proposed changes or propose counter-alterations, then submit your response."
                else ->
                    "Waiting for the other party to review Version #${proposal.currentVersion}."
            }

            Text(
                text = guidance,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isGateOpen && !isOwnerView) {
                Spacer(modifier = Modifier.height(4.dp))
                // Full-width button -> Icon + descriptive words
                Button(
                    onClick = onOpenFinalReview,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("customer_open_gate_review_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Timer,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Review & Press Agree",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun NegotiablePeriodCard(
    period: BidPeriodEntity,
    currency: String,
    canEditThisTurn: Boolean,
    canProposeRemove: Boolean,
    currentActor: String,
    staged: StagedBlockResponse,
    onIncomingDecision: (IncomingDecision) -> Unit,
    onAlterClick: () -> Unit,
    onToggleProposeRemove: () -> Unit,
    onClearCounter: () -> Unit,
    onViewHistory: () -> Unit
) {
    val hasIncoming = NegotiationEngine.hasIncomingPendingChange(period, currentActor)
    val hasMySentPending = period.pendingChangeType != PeriodPendingChangeType.NONE &&
        period.pendingProposedBy == currentActor

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (hasIncoming || staged.counterChangeType != PeriodPendingChangeType.NONE) 1.5.dp else 1.dp,
            color = if (hasIncoming || staged.counterChangeType != PeriodPendingChangeType.NONE) {
                StatusNegotiation.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("negotiable_period_card_${period.blockKey}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${period.startTime} – ${period.endTime} (${period.slotCount} ${if (period.slotCount == 1) "slot" else "slots"})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "$currency ${String.format(Locale.US, "%.2f", period.offerAmount)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            val attachedAddOns = remember(period.attachedAddOnsJson) {
                AddOnJsonCodec.parsePeriodAddOns(period.attachedAddOnsJson)
            }
            if (attachedAddOns.isNotEmpty()) {
                ReadOnlyPeriodAddOnsList(
                    addOns = attachedAddOns,
                    currency = currency
                )
            }

            // Incoming alteration/removal banner awaiting staged Accept or Reject
            if (hasIncoming) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusNegotiationContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val proposer = if (period.pendingProposedBy == "OWNER") "Owner" else "Customer"
                        if (period.pendingChangeType == PeriodPendingChangeType.REMOVE) {
                            Text(
                                text = "$proposer proposed removing this booking period",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = StatusNegotiation
                            )
                        } else {
                            Text(
                                text = "$proposer proposed alteration:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = StatusNegotiation
                            )
                            Text(
                                text = "${period.pendingDateIso ?: period.dateIso} • ${period.pendingStartTime ?: period.startTime}–${period.pendingEndTime ?: period.endTime} • $currency ${String.format(Locale.US, "%.2f", period.pendingOfferAmount ?: period.offerAmount)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        if (canEditThisTurn) {
                            // 1/2-width buttons -> Words ONLY
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val acceptSelected = staged.incomingDecision == IncomingDecision.ACCEPT
                                val rejectSelected = staged.incomingDecision == IncomingDecision.REJECT
                                Button(
                                    onClick = { onIncomingDecision(IncomingDecision.ACCEPT) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (acceptSelected) StatusActive else MaterialTheme.colorScheme.surface,
                                        contentColor = if (acceptSelected) MaterialTheme.colorScheme.onPrimary else StatusActive
                                    ),
                                    border = BorderStroke(1.dp, StatusActive),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("stage_accept_${period.blockKey}")
                                ) {
                                    Text(
                                        text = if (acceptSelected) "Accepted" else "Accept",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Button(
                                    onClick = { onIncomingDecision(IncomingDecision.REJECT) },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (rejectSelected) StatusError else MaterialTheme.colorScheme.surface,
                                        contentColor = if (rejectSelected) MaterialTheme.colorScheme.onError else StatusError
                                    ),
                                    border = BorderStroke(1.dp, StatusError),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("stage_reject_${period.blockKey}")
                                ) {
                                    Text(
                                        text = if (rejectSelected) "Rejected" else "Reject",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (hasMySentPending) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = StatusWarningContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (period.pendingChangeType == PeriodPendingChangeType.REMOVE) {
                            "Awaiting counterparty decision on your proposed removal."
                        } else {
                            "Your proposed alteration (${period.pendingDateIso} ${period.pendingStartTime}–${period.pendingEndTime} • $currency ${String.format(Locale.US, "%.2f", period.pendingOfferAmount ?: period.offerAmount)}) is awaiting review."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusWarning,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Local unsubmitted counter-draft indicator
            if (staged.counterChangeType != PeriodPendingChangeType.NONE) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (staged.counterChangeType == PeriodPendingChangeType.REMOVE) {
                                "Draft: Propose removing this period"
                            } else {
                                "Draft alteration: ${staged.counterDateIso} ${staged.counterStartTime}–${staged.counterEndTime} • $currency ${String.format(Locale.US, "%.2f", staged.counterOfferAmount ?: period.offerAmount)}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onClearCounter) {
                            Text("Undo")
                        }
                    }
                }
            }

            // Action row: 1/3 or 1/2-width buttons -> Text words ONLY
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onViewHistory,
                    contentPadding = PaddingValues(horizontal = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("view_history_btn_${period.blockKey}")
                ) {
                    Text("History", maxLines = 1, softWrap = false)
                }
                if (canEditThisTurn) {
                    OutlinedButton(
                        onClick = onAlterClick,
                        contentPadding = PaddingValues(horizontal = 6.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("alter_period_btn_${period.blockKey}")
                    ) {
                        Text("Alter", maxLines = 1, softWrap = false)
                    }
                    if (canProposeRemove) {
                        OutlinedButton(
                            onClick = onToggleProposeRemove,
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .testTag("remove_period_btn_${period.blockKey}")
                        ) {
                            Text(
                                text = if (staged.counterChangeType == PeriodPendingChangeType.REMOVE) "Keep" else "Remove",
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProposalReviewBottomBar(
    uiState: ProposalReviewUiState,
    proposal: BidProposalEntity,
    onRequestEndProposal: () -> Unit,
    onSubmitNegotiation: () -> Unit,
    onOpenFinalReview: () -> Unit
) {
    if (BidProposalStatus.isTerminalClosed(proposal.status) ||
        BidProposalStatus.isConfirmedBooking(proposal.status)
    ) {
        return
    }

    val isGateOpen = proposal.status == BidProposalStatus.ACCEPTED_AWAITING_PAYMENT ||
        proposal.status == BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT

    Surface(
        tonalElevation = 8.dp,
        shadowElevation = 8.dp,
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            when {
                proposal.status == BidProposalStatus.TERMS_AGREED && uiState.isOwnerView -> {
                    // Full-width primary button -> Icon + descriptive words
                    Button(
                        onClick = onOpenFinalReview,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("proceed_final_review_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.FactCheck,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Proceed to Final Review", fontWeight = FontWeight.Bold)
                    }
                }
                isGateOpen && !uiState.isOwnerView -> {
                    Button(
                        onClick = onOpenFinalReview,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("bottom_open_final_review_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Final Review & Confirm", fontWeight = FontWeight.Bold)
                    }
                }
                uiState.isMyTurnToNegotiate && proposal.status != BidProposalStatus.TERMS_AGREED -> {
                    // 1/2-width buttons -> Words ONLY
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onRequestEndProposal,
                            enabled = !uiState.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("end_proposal_btn")
                        ) {
                            Text(
                                text = if (uiState.isOwnerView) "Reject Bid" else "Cancel Bid",
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Button(
                            onClick = onSubmitNegotiation,
                            enabled = !uiState.isBusy,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("submit_negotiation_btn")
                        ) {
                            Text(
                                text = when {
                                    uiState.hasAnyStagedCounter -> "Send Alteration"
                                    uiState.isOwnerView -> "Accept Terms"
                                    else -> "Accept All"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                else -> {
                    // Waiting on counterparty: allow whole-proposal reject/cancel
                    OutlinedButton(
                        onClick = onRequestEndProposal,
                        enabled = !uiState.isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("waiting_end_proposal_btn")
                    ) {
                        Text(
                            text = if (uiState.isOwnerView) "Reject Entire Proposal" else "Cancel Entire Bid",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AlterPeriodBottomSheet(
    uiState: ProposalReviewUiState,
    currency: String,
    onDismiss: () -> Unit,
    onDateSelected: (String) -> Unit,
    onSlotTapped: (String) -> Unit,
    onOfferChanged: (String) -> Unit,
    onConfirmDraft: () -> Unit
) {
    val draft = uiState.alterationDraft ?: return
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showDatePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Propose Period Alteration",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { showDatePicker = true }
                    .testTag("alter_date_picker_trigger")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Proposed Date",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = ScheduleSlotCalculator.formatFullDateDisplay(draft.dateIso),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = "Pick date",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (uiState.alterationAvailableSlots.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = uiState.alterationDateBlockedReason
                            ?: "No available time slots on this date. Pick another date.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Text(
                    text = "Tap time slots to toggle on or off:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.alterationAvailableSlots.forEach { slot ->
                        val isSelected = slot.startTime in draft.selectedSlotStartTimes
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSlotTapped(slot.startTime) },
                            label = {
                                Text(
                                    text = "${slot.startTime}–${slot.endTime}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            leadingIcon = null,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("alter_slot_chip_${slot.startTime}")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = draft.offerText,
                onValueChange = onOfferChanged,
                label = { Text("Proposed Period Offer ($currency)") },
                prefix = { Text("$currency ") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("alter_offer_input")
            )

            if (draft.error != null) {
                Text(
                    text = draft.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // 1/2-width buttons -> Words ONLY
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = onConfirmDraft,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("stage_alteration_confirm_btn")
                ) {
                    Text("Stage Change")
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }
                            onDateSelected(fmt.format(Date(millis)))
                        }
                        showDatePicker = false
                    }
                ) {
                    Text(stringResource(R.string.picker_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.picker_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
