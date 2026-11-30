package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Domain
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.data.local.AppDatabase
import com.example.data.local.PrototypeSampleDataSeeder
import com.example.data.model.AddOnJsonCodec
import com.example.data.model.AuthAccountType
import com.example.data.model.TeamActivityCategory
import com.example.data.repository.BidRepository
import com.example.data.repository.BookingRepository
import com.example.data.repository.CatalogueRepository
import com.example.data.repository.EventSpaceRepository
import com.example.data.repository.RoleManagementRepository
import com.example.data.repository.ScheduleRepository
import com.example.data.repository.UserProfileRepository
import com.example.data.roles.RoleActivityFilterEngine
import com.example.data.roles.RolePermissionEngine
import com.example.data.roles.TeamActivityFilterState
import com.example.data.settings.AppThemeMode
import com.example.data.settings.SettingsRepository
import com.example.ui.auth.AuthViewModel
import com.example.ui.booking.BookingViewModel
import com.example.ui.bookings.UnifiedBookingsViewModel
import com.example.ui.catalogue.CatalogueViewModel
import com.example.ui.components.CompositeAddFab
import com.example.ui.components.CustomerTab
import com.example.ui.components.OwnerTab
import com.example.ui.components.ShellNavDestination
import com.example.ui.components.VenueTabbedShell
import com.example.ui.customer.CustomerBiddingViewModel
import com.example.ui.eventspace.EventSpaceViewModel
import com.example.ui.negotiation.NegotiationViewModel
import com.example.ui.profile.ProfileViewModel
import com.example.ui.roles.RoleManagementViewModel
import com.example.ui.schedule.ScheduleViewModel
import com.example.ui.settings.SettingsViewModel
import com.example.ui.screens.AlterPeriodScreen
import com.example.ui.screens.AssignPeopleToRoleScreen
import com.example.ui.screens.AuthLoginScreen
import com.example.ui.screens.AuthSignUpScreen
import com.example.ui.screens.BidAddOnPickerMode
import com.example.ui.screens.BidAddOnSelectionScreen
import com.example.ui.screens.BidSubmissionScreen
import com.example.ui.screens.BlockHistoryScreen
import com.example.ui.screens.BookingSnapshotScreen
import com.example.ui.screens.CatalogueCreateEditScreen
import com.example.ui.screens.CustomerMarketplaceFilterScreen
import com.example.ui.screens.CustomerMarketplaceScreen
import com.example.ui.screens.CustomerSpaceDetailScreen
import com.example.ui.screens.DateManagementOverviewScreen
import com.example.ui.screens.DateManagementScreen
import com.example.ui.screens.EventSpaceCreateEditScreen
import com.example.ui.screens.EventSpaceDetailScreen
import com.example.ui.screens.FacilityServiceDetailScreen
import com.example.ui.screens.FilterHistoryScreen
import com.example.ui.screens.FinalReviewScreen
import com.example.ui.screens.OwnerPublicProfileScreen
import com.example.ui.screens.PersonCreateEditScreen
import com.example.ui.screens.PersonDetailScreen
import com.example.ui.screens.ProfileEditScreen
import com.example.ui.screens.ProfileTabScreen
import com.example.ui.screens.ProposalReviewScreen
import com.example.ui.screens.ProviderSpacesScreen
import com.example.ui.screens.RoleCreateEditScreen
import com.example.ui.screens.RoleDetailScreen
import com.example.ui.screens.RoleManagementScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SlotProposalsScreen
import com.example.ui.screens.UnifiedBookingsScreen
import com.example.ui.theme.VenueOpsTheme
import kotlinx.coroutines.launch

sealed class VenueScreen {
    object AuthLogin : VenueScreen()
    data class AuthSignUp(
        val initialAccountType: String = AuthAccountType.CUSTOMER
    ) : VenueScreen()
    object OwnerShell : VenueScreen()
    object CustomerShell : VenueScreen()
    object CreateEditSpace : VenueScreen()
    data class FacilityServiceEditor(
        val returnRoute: VenueScreen
    ) : VenueScreen()
    data class FacilityServiceDetail(
        val itemId: Long,
        val isDraftSpace: Boolean,
        val spaceName: String,
        val returnRoute: VenueScreen
    ) : VenueScreen()
    data class SpaceDetail(val spaceId: Long) : VenueScreen()
    data class ScheduleOverview(val spaceId: Long) : VenueScreen()
    data class DateManagement(val spaceId: Long, val dateIso: String) : VenueScreen()
    data class SlotProposals(val spaceId: Long, val dateIso: String, val startTime: String) : VenueScreen()
    object CustomerMarketplaceFilter : VenueScreen()
    data class CustomerSpaceDetail(val spaceId: Long) : VenueScreen()
    data class BidSubmission(val spaceId: Long) : VenueScreen()
    data class BidAddOnSelection(
        val spaceId: Long,
        val mode: BidAddOnPickerMode,
        val initialSelectedItemKey: String? = null,
        val initialTabIndex: Int = 0
    ) : VenueScreen()
    data class ProposalReview(
        val proposalId: Long,
        val isOwnerView: Boolean,
        val returnRoute: VenueScreen
    ) : VenueScreen()
    data class AlterProposalPeriod(
        val proposalId: Long,
        val isOwnerView: Boolean,
        val returnRoute: VenueScreen
    ) : VenueScreen()
    data class BlockHistory(
        val proposalId: Long,
        val isOwnerView: Boolean,
        val returnRoute: VenueScreen
    ) : VenueScreen()
    data class FinalReview(
        val proposalId: Long,
        val isOwnerView: Boolean,
        val returnRoute: VenueScreen
    ) : VenueScreen()
    data class BookingSnapshot(
        val bookingId: Long,
        val isOwnerView: Boolean,
        val returnRoute: VenueScreen
    ) : VenueScreen()
    data class RoleDetail(
        val roleId: Long,
        val returnRoute: VenueScreen = OwnerShell
    ) : VenueScreen()
    data class AssignPeopleToRole(
        val roleId: Long,
        val returnRoute: VenueScreen
    ) : VenueScreen()
    data class ActivityHistoryFilter(
        val isRoleHistory: Boolean,
        val roleId: Long? = null,
        val memberId: Long? = null,
        val returnRoute: VenueScreen
    ) : VenueScreen()
    data class PersonDetail(
        val memberId: Long,
        val returnRoute: VenueScreen = OwnerShell
    ) : VenueScreen()
    data class RoleEditor(
        val returnRoute: VenueScreen = OwnerShell
    ) : VenueScreen()
    data class PersonEditor(
        val returnRoute: VenueScreen = OwnerShell
    ) : VenueScreen()
    data class ProfileEdit(
        val isOwnerProfile: Boolean,
        val returnRoute: VenueScreen
    ) : VenueScreen()
    data class OwnerPublicProfile(
        val isOwnerPreview: Boolean,
        val returnRoute: VenueScreen
    ) : VenueScreen()
}

class MainActivity : ComponentActivity() {

    private val database by lazy { AppDatabase.getInstance(applicationContext) }

    private val spaceRepository by lazy {
        EventSpaceRepository(database.eventSpaceDao())
    }

    private val catalogueRepository by lazy {
        CatalogueRepository(database.catalogueDao())
    }

    private val scheduleRepository by lazy {
        ScheduleRepository(database.scheduleDao())
    }

    private val bidRepository by lazy {
        BidRepository(database.bidDao())
    }

    private val bookingRepository by lazy {
        BookingRepository(database.bookingDao())
    }

    private val roleManagementRepository by lazy {
        RoleManagementRepository(database.roleManagementDao())
    }

    private val userProfileRepository by lazy {
        UserProfileRepository(database.userProfileDao())
    }

    private val settingsRepository by lazy {
        SettingsRepository(applicationContext)
    }

