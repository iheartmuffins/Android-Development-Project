package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.AddOnJsonCodec
import com.example.data.model.BidProposalStatus
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.components.ContactInformationSharingCard
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.ReadOnlyCustomQuestionAnswersCard
import com.example.ui.components.ReadOnlyPeriodAddOnsList
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.negotiation.NegotiationViewModel
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FinalReviewScreen(
    viewModel: NegotiationViewModel,
    onNavigateBack: () -> Unit,
    onGateActionCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.reviewUiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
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
        modifier = modifier.testTag("final_review_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Final Review (v${proposal?.currentVersion ?: 1})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (uiState.isOwnerView) {
                                "OWNER / SELLER MODE • Accuracy Check"
                            } else {
                                "CUSTOMER MODE • Accuracy Check & Confirm"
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
                        modifier = Modifier.testTag("final_review_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to negotiation"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_final_review_title),
                        body = stringResource(R.string.help_final_review_body),
                        testTag = "final_review_help_btn"
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            if (proposal != null) {
                val canOwnerOpenGate = uiState.isOwnerView && proposal.status == BidProposalStatus.TERMS_AGREED
                val canCustomerAgree = !uiState.isOwnerView &&
                    (proposal.status == BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT ||
                        proposal.status == BidProposalStatus.ACCEPTED_AWAITING_PAYMENT)

                if (canOwnerOpenGate || canCustomerAgree) {
                    Surface(
                        tonalElevation = 8.dp,
                        shadowElevation = 8.dp,
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        // Paired bottom actions -> Words ONLY (no icons inside multi-button rows)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = onNavigateBack,
                                enabled = !uiState.isBusy,
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(0.32f)
                                    .height(48.dp)
                                    .testTag("final_review_bottom_back_btn")
                            ) {
                                Text(
                                    text = "Back",
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            when {
                                canOwnerOpenGate -> {
                                    Button(
                                        onClick = {
                                            viewModel.openConfirmationGate { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                                onGateActionCompleted()
                                            }
                                        },
                                        enabled = !uiState.isBusy,
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier
                                            .weight(0.68f)
                                            .height(48.dp)
                                            .testTag("owner_open_gate_btn")
                                    ) {
                                        Text(
                                            text = "Send Agreement Invitation",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                canCustomerAgree -> {
                                    Button(
                                        onClick = {
                                            viewModel.completeCustomerGateConfirmation { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                                onGateActionCompleted()
                                            }
                                        },
                                        enabled = !uiState.isBusy,
                                        contentPadding = PaddingValues(horizontal = 10.dp),
                                        modifier = Modifier
                                            .weight(0.68f)
                                            .height(48.dp)
                                            .testTag("customer_agree_confirm_btn")
                                    ) {
                                        Text(
                                            text = "Agree & Confirm",
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        if (proposal == null) return@Scaffold

        val isGateOpen = proposal.status == BidProposalStatus.ACCEPTED_AWAITING_PAYMENT ||
            proposal.status == BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT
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
            // Read-Only Accuracy Check Banner
            item {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.5.dp,
                        if (isGateOpen) StatusWarning.copy(alpha = 0.7f) else StatusActive.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val (bg, fg, label) = proposalStatusStyle(proposal.status)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusBadgePill(label = label, containerColor = bg, contentColor = fg)
                            if (isGateOpen) {
                                Text(
                                    text = formatRemainingGateCountdown(proposal.gateExpiresAtMillis, nowMillis),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = StatusWarning
                                )
                            }
                        }
                        Text(
                            text = "Read-Only Final Snapshot (Version #${proposal.currentVersion})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Check every agreed date, time slot, and offer below. If anything needs updating, go back to Negotiation to submit a new version.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                            .testTag("final_review_error_banner")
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

            // Agreed Booking Periods Snapshot
            item {
                val activePeriods = remember(uiState.periods) {
                    uiState.periods.filter { !it.isDirectlyRemoved }
                }
                SectionSurfaceCard(title = "AGREED BOOKING PERIODS (${activePeriods.size})") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        activePeriods.forEach { period ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${period.startTime} – ${period.endTime} (${period.slotCount} ${if (period.slotCount == 1) "slot" else "slots"})",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = "${proposal.currency} ${String.format(Locale.US, "%.2f", period.offerAmount)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            val attachedAddOns = remember(period.attachedAddOnsJson) {
                                AddOnJsonCodec.parsePeriodAddOns(period.attachedAddOnsJson)
                            }
                            if (attachedAddOns.isNotEmpty()) {
                                ReadOnlyPeriodAddOnsList(
                                    addOns = attachedAddOns,
                                    currency = proposal.currency
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Agreed Total",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${proposal.currency} ${String.format(Locale.US, "%.2f", proposal.totalOfferAmount)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // Venue & Event Summary
            item {
                SectionSurfaceCard(title = "EVENT & VENUE SUMMARY") {
                    Text(
                        text = proposal.spaceNameSnapshot,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${proposal.activityName} • ${proposal.activityType}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = proposal.plannedUseDescription,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (proposal.expectedAttendees != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Expected attendees: ${proposal.expectedAttendees}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (proposal.setupEquipmentNotes.isNotBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Setup notes: ${proposal.setupEquipmentNotes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Provider-Defined Additional Questions Snapshot (Read-Only)
            if (customAnswers.isNotEmpty()) {
                item {
                    ReadOnlyCustomQuestionAnswersCard(answers = customAnswers)
                }
            }

            // Confirmation Path (Reservations-Only v1)
            item {
                SectionSurfaceCard(title = "RESERVATION CONFIRMATION") {
                    Text(
                        text = "Two-Way Mutual Agreement",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• Reservations are finalized when the host sends the agreement invitation and the customer presses Agree.\n• While the invitation is open (${proposal.paymentGateTimerMinutesSnapshot} min hold), selected slots are exclusively held for this booking.\n• Settlement is arranged directly between host and customer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Contact Information Sharing Status (Read-Only Snapshot)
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
                    readOnly = true,
                    onFeedbackMessage = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    },
                    testTagPrefix = "final_review_contact"
                )
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
