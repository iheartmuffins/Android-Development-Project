# VenueBay — Android & Jetpack Compose Learning Syllabus

A structured, ground-up study guide for understanding, explaining, and presenting the **VenueBay** Android application.

---

## Part 1: Foundations — Where Everything Starts

### Module 1: App Boot & Project Anatomy (Where It All Begins)
- **1.1 Project Structure & Gradle Configuration** (`settings.gradle.kts`, root `build.gradle.kts`, `gradle/libs.versions.toml`, `app/build.gradle.kts`)
- **1.2 `AndroidManifest.xml` & App Resources** (`AndroidManifest.xml`, `res/values/strings.xml`, icons, permissions, `<queries>`)
- **1.3 `MainActivity.kt` Startup Lifecycle & Dependency Wiring** (`ComponentActivity`, `onCreate()`, `enableEdgeToEdge()`, `by lazy`, `by viewModels`, `ViewModelProvider.Factory`, `PrototypeSampleDataSeeder`, `setContent`)

### Module 2: Jetpack Compose Essentials (Beginner Crash Course via Your Code)
- **2.1 Declarative UI, `@Composable`, and Core Layout Blocks** (`Column`, `Row`, `Box`, `Spacer`, `LazyColumn`, `HorizontalPager`, `Scaffold`, `Surface`, `Card`, `Modifier`)
- **2.2 State, Recomposition & State Hoisting** (`remember`, `mutableStateOf`, `by`, `derivedStateOf`, `collectAsStateWithLifecycle()`, passing state down & events up)
- **2.3 Side Effects & Android System Hooks** (`LaunchedEffect`, `rememberCoroutineScope`, `BackHandler`, `rememberLauncherForActivityResult`)
- **2.4 Material 3 Components & Theming** (`ui/theme/Color.kt`, `Type.kt`, `Theme.kt`, `VenueOpsTheme`, `SnackbarHost`, `DatePickerDialog`, `TimePicker`, `FilterChip`, `AnimatedVisibility`, `Crossfade`)

---

## Part 2: Architecture — How Data & Navigation Work

### Module 3: MVVM & Unidirectional Data Flow
- **3.1 Data Models & Room Database** (`data/model/*`, `AppDatabase.kt`, `@Entity`, `@Dao`, `@TypeConverters`, `Converters.kt`, `AddOnJsonCodec`, `AppSettings.kt`)
- **3.2 Repositories & Reactive Streams** (`data/repository/*`, `Flow<T>`, `suspend` functions, why Repositories wrap DAOs)
- **3.3 Pure Kotlin Domain Engines** (`data/auth/`, `bidding/`, `booking/`, `roles/`, `schedule/` — separating business logic from UI)
- **3.4 ViewModels & State Management** (`ui/*/*ViewModel.kt`, `MutableStateFlow`, `StateFlow`, `viewModelScope.launch`, `combine`, `stateIn`)

### Module 4: Navigation, Adaptive Shell & Role Perspectives
- **4.1 State-Driven Navigation in `MainActivity.kt`** (`sealed class VenueScreen`, `currentScreen`, `Crossfade`, `when (screen)`, `BackHandler`, cross-ViewModel `LaunchedEffect` wiring)
- **4.2 Two-Sided Adaptive Shell & Reusable Chrome** (`VenueShellNavigation.kt`, Customer 4-tab vs. Owner 5-tab vs. Team Member view, Bottom Bar vs. Navigation Rail, badges, `CompositeAddFab`)

---

## Part 3: Feature-by-Feature Code Walkthrough

### Module 5: Authentication, Profiles & Settings
- **5.1 Authentication & Session Lifecycle** (`AuthEngine`, `AuthViewModel`, `AuthLoginScreen`, `AuthSignUpScreen`, SHA-256 hashing, session persistence, forced Team Member revocation)
- **5.2 Profiles & Role-Scoped Settings** (`ProfileViewModel`, `SettingsViewModel`, `ProfileTabScreen`, `ProfileEditScreen`, `OwnerPublicProfileScreen`, `SettingsScreen`)

### Module 6: Owner Event Spaces & Facilities/Services Catalogue
- **6.1 Space Listing, Detail & 3-Step Create/Edit Wizard** (`EventSpaceViewModel`, `ProviderSpacesScreen`, `EventSpaceDetailScreen`, `EventSpaceCreateEditScreen`, `EventSpaceStepComponents`)
- **6.2 Space-Owned Facilities/Services, Photo Picker & GPS/Maps** (`CatalogueViewModel`, `EventSpaceAddOnsComponents`, `CatalogueCreateEditScreen`, `FacilityServiceDetailScreen`, `VenueCoverImage`, `VenueLocationHelper`)

### Module 7: Owner Date & Schedule Management
- **7.1 Slot Calculation Engine** (`ScheduleSlotCalculator` — merging operating windows, day/slot overrides, generating bookable slots)
- **7.2 Schedule Screens & Inventory Controls** (`ScheduleViewModel`, `DateManagementOverviewScreen`, `DateManagementScreen`, `SlotProposalsScreen`)

### Module 8: Customer Marketplace & Bid Submission
- **8.1 Smart Search, Filtering & Live Availability** (`CustomerBiddingViewModel`, `CustomerMarketplaceScreen`, `CustomerMarketplaceFilterScreen`, `CustomerSpaceDetailScreen`)
- **8.2 Multi-Period Bid Composition & Add-On Picker** (`BidValidationEngine`, `AddOnAvailabilityEngine`, `BidSubmissionScreen`, `BidAddOnComponents`, `BidAddOnSelectionScreen`, private minimum auto-rejection)

### Module 9: Turn-Based Negotiation, Final Review & Confirmed Bookings
- **9.1 Negotiation Engine & Atomic Change Cards** (`NegotiationEngine`, `NegotiationChangeModels`, `NegotiationViewModel`, `ProposalReviewScreen`, `NegotiationPeriodComponents`, `AlterPeriodScreen`)
- **9.2 Immutable History, Final Review & Agreement Gate** (`BlockHistoryScreen`, `FinalReviewScreen`, 24h Two-Way Mutual Agreement gate, slot exclusivity)
- **9.3 Unified Bookings Feed & Confirmed Reservation Lifecycle** (`UnifiedBookingsViewModel`, `UnifiedBookingsScreen`, `BookingPolicyEngine`, `BookingViewModel`, `BookingSnapshotScreen`)

### Module 10: Role-Based Access Control (RBAC) & Audit Trail
- **10.1 Permission & Activity Filter Engines** (`RolePermissionEngine`, `RoleActivityFilterEngine`, Basic vs. Advanced permissions, View-dependency rules)
- **10.2 Roles, People & Live Operational Audit Logging** (`RoleManagementViewModel`, `RoleManagementScreen`, `RoleCreateEditScreen`, `RoleDetailScreen`, `PersonCreateEditScreen`, `PersonDetailScreen`, `FilterHistoryScreen`, `operationalAuditLogger`)

---

## Part 4: Testing & Presentation Prep

### Module 11: Unit Testing & Defending Your Project
- **11.1 Reading Your Test Suite** (`app/src/test/java/com/example/*` — JUnit engine tests & Robolectric UI/integration tests)
- **11.2 Presentation & Q&A Cheat Sheet** (Explaining architecture, Compose reactivity, Room, RBAC, and key engineering trade-offs)
