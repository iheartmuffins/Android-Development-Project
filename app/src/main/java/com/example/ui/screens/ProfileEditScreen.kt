package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.HostTypeOptions
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.ProfileAvatar
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.components.copyPickedImageToInternalStorage
import com.example.ui.profile.ProfileViewModel
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import kotlinx.coroutines.launch

/**
 * Full-page Profile editor shared by Owner / Seller View and Customer View.
 * Uses Android Photo Picker (zero storage permissions) and dirty-only Save Changes activation.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProfileEditScreen(
    viewModel: ProfileViewModel,
    onNavigateBack: () -> Unit,
    onProfileSaved: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.editorUiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    BackHandler {
        onNavigateBack()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val savedPath = copyPickedImageToInternalStorage(context, uri)
                if (savedPath != null) {
                    viewModel.updatePhotoUri(savedPath)
                }
            }
        }
    }

    val canSave = uiState.hasUnsavedChanges && !uiState.isSaving

    Scaffold(
        modifier = modifier.testTag("profile_edit_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (uiState.isOwnerProfile) "Edit Owner Profile" else "Edit Profile",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (uiState.isOwnerProfile) {
                                "OWNER / SELLER MODE • Host Identity & Contact"
                            } else {
                                "CUSTOMER MODE • Profile & Contact"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (uiState.isOwnerProfile) {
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
                        modifier = Modifier.testTag("profile_edit_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_profile_edit_title),
                        body = stringResource(R.string.help_profile_edit_body),
                        testTag = "profile_edit_help_btn"
                    )
                    IconButton(
                        onClick = { viewModel.saveProfile(onProfileSaved) },
                        enabled = canSave,
                        modifier = Modifier.testTag("profile_edit_top_save_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Save profile changes"
                        )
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1/2-width buttons -> Text words only (Tier 2 uniformity rule)
                    OutlinedButton(
                        onClick = onNavigateBack,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("profile_edit_cancel_btn")
                    ) {
                        Text("Cancel", maxLines = 1)
                    }
                    Button(
                        onClick = { viewModel.saveProfile(onProfileSaved) },
                        enabled = canSave,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("profile_edit_save_btn")
                    ) {
                        Text("Save Changes", maxLines = 1)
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
            if (uiState.errorMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusErrorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = uiState.errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = StatusError,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // SECTION 1: Profile Photo / Logo
            item {
                SectionSurfaceCard(
                    title = if (uiState.isOwnerProfile) "PROFILE PHOTO / BUSINESS LOGO" else "PROFILE PHOTO"
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProfileAvatar(
                            displayName = uiState.displayName.ifBlank { "VO" },
                            photoUri = uiState.photoUri,
                            size = 76.dp
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Full-width inside column -> Icon + descriptive words
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("profile_pick_photo_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddPhotoAlternate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (uiState.photoUri == null) "Choose Photo" else "Change Photo")
                            }
                            if (uiState.photoUri != null) {
                                OutlinedButton(
                                    onClick = { viewModel.updatePhotoUri(null) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("profile_remove_photo_btn")
                                ) {
                                    Text("Remove Photo")
                                }
                            }
                        }
                    }
                }
            }

            // SECTION 2: Public Identity
            item {
                SectionSurfaceCard(
                    title = if (uiState.isOwnerProfile) "PUBLIC HOST INFORMATION" else "PUBLIC PROFILE"
                ) {
                    OutlinedTextField(
                        value = uiState.displayName,
                        onValueChange = viewModel::updateDisplayName,
                        label = {
                            Text(
                                if (uiState.isOwnerProfile) {
                                    "Owner / Business Name *"
                                } else {
                                    "Display Name *"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_display_name_input")
                    )

                    if (uiState.isOwnerProfile) {
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "Host Type",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HostTypeOptions.all.forEach { option ->
                                val selected = uiState.hostType == option
                                FilterChip(
                                    selected = selected,
                                    onClick = { viewModel.updateHostType(option) },
                                    label = { Text(option) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier.testTag("profile_host_type_${option.take(10).lowercase()}")
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = uiState.city,
                        onValueChange = viewModel::updateCity,
                        label = { Text("Primary City / Location") },
                        placeholder = { Text("e.g., San Francisco, CA") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_city_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = uiState.bio,
                        onValueChange = viewModel::updateBio,
                        label = {
                            Text(
                                if (uiState.isOwnerProfile) {
                                    "About You / Your Venue Group"
                                } else {
                                    "Short Bio"
                                }
                            )
                        },
                        placeholder = {
                            Text(
                                if (uiState.isOwnerProfile) {
                                    "Describe your hosting experience and the types of events you specialize in."
                                } else {
                                    "Share a brief note about the events you organize."
                                }
                            )
                        },
                        minLines = 3,
                        maxLines = 5,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_bio_input")
                    )
                }
            }

            // SECTION 3: Private Contact Information
            item {
                SectionSurfaceCard(title = "PRIVATE CONTACT INFORMATION") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Never shown publicly. Only unlocked on a bid or booking when both sides enable Contact Information sharing.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = uiState.privateEmail,
                        onValueChange = viewModel::updatePrivateEmail,
                        label = { Text("Private Email") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_email_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = uiState.privatePhone,
                        onValueChange = viewModel::updatePrivatePhone,
                        label = { Text("Private Phone Number") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_phone_input")
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
