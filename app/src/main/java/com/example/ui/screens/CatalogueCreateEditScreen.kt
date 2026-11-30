package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CatalogueCategory
import com.example.data.model.CataloguePricingMode
import com.example.ui.catalogue.CatalogueViewModel
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.VenuePhotoCarousel
import com.example.ui.components.copyPickedImageToInternalStorage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CatalogueCreateEditScreen(
    viewModel: CatalogueViewModel,
    onNavigateBack: () -> Unit,
    onSaveSuccess: () -> Unit,
    canManageFacilities: Boolean = true,
    canManageServices: Boolean = true,
    modifier: Modifier = Modifier
) {
    val state by viewModel.formState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val multiPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 8)
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val persisted = uris.mapNotNull { uri ->
                    copyPickedImageToInternalStorage(context, uri)
                }
                if (persisted.isNotEmpty()) {
                    viewModel.addImageUris(persisted)
                }
                if (persisted.size < uris.size) {
                    snackbarHostState.showSnackbar("Some selected photos could not be saved locally.")
                }
            }
        }
    }

    val canSave = state.hasUnsavedChanges && !state.isSaving

    val performSave = {
        val ok = viewModel.saveItem(onSuccess = onSaveSuccess)
        if (!ok) {
            scope.launch {
                snackbarHostState.showSnackbar("Please fix the highlighted fields before saving.")
            }
        }
    }

    BackHandler {
        onNavigateBack()
    }

    Scaffold(
        modifier = modifier.testTag("catalogue_create_edit_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (state.isEditMode) "Edit Facility / Service" else "Add Facility / Service",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (state.spaceNameLabel.isNotBlank()) {
                                "OWNER / SELLER MODE • ${state.spaceNameLabel}"
                            } else {
                                "OWNER / SELLER MODE • Event Space Facility & Service"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("catalogue_form_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = "Event Space Facilities & Services",
                        body = "Configure a facility (e.g. Green Room, Catering Kitchen) or service (e.g. AV Technician, Setup Crew) specifically for this event space. Facilities and services belong only to this event space and are not inherited by other spaces.",
                        testTag = "catalogue_form_help_btn"
                    )
                    IconButton(
                        onClick = performSave,
                        enabled = canSave,
                        modifier = Modifier.testTag("catalogue_top_save_btn")
                    ) {
                        if (state.isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = if (state.isEditMode) "Save Changes" else "Save Facility or Service"
                            )
                        }
                    }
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
                // 1/2-width buttons -> Text words only
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("catalogue_cancel_btn")
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = performSave,
                        enabled = canSave,
                        modifier = Modifier
                            .weight(1.5f)
                            .height(48.dp)
                            .testTag("catalogue_submit_btn"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        if (state.isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = if (state.isEditMode) "Save Changes" else "Save Item",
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
            // Section 1: Item Identity, Category, Photos & Description
            item {
                SectionSurfaceCard(title = "1. ITEM DETAILS") {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            CatalogueCategory.FACILITY to "Facility",
                            CatalogueCategory.SERVICE to "Service"
                        ).forEach { (catKey, label) ->
                            val selected = state.category == catKey
                            val isCategoryAllowed = if (catKey == CatalogueCategory.FACILITY) {
                                canManageFacilities
                            } else {
                                canManageServices
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = when {
                                    !isCategoryAllowed -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                                    selected -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                border = BorderStroke(
                                    if (selected && isCategoryAllowed) 1.5.dp else 1.dp,
                                    when {
                                        !isCategoryAllowed -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                        selected -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.outlineVariant
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(enabled = isCategoryAllowed) { viewModel.updateCategory(catKey) }
                                    .testTag("catalogue_category_$catKey")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = when {
                                            !isCategoryAllowed -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                            selected -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }
                        }
                    }
                    if (!canManageFacilities || !canManageServices) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = if (canManageFacilities) {
                                "Your role permits managing Facilities only."
                            } else {
                                "Your role permits managing Services only."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = state.name,
                        onValueChange = viewModel::updateName,
                        label = { Text("Item Name *") },
                        placeholder = {
                            Text(
                                if (state.category == CatalogueCategory.FACILITY) "e.g. VIP Green Room, Catering Kitchen"
                                else "e.g. Dedicated AV Technician, Setup Crew"
                            )
                        },
                        isError = state.nameError != null,
                        supportingText = state.nameError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("catalogue_name_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    VenuePhotoCarousel(
                        imageUris = state.imageUris,
                        spaceType = if (state.category == CatalogueCategory.FACILITY) "Indoor" else "Hybrid",
                        spaceName = state.name.ifBlank { "Catalogue Item" },
                        height = 160.dp,
                        onRemoveAt = viewModel::removeImageUriAt,
                        testTagPrefix = "catalogue_photo"
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = {
                            multiPhotoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("catalogue_add_photos_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PhotoCamera,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (state.imageUris.isEmpty()) "Add Photos" else "Add More Photos",
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = state.description,
                        onValueChange = viewModel::updateDescription,
                        label = { Text("Description") },
                        placeholder = { Text("Describe what is included, setup coverage, or equipment specs...") },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("catalogue_description_input")
                    )
                }
            }

            // Section 2: Pricing (Fixed Rate vs Time Rate + Public Starting & Private Minimum)
            item {
                SectionSurfaceCard(title = "2. PRICING & BILLING MODE") {
                    Text(
                        text = "Pricing Model",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            CataloguePricingMode.FIXED_RATE to "Fixed Rate",
                            CataloguePricingMode.TIME_RATE to "Time Rate"
                        ).forEach { (modeKey, label) ->
                            val selected = state.pricingMode == modeKey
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
                                    .clickable { viewModel.updatePricingMode(modeKey) }
                                    .testTag("catalogue_pricing_$modeKey")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        OutlinedTextField(
                            value = state.startingPrice,
                            onValueChange = viewModel::updateStartingPrice,
                            label = { Text("Starting Price *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            isError = state.startingPriceError != null,
                            supportingText = state.startingPriceError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("catalogue_starting_price_input")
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

                    AnimatedVisibility(visible = state.pricingMode == CataloguePricingMode.TIME_RATE) {
                        Column(modifier = Modifier.padding(top = 12.dp)) {
                            Text(
                                text = "Time-Rate Billing Unit",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                OutlinedTextField(
                                    value = state.timeRateDurationAmount,
                                    onValueChange = viewModel::updateTimeRateDurationAmount,
                                    label = { Text("Every *") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    isError = state.timeRateDurationError != null,
                                    supportingText = state.timeRateDurationError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("catalogue_duration_amount_input")
                                )
                                var unitExpanded by remember { mutableStateOf(false) }
                                ExposedDropdownMenuBox(
                                    expanded = unitExpanded,
                                    onExpandedChange = { unitExpanded = it },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    OutlinedTextField(
                                        value = state.timeRateDurationUnit,
                                        onValueChange = {},
                                        readOnly = true,
                                        label = { Text("Unit") },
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
                                                viewModel.updateTimeRateDurationUnit("MINUTES")
                                                unitExpanded = false
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("HOURS") },
                                            onClick = {
                                                viewModel.updateTimeRateDurationUnit("HOURS")
                                                unitExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = state.minAcceptablePrice,
                        onValueChange = viewModel::updateMinAcceptablePrice,
                        label = { Text("Private Minimum Price (${state.currency}) — Optional") },
                        placeholder = { Text("Hidden auto-rejection floor") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = state.minPriceError != null,
                        supportingText = {
                            if (state.minPriceError != null) {
                                Text(state.minPriceError!!, color = MaterialTheme.colorScheme.error)
                            } else {
                                Text("Never displayed to customers. Used to auto-reject offers below your floor.")
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("catalogue_min_price_input")
                    )
                }
            }

            // Section 3: Specifications (2-column key-value list)
            item {
                var draftLabel by remember { mutableStateOf("") }
                var draftValue by remember { mutableStateOf("") }
                val canAddSpec = draftLabel.isNotBlank() && draftValue.isNotBlank()

                SectionSurfaceCard(title = "3. SPECIFICATIONS") {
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
                                    value = draftLabel,
                                    onValueChange = { draftLabel = it },
                                    label = { Text("Specification name") },
                                    placeholder = { Text("e.g. Crew Size, Appliances") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("catalogue_spec_label_input")
                                )
                                OutlinedTextField(
                                    value = draftValue,
                                    onValueChange = { draftValue = it },
                                    label = { Text("Details") },
                                    placeholder = { Text("e.g. 4 staff members") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("catalogue_spec_value_input")
                                )
                            }
                            FilledIconButton(
                                onClick = {
                                    viewModel.addCustomSpec(draftLabel, draftValue)
                                    draftLabel = ""
                                    draftValue = ""
                                },
                                enabled = canAddSpec,
                                shape = CircleShape,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("catalogue_spec_add_btn")
                            ) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = "Add specification")
                            }
                        }
                    }

                    if (state.customSpecs.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.customSpecs.forEachIndexed { idx, (label, value) ->
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                text = value,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        IconButton(onClick = { viewModel.removeCustomSpec(idx) }) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove specification",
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

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}
