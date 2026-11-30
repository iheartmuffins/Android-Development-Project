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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.BidProposalEntity
import com.example.data.model.NegotiationActor
import com.example.data.model.NegotiationHistoryEventEntity
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.StatusBadgePill
import com.example.ui.negotiation.NegotiationViewModel
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusNegotiation
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class HistoryRoundGroup(
    val key: String,
    val versionNumber: Int,
    val actor: String,
    val timestamp: Long,
    val rejectedEvents: List<NegotiationHistoryEventEntity>,
    val acceptedEvents: List<NegotiationHistoryEventEntity>,
    val alteredEvents: List<NegotiationHistoryEventEntity>,
    val otherEvents: List<NegotiationHistoryEventEntity>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockHistoryScreen(
    viewModel: NegotiationViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.blockHistoryUiState.collectAsStateWithLifecycle()

    BackHandler {
        onNavigateBack()
    }

    val groupedRounds = remember(uiState.events) {
        buildHistoryRoundGroups(uiState.events)
    }

    Scaffold(
        modifier = modifier.testTag("block_history_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = uiState.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${uiState.proposal?.activityName ?: "Proposal"} • Immutable Audit Log",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("block_history_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to proposal"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_block_history_title),
                        body = stringResource(R.string.help_block_history_body),
                        testTag = "block_history_help_btn"
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        if (groupedRounds.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "No history recorded for this block yet",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(groupedRounds, key = { it.key }) { round ->
                    HistoryRoundCard(
                        round = round,
                        proposal = uiState.proposal,
                        isOwnerView = uiState.isOwnerView
                    )
                }
            }
        }
    }
}

/**
 * Displays one negotiation version/round grouped cleanly by viewer-relative actor
 * ("You" vs. Customer Name/ID in Owner View; "You" vs. Owner Name in Customer View)
 * strictly ordered as:
 * 1. Rejected (if present)
 * 2. Accepted (if present)
 * 3. Altered — Proposed ➔ Altered (if present)
 * 4. Submission / Lifecycle milestones (if present)
 */
@Composable
private fun HistoryRoundCard(
    round: HistoryRoundGroup,
    proposal: BidProposalEntity?,
    isOwnerView: Boolean
) {
    val timeFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.US) }
    val isViewerActor = (isOwnerView && round.actor == NegotiationActor.OWNER) ||
        (!isOwnerView && round.actor == NegotiationActor.CUSTOMER)

    val actorDisplayName = when {
        round.actor == NegotiationActor.SYSTEM -> "System"
        isViewerActor -> "You"
        isOwnerView -> proposal?.bidderName?.trim()?.ifBlank { "Customer #${proposal.id}" } ?: "Customer"
        else -> proposal?.ownerContactName?.trim()?.ifBlank { proposal.spaceNameSnapshot } ?: "Owner"
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = if (isViewerActor) 1.25.dp else 1.dp,
            color = if (isViewerActor) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
        ),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_round_card_${round.key}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: You vs. Customer/Owner Name + Version & Timestamp
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    StatusBadgePill(
                        label = actorDisplayName,
                        containerColor = if (isViewerActor) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        contentColor = if (isViewerActor) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        }
                    )
                    Text(
                        text = "Version #${round.versionNumber}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = timeFormat.format(Date(round.timestamp)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 1. REJECTED (shown first if present)
            if (round.rejectedEvents.isNotEmpty()) {
                HistorySectionBlock(
                    sectionTitle = "REJECTED",
                    accentColor = StatusError,
                    events = round.rejectedEvents,
                    formatValue = { e ->
                        if (e.proposedValue.isNotBlank() && e.proposedValue != "—") {
                            e.proposedValue
                        } else {
                            e.oldValue
                        }
                    }
                )
            }

            // 2. ACCEPTED (shown second if present)
            if (round.acceptedEvents.isNotEmpty()) {
                HistorySectionBlock(
                    sectionTitle = "ACCEPTED",
                    accentColor = StatusActive,
                    events = round.acceptedEvents,
                    formatValue = { e ->
                        if (e.outcome == "REMOVED") {
                            "Removal accepted"
                        } else {
                            e.proposedValue
                        }
                    }
                )
            }

            // 3. ALTERED (shown third if present: Proposed ➔ Altered)
            if (round.alteredEvents.isNotEmpty()) {
                HistorySectionBlock(
                    sectionTitle = "ALTERED",
                    accentColor = StatusNegotiation,
                    events = round.alteredEvents,
                    formatValue = { e ->
                        if (e.oldValue.isNotBlank() && e.oldValue != "—") {
                            "${e.oldValue} ➔ ${e.proposedValue}"
                        } else {
                            e.proposedValue
                        }
                    }
                )
            }

            // 4. Initial Submission / Lifecycle Events (if present)
            if (round.otherEvents.isNotEmpty()) {
                HistorySectionBlock(
                    sectionTitle = if (round.otherEvents.all { it.outcome == "SUBMITTED" }) "SUBMITTED" else "STATUS",
                    accentColor = MaterialTheme.colorScheme.primary,
                    events = round.otherEvents,
                    formatValue = { e -> e.proposedValue }
                )
            }
        }
    }
}

@Composable
private fun HistorySectionBlock(
    sectionTitle: String,
    accentColor: Color,
    events: List<NegotiationHistoryEventEntity>,
    formatValue: (NegotiationHistoryEventEntity) -> String
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Text(
            text = sectionTitle,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = accentColor
        )
        events.forEach { event ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = event.fieldName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.36f)
                )
                Text(
                    text = formatValue(event),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(0.64f)
                )
            }
        }
    }
}

private fun buildHistoryRoundGroups(events: List<NegotiationHistoryEventEntity>): List<HistoryRoundGroup> {
    if (events.isEmpty()) return emptyList()
    val grouped = events.groupBy { "${it.versionNumber}_${it.actor}" }
    return grouped.map { (key, groupEvents) ->
        val latestTimestamp = groupEvents.maxOf { it.timestamp }
        val first = groupEvents.first()
        val rejected = groupEvents.filter {
            it.outcome == "REJECTED_KEPT" || it.outcome == "PROPOSAL_REJECTED"
        }
        val accepted = groupEvents.filter {
            it.outcome == "ACCEPTED_APPLIED" ||
                it.outcome == "REMOVED" ||
                it.outcome == "TERMS_AGREED" ||
                it.outcome == "CONFIRMED"
        }
        val altered = groupEvents.filter {
            it.outcome == "PROPOSED" || it.outcome == "DIRECTLY_REMOVED"
        }
        val other = groupEvents.filterNot {
            it in rejected || it in accepted || it in altered
        }
        HistoryRoundGroup(
            key = key,
            versionNumber = first.versionNumber,
            actor = first.actor,
            timestamp = latestTimestamp,
            rejectedEvents = rejected,
            acceptedEvents = accepted,
            alteredEvents = altered,
            otherEvents = other
        )
    }.sortedWith(compareByDescending<HistoryRoundGroup> { it.versionNumber }.thenByDescending { it.timestamp })
}
