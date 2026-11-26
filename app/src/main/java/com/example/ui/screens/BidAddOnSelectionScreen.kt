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
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MeetingRoom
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
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.PeriodAddOnType
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.VenueCoverImage
import com.example.ui.components.VenuePhotoCarousel
import com.example.ui.customer.CustomerBiddingViewModel
import com.example.ui.customer.DraftAddOnUiItem
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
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
            // Top 2-Tab Bar: Details | Pricing & Bids
            PrimaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = {
                        Text(
                            text = "Details",
                            fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier.testTag("addon_picker_tab_details")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = {
                        Text(
                            text = "Pricing & Bids",
                            fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    modifier = Modifier.testTag("addon_picker_tab_pricing")
                )
            }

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
                // 2-Column Split Table: ~35% Left Item List | ~65% Right Active Tab Panel
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                ) {
                    // LEFT COLUMN (~35%): Selectable rows of Spaces or Facilities/Services
                    LazyColumn(
                        modifier = Modifier
                            .weight(0.35f)
                            .fillMaxHeight()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f))
                            .testTag("addon_picker_left_list"),
                        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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

                    // RIGHT COLUMN (~65%): Content based on active tab ("Details" vs "Pricing & Bids")
                    Column(
                        modifier = Modifier
                            .weight(0.65f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp)
                            .testTag("addon_picker_right_pane"),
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
                                        .filter { it.isAvailable && it.startTime in set }
                                        .map { it.startTime }
                                },
                                onSelectAllAvailable = {
                                    validationError = null
                                    draftSelectedSlots = selectedItem.slotOptions
                                        .filter { it.isAvailable }
                                        .map { it.startTime }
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

@Composable
private fun AddOnPickerLeftRow(
    item: DraftAddOnUiItem,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val coverUri = item.imageUris.firstOrNull()
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        item.isEnabledByCustomer -> StatusActive.copy(alpha = 0.65f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    val containerColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        item.isEnabledByCustomer -> StatusActiveContainer.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.surface
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("addon_picker_row_${item.key}")
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (!coverUri.isNullOrBlank()) {
                    VenueCoverImage(
                        coverImageUri = coverUri,
                        spaceType = item.spaceType,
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
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Text(
                text = item.name,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            val badgeText = when {
                item.isEnabledByCustomer -> "Added"
                !item.isAvailable -> "Unavailable"
                else -> "Open"
            }
            val badgeBg = when {
                item.isEnabledByCustomer -> StatusActiveContainer
                !item.isAvailable -> StatusErrorContainer
                else -> MaterialTheme.colorScheme.secondaryContainer
            }
            val badgeFg = when {
                item.isEnabledByCustomer -> StatusActive
                !item.isAvailable -> StatusError
                else -> MaterialTheme.colorScheme.onSecondaryContainer
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = badgeBg
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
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
            StatusBadgePill(
                label = if (item.isAvailable) "Available" else "Unavailable",
                containerColor = if (item.isAvailable) StatusActiveContainer else StatusErrorContainer,
                contentColor = if (item.isAvailable) StatusActive else StatusError
            )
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

    if (!item.isAvailable) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = StatusErrorContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = item.unavailableReason
                    ?: "${item.name} has no available slots overlapping your chosen main-space times.",
                style = MaterialTheme.typography.bodySmall,
                color = StatusError,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(12.dp)
            )
        }
        return
    }

    // Linked Main-Space Time Slot Selector Box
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
                    text = "Available Times (Main Space)",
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
                text = "Tap to choose only the time slots you want from your main space booking:",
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
                        selected = isPicked && slot.isAvailable,
                        enabled = slot.isAvailable,
                        onClick = { onToggleSlot(slot.startTime) },
                        label = {
                            Text(
                                text = if (slot.isAvailable) {
                                    "${slot.startTime}–${slot.endTime}"
                                } else {
                                    "${slot.startTime}–${slot.endTime} (Off)"
                                },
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
