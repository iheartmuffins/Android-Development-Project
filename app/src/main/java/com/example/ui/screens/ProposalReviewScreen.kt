package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.bidding.IncomingDecision
import com.example.data.bidding.StagedBlockResponse
import com.example.data.model.AddOnJsonCodec
import com.example.data.model.BidPeriodEntity
import com.example.data.model.BidProposalEntity
import com.example.data.model.BidProposalStatus
import com.example.data.model.NegotiationChangeJsonCodec
import com.example.data.model.NegotiationChangeKeys
import com.example.data.model.PeriodAddOnChangeType
import com.example.data.model.PeriodPendingChangeType
import com.example.data.model.CustomQuestionAnswerSnapshot
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.components.ContactInformationSharingCard
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.NegotiablePeriodCard
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.negotiation.NegotiationViewModel
import com.example.ui.negotiation.ProposalReviewUiState
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusNegotiation
import com.example.ui.theme.StatusWarning
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProposalReviewScreen(
    viewModel: NegotiationViewModel,
    onNavigateBack: () -> Unit,
    onOpenBlockHistory: (blockKey: String?, title: String) -> Unit,
    onOpenAlterPeriod: () -> Unit,
    onOpenFinalReview: () -> Unit,
    onOpenConfirmedBooking: (proposalId: Long) -> Unit = {},
    canManageBids: Boolean = true,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.reviewUiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showConfirmEndDialog by remember { mutableStateOf(false) }
    var supportingInfoExpanded by remember { mutableStateOf(false) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val proposal = uiState.proposal
    val canActOnBids = !uiState.isOwnerView || canManageBids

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
            if (proposal != null && canActOnBids) {
                ProposalReviewBottomBar(
                    uiState = uiState,
                    proposal = proposal,
                    onRequestEndProposal = { showConfirmEndDialog = true },
                    onSubmitNegotiation = {
                        viewModel.submitNegotiationResponse { msg ->
                            scope.launch { snackbarHostState.showSnackbar(msg) }
                        }
                    },
                    onReopenNegotiation = {
                        viewModel.reopenNegotiationFromTermsAgreed { msg ->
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
        val activePeriodsCount = remember(uiState.periods) {
            uiState.periods.count { !it.isDirectlyRemoved }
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
                    isMyTurn = canActOnBids && uiState.isMyTurnToNegotiate,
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
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("proposal_review_error_banner")
                    ) {
                        Text(
                            text = uiState.actionError!!,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Negotiable Booking Period Blocks
            item {
                Text(
                    text = "BOOKING PERIODS ($activePeriodsCount)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            items(uiState.periods, key = { it.blockKey }) { period ->
                NegotiablePeriodCard(
                    period = period,
                    spaceName = proposal.spaceNameSnapshot,
                    currency = proposal.currency,
                    canEditThisTurn = canActOnBids && uiState.isMyTurnToNegotiate &&
                        proposal.status != BidProposalStatus.TERMS_AGREED,
                    isInitialReview = uiState.isInitialPendingReview,
                    canProposeRemove = activePeriodsCount > 1,
                    currentActor = uiState.currentActor,
                    staged = uiState.stagedByBlockKey[period.blockKey] ?: StagedBlockResponse(),
                    onToggleInitialDecision = { decision ->
                        viewModel.toggleInitialPeriodDecision(period.blockKey, decision)
                    },
                    onToggleItemDecision = { itemKey, decision ->
                        viewModel.toggleIncomingItemDecision(period.blockKey, itemKey, decision)
                    },
                    onToggleBulkDecision = { decision, keys ->
                        viewModel.toggleBulkIncomingDecision(period.blockKey, decision, keys)
                    },
                    onEditClick = { focusedItemKey ->
                        viewModel.openAlterationSheet(period, focusedItemKey)
                        onOpenAlterPeriod()
                    },
                    onUndoCounterItem = { itemKey ->
                        viewModel.undoStagedCounterItem(period.blockKey, itemKey)
                    },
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

            // Collapsible Supporting Customer Information (Read-only)
            item {
                CollapsibleSupportingInfoCard(
                    proposal = proposal,
                    customAnswers = customAnswers,
                    expanded = supportingInfoExpanded,
                    onToggleExpanded = { supportingInfoExpanded = !supportingInfoExpanded }
                )
            }

            // Itemized Price Breakdown / Ledger showing exact source of every dollar
            item {
                ProposalPriceLedgerCard(
                    proposal = proposal,
                    periods = uiState.periods,
                    stagedByBlockKey = uiState.stagedByBlockKey
                )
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

    if (showConfirmEndDialog && proposal != null) {
        val isOwner = uiState.isOwnerView
        AlertDialog(
            onDismissRequest = { showConfirmEndDialog = false },
            title = {
                Text(
                    text = if (isOwner) "Reject Entire Bid?" else "Cancel Entire Bid?",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = if (isOwner) {
                        "This rejects the complete bid across all booking periods and notifies the customer."
                    } else {
                        "This withdraws your complete bid across all booking periods."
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
private fun CollapsibleSupportingInfoCard(
    proposal: BidProposalEntity,
    customAnswers: List<CustomQuestionAnswerSnapshot>,
    expanded: Boolean,
    onToggleExpanded: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("supporting_info_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onToggleExpanded)
                    .padding(16.dp)
                    .testTag("supporting_info_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "INTENDED USE (SUPPORTING INFO)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${proposal.activityName} (${proposal.activityType})",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse supporting info" else "Expand supporting info",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = proposal.plannedUseDescription,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (proposal.expectedAttendees != null) {
                        Text(
                            text = "Expected attendees: ${proposal.expectedAttendees}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (proposal.setupEquipmentNotes.isNotBlank()) {
                        Text(
                            text = "Setup / Equipment: ${proposal.setupEquipmentNotes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (customAnswers.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Text(
                            text = "ADDITIONAL QUESTIONS",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        customAnswers.forEach { qa ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = qa.questionText,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = qa.formattedAnswer(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Itemized Price Breakdown / Ledger showing exact source of every dollar across
 * all booking periods (Main Space + each attached Additional Event Space, Facility, & Service)
 * plus Current Total Offer and Proposed Total when edits are active.
 */
@Composable
private fun ProposalPriceLedgerCard(
    proposal: BidProposalEntity,
    periods: List<BidPeriodEntity>,
    stagedByBlockKey: Map<String, StagedBlockResponse>
) {
    val currency = proposal.currency

    // Calculate current active total and proposed total (including pending/staged price adjustments)
    var computedCurrentTotal = 0.0
    var computedProposedTotal = 0.0
    var hasAnyPriceAdjustment = false

    periods.forEach { period ->
        if (!period.isDirectlyRemoved) {
            val staged = stagedByBlockKey[period.blockKey]
            val attachedAddOns = AddOnJsonCodec.parsePeriodAddOns(period.attachedAddOnsJson)
            val pendingAddOnsByKey = NegotiationChangeJsonCodec
                .parsePendingAddOnChanges(period.pendingAddOnChangesJson)
                .associateBy { it.addOnKey }
            val stagedAddOnsByKey = staged?.counterAddOnChanges
                ?.associateBy { it.addOnKey }
                .orEmpty()

            computedCurrentTotal += period.offerAmount
            attachedAddOns.forEach { computedCurrentTotal += it.offerAmount }

            val periodBeingRemoved = staged?.counterChangeType == PeriodPendingChangeType.REMOVE ||
                staged?.initialDecision == IncomingDecision.REJECT ||
                period.pendingChangeType == PeriodPendingChangeType.REMOVE
            if (periodBeingRemoved) {
                hasAnyPriceAdjustment = true
            } else {
                val effectiveMain = staged?.counterOfferAmount ?: period.pendingOfferAmount ?: period.offerAmount
                if (abs(effectiveMain - period.offerAmount) > 0.005) {
                    hasAnyPriceAdjustment = true
                }
                computedProposedTotal += effectiveMain

                attachedAddOns.forEach { addOn ->
                    val key = NegotiationChangeKeys.addOnIdentityKey(addOn.addOnType, addOn.targetId)
                    val stagedAddOn = stagedAddOnsByKey[key]
                    val pendingAddOn = pendingAddOnsByKey[key]
                    val isRemoved = stagedAddOn?.changeType == PeriodAddOnChangeType.REMOVE ||
                        (stagedAddOn == null && pendingAddOn?.changeType == PeriodAddOnChangeType.REMOVE)
                    if (isRemoved) {
                        hasAnyPriceAdjustment = true
                    } else {
                        val effectiveAddOn = stagedAddOn?.proposedOfferAmount
                            ?: pendingAddOn?.proposedOfferAmount
                            ?: addOn.offerAmount
                        if (abs(effectiveAddOn - addOn.offerAmount) > 0.005) {
                            hasAnyPriceAdjustment = true
                        }
                        computedProposedTotal += effectiveAddOn
                    }
                }

                // Include newly proposed additions (staged overrides pending for the same addOnKey)
                val attachedKeys = attachedAddOns
                    .map { NegotiationChangeKeys.addOnIdentityKey(it.addOnType, it.targetId) }
                    .toSet()
                val mergedAdditions = linkedMapOf<String, Double>()
                pendingAddOnsByKey.values
                    .filter { it.changeType == PeriodAddOnChangeType.ADD && it.addOnKey !in attachedKeys }
                    .forEach { add -> mergedAdditions[add.addOnKey] = add.proposedOfferAmount ?: 0.0 }
                stagedAddOnsByKey.values
                    .filter { it.changeType == PeriodAddOnChangeType.ADD && it.addOnKey !in attachedKeys }
                    .forEach { add -> mergedAdditions[add.addOnKey] = add.proposedOfferAmount ?: 0.0 }
                if (mergedAdditions.isNotEmpty()) {
                    hasAnyPriceAdjustment = true
                    mergedAdditions.values.forEach { computedProposedTotal += it }
                }
            }
        }
    }

    SectionSurfaceCard(
        title = "PRICE BREAKDOWN (LEDGER)",
        modifier = Modifier.testTag("proposal_price_ledger_card")
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            periods.forEachIndexed { index, period ->
                val attachedAddOns = remember(period.attachedAddOnsJson) {
                    AddOnJsonCodec.parsePeriodAddOns(period.attachedAddOnsJson)
                }

                if (index > 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} • ${period.startTime}–${period.endTime}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (period.isDirectlyRemoved) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        textDecoration = if (period.isDirectlyRemoved) TextDecoration.LineThrough else TextDecoration.None
                    )

                    if (period.isDirectlyRemoved) {
                        LedgerLineRow(
                            label = "Removed period",
                            amountText = "$currency 0.00",
                            muted = true
                        )
                    } else {
                        LedgerLineRow(
                            label = "${proposal.spaceNameSnapshot} (Main Space)",
                            amountText = "$currency ${String.format(Locale.US, "%.2f", period.offerAmount)}"
                        )
                        attachedAddOns.forEach { addOn ->
                            val amountLabel = if (addOn.offerAmount <= 0.005) {
                                "Included"
                            } else {
                                "$currency ${String.format(Locale.US, "%.2f", addOn.offerAmount)}"
                            }
                            LedgerLineRow(
                                label = "${addOn.nameSnapshot} (${addOn.categoryLabel})",
                                amountText = amountLabel
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Current Total Offer",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "$currency ${String.format(Locale.US, "%.2f", computedCurrentTotal)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (hasAnyPriceAdjustment && abs(computedProposedTotal - computedCurrentTotal) > 0.005) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Proposed Total (with edits)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "$currency ${String.format(Locale.US, "%.2f", computedProposedTotal)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = StatusNegotiation
                    )
                }
            }
        }
    }
}

@Composable
private fun LedgerLineRow(
    label: String,
    amountText: String,
    muted: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.68f)
        )
        Text(
            text = amountText,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.32f)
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
                        "All negotiation terms are mutually agreed. Proceed to Final Review to verify accuracy, or tap Back to Edit to adjust terms first."
                    } else {
                        "All negotiation terms are agreed. Waiting for the owner to verify Final Review and open the confirmation gate."
                    }
                }
                isMyTurn ->
                    "Your turn: Toggle Accept (✓), Reject (✕), or Edit on each proposed change, then send your response."
                else ->
                    "Waiting for the other party to review Version #${proposal.currentVersion}. Edits are locked until they respond."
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
private fun ProposalReviewBottomBar(
    uiState: ProposalReviewUiState,
    proposal: BidProposalEntity,
    onRequestEndProposal: () -> Unit,
    onSubmitNegotiation: () -> Unit,
    onReopenNegotiation: () -> Unit,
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
                    // 1/2-width paired buttons -> Words ONLY
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onReopenNegotiation,
                            enabled = !uiState.isBusy,
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(0.44f)
                                .height(48.dp)
                                .testTag("reopen_negotiation_btn")
                        ) {
                            Text(
                                text = "Back to Edit",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = onOpenFinalReview,
                            enabled = !uiState.isBusy,
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(0.56f)
                                .height(48.dp)
                                .testTag("proceed_final_review_btn")
                        ) {
                            Text(
                                text = "Final Review",
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
                    if (uiState.allInitialPeriodsRejected) {
                        // Full-width button when every Version #1 period is rejected -> Icon + descriptive words
                        Button(
                            onClick = onRequestEndProposal,
                            enabled = !uiState.isBusy,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("submit_negotiation_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Reject Entire Bid",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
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
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Button(
                                onClick = onSubmitNegotiation,
                                enabled = !uiState.isBusy && uiState.canSubmitPrimaryAction,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("submit_negotiation_btn")
                            ) {
                                Text(
                                    text = if (uiState.isSendProposalMode) {
                                        "Send Proposal"
                                    } else {
                                        "Accept Terms"
                                    },
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
                else -> {
                    // Turn-locked mid-review: waiting on counterparty (only full bid cancel/reject allowed)
                    OutlinedButton(
                        onClick = onRequestEndProposal,
                        enabled = !uiState.isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("waiting_end_proposal_btn")
                    ) {
                        Text(
                            text = if (uiState.isOwnerView) "Reject Entire Bid" else "Cancel Entire Bid",
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
