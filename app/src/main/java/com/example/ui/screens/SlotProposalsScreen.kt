package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.BidProposalWithPeriods
import com.example.data.model.EventSpaceEntity
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.components.BidSummaryCard
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.schedule.ScheduleViewModel
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SlotProposalsScreen(
    viewModel: ScheduleViewModel,
    onNavigateBack: () -> Unit,
    onOpenProposal: (Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.selectedSlotUiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showConfirmDisable by remember { mutableStateOf(false) }

    val slot = uiState.slot
    val effective = uiState.effectiveConfig
    val currency = uiState.space?.currency ?: "USD"

    BackHandler {
        onNavigateBack()
    }

    Scaffold(
        modifier = modifier.testTag("slot_proposals_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (slot != null) "${slot.startTime} – ${slot.endTime}" else "Slot Details",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${uiState.dateDisplay} • ${uiState.space?.name ?: ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("slot_proposals_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_slot_proposals_title),
                        body = stringResource(R.string.help_slot_proposals_body),
                        testTag = "slot_proposals_help_btn"
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (slot != null && effective != null) {
                item {
                    val (bg, fg, label) = slotStatusStyle(slot)
                    SectionSurfaceCard(title = "SLOT INVENTORY") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${slot.startTime} – ${slot.endTime}",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${effective.slotDurationAmount} ${effective.slotDurationUnit} • $currency ${effective.startingPricePerSlot}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Switch(
                                checked = slot.isEnabled,
                                onCheckedChange = { enabledNow ->
                                    if (enabledNow) {
                                        viewModel.setSlotEnabled(slot.startTime, slot.endTime, true)
                                        scope.launch {
                                            snackbarHostState.showSnackbar("Slot ${slot.startTime}–${slot.endTime} enabled.")
                                        }
                                    } else {
                                        showConfirmDisable = true
                                    }
                                },
                                enabled = !slot.isEnabled || slot.canToggleOff,
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = StatusActive,
                                    checkedTrackColor = StatusActiveContainer
                                ),
                                modifier = Modifier
                                    .testTag("slot_detail_toggle_switch")
                                    .semantics { contentDescription = "Toggle slot ${slot.startTime} availability" }
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        StatusBadgePill(
                            label = label,
                            containerColor = bg,
                            contentColor = fg
                        )
                    }
                }

                item {
                    SectionSurfaceCard(title = "PROPOSALS FOR THIS SLOT (${uiState.proposals.size})") {
                        if (uiState.proposals.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 20.dp, horizontal = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Inbox,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "No bids submitted for this slot yet",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Customer booking proposals covering ${slot.startTime} – ${slot.endTime} on ${uiState.dateDisplay} will appear here once submitted.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                uiState.proposals.forEach { proposalItem ->
                                    OwnerSlotProposalCard(
                                        item = proposalItem,
                                        space = uiState.space,
                                        dateIso = uiState.dateIso,
                                        onClick = { onOpenProposal(proposalItem.proposal.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showConfirmDisable && slot != null) {
        ConfirmDisableSlotDialog(
            slotTimeRange = "${slot.startTime} – ${slot.endTime}",
            onDismiss = { showConfirmDisable = false },
            onConfirmDisable = {
                viewModel.setSlotEnabled(slot.startTime, slot.endTime, false)
                showConfirmDisable = false
                scope.launch {
                    snackbarHostState.showSnackbar("Slot ${slot.startTime}–${slot.endTime} turned Off.")
                }
            }
        )
    }
}

@Composable
private fun OwnerSlotProposalCard(
    item: BidProposalWithPeriods,
    space: EventSpaceEntity?,
    dateIso: String,
    onClick: () -> Unit
) {
    val proposal = item.proposal
    val (badgeBg, badgeFg, badgeLabel) = proposalStatusStyle(proposal.status)

    val coverImageUri = space?.allImageUris()?.firstOrNull()
        ?: proposal.spaceCoverImageUriSnapshot
    val spaceType = space?.spaceType ?: proposal.spaceTypeSnapshot

    val extra = if (item.periods.size > 1) " +${item.periods.size - 1} more" else ""
    val dateDisplay = "${ScheduleSlotCalculator.formatFullDateDisplay(dateIso)}$extra"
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
        statusLabel = badgeLabel,
        statusContainerColor = badgeBg,
        statusContentColor = badgeFg,
        onClick = onClick,
        cardTestTag = "owner_slot_proposal_card_${proposal.id}"
    )
}
