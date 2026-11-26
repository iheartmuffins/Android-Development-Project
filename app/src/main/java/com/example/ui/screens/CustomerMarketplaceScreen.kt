package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.EventSpaceEntity
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.VenueCoverImage
import com.example.ui.components.VenuePrimaryTopBar
import com.example.ui.customer.CustomerBiddingViewModel
import com.example.ui.customer.MarketplaceSortOption
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer
import com.example.ui.theme.StatusNegotiation
import com.example.ui.theme.StatusNegotiationContainer
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomerMarketplaceScreen(
    viewModel: CustomerBiddingViewModel,
    onSwitchToOwnerMode: () -> Unit,
    onSelectSpace: (EventSpaceEntity) -> Unit,
    onOpenFilters: () -> Unit,
    embeddedInShell: Boolean = false,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.marketplaceUiState.collectAsStateWithLifecycle()
    val filter = uiState.filterState

    val hasDeepActiveChips = filter.dateFromIso != null ||
        filter.dateToIso != null ||
        filter.timeFrom != null ||
        filter.timeTo != null ||
        filter.selectedSpaceTypes.isNotEmpty() ||
        filter.minGuests != null ||
        filter.maxGuests != null ||
        filter.minPricePerSlot != null ||
        filter.maxPricePerSlot != null ||
        filter.sortOption != MarketplaceSortOption.RECOMMENDED

    val bodyContent: @Composable (Modifier) -> Unit = { contentModifier ->
        Column(
            modifier = contentModifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Sticky Search + Checkbox Filter Tabs + Active Deep Filter Chips Header
            Surface(
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = { viewModel.updateSearchQuery(it) },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.customer_search_placeholder),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingIcon = {
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(
                                        onClick = { viewModel.updateSearchQuery("") },
                                        modifier = Modifier.testTag("customer_search_clear_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Clear search"
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("customer_search_input")
                        )

                        // Right-end compact icon-only Filter button (per Button Labelling Uniformity Rule)
                        Box(contentAlignment = Alignment.TopEnd) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (uiState.activeFilterCount > 0) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (uiState.activeFilterCount > 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                            ) {
                                IconButton(
                                    onClick = onOpenFilters,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .testTag("customer_filter_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Tune,
                                        contentDescription = stringResource(R.string.customer_filter_cd),
                                        tint = if (uiState.activeFilterCount > 0) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                            if (uiState.activeFilterCount > 0) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .padding(top = 4.dp, end = 4.dp)
                                        .size(18.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (uiState.activeFilterCount > 9) "9+" else uiState.activeFilterCount.toString(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Highlight-only multi-select tags directly below Search Bar (Event Tags + Space Attributes & Specs)
                    if (uiState.availableTags.isNotEmpty() || uiState.availableAttributeKeys.isNotEmpty()) {
                        val hasQuickSelection = filter.selectedTags.isNotEmpty() ||
                            filter.selectedAttributeKeys.isNotEmpty()

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("customer_quick_checkbox_tabs")
                        ) {
                            if (hasQuickSelection) {
                                item(key = "quick_clear_btn") {
                                    FilterChip(
                                        selected = false,
                                        onClick = { viewModel.clearHomepageQuickChips() },
                                        label = {
                                            Text(
                                                text = "Clear",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Clear selected tags",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        modifier = Modifier.testTag("customer_quick_tabs_clear")
                                    )
                                }
                            }

                            items(uiState.availableTags, key = { "quick_tag_$it" }) { tag ->
                                val isSelected = tag in filter.selectedTags
                                HomepageTagFilterChip(
                                    label = tag,
                                    selected = isSelected,
                                    onClick = { viewModel.toggleTagFilter(tag) },
                                    testTag = "explore_tag_tab_$tag"
                                )
                            }

                            items(uiState.availableAttributeKeys, key = { "quick_attr_$it" }) { attr ->
                                val isSelected = attr in filter.selectedAttributeKeys
                                HomepageTagFilterChip(
                                    label = attr,
                                    selected = isSelected,
                                    onClick = { viewModel.toggleAttributeFilter(attr) },
                                    testTag = "explore_attr_tab_$attr"
                                )
                            }
                        }
                    }

                    // Active deep filter chips strip (Date Range, Time Slots, Guests, Price, Payment/Reservation, Type, Sort)
                    if (hasDeepActiveChips) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.testTag("customer_active_filters_row")
                        ) {
                            if (filter.dateFromIso != null || filter.dateToIso != null) {
                                item(key = "date_chip") {
                                    val dateLabel = when {
                                        filter.dateFromIso != null && filter.dateToIso != null ->
                                            "Dates: ${ScheduleSlotCalculator.formatFullDateDisplay(filter.dateFromIso)} – ${ScheduleSlotCalculator.formatFullDateDisplay(filter.dateToIso)}"
                                        filter.dateFromIso != null ->
                                            "From: ${ScheduleSlotCalculator.formatFullDateDisplay(filter.dateFromIso)}"
                                        else ->
                                            "Until: ${ScheduleSlotCalculator.formatFullDateDisplay(filter.dateToIso!!)}"
                                    }
                                    RemovableFilterChip(
                                        label = dateLabel,
                                        onRemove = { viewModel.clearDateRangeFilter() }
                                    )
                                }
                            }
                            if (filter.timeFrom != null || filter.timeTo != null) {
                                item(key = "time_chip") {
                                    val timeLabel = when {
                                        filter.timeFrom != null && filter.timeTo != null ->
                                            "Time: ${filter.timeFrom} – ${filter.timeTo}"
                                        filter.timeFrom != null -> "From ${filter.timeFrom}"
                                        else -> "Until ${filter.timeTo}"
                                    }
                                    RemovableFilterChip(
                                        label = timeLabel,
                                        onRemove = { viewModel.clearTimeWindowFilter() }
                                    )
                                }
                            }
                            items(filter.selectedSpaceTypes.toList(), key = { "type_$it" }) { type ->
                                RemovableFilterChip(
                                    label = type,
                                    onRemove = { viewModel.removeSpaceTypeFilter(type) }
                                )
                            }
                            if (filter.minGuests != null || filter.maxGuests != null) {
                                item(key = "guests_range") {
                                    val label = when {
                                        filter.minGuests != null && filter.maxGuests != null ->
                                            "Guests: ${filter.minGuests}–${filter.maxGuests}"
                                        filter.minGuests != null -> "Guests: ${filter.minGuests}+"
                                        else -> "Guests: up to ${filter.maxGuests}"
                                    }
                                    RemovableFilterChip(
                                        label = label,
                                        onRemove = { viewModel.clearGuestsRange() }
                                    )
                                }
                            }
                            if (filter.minPricePerSlot != null || filter.maxPricePerSlot != null) {
                                item(key = "price_range") {
                                    val minStr = filter.minPricePerSlot?.let { formatCompactPrice(it) }
                                    val maxStr = filter.maxPricePerSlot?.let { formatCompactPrice(it) }
                                    val label = when {
                                        minStr != null && maxStr != null -> "Price: $minStr–$maxStr/slot"
                                        minStr != null -> "Price: $minStr+/slot"
                                        else -> "Price: up to $maxStr/slot"
                                    }
                                    RemovableFilterChip(
                                        label = label,
                                        onRemove = { viewModel.clearPriceRange() }
                                    )
                                }
                            }
                            if (filter.sortOption != MarketplaceSortOption.RECOMMENDED) {
                                item(key = "sort_opt") {
                                    RemovableFilterChip(
                                        label = filter.sortOption.label,
                                        onRemove = { viewModel.resetSortOption() }
                                    )
                                }
                            }
                            if (uiState.activeFilterCount >= 2) {
                                item(key = "clear_all_chip") {
                                    InputChip(
                                        selected = false,
                                        onClick = { viewModel.clearAllFilters() },
                                        label = { Text("Clear All") },
                                        modifier = Modifier.testTag("customer_clear_all_chips_btn")
                                    )
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            // Marketplace Body
            Box(modifier = Modifier.fillMaxSize()) {
                when {
                    uiState.isLoading -> {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    uiState.totalActiveSpaces == 0 -> {
                        MarketplaceEmptyState(
                            hasActiveFilters = false,
                            onClearFilters = {}
                        )
                    }
                    uiState.filteredSpaces.isEmpty() -> {
                        MarketplaceEmptyState(
                            hasActiveFilters = true,
                            onClearFilters = { viewModel.clearAllFilters() }
                        )
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(if (embeddedInShell) Modifier else Modifier.navigationBarsPadding()),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            item {
                                Text(
                                    text = "${uiState.filteredSpaces.size} active ${if (uiState.filteredSpaces.size == 1) "space" else "spaces"} available",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            items(
                                items = uiState.filteredSpaces,
                                key = { it.id }
                            ) { space ->
                                CustomerMarketplaceCard(
                                    space = space,
                                    onClick = { onSelectSpace(space) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (embeddedInShell) {
        bodyContent(modifier.testTag("customer_marketplace_screen"))
    } else {
        Scaffold(
            modifier = modifier.testTag("customer_marketplace_screen"),
            topBar = {
                VenuePrimaryTopBar(
                    isOwnerMode = false,
                    onSwitchMode = onSwitchToOwnerMode
                )
            }
        ) { innerPadding ->
            bodyContent(Modifier.padding(innerPadding))
        }
    }
}

@Composable
private fun HomepageTagFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            )
        },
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
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun RemovableFilterChip(
    label: String,
    onRemove: () -> Unit
) {
    InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(label) },
        trailingIcon = {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Remove $label filter",
                modifier = Modifier.size(16.dp)
            )
        }
    )
}

private fun formatCompactPrice(value: Double): String {
    return if (value % 1.0 == 0.0) {
        value.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", value)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomerMarketplaceCard(
    space: EventSpaceEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("customer_space_card_${space.id}"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // 1. Single Cover Picture
            VenueCoverImage(
                coverImageUri = space.coverImageUri,
                spaceType = space.spaceType,
                spaceName = space.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .testTag("customer_space_cover_${space.id}")
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 2. Single-Line Truncated Title + Address
            Text(
                text = space.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (space.address.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = space.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 3. Dedicated Pricing Mode Badge Row (Reservations-Only v1)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StatusBadgePill(
                    label = if (space.isBiddingEnabled) {
                        stringResource(R.string.badge_bidding_open)
                    } else {
                        stringResource(R.string.badge_fixed_rate)
                    },
                    containerColor = if (space.isBiddingEnabled) {
                        StatusNegotiationContainer
                    } else {
                        StatusDisabledContainer
                    },
                    contentColor = if (space.isBiddingEnabled) {
                        StatusNegotiation
                    } else {
                        StatusDisabled
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 4. Key Specs & Public Starting Rate
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Domain,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = space.spaceType,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.People,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Up to ${space.capacity}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    val unitLabel = if (space.slotDurationUnit == "HOURS") "hr" else "m"
                    Text(
                        text = "From ${space.currency} ${space.startingPricePerSlot} / ${space.slotDurationAmount}$unitLabel",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // 5. Suitable-use Event Tags
            if (space.tags.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    space.tags.take(4).forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (space.tags.size > 4) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = "+${space.tags.size - 4}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            // 6. Highlighted Specification Attributes summary (if configured)
            val attrKeys = space.customSpecifications.keys.map { it.trim() }.filter { it.isNotEmpty() }
            if (attrKeys.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Specs: ${attrKeys.take(3).joinToString(" • ")}" +
                        if (attrKeys.size > 3) " +${attrKeys.size - 3} more" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MarketplaceEmptyState(
    hasActiveFilters: Boolean,
    onClearFilters: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (hasActiveFilters) Icons.Default.FilterAltOff else Icons.Default.Storefront,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (hasActiveFilters) {
                "No spaces match your search or filters"
            } else {
                "No active event spaces available"
            },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (hasActiveFilters) {
                "Try adjusting your date, time range, tags, attributes, or guest/price ranges."
            } else {
                "Enable Venue Management in your Profile tab to list or re-enable event spaces for the marketplace."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (hasActiveFilters) {
            Spacer(modifier = Modifier.height(20.dp))
            // Full-width button -> Icon + descriptive words
            Button(
                onClick = onClearFilters,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("customer_clear_filters_btn")
            ) {
                Icon(imageVector = Icons.Default.FilterAltOff, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Clear All Filters")
            }
        }
    }
}
