package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CatalogueCategory
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.EventSpaceEntity
import com.example.data.model.UserProfileEntity
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.SpecificationsTable
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.VenuePhotoCarousel
import com.example.ui.location.VenueLocationHelper
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer
import com.example.ui.theme.StatusNegotiation
import com.example.ui.theme.StatusNegotiationContainer
import java.util.Locale
import kotlinx.coroutines.launch
import org.json.JSONArray

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomerSpaceDetailScreen(
    space: EventSpaceEntity,
    onNavigateBack: () -> Unit,
    onPlaceBid: () -> Unit,
    ownerProfile: UserProfileEntity? = null,
    ownerActiveSpacesCount: Int = 1,
    onViewOwnerProfile: () -> Unit = {},
    linkedSpaces: List<EventSpaceEntity> = emptyList(),
    linkedCatalogueItems: List<CatalogueItemEntity> = emptyList(),
    isOwnListing: Boolean = false,
    modifier: Modifier = Modifier
) {
    BackHandler {
        onNavigateBack()
    }

    val context = LocalContext.current
    val windows = remember(space.operatingWindowsJson) {
        ScheduleSlotCalculator.parseWindowsJson(space.operatingWindowsJson)
    }
    val unavailableDates = remember(space.unavailableDatesJson) {
        parseUnavailableDates(space.unavailableDatesJson)
    }

    Scaffold(
        modifier = modifier.testTag("customer_space_detail_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = space.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "CUSTOMER MODE • Space Details",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("customer_detail_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to marketplace"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_customer_space_detail_title),
                        body = stringResource(R.string.help_customer_space_detail_body),
                        testTag = "customer_detail_help_btn"
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 8.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    if (isOwnListing) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("own_listing_bidding_blocked_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "This is your own listing. Owners cannot place bids on their own event spaces.",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    } else {
                        // Full-width row button -> Icon + descriptive words
                        Button(
                            onClick = onPlaceBid,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("customer_place_bid_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(
                                imageVector = if (space.isBiddingEnabled) {
                                    Icons.Default.Gavel
                                } else {
                                    Icons.Default.EventAvailable
                                },
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (space.isBiddingEnabled) {
                                    stringResource(R.string.action_place_bid)
                                } else {
                                    stringResource(R.string.action_request_booking)
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // SECTION 1: Cover Picture, Overview & Tags
            item {
                SectionSurfaceCard(title = "EVENT SPACE OVERVIEW") {
                    val spaceImages = remember(space.imageUrisJson, space.coverImageUri) {
                        space.allImageUris()
                    }
                    VenuePhotoCarousel(
                        imageUris = spaceImages,
                        spaceType = space.spaceType,
                        spaceName = space.name,
                        height = 200.dp,
                        testTagPrefix = "customer_detail_photo",
                        modifier = Modifier.testTag("customer_detail_cover_image")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = space.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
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

                    if (space.tags.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            space.tags.forEach { tag ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = space.description.ifBlank { "No description provided." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (space.description.isBlank()) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }

            // SECTION 1B: Hosted By (Tappable Owner Public Profile Card)
            if (ownerProfile != null) {
                item {
                    SectionSurfaceCard(
                        title = "HOSTED BY",
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onViewOwnerProfile)
                            .testTag("customer_space_hosted_by_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProfileAvatar(
                                displayName = ownerProfile.displayName,
                                photoUri = ownerProfile.photoUri,
                                size = 56.dp
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = ownerProfile.displayName.ifBlank { "Venue Owner" },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sublineParts = buildList {
                                    if (ownerProfile.city.isNotBlank()) add(ownerProfile.city)
                                    add(
                                        "$ownerActiveSpacesCount ${if (ownerActiveSpacesCount == 1) "active venue" else "active venues"}"
                                    )
                                }
                                Text(
                                    text = sublineParts.joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "View host profile",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // SECTION 2: Unified Bordered 2-Column Specifications Table
            item {
                SectionSurfaceCard(title = "SPECIFICATIONS") {
                    val specRows = remember(space.spaceType, space.capacity, space.customSpecifications) {
                        buildList {
                            add("Space Type" to space.spaceType)
                            add("Guest Capacity" to "Up to ${space.capacity} people")
                            space.customSpecifications.forEach { (label, value) ->
                                if (label.isNotBlank()) add(label to value)
                            }
                        }
                    }
                    SpecificationsTable(
                        rows = specRows,
                        testTagPrefix = "customer_detail_specs_table"
                    )
                }
            }

            // SECTION 3: Location (with conditional Google Maps View Location button when GPS-tagged)
            item {
                SectionSurfaceCard(title = "LOCATION") {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = space.address.ifBlank { "Location provided upon booking inquiry." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    val lat = space.latitude
                    val lng = space.longitude
                    if (lat != null && lng != null) {
                        Spacer(modifier = Modifier.height(12.dp))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Spacer(modifier = Modifier.height(12.dp))
                        // Full-width row button -> Icon + descriptive words
                        OutlinedButton(
                            onClick = {
                                VenueLocationHelper.openInGoogleMaps(
                                    context = context,
                                    latitude = lat,
                                    longitude = lng,
                                    label = space.name.ifBlank { space.address }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("customer_detail_view_location_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "View Location",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // SECTION 3B: Optional Additional Event Spaces, Facilities & Services Carousel (1 / X)
            if (linkedSpaces.isNotEmpty() || linkedCatalogueItems.isNotEmpty()) {
                item {
                    CustomerAddOnsPreviewCarouselSection(
                        linkedSpaces = linkedSpaces,
                        linkedCatalogueItems = linkedCatalogueItems,
                        modifier = Modifier.testTag("customer_detail_linked_addons_card")
                    )
                }
            }

            // SECTION 4: Typical Operating Availability & Starting Rate (No Private Min Bid!)
            item {
                SectionSurfaceCard(title = "AVAILABILITY & STARTING RATE") {
                    CustomerKeyValueRow(
                        label = "Standard Slot Duration",
                        value = "${space.slotDurationAmount} ${space.slotDurationUnit}"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    CustomerKeyValueRow(
                        label = "Starting Price per Slot",
                        value = "${space.currency} ${space.startingPricePerSlot}",
                        valueColor = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(12.dp))

                    if (windows.isEmpty()) {
                        Text(
                            text = "Check live date availability on the bid form.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            windows.forEachIndexed { index, win ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Schedule,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "Window ${index + 1}: ${win.startTime} – ${win.endTime}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            win.daysOfWeek.forEach { d ->
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = MaterialTheme.colorScheme.primaryContainer
                                                ) {
                                                    Text(
                                                        text = d,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (unavailableDates.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Listed Blocked Dates",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            unavailableDates.forEach { dt ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Text(
                                        text = dt,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Date-specific hours, pricing, and open slots are checked live when you choose your booking dates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // SECTION 5: Reservation Agreement Flow (Reservations-Only v1)
            item {
                SectionSurfaceCard(title = "RESERVATION AGREEMENT") {
                    CustomerKeyValueRow("Confirmation Path", "Two-Way Mutual Agreement", MaterialTheme.colorScheme.secondary)
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "After negotiating dates, time slots, and pricing, both parties finalize the reservation by pressing Agree. Settlement is arranged directly between you and the host.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            // SECTION 6: Additional Information & Venue Rules
            item {
                SectionSurfaceCard(title = "VENUE RULES & ADDITIONAL INFO") {
                    Text(
                        text = space.additionalInfo.ifBlank { "No additional rules or notes provided." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (space.additionalInfo.isBlank()) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(36.dp))
            }
        }
    }
}

private data class CustomerPreviewAddOnSlide(
    val key: String,
    val badgeLabel: String,
    val isSpace: Boolean,
    val isFacility: Boolean,
    val name: String,
    val subtitle: String,
    val priceLabel: String,
    val description: String,
    val imageUris: List<String>,
    val spaceType: String,
    val specs: Map<String, String>
)

@Composable
private fun CustomerAddOnsPreviewCarouselSection(
    linkedSpaces: List<EventSpaceEntity>,
    linkedCatalogueItems: List<CatalogueItemEntity>,
    modifier: Modifier = Modifier
) {
    val slides = remember(linkedSpaces, linkedCatalogueItems) {
        buildList {
            linkedSpaces.forEach { sp ->
                add(
                    CustomerPreviewAddOnSlide(
                        key = "space_${sp.id}",
                        badgeLabel = "Additional Space",
                        isSpace = true,
                        isFacility = false,
                        name = sp.name,
                        subtitle = "${sp.spaceType} • Up to ${sp.capacity} guests",
                        priceLabel = "From ${sp.currency} ${String.format(Locale.US, "%.2f", sp.startingPricePerSlot)} / ${sp.slotDurationAmount} ${sp.slotDurationUnit.lowercase(Locale.US)}",
                        description = sp.description,
                        imageUris = sp.allImageUris(),
                        spaceType = sp.spaceType,
                        specs = sp.customSpecifications
                    )
                )
            }
            linkedCatalogueItems.forEach { item ->
                val isFac = item.category == CatalogueCategory.FACILITY
                add(
                    CustomerPreviewAddOnSlide(
                        key = "cat_${item.id}",
                        badgeLabel = if (isFac) "Facility" else "Service",
                        isSpace = false,
                        isFacility = isFac,
                        name = item.name,
                        subtitle = if (isFac) "Space Facility Add-On" else "Space Service Add-On",
                        priceLabel = "From ${item.pricingSummaryLabel()}",
                        description = item.description,
                        imageUris = item.allImageUris(),
                        spaceType = "Indoor",
                        specs = item.customSpecificationsMap()
                    )
                )
            }
        }
    }
    if (slides.isEmpty()) return

    val pagerState = rememberPagerState(pageCount = { slides.size })
    val scope = rememberCoroutineScope()

    SectionSurfaceCard(
        title = "OPTIONAL ADD-ON SPACES, FACILITIES & SERVICES",
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Swipe to explore add-ons available during bidding.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = {
                        scope.launch {
                            pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                        }
                    },
                    enabled = pagerState.currentPage > 0,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("customer_addons_carousel_prev")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Previous add-on"
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "${pagerState.currentPage + 1}/${slides.size}",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("customer_addons_carousel_indicator")
                    )
                }
                IconButton(
                    onClick = {
                        scope.launch {
                            pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(slides.lastIndex))
                        }
                    },
                    enabled = pagerState.currentPage < slides.lastIndex,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("customer_addons_carousel_next")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Next add-on"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("customer_addons_carousel_pager")
        ) { page ->
            val slide = slides.getOrNull(page) ?: return@HorizontalPager
            Surface(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VenuePhotoCarousel(
                        imageUris = slide.imageUris,
                        spaceType = slide.spaceType,
                        spaceName = slide.name,
                        height = 150.dp,
                        testTagPrefix = "customer_addon_slide_photo_${slide.key}"
                    )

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
                                imageVector = when {
                                    slide.isSpace -> Icons.Default.Domain
                                    slide.isFacility -> Icons.Default.MeetingRoom
                                    else -> Icons.Default.Handyman
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = slide.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadgePill(
                            label = slide.badgeLabel,
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    Text(
                        text = "${slide.subtitle} • ${slide.priceLabel}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    if (slide.description.isNotBlank()) {
                        Text(
                            text = slide.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (slide.specs.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                        val previewSpecs = slide.specs.entries.take(3)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            previewSpecs.forEach { (k, v) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = k,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = v,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1.4f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (slides.size > 1) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(slides.size) { idx ->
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

@Composable
private fun CustomerKeyValueRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

private fun parseUnavailableDates(json: String): List<String> {
    if (json.isBlank()) return emptyList()
    return try {
        val arr = JSONArray(json)
        List(arr.length()) { index -> arr.getString(index) }
    } catch (_: Exception) {
        emptyList()
    }
}
