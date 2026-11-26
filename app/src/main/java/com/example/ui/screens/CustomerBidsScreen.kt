package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.BidProposalStatus
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.EventSpaceEntity
import com.example.data.model.NegotiationActor
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.components.BidSummaryCard
import com.example.ui.components.HelpTooltipButton
import com.example.ui.customer.CustomerBiddingViewModel
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomerBidsScreen(
    viewModel: CustomerBiddingViewModel,
    onNavigateBack: () -> Unit,
    onOpenProposal: (Long) -> Unit = {},
    embeddedInShell: Boolean = false,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.customerBidsUiState.collectAsStateWithLifecycle()

    if (!embeddedInShell) {
        BackHandler {
            onNavigateBack()
        }
    }

    // Automatically resolve any 2-minute private-minimum auto-rejections while viewing My Bids
    LaunchedEffect(uiState.hasPendingAutoRejectTimers) {
        viewModel.refreshDueAutoRejections()
        while (uiState.hasPendingAutoRejectTimers) {
            delay(5_000L)
            viewModel.refreshDueAutoRejections()
        }
    }

    val bodyContent: @Composable (Modifier) -> Unit = { contentModifier ->
        if (uiState.proposals.isEmpty()) {
            Column(
                modifier = contentModifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "No bids submitted yet",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Explore active event spaces in the marketplace and submit a multi-period booking proposal.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(20.dp))
                // Full-width button -> Icon + descriptive words
                Button(
                    onClick = onNavigateBack,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("customer_bids_browse_btn")
                ) {
                    Icon(imageVector = Icons.Default.Storefront, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_browse_spaces))
                }
            }
        } else {
            LazyColumn(
                modifier = contentModifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .then(if (embeddedInShell) Modifier else Modifier.navigationBarsPadding()),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(
                    items = uiState.proposals,
                    key = { it.proposal.id }
                ) { item ->
                    CustomerBidProposalCard(
                        item = item,
                        space = uiState.spacesById[item.proposal.spaceId],
                        onClick = { onOpenProposal(item.proposal.id) }
                    )
                }
            }
        }
    }

    if (embeddedInShell) {
        bodyContent(modifier.testTag("customer_bids_screen"))
    } else {
        Scaffold(
            modifier = modifier.testTag("customer_bids_screen"),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "My Bids",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "CUSTOMER MODE • Submitted Proposals",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("customer_bids_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to marketplace"
                            )
                        }
                    },
                    actions = {
                        HelpTooltipButton(
                            title = stringResource(R.string.help_customer_bids_title),
                            body = stringResource(R.string.help_customer_bids_body),
                            testTag = "customer_bids_help_btn"
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        ) { innerPadding ->
            bodyContent(Modifier.padding(innerPadding))
        }
    }
}

@Composable
private fun CustomerBidProposalCard(
    item: BidProposalWithPeriods,
    space: EventSpaceEntity?,
    onClick: () -> Unit
) {
    val proposal = item.proposal
    val isRejected = proposal.status == BidProposalStatus.AUTO_REJECTED ||
        proposal.status == BidProposalStatus.REJECTED
    val needsCustomerAction =
        (proposal.status == BidProposalStatus.COUNTER_BY_OWNER && proposal.awaitingParty == NegotiationActor.CUSTOMER) ||
            proposal.status == BidProposalStatus.ACCEPTED_AWAITING_PAYMENT ||
            proposal.status == BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT

    val (statusBg, statusFg, statusLabel) = proposalStatusStyle(proposal.status)

    val coverImageUri = space?.allImageUris()?.firstOrNull()
        ?: proposal.spaceCoverImageUriSnapshot
    val spaceType = space?.spaceType ?: proposal.spaceTypeSnapshot

    val firstPeriod = item.periods.minByOrNull { it.dateIso }
    val dateDisplay = if (firstPeriod != null) {
        val extra = if (item.periods.size > 1) " +${item.periods.size - 1} more" else ""
        "${ScheduleSlotCalculator.formatFullDateDisplay(firstPeriod.dateIso)}$extra"
    } else {
        "No dates"
    }

    val totalMinutes = ScheduleSlotCalculator.calculateTotalProposalMinutes(item.periods)
    val totalHoursDisplay = ScheduleSlotCalculator.formatHoursLabel(totalMinutes)

    val alertText = when {
        isRejected -> stringResource(R.string.bid_rejected_generic_message)
        needsCustomerAction -> when (proposal.status) {
            BidProposalStatus.ACCEPTED_AWAITING_PAYMENT ->
                "Action needed: Tap to review final terms and complete payment before timer expires."
            BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT ->
                "Action needed: Tap to review final terms and confirm reservation agreement."
            else ->
                "Action needed: Owner sent counter-alterations. Tap to review and respond."
        }
        else -> null
    }

    BidSummaryCard(
        venueName = proposal.spaceNameSnapshot,
        venueCoverImageUri = coverImageUri,
        venueSpaceType = spaceType,
        bidderName = proposal.bidderName,
        dateDisplay = dateDisplay,
        totalHoursDisplay = "$totalHoursDisplay total",
        currency = proposal.currency,
        totalPrice = proposal.totalOfferAmount,
        statusLabel = statusLabel,
        statusContainerColor = statusBg,
        statusContentColor = statusFg,
        highlightBorderColor = if (needsCustomerAction) MaterialTheme.colorScheme.primary else null,
        alertBannerText = alertText,
        alertBannerContainerColor = if (isRejected) StatusErrorContainer else StatusWarningContainer,
        alertBannerContentColor = if (isRejected) StatusError else StatusWarning,
        onClick = onClick,
        cardTestTag = "customer_bid_card_${proposal.id}"
    )
}
