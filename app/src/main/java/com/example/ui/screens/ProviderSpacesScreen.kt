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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.EventSpaceEntity
import com.example.ui.components.HelpTooltipButton
import com.example.ui.components.RoleModeSwitchPill
import com.example.ui.components.StatusBadgePill
import com.example.ui.components.VenueCoverImage
import com.example.ui.eventspace.EventSpaceViewModel
import com.example.ui.theme.StatusActive
import com.example.ui.theme.StatusActiveContainer
import com.example.ui.theme.StatusDisabled
import com.example.ui.theme.StatusDisabledContainer
import com.example.ui.theme.StatusNegotiation
import com.example.ui.theme.StatusNegotiationContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProviderSpacesScreen(
    viewModel: EventSpaceViewModel,
    onCreateSpace: () -> Unit,
    onSelectSpace: (EventSpaceEntity) -> Unit,
    onEditSpace: (EventSpaceEntity) -> Unit,
    onScheduleSpace: (EventSpaceEntity) -> Unit,
    onSwitchToCustomerMode: () -> Unit,
    embeddedInShell: Boolean = false,
    externalSnackbarHostState: SnackbarHostState? = null,
    allowedSpaceIds: Set<Long>? = null,
    canCreateSpace: Boolean = true,
    canEditSpace: Boolean = true,
    canDisableSpace: Boolean = true,
    canViewSchedule: Boolean = true,
    onSpaceDisabledChanged: ((EventSpaceEntity, Boolean) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.listUiState.collectAsStateWithLifecycle()
    val visibleSpaces = remember(uiState.spaces, allowedSpaceIds) {
        if (allowedSpaceIds == null) uiState.spaces else uiState.spaces.filter { it.id in allowedSpaceIds }
    }
    val snackbarHostState = externalSnackbarHostState ?: remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val bodyContent: @Composable (Modifier) -> Unit = { contentModifier ->
        Box(
            modifier = contentModifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (visibleSpaces.isEmpty()) {
                EmptySpacesState(
                    canCreateSpace = canCreateSpace,
                    onCreateSpace = {
                        viewModel.initFormForCreate()
                        onCreateSpace()
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 88.dp)
                ) {
                    items(
                        items = visibleSpaces,
                        key = { it.id }
                    ) { space ->
                        EventSpaceCard(
                            space = space,
                            canEditSpace = canEditSpace,
                            canDisableSpace = canDisableSpace,
                            canViewSchedule = canViewSchedule,
                            onViewClick = { onSelectSpace(space) },
                            onEditClick = { onEditSpace(space) },
                            onScheduleClick = { onScheduleSpace(space) },
                            onToggleActive = { isActiveNow ->
                                val disabledNow = !isActiveNow
                                viewModel.setSpaceDisabled(space.id, disabledNow)
                                onSpaceDisabledChanged?.invoke(space, disabledNow)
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
                                        viewModel.setSpaceDisabled(space.id, !disabledNow)
                                        onSpaceDisabledChanged?.invoke(space, !disabledNow)
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (embeddedInShell) {
        Box(modifier = modifier.fillMaxSize().testTag("provider_spaces_screen")) {
            bodyContent(Modifier)
            if (externalSnackbarHostState == null) {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    } else {
        Scaffold(
            modifier = modifier.testTag("provider_spaces_screen"),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                com.example.ui.components.VenuePrimaryTopBar(
                    isOwnerMode = true,
                    onSwitchMode = onSwitchToCustomerMode
                )
            },
            floatingActionButton = {
                if (canCreateSpace) {
                    com.example.ui.components.CompositeAddFab(
                        entityIcon = Icons.Default.Domain,
                        contentDescription = "Create Event Space",
                        onClick = {
                            viewModel.initFormForCreate()
                            onCreateSpace()
                        },
                        testTag = "create_space_fab"
                    )
                }
            }
        ) { innerPadding ->
            bodyContent(Modifier.padding(innerPadding))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EventSpaceCard(
    space: EventSpaceEntity,
    canEditSpace: Boolean = true,
    canDisableSpace: Boolean = true,
    canViewSchedule: Boolean = true,
    onViewClick: () -> Unit,
    onEditClick: () -> Unit,
    onScheduleClick: () -> Unit,
    onToggleActive: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isActive = !space.isDisabled
    val dimmedAlpha = if (isActive) 1f else 0.58f

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onViewClick)
            .testTag("venue_card_${space.id}"),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // 1. Header Row: Single-Line Truncated Name & Address + Active/Disabled Switch Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .graphicsLayer { alpha = dimmedAlpha }
                ) {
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
                            modifier = Modifier.padding(top = 2.dp)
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
                }

                Spacer(modifier = Modifier.width(8.dp))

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
                            onCheckedChange = onToggleActive,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = StatusActive,
                                checkedTrackColor = StatusActiveContainer
                            ),
                            modifier = Modifier
                                .testTag("toggle_active_switch_${space.id}")
                                .semantics {
                                    contentDescription = "Toggle ${space.name} active status"
                                }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 2. Single Cover Picture (dimmed when disabled)
            VenueCoverImage(
                coverImageUri = space.coverImageUri,
                spaceType = space.spaceType,
                spaceName = space.name,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .graphicsLayer { alpha = dimmedAlpha }
                    .testTag("venue_cover_image_${space.id}")
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 3. Strictly 1 Single Row of 3 Crucial Pills: Space Type | Capacity | Price per Slot
            val unitLabel = if (space.slotDurationUnit == "HOURS") "hr" else "m"
            val formattedPrice = if (space.startingPricePerSlot % 1.0 == 0.0) {
                space.startingPricePerSlot.toInt().toString()
            } else {
                String.format(java.util.Locale.US, "%.2f", space.startingPricePerSlot)
            }
            val pricingModeText = if (space.isBiddingEnabled) {
                stringResource(R.string.badge_bidding_open)
            } else {
                stringResource(R.string.badge_fixed_rate)
            }
            val attrKeys = space.customSpecifications.keys.map { it.trim() }.filter { it.isNotEmpty() }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = dimmedAlpha }
                    .testTag("owner_space_crucial_pills_${space.id}"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Domain,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = space.spaceType,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.People,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Up to ${space.capacity}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Text(
                        text = "${space.currency} $formattedPrice/${space.slotDurationAmount}$unitLabel",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 4. Secondary Venue Information in clean (x: y) text format
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = dimmedAlpha },
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pricing: ",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = pricingModeText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (space.isBiddingEnabled) {
                            StatusNegotiation
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (space.tags.isNotEmpty()) {
                    val eventsText = space.tags.take(4).joinToString(", ") +
                        if (space.tags.size > 4) " +${space.tags.size - 4} more" else ""
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Events: ",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = eventsText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (attrKeys.isNotEmpty()) {
                    val specsText = attrKeys.take(3).joinToString(", ") +
                        if (attrKeys.size > 3) " +${attrKeys.size - 3} more" else ""
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Specs: ",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = specsText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 4. Action Row: hide unauthorized buttons cleanly
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onViewClick,
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("view_space_btn_${space.id}")
                ) {
                    Text(
                        text = "View",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                if (canViewSchedule) {
                    OutlinedButton(
                        onClick = onScheduleClick,
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("schedule_space_btn_${space.id}")
                    ) {
                        Text(
                            text = stringResource(R.string.action_schedule),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (canEditSpace) {
                    Button(
                        onClick = onEditClick,
                        contentPadding = PaddingValues(horizontal = 4.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("edit_space_btn_${space.id}"),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text(
                            text = "Edit",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptySpacesState(
    canCreateSpace: Boolean = true,
    onCreateSpace: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Domain,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (canCreateSpace) "No event spaces created yet" else "No assigned event spaces",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (canCreateSpace) {
                "Create your first rentable space to configure cover photo, operating availability, and pricing."
            } else {
                "Your venue owner has not assigned any event spaces to your account yet."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (canCreateSpace) {
            Spacer(modifier = Modifier.height(24.dp))
            // Full-width button -> Icon + descriptive words
            Button(
                onClick = onCreateSpace,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("empty_create_space_btn")
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Create Event Space")
            }
        }
    }
}
