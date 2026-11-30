package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.EventSpaceEntity
import com.example.data.model.OperatingWindow
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.VenuePhotoCarousel
import com.example.ui.eventspace.EventSpaceFormState
import com.example.ui.eventspace.EventSpaceViewModel
import com.example.ui.location.LocationLookupResult
import com.example.ui.location.VenueLocationHelper
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.launch

@Composable
internal fun EventSpaceStepBar(
    currentStep: Int,
    stepErrors: List<Boolean>,
    onSelectStep: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val steps = listOf(
        "Step 1" to "Details",
        "Step 2" to "Schedule",
        "Step 3" to "Bidding"
    )
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                steps.forEachIndexed { index, (stepLabel, subtitle) ->
                    val isSelected = index == currentStep
                    val hasError = stepErrors.getOrElse(index) { false }
                    val containerColor = when {
                        hasError && isSelected -> MaterialTheme.colorScheme.errorContainer
                        isSelected -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    }
                    val borderColor = when {
                        hasError -> MaterialTheme.colorScheme.error
                        isSelected -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.outlineVariant
                    }
                    val titleColor = when {
                        hasError -> MaterialTheme.colorScheme.error
                        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = containerColor,
                        border = BorderStroke(if (isSelected || hasError) 1.5.dp else 1.dp, borderColor),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectStep(index) }
                            .testTag("space_form_step_${index + 1}_tab")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = stepLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = titleColor,
                                maxLines = 1
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = titleColor.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EventSpaceStep1Sections(
    state: EventSpaceFormState,
    viewModel: EventSpaceViewModel,
    onAddPhotosClick: () -> Unit,
    canManageQuestions: Boolean = true
) {
    // Section 1: Event Space Details (Name + Multiple Pictures + Overview)
    SectionSurfaceCard(title = "EVENT SPACE DETAILS") {
        OutlinedTextField(
            value = state.name,
            onValueChange = { viewModel.updateName(it) },
            label = { Text("Event space name *") },
            placeholder = { Text("e.g. Main Ballroom, Studio A") },
            isError = state.nameError != null,
            supportingText = state.nameError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("space_name_input"),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Space Pictures",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold
            )
            if (state.imageUris.isNotEmpty()) {
                Text(
                    text = "${state.imageUris.size} ${if (state.imageUris.size == 1) "photo" else "photos"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))

        VenuePhotoCarousel(
            imageUris = state.imageUris,
            spaceType = state.spaceType,
            spaceName = state.name.ifBlank { "Event Space" },
            height = 180.dp,
            onRemoveAt = { idx -> viewModel.removeImageUriAt(idx) },
            testTagPrefix = "form_photo"
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Full-width row button -> Icon + descriptive words
        OutlinedButton(
            onClick = onAddPhotosClick,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("pick_cover_photo_btn")
        ) {
            Icon(
                imageVector = Icons.Default.PhotoCamera,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (state.imageUris.isEmpty()) "Add Space Photos" else "Add More Photos",
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedTextField(
            value = state.description,
            onValueChange = { viewModel.updateDescription(it) },
            label = { Text("Description & Space Overview") },
            placeholder = { Text("Describe the visual ambiance, layout, and amenities...") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("space_description_input"),
            minLines = 3,
            maxLines = 5
        )
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Section 2: Event Tags (Its Own Standalone Section)
    SectionSurfaceCard(title = "EVENT TAGS") {
        Text(
            text = "Choose suitable uses or add your own custom tags.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))

        val suggestedTags = listOf("Weddings", "Conferences", "Sports", "Workshops", "Banquets", "Photo Shoots")
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            suggestedTags.forEach { tag ->
                val isSelected = state.tags.contains(tag)
                FilterChip(
                    selected = isSelected,
                    onClick = {
                        if (isSelected) viewModel.removeTag(tag) else viewModel.addTag(tag)
                    },
                    label = { Text(tag) },
                    leadingIcon = if (isSelected) {
                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(14.dp)) }
                    } else null
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = state.newTagInput,
                onValueChange = { viewModel.updateNewTagInput(it) },
                placeholder = { Text("Add custom tag...") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("custom_tag_input"),
                singleLine = true
            )
            Spacer(modifier = Modifier.width(8.dp))
            OutlinedButton(
                onClick = { viewModel.addTag(state.newTagInput) },
                enabled = state.newTagInput.isNotBlank(),
                modifier = Modifier
                    .height(56.dp)
                    .testTag("add_tag_btn")
            ) {
                Text("Add")
            }
        }

        val customTags = state.tags.filterNot { suggestedTags.contains(it) }
        if (customTags.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                customTags.forEach { tag ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove tag",
                                modifier = Modifier
                                    .size(14.dp)
                                    .clickable { viewModel.removeTag(tag) }
                            )
                        }
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Section 3: Specifications (Its Own Standalone Section + Editable Carousel for Custom Specs)
    SectionSurfaceCard(title = "SPECIFICATIONS") {
        Text(
            text = "Space Type",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Indoor", "Outdoor", "Hybrid").forEach { type ->
                FilterChip(
                    selected = state.spaceType == type,
                    onClick = { viewModel.updateSpaceType(type) },
                    label = { Text(type) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = state.capacity,
            onValueChange = { viewModel.updateCapacity(it) },
            label = { Text("Guest Capacity (people) *") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = state.capacityError != null,
            supportingText = state.capacityError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("space_capacity_input"),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Custom Specifications",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))

        var draftSpecLabel by remember { mutableStateOf("") }
        var draftSpecValue by remember { mutableStateOf("") }
        var lastAddedSpecCount by remember { mutableIntStateOf(state.customSpecs.size) }
        val canAddSpec = draftSpecLabel.isNotBlank() && draftSpecValue.isNotBlank()

        // Inline drafting box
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draftSpecLabel,
                        onValueChange = { draftSpecLabel = it },
                        label = { Text("Specification name") },
                        placeholder = { Text("e.g. Restrooms, AV Gear") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("spec_draft_label_input"),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = draftSpecValue,
                        onValueChange = { draftSpecValue = it },
                        label = { Text("Details") },
                        placeholder = { Text("e.g. 4 private stalls") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("spec_draft_value_input"),
                        singleLine = true
                    )
                }

                FilledIconButton(
                    onClick = {
                        viewModel.addCustomSpec(draftSpecLabel.trim(), draftSpecValue.trim())
                        draftSpecLabel = ""
                        draftSpecValue = ""
                    },
                    enabled = canAddSpec,
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("spec_confirm_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add specification"
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Editable Single-Pair Carousel for Added Custom Specifications
        if (state.customSpecs.isEmpty()) {
            Text(
                text = "No custom specifications added yet. Fill in both fields above and tap + to add one to the carousel.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            val specPagerState = rememberPagerState(pageCount = { state.customSpecs.size })
            val carouselScope = rememberCoroutineScope()

            LaunchedEffect(state.customSpecs.size) {
                if (state.customSpecs.size > lastAddedSpecCount && state.customSpecs.isNotEmpty()) {
                    specPagerState.animateScrollToPage(state.customSpecs.lastIndex)
                } else if (specPagerState.currentPage >= state.customSpecs.size && state.customSpecs.isNotEmpty()) {
                    specPagerState.scrollToPage(state.customSpecs.lastIndex)
                }
                lastAddedSpecCount = state.customSpecs.size
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_specs_carousel")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Carousel Navigation Header: Left arrow | X of N | Right arrow | Remove
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    carouselScope.launch {
                                        specPagerState.animateScrollToPage(
                                            (specPagerState.currentPage - 1).coerceAtLeast(0)
                                        )
                                    }
                                },
                                enabled = specPagerState.currentPage > 0,
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("spec_carousel_prev_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Previous specification"
                                )
                            }
                            Text(
                                text = "${specPagerState.currentPage + 1} / ${state.customSpecs.size}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(
                                onClick = {
                                    carouselScope.launch {
                                        specPagerState.animateScrollToPage(
                                            (specPagerState.currentPage + 1).coerceAtMost(state.customSpecs.lastIndex)
                                        )
                                    }
                                },
                                enabled = specPagerState.currentPage < state.customSpecs.lastIndex,
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("spec_carousel_next_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Next specification"
                                )
                            }
                        }

                        IconButton(
                            onClick = { viewModel.removeCustomSpec(specPagerState.currentPage) },
                            modifier = Modifier
                                .size(40.dp)
                                .testTag("remove_spec_btn_${specPagerState.currentPage}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove specification",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    // Single-item HorizontalPager with directly editable Name & Details fields
                    HorizontalPager(
                        state = specPagerState,
                        modifier = Modifier.fillMaxWidth()
                    ) { page ->
                        val pair = state.customSpecs.getOrNull(page) ?: return@HorizontalPager
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = pair.first,
                                onValueChange = { updatedName ->
                                    viewModel.updateCustomSpec(page, updatedName, pair.second)
                                },
                                label = { Text("Specification name") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("spec_carousel_name_input_$page")
                            )
                            OutlinedTextField(
                                value = pair.second,
                                onValueChange = { updatedDetails ->
                                    viewModel.updateCustomSpec(page, pair.first, updatedDetails)
                                },
                                label = { Text("Details") },
                                minLines = 2,
                                maxLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("spec_carousel_details_input_$page")
                            )
                        }
                    }

                    if (state.customSpecs.size > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(state.customSpecs.size) { idx ->
                                val active = idx == specPagerState.currentPage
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

    if (canManageQuestions) {
        Spacer(modifier = Modifier.height(16.dp))

        // Section 4: Additional Questions — Create Question (2-Tab Open / Fixed Builder)
        CustomQuestionCreatorSection(
            onAddQuestion = viewModel::addCustomQuestion
        )

        if (state.customQuestions.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))

            // Section 5: Added Questions — Read-Only Horizontal Carousel (1 card at a time)
            AddedQuestionsCarouselSection(
                questions = state.customQuestions,
                onRemoveQuestion = viewModel::removeCustomQuestion
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun EventSpaceStep2Sections(
    state: EventSpaceFormState,
    viewModel: EventSpaceViewModel
) {
    // Section 1: Location (Address + Optional GPS Tagging)
    val context = LocalContext.current
    val locationScope = rememberCoroutineScope()
    var isLocatingCurrent by remember { mutableStateOf(false) }
    var isGeocodingAddress by remember { mutableStateOf(false) }
    var locationFeedbackMessage by remember { mutableStateOf<String?>(null) }
    var locationFeedbackIsError by remember { mutableStateOf(false) }

    fun triggerCurrentGpsFetch() {
        isLocatingCurrent = true
        locationFeedbackMessage = null
        locationFeedbackIsError = false
        locationScope.launch {
            when (val result = VenueLocationHelper.fetchCurrentLocation(context)) {
                is LocationLookupResult.Success -> {
                    viewModel.updateGpsCoordinates(
                        latitude = result.latitude,
                        longitude = result.longitude,
                        suggestedAddress = result.resolvedAddress
                    )
                    locationFeedbackMessage = "Current GPS location tagged."
                    locationFeedbackIsError = false
                }
                is LocationLookupResult.Error -> {
                    locationFeedbackMessage = result.message
                    locationFeedbackIsError = true
                }
            }
            isLocatingCurrent = false
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grantResults ->
        val granted = grantResults[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grantResults[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            triggerCurrentGpsFetch()
        } else {
            locationFeedbackMessage = "Location permission denied. You can still type an address and tap Tag Typed Address."
            locationFeedbackIsError = true
        }
    }

    SectionSurfaceCard(title = "LOCATION") {
        OutlinedTextField(
            value = state.address,
            onValueChange = { viewModel.updateAddress(it) },
            label = { Text("Physical Address / Location Details") },
            placeholder = { Text("e.g. 1400 Grand Blvd, Suite 200, City, State") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("space_address_input"),
            minLines = 2
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "GPS Map Pin (Optional)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Tag GPS coordinates so customers see a View Location button that opens Google Maps.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(10.dp))

        val taggedLat = state.latitude
        val taggedLng = state.longitude
        if (taggedLat != null && taggedLng != null) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, StatusActive.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("space_gps_tagged_card")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = StatusActiveContainer
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = StatusActive,
                                modifier = Modifier
                                    .padding(6.dp)
                                    .size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GPS Location Tagged",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = StatusActive
                            )
                            Text(
                                text = VenueLocationHelper.formatCoordinates(taggedLat, taggedLng),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val opened = VenueLocationHelper.openInGoogleMaps(
                                    context = context,
                                    latitude = taggedLat,
                                    longitude = taggedLng,
                                    label = state.name.ifBlank { state.address.ifBlank { "Venue Location" } }
                                )
                                if (!opened) {
                                    locationFeedbackMessage = "No maps or browser app available to preview location."
                                    locationFeedbackIsError = true
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("space_preview_maps_btn")
                        ) {
                            Text(
                                text = "Preview in Maps",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                viewModel.clearGpsCoordinates()
                                locationFeedbackMessage = "GPS pin removed."
                                locationFeedbackIsError = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("space_remove_gps_btn")
                        ) {
                            Text(
                                text = "Remove GPS Tag",
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }

        // Full-width row button -> Icon + descriptive words
        OutlinedButton(
            onClick = {
                if (VenueLocationHelper.hasLocationPermission(context)) {
                    triggerCurrentGpsFetch()
                } else {
                    locationPermissionLauncher.launch(VenueLocationHelper.FOREGROUND_LOCATION_PERMISSIONS)
                }
            },
            enabled = !isLocatingCurrent && !isGeocodingAddress,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("space_use_current_location_btn")
        ) {
            if (isLocatingCurrent) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Default.MyLocation,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isLocatingCurrent) "Locating Current Position..." else "Use Current Location",
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedButton(
            onClick = {
                isGeocodingAddress = true
                locationFeedbackMessage = null
                locationFeedbackIsError = false
                locationScope.launch {
                    when (val result = VenueLocationHelper.geocodeTypedAddress(context, state.address)) {
                        is LocationLookupResult.Success -> {
                            viewModel.updateGpsCoordinates(
                                latitude = result.latitude,
                                longitude = result.longitude,
                                suggestedAddress = result.resolvedAddress
                            )
                            locationFeedbackMessage = "Address tagged with GPS coordinates."
                            locationFeedbackIsError = false
                        }
                        is LocationLookupResult.Error -> {
                            locationFeedbackMessage = result.message
                            locationFeedbackIsError = true
                        }
                    }
                    isGeocodingAddress = false
                }
            },
            enabled = state.address.isNotBlank() && !isGeocodingAddress && !isLocatingCurrent,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("space_tag_typed_address_btn")
        ) {
            if (isGeocodingAddress) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Map,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isGeocodingAddress) "Finding GPS Coordinates..." else "Tag Typed Address",
                fontWeight = FontWeight.SemiBold
            )
        }

        if (!locationFeedbackMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = locationFeedbackMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = if (locationFeedbackIsError) {
                    MaterialTheme.colorScheme.error
                } else {
                    StatusActive
                },
                modifier = Modifier.testTag("space_gps_feedback_text")
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Section 2: Operating Availability & Time-Slot Sizing
    SectionSurfaceCard(title = "OPERATING AVAILABILITY & TIME-SLOT SIZING") {
        Text(
            text = "Operating Time Windows",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(6.dp))

        var draftStartTime by remember { mutableStateOf("09:00") }
        var draftEndTime by remember { mutableStateOf("17:00") }
        var draftDays by remember { mutableStateOf(listOf("SAT", "SUN")) }
        var activeDraftTimePicker by remember { mutableStateOf<String?>(null) }
        val daysList = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
        val canAddWindow = draftDays.isNotEmpty() && draftStartTime < draftEndTime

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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TimePickerTriggerField(
                            label = stringResource(R.string.picker_from),
                            timeValue = draftStartTime,
                            onClick = { activeDraftTimePicker = "FROM" },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("window_draft_from_btn")
                        )
                        TimePickerTriggerField(
                            label = stringResource(R.string.picker_to),
                            timeValue = draftEndTime,
                            onClick = { activeDraftTimePicker = "TO" },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("window_draft_to_btn")
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        daysList.forEach { day ->
                            val isSelected = draftDays.contains(day)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    draftDays = if (isSelected) draftDays - day else draftDays + day
                                },
                                label = { Text(day, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                        }
                    }

                    if (draftStartTime >= draftEndTime) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "End time must be after start time.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                FilledIconButton(
                    onClick = {
                        val orderedDays = daysList.filter { draftDays.contains(it) }
                        viewModel.addOperatingWindow(
                            startTime = draftStartTime,
                            endTime = draftEndTime,
                            daysOfWeek = orderedDays
                        )
                    },
                    enabled = canAddWindow,
                    shape = CircleShape,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("window_confirm_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Add operating window"
                    )
                }
            }
        }

        if (activeDraftTimePicker != null) {
            val isFrom = activeDraftTimePicker == "FROM"
            TimePickerDialogModal(
                title = if (isFrom) "Select Start Time" else "Select End Time",
                initialTime = if (isFrom) draftStartTime else draftEndTime,
                onDismiss = { activeDraftTimePicker = null },
                onConfirm = { picked ->
                    if (isFrom) draftStartTime = picked else draftEndTime = picked
                    activeDraftTimePicker = null
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (state.operatingWindows.isEmpty()) {
            Text(
                text = "No operating windows configured yet. Pick times & days above and tap + to add one.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            var lastWindowCount by remember { mutableIntStateOf(state.operatingWindows.size) }
            val windowPagerState = rememberPagerState(pageCount = { state.operatingWindows.size })
            val windowCarouselScope = rememberCoroutineScope()

            LaunchedEffect(state.operatingWindows.size) {
                if (state.operatingWindows.size > lastWindowCount && state.operatingWindows.isNotEmpty()) {
                    windowPagerState.animateScrollToPage(state.operatingWindows.lastIndex)
                } else if (windowPagerState.currentPage >= state.operatingWindows.size && state.operatingWindows.isNotEmpty()) {
                    windowPagerState.scrollToPage(state.operatingWindows.lastIndex)
                }
                lastWindowCount = state.operatingWindows.size
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("operating_windows_carousel")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Carousel Navigation Header: Left arrow | 1 / N | Right arrow
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Configured Windows",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    windowCarouselScope.launch {
                                        windowPagerState.animateScrollToPage(
                                            (windowPagerState.currentPage - 1).coerceAtLeast(0)
                                        )
                                    }
                                },
                                enabled = windowPagerState.currentPage > 0,
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("window_carousel_prev_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Previous operating window"
                                )
                            }
                            Text(
                                text = "${windowPagerState.currentPage + 1} / ${state.operatingWindows.size}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(
                                onClick = {
                                    windowCarouselScope.launch {
                                        windowPagerState.animateScrollToPage(
                                            (windowPagerState.currentPage + 1).coerceAtMost(state.operatingWindows.lastIndex)
                                        )
                                    }
                                },
                                enabled = windowPagerState.currentPage < state.operatingWindows.lastIndex,
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("window_carousel_next_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Next operating window"
                                )
                            }
                        }
                    }

                    HorizontalPager(
                        state = windowPagerState,
                        modifier = Modifier.fillMaxWidth()
                    ) { page ->
                        val window = state.operatingWindows.getOrNull(page) ?: return@HorizontalPager
                        OperatingWindowCard(
                            index = page,
                            window = window,
                            canRemove = state.operatingWindows.size > 1,
                            onUpdate = { viewModel.updateOperatingWindow(it) },
                            onRemove = { viewModel.removeOperatingWindow(window.id) }
                        )
                    }

                    if (state.operatingWindows.size > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            repeat(state.operatingWindows.size) { idx ->
                                val isCurrent = idx == windowPagerState.currentPage
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 3.dp)
                                        .size(if (isCurrent) 8.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isCurrent) {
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

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Time Slot Duration",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Duration of each generated bookable slot (Minutes max 1,440; Hours max 24).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            OutlinedTextField(
                value = state.slotDurationAmount,
                onValueChange = { viewModel.updateSlotDurationAmount(it) },
                label = { Text("Amount *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                isError = state.slotDurationError != null,
                supportingText = state.slotDurationError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                modifier = Modifier
                    .weight(1f)
                    .testTag("slot_duration_amount_input"),
                singleLine = true
            )

            var unitExpanded by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(
                expanded = unitExpanded,
                onExpandedChange = { unitExpanded = it },
                modifier = Modifier.weight(1f)
            ) {
                OutlinedTextField(
                    value = state.slotDurationUnit,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Type") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = unitExpanded) },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = unitExpanded,
                    onDismissRequest = { unitExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("MINUTES") },
                        onClick = {
                            viewModel.updateSlotDurationUnit("MINUTES")
                            unitExpanded = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("HOURS") },
                        onClick = {
                            viewModel.updateSlotDurationUnit("HOURS")
                            unitExpanded = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "Starting Price per Slot (Advertised Rate)",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            OutlinedTextField(
                value = state.startingPricePerSlot,
                onValueChange = { viewModel.updateStartingPrice(it) },
                label = { Text("Starting Price *") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                isError = state.priceError != null,
                supportingText = state.priceError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                modifier = Modifier
                    .weight(1.5f)
                    .testTag("starting_price_input"),
                singleLine = true
            )

            var currencyExpanded by remember { mutableStateOf(false) }
            val currencies = listOf("USD", "EUR", "GBP", "CAD", "AUD", "INR")
            ExposedDropdownMenuBox(
                expanded = currencyExpanded,
                onExpandedChange = { currencyExpanded = it },
                modifier = Modifier.weight(1f)
            ) {
                OutlinedTextField(
                    value = state.currency,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Currency") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = currencyExpanded) },
                    modifier = Modifier
                        .menuAnchor()
                        .fillMaxWidth()
                )
                ExposedDropdownMenu(
                    expanded = currencyExpanded,
                    onDismissRequest = { currencyExpanded = false }
                ) {
                    currencies.forEach { curr ->
                        DropdownMenuItem(
                            text = { Text(curr) },
                            onClick = {
                                viewModel.updateCurrency(curr)
                                currencyExpanded = false
                            }
                        )
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Section 3: Unavailable Dates
    SectionSurfaceCard(title = "UNAVAILABLE DATES") {
        Text(
            text = "Dates when this space is completely closed (e.g. maintenance or holidays).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(10.dp))

        var showDatePicker by remember { mutableStateOf(false) }

        OutlinedButton(
            onClick = { showDatePicker = true },
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("pick_unavailable_date_btn")
        ) {
            Icon(
                imageVector = Icons.Default.CalendarToday,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.picker_select_unavailable_date),
                fontWeight = FontWeight.SemiBold
            )
        }

        if (showDatePicker) {
            val datePickerState = rememberDatePickerState()
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(
                        onClick = {
                            val selectedMillis = datePickerState.selectedDateMillis
                            if (selectedMillis != null) {
                                val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                                    timeZone = TimeZone.getTimeZone("UTC")
                                }
                                viewModel.addUnavailableDate(formatter.format(Date(selectedMillis)))
                            }
                            showDatePicker = false
                        },
                        enabled = datePickerState.selectedDateMillis != null
                    ) {
                        Text(stringResource(R.string.picker_confirm))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showDatePicker = false }) {
                        Text(stringResource(R.string.picker_cancel))
                    }
                }
            ) {
                DatePicker(state = datePickerState)
            }
        }

        if (state.unavailableDates.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.unavailableDates.forEach { dateStr ->
                    InputChip(
                        selected = true,
                        onClick = { viewModel.removeUnavailableDate(dateStr) },
                        label = { Text(dateStr, style = MaterialTheme.typography.labelSmall) },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove date $dateStr",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = InputChipDefaults.inputChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                            selectedTrailingIconColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    )
                }
            }
        }
    }
}

@Composable
internal fun EventSpaceStep3Sections(
    state: EventSpaceFormState,
    viewModel: EventSpaceViewModel,
    allSpaces: List<EventSpaceEntity> = emptyList(),
    spaceFacilities: List<CatalogueItemEntity> = emptyList(),
    canManageAdditionalSpaces: Boolean = true,
    canManageFacilities: Boolean = true,
    canManageServices: Boolean = true,
    onToggleFacilityDisabled: (CatalogueItemEntity, Boolean) -> Unit = { _, _ -> },
    onViewFacility: (CatalogueItemEntity) -> Unit = {},
    onAlterFacility: (CatalogueItemEntity) -> Unit = {},
    onDeleteFacility: (CatalogueItemEntity) -> Unit = {},
    onAddFacility: () -> Unit = {}
) {
    // Section 1: Bidding & Reservation Policy (Reservations-Only v1)
    SectionSurfaceCard(title = "BIDDING & RESERVATION POLICY") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Enable Bidding",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Allows customers to submit custom price proposals per slot.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = state.isBiddingEnabled,
                onCheckedChange = { viewModel.toggleBidding(it) },
                modifier = Modifier.testTag("enable_bidding_switch")
            )
        }

        AnimatedVisibility(visible = state.isBiddingEnabled) {
            Column(modifier = Modifier.padding(top = 12.dp)) {
                OutlinedTextField(
                    value = state.minAcceptableBidPerSlot,
                    onValueChange = { viewModel.updateMinBid(it) },
                    label = { Text("Minimum Acceptable Bid per Slot (${state.currency})") },
                    placeholder = { Text("Private rejection threshold") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    isError = state.minBidError != null,
                    supportingText = {
                        if (state.minBidError != null) {
                            Text(state.minBidError, color = MaterialTheme.colorScheme.error)
                        } else {
                            Text("Private threshold. Bids below this are auto-rejected after 2 minutes with a generic rejection notification.")
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("min_bid_input"),
                    singleLine = true
                )
            }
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
                    text = "Reservations-only booking: confirmed through two-way mutual agreement between owner and customer.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }
    }

    if (canManageAdditionalSpaces) {
        Spacer(modifier = Modifier.height(16.dp))

        // Section 2: Additional Event Spaces (Dropdown with photo + name card summaries)
        AdditionalEventSpacesDropdownSection(
            currentSpaceId = state.id,
            allSpaces = allSpaces,
            enabled = state.additionalSpacesEnabled,
            linkedSpaceIds = state.linkedAdditionalSpaceIds,
            onToggleEnabled = viewModel::toggleAdditionalSpacesEnabled,
            onAddLinkedSpace = viewModel::addLinkedAdditionalSpace,
            onRemoveLinkedSpace = viewModel::removeLinkedAdditionalSpace
        )
    }

    if (canManageFacilities || canManageServices) {
        Spacer(modifier = Modifier.height(16.dp))

        // Section 3: Space-Owned Facilities & Services (Toggle + Cards with Toggle/View/Alter/Delete + Add button)
        SpaceFacilitiesServicesSection(
            title = "FACILITIES & SERVICES",
            enabled = state.facilitiesEnabled,
            items = spaceFacilities,
            canManageFacilities = canManageFacilities,
            canManageServices = canManageServices,
            onToggleEnabled = viewModel::toggleFacilitiesEnabled,
            onToggleItemDisabled = onToggleFacilityDisabled,
            onViewItem = onViewFacility,
            onAlterItem = onAlterFacility,
            onDeleteItem = onDeleteFacility,
            onAddFacilityOrService = onAddFacility
        )
    }

    Spacer(modifier = Modifier.height(16.dp))

    // Section 4: Additional Information
    SectionSurfaceCard(title = "ADDITIONAL INFORMATION") {
        OutlinedTextField(
            value = state.additionalInfo,
            onValueChange = { viewModel.updateAdditionalInfo(it) },
            label = { Text("Access rules, parking instructions, noise restrictions") },
            placeholder = { Text("Enter supplementary operational guidance...") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("space_additional_info_input"),
            minLines = 3,
            maxLines = 6
        )
    }
}

@Composable
fun TimePickerTriggerField(
    label: String,
    timeValue: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = timeValue,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(
                imageVector = Icons.Default.Schedule,
                contentDescription = "$label $timeValue",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimePickerDialogModal(
    title: String,
    initialTime: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val parts = initialTime.split(":")
    val initHour = (parts.getOrNull(0)?.toIntOrNull() ?: 9).coerceIn(0, 23)
    val initMinute = (parts.getOrNull(1)?.toIntOrNull() ?: 0).coerceIn(0, 59)
    val timePickerState = rememberTimePickerState(
        initialHour = initHour,
        initialMinute = initMinute,
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                TimePicker(state = timePickerState)
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val formatted = String.format(
                        Locale.US,
                        "%02d:%02d",
                        timePickerState.hour,
                        timePickerState.minute
                    )
                    onConfirm(formatted)
                }
            ) {
                Text(stringResource(R.string.picker_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.picker_cancel))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OperatingWindowCard(
    index: Int,
    window: OperatingWindow,
    canRemove: Boolean,
    onUpdate: (OperatingWindow) -> Unit,
    onRemove: () -> Unit
) {
    var editingTimeField by remember { mutableStateOf<String?>(null) }

    Surface(
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Window ${index + 1}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                if (canRemove) {
                    IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove window",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimePickerTriggerField(
                    label = stringResource(R.string.picker_from),
                    timeValue = window.startTime,
                    onClick = { editingTimeField = "FROM" },
                    modifier = Modifier.weight(1f)
                )
                TimePickerTriggerField(
                    label = stringResource(R.string.picker_to),
                    timeValue = window.endTime,
                    onClick = { editingTimeField = "TO" },
                    modifier = Modifier.weight(1f)
                )
            }

            if (editingTimeField != null) {
                val isFrom = editingTimeField == "FROM"
                TimePickerDialogModal(
                    title = if (isFrom) "Update Start Time" else "Update End Time",
                    initialTime = if (isFrom) window.startTime else window.endTime,
                    onDismiss = { editingTimeField = null },
                    onConfirm = { picked ->
                        val updated = if (isFrom) window.copy(startTime = picked) else window.copy(endTime = picked)
                        onUpdate(updated)
                        editingTimeField = null
                    }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            val days = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                days.forEach { day ->
                    val isSelected = window.daysOfWeek.contains(day)
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            val updatedDays = if (isSelected) window.daysOfWeek - day else window.daysOfWeek + day
                            onUpdate(window.copy(daysOfWeek = updatedDays))
                        },
                        label = { Text(day, style = MaterialTheme.typography.labelSmall) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }
        }
    }
}
