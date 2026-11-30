package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.RestoreFromTrash
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.bidding.IncomingDecision
import com.example.data.bidding.NegotiationEngine
import com.example.data.bidding.StagedBlockResponse
import com.example.data.model.AddOnJsonCodec
import com.example.data.model.BidPeriodEntity
import com.example.data.model.NegotiationActor
import com.example.data.model.NegotiationChangeItem
import com.example.data.model.NegotiationChangeItemKind
import com.example.data.model.NegotiationChangeJsonCodec
import com.example.data.model.NegotiationChangeKeys
import com.example.data.model.PeriodAddOnChangeType
import com.example.data.model.PeriodAddOnSelection
import com.example.data.model.PeriodPendingChangeType
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusNegotiation
import com.example.ui.theme.StatusWarning
import java.util.Locale

private data class TwoColumnChangeRowData(
    val label: String,
    val value: String
)

private data class StandaloneStagedCardData(
    val itemKey: String,
    val title: String,
    val rows: List<TwoColumnChangeRowData>,
    val isPeriodRemove: Boolean = false
)

/**
 * Redesigned Booking Period card shared uniformly across Owner / Seller View and Customer View:
 * - Zero tinted background overlays behind text for Light & Dark Mode legibility.
 * - Top-right compact icons: Edit (when turn allows), direct Remove (Customer multi-period ONLY),
 *   and History. Owners never unilaterally delete periods — they Reject or Propose Remove in Edit.
 * - Atomic Price vs. Time Change Cards: if an event space / facility / service changes both Time
 *   and Price, each renders as its own independent card with Accept (✓) | Reject (✕) | Edit.
 * - Owner-proposed total removals (service, facility, event space, or period) support all three
 *   Customer actions: Accept (✓), Reject (✕), and Edit.
 * - Staging an edit replaces all buttons on that card with a single full-width "Undo Change" row.
 * - On Version #1 initial review (PENDING_REVIEW), renders an explicit on/off "Accept Proposal"
 *   toggle so the bottom "Accept Terms" CTA stays disabled until all initial proposals are accepted.
 */
