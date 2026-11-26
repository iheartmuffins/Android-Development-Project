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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.components.BidSummaryCard
import com.example.ui.components.HelpTooltipButton
import com.example.ui.negotiation.NegotiationViewModel
import com.example.ui.negotiation.OwnerBidFilter
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusNegotiation
import com.example.ui.theme.StatusNegotiationContainer
import com.example.ui.theme.StatusUpcoming
import com.example.ui.theme.StatusUpcomingContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import java.util.Locale

fun proposalStatusStyle(status: String): Triple<Color, Color, String> {
    return when (status) {
        BidProposalStatus.PENDING_REVIEW -> Triple(StatusNegotiationContainer, StatusNegotiation, "Pending Review")
        BidProposalStatus.COUNTER_BY_OWNER -> Triple(StatusUpcomingContainer, StatusUpcoming, "Countered by Owner")
        BidProposalStatus.COUNTER_BY_CUSTOMER -> Triple(StatusNegotiationContainer, StatusNegotiation, "Countered by Customer")
        BidProposalStatus.TERMS_AGREED -> Triple(StatusActiveContainer, StatusActive, "Terms Agreed")
        BidProposalStatus.ACCEPTED_AWAITING_PAYMENT -> Triple(StatusWarningContainer, StatusWarning, "Awaiting Payment")
        BidProposalStatus.ACCEPTED_AWAITING_AGREEMENT -> Triple(StatusUpcomingContainer, StatusUpcoming, "Awaiting Agreement")
        BidProposalStatus.PAID -> Triple(StatusActiveContainer, StatusActive, "Paid")
        BidProposalStatus.RESERVED -> Triple(StatusActiveContainer, StatusActive, "Reserved")
        BidProposalStatus.REJECTED,
        BidProposalStatus.AUTO_REJECTED -> Triple(StatusErrorContainer, StatusError, "Rejected")
        BidProposalStatus.CANCELLED -> Triple(StatusDisabledContainer, StatusDisabled, "Cancelled")
        else -> Triple(StatusNegotiationContainer, StatusNegotiation, status)
    }
}

fun formatRemainingGateCountdown(expiresAtMillis: Long?, nowMillis: Long): String {
    if (expiresAtMillis == null) return "Active"
    val diff = (expiresAtMillis - nowMillis).coerceAtLeast(0L)
    if (diff == 0L) return "Expired"
    val totalSeconds = diff / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%02dm %02ds left", minutes, seconds)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerBidsListScreen(
    viewModel: NegotiationViewModel,
    onNavigateBack: () -> Unit,
    onOpenProposal: (Long) -> Unit,
    embeddedInShell: Boolean = false,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.ownerBidsListUiState.collectAsStateWithLifecycle()

    if (!embeddedInShell) {
        BackHandler {
            onNavigateBack()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshLifecycleTimers()
    }

    val contentBody: @Composable (Modifier) -> Unit = { contentModifier ->
        Column(
            modifier = contentModifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            Surface(color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(OwnerBidFilter.entries) { filter ->
                        val label = if (filter == OwnerBidFilter.NEEDS_ACTION && uiState.needsActionCount > 0) {
                            "${filter.label} (${uiState.needsActionCount})"
                        } else {
                            filter.label
                        }
                        FilterChip(
                            selected = uiState.selectedFilter == filter,
                            onClick = { viewModel.selectOwnerFilter(filter) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("owner_bids_filter_${filter.name}")
                        )
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (uiState.filteredBids.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Gavel,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (uiState.allOwnerVisibleBids.isEmpty()) {
                            "No incoming bids yet"
                        } else {
                            "No bids in ${uiState.selectedFilter.label}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Customer proposals that meet your space minimums will appear here for review, staged negotiation, and confirmation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (embeddedInShell) Modifier else Modifier.navigationBarsPadding()),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(uiState.filteredBids, key = { it.proposal.id }) { item ->
                        OwnerBidInboxCard(
                            item = item,
                            space = uiState.spacesById[item.proposal.spaceId],
                            onClick = { onOpenProposal(item.proposal.id) }
                        )
                    }
                }
            }
        }
    }

    if (embeddedInShell) {
        contentBody(modifier.testTag("owner_bids_list_screen"))
    } else {
        Scaffold(
            modifier = modifier.testTag("owner_bids_list_screen"),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Bid Management",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "OWNER / SELLER MODE • Incoming Proposals",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("owner_bids_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back to spaces"
                            )
                        }
                    },
                    actions = {
                        HelpTooltipButton(
                            title = stringResource(R.string.help_owner_bids_title),
                            body = stringResource(R.string.help_owner_bids_body),
                            testTag = "owner_bids_help_btn"
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            }
        ) { innerPadding ->
            contentBody(Modifier.padding(innerPadding))
        }
    }
}

@Composable
private fun OwnerBidInboxCard(
    item: BidProposalWithPeriods,
    space: EventSpaceEntity?,
    onClick: () -> Unit
) {
    val proposal = item.proposal
    val (bg, fg, label) = proposalStatusStyle(proposal.status)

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

    BidSummaryCard(
        venueName = proposal.spaceNameSnapshot,
        venueCoverImageUri = coverImageUri,
        venueSpaceType = spaceType,
        bidderName = proposal.bidderName,
        dateDisplay = dateDisplay,
        totalHoursDisplay = "$totalHoursDisplay total",
        currency = proposal.currency,
        totalPrice = proposal.totalOfferAmount,
        statusLabel = label,
        statusContainerColor = bg,
        statusContentColor = fg,
        onClick = onClick,
        cardTestTag = "owner_bid_inbox_card_${proposal.id}"
    )
}