    private val viewModel: EventSpaceViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return EventSpaceViewModel(spaceRepository, catalogueRepository) as T
            }
        }
    }

    private val catalogueViewModel: CatalogueViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CatalogueViewModel(catalogueRepository) as T
            }
        }
    }

    private val scheduleViewModel: ScheduleViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ScheduleViewModel(spaceRepository, scheduleRepository, bidRepository) as T
            }
        }
    }

    private val customerBiddingViewModel: CustomerBiddingViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return CustomerBiddingViewModel(
                    spaceRepository,
                    scheduleRepository,
                    bidRepository,
                    userProfileRepository,
                    catalogueRepository
                ) as T
            }
        }
    }

    private val negotiationViewModel: NegotiationViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return NegotiationViewModel(
                    spaceRepository,
                    scheduleRepository,
                    bidRepository,
                    bookingRepository,
                    catalogueRepository
                ) as T
            }
        }
    }

    private val bookingViewModel: BookingViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return BookingViewModel(bookingRepository, bidRepository) as T
            }
        }
    }

    private val unifiedBookingsViewModel: UnifiedBookingsViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return UnifiedBookingsViewModel(bidRepository, bookingRepository, spaceRepository) as T
            }
        }
    }

    private val roleManagementViewModel: RoleManagementViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return RoleManagementViewModel(roleManagementRepository, spaceRepository) as T
            }
        }
    }

    private val profileViewModel: ProfileViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ProfileViewModel(userProfileRepository, spaceRepository, bookingRepository) as T
            }
        }
    }

    private val authViewModel: AuthViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return AuthViewModel(userProfileRepository, roleManagementRepository) as T
            }
        }
    }

    private val settingsViewModel: SettingsViewModel by viewModels {
        object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return SettingsViewModel(settingsRepository, userProfileRepository) as T
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        lifecycleScope.launch {
            PrototypeSampleDataSeeder.seedAllIfEmpty(
                database = database,
                spaceRepository = spaceRepository,
                catalogueRepository = catalogueRepository
            )
        }

        setContent {
            val appSettings by settingsViewModel.settingsState.collectAsStateWithLifecycle()
            val darkTheme = when (appSettings.themeMode) {
                AppThemeMode.LIGHT -> false
                AppThemeMode.DARK -> true
                AppThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            VenueOpsTheme(darkTheme = darkTheme) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    VenueAppNavigation(
                        authViewModel = authViewModel,
                        viewModel = viewModel,
                        catalogueViewModel = catalogueViewModel,
                        scheduleViewModel = scheduleViewModel,
                        customerBiddingViewModel = customerBiddingViewModel,
                        negotiationViewModel = negotiationViewModel,
                        bookingViewModel = bookingViewModel,
                        unifiedBookingsViewModel = unifiedBookingsViewModel,
                        roleManagementViewModel = roleManagementViewModel,
                        profileViewModel = profileViewModel,
                        settingsViewModel = settingsViewModel
                    )
                }
            }
        }
    }
}

