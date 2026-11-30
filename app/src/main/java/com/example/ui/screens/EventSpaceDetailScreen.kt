package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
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
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.EventSpaceEntity
import com.example.data.model.OperatingWindow
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.SpecificationsTable
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.VenuePhotoCarousel
import com.example.ui.location.VenueLocationHelper
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer
import com.example.ui.theme.StatusNegotiation
import com.example.ui.theme.StatusNegotiationContainer
import kotlinx.coroutines.launch
import org.json.JSONArray

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EventSpaceDetailScreen(
    space: EventSpaceEntity,
    onNavigateBack: () -> Unit,
    onEditSpace: () -> Unit,
    onSetDisabled: (Boolean) -> Unit,
    linkedSpaces: List<EventSpaceEntity> = emptyList(),
    spaceFacilities: List<CatalogueItemEntity> = emptyList(),
    onToggleFacilitiesEnabled: (Boolean) -> Unit = {},
    onToggleFacilityDisabled: (CatalogueItemEntity, Boolean) -> Unit = { _, _ -> },
    onViewFacility: (CatalogueItemEntity) -> Unit = {},
    onAlterFacility: (CatalogueItemEntity) -> Unit = {},
    onDeleteFacility: (CatalogueItemEntity) -> Unit = {},
    onAddFacility: () -> Unit = {},
    canEditSpace: Boolean = true,
    canDisableSpace: Boolean = true,
    canManageFacilities: Boolean = true,
    canManageServices: Boolean = true,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val isActive = !space.isDisabled

    BackHandler {
        onNavigateBack()
    }

    val windows = remember(space.operatingWindowsJson) {
        parseOperatingWindows(space.operatingWindowsJson)
    }

    val unavailableDates = remember(space.unavailableDatesJson) {
        parseStringArray(space.unavailableDatesJson)
    }

    Scaffold(
        modifier = modifier.testTag("event_space_detail_screen"),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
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
                            text = "OWNER / SELLER MODE • View Event Space",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                },
                navigationIcon = {
                    // Small TopAppBar button -> Icon only
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("detail_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_space_detail_title),
                        body = stringResource(R.string.help_space_detail_body),
                        testTag = "detail_help_btn"
                    )
                    if (canEditSpace) {
                        // Small TopAppBar button -> Icon only
                        IconButton(
                            onClick = onEditSpace,
                            modifier = Modifier.testTag("detail_edit_btn")
                        ) {
                            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit Event Space")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            if (canEditSpace) {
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
                        // Full-width row button -> Icon + descriptive words
                        Button(
                            onClick = onEditSpace,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("detail_bottom_edit_btn"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Edit Event Space",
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
            // SECTION 1: Event Space Details (Read-Only Mirror)
            item {
                SectionSurfaceCard(title = "1. EVENT SPACE DETAILS") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            ReadOnlyFieldLabel("Event space name")
                            Text(
                                text = space.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isActive) {
                                    stringResource(R.string.badge_active)
                                } else {
                                    stringResource(R.string.badge_disabled)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isActive) StatusActive else StatusDisabled
                            )
                            if (canDisableSpace) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Switch(
                                    checked = isActive,
                                    onCheckedChange = { activeNow ->
                                        val disabledNow = !activeNow
                                        onSetDisabled(disabledNow)
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            val msg = if (disabledNow) {
                                                "${space.name} disabled in marketplace. Confirmed bookings remain intact."
                                            } else {
                                                "${space.name} is now active in marketplace."
                                            }
                                            val result = snackbarHostState.showSnackbar(
                                                message = msg,
                                                actionLabel = "Undo",
                                                duration = SnackbarDuration.Short
                                            )
                                            if (result == SnackbarResult.ActionPerformed) {
                                                onSetDisabled(!disabledNow)
                                            }
                                        }
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = StatusActive,
                                        checkedTrackColor = StatusActiveContainer
                                    ),
                                    modifier = Modifier
                                        .testTag("detail_active_switch")
                                        .semantics {
                                            contentDescription = "Toggle ${space.name} active status"
                                        }
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Dedicated semantic mode & status badge row
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusBadgePill(
                            label = if (isActive) {
                                stringResource(R.string.badge_active)
                            } else {
                                stringResource(R.string.badge_disabled)
                            },
                            containerColor = if (isActive) StatusActiveContainer else StatusDisabledContainer,
                            contentColor = if (isActive) StatusActive else StatusDisabled
                        )
                        StatusBadgePill(
                            label = if (space.isBiddingEnabled) {
                                stringResource(R.string.badge_bidding_open)
                            } else {
                                stringResource(R.string.badge_fixed_rate)
                            },
                            containerColor = if (space.isBiddingEnabled) {
                                StatusNegotiationContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            },
                            contentColor = if (space.isBiddingEnabled) {
                                StatusNegotiation
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val spaceImages = remember(space.imageUrisJson, space.coverImageUri) {
                        space.allImageUris()
                    }
                    ReadOnlyFieldLabel(
                        if (spaceImages.size > 1) "Space Pictures (${spaceImages.size})" else "Space Pictures"
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    VenuePhotoCarousel(
                        imageUris = spaceImages,
                        spaceType = space.spaceType,
                        spaceName = space.name,
                        height = 190.dp,
                        testTagPrefix = "detail_photo",
                        modifier = Modifier
                            .graphicsLayer { alpha = if (isActive) 1f else 0.58f }
                            .testTag("detail_cover_image")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    ReadOnlyFieldLabel("Description & Space Overview")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = space.description.ifBlank { "No description provided." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (space.description.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // SECTION 2: Event Tags (Standalone Read-Only Mirror)
            item {
                SectionSurfaceCard(title = "2. EVENT TAGS") {
                    ReadOnlyFieldLabel("Suitable Event Types / Tags")
                    Spacer(modifier = Modifier.height(6.dp))
                    if (space.tags.isEmpty()) {
                        ReadOnlyMutedValue("No tags configured")
                    } else {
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
                }
            }

            // SECTION 3: Unified Bordered 2-Column Specifications Table (Read-Only Mirror)
            item {
                SectionSurfaceCard(title = "3. SPECIFICATIONS") {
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
                        testTagPrefix = "owner_detail_specs_table"
                    )
                }
            }

            // SECTION 4: Location (Read-Only Mirror + Conditional View Location button)
            item {
                val context = LocalContext.current
                SectionSurfaceCard(title = "4. LOCATION") {
                    ReadOnlyFieldLabel("Physical Address / Location Details")
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = space.address.ifBlank { "No address provided." },
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (space.address.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    val lat = space.latitude
                    val lng = space.longitude
                    if (lat != null && lng != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "GPS Pin: ${VenueLocationHelper.formatCoordinates(lat, lng)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                                .testTag("owner_detail_view_location_btn")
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

            // SECTION 5: Operating Availability & Time-Slot Sizing (Read-Only Mirror)
            item {
                SectionSurfaceCard(title = "5. OPERATING AVAILABILITY & TIME-SLOT SIZING") {
                    ReadOnlyFieldLabel("Operating Time Windows")
                    Spacer(modifier = Modifier.height(6.dp))

                    if (windows.isEmpty()) {
                        ReadOnlyMutedValue("No operating windows defined.")
                    } else {
                        windows.forEachIndexed { index, win ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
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

                    Spacer(modifier = Modifier.height(12.dp))
                    ReadOnlyKeyValueRow(
                        label = "Time Slot Duration",
                        value = "${space.slotDurationAmount} ${space.slotDurationUnit}"
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    ReadOnlyKeyValueRow(
                        label = "Starting Price per Slot",
                        value = "${space.currency} ${space.startingPricePerSlot}"
                    )
                }
            }

            // SECTION 6: Unavailable Dates (Read-Only Mirror)
            item {
                SectionSurfaceCard(title = "6. UNAVAILABLE DATES") {
                    if (unavailableDates.isEmpty()) {
                        ReadOnlyMutedValue("No blocked or unavailable dates configured.")
                    } else {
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
                }
            }

            // SECTION 7: Bidding & Reservation Policy (Reservations-Only v1)
            item {
                SectionSurfaceCard(title = "7. BIDDING & RESERVATION POLICY") {
                    ReadOnlyKeyValueRow(
                        label = "Enable Bidding",
                        value = if (space.isBiddingEnabled) "ON" else "OFF",
                        valueColor = if (space.isBiddingEnabled) StatusActive else StatusDisabled
                    )

                    if (space.isBiddingEnabled) {
                        Spacer(modifier = Modifier.height(8.dp))
                        ReadOnlyKeyValueRow(
                            label = "Minimum Acceptable Bid per Slot",
                            value = space.minAcceptableBidPerSlot?.let { "${space.currency} $it (Private)" } ?: "Not set"
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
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
                                text = "Reservations-only booking: confirmed via two-way mutual agreement between owner and customer.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            // SECTION 8: Additional Event Spaces (Read-Only Mirror)
            item {
                ReadOnlyLinkedAddOnsCard(
                    title = "8. ADDITIONAL EVENT SPACES",
                    linkedSpaces = if (space.additionalSpacesEnabled) linkedSpaces else emptyList(),
                    linkedCatalogueItems = emptyList(),
                    showOwnerPrivatePricing = true,
                    modifier = Modifier.testTag("owner_detail_linked_addons_card")
                )
            }

            // SECTION 9: Interactive Space-Owned Facilities & Services Management
            item {
                SpaceFacilitiesServicesSection(
                    title = "9. FACILITIES & SERVICES",
                    enabled = space.facilitiesEnabled,
                    items = spaceFacilities,
                    canManageFacilities = canManageFacilities,
                    canManageServices = canManageServices,
                    onToggleEnabled = onToggleFacilitiesEnabled,
                    onToggleItemDisabled = { item, disabledNow ->
                        onToggleFacilityDisabled(item, disabledNow)
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(
                                if (disabledNow) "${item.name} disabled." else "${item.name} enabled."
                            )
                        }
                    },
                    onViewItem = onViewFacility,
                    onAlterItem = onAlterFacility,
                    onDeleteItem = { item ->
                        onDeleteFacility(item)
                        scope.launch {
                            snackbarHostState.showSnackbar("${item.name} deleted.")
                        }
                    },
                    onAddFacilityOrService = onAddFacility
                )
            }

            // SECTION 10: Additional Bidder Questions (Read-Only Mirror)
            item {
                val configuredQuestions = remember(space.customQuestionsJson) { space.customQuestions() }
                ReadOnlyCustomQuestionsConfigCard(
                    title = "10. ADDITIONAL BIDDER QUESTIONS",
                    questions = configuredQuestions,
                    modifier = Modifier.testTag("owner_detail_custom_questions_card")
                )
            }

            // SECTION 11: Additional Information (Read-Only Mirror)
            item {
                SectionSurfaceCard(title = "11. ADDITIONAL INFORMATION") {
                    ReadOnlyFieldLabel("Access rules, parking instructions, noise restrictions")
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = space.additionalInfo.ifBlank { "No additional information provided." },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (space.additionalInfo.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(48.dp))
            }
        }
    }
}

@Composable
private fun ReadOnlyFieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun ReadOnlyMutedValue(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun ReadOnlyKeyValueRow(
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

private fun parseOperatingWindows(json: String): List<OperatingWindow> {
    if (json.isBlank()) return emptyList()
    return try {
        val arr = JSONArray(json)
        val list = mutableListOf<OperatingWindow>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val daysArr = obj.optJSONArray("daysOfWeek") ?: JSONArray()
            val days = mutableListOf<String>()
            for (j in 0 until daysArr.length()) {
                days.add(daysArr.getString(j))
            }
            list.add(
                OperatingWindow(
                    id = obj.optString("id", i.toString()),
                    startTime = obj.optString("startTime", "09:00"),
                    endTime = obj.optString("endTime", "17:00"),
                    daysOfWeek = days
                )
            )
        }
        list
    } catch (_: Exception) {
        emptyList()
    }
}

private fun parseStringArray(json: String): List<String> {
    if (json.isBlank()) return emptyList()
    return try {
        val arr = JSONArray(json)
        val list = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            list.add(arr.getString(i))
        }
        list
    } catch (_: Exception) {
        emptyList()
    }
}
