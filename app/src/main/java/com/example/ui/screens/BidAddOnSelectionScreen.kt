package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PeriodAddOnType
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.VenuePhotoCarousel
import com.example.ui.customer.CustomerBiddingViewModel
import com.example.ui.customer.DraftAddOnUiItem
import com.example.ui.theme.StatusActive
import java.util.Locale

enum class BidAddOnPickerMode {
    ADDITIONAL_SPACES,
    FACILITIES_AND_SERVICES
}

/**
 * Customer View dedicated 2-tab ("Details" | "Pricing & Bids") + 2-column split selection page
 * for configuring either Additional Event Spaces or Space-Owned Facilities & Services during Bid Creation.
 *
 * Column ratio: ~35% Left (selectable rows of spaces or facilities/services) / ~65% Right (active tab panel).
 * Supports deep-linking directly to a specific row & tab when opened from a saved summary card on Place a Bid.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NegotiationAddOnSelectionScreen(
    viewModel: com.example.ui.negotiation.NegotiationViewModel,
    mode: BidAddOnPickerMode,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.reviewUiState.collectAsStateWithLifecycle()
    val draft = uiState.alterationDraft

    val items = remember(uiState.alterationAvailableAddOns, mode) {
        when (mode) {
            BidAddOnPickerMode.ADDITIONAL_SPACES ->
                uiState.alterationAvailableAddOns.filter { it.addOnType == PeriodAddOnType.LINKED_SPACE }
            BidAddOnPickerMode.FACILITIES_AND_SERVICES ->
                uiState.alterationAvailableAddOns.filter { it.addOnType != PeriodAddOnType.LINKED_SPACE }
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var selectedItemKey by remember(items.map { it.key }) {
        mutableStateOf(items.firstOrNull()?.key)
    }

    val selectedItem = items.firstOrNull { it.key == selectedItemKey } ?: items.firstOrNull()

    var draftSelectedSlots by remember(selectedItem?.key) {
        mutableStateOf(
            selectedItem?.let { item ->
                if (item.selectedSlotStartTimes.isNotEmpty()) {
                    item.selectedSlotStartTimes
                } else {
                    item.slotOptions.filter { it.isAvailable }.map { it.startTime }
                }
            }.orEmpty()
        )
    }
    var draftTotalOfferText by remember(selectedItem?.key) {
        mutableStateOf(
            selectedItem?.let { item ->
                if (item.isEnabledByCustomer && item.offerText.isNotBlank()) {
                    item.offerText
                } else {
                    val live = viewModel.calculateAlterationAddOnStartingPrice(
                        item.key,
                        if (item.selectedSlotStartTimes.isNotEmpty()) {
                            item.selectedSlotStartTimes
                        } else {
                            item.slotOptions.filter { it.isAvailable }.map { it.startTime }
                        }
                    )
                    if (live > 0.0) String.format(Locale.US, "%.2f", live) else "0.00"
                }
            }.orEmpty()
        )
    }
    var hasUserEditedOffer by remember(selectedItem?.key) {
        mutableStateOf(selectedItem?.isEnabledByCustomer == true)
    }
    var validationError by remember(selectedItem?.key) { mutableStateOf<String?>(null) }

    val liveStartingPrice = remember(selectedItem?.key, draftSelectedSlots, uiState.alterationAvailableAddOns) {
        selectedItem?.let { viewModel.calculateAlterationAddOnStartingPrice(it.key, draftSelectedSlots) } ?: 0.0
    }
    LaunchedEffect(selectedItem?.key, draftSelectedSlots, liveStartingPrice) {
        val item = selectedItem ?: return@LaunchedEffect
        if (!item.isBiddingEnabled || !hasUserEditedOffer) {
            draftTotalOfferText = String.format(Locale.US, "%.2f", liveStartingPrice)
        }
    }

    val pageTitle = when (mode) {
        BidAddOnPickerMode.ADDITIONAL_SPACES -> "Add Additional Event Space"
        BidAddOnPickerMode.FACILITIES_AND_SERVICES -> "Add Facility / Service"
    }

    BackHandler {
        onNavigateBack()
    }

    Scaffold(
        modifier = modifier.testTag("negotiation_addon_selection_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = pageTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val modePrefix = if (uiState.isOwnerView) "OWNER / SELLER MODE" else "CUSTOMER MODE"
                        val dateDisplay = draft?.dateIso?.let {
                            com.example.data.schedule.ScheduleSlotCalculator.formatFullDateDisplay(it)
                        } ?: ""
                        Text(
                            text = "$modePrefix • $dateDisplay",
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
                        modifier = Modifier.testTag("negotiation_addon_selection_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Edit Booking Period"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (items.isEmpty() || selectedItem == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (draft?.selectedSlotStartTimes.isNullOrEmpty()) {
                            "Select at least one time slot on the main event space first."
                        } else {
                            "No additional options are currently enabled for this event space."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .weight(0.35f)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surface)
                            .testTag("negotiation_addon_picker_left_list"),
                        contentPadding = PaddingValues(0.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        items(items, key = { it.key }) { item ->
                            AddOnPickerLeftRow(
                                item = item,
                                isSelected = item.key == selectedItem.key,
                                onClick = {
                                    selectedItemKey = item.key
                                    validationError = null
                                }
                            )
                        }
                    }

                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Column(
                        modifier = Modifier
                            .weight(0.65f)
                            .fillMaxHeight()
                            .testTag("negotiation_addon_picker_right_pane")
                    ) {
                        val switchLabels = listOf("Details", "Pricing")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .background(MaterialTheme.colorScheme.surface),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            switchLabels.forEachIndexed { index, label ->
                                val isActiveTab = selectedTab == index
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(
                                            if (isActiveTab) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
                                        )
                                        .clickable { selectedTab = index }
                                        .testTag(
                                            if (index == 0) "negotiation_addon_tab_details" else "negotiation_addon_tab_pricing"
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isActiveTab) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isActiveTab) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (index < switchLabels.lastIndex) {
                                    VerticalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }

                        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (selectedTab == 0) {
                                AddOnPickerDetailsPane(
                                    item = selectedItem,
                                    onOpenPricingTab = { selectedTab = 1 }
                                )
                            } else {
                                AddOnPickerPricingPane(
                                    item = selectedItem,
                                    selectedSlotStarts = draftSelectedSlots,
                                    liveStartingPrice = liveStartingPrice,
                                    totalOfferText = draftTotalOfferText,
                                    validationError = validationError,
                                    onToggleSlot = { startTime ->
                                        validationError = null
                                        val set = draftSelectedSlots.toMutableSet()
                                        if (!set.add(startTime)) set.remove(startTime)
                                        draftSelectedSlots = selectedItem.slotOptions
                                            .filter { it.startTime in set }
                                            .map { it.startTime }
                                    },
                                    onSelectAllAvailable = {
                                        validationError = null
                                        draftSelectedSlots = selectedItem.slotOptions.map { it.startTime }
                                    },
                                    onOfferTextChanged = { text ->
                                        hasUserEditedOffer = true
                                        validationError = null
                                        draftTotalOfferText = text
                                    },
                                    onSave = {
                                        val error = viewModel.saveAlterationAddOnFromPicker(
                                            key = selectedItem.key,
                                            selectedSlotStartTimes = draftSelectedSlots,
                                            offerText = draftTotalOfferText
                                        )
                                        if (error != null) {
                                            validationError = error
                                        } else {
                                            onNavigateBack()
                                        }
                                    },
                                    onRemove = {
                                        viewModel.removeAlterationAddOnFromPicker(selectedItem.key)
                                        onNavigateBack()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BidAddOnSelectionScreen(
    viewModel: CustomerBiddingViewModel,
    mode: BidAddOnPickerMode,
    initialSelectedItemKey: String?,
    initialTabIndex: Int,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.bidSubmissionUiState.collectAsStateWithLifecycle()

    val items = remember(uiState.draftAddOns, mode) {
        when (mode) {
            BidAddOnPickerMode.ADDITIONAL_SPACES ->
                uiState.draftAddOns.filter { it.addOnType == PeriodAddOnType.LINKED_SPACE }
            BidAddOnPickerMode.FACILITIES_AND_SERVICES ->
                uiState.draftAddOns.filter { it.addOnType != PeriodAddOnType.LINKED_SPACE }
        }
    }

    var selectedTab by remember(initialTabIndex) { mutableIntStateOf(initialTabIndex.coerceIn(0, 1)) }
    var selectedItemKey by remember(initialSelectedItemKey, items.map { it.key }) {
        val preferred = initialSelectedItemKey?.takeIf { key -> items.any { it.key == key } }
        mutableStateOf(preferred ?: items.firstOrNull()?.key)
    }

    val selectedItem = items.firstOrNull { it.key == selectedItemKey } ?: items.firstOrNull()

    // Local editing state for whichever item is currently highlighted in the left column
    var draftSelectedSlots by remember(selectedItem?.key) {
        mutableStateOf(
            selectedItem?.let { item ->
                if (item.selectedSlotStartTimes.isNotEmpty()) {
                    item.selectedSlotStartTimes
                } else {
                    item.slotOptions.filter { it.isAvailable }.map { it.startTime }
                }
            }.orEmpty()
        )
    }
    var draftTotalOfferText by remember(selectedItem?.key) {
        mutableStateOf(
            selectedItem?.let { item ->
                if (item.isEnabledByCustomer && item.offerText.isNotBlank()) {
                    item.offerText
                } else {
                    val live = viewModel.calculateAddOnStartingPrice(
                        item.key,
                        if (item.selectedSlotStartTimes.isNotEmpty()) {
                            item.selectedSlotStartTimes
                        } else {
                            item.slotOptions.filter { it.isAvailable }.map { it.startTime }
                        }
                    )
                    if (live > 0.0) String.format(Locale.US, "%.2f", live) else ""
                }
            }.orEmpty()
        )
    }
    var hasUserEditedOffer by remember(selectedItem?.key) {
        mutableStateOf(selectedItem?.isEnabledByCustomer == true)
    }
    var validationError by remember(selectedItem?.key) { mutableStateOf<String?>(null) }

    // Keep live starting price synced as slots are toggled unless user explicitly typed a custom offer
    val liveStartingPrice = remember(selectedItem?.key, draftSelectedSlots, uiState.draftAddOns) {
        selectedItem?.let { viewModel.calculateAddOnStartingPrice(it.key, draftSelectedSlots) } ?: 0.0
    }
    LaunchedEffect(selectedItem?.key, draftSelectedSlots, liveStartingPrice) {
        val item = selectedItem ?: return@LaunchedEffect
        if (!item.isBiddingEnabled || !hasUserEditedOffer) {
            draftTotalOfferText = if (liveStartingPrice > 0.0) {
                String.format(Locale.US, "%.2f", liveStartingPrice)
            } else {
                ""
            }
        }
    }

    val pageTitle = when (mode) {
        BidAddOnPickerMode.ADDITIONAL_SPACES -> "Additional Event Spaces"
        BidAddOnPickerMode.FACILITIES_AND_SERVICES -> "Additional Facilities & Services"
    }

    BackHandler {
        onNavigateBack()
    }

    Scaffold(
        modifier = modifier.testTag("bid_addon_selection_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = pageTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "CUSTOMER MODE • ${uiState.draftDateDisplay.ifBlank { uiState.draftDateIso }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("bid_addon_selection_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to bid form"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (items.isEmpty() || selectedItem == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (uiState.selectedSlotStartTimes.isEmpty()) {
                            "Select at least one time slot on the main event space first."
                        } else {
                            "No options are currently enabled for this event space."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                // 2-Column Split Table: ~35% Left Name List | ~65% Right Column (Connected Details/Pricing Switch + Pane)
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                ) {
                    // LEFT COLUMN (~35%): Flat edge-to-edge name-only rows separated by a single border
                    LazyColumn(
                        modifier = Modifier
                            .weight(0.35f)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surface)
                            .testTag("addon_picker_left_list"),
                        contentPadding = PaddingValues(0.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        items(items, key = { it.key }) { item ->
                            val isRowSelected = item.key == selectedItem.key
                            AddOnPickerLeftRow(
                                item = item,
                                isSelected = isRowSelected,
                                onClick = {
                                    selectedItemKey = item.key
                                    validationError = null
                                }
                            )
                        }
                    }

                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // RIGHT COLUMN (~65%): Square, full-width, flush-bottom connected switches strictly over 2nd column
                    Column(
                        modifier = Modifier
                            .weight(0.65f)
                            .fillMaxHeight()
                            .testTag("addon_picker_right_pane")
                    ) {
                        val switchLabels = listOf("Details", "Pricing")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .background(MaterialTheme.colorScheme.surface)
                                .testTag("addon_picker_segmented_switch"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            switchLabels.forEachIndexed { index, label ->
                                val isActiveTab = selectedTab == index
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .background(
                                            if (isActiveTab) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            }
                                        )
                                        .clickable { selectedTab = index }
                                        .testTag(
                                            if (index == 0) "addon_picker_tab_details" else "addon_picker_tab_pricing"
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isActiveTab) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isActiveTab) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (index < switchLabels.lastIndex) {
                                    VerticalDivider(
                                        thickness = 1.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant
                                    )
                                }
                            }
                        }

                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        )

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (selectedTab == 0) {
                                AddOnPickerDetailsPane(
                                    item = selectedItem,
                                    onOpenPricingTab = { selectedTab = 1 }
                                )
                            } else {
                                AddOnPickerPricingPane(
                                    item = selectedItem,
                                    selectedSlotStarts = draftSelectedSlots,
                                    liveStartingPrice = liveStartingPrice,
                                    totalOfferText = draftTotalOfferText,
                                    validationError = validationError,
                                    onToggleSlot = { startTime ->
                                        validationError = null
                                        val set = draftSelectedSlots.toMutableSet()
                                        if (!set.add(startTime)) set.remove(startTime)
                                        draftSelectedSlots = selectedItem.slotOptions
                                            .filter { it.startTime in set }
                                            .map { it.startTime }
                                    },
                                    onSelectAllAvailable = {
                                        validationError = null
                                        draftSelectedSlots = selectedItem.slotOptions.map { it.startTime }
                                    },
                                    onOfferTextChanged = { text ->
                                        hasUserEditedOffer = true
                                        validationError = null
                                        draftTotalOfferText = text
                                    },
                                    onSave = {
                                        val error = viewModel.saveDraftAddOnSelection(
                                            key = selectedItem.key,
                                            selectedSlotStartTimes = draftSelectedSlots,
                                            offerText = draftTotalOfferText
                                        )
                                        if (error != null) {
                                            validationError = error
                                        } else {
                                            onNavigateBack()
                                        }
                                    },
                                    onRemove = {
                                        viewModel.removeDraftAddOnSelection(selectedItem.key)
                                        onNavigateBack()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddOnPickerLeftRow(
    item: DraftAddOnUiItem,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(containerColor)
            .clickable(onClick = onClick)
            .testTag("addon_picker_row_${item.key}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (item.isEnabledByCustomer) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Added",
                    tint = StatusActive,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddOnPickerDetailsPane(
    item: DraftAddOnUiItem,
    onOpenPricingTab: () -> Unit
) {
    VenuePhotoCarousel(
        imageUris = item.imageUris,
        spaceType = item.spaceType,
        spaceName = item.name,
        height = 140.dp,
        testTagPrefix = "addon_picker_detail_photo_${item.key}"
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = item.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusBadgePill(
                label = when (item.addOnType) {
                    PeriodAddOnType.LINKED_SPACE -> "Additional Space"
                    PeriodAddOnType.FACILITY -> "Facility"
                    else -> "Service"
                },
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
            if (item.isEnabledByCustomer) {
                StatusBadgePill(
                    label = "Added to Bid",
                    containerColor = StatusActive,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = "Starting Rate",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = item.unitPricingSummary.ifBlank { item.pricingSummary },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }

    if (item.description.isNotBlank()) {
        Text(
            text = item.description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }

    if (item.addOnType == PeriodAddOnType.LINKED_SPACE) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Space Info",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "${item.spaceType} • Up to ${item.capacity ?: 0} guests",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (item.address.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = item.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (item.tags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item.tags.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (item.customSpecs.isNotEmpty()) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Specifications",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            item.customSpecs.forEach { (k, v) ->
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = k,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = v,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(4.dp))
    Button(
        onClick = onOpenPricingTab,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("addon_picker_go_to_pricing_btn")
    ) {
        Icon(
            imageVector = Icons.Default.Tune,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Set Times & Price", fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddOnPickerPricingPane(
    item: DraftAddOnUiItem,
    selectedSlotStarts: List<String>,
    liveStartingPrice: Double,
    totalOfferText: String,
    validationError: String?,
    onToggleSlot: (String) -> Unit,
    onSelectAllAvailable: () -> Unit,
    onOfferTextChanged: (String) -> Unit,
    onSave: () -> Unit,
    onRemove: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = item.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Rate: ${item.unitPricingSummary.ifBlank { item.pricingSummary }}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold
        )
    }

    // Linked Main-Space Time Slot Selector Box (freely shows all chosen slots for that day)
    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Chosen Times (Main Space)",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onSelectAllAvailable,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                    modifier = Modifier.testTag("addon_picker_select_all_slots_btn")
                ) {
                    Text("All", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }

            Text(
                text = "Tap to choose any of the time slots selected for your main space:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item.slotOptions.forEach { slot ->
                    val isPicked = slot.startTime in selectedSlotStarts
                    FilterChip(
                        selected = isPicked,
                        onClick = { onToggleSlot(slot.startTime) },
                        label = {
                            Text(
                                text = "${slot.startTime}–${slot.endTime}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isPicked) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        leadingIcon = null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("addon_picker_slot_${item.key}_${slot.startTime}")
                    )
                }
            }
        }
    }

    // Derived Starting Subtotal for Chosen Times
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = "Chosen slots: ${selectedSlotStarts.size}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = "Starting total: ${item.currency} ${String.format(Locale.US, "%.2f", liveStartingPrice)}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }

    // Total Amount Input
    OutlinedTextField(
        value = totalOfferText,
        onValueChange = onOfferTextChanged,
        enabled = item.isBiddingEnabled && selectedSlotStarts.isNotEmpty(),
        label = {
            Text(
                if (item.isBiddingEnabled) {
                    "Total Amount (${item.currency})"
                } else {
                    "Fixed Total (${item.currency})"
                }
            )
        },
        prefix = { Text("${item.currency} ") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("addon_picker_total_amount_input")
    )

    if (validationError != null) {
        Text(
            text = validationError,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.testTag("addon_picker_error_text")
        )
    }

    // Full-width Save CTA
    Button(
        onClick = onSave,
        enabled = selectedSlotStarts.isNotEmpty(),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("addon_picker_save_btn")
    ) {
        Icon(
            imageVector = Icons.Default.Check,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text("Save", fontWeight = FontWeight.Bold)
    }

    if (item.isEnabledByCustomer) {
        OutlinedButton(
            onClick = onRemove,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("addon_picker_remove_btn")
        ) {
            Icon(
                imageVector = Icons.Default.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Remove", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
        }
    }
}