@Composable
fun VenueAppNavigation(
    authViewModel: AuthViewModel,
    viewModel: EventSpaceViewModel,
    catalogueViewModel: CatalogueViewModel,
    scheduleViewModel: ScheduleViewModel,
    customerBiddingViewModel: CustomerBiddingViewModel,
    negotiationViewModel: NegotiationViewModel,
    bookingViewModel: BookingViewModel,
    unifiedBookingsViewModel: UnifiedBookingsViewModel,
    roleManagementViewModel: RoleManagementViewModel,
    profileViewModel: ProfileViewModel,
    settingsViewModel: SettingsViewModel
) {
    val authSessionState by authViewModel.sessionUiState.collectAsStateWithLifecycle()
    val appSettings by settingsViewModel.settingsState.collectAsStateWithLifecycle()
    var hasInitializedRoute by remember { mutableStateOf(false) }
    var currentScreen by remember { mutableStateOf<VenueScreen>(VenueScreen.AuthLogin) }
    var activeOwnerTab by remember { mutableStateOf(OwnerTab.VENUES) }
    var activeCustomerTab by remember { mutableStateOf(CustomerTab.EXPLORE) }
    var returnToDetailOnCancel by remember { mutableStateOf(false) }
    var roleDetailTabByRoleId by remember { mutableStateOf<Map<Long, Int>>(emptyMap()) }
    var personDetailTabByMemberId by remember { mutableStateOf<Map<Long, Int>>(emptyMap()) }

    val eventSpaceListState by viewModel.listUiState.collectAsStateWithLifecycle()
    val eventSpaceFormState by viewModel.formState.collectAsStateWithLifecycle()
    val selectedSpace by viewModel.selectedSpace.collectAsStateWithLifecycle()
    val customerSelectedSpace by customerBiddingViewModel.selectedSpace.collectAsStateWithLifecycle()
    val customerCatalogueItems by customerBiddingViewModel.allCatalogueItems.collectAsStateWithLifecycle()
    val ownerUnifiedBookingsState by unifiedBookingsViewModel.ownerUiState.collectAsStateWithLifecycle()
    val customerUnifiedBookingsState by unifiedBookingsViewModel.customerUiState.collectAsStateWithLifecycle()
    val roleManagementState by roleManagementViewModel.uiState.collectAsStateWithLifecycle()
    val roleEditorState by roleManagementViewModel.roleEditorUiState.collectAsStateWithLifecycle()
    val roleHistoryFilters by roleManagementViewModel.roleHistoryFilters.collectAsStateWithLifecycle()
    val personHistoryFilters by roleManagementViewModel.personHistoryFilters.collectAsStateWithLifecycle()
    val profileOverviewState by profileViewModel.overviewUiState.collectAsStateWithLifecycle()
    val ownerShellSnackbarHostState = remember { SnackbarHostState() }
    val customerShellSnackbarHostState = remember { SnackbarHostState() }
    val navScope = rememberCoroutineScope()

    // Initial routing from persisted AuthSessionEntity
    LaunchedEffect(authSessionState.isInitialized) {
        if (authSessionState.isInitialized && !hasInitializedRoute) {
            hasInitializedRoute = true
            if (authSessionState.isSignedIn && authSessionState.teamMemberRevocationReason == null) {
                if (authSessionState.accountType == AuthAccountType.CUSTOMER) {
                    activeCustomerTab = CustomerTab.EXPLORE
                    currentScreen = VenueScreen.CustomerShell
                } else {
                    activeOwnerTab = OwnerTab.VENUES
                    currentScreen = VenueScreen.OwnerShell
                }
            } else {
                currentScreen = VenueScreen.AuthLogin
            }
        }
    }

    // Force-sign-out active Team Member session immediately if account is disabled or deleted
    val teamRevocationReason = authSessionState.teamMemberRevocationReason
    LaunchedEffect(authSessionState.isInitialized, teamRevocationReason) {
        if (authSessionState.isInitialized && teamRevocationReason != null) {
            authViewModel.forceSignOutWithNotice(teamRevocationReason) {
                currentScreen = VenueScreen.AuthLogin
            }
        }
    }

    // Wire live operational audit logger across Schedule, Negotiation, and Booking ViewModels
    LaunchedEffect(authSessionState.actorContext) {
        val actor = authSessionState.actorContext
        val logger: (String, String, String, String, String) -> Unit = { category, permKey, title, details, target ->
            roleManagementViewModel.recordOperationalActivity(
                actorMemberId = actor.actorMemberId,
                actorName = actor.actorName,
                roleId = actor.roleId,
                roleNameSnapshot = actor.roleNameSnapshot,
                category = category,
                permissionKey = permKey,
                actionTitle = title,
                actionDetails = details,
                targetName = target
            )
        }
        scheduleViewModel.operationalAuditLogger = logger
        negotiationViewModel.operationalAuditLogger = logger
        bookingViewModel.operationalAuditLogger = logger
    }

    LaunchedEffect(profileOverviewState.ownerProfile.ownerCode) {
        roleManagementViewModel.activeOwnerCode =
            profileOverviewState.ownerProfile.ownerCode.ifBlank {
                com.example.data.model.UserProfileEntity.DEMO_OWNER_CODE
            }
    }

    // Keep Owner Bookings tab scoped to active session's space access & Bid/Booking view permissions
    LaunchedEffect(
        authSessionState.accessibleSpaceIds,
        authSessionState.effectivePermissions
    ) {
        unifiedBookingsViewModel.updateOwnerAccessScope(
            allowedSpaceIds = authSessionState.accessibleSpaceIds,
            canViewBids = authSessionState.hasPermission(RolePermissionEngine.BM_VIEW),
            canViewConfirmedBookings = authSessionState.hasPermission(RolePermissionEngine.CB_VIEW)
        )
    }

    // Apply persisted discovery & bidding privacy preferences to CustomerBiddingViewModel
    LaunchedEffect(
        appSettings.customerDefaultSort,
        appSettings.customerAutoShareContact,
        appSettings.ownerAutoShareContact
    ) {
        customerBiddingViewModel.applySettingsPreferences(
            defaultSort = appSettings.customerDefaultSort,
            customerAutoShareContact = appSettings.customerAutoShareContact,
            ownerAutoShareContact = appSettings.ownerAutoShareContact
        )
    }

    if (!authSessionState.isInitialized) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    Crossfade(targetState = currentScreen, label = "ScreenTransition") { screen ->
        when (screen) {
            is VenueScreen.AuthLogin -> {
                AuthLoginScreen(
                    viewModel = authViewModel,
                    onLoginSuccess = { accountType ->
                        if (accountType == AuthAccountType.CUSTOMER) {
                            activeCustomerTab = CustomerTab.EXPLORE
                            currentScreen = VenueScreen.CustomerShell
                        } else {
                            activeOwnerTab = OwnerTab.VENUES
                            currentScreen = VenueScreen.OwnerShell
                        }
                    },
                    onNavigateToSignUp = { initialRole ->
                        currentScreen = VenueScreen.AuthSignUp(initialAccountType = initialRole)
                    }
                )
            }

            is VenueScreen.AuthSignUp -> {
                AuthSignUpScreen(
                    viewModel = authViewModel,
                    initialAccountType = screen.initialAccountType,
                    onNavigateBackToLogin = {
                        currentScreen = VenueScreen.AuthLogin
                    },
                    onSignUpSuccess = { accountType ->
                        if (accountType == AuthAccountType.CUSTOMER) {
                            activeCustomerTab = CustomerTab.EXPLORE
                            currentScreen = VenueScreen.CustomerShell
                        } else {
                            activeOwnerTab = OwnerTab.VENUES
                            currentScreen = VenueScreen.OwnerShell
                        }
                    }
                )
            }

            is VenueScreen.OwnerShell -> {
                val canViewVenues = authSessionState.hasPermission(RolePermissionEngine.ES_VIEW)
                val canCreateVenue = authSessionState.hasPermission(RolePermissionEngine.ES_CREATE)
                val canViewBookings = authSessionState.hasAnyPermission(
                    RolePermissionEngine.BM_VIEW,
                    RolePermissionEngine.CB_VIEW
                )
                val canViewRoles = authSessionState.hasPermission(RolePermissionEngine.RM_ROLES_VIEW)
                val canViewPeople = authSessionState.hasPermission(RolePermissionEngine.RM_PEOPLE_VIEW)
                val canViewRolesTab = canViewRoles || canViewPeople

                val ownerDestinations = buildList {
                    if (canViewVenues) {
                        add(
                            ShellNavDestination(
                                tab = OwnerTab.VENUES,
                                label = stringResource(OwnerTab.VENUES.labelRes),
                                selectedIcon = OwnerTab.VENUES.selectedIcon,
                                unselectedIcon = OwnerTab.VENUES.unselectedIcon,
                                testTag = OwnerTab.VENUES.testTag
                            )
                        )
                    }
                    if (canViewBookings) {
                        add(
                            ShellNavDestination(
                                tab = OwnerTab.BOOKINGS,
                                label = stringResource(OwnerTab.BOOKINGS.labelRes),
                                selectedIcon = OwnerTab.BOOKINGS.selectedIcon,
                                unselectedIcon = OwnerTab.BOOKINGS.unselectedIcon,
                                testTag = OwnerTab.BOOKINGS.testTag,
                                badgeCount = ownerUnifiedBookingsState.needsActionCount
                            )
                        )
                    }
                    if (canViewRolesTab) {
                        add(
                            ShellNavDestination(
                                tab = OwnerTab.ROLES,
                                label = stringResource(OwnerTab.ROLES.labelRes),
                                selectedIcon = OwnerTab.ROLES.selectedIcon,
                                unselectedIcon = OwnerTab.ROLES.unselectedIcon,
                                testTag = OwnerTab.ROLES.testTag
                            )
                        )
                    }
                    add(
                        ShellNavDestination(
                            tab = OwnerTab.PROFILE,
                            label = stringResource(OwnerTab.PROFILE.labelRes),
                            selectedIcon = OwnerTab.PROFILE.selectedIcon,
                            unselectedIcon = OwnerTab.PROFILE.unselectedIcon,
                            testTag = OwnerTab.PROFILE.testTag
                        )
                    )
                    if (!authSessionState.isTeamMemberSession) {
                        add(
                            ShellNavDestination(
                                tab = OwnerTab.SETTINGS,
                                label = stringResource(OwnerTab.SETTINGS.labelRes),
                                selectedIcon = OwnerTab.SETTINGS.selectedIcon,
                                unselectedIcon = OwnerTab.SETTINGS.unselectedIcon,
                                testTag = OwnerTab.SETTINGS.testTag
                            )
                        )
                    }
                }

                val defaultOwnerTab = ownerDestinations.first().tab
                LaunchedEffect(ownerDestinations, activeOwnerTab) {
                    if (ownerDestinations.none { it.tab == activeOwnerTab }) {
                        activeOwnerTab = defaultOwnerTab
                    }
                }

                BackHandler(enabled = activeOwnerTab != defaultOwnerTab) {
                    activeOwnerTab = defaultOwnerTab
                }

                LaunchedEffect(activeOwnerTab) {
                    if (activeOwnerTab == OwnerTab.BOOKINGS) {
                        unifiedBookingsViewModel.refreshLifecycleTimers()
                    }
                }

                VenueTabbedShell(
                    isOwnerMode = true,
                    selectedTab = activeOwnerTab,
                    destinations = ownerDestinations,
                    onSelectTab = { activeOwnerTab = it },
                    onSwitchMode = {
                        if (authSessionState.isTeamMemberSession) {
                            navScope.launch {
                                ownerShellSnackbarHostState.showSnackbar(
                                    "Signed in as a Team Member. Sign out from Profile to switch accounts."
                                )
                            }
                        } else {
                            if (activeCustomerTab == CustomerTab.BOOKINGS) {
                                unifiedBookingsViewModel.refreshLifecycleTimers()
                            }
                            currentScreen = VenueScreen.CustomerShell
                        }
                    },
                    snackbarHost = { SnackbarHost(hostState = ownerShellSnackbarHostState) },
                    floatingActionButton = {
                        when (activeOwnerTab) {
                            OwnerTab.VENUES -> {
                                if (canCreateVenue) {
                                    CompositeAddFab(
                                        entityIcon = Icons.Default.Domain,
                                        contentDescription = "Create Event Space",
                                        onClick = {
                                            viewModel.selectSpace(null)
                                            viewModel.initFormForCreate(
                                                defaultCurrency = appSettings.ownerDefaultCurrency,
                                                defaultSlotDurationAmount = appSettings.ownerDefaultSlotDurationAmount,
                                                defaultSlotDurationUnit = appSettings.ownerDefaultSlotDurationUnit,
                                                defaultBiddingEnabled = appSettings.ownerDefaultBiddingEnabled
                                            )
                                            returnToDetailOnCancel = false
                                            currentScreen = VenueScreen.CreateEditSpace
                                        },
                                        testTag = "create_space_fab"
                                    )
                                }
                            }
                            OwnerTab.ROLES -> {
                                val effectiveRolesSubTab = when {
                                    canViewRoles && !canViewPeople -> 0
                                    !canViewRoles && canViewPeople -> 1
                                    else -> roleManagementState.selectedTab
                                }
                                if (effectiveRolesSubTab == 0 && authSessionState.hasPermission(RolePermissionEngine.RM_ROLES_CREATE)) {
                                    CompositeAddFab(
                                        entityIcon = Icons.Default.AdminPanelSettings,
                                        contentDescription = "Create Reusable Role",
                                        onClick = {
                                            roleManagementViewModel.startCreateRole(inlineFromPersonFlow = false)
                                            currentScreen = VenueScreen.RoleEditor(returnRoute = VenueScreen.OwnerShell)
                                        },
                                        testTag = "create_role_fab"
                                    )
                                } else if (effectiveRolesSubTab == 1 && authSessionState.hasPermission(RolePermissionEngine.RM_PEOPLE_INVITE)) {
                                    CompositeAddFab(
                                        entityIcon = Icons.Default.Person,
                                        contentDescription = "Add Team Member",
                                        onClick = {
                                            roleManagementViewModel.startAddPerson()
                                            currentScreen = VenueScreen.PersonEditor(returnRoute = VenueScreen.OwnerShell)
                                        },
                                        testTag = "invite_person_fab"
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (activeOwnerTab) {
                            OwnerTab.VENUES -> {
                                ProviderSpacesScreen(
                                    viewModel = viewModel,
                                    onCreateSpace = {
                                        viewModel.selectSpace(null)
                                        viewModel.initFormForCreate(
                                            defaultCurrency = appSettings.ownerDefaultCurrency,
                                            defaultSlotDurationAmount = appSettings.ownerDefaultSlotDurationAmount,
                                            defaultSlotDurationUnit = appSettings.ownerDefaultSlotDurationUnit,
                                            defaultBiddingEnabled = appSettings.ownerDefaultBiddingEnabled
                                        )
                                        returnToDetailOnCancel = false
                                        currentScreen = VenueScreen.CreateEditSpace
                                    },
                                    onSelectSpace = { space ->
                                        viewModel.selectSpace(space)
                                        currentScreen = VenueScreen.SpaceDetail(space.id)
                                    },
                                    onEditSpace = { space ->
                                        viewModel.selectSpace(space)
                                        viewModel.initFormForEdit(space)
                                        returnToDetailOnCancel = false
                                        currentScreen = VenueScreen.CreateEditSpace
                                    },
                                    onScheduleSpace = { space ->
                                        scheduleViewModel.openSpaceSchedule(space.id)
                                        currentScreen = VenueScreen.ScheduleOverview(space.id)
                                    },
                                    onSwitchToCustomerMode = {
                                        currentScreen = VenueScreen.CustomerShell
                                    },
                                    embeddedInShell = true,
                                    externalSnackbarHostState = ownerShellSnackbarHostState,
                                    allowedSpaceIds = authSessionState.accessibleSpaceIds,
                                    canCreateSpace = canCreateVenue,
                                    canEditSpace = authSessionState.hasPermission(RolePermissionEngine.ES_EDIT),
                                    canDisableSpace = authSessionState.hasPermission(RolePermissionEngine.ES_DISABLE),
                                    canViewSchedule = authSessionState.hasPermission(RolePermissionEngine.DM_VIEW),
                                    onSpaceDisabledChanged = { space, isDisabled ->
                                        val actor = authSessionState.actorContext
                                        roleManagementViewModel.recordOperationalActivity(
                                            actorMemberId = actor.actorMemberId,
                                            actorName = actor.actorName,
                                            roleId = actor.roleId,
                                            roleNameSnapshot = actor.roleNameSnapshot,
                                            category = TeamActivityCategory.EVENT_SPACES,
                                            permissionKey = RolePermissionEngine.ES_DISABLE,
                                            actionTitle = if (isDisabled) "Disabled Event Space" else "Activated Event Space",
                                            actionDetails = "${if (isDisabled) "Disabled" else "Activated"} \"${space.name}\" in marketplace.",
                                            targetName = space.name
                                        )
                                    }
                                )
                            }
                            OwnerTab.BOOKINGS -> {
                                UnifiedBookingsScreen(
                                    viewModel = unifiedBookingsViewModel,
                                    isOwnerView = true,
                                    onOpenProposal = { proposalId ->
                                        negotiationViewModel.openProposal(proposalId, isOwnerView = true)
                                        currentScreen = VenueScreen.ProposalReview(
                                            proposalId = proposalId,
                                            isOwnerView = true,
                                            returnRoute = VenueScreen.OwnerShell
                                        )
                                    },
                                    onOpenBooking = { bookingId ->
                                        bookingViewModel.openBooking(bookingId, isOwnerView = true)
                                        currentScreen = VenueScreen.BookingSnapshot(
                                            bookingId = bookingId,
                                            isOwnerView = true,
                                            returnRoute = VenueScreen.OwnerShell
                                        )
                                    }
                                )
                            }
                            OwnerTab.ROLES -> {
                                RoleManagementScreen(
                                    viewModel = roleManagementViewModel,
                                    onNavigateBack = { activeOwnerTab = defaultOwnerTab },
                                    onViewRole = { role ->
                                        currentScreen = VenueScreen.RoleDetail(
                                            roleId = role.id,
                                            returnRoute = VenueScreen.OwnerShell
                                        )
                                    },
                                    onOpenRoleEditor = {
                                        currentScreen = VenueScreen.RoleEditor(returnRoute = VenueScreen.OwnerShell)
                                    },
                                    onViewPerson = { member ->
                                        currentScreen = VenueScreen.PersonDetail(
                                            memberId = member.id,
                                            returnRoute = VenueScreen.OwnerShell
                                        )
                                    },
                                    onOpenPersonEditor = {
                                        currentScreen = VenueScreen.PersonEditor(returnRoute = VenueScreen.OwnerShell)
                                    },
                                    ownerProfile = profileOverviewState.ownerProfile,
                                    embeddedInShell = true,
                                    externalSnackbarHostState = ownerShellSnackbarHostState,
                                    canViewRoles = canViewRoles,
                                    canCreateRole = authSessionState.hasPermission(RolePermissionEngine.RM_ROLES_CREATE),
                                    canEditRole = authSessionState.hasPermission(RolePermissionEngine.RM_ROLES_EDIT),
                                    canDeleteRole = authSessionState.hasPermission(RolePermissionEngine.RM_ROLES_DELETE),
                                    canViewPeople = canViewPeople,
                                    canCreatePerson = authSessionState.hasPermission(RolePermissionEngine.RM_PEOPLE_INVITE),
                                    canEditPerson = authSessionState.hasPermission(RolePermissionEngine.RM_PEOPLE_CHANGE),
                                    canDeletePerson = authSessionState.hasPermission(RolePermissionEngine.RM_PEOPLE_REMOVE)
                                )
                            }
                            OwnerTab.PROFILE -> {
                                ProfileTabScreen(
                                    viewModel = profileViewModel,
                                    isOwnerMode = true,
                                    activeTeamMember = authSessionState.activeTeamMember,
                                    activeTeamRoleNames = authSessionState.activeTeamRoleNames,
                                    effectivePermissions = authSessionState.effectivePermissions,
                                    onEditProfile = {
                                        profileViewModel.startEditProfile(isOwnerProfile = true)
                                        currentScreen = VenueScreen.ProfileEdit(
                                            isOwnerProfile = true,
                                            returnRoute = VenueScreen.OwnerShell
                                        )
                                    },
                                    onPreviewPublicProfile = {
                                        currentScreen = VenueScreen.OwnerPublicProfile(
                                            isOwnerPreview = true,
                                            returnRoute = VenueScreen.OwnerShell
                                        )
                                    },
                                    onToggleVenueManagement = { enabled ->
                                        profileViewModel.setVenueManagementEnabled(enabled)
                                        if (!enabled) {
                                            activeCustomerTab = CustomerTab.PROFILE
                                            currentScreen = VenueScreen.CustomerShell
                                            navScope.launch {
                                                customerShellSnackbarHostState.showSnackbar("Venue Management disabled.")
                                            }
                                        }
                                    },
                                    onSwitchToCustomerView = {
                                        if (activeCustomerTab == CustomerTab.BOOKINGS) {
                                            unifiedBookingsViewModel.refreshLifecycleTimers()
                                        }
                                        activeCustomerTab = CustomerTab.EXPLORE
                                        currentScreen = VenueScreen.CustomerShell
                                    },
                                    onSignOut = {
                                        authViewModel.signOut {
                                            currentScreen = VenueScreen.AuthLogin
                                        }
                                    },
                                    onOwnerIdCopied = { msg ->
                                        navScope.launch {
                                            ownerShellSnackbarHostState.showSnackbar(msg)
                                        }
                                    },
                                    themeMode = appSettings.themeMode,
                                    onSelectThemeMode = settingsViewModel::setThemeMode
                                )
                            }
                            OwnerTab.SETTINGS -> {
                                SettingsScreen(
                                    viewModel = settingsViewModel,
                                    isOwnerMode = true,
                                    onShowMessage = { msg ->
                                        navScope.launch {
                                            ownerShellSnackbarHostState.showSnackbar(msg)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            is VenueScreen.CustomerShell -> {
                BackHandler(enabled = activeCustomerTab != CustomerTab.EXPLORE) {
                    activeCustomerTab = CustomerTab.EXPLORE
                }

                LaunchedEffect(activeCustomerTab) {
                    if (activeCustomerTab == CustomerTab.BOOKINGS) {
                        unifiedBookingsViewModel.refreshLifecycleTimers()
                    }
                }

                val customerDestinations = listOf(
                    ShellNavDestination(
                        tab = CustomerTab.EXPLORE,
                        label = stringResource(CustomerTab.EXPLORE.labelRes),
                        selectedIcon = CustomerTab.EXPLORE.selectedIcon,
                        unselectedIcon = CustomerTab.EXPLORE.unselectedIcon,
                        testTag = CustomerTab.EXPLORE.testTag
                    ),
                    ShellNavDestination(
                        tab = CustomerTab.BOOKINGS,
                        label = stringResource(CustomerTab.BOOKINGS.labelRes),
                        selectedIcon = CustomerTab.BOOKINGS.selectedIcon,
                        unselectedIcon = CustomerTab.BOOKINGS.unselectedIcon,
                        testTag = CustomerTab.BOOKINGS.testTag,
                        badgeCount = customerUnifiedBookingsState.needsActionCount
                    ),
                    ShellNavDestination(
                        tab = CustomerTab.PROFILE,
                        label = stringResource(CustomerTab.PROFILE.labelRes),
                        selectedIcon = CustomerTab.PROFILE.selectedIcon,
                        unselectedIcon = CustomerTab.PROFILE.unselectedIcon,
                        testTag = CustomerTab.PROFILE.testTag
                    ),
                    ShellNavDestination(
                        tab = CustomerTab.SETTINGS,
                        label = stringResource(CustomerTab.SETTINGS.labelRes),
                        selectedIcon = CustomerTab.SETTINGS.selectedIcon,
                        unselectedIcon = CustomerTab.SETTINGS.unselectedIcon,
                        testTag = CustomerTab.SETTINGS.testTag
                    )
                )

                VenueTabbedShell(
                    isOwnerMode = false,
                    selectedTab = activeCustomerTab,
                    destinations = customerDestinations,
                    onSelectTab = { activeCustomerTab = it },
                    onSwitchMode = {
                        if (activeOwnerTab == OwnerTab.BOOKINGS) {
                            unifiedBookingsViewModel.refreshLifecycleTimers()
                        }
                        currentScreen = VenueScreen.OwnerShell
                    },
                    snackbarHost = { SnackbarHost(hostState = customerShellSnackbarHostState) }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (activeCustomerTab) {
                            CustomerTab.EXPLORE -> {
                                CustomerMarketplaceScreen(
                                    viewModel = customerBiddingViewModel,
                                    onSwitchToOwnerMode = {
                                        activeOwnerTab = OwnerTab.PROFILE
                                        currentScreen = VenueScreen.OwnerShell
                                    },
                                    onSelectSpace = { space ->
                                        customerBiddingViewModel.selectSpaceForDetail(space.id)
                                        currentScreen = VenueScreen.CustomerSpaceDetail(space.id)
                                    },
                                    onOpenFilters = {
                                        currentScreen = VenueScreen.CustomerMarketplaceFilter
                                    },
                                    embeddedInShell = true
                                )
                            }
                            CustomerTab.BOOKINGS -> {
                                UnifiedBookingsScreen(
                                    viewModel = unifiedBookingsViewModel,
                                    isOwnerView = false,
                                    onOpenProposal = { proposalId ->
                                        negotiationViewModel.openProposal(proposalId, isOwnerView = false)
                                        currentScreen = VenueScreen.ProposalReview(
                                            proposalId = proposalId,
                                            isOwnerView = false,
                                            returnRoute = VenueScreen.CustomerShell
                                        )
                                    },
                                    onOpenBooking = { bookingId ->
                                        bookingViewModel.openBooking(bookingId, isOwnerView = false)
                                        currentScreen = VenueScreen.BookingSnapshot(
                                            bookingId = bookingId,
                                            isOwnerView = false,
                                            returnRoute = VenueScreen.CustomerShell
                                        )
                                    }
                                )
                            }
                            CustomerTab.PROFILE -> {
                                ProfileTabScreen(
                                    viewModel = profileViewModel,
                                    isOwnerMode = false,
                                    onEditProfile = {
                                        profileViewModel.startEditProfile(isOwnerProfile = false)
                                        currentScreen = VenueScreen.ProfileEdit(
                                            isOwnerProfile = false,
                                            returnRoute = VenueScreen.CustomerShell
                                        )
                                    },
                                    onToggleVenueManagement = { enabled ->
                                        profileViewModel.setVenueManagementEnabled(enabled)
                                        navScope.launch {
                                            customerShellSnackbarHostState.showSnackbar(
                                                if (enabled) "Venue Management enabled." else "Venue Management disabled."
                                            )
                                        }
                                    },
                                    onSwitchToVenueManagement = {
                                        activeOwnerTab = OwnerTab.PROFILE
                                        currentScreen = VenueScreen.OwnerShell
                                    },
                                    onSignOut = {
                                        authViewModel.signOut {
                                            currentScreen = VenueScreen.AuthLogin
                                        }
                                    }
                                )
                            }
                            CustomerTab.SETTINGS -> {
                                SettingsScreen(
                                    viewModel = settingsViewModel,
                                    isOwnerMode = false,
                                    onShowMessage = { msg ->
                                        navScope.launch {
                                            customerShellSnackbarHostState.showSnackbar(msg)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            is VenueScreen.CreateEditSpace -> {
                val isDraftSpace = !eventSpaceFormState.isEditMode || eventSpaceFormState.id == 0L
                val draftSpaceName = eventSpaceFormState.name.trim().ifBlank { "New Event Space" }
                val canManageQuestions = authSessionState.hasPermission(RolePermissionEngine.ES_MANAGE_QUESTIONS)
                val canManageAdditionalSpaces = authSessionState.hasPermission(RolePermissionEngine.ES_MANAGE_ADD_SPACES)
                val canManageFacilities = authSessionState.hasPermission(RolePermissionEngine.ES_MANAGE_FACILITIES)
                val canManageServices = authSessionState.hasPermission(RolePermissionEngine.ES_MANAGE_SERVICES)
                EventSpaceCreateEditScreen(
                    viewModel = viewModel,
                    onNavigateBack = {
                        currentScreen = if (returnToDetailOnCancel && selectedSpace != null) {
                            VenueScreen.SpaceDetail(selectedSpace!!.id)
                        } else {
                            viewModel.selectSpace(null)
                            activeOwnerTab = OwnerTab.VENUES
                            VenueScreen.OwnerShell
                        }
                    },
                    onSaveSuccess = { savedEntity ->
                        val actor = authSessionState.actorContext
                        val wasEdit = eventSpaceFormState.isEditMode
                        roleManagementViewModel.recordOperationalActivity(
                            actorMemberId = actor.actorMemberId,
                            actorName = actor.actorName,
                            roleId = actor.roleId,
                            roleNameSnapshot = actor.roleNameSnapshot,
                            category = TeamActivityCategory.EVENT_SPACES,
                            permissionKey = if (wasEdit) RolePermissionEngine.ES_EDIT else RolePermissionEngine.ES_CREATE,
                            actionTitle = if (wasEdit) "Edited Event Space" else "Created Event Space",
                            actionDetails = if (wasEdit) {
                                "Updated listing configuration for \"${savedEntity.name}\"."
                            } else {
                                "Created new event space listing \"${savedEntity.name}\"."
                            },
                            targetName = savedEntity.name
                        )
                        viewModel.selectSpace(savedEntity)
                        currentScreen = VenueScreen.SpaceDetail(savedEntity.id)
                    },
                    onAddFacility = {
                        catalogueViewModel.initFormForCreate(
                            spaceId = if (isDraftSpace) 0L else eventSpaceFormState.id,
                            spaceName = draftSpaceName,
                            defaultCategory = if (canManageFacilities) {
                                com.example.data.model.CatalogueCategory.FACILITY
                            } else {
                                com.example.data.model.CatalogueCategory.SERVICE
                            },
                            defaultCurrency = eventSpaceFormState.currency,
                            onDraftSave = if (isDraftSpace) { entity ->
                                viewModel.upsertDraftFacility(entity)
                            } else null
                        )
                        currentScreen = VenueScreen.FacilityServiceEditor(
                            returnRoute = VenueScreen.CreateEditSpace
                        )
                    },
                    onViewFacility = { item ->
                        currentScreen = VenueScreen.FacilityServiceDetail(
                            itemId = item.id,
                            isDraftSpace = isDraftSpace,
                            spaceName = draftSpaceName,
                            returnRoute = VenueScreen.CreateEditSpace
                        )
                    },
                    onAlterFacility = { item ->
                        catalogueViewModel.initFormForEdit(
                            item = item,
                            spaceName = draftSpaceName,
                            onDraftSave = if (isDraftSpace) { entity ->
                                viewModel.upsertDraftFacility(entity)
                            } else null
                        )
                        currentScreen = VenueScreen.FacilityServiceEditor(
                            returnRoute = VenueScreen.CreateEditSpace
                        )
                    },
                    onToggleFacilityDisabled = { item, disabled ->
                        if (isDraftSpace) {
                            viewModel.setDraftFacilityDisabled(item.id, disabled)
                        } else {
                            catalogueViewModel.setItemDisabled(item.id, disabled)
                        }
                    },
                    onDeleteFacility = { item ->
                        if (isDraftSpace) {
                            viewModel.deleteDraftFacility(item.id)
                        } else {
                            catalogueViewModel.deleteItem(item)
                        }
                    },
                    canManageQuestions = canManageQuestions,
                    canManageAdditionalSpaces = canManageAdditionalSpaces,
                    canManageFacilities = canManageFacilities,
                    canManageServices = canManageServices
                )
            }

            is VenueScreen.FacilityServiceEditor -> {
                CatalogueCreateEditScreen(
                    viewModel = catalogueViewModel,
                    onNavigateBack = {
                        currentScreen = screen.returnRoute
                    },
                    onSaveSuccess = {
                        currentScreen = screen.returnRoute
                    },
                    canManageFacilities = authSessionState.hasPermission(RolePermissionEngine.ES_MANAGE_FACILITIES),
                    canManageServices = authSessionState.hasPermission(RolePermissionEngine.ES_MANAGE_SERVICES)
                )
            }

            is VenueScreen.FacilityServiceDetail -> {
                val resolvedItem = if (screen.isDraftSpace) {
                    eventSpaceFormState.draftFacilities.firstOrNull { it.id == screen.itemId }
                } else {
                    eventSpaceListState.catalogueItems.firstOrNull { it.id == screen.itemId }
                }
                if (resolvedItem != null) {
                    FacilityServiceDetailScreen(
                        item = resolvedItem,
                        spaceName = screen.spaceName,
                        onNavigateBack = {
                            currentScreen = screen.returnRoute
                        },
                        onAlterItem = {
                            catalogueViewModel.initFormForEdit(
                                item = resolvedItem,
                                spaceName = screen.spaceName,
                                onDraftSave = if (screen.isDraftSpace) { entity ->
                                    viewModel.upsertDraftFacility(entity)
                                } else null
                            )
                            currentScreen = VenueScreen.FacilityServiceEditor(
                                returnRoute = screen
                            )
                        },
                        onToggleDisabled = { disabled ->
                            if (screen.isDraftSpace) {
                                viewModel.setDraftFacilityDisabled(resolvedItem.id, disabled)
                            } else {
                                catalogueViewModel.setItemDisabled(resolvedItem.id, disabled)
                            }
                        },
                        canManage = if (resolvedItem.category == com.example.data.model.CatalogueCategory.FACILITY) {
                            authSessionState.hasPermission(RolePermissionEngine.ES_MANAGE_FACILITIES)
                        } else {
                            authSessionState.hasPermission(RolePermissionEngine.ES_MANAGE_SERVICES)
                        }
                    )
                } else {
                    LaunchedEffect(Unit) {
                        currentScreen = screen.returnRoute
                    }
                }
            }

            is VenueScreen.SpaceDetail -> {
                val space = selectedSpace
                if (space != null) {
                    val linkedSpaceIds = AddOnJsonCodec.parseLongList(space.linkedAdditionalSpaceIdsJson)
                    val linkedSpaces = if (space.additionalSpacesEnabled) {
                        eventSpaceListState.spaces.filter {
                            it.id in linkedSpaceIds && it.id != space.id
                        }
                    } else {
                        emptyList()
                    }
                    val spaceFacilities = eventSpaceListState.catalogueItems.filter {
                        it.spaceId == space.id
                    }
                    EventSpaceDetailScreen(
                        space = space,
                        linkedSpaces = linkedSpaces,
                        spaceFacilities = spaceFacilities,
                        onNavigateBack = {
                            viewModel.selectSpace(null)
                            activeOwnerTab = OwnerTab.VENUES
                            currentScreen = VenueScreen.OwnerShell
                        },
                        onEditSpace = {
                            viewModel.initFormForEdit(space)
                            returnToDetailOnCancel = true
                            currentScreen = VenueScreen.CreateEditSpace
                        },
                        onSetDisabled = { isDisabled ->
                            viewModel.setSpaceDisabled(space.id, isDisabled)
                            val actor = authSessionState.actorContext
                            roleManagementViewModel.recordOperationalActivity(
                                actorMemberId = actor.actorMemberId,
                                actorName = actor.actorName,
                                roleId = actor.roleId,
                                roleNameSnapshot = actor.roleNameSnapshot,
                                category = TeamActivityCategory.EVENT_SPACES,
                                permissionKey = RolePermissionEngine.ES_DISABLE,
                                actionTitle = if (isDisabled) "Disabled Event Space" else "Activated Event Space",
                                actionDetails = "${if (isDisabled) "Disabled" else "Activated"} \"${space.name}\" in marketplace.",
                                targetName = space.name
                            )
                        },
                        onToggleFacilitiesEnabled = { enabled ->
                            viewModel.setSpaceFacilitiesEnabled(space, enabled)
                        },
                        onToggleFacilityDisabled = { item, disabled ->
                            catalogueViewModel.setItemDisabled(item.id, disabled)
                        },
                        onViewFacility = { item ->
                            currentScreen = VenueScreen.FacilityServiceDetail(
                                itemId = item.id,
                                isDraftSpace = false,
                                spaceName = space.name,
                                returnRoute = screen
                            )
                        },
                        onAlterFacility = { item ->
                            catalogueViewModel.initFormForEdit(
                                item = item,
                                spaceName = space.name
                            )
                            currentScreen = VenueScreen.FacilityServiceEditor(
                                returnRoute = screen
                            )
                        },
                        onDeleteFacility = { item ->
                            catalogueViewModel.deleteItem(item)
                        },
                        onAddFacility = {
                            val canManageFac = authSessionState.hasPermission(RolePermissionEngine.ES_MANAGE_FACILITIES)
                            catalogueViewModel.initFormForCreate(
                                spaceId = space.id,
                                spaceName = space.name,
                                defaultCategory = if (canManageFac) {
                                    com.example.data.model.CatalogueCategory.FACILITY
                                } else {
                                    com.example.data.model.CatalogueCategory.SERVICE
                                },
                                defaultCurrency = space.currency
                            )
                            currentScreen = VenueScreen.FacilityServiceEditor(
                                returnRoute = screen
                            )
                        },
                        canEditSpace = authSessionState.hasPermission(RolePermissionEngine.ES_EDIT),
                        canDisableSpace = authSessionState.hasPermission(RolePermissionEngine.ES_DISABLE),
                        canManageFacilities = authSessionState.hasPermission(RolePermissionEngine.ES_MANAGE_FACILITIES),
                        canManageServices = authSessionState.hasPermission(RolePermissionEngine.ES_MANAGE_SERVICES)
                    )
                } else {
                    LaunchedEffect(Unit) {
                        activeOwnerTab = OwnerTab.VENUES
                        currentScreen = VenueScreen.OwnerShell
                    }
                }
            }

            is VenueScreen.ScheduleOverview -> {
                DateManagementOverviewScreen(
                    viewModel = scheduleViewModel,
                    onNavigateBack = {
                        activeOwnerTab = OwnerTab.VENUES
                        currentScreen = VenueScreen.OwnerShell
                    },
                    onOpenDate = { dateIso ->
                        scheduleViewModel.openDate(dateIso, initialTab = 0)
                        currentScreen = VenueScreen.DateManagement(screen.spaceId, dateIso)
                    }
                )
            }

            is VenueScreen.DateManagement -> {
                DateManagementScreen(
                    viewModel = scheduleViewModel,
                    onNavigateBack = {
                        currentScreen = VenueScreen.ScheduleOverview(screen.spaceId)
                    },
                    onOpenSlotDetails = { startTime ->
                        scheduleViewModel.selectSlot(startTime)
                        currentScreen = VenueScreen.SlotProposals(screen.spaceId, screen.dateIso, startTime)
                    },
                    canManageDayActive = authSessionState.hasPermission(RolePermissionEngine.DM_DAY_ACTIVE),
                    canManageDayWindows = authSessionState.hasPermission(RolePermissionEngine.DM_DAY_WINDOWS),
                    canManageDaySlotsConfig = authSessionState.hasPermission(RolePermissionEngine.DM_DAY_SLOTS_CONFIG),
                    canManageDayPricing = authSessionState.hasPermission(RolePermissionEngine.DM_DAY_PRICING),
                    canResetDay = authSessionState.hasPermission(RolePermissionEngine.DM_DAY_RESET),
                    canManageSlots = authSessionState.hasPermission(RolePermissionEngine.DM_MANAGE_SLOTS)
                )
            }

            is VenueScreen.SlotProposals -> {
                SlotProposalsScreen(
                    viewModel = scheduleViewModel,
                    onNavigateBack = {
                        scheduleViewModel.selectTab(1)
                        currentScreen = VenueScreen.DateManagement(screen.spaceId, screen.dateIso)
                    },
                    onOpenProposal = { proposalId ->
                        if (authSessionState.hasPermission(RolePermissionEngine.BM_VIEW)) {
                            negotiationViewModel.openProposal(proposalId, isOwnerView = true)
                            currentScreen = VenueScreen.ProposalReview(
                                proposalId = proposalId,
                                isOwnerView = true,
                                returnRoute = screen
                            )
                        }
                    }
                )
            }

            is VenueScreen.CustomerMarketplaceFilter -> {
                CustomerMarketplaceFilterScreen(
                    viewModel = customerBiddingViewModel,
                    onNavigateBack = {
                        activeCustomerTab = CustomerTab.EXPLORE
                        currentScreen = VenueScreen.CustomerShell
                    }
                )
            }

            is VenueScreen.CustomerSpaceDetail -> {
                val space = customerSelectedSpace
                if (space != null) {
                    val linkedSpaceIds = AddOnJsonCodec.parseLongList(space.linkedAdditionalSpaceIdsJson)
                    val activeLinkedSpaces = if (space.additionalSpacesEnabled) {
                        eventSpaceListState.spaces.filter {
                            !it.isDisabled && it.id in linkedSpaceIds && it.id != space.id
                        }
                    } else {
                        emptyList()
                    }
                    // Strict Isolation: ONLY Facilities & Services owned by this primary space
                    val activeSpaceFacilities = if (space.facilitiesEnabled) {
                        customerCatalogueItems.filter {
                            !it.isDisabled && it.spaceId == space.id
                        }
                    } else {
                        emptyList()
                    }
                    val isOwnListing = com.example.data.auth.AuthEngine.isSelfOwnedListing(
                        isSignedIn = authSessionState.isSignedIn,
                        accountType = authSessionState.accountType,
                        sessionEmail = authSessionState.session?.email.orEmpty(),
                        ownerEmail = profileOverviewState.ownerProfile.privateEmail
                    )
                    CustomerSpaceDetailScreen(
                        space = space,
                        ownerProfile = profileOverviewState.ownerProfile,
                        ownerActiveSpacesCount = profileOverviewState.ownerActiveSpaces.size,
                        linkedSpaces = activeLinkedSpaces,
                        linkedCatalogueItems = activeSpaceFacilities,
                        isOwnListing = isOwnListing,
                        onViewOwnerProfile = {
                            currentScreen = VenueScreen.OwnerPublicProfile(
                                isOwnerPreview = false,
                                returnRoute = screen
                            )
                        },
                        onNavigateBack = {
                            customerBiddingViewModel.selectSpaceForDetail(null)
                            activeCustomerTab = CustomerTab.EXPLORE
                            currentScreen = VenueScreen.CustomerShell
                        },
                        onPlaceBid = {
                            if (!isOwnListing) {
                                customerBiddingViewModel.startNewBidForSpace(space.id)
                                currentScreen = VenueScreen.BidSubmission(space.id)
                            }
                        }
                    )
                } else {
                    LaunchedEffect(Unit) {
                        activeCustomerTab = CustomerTab.EXPLORE
                        currentScreen = VenueScreen.CustomerShell
                    }
                }
            }

            is VenueScreen.BidSubmission -> {
                val isOwnListing = com.example.data.auth.AuthEngine.isSelfOwnedListing(
                    isSignedIn = authSessionState.isSignedIn,
                    accountType = authSessionState.accountType,
                    sessionEmail = authSessionState.session?.email.orEmpty(),
                    ownerEmail = profileOverviewState.ownerProfile.privateEmail
                )
                if (isOwnListing) {
                    LaunchedEffect(Unit) {
                        currentScreen = VenueScreen.CustomerSpaceDetail(screen.spaceId)
                    }
                } else {
                    BidSubmissionScreen(
                        viewModel = customerBiddingViewModel,
                        onNavigateBack = {
                            currentScreen = VenueScreen.CustomerSpaceDetail(screen.spaceId)
                        },
                        onBidSubmitted = {
                            unifiedBookingsViewModel.refreshLifecycleTimers()
                            activeCustomerTab = CustomerTab.BOOKINGS
                            currentScreen = VenueScreen.CustomerShell
                        },
                        onOpenAddOnSelection = { mode, initialKey, initialTab ->
                            currentScreen = VenueScreen.BidAddOnSelection(
                                spaceId = screen.spaceId,
                                mode = mode,
                                initialSelectedItemKey = initialKey,
                                initialTabIndex = initialTab
                            )
                        }
                    )
                }
            }

            is VenueScreen.BidAddOnSelection -> {
                BidAddOnSelectionScreen(
                    viewModel = customerBiddingViewModel,
                    mode = screen.mode,
                    initialSelectedItemKey = screen.initialSelectedItemKey,
                    initialTabIndex = screen.initialTabIndex,
                    onNavigateBack = {
                        currentScreen = VenueScreen.BidSubmission(screen.spaceId)
                    }
                )
            }

            is VenueScreen.ProposalReview -> {
                ProposalReviewScreen(
                    viewModel = negotiationViewModel,
                    onNavigateBack = {
                        currentScreen = screen.returnRoute
                    },
                    onOpenBlockHistory = { blockKey, title ->
                        negotiationViewModel.openBlockHistory(blockKey, title)
                        currentScreen = VenueScreen.BlockHistory(
                            proposalId = screen.proposalId,
                            isOwnerView = screen.isOwnerView,
                            returnRoute = screen
                        )
                    },
                    onOpenAlterPeriod = {
                        currentScreen = VenueScreen.AlterProposalPeriod(
                            proposalId = screen.proposalId,
                            isOwnerView = screen.isOwnerView,
                            returnRoute = screen
                        )
                    },
                    onOpenFinalReview = {
                        currentScreen = VenueScreen.FinalReview(
                            proposalId = screen.proposalId,
                            isOwnerView = screen.isOwnerView,
                            returnRoute = screen.returnRoute
                        )
                    },
                    onOpenConfirmedBooking = { proposalId ->
                        bookingViewModel.openBookingByProposalId(
                            proposalId = proposalId,
                            isOwnerView = screen.isOwnerView,
                            onFound = { bookingId ->
                                currentScreen = VenueScreen.BookingSnapshot(
                                    bookingId = bookingId,
                                    isOwnerView = screen.isOwnerView,
                                    returnRoute = screen
                                )
                            }
                        )
                    },
                    canManageBids = if (screen.isOwnerView) {
                        authSessionState.hasPermission(RolePermissionEngine.BM_MANAGE)
                    } else {
                        true
                    }
                )
            }

            is VenueScreen.AlterProposalPeriod -> {
                AlterPeriodScreen(
                    viewModel = negotiationViewModel,
                    onNavigateBack = {
                        currentScreen = screen.returnRoute
                    }
                )
            }

            is VenueScreen.BlockHistory -> {
                BlockHistoryScreen(
                    viewModel = negotiationViewModel,
                    onNavigateBack = {
                        currentScreen = screen.returnRoute
                    }
                )
            }

            is VenueScreen.FinalReview -> {
                FinalReviewScreen(
                    viewModel = negotiationViewModel,
                    onNavigateBack = {
                        currentScreen = VenueScreen.ProposalReview(
                            proposalId = screen.proposalId,
                            isOwnerView = screen.isOwnerView,
                            returnRoute = screen.returnRoute
                        )
                    },
                    onGateActionCompleted = {
                        unifiedBookingsViewModel.refreshLifecycleTimers()
                        if (!screen.isOwnerView) {
                            activeCustomerTab = CustomerTab.BOOKINGS
                            currentScreen = VenueScreen.CustomerShell
                        } else {
                            activeOwnerTab = OwnerTab.BOOKINGS
                            currentScreen = screen.returnRoute
                        }
                    }
                )
            }

            is VenueScreen.BookingSnapshot -> {
                BookingSnapshotScreen(
                    viewModel = bookingViewModel,
                    onNavigateBack = {
                        currentScreen = screen.returnRoute
                    },
                    onOpenNegotiationHistory = { proposalId, title ->
                        negotiationViewModel.openProposal(proposalId, isOwnerView = screen.isOwnerView)
                        negotiationViewModel.openBlockHistory(null, title)
                        currentScreen = VenueScreen.BlockHistory(
                            proposalId = proposalId,
                            isOwnerView = screen.isOwnerView,
                            returnRoute = screen
                        )
                    },
                    canManageBookings = if (screen.isOwnerView) {
                        authSessionState.hasPermission(RolePermissionEngine.CB_MANAGE)
                    } else {
                        true
                    }
                )
            }

            is VenueScreen.RoleDetail -> {
                val roleItem = roleManagementState.roles.firstOrNull { it.role.id == screen.roleId }
                if (roleItem != null) {
                    val assignedMembers = roleManagementState.members.filter {
                        roleItem.role.id in RolePermissionEngine.memberAssignedRoleIds(it)
                    }
                    val activeTab = roleDetailTabByRoleId[roleItem.role.id] ?: 0
                    val roleFilter = roleHistoryFilters[roleItem.role.id] ?: TeamActivityFilterState()
                    RoleDetailScreen(
                        role = roleItem.role,
                        assignedMembers = assignedMembers,
                        spaces = roleManagementState.spaces,
                        activityLogs = roleManagementState.activityLogs,
                        selectedTab = activeTab,
                        onSelectTab = { nextTab ->
                            roleDetailTabByRoleId = roleDetailTabByRoleId + (roleItem.role.id to nextTab)
                        },
                        historyFilterState = roleFilter,
                        onUpdateHistoryFilter = { updatedFilter ->
                            roleManagementViewModel.updateRoleHistoryFilter(roleItem.role.id, updatedFilter)
                        },
                        onOpenFilterHistory = {
                            currentScreen = VenueScreen.ActivityHistoryFilter(
                                isRoleHistory = true,
                                roleId = roleItem.role.id,
                                returnRoute = screen
                            )
                        },
                        onOpenAssignPeople = {
                            currentScreen = VenueScreen.AssignPeopleToRole(
                                roleId = roleItem.role.id,
                                returnRoute = screen
                            )
                        },
                        onSetMemberRoleEnabled = { member, enabledNow ->
                            roleManagementViewModel.setMemberRoleEnabled(member, roleItem.role, enabledNow)
                        },
                        onRemoveMemberFromRole = { member, onDone ->
                            roleManagementViewModel.removeMemberFromRole(member, roleItem.role, onDone)
                        },
                        onNavigateBack = {
                            if (screen.returnRoute is VenueScreen.OwnerShell) {
                                activeOwnerTab = OwnerTab.ROLES
                            }
                            currentScreen = screen.returnRoute
                        },
                        onEditRole = {
                            roleManagementViewModel.startEditRole(roleItem.role)
                            currentScreen = VenueScreen.RoleEditor(returnRoute = screen)
                        },
                        onSetRoleActive = { activeNow ->
                            roleManagementViewModel.setRoleActive(roleItem.role, activeNow)
                        },
                        onViewMember = { member ->
                            currentScreen = VenueScreen.PersonDetail(
                                memberId = member.id,
                                returnRoute = screen
                            )
                        },
                        canEditRole = authSessionState.hasPermission(RolePermissionEngine.RM_ROLES_EDIT),
                        canManagePeopleAccess = authSessionState.hasPermission(RolePermissionEngine.RM_PEOPLE_CHANGE)
                    )
                } else {
                    LaunchedEffect(Unit) {
                        activeOwnerTab = OwnerTab.ROLES
                        currentScreen = VenueScreen.OwnerShell
                    }
                }
            }

            is VenueScreen.AssignPeopleToRole -> {
                val roleItem = roleManagementState.roles.firstOrNull { it.role.id == screen.roleId }
                if (roleItem != null) {
                    AssignPeopleToRoleScreen(
                        role = roleItem.role,
                        allMembers = roleManagementState.members,
                        onNavigateBack = {
                            currentScreen = screen.returnRoute
                        },
                        onConfirmAssign = { selectedIds ->
                            roleManagementViewModel.assignMembersToRole(roleItem.role, selectedIds) { msg ->
                                roleDetailTabByRoleId = roleDetailTabByRoleId + (roleItem.role.id to 1)
                                currentScreen = screen.returnRoute
                                navScope.launch {
                                    ownerShellSnackbarHostState.showSnackbar(msg)
                                }
                            }
                        }
                    )
                } else {
                    LaunchedEffect(Unit) {
                        currentScreen = screen.returnRoute
                    }
                }
            }

            is VenueScreen.ActivityHistoryFilter -> {
                if (screen.isRoleHistory && screen.roleId != null) {
                    val roleItem = roleManagementState.roles.firstOrNull { it.role.id == screen.roleId }
                    if (roleItem != null) {
                        val assignedMemberIds = roleManagementState.members
                            .filter { roleItem.role.id in RolePermissionEngine.memberAssignedRoleIds(it) }
                            .map { it.id }
                            .toSet()
                        val roleLogs = RoleActivityFilterEngine.logsForRole(
                            allLogs = roleManagementState.activityLogs,
                            roleId = roleItem.role.id,
                            assignedMemberIds = assignedMemberIds
                        )
                        val initialFilter = roleHistoryFilters[roleItem.role.id] ?: TeamActivityFilterState()
                        val roleEnabledPermissions = RolePermissionEngine.parsePermissions(roleItem.role.permissionsJson)
                        FilterHistoryScreen(
                            subtitle = "OWNER / SELLER MODE • ${roleItem.role.name} History",
                            logs = roleLogs,
                            enabledPermissionKeys = roleEnabledPermissions,
                            initialFilter = initialFilter,
                            onNavigateBack = {
                                currentScreen = screen.returnRoute
                            },
                            onApplyFilter = { applied ->
                                roleManagementViewModel.updateRoleHistoryFilter(roleItem.role.id, applied)
                                roleDetailTabByRoleId = roleDetailTabByRoleId + (roleItem.role.id to 2)
                                currentScreen = screen.returnRoute
                            }
                        )
                    } else {
                        LaunchedEffect(Unit) { currentScreen = screen.returnRoute }
                    }
                } else if (!screen.isRoleHistory && screen.memberId != null) {
                    val member = roleManagementState.members.firstOrNull { it.id == screen.memberId }
                    if (member != null) {
                        val memberLogs = RoleActivityFilterEngine.logsForMember(
                            allLogs = roleManagementState.activityLogs,
                            memberId = member.id
                        )
                        val rolesById = roleManagementState.roles.associate { it.role.id to it.role }
                        val personEnabledPermissions = RolePermissionEngine.memberAssignedRoleIds(member)
                            .flatMap { assignedRoleId ->
                                rolesById[assignedRoleId]?.let {
                                    RolePermissionEngine.parsePermissions(it.permissionsJson)
                                }.orEmpty()
                            }
                            .toSet()
                        val initialFilter = personHistoryFilters[member.id] ?: TeamActivityFilterState()
                        FilterHistoryScreen(
                            subtitle = "OWNER / SELLER MODE • ${member.fullName} History",
                            logs = memberLogs,
                            enabledPermissionKeys = personEnabledPermissions,
                            initialFilter = initialFilter,
                            onNavigateBack = {
                                currentScreen = screen.returnRoute
                            },
                            onApplyFilter = { applied ->
                                roleManagementViewModel.updatePersonHistoryFilter(member.id, applied)
                                personDetailTabByMemberId = personDetailTabByMemberId + (member.id to 1)
                                currentScreen = screen.returnRoute
                            }
                        )
                    } else {
                        LaunchedEffect(Unit) { currentScreen = screen.returnRoute }
                    }
                } else {
                    LaunchedEffect(Unit) { currentScreen = screen.returnRoute }
                }
            }

            is VenueScreen.PersonDetail -> {
                val member = roleManagementState.members.firstOrNull { it.id == screen.memberId }
                if (member != null) {
                    val roleIds = RolePermissionEngine.memberAssignedRoleIds(member)
                    val assignedRoles = roleManagementState.roles
                        .map { it.role }
                        .filter { it.id in roleIds }
                    val activeTab = personDetailTabByMemberId[member.id] ?: 0
                    val personFilter = personHistoryFilters[member.id] ?: TeamActivityFilterState()
                    PersonDetailScreen(
                        member = member,
                        assignedRoles = assignedRoles,
                        spaces = roleManagementState.spaces,
                        activityLogs = roleManagementState.activityLogs,
                        selectedTab = activeTab,
                        onSelectTab = { nextTab ->
                            personDetailTabByMemberId = personDetailTabByMemberId + (member.id to nextTab)
                        },
                        historyFilterState = personFilter,
                        onUpdateHistoryFilter = { updatedFilter ->
                            roleManagementViewModel.updatePersonHistoryFilter(member.id, updatedFilter)
                        },
                        onOpenFilterHistory = {
                            currentScreen = VenueScreen.ActivityHistoryFilter(
                                isRoleHistory = false,
                                memberId = member.id,
                                returnRoute = screen
                            )
                        },
                        onNavigateBack = {
                            if (screen.returnRoute is VenueScreen.OwnerShell) {
                                activeOwnerTab = OwnerTab.ROLES
                            }
                            currentScreen = screen.returnRoute
                        },
                        onEditPerson = {
                            roleManagementViewModel.startEditPerson(member)
                            currentScreen = VenueScreen.PersonEditor(returnRoute = screen)
                        },
                        onSetMemberActive = { activeNow ->
                            roleManagementViewModel.setMemberActive(member, activeNow)
                        },
                        onViewRole = { role ->
                            currentScreen = VenueScreen.RoleDetail(
                                roleId = role.id,
                                returnRoute = screen
                            )
                        },
                        canEditPerson = authSessionState.hasPermission(RolePermissionEngine.RM_PEOPLE_CHANGE),
                        canViewRole = authSessionState.hasPermission(RolePermissionEngine.RM_ROLES_VIEW)
                    )
                } else {
                    LaunchedEffect(Unit) {
                        activeOwnerTab = OwnerTab.ROLES
                        currentScreen = VenueScreen.OwnerShell
                    }
                }
            }

            is VenueScreen.RoleEditor -> {
                RoleCreateEditScreen(
                    viewModel = roleManagementViewModel,
                    onNavigateBack = {
                        if (roleEditorState.isInlineFromPersonFlow) {
                            currentScreen = VenueScreen.PersonEditor(returnRoute = VenueScreen.OwnerShell)
                        } else {
                            if (screen.returnRoute is VenueScreen.OwnerShell) {
                                activeOwnerTab = OwnerTab.ROLES
                            }
                            currentScreen = screen.returnRoute
                        }
                    },
                    onRoleSaved = {
                        if (roleEditorState.isInlineFromPersonFlow) {
                            currentScreen = VenueScreen.PersonEditor(returnRoute = VenueScreen.OwnerShell)
                        } else {
                            if (screen.returnRoute is VenueScreen.OwnerShell) {
                                activeOwnerTab = OwnerTab.ROLES
                            }
                            currentScreen = screen.returnRoute
                        }
                    }
                )
            }

            is VenueScreen.PersonEditor -> {
                PersonCreateEditScreen(
                    viewModel = roleManagementViewModel,
                    onNavigateBack = {
                        if (screen.returnRoute is VenueScreen.OwnerShell) {
                            activeOwnerTab = OwnerTab.ROLES
                        }
                        currentScreen = screen.returnRoute
                    },
                    onPersonSaved = { message ->
                        if (screen.returnRoute is VenueScreen.OwnerShell) {
                            activeOwnerTab = OwnerTab.ROLES
                        }
                        currentScreen = screen.returnRoute
                        navScope.launch {
                            ownerShellSnackbarHostState.showSnackbar(message)
                        }
                    }
                )
            }

            is VenueScreen.ProfileEdit -> {
                ProfileEditScreen(
                    viewModel = profileViewModel,
                    onNavigateBack = {
                        if (screen.returnRoute is VenueScreen.OwnerShell) {
                            activeOwnerTab = OwnerTab.PROFILE
                        } else if (screen.returnRoute is VenueScreen.CustomerShell) {
                            activeCustomerTab = CustomerTab.PROFILE
                        }
                        currentScreen = screen.returnRoute
                    },
                    onProfileSaved = { message ->
                        if (screen.returnRoute is VenueScreen.OwnerShell) {
                            activeOwnerTab = OwnerTab.PROFILE
                            navScope.launch {
                                ownerShellSnackbarHostState.showSnackbar(message)
                            }
                        } else if (screen.returnRoute is VenueScreen.CustomerShell) {
                            activeCustomerTab = CustomerTab.PROFILE
                            navScope.launch {
                                customerShellSnackbarHostState.showSnackbar(message)
                            }
                        }
                        currentScreen = screen.returnRoute
                    }
                )
            }

            is VenueScreen.OwnerPublicProfile -> {
                OwnerPublicProfileScreen(
                    ownerProfile = profileOverviewState.ownerProfile,
                    activeSpaces = profileOverviewState.ownerActiveSpaces,
                    completedBookingsCount = profileOverviewState.ownerCompletedBookingsCount,
                    isOwnerPreview = screen.isOwnerPreview,
                    onNavigateBack = {
                        if (screen.returnRoute is VenueScreen.OwnerShell) {
                            activeOwnerTab = OwnerTab.PROFILE
                        }
                        currentScreen = screen.returnRoute
                    },
                    onSelectSpace = { space ->
                        customerBiddingViewModel.selectSpaceForDetail(space.id)
                        currentScreen = VenueScreen.CustomerSpaceDetail(space.id)
                    }
                )
            }
        }
    }
}
