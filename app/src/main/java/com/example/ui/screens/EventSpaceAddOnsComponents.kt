package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CatalogueCategory
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.CustomQuestionConfig
import com.example.data.model.CustomQuestionKind
import com.example.data.model.EventSpaceEntity
import com.example.data.model.OpenAnswerType
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.VenueCoverImage
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Step 1 Section A — Owner 2-tab Custom Question Builder (Open Field | Fixed Field).
 * Fixed-choice options use a '+' icon button and render below as single-column stacked rows
 * with RadioButton (Single-select) or Checkbox (Multi-select) preview.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomQuestionCreatorSection(
    onAddQuestion: (CustomQuestionConfig) -> Unit,
    modifier: Modifier = Modifier
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Open, 1 = Fixed
    var questionLabel by remember { mutableStateOf("") }
    var isRequired by remember { mutableStateOf(true) }
    var openAnswerType by remember { mutableStateOf(OpenAnswerType.SHORT_TEXT) }
    var fixedAllowMultiple by remember { mutableStateOf(false) }
    var draftOptionInput by remember { mutableStateOf("") }
    var fixedOptions by remember { mutableStateOf<List<String>>(emptyList()) }

    val canAddQuestion = questionLabel.isNotBlank() &&
        (activeTab == 0 || fixedOptions.size >= 2)

    SectionSurfaceCard(
        title = "ADDITIONAL QUESTIONS — CREATE QUESTION",
        modifier = modifier.testTag("custom_questions_builder_section")
    ) {
        Text(
            text = "Define optional or required questions customers answer when placing a bid. Answers are locked read-only once submitted.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        // 2-Tab Mode Switcher: Open Field | Fixed Field
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(0 to "Open Field", 1 to "Fixed Field").forEach { (idx, title) ->
                val selected = activeTab == idx
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(
                        if (selected) 1.5.dp else 1.dp,
                        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { activeTab = idx }
                        .testTag("question_builder_tab_$idx")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = questionLabel,
            onValueChange = { questionLabel = it },
            label = { Text("Question prompt *") },
            placeholder = {
                Text(
                    if (activeTab == 0) "e.g. What catering company will you bring?"
                    else "e.g. Preferred seating layout"
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("question_prompt_input"),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (activeTab == 0) {
            Text(
                text = "Expected Answer Format",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    OpenAnswerType.SHORT_TEXT to "Short text",
                    OpenAnswerType.LONG_TEXT to "Long text",
                    OpenAnswerType.NUMBER to "Number"
                ).forEach { (typeKey, label) ->
                    val selected = openAnswerType == typeKey
                    FilterChip(
                        selected = selected,
                        onClick = { openAnswerType = typeKey },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            selectedBorderColor = MaterialTheme.colorScheme.primary,
                            selectedBorderWidth = 1.dp
                        ),
                        modifier = Modifier.testTag("question_open_type_$typeKey")
                    )
                }
            }
        } else {
            Text(
                text = "Selection Behavior",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(false to "Single-select", true to "Multi-select").forEach { (multi, label) ->
                    val selected = fixedAllowMultiple == multi
                    FilterChip(
                        selected = selected,
                        onClick = { fixedAllowMultiple = multi },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            selectedBorderColor = MaterialTheme.colorScheme.primary,
                            selectedBorderWidth = 1.dp
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("question_fixed_multi_$multi")
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Option input + compact '+' IconButton (matching Specifications '+' pattern)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draftOptionInput,
                    onValueChange = { draftOptionInput = it },
                    label = { Text("Add answer option") },
                    placeholder = { Text("e.g. Banquet Rounds") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("question_fixed_option_input")
                )
                FilledIconButton(
                    onClick = {
                        val trimmed = draftOptionInput.trim()
                        if (trimmed.isNotBlank() && trimmed !in fixedOptions) {
                            fixedOptions = fixedOptions + trimmed
                            draftOptionInput = ""
                        }
                    },
                    enabled = draftOptionInput.isNotBlank(),
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("question_add_option_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add answer option"
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Stacked single-column answer rows with RadioButton (Single-select) or Checkbox (Multi-select)
            if (fixedOptions.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    fixedOptions.forEachIndexed { idx, opt ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("question_fixed_option_row_$idx")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (fixedAllowMultiple) {
                                    Checkbox(
                                        checked = false,
                                        onCheckedChange = null
                                    )
                                } else {
                                    RadioButton(
                                        selected = false,
                                        onClick = null
                                    )
                                }
                                Text(
                                    text = opt,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 4.dp)
                                )
                                IconButton(
                                    onClick = { fixedOptions = fixedOptions - opt },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove option $opt",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = "Add at least 2 answer options using + above.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Required question",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Customers must answer before submitting a bid.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = isRequired,
                onCheckedChange = { isRequired = it },
                modifier = Modifier.testTag("question_required_switch")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Button(
            onClick = {
                val cfg = CustomQuestionConfig(
                    questionText = questionLabel.trim(),
                    kind = if (activeTab == 0) CustomQuestionKind.OPEN else CustomQuestionKind.FIXED,
                    openAnswerType = openAnswerType,
                    allowMultipleSelections = fixedAllowMultiple,
                    fixedOptions = if (activeTab == 1) fixedOptions else emptyList(),
                    isRequired = isRequired
                )
                onAddQuestion(cfg)
                questionLabel = ""
                draftOptionInput = ""
                fixedOptions = emptyList()
            },
            enabled = canAddQuestion,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("add_custom_question_btn")
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Add Question", fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * Step 1 Section B — Standalone Read-Only Horizontal Carousel showing 1 added question at a time,
 * swipeable left/right with < 1 / N > controls, dot indicators, and an X button to remove the visible question.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddedQuestionsCarouselSection(
    questions: List<CustomQuestionConfig>,
    onRemoveQuestion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (questions.isEmpty()) return

    var lastQuestionCount by remember { mutableIntStateOf(questions.size) }
    val pagerState = rememberPagerState(pageCount = { questions.size })
    val scope = rememberCoroutineScope()

    LaunchedEffect(questions.size) {
        if (questions.size > lastQuestionCount && questions.isNotEmpty()) {
            pagerState.animateScrollToPage(questions.lastIndex)
        } else if (pagerState.currentPage >= questions.size && questions.isNotEmpty()) {
            pagerState.scrollToPage(questions.lastIndex)
        }
        lastQuestionCount = questions.size
    }

    SectionSurfaceCard(
        title = "ADDED QUESTIONS (${questions.size})",
        modifier = modifier.testTag("added_questions_carousel_section")
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Header: < 1 / N >  |  X remove button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                                }
                            },
                            enabled = pagerState.currentPage > 0,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("added_questions_prev_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous question"
                            )
                        }
                        Text(
                            text = "${pagerState.currentPage + 1} / ${questions.size}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        IconButton(
                            onClick = {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        (pagerState.currentPage + 1).coerceAtMost(questions.lastIndex)
                                    )
                                }
                            },
                            enabled = pagerState.currentPage < questions.lastIndex,
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("added_questions_next_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next question"
                            )
                        }
                    }

                    val currentQuestion = questions.getOrNull(pagerState.currentPage)
                    IconButton(
                        onClick = {
                            if (currentQuestion != null) {
                                onRemoveQuestion(currentQuestion.id)
                            }
                        },
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("remove_question_btn_${currentQuestion?.id ?: "none"}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove question",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }

                // Single-Card HorizontalPager (read-only)
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth()
                ) { page ->
                    val q = questions.getOrNull(page) ?: return@HorizontalPager
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("configured_question_card_${q.id}"),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = q.questionText,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val typeLabel = if (q.kind == CustomQuestionKind.OPEN) {
                                when (q.openAnswerType) {
                                    OpenAnswerType.LONG_TEXT -> "Open • Long text"
                                    OpenAnswerType.NUMBER -> "Open • Number"
                                    else -> "Open • Short text"
                                }
                            } else {
                                if (q.allowMultipleSelections) "Fixed • Multi-select" else "Fixed • Single-select"
                            }
                            StatusBadgePill(
                                label = typeLabel,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            StatusBadgePill(
                                label = if (q.isRequired) "Required" else "Optional",
                                containerColor = if (q.isRequired) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (q.isRequired) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (q.kind == CustomQuestionKind.FIXED && q.fixedOptions.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                q.fixedOptions.forEach { opt ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (q.allowMultipleSelections) {
                                            Checkbox(checked = false, onCheckedChange = null)
                                        } else {
                                            RadioButton(selected = false, onClick = null)
                                        }
                                        Text(
                                            text = opt,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (questions.size > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(questions.size) { idx ->
                            val active = idx == pagerState.currentPage
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .size(if (active) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outlineVariant
                                        }
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Step 3 — Additional Event Spaces Section:
 * Master enable toggle + Dropdown of existing configured spaces with Photo Thumbnail + Name card summaries.
 * No creation here — only linking already-configured event spaces.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdditionalEventSpacesDropdownSection(
    currentSpaceId: Long,
    allSpaces: List<EventSpaceEntity>,
    enabled: Boolean,
    linkedSpaceIds: List<Long>,
    onToggleEnabled: (Boolean) -> Unit,
    onAddLinkedSpace: (Long) -> Unit,
    onRemoveLinkedSpace: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val spacesById = remember(allSpaces) { allSpaces.associateBy { it.id } }
    val availableSpaces = remember(allSpaces, currentSpaceId, linkedSpaceIds) {
        allSpaces.filter { it.id != currentSpaceId && it.id !in linkedSpaceIds }
    }
    val selectedSpaces = remember(linkedSpaceIds, spacesById) {
        linkedSpaceIds.mapNotNull { spacesById[it] }
    }
    var dropdownExpanded by remember { mutableStateOf(false) }

    SectionSurfaceCard(
        title = "ADDITIONAL EVENT SPACES",
        modifier = modifier.testTag("additional_spaces_dropdown_section")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Enable Additional Event Spaces",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Offer existing configured event spaces that customers can attach to a booking period.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggleEnabled,
                modifier = Modifier.testTag("enable_additional_spaces_switch")
            )
        }

        AnimatedVisibility(visible = enabled) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (allSpaces.count { it.id != currentSpaceId } == 0) {
                    Text(
                        text = "Create another event space first to link it as an additional space.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    ExposedDropdownMenuBox(
                        expanded = dropdownExpanded,
                        onExpandedChange = {
                            if (availableSpaces.isNotEmpty()) {
                                dropdownExpanded = it
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = if (availableSpaces.isEmpty()) {
                                "All configured spaces added"
                            } else {
                                "Select an event space to attach..."
                            },
                            onValueChange = {},
                            readOnly = true,
                            enabled = availableSpaces.isNotEmpty(),
                            label = { Text("Add Event Space") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                                .testTag("additional_spaces_dropdown_field")
                        )

                        ExposedDropdownMenu(
                            expanded = dropdownExpanded,
                            onDismissRequest = { dropdownExpanded = false }
                        ) {
                            availableSpaces.forEach { candidate ->
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            VenueCoverImage(
                                                coverImageUri = candidate.allImageUris().firstOrNull() ?: candidate.coverImageUri,
                                                spaceType = candidate.spaceType,
                                                spaceName = candidate.name,
                                                modifier = Modifier
                                                    .size(44.dp)
                                                    .clip(RoundedCornerShape(8.dp))
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = candidate.name,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${candidate.spaceType} • ${candidate.currency} ${formatBriefPrice(candidate.startingPricePerSlot)}/slot",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        onAddLinkedSpace(candidate.id)
                                        dropdownExpanded = false
                                    },
                                    modifier = Modifier.testTag("additional_space_option_${candidate.id}")
                                )
                            }
                        }
                    }
                }

                // Linked space summary cards (Photo + Name + Remove)
                if (selectedSpaces.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        selectedSpaces.forEach { linked ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("linked_space_card_${linked.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    VenueCoverImage(
                                        coverImageUri = linked.allImageUris().firstOrNull() ?: linked.coverImageUri,
                                        spaceType = linked.spaceType,
                                        spaceName = linked.name,
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = linked.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${linked.spaceType} • Cap ${linked.capacity} • ${linked.currency} ${formatBriefPrice(linked.startingPricePerSlot)}/slot",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onRemoveLinkedSpace(linked.id) },
                                        modifier = Modifier.testTag("remove_linked_space_btn_${linked.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove ${linked.name}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Space-Owned Facilities & Services Section — reused in BOTH:
 * 1) Owner / Seller View -> Create / Edit Event Space (Step 3)
 * 2) Owner / Seller View -> Event Space Details (Management)
 *
 * Strictly isolated per Event Space (never inherited by or from linked Event Spaces).
 * Includes: Master Enable Toggle, Facility/Service Cards (Photo, Name, Type pill, Enable/Disable Switch,
 * View / Alter / Delete actions), and bottom "+ Add Facility / Service" button.
 */
@Composable
fun SpaceFacilitiesServicesSection(
    title: String = "FACILITIES & SERVICES",
    enabled: Boolean,
    items: List<CatalogueItemEntity>,
    canManageFacilities: Boolean = true,
    canManageServices: Boolean = true,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleItemDisabled: (CatalogueItemEntity, Boolean) -> Unit,
    onViewItem: (CatalogueItemEntity) -> Unit,
    onAlterItem: (CatalogueItemEntity) -> Unit,
    onDeleteItem: (CatalogueItemEntity) -> Unit,
    onAddFacilityOrService: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canManageAny = canManageFacilities || canManageServices
    SectionSurfaceCard(
        title = title,
        modifier = modifier.testTag("space_facilities_services_section")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Enable Facilities & Services",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Configure facilities and services specific to this event space only (not inherited by other spaces).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canManageAny) {
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggleEnabled,
                    modifier = Modifier.testTag("enable_facilities_services_switch")
                )
            } else {
                StatusBadgePill(
                    label = if (enabled) "Enabled" else "Disabled",
                    containerColor = if (enabled) StatusActiveContainer else StatusDisabledContainer,
                    contentColor = if (enabled) StatusActive else StatusDisabled
                )
            }
        }

        AnimatedVisibility(visible = enabled) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (items.isEmpty()) {
                    Text(
                        text = "No facilities or services configured for this event space yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    items.forEach { item ->
                        val canManageThisItem = if (item.category == CatalogueCategory.FACILITY) {
                            canManageFacilities
                        } else {
                            canManageServices
                        }
                        SpaceFacilityServiceCard(
                            item = item,
                            canManage = canManageThisItem,
                            onToggleDisabled = { disabledNow -> onToggleItemDisabled(item, disabledNow) },
                            onViewClick = { onViewItem(item) },
                            onAlterClick = { onAlterItem(item) },
                            onDeleteClick = { onDeleteItem(item) }
                        )
                    }
                }

                if (canManageAny) {
                    val addButtonLabel = when {
                        canManageFacilities && canManageServices -> "Add Facility / Service"
                        canManageFacilities -> "Add Facility"
                        else -> "Add Service"
                    }
                    // Bottom full-width button -> Icon + descriptive words
                    Button(
                        onClick = onAddFacilityOrService,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_facility_service_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(addButtonLabel, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun SpaceFacilityServiceCard(
    item: CatalogueItemEntity,
    canManage: Boolean = true,
    onToggleDisabled: (Boolean) -> Unit,
    onViewClick: () -> Unit,
    onAlterClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isActive = !item.isDisabled
    val isFacility = item.category == CatalogueCategory.FACILITY
    val dimmedAlpha = if (isActive) 1f else 0.58f

    Surface(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = if (isActive) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        modifier = Modifier
            .fillMaxWidth()
            .testTag("facility_service_card_${item.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                VenueCoverImage(
                    coverImageUri = item.allImageUris().firstOrNull(),
                    spaceType = if (isFacility) "Indoor" else "Hybrid",
                    spaceName = item.name,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .graphicsLayer { alpha = dimmedAlpha }
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = dimmedAlpha },
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusBadgePill(
                            label = if (isFacility) "Facility" else "Service",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        StatusBadgePill(
                            label = if (isActive) "Active" else "Disabled",
                            containerColor = if (isActive) StatusActiveContainer else StatusDisabledContainer,
                            contentColor = if (isActive) StatusActive else StatusDisabled
                        )
                    }
                    Text(
                        text = item.pricingSummaryLabel(),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (canManage) {
                    Switch(
                        checked = isActive,
                        onCheckedChange = { activeNow -> onToggleDisabled(!activeNow) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StatusActive,
                            checkedTrackColor = StatusActiveContainer
                        ),
                        modifier = Modifier.testTag("facility_toggle_switch_${item.id}")
                    )
                }
            }

            // Action row: remove Alter/Delete when user lacks manage permission
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onViewClick,
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("facility_view_btn_${item.id}")
                ) {
                    Text("View", maxLines = 1, softWrap = false)
                }
                if (canManage) {
                    OutlinedButton(
                        onClick = onAlterClick,
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("facility_alter_btn_${item.id}")
                    ) {
                        Text("Alter", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = onDeleteClick,
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("facility_delete_btn_${item.id}")
                    ) {
                        Text(
                            text = "Delete",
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

/**
 * Reusable read-only card showing linked Additional Event Spaces and space-owned Facilities & Services
 * on Customer Event Space Detail (and linked Additional Spaces on Owner Event Space Detail).
 * Private minimum bids are NEVER shown when showOwnerPrivatePricing = false.
 */
@Composable
fun ReadOnlyLinkedAddOnsCard(
    title: String,
    linkedSpaces: List<EventSpaceEntity>,
    linkedCatalogueItems: List<CatalogueItemEntity>,
    showOwnerPrivatePricing: Boolean,
    modifier: Modifier = Modifier
) {
    val facilities = remember(linkedCatalogueItems) {
        linkedCatalogueItems.filter { it.category == CatalogueCategory.FACILITY }
    }
    val services = remember(linkedCatalogueItems) {
        linkedCatalogueItems.filter { it.category == CatalogueCategory.SERVICE }
    }

    SectionSurfaceCard(title = title, modifier = modifier) {
        if (linkedSpaces.isEmpty() && linkedCatalogueItems.isEmpty()) {
            Text(
                text = "No optional additional spaces, facilities, or services configured.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@SectionSurfaceCard
        }

        if (linkedSpaces.isNotEmpty()) {
            Text(
                text = "Additional Event Spaces",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                linkedSpaces.forEach { linked ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            VenueCoverImage(
                                coverImageUri = linked.allImageUris().firstOrNull() ?: linked.coverImageUri,
                                spaceType = linked.spaceType,
                                spaceName = linked.name,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = linked.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${linked.spaceType} • Cap ${linked.capacity} • From ${linked.currency} ${formatBriefPrice(linked.startingPricePerSlot)}/slot",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            if (facilities.isNotEmpty() || services.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        if (facilities.isNotEmpty()) {
            Text(
                text = "Optional Facilities",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                facilities.forEach { item ->
                    ReadOnlyCatalogueSummaryRow(
                        item = item,
                        showOwnerPrivatePricing = showOwnerPrivatePricing
                    )
                }
            }
            if (services.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }

        if (services.isNotEmpty()) {
            Text(
                text = "Optional Services",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                services.forEach { item ->
                    ReadOnlyCatalogueSummaryRow(
                        item = item,
                        showOwnerPrivatePricing = showOwnerPrivatePricing
                    )
                }
            }
        }
    }
}

@Composable
private fun ReadOnlyCatalogueSummaryRow(
    item: CatalogueItemEntity,
    showOwnerPrivatePricing: Boolean
) {
    val isFacility = item.category == CatalogueCategory.FACILITY
    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            VenueCoverImage(
                coverImageUri = item.allImageUris().firstOrNull(),
                spaceType = if (isFacility) "Indoor" else "Hybrid",
                spaceName = item.name,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                if (item.description.isNotBlank()) {
                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val pricingText = buildString {
                    append(item.pricingSummaryLabel())
                    if (showOwnerPrivatePricing && item.minAcceptablePrice != null) {
                        append(" • Private min: ${item.currency} ${formatBriefPrice(item.minAcceptablePrice)}")
                    }
                }
                Text(
                    text = pricingText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

/**
 * Read-only list of configured Custom Questions for Owner Event Space Detail.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReadOnlyCustomQuestionsConfigCard(
    title: String,
    questions: List<CustomQuestionConfig>,
    modifier: Modifier = Modifier
) {
    SectionSurfaceCard(title = title, modifier = modifier) {
        if (questions.isEmpty()) {
            Text(
                text = "No additional bidder questions configured.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                questions.forEachIndexed { idx, q ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Default.Quiz,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${idx + 1}. ${q.questionText}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val kindText = if (q.kind == CustomQuestionKind.OPEN) {
                                        when (q.openAnswerType) {
                                            OpenAnswerType.LONG_TEXT -> "Open • Long text"
                                            OpenAnswerType.NUMBER -> "Open • Number"
                                            else -> "Open • Short text"
                                        }
                                    } else {
                                        if (q.allowMultipleSelections) "Fixed • Multi-select" else "Fixed • Single-select"
                                    }
                                    StatusBadgePill(
                                        label = kindText,
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    StatusBadgePill(
                                        label = if (q.isRequired) "Required" else "Optional",
                                        containerColor = if (q.isRequired) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                        contentColor = if (q.isRequired) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (q.kind == CustomQuestionKind.FIXED && q.fixedOptions.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        q.fixedOptions.forEach { opt ->
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (q.allowMultipleSelections) {
                                                    Checkbox(checked = false, onCheckedChange = null)
                                                } else {
                                                    RadioButton(selected = false, onClick = null)
                                                }
                                                Text(
                                                    text = opt,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatBriefPrice(amount: Double): String {
    return if (amount % 1.0 == 0.0) {
        String.format(Locale.US, "%.0f", amount)
    } else {
        String.format(Locale.US, "%.2f", amount)
    }
}
