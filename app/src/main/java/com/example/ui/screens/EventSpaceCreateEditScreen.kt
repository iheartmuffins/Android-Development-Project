package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.CatalogueItemEntity
import com.example.data.model.EventSpaceEntity
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.copyPickedImageToInternalStorage
import com.example.ui.eventspace.EventSpaceViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventSpaceCreateEditScreen(
    viewModel: EventSpaceViewModel,
    onNavigateBack: () -> Unit,
    onSaveSuccess: (EventSpaceEntity) -> Unit,
    onAddFacility: () -> Unit = {},
    onViewFacility: (CatalogueItemEntity) -> Unit = {},
    onAlterFacility: (CatalogueItemEntity) -> Unit = {},
    onToggleFacilityDisabled: (CatalogueItemEntity, Boolean) -> Unit = { _, _ -> },
    onDeleteFacility: (CatalogueItemEntity) -> Unit = {},
    canManageQuestions: Boolean = true,
    canManageAdditionalSpaces: Boolean = true,
    canManageFacilities: Boolean = true,
    canManageServices: Boolean = true,
    modifier: Modifier = Modifier
) {
    val state by viewModel.formState.collectAsStateWithLifecycle()
    val listState by viewModel.listUiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val multiPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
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
        val ok = viewModel.saveSpace { savedEntity ->
            onSaveSuccess(savedEntity)
        }
        if (!ok) {
            scope.launch {
                snackbarHostState.showSnackbar("Please correct the highlighted fields before saving.")
            }
        }
    }

    BackHandler {
        if (state.currentStep > 0) {
            viewModel.setCurrentStep(state.currentStep - 1)
        } else {
            onNavigateBack()
        }
    }

    Scaffold(
        modifier = modifier.testTag("event_space_create_edit_screen"),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = if (state.isEditMode) "Edit Event Space" else "Create Event Space",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "OWNER / SELLER MODE • Step ${state.currentStep + 1} of 3",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(
                            onClick = onNavigateBack,
                            modifier = Modifier.testTag("create_edit_back_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    actions = {
                        HelpTooltipButton(
                            title = stringResource(R.string.help_space_form_title),
                            body = stringResource(R.string.help_space_form_body),
                            testTag = "create_edit_help_btn"
                        )
                        // Compact TopAppBar button -> Icon only; active only when changes exist
                        IconButton(
                            onClick = performSave,
                            enabled = canSave,
                            modifier = Modifier.testTag("top_save_space_btn")
                        ) {
                            if (state.isSaving) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = if (state.isEditMode) "Save Changes" else "Create Event Space"
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )

                // Step 1 | Step 2 | Step 3 Top Navigation (shown for both Create and Edit)
                EventSpaceStepBar(
                    currentStep = state.currentStep,
                    stepErrors = listOf(state.step1HasError, state.step2HasError, state.step3HasError),
                    onSelectStep = { viewModel.setCurrentStep(it) }
                )
            }
        },
        bottomBar = {
            Surface(
                tonalElevation = 8.dp,
                shadowElevation = 8.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                // 1/2-width buttons -> Text words only (Tier 2 uniformity rule)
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
                            .testTag("cancel_space_btn")
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = performSave,
                        enabled = canSave,
                        modifier = Modifier
                            .weight(1.5f)
                            .height(48.dp)
                            .testTag("submit_space_btn"),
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
                                text = if (state.isEditMode) "Save Changes" else "Create Event Space",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Crossfade(
            targetState = state.currentStep,
            label = "EventSpaceWizardStep",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) { step ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                item {
                    when (step) {
                        0 -> EventSpaceStep1Sections(
                            state = state,
                            viewModel = viewModel,
                            onAddPhotosClick = {
                                multiPhotoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            canManageQuestions = canManageQuestions
                        )
                        1 -> EventSpaceStep2Sections(
                            state = state,
                            viewModel = viewModel
                        )
                        else -> {
                            val currentFacilities = if (state.isEditMode && state.id > 0L) {
                                listState.catalogueItems.filter { it.spaceId == state.id }
                            } else {
                                state.draftFacilities
                            }
                            EventSpaceStep3Sections(
                                state = state,
                                viewModel = viewModel,
                                allSpaces = listState.spaces,
                                spaceFacilities = currentFacilities,
                                canManageAdditionalSpaces = canManageAdditionalSpaces,
                                canManageFacilities = canManageFacilities,
                                canManageServices = canManageServices,
                                onToggleFacilityDisabled = onToggleFacilityDisabled,
                                onViewFacility = onViewFacility,
                                onAlterFacility = onAlterFacility,
                                onDeleteFacility = onDeleteFacility,
                                onAddFacility = onAddFacility
                            )
                        }
                    }
                }

                // Inline Previous / Next step navigation row for effortless step progression
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (step > 0) {
                            OutlinedButton(
                                onClick = { viewModel.setCurrentStep(step - 1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("space_step_prev_btn")
                            ) {
                                Text("Previous Step")
                            }
                        }
                        if (step < 2) {
                            OutlinedButton(
                                onClick = { viewModel.setCurrentStep(step + 1) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("space_step_next_btn")
                            ) {
                                Text("Next Step")
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}
