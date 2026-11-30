package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomQuestionAnswerSnapshot
import com.example.data.model.CustomQuestionConfig
import com.example.data.model.CustomQuestionKind
import com.example.data.model.OpenAnswerType
import com.example.data.model.PeriodAddOnType
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.VenueCoverImage
import com.example.ui.customer.DraftAddOnUiItem
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import java.util.Locale

/**
 * Uniform add-on summary section shown during Bid Creation for either:
 * - "Additional Event Spaces"
 * - "Additional Facilities & Services"
 *
 * Displays either an empty state or tappable saved summary cards (photo thumbnail, name,
 * chosen times, total price, quick remove X), followed by the bottom action row opening
 * the dedicated 2-column selection page. Tapping a saved card opens that page with the
 * specific item row and Pricing & Bids tab pre-selected.
 */
@Composable
fun BidSavedAddOnsSectionCard(
    title: String,
    emptyStateText: String,
    slotsRequiredText: String,
    addButtonLabel: String,
    hasSelectedMainSlots: Boolean,
    savedItems: List<DraftAddOnUiItem>,
    onAddClick: () -> Unit,
    onOpenSavedItem: (DraftAddOnUiItem) -> Unit,
    onRemoveSavedItem: (String) -> Unit,
    testTagPrefix: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
        modifier = modifier
            .fillMaxWidth()
            .testTag("${testTagPrefix}_section")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                if (savedItems.isNotEmpty()) {
                    StatusBadgePill(
                        label = "${savedItems.size} selected",
                        containerColor = StatusActiveContainer,
                        contentColor = StatusActive
                    )
                }
            }

            if (!hasSelectedMainSlots) {
                Text(
                    text = slotsRequiredText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else if (savedItems.isEmpty()) {
                Text(
                    text = emptyStateText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("${testTagPrefix}_empty_state")
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    savedItems.forEach { item ->
                        SavedBidAddOnSummaryCard(
                            item = item,
                            onClick = { onOpenSavedItem(item) },
                            onRemove = { onRemoveSavedItem(item.key) }
                        )
                    }
                }
            }

            // Last row: Full-width Icon + descriptive words button opening the dedicated selection page
            OutlinedButton(
                onClick = onAddClick,
                enabled = hasSelectedMainSlots,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("${testTagPrefix}_add_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = addButtonLabel,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SavedBidAddOnSummaryCard(
    item: DraftAddOnUiItem,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    val coverUri = item.imageUris.firstOrNull()
    val priceDisplay = item.offerText.trim().toDoubleOrNull()?.let {
        "${item.currency} ${String.format(Locale.US, "%.2f", it)}"
    } ?: item.pricingSummary

    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("saved_addon_summary_card_${item.key}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (!coverUri.isNullOrBlank()) {
                    VenueCoverImage(
                        coverImageUri = coverUri,
                        spaceType = item.subtitle,
                        spaceName = item.name,
                        showCaption = false,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = when (item.addOnType) {
                            PeriodAddOnType.LINKED_SPACE -> Icons.Default.Domain
                            PeriodAddOnType.FACILITY -> Icons.Default.MeetingRoom
                            else -> Icons.Default.Handyman
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = item.selectedTimesLabel.ifBlank { "Selected times" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = priceDisplay,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("remove_saved_addon_${item.key}")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Remove ${item.name}",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Customer Additional Questions Response Section on Place a Bid.
 * - Collapsible card with an answered/X progress indicator and a "Y mandatory" pill
 *   that disappears once all mandatory questions are filled.
 * - Questions are numbered (1., 2., ...) and cleanly bounded by horizontal divider lines.
 * - Fixed-answer options render each in its own full-width single row with RadioButton
 *   (single-select) or Checkbox (multi-select).
 * - Locked read-only after submission (not editable during Bid Management / Negotiation).
 */
@Composable
fun BidCustomQuestionsSection(
    sectionNumber: Int,
    questions: List<CustomQuestionConfig>,
    answers: Map<String, CustomQuestionAnswerSnapshot>,
    onOpenAnswerChanged: (CustomQuestionConfig, String) -> Unit,
    onFixedOptionToggled: (CustomQuestionConfig, String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (questions.isEmpty()) return

    var expanded by remember { mutableStateOf(false) }

    val totalCount = questions.size
    val answeredCount = remember(questions, answers) {
        questions.count { q -> isCustomQuestionAnswered(q, answers[q.id]) }
    }
    val remainingMandatoryCount = remember(questions, answers) {
        questions.count { q -> q.isRequired && !isCustomQuestionAnswered(q, answers[q.id]) }
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("bid_custom_questions_section")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Collapsible Header Row with answered/X indicator & disappearing Y mandatory tag
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { expanded = !expanded }
                    .padding(16.dp)
                    .testTag("bid_custom_questions_toggle"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "$sectionNumber. ADDITIONAL QUESTIONS FROM VENUE OWNER",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadgePill(
                            label = "$answeredCount/$totalCount",
                            containerColor = if (answeredCount == totalCount) {
                                StatusActive
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            contentColor = if (answeredCount == totalCount) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            }
                        )
                        if (remainingMandatoryCount > 0) {
                            StatusBadgePill(
                                label = "$remainingMandatoryCount mandatory",
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse additional questions" else "Expand additional questions",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                ) {
                    Text(
                        text = "Please answer these venue-specific questions now. Answers are read-only once submitted.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Top horizontal line marking where Question 1 starts
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant
                    )

                    questions.forEachIndexed { index, q ->
                        val currentAnswer = answers[q.id]
                        val isAnswered = isCustomQuestionAnswered(q, currentAnswer)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp)
                                .testTag("bid_question_block_${q.id}"),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = "${index + 1}. ${q.questionText}${if (q.isRequired) " *" else ""}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                )
                                StatusBadgePill(
                                    label = if (q.isRequired) "Mandatory" else "Optional",
                                    containerColor = when {
                                        q.isRequired && isAnswered -> StatusActive
                                        q.isRequired -> MaterialTheme.colorScheme.errorContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    contentColor = when {
                                        q.isRequired && isAnswered -> MaterialTheme.colorScheme.onPrimary
                                        q.isRequired -> MaterialTheme.colorScheme.onErrorContainer
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }

                            if (q.kind == CustomQuestionKind.OPEN) {
                                val kbType = if (q.openAnswerType == OpenAnswerType.NUMBER) {
                                    KeyboardType.Decimal
                                } else {
                                    KeyboardType.Text
                                }
                                val isLong = q.openAnswerType == OpenAnswerType.LONG_TEXT
                                OutlinedTextField(
                                    value = currentAnswer?.openAnswerText ?: "",
                                    onValueChange = { onOpenAnswerChanged(q, it) },
                                    placeholder = {
                                        Text(
                                            when (q.openAnswerType) {
                                                OpenAnswerType.NUMBER -> "Enter a number..."
                                                OpenAnswerType.LONG_TEXT -> "Enter detailed answer..."
                                                else -> "Enter your answer..."
                                            }
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = kbType),
                                    singleLine = !isLong,
                                    minLines = if (isLong) 3 else 1,
                                    maxLines = if (isLong) 5 else 1,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bid_question_open_input_${q.id}")
                                )
                            } else {
                                Text(
                                    text = if (q.allowMultipleSelections) {
                                        "Select one or more answers:"
                                    } else {
                                        "Select one answer:"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val selectedOptions = currentAnswer?.selectedOptions.orEmpty()
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    q.fixedOptions.forEach { option ->
                                        val isSelected = option in selectedOptions
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { onFixedOptionToggled(q, option) }
                                                .padding(horizontal = 4.dp, vertical = 4.dp)
                                                .testTag("bid_question_opt_${q.id}_$option"),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (q.allowMultipleSelections) {
                                                Checkbox(
                                                    checked = isSelected,
                                                    onCheckedChange = { onFixedOptionToggled(q, option) }
                                                )
                                            } else {
                                                RadioButton(
                                                    selected = isSelected,
                                                    onClick = { onFixedOptionToggled(q, option) }
                                                )
                                            }
                                            Text(
                                                text = option,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Horizontal line marking where this question ends (and next question starts)
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }
        }
    }
}

private fun isCustomQuestionAnswered(
    question: CustomQuestionConfig,
    answer: CustomQuestionAnswerSnapshot?
): Boolean {
    if (answer == null) return false
    return if (question.kind == CustomQuestionKind.OPEN) {
        val trimmed = answer.openAnswerText.trim()
        if (question.openAnswerType == OpenAnswerType.NUMBER) {
            trimmed.toDoubleOrNull() != null
        } else {
            trimmed.isNotEmpty()
        }
    } else {
        answer.selectedOptions.isNotEmpty()
    }
}