@Composable
fun NegotiablePeriodCard(
    period: BidPeriodEntity,
    spaceName: String,
    currency: String,
    canEditThisTurn: Boolean,
    isInitialReview: Boolean,
    canProposeRemove: Boolean,
    currentActor: String,
    staged: StagedBlockResponse,
    onToggleInitialDecision: (IncomingDecision) -> Unit,
    onToggleItemDecision: (itemKey: String, decision: IncomingDecision) -> Unit,
    onToggleBulkDecision: (decision: IncomingDecision, decisionItemKeys: List<String>) -> Unit,
    onEditClick: (focusedItemKey: String?) -> Unit,
    onUndoCounterItem: (itemKey: String) -> Unit,
    onToggleProposeRemove: () -> Unit,
    onClearCounter: () -> Unit,
    onViewHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasIncoming = NegotiationEngine.hasIncomingPendingChange(period, currentActor)
    val hasMySentPending = !period.isDirectlyRemoved &&
        period.pendingChangeType != PeriodPendingChangeType.NONE &&
        period.pendingProposedBy == currentActor

    val changeItems = remember(period, spaceName, currency, currentActor) {
        NegotiationEngine.extractIncomingChangeItems(
            period = period,
            spaceName = spaceName,
            currency = currency,
            currentActor = currentActor
        )
    }
    val decisionItems = remember(changeItems) {
        changeItems.filter { it.requiresDecision }
    }
    val decisionItemKeys = remember(decisionItems) {
        decisionItems.map { it.itemKey }
    }
    val incomingItemKeys = remember(changeItems) {
        changeItems.map { it.itemKey }.toSet()
    }
    val attachedAddOns = remember(period.attachedAddOnsJson) {
        AddOnJsonCodec.parsePeriodAddOns(period.attachedAddOnsJson)
    }
    val attachedByAddOnKey = remember(attachedAddOns) {
        attachedAddOns.associateBy { NegotiationChangeKeys.addOnIdentityKey(it.addOnType, it.targetId) }
    }

    val standaloneStagedCards = remember(period, staged, incomingItemKeys, attachedByAddOnKey, spaceName, currency, currentActor) {
        buildStandaloneStagedCards(
            period = period,
            staged = staged,
            incomingItemKeys = incomingItemKeys,
            attachedByAddOnKey = attachedByAddOnKey,
            spaceName = spaceName,
            currency = currency,
            currentActor = currentActor
        )
    }

    val highlightBorder = hasIncoming || staged.hasAnyCounterChange() ||
        (isInitialReview && staged.initialDecision != IncomingDecision.UNDECIDED)
    val borderColor = when {
        period.isDirectlyRemoved -> StatusError.copy(alpha = 0.55f)
        isInitialReview && staged.initialDecision == IncomingDecision.ACCEPT -> StatusActive
        isInitialReview && staged.initialDecision == IncomingDecision.REJECT -> StatusError
        highlightBorder -> StatusNegotiation.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (highlightBorder || period.isDirectlyRemoved) 1.5.dp else 1.dp,
            color = borderColor
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("negotiable_period_card_${period.blockKey}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Row: Period Schedule & Main Space Offer + Compact Top-Right Icon Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        textDecoration = if (period.isDirectlyRemoved) TextDecoration.LineThrough else TextDecoration.None
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${period.startTime} – ${period.endTime} (${period.slotCount} ${if (period.slotCount == 1) "slot" else "slots"})",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (period.isDirectlyRemoved) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        textDecoration = if (period.isDirectlyRemoved) TextDecoration.LineThrough else TextDecoration.None
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Main Space: $currency ${String.format(Locale.US, "%.2f", period.offerAmount)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (period.isDirectlyRemoved) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }

                // Compact top-right icon controls (48dp targets):
                // - Edit (both Owner & Customer when turn allows)
                // - Remove extra period (Customer ONLY — Owners can only Reject or Propose Remove)
                // - History (always)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (canEditThisTurn && !period.isDirectlyRemoved) {
                        IconButton(
                            onClick = { onEditClick(null) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("edit_period_btn_${period.blockKey}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = "Edit full booking period",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (canProposeRemove && currentActor == NegotiationActor.CUSTOMER) {
                            val markedRemove = staged.counterChangeType == PeriodPendingChangeType.REMOVE
                            IconButton(
                                onClick = onToggleProposeRemove,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("remove_period_btn_${period.blockKey}")
                            ) {
                                Icon(
                                    imageVector = if (markedRemove) Icons.Default.RestoreFromTrash else Icons.Default.DeleteOutline,
                                    contentDescription = if (markedRemove) "Undo remove period" else "Remove booking period",
                                    tint = if (markedRemove) MaterialTheme.colorScheme.primary else StatusError
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onViewHistory,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("view_history_btn_${period.blockKey}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.History,
                            contentDescription = "View period history",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Attached Add-Ons Summary (for active periods)
            if (!period.isDirectlyRemoved && attachedAddOns.isNotEmpty()) {
                ReadOnlyPeriodAddOnsList(
                    addOns = attachedAddOns,
                    currency = currency
                )
            }

            // Version #1 Initial Period Accept / Reject Toggles (Owner View PENDING_REVIEW with no staged counter)
            if (isInitialReview && canEditThisTurn && !period.isDirectlyRemoved && !staged.hasAnyCounterChange()) {
                val accepted = staged.initialDecision == IncomingDecision.ACCEPT
                val rejected = staged.initialDecision == IncomingDecision.REJECT
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onToggleInitialDecision(IncomingDecision.ACCEPT) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (accepted) StatusActive else MaterialTheme.colorScheme.surface,
                            contentColor = if (accepted) MaterialTheme.colorScheme.onPrimary else StatusActive
                        ),
                        border = BorderStroke(1.dp, StatusActive),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("initial_accept_${period.blockKey}")
                    ) {
                        Text(
                            text = if (accepted) "Accepted" else "Accept",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Button(
                        onClick = { onToggleInitialDecision(IncomingDecision.REJECT) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (rejected) StatusError else MaterialTheme.colorScheme.surface,
                            contentColor = if (rejected) MaterialTheme.colorScheme.onError else StatusError
                        ),
                        border = BorderStroke(1.dp, StatusError),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("initial_reject_${period.blockKey}")
                    ) {
                        Text(
                            text = if (rejected) "Rejected" else "Reject",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Granular Incoming Change Cards (atomic Price vs. Time cards, 2-column data layout)
            if (changeItems.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (decisionItems.isNotEmpty()) "PROPOSED CHANGES" else "REMOVAL NOTICES",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (decisionItems.isNotEmpty()) StatusNegotiation else StatusError
                    )

                    changeItems.forEach { item ->
                        val legacyKey = item.addOnKey?.let { "ADDON_$it" }
                        val itemDecision = staged.decisionForItem(item.itemKey, legacyKey)
                        val isCountered = NegotiationEngine.isItemCountered(item, staged)

                        if (isCountered && canEditThisTurn && item.requiresDecision) {
                            // Summary Card with full-row "Undo Change" replacing all buttons
                            val counterRows = buildCounterRowsForIncomingItem(
                                item = item,
                                period = period,
                                staged = staged,
                                attachedByAddOnKey = attachedByAddOnKey,
                                currency = currency,
                                currentActor = currentActor
                            )
                            StagedEditSummaryCard(
                                title = item.title,
                                badgeLabel = "Your Edit",
                                rows = counterRows,
                                onUndoChange = { onUndoCounterItem(item.itemKey) },
                                undoTestTag = "undo_edit_${period.blockKey}_${item.itemKey}",
                                cardTestTag = "staged_summary_${period.blockKey}_${item.itemKey}"
                            )
                        } else {
                            GranularChangeItemCard(
                                blockKey = period.blockKey,
                                item = item,
                                decision = itemDecision,
                                canEditThisTurn = canEditThisTurn,
                                onToggleAccept = {
                                    onToggleItemDecision(item.itemKey, IncomingDecision.ACCEPT)
                                },
                                onToggleReject = {
                                    onToggleItemDecision(item.itemKey, IncomingDecision.REJECT)
                                },
                                onEditClick = {
                                    onEditClick(item.itemKey)
                                }
                            )
                        }
                    }

                    // Bulk Accept All / Reject All ONLY (on/off toggle row)
                    if (decisionItems.isNotEmpty() && canEditThisTurn) {
                        val allAccepted = decisionItems.all { item ->
                            val legacyKey = item.addOnKey?.let { "ADDON_$it" }
                            staged.decisionForItem(item.itemKey, legacyKey) == IncomingDecision.ACCEPT &&
                                !NegotiationEngine.isItemCountered(item, staged)
                        }
                        val allRejected = decisionItems.all { item ->
                            val legacyKey = item.addOnKey?.let { "ADDON_$it" }
                            staged.decisionForItem(item.itemKey, legacyKey) == IncomingDecision.REJECT &&
                                !NegotiationEngine.isItemCountered(item, staged)
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = 2.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    onToggleBulkDecision(IncomingDecision.ACCEPT, decisionItemKeys)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (allAccepted) StatusActive else MaterialTheme.colorScheme.surface,
                                    contentColor = if (allAccepted) MaterialTheme.colorScheme.onPrimary else StatusActive
                                ),
                                border = BorderStroke(1.dp, StatusActive),
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("bulk_accept_${period.blockKey}")
                            ) {
                                Text(
                                    text = if (allAccepted) "All Accepted" else "Accept All",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Button(
                                onClick = {
                                    onToggleBulkDecision(IncomingDecision.REJECT, decisionItemKeys)
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (allRejected) StatusError else MaterialTheme.colorScheme.surface,
                                    contentColor = if (allRejected) MaterialTheme.colorScheme.onError else StatusError
                                ),
                                border = BorderStroke(1.dp, StatusError),
                                contentPadding = PaddingValues(horizontal = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("bulk_reject_${period.blockKey}")
                            ) {
                                Text(
                                    text = if (allRejected) "All Rejected" else "Reject All",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // Individual Standalone Staged Edit Cards (one atomic card per untouched/new change,
            // each with its own independent full-width "Undo Change" button)
            if (standaloneStagedCards.isNotEmpty() && canEditThisTurn && !period.isDirectlyRemoved) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (changeItems.isNotEmpty()) "YOUR ADDITIONAL EDITS" else "YOUR PROPOSED EDITS",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    standaloneStagedCards.forEach { card ->
                        StagedEditSummaryCard(
                            title = card.title,
                            badgeLabel = "Your Edit",
                            rows = card.rows,
                            onUndoChange = {
                                if (card.isPeriodRemove) {
                                    onClearCounter()
                                } else {
                                    onUndoCounterItem(card.itemKey)
                                }
                            },
                            undoTestTag = "undo_standalone_${period.blockKey}_${card.itemKey}",
                            cardTestTag = "standalone_staged_card_${period.blockKey}_${card.itemKey}"
                        )
                    }
                }
            }

            // Turn-Locked Read-Only Summary Card of Your Sent Changes (while waiting on counterparty)
            if (hasMySentPending) {
                val sentRows = remember(period, attachedByAddOnKey, currency) {
                    buildSentPendingSummaryRows(period, attachedByAddOnKey, currency)
                }
                ReadOnlySentSummaryCard(
                    title = "Your Sent Edit",
                    badgeLabel = "Awaiting Review",
                    rows = sentRows,
                    cardTestTag = "sent_pending_summary_${period.blockKey}"
                )
            }
        }
    }
}

/**
 * Granular incoming change card with clean neutral surface, 2-column data layout
 * (Label in Column 1, From -> To Data in Column 2), and Accept (✓) / Reject (✕) / Edit
 * across ALL decision-requiring items (including Owner-proposed removals).
 */
@Composable
private fun GranularChangeItemCard(
    blockKey: String,
    item: NegotiationChangeItem,
    decision: IncomingDecision,
    canEditThisTurn: Boolean,
    onToggleAccept: () -> Unit,
    onToggleReject: () -> Unit,
    onEditClick: () -> Unit
) {
    val borderColor = when {
        !item.requiresDecision -> StatusError.copy(alpha = 0.55f)
        decision == IncomingDecision.ACCEPT -> StatusActive
        decision == IncomingDecision.REJECT -> StatusError
        else -> StatusNegotiation.copy(alpha = 0.6f)
    }

    val rows = remember(item.changeLines) {
        item.changeLines.map { parseLineToTwoColumns(it) }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (decision != IncomingDecision.UNDECIDED || !item.requiresDecision) 1.5.dp else 1.dp,
            color = borderColor
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("change_item_card_${blockKey}_${item.itemKey}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                when {
                    !item.requiresDecision -> StatusBadgePill(
                        label = "Removed",
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    )
                    decision == IncomingDecision.ACCEPT -> StatusBadgePill(
                        label = "Accepted",
                        containerColor = StatusActive,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                    decision == IncomingDecision.REJECT -> StatusBadgePill(
                        label = "Rejected",
                        containerColor = StatusError,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                }
            }

            // 2-Column Data Rows: Column 1 = Field Label, Column 2 = From -> To Data
            TwoColumnDataList(rows = rows)

            if (item.requiresDecision && canEditThisTurn) {
                val acceptSelected = decision == IncomingDecision.ACCEPT
                val rejectSelected = decision == IncomingDecision.REJECT

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Quick on/off Accept (✓) toggle
                    Button(
                        onClick = onToggleAccept,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (acceptSelected) StatusActive else MaterialTheme.colorScheme.surface,
                            contentColor = if (acceptSelected) MaterialTheme.colorScheme.onPrimary else StatusActive
                        ),
                        border = BorderStroke(1.dp, StatusActive),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("item_accept_${blockKey}_${item.itemKey}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Accept change",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Quick on/off Reject (✕) toggle
                    Button(
                        onClick = onToggleReject,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (rejectSelected) StatusError else MaterialTheme.colorScheme.surface,
                            contentColor = if (rejectSelected) MaterialTheme.colorScheme.onError else StatusError
                        ),
                        border = BorderStroke(1.dp, StatusError),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("item_reject_${blockKey}_${item.itemKey}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Reject change",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    // Mutually exclusive Edit icon button (also enabled on Owner total removal proposals)
                    Button(
                        onClick = onEditClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .testTag("item_edit_${blockKey}_${item.itemKey}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit change",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean Summary Card showing the specific edit staged by the current party,
 * replacing ALL action buttons with a single full-width "Undo Change" row.
 * Tapping "Undo Change" reverts cleanly back to the initial incoming state.
 */
@Composable
private fun StagedEditSummaryCard(
    title: String,
    badgeLabel: String,
    rows: List<TwoColumnChangeRowData>,
    onUndoChange: () -> Unit,
    undoTestTag: String,
    cardTestTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTestTag)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                StatusBadgePill(
                    label = badgeLabel,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            TwoColumnDataList(rows = rows)

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Full-row single button replacing all buttons when a change has been staged
            OutlinedButton(
                onClick = onUndoChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(42.dp)
                    .testTag(undoTestTag)
            ) {
                Text(
                    text = "Undo Change",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Clean read-only Summary Card shown when the current party has already sent changes
 * and is waiting for the other party to review (locked mid-review, zero tinted overlay).
 */
@Composable
private fun ReadOnlySentSummaryCard(
    title: String,
    badgeLabel: String,
    rows: List<TwoColumnChangeRowData>,
    cardTestTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.25.dp, StatusWarning.copy(alpha = 0.75f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTestTag)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                StatusBadgePill(
                    label = badgeLabel,
                    containerColor = StatusWarning,
                    contentColor = Color.White
                )
            }

            TwoColumnDataList(rows = rows)

            Text(
                text = "Locked while waiting for the other party's review.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TwoColumnDataList(rows: List<TwoColumnChangeRowData>) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        rows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = row.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(0.30f)
                )
                Text(
                    text = row.value,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(0.70f)
                )
            }
        }
    }
}

private fun parseLineToTwoColumns(line: String): TwoColumnChangeRowData {
    val idx = line.indexOf(": ")
    return if (idx > 0) {
        TwoColumnChangeRowData(
            label = line.substring(0, idx).trim(),
            value = line.substring(idx + 2).trim()
        )
    } else {
        TwoColumnChangeRowData(
            label = "Detail",
            value = line.trim()
        )
    }
}

private fun buildCounterRowsForIncomingItem(
    item: NegotiationChangeItem,
    period: BidPeriodEntity,
    staged: StagedBlockResponse,
    attachedByAddOnKey: Map<String, PeriodAddOnSelection>,
    currency: String,
    currentActor: String
): List<TwoColumnChangeRowData> {
    val rows = mutableListOf<TwoColumnChangeRowData>()
    when (item.kind) {
        NegotiationChangeItemKind.SCHEDULE -> {
            if (staged.counterDateIso != null && staged.counterDateIso != period.dateIso) {
                rows.add(
                    TwoColumnChangeRowData(
                        label = "Date",
                        value = "${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} ➔ ${ScheduleSlotCalculator.formatFullDateDisplay(staged.counterDateIso)}"
                    )
                )
            }
            if (staged.counterStartTime != null && staged.counterEndTime != null) {
                rows.add(
                    TwoColumnChangeRowData(
                        label = "Time",
                        value = "${period.startTime}–${period.endTime} ➔ ${staged.counterStartTime}–${staged.counterEndTime}"
                    )
                )
            }
        }
        NegotiationChangeItemKind.MAIN_PRICE -> {
            if (staged.counterOfferAmount != null) {
                rows.add(
                    TwoColumnChangeRowData(
                        label = "Price",
                        value = "$currency ${String.format(Locale.US, "%.2f", period.offerAmount)} ➔ $currency ${String.format(Locale.US, "%.2f", staged.counterOfferAmount)}"
                    )
                )
            }
        }
        NegotiationChangeItemKind.ADD_ON_TIME -> {
            val change = staged.counterAddOnChanges.firstOrNull { it.addOnKey == item.addOnKey }
            if (change != null) {
                val existing = attachedByAddOnKey[change.addOnKey]
                if (change.changeType == PeriodAddOnChangeType.REMOVE) {
                    rows.add(
                        TwoColumnChangeRowData(
                            label = "Removal",
                            value = if (currentActor == NegotiationActor.CUSTOMER) "Remove this item" else "Propose removing this item"
                        )
                    )
                } else if (change.proposedTimeRangesLabel.isNotBlank()) {
                    val oldTime = existing?.selectedTimeRangesLabel
                        ?.ifBlank { "${period.startTime}–${period.endTime}" }
                        ?: "${period.startTime}–${period.endTime}"
                    rows.add(
                        TwoColumnChangeRowData(
                            label = "Time",
                            value = "$oldTime ➔ ${change.proposedTimeRangesLabel}"
                        )
                    )
                }
            }
        }
        NegotiationChangeItemKind.ADD_ON_PRICE -> {
            val change = staged.counterAddOnChanges.firstOrNull { it.addOnKey == item.addOnKey }
            if (change != null) {
                val existing = attachedByAddOnKey[change.addOnKey]
                if (change.changeType == PeriodAddOnChangeType.REMOVE) {
                    rows.add(
                        TwoColumnChangeRowData(
                            label = "Removal",
                            value = if (currentActor == NegotiationActor.CUSTOMER) "Remove this item" else "Propose removing this item"
                        )
                    )
                } else if (change.proposedOfferAmount != null) {
                    val oldPrice = existing?.offerAmount ?: 0.0
                    rows.add(
                        TwoColumnChangeRowData(
                            label = "Price",
                            value = "$currency ${String.format(Locale.US, "%.2f", oldPrice)} ➔ $currency ${String.format(Locale.US, "%.2f", change.proposedOfferAmount)}"
                        )
                    )
                }
            }
        }
        NegotiationChangeItemKind.ADD_ON_REMOVE -> {
            val change = staged.counterAddOnChanges.firstOrNull { it.addOnKey == item.addOnKey }
            if (change != null) {
                val existing = attachedByAddOnKey[change.addOnKey]
                if (change.changeType == PeriodAddOnChangeType.REMOVE) {
                    rows.add(
                        TwoColumnChangeRowData(
                            label = "Removal",
                            value = if (currentActor == NegotiationActor.CUSTOMER) "Remove this item" else "Propose removing this item"
                        )
                    )
                } else {
                    if (change.proposedTimeRangesLabel.isNotBlank()) {
                        val oldTime = existing?.selectedTimeRangesLabel
                            ?.ifBlank { "${period.startTime}–${period.endTime}" }
                            ?: "${period.startTime}–${period.endTime}"
                        rows.add(TwoColumnChangeRowData(label = "Time", value = "$oldTime ➔ ${change.proposedTimeRangesLabel}"))
                    }
                    if (change.proposedOfferAmount != null) {
                        val oldPrice = existing?.offerAmount ?: 0.0
                        rows.add(
                            TwoColumnChangeRowData(
                                label = "Price",
                                value = "$currency ${String.format(Locale.US, "%.2f", oldPrice)} ➔ $currency ${String.format(Locale.US, "%.2f", change.proposedOfferAmount)}"
                            )
                        )
                    }
                }
            }
        }
        NegotiationChangeItemKind.ADD_ON_ADD -> {
            val change = staged.counterAddOnChanges.firstOrNull { it.addOnKey == item.addOnKey }
            if (change != null) {
                if (change.proposedTimeRangesLabel.isNotBlank()) {
                    rows.add(TwoColumnChangeRowData(label = "Time", value = change.proposedTimeRangesLabel))
                }
                if (change.proposedOfferAmount != null) {
                    rows.add(
                        TwoColumnChangeRowData(
                            label = "Price",
                            value = "$currency ${String.format(Locale.US, "%.2f", change.proposedOfferAmount)}"
                        )
                    )
                }
            }
        }
        NegotiationChangeItemKind.PERIOD_REMOVE -> {
            if (staged.counterChangeType == PeriodPendingChangeType.REMOVE) {
                rows.add(TwoColumnChangeRowData(label = "Removal", value = "Remove this booking period"))
            } else {
                if (staged.counterDateIso != null && staged.counterDateIso != period.dateIso) {
                    rows.add(
                        TwoColumnChangeRowData(
                            label = "Date",
                            value = "${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} ➔ ${ScheduleSlotCalculator.formatFullDateDisplay(staged.counterDateIso)}"
                        )
                    )
                }
                if (staged.counterStartTime != null && staged.counterEndTime != null) {
                    rows.add(
                        TwoColumnChangeRowData(
                            label = "Time",
                            value = "${period.startTime}–${period.endTime} ➔ ${staged.counterStartTime}–${staged.counterEndTime}"
                        )
                    )
                }
                if (staged.counterOfferAmount != null) {
                    rows.add(
                        TwoColumnChangeRowData(
                            label = "Price",
                            value = "$currency ${String.format(Locale.US, "%.2f", period.offerAmount)} ➔ $currency ${String.format(Locale.US, "%.2f", staged.counterOfferAmount)}"
                        )
                    )
                }
            }
        }
    }
    if (rows.isEmpty()) {
        rows.add(TwoColumnChangeRowData(label = "Status", value = "Updated terms ready to send"))
    }
    return rows
}

private fun buildStandaloneStagedCards(
    period: BidPeriodEntity,
    staged: StagedBlockResponse,
    incomingItemKeys: Set<String>,
    attachedByAddOnKey: Map<String, PeriodAddOnSelection>,
    spaceName: String,
    currency: String,
    currentActor: String
): List<StandaloneStagedCardData> {
    if (!staged.hasAnyCounterChange()) return emptyList()
    if (NegotiationChangeKeys.PERIOD_REMOVE in incomingItemKeys) return emptyList()

    val cards = mutableListOf<StandaloneStagedCardData>()

    if (staged.counterChangeType == PeriodPendingChangeType.REMOVE) {
        cards.add(
            StandaloneStagedCardData(
                itemKey = NegotiationChangeKeys.PERIOD_REMOVE,
                title = "$spaceName — Period Removal",
                rows = listOf(
                    TwoColumnChangeRowData(
                        label = "Removal",
                        value = if (currentActor == NegotiationActor.CUSTOMER) {
                            "Remove this booking period"
                        } else {
                            "Propose removing this booking period"
                        }
                    )
                ),
                isPeriodRemove = true
            )
        )
        return cards
    }

    if (NegotiationChangeKeys.SCHEDULE !in incomingItemKeys &&
        (staged.counterDateIso != null || staged.counterSlotStartTimes.isNotEmpty())
    ) {
        val scheduleRows = mutableListOf<TwoColumnChangeRowData>()
        if (staged.counterDateIso != null && staged.counterDateIso != period.dateIso) {
            scheduleRows.add(
                TwoColumnChangeRowData(
                    label = "Date",
                    value = "${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} ➔ ${ScheduleSlotCalculator.formatFullDateDisplay(staged.counterDateIso)}"
                )
            )
        }
        if (staged.counterStartTime != null && staged.counterEndTime != null) {
            scheduleRows.add(
                TwoColumnChangeRowData(
                    label = "Time",
                    value = "${period.startTime}–${period.endTime} ➔ ${staged.counterStartTime}–${staged.counterEndTime}"
                )
            )
        }
        if (scheduleRows.isNotEmpty()) {
            cards.add(
                StandaloneStagedCardData(
                    itemKey = NegotiationChangeKeys.SCHEDULE,
                    title = "$spaceName — Schedule",
                    rows = scheduleRows
                )
            )
        }
    }

    if (NegotiationChangeKeys.MAIN_PRICE !in incomingItemKeys && staged.counterOfferAmount != null) {
        cards.add(
            StandaloneStagedCardData(
                itemKey = NegotiationChangeKeys.MAIN_PRICE,
                title = "$spaceName — Price",
                rows = listOf(
                    TwoColumnChangeRowData(
                        label = "Price",
                        value = "$currency ${String.format(Locale.US, "%.2f", period.offerAmount)} ➔ $currency ${String.format(Locale.US, "%.2f", staged.counterOfferAmount)}"
                    )
                )
            )
        )
    }

    staged.counterAddOnChanges.forEach { change ->
        val timeKey = NegotiationChangeKeys.forAddOnTime(change.addOnType, change.targetId)
        val priceKey = NegotiationChangeKeys.forAddOnPrice(change.addOnType, change.targetId)
        val removeKey = NegotiationChangeKeys.forAddOnRemove(change.addOnType, change.targetId)
        val addKey = NegotiationChangeKeys.forAddOnAdd(change.addOnType, change.targetId)
        val existing = attachedByAddOnKey[change.addOnKey]

        if (change.changeType == PeriodAddOnChangeType.ADD) {
            if (addKey !in incomingItemKeys) {
                val addRows = mutableListOf<TwoColumnChangeRowData>()
                addRows.add(
                    TwoColumnChangeRowData(
                        label = "Addition",
                        value = "Propose adding ${change.categoryLabel.ifBlank { "item" }}"
                    )
                )
                if (change.proposedTimeRangesLabel.isNotBlank()) {
                    addRows.add(TwoColumnChangeRowData(label = "Time", value = change.proposedTimeRangesLabel))
                }
                if (change.proposedOfferAmount != null) {
                    addRows.add(
                        TwoColumnChangeRowData(
                            label = "Price",
                            value = "$currency ${String.format(Locale.US, "%.2f", change.proposedOfferAmount)}"
                        )
                    )
                }
                cards.add(
                    StandaloneStagedCardData(
                        itemKey = addKey,
                        title = "${change.nameSnapshot} — Add",
                        rows = addRows
                    )
                )
            }
        } else if (change.changeType == PeriodAddOnChangeType.REMOVE) {
            if (removeKey !in incomingItemKeys && timeKey !in incomingItemKeys && priceKey !in incomingItemKeys) {
                cards.add(
                    StandaloneStagedCardData(
                        itemKey = removeKey,
                        title = "${change.nameSnapshot} — Removal",
                        rows = listOf(
                            TwoColumnChangeRowData(
                                label = "Removal",
                                value = if (currentActor == NegotiationActor.CUSTOMER) {
                                    "Remove this item"
                                } else {
                                    "Propose removing this item"
                                }
                            )
                        )
                    )
                )
            }
        } else {
            if (change.proposedTimeRangesLabel.isNotBlank() &&
                timeKey !in incomingItemKeys && removeKey !in incomingItemKeys
            ) {
                val oldTime = existing?.selectedTimeRangesLabel
                    ?.ifBlank { "${period.startTime}–${period.endTime}" }
                    ?: "${period.startTime}–${period.endTime}"
                cards.add(
                    StandaloneStagedCardData(
                        itemKey = timeKey,
                        title = "${change.nameSnapshot} — Time",
                        rows = listOf(
                            TwoColumnChangeRowData(
                                label = "Time",
                                value = "$oldTime ➔ ${change.proposedTimeRangesLabel}"
                            )
                        )
                    )
                )
            }
            if (change.proposedOfferAmount != null &&
                priceKey !in incomingItemKeys && removeKey !in incomingItemKeys
            ) {
                val oldAmt = existing?.offerAmount ?: 0.0
                cards.add(
                    StandaloneStagedCardData(
                        itemKey = priceKey,
                        title = "${change.nameSnapshot} — Price",
                        rows = listOf(
                            TwoColumnChangeRowData(
                                label = "Price",
                                value = "$currency ${String.format(Locale.US, "%.2f", oldAmt)} ➔ $currency ${String.format(Locale.US, "%.2f", change.proposedOfferAmount)}"
                            )
                        )
                    )
                )
            }
        }
    }

    return cards
}

private fun buildSentPendingSummaryRows(
    period: BidPeriodEntity,
    attachedByAddOnKey: Map<String, PeriodAddOnSelection>,
    currency: String
): List<TwoColumnChangeRowData> {
    val rows = mutableListOf<TwoColumnChangeRowData>()
    if (period.pendingChangeType == PeriodPendingChangeType.REMOVE) {
        rows.add(TwoColumnChangeRowData(label = "Status", value = "Proposed removing this booking period"))
        return rows
    }
    if (period.pendingDateIso != null && period.pendingDateIso != period.dateIso) {
        rows.add(
            TwoColumnChangeRowData(
                label = "Date",
                value = "${ScheduleSlotCalculator.formatFullDateDisplay(period.dateIso)} ➔ ${ScheduleSlotCalculator.formatFullDateDisplay(period.pendingDateIso)}"
            )
        )
    }
    if (period.pendingStartTime != null && period.pendingEndTime != null &&
        (period.pendingStartTime != period.startTime || period.pendingEndTime != period.endTime)
    ) {
        rows.add(
            TwoColumnChangeRowData(
                label = "Time",
                value = "${period.startTime}–${period.endTime} ➔ ${period.pendingStartTime}–${period.pendingEndTime}"
            )
        )
    }
    if (period.pendingOfferAmount != null) {
        rows.add(
            TwoColumnChangeRowData(
                label = "Main Price",
                value = "$currency ${String.format(Locale.US, "%.2f", period.offerAmount)} ➔ $currency ${String.format(Locale.US, "%.2f", period.pendingOfferAmount)}"
            )
        )
    }
    val pendingAddOns = NegotiationChangeJsonCodec.parsePendingAddOnChanges(period.pendingAddOnChangesJson)
    pendingAddOns.forEach { change ->
        val existing = attachedByAddOnKey[change.addOnKey]
        if (change.changeType == PeriodAddOnChangeType.ADD) {
            val timePart = change.proposedTimeRangesLabel.ifBlank { "${period.startTime}–${period.endTime}" }
            val pricePart = change.proposedOfferAmount?.let { "$currency ${String.format(Locale.US, "%.2f", it)}" } ?: ""
            rows.add(
                TwoColumnChangeRowData(
                    label = "${change.nameSnapshot} (Add)",
                    value = listOf(timePart, pricePart).filter { it.isNotBlank() }.joinToString(" • ")
                )
            )
        } else if (change.changeType == PeriodAddOnChangeType.REMOVE) {
            rows.add(TwoColumnChangeRowData(label = change.nameSnapshot, value = "Proposed removal"))
        } else {
            val oldTime = existing?.selectedTimeRangesLabel
                ?.ifBlank { "${period.startTime}–${period.endTime}" }
                ?: "${period.startTime}–${period.endTime}"
            if (change.proposedTimeRangesLabel.isNotBlank() && change.proposedTimeRangesLabel != oldTime) {
                rows.add(
                    TwoColumnChangeRowData(
                        label = "${change.nameSnapshot} (Time)",
                        value = "$oldTime ➔ ${change.proposedTimeRangesLabel}"
                    )
                )
            }
            if (change.proposedOfferAmount != null) {
                val oldAmt = existing?.offerAmount ?: 0.0
                rows.add(
                    TwoColumnChangeRowData(
                        label = "${change.nameSnapshot} (Price)",
                        value = "$currency ${String.format(Locale.US, "%.2f", oldAmt)} ➔ $currency ${String.format(Locale.US, "%.2f", change.proposedOfferAmount)}"
                    )
                )
            }
        }
    }
    if (rows.isEmpty()) {
        rows.add(TwoColumnChangeRowData(label = "Status", value = "Submitted changes awaiting review"))
    }
    return rows
}
