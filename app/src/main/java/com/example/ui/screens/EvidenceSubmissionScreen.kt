package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.booking.BookingPolicyEngine
import com.example.data.schedule.ScheduleSlotCalculator
import com.example.ui.booking.BookingViewModel
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.SectionSurfaceCard
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EvidenceSubmissionScreen(
    viewModel: BookingViewModel,
    onNavigateBack: () -> Unit,
    onClaimSubmitted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val detailState by viewModel.bookingDetailUiState.collectAsStateWithLifecycle()
    val formState by viewModel.claimFormUiState.collectAsStateWithLifecycle()
    val booking = detailState.booking

    // Zero-permission Android Photo Picker (Google Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.addClaimEvidenceUri(uri.toString())
        }
    }

    BackHandler {
        onNavigateBack()
    }

    Scaffold(
        modifier = modifier.testTag("evidence_submission_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Report Unusable Space",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "CUSTOMER CLAIM • 100% Refund Eligibility",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.testTag("evidence_submission_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to booking snapshot"
                        )
                    }
                },
                actions = {
                    HelpTooltipButton(
                        title = stringResource(R.string.help_evidence_submission_title),
                        body = stringResource(R.string.help_evidence_submission_body),
                        testTag = "evidence_submission_help_btn"
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        bottomBar = {
            Surface(
                tonalElevation = 3.dp,
                shadowElevation = 4.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    // Full-width button -> Icon + descriptive words
                    Button(
                        onClick = {
                            viewModel.submitUnusabilityClaim {
                                onClaimSubmitted()
                            }
                        },
                        enabled = !formState.isSubmitting && booking != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("submit_unusability_claim_btn")
                    ) {
                        Icon(imageVector = Icons.Default.ReportProblem, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Submit 100% Refund Claim")
                    }
                }
            }
        }
    ) { innerPadding ->
        if (booking == null) return@Scaffold

        val totalMinutes = booking.totalBookedMinutes.coerceAtLeast(1)
        val enteredMinutes = formState.minutesLostText.toIntOrNull() ?: 0
        val computedPercent = (enteredMinutes.toDouble() / totalMinutes.toDouble()) * 100.0
        val meetsTimeThreshold = computedPercent >= BookingPolicyEngine.UNUSABILITY_MIN_TIME_LOST_PERCENT

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SectionSurfaceCard(title = "QUALIFYING POLICY RULES") {
                    Text(
                        text = "Booking: ${booking.activityName} at ${booking.spaceNameSnapshot}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "• Potential full refund: ${booking.currency} ${String.format(Locale.US, "%.2f", booking.totalAgreedAmount)}\n• Total booked duration: $totalMinutes minutes (minimum ${((totalMinutes * 0.20) + 0.999).toInt()} mins = 20% required)\n• 3-day evidence deadline: ${ScheduleSlotCalculator.formatFullDateDisplay(detailState.evidenceDeadlineIso)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (formState.validationError != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = StatusErrorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = formState.validationError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusError,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            item {
                SectionSurfaceCard(title = "TIME LOST & NON-USE VERIFICATION") {
                    OutlinedTextField(
                        value = formState.minutesLostText,
                        onValueChange = viewModel::onClaimMinutesLostChange,
                        label = { Text("Booked Minutes Lost (Provider Failure)") },
                        placeholder = { Text("e.g., ${((totalMinutes * 0.25).toInt()).coerceAtLeast(30)}") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("claim_minutes_lost_input")
                    )

                    if (enteredMinutes > 0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (meetsTimeThreshold) StatusActiveContainer else StatusWarningContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (meetsTimeThreshold) {
                                    "Eligible: ${String.format(Locale.US, "%.1f", computedPercent.coerceAtMost(100.0))}% of $totalMinutes booked minutes lost (≥ 20% requirement met)."
                                } else {
                                    "Below threshold: ${String.format(Locale.US, "%.1f", computedPercent)}% of $totalMinutes booked minutes lost (requires ≥ 20%)."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (meetsTimeThreshold) StatusActive else StatusWarning,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { viewModel.onClaimSpaceUnusedChange(!formState.confirmedSpaceUnused) }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = formState.confirmedSpaceUnused,
                            onCheckedChange = viewModel::onClaimSpaceUnusedChange,
                            modifier = Modifier.testTag("claim_space_unused_checkbox")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "I confirm the rented event space was not used to hold my event due to this provider failure.",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item {
                SectionSurfaceCard(title = "PROVIDER FAILURE DETAILS & EVIDENCE") {
                    OutlinedTextField(
                        value = formState.failureDescription,
                        onValueChange = viewModel::onClaimDescriptionChange,
                        label = { Text("Describe what made the space unusable") },
                        placeholder = { Text("e.g., Venue remained locked 45 mins past start time / power outage prevented event setup...") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("claim_description_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    // Full-width button -> Icon + descriptive words
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = formState.evidenceUris.size < 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("claim_add_photo_btn")
                    ) {
                        Icon(imageVector = Icons.Default.AddPhotoAlternate, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Attach Supporting Photo (${formState.evidenceUris.size}/6)")
                    }

                    if (formState.evidenceUris.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(formState.evidenceUris) { uri ->
                                Box(modifier = Modifier.size(84.dp)) {
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = "Attached evidence photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(24.dp)
                                            .clickable { viewModel.removeClaimEvidenceUri(uri) }
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Remove photo",
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
