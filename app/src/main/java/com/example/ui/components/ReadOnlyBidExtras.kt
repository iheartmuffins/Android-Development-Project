package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomQuestionAnswerSnapshot
import com.example.data.model.PeriodAddOnSelection
import com.example.data.model.PeriodAddOnType
import java.util.Locale

/**
 * Strictly Read-Only list of Additional Spaces, Facilities, and Services attached to a specific booking period.
 * Shown in:
 * - BidSubmissionScreen Added Booking Periods Carousel (Section 2)
 * - ProposalReviewScreen (Bid Management / Negotiation — non-editable)
 * - FinalReviewScreen (Read-only snapshot)
 * - BookingSnapshotScreen (Confirmed Booking record)
 */
@Composable
fun ReadOnlyPeriodAddOnsList(
    addOns: List<PeriodAddOnSelection>,
    currency: String,
    modifier: Modifier = Modifier
) {
    if (addOns.isEmpty()) return

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("readonly_period_addons_list")
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Attached Add-Ons (${addOns.size})",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            addOns.forEach { addOn ->
                val icon = when (addOn.addOnType) {
                    PeriodAddOnType.LINKED_SPACE -> Icons.Default.Domain
                    PeriodAddOnType.FACILITY -> Icons.Default.MeetingRoom
                    else -> Icons.Default.Handyman
                }
                val typeLabel = when (addOn.addOnType) {
                    PeriodAddOnType.LINKED_SPACE -> "Space"
                    PeriodAddOnType.FACILITY -> "Facility"
                    else -> "Service"
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = addOn.nameSnapshot,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            val subline = if (addOn.selectedTimeRangesLabel.isNotBlank()) {
                                "$typeLabel • ${addOn.selectedTimeRangesLabel}"
                            } else {
                                typeLabel
                            }
                            Text(
                                text = subline,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "+$currency ${String.format(Locale.US, "%.2f", addOn.offerAmount)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

/**
 * Strictly Read-Only Q&A card displaying customer answers to provider-defined Additional Questions.
 * Shown in ProposalReviewScreen, FinalReviewScreen, and BookingSnapshotScreen.
 */
@Composable
fun ReadOnlyCustomQuestionAnswersCard(
    answers: List<CustomQuestionAnswerSnapshot>,
    modifier: Modifier = Modifier
) {
    if (answers.isEmpty()) return

    SectionSurfaceCard(
        title = "ADDITIONAL QUESTIONS (READ-ONLY)",
        modifier = modifier.testTag("readonly_custom_question_answers_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Answered at bid creation • Not editable during negotiation.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            answers.forEachIndexed { idx, ans ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = ans.questionText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = ans.formattedAnswer().ifBlank { "No answer provided" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (idx < answers.lastIndex) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        }
    }
}
