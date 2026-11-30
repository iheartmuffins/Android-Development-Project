# VenueBay — Fatal Flaws & Local Gaps Tracker

This document tracks verified fatal flaws, permission leaks, and structural gaps identified during the pre-backend audit of **VenueBay**, to be resolved once remaining non-backend features are completed.

---

## Priority 1 — Fatal UX & Architecture Flaws

### 1. ~~User-Picked Photos Break After App Restart (Temporary `content://` URIs)~~ — **RESOLVED**
- **Affected Views**:
  - **Owner / Seller View ➔ Create / Edit Event Space** (`EventSpaceCreateEditScreen`)
  - **Owner / Seller View ➔ Create / Edit Facility / Service** (`CatalogueCreateEditScreen`)
  - **Customer View & Owner / Seller View ➔ Edit Profile** (`ProfileEditScreen`)
- **Resolution**: Verified all three active photo-picking screens already copy picked photos into app-private storage (`filesDir/venue_covers/`) via `copyPickedImageToInternalStorage(...)`. Tightened error handling so a failed copy deletes any empty temp file and returns `null` (with Snackbar feedback) instead of ever falling back to a temporary `content://` URI.

### 2. ~~Optional Event Space Permissions Leak Inside `Create / Edit Event Space`~~ — **RESOLVED**
- **Affected Views**: **Owner / Seller View ➔ Create / Edit Event Space** (`EventSpaceCreateEditScreen`, `EventSpaceStepComponents`) & **Create / Edit Facility / Service** (`CatalogueCreateEditScreen`)
- **Resolution**: Wired `ES_MANAGE_QUESTIONS`, `ES_MANAGE_ADD_SPACES`, `ES_MANAGE_FACILITIES`, and `ES_MANAGE_SERVICES` into `EventSpaceCreateEditScreen` and `CatalogueCreateEditScreen`:
  - Step 1 (`Additional Questions`) is hidden completely when lacking `ES_MANAGE_QUESTIONS`.
  - Step 3 (`Additional Event Spaces`) is hidden completely when lacking `ES_MANAGE_ADD_SPACES`.
  - Step 3 (`Facilities & Services`) is hidden completely when lacking both `ES_MANAGE_FACILITIES` and `ES_MANAGE_SERVICES`.
  - When a Team Member has only one of Facilities or Services, per-item management controls, the Add button label (`Add Facility` / `Add Service`), default category initialization, and the Category selector in `Create / Edit Facility / Service` lock strictly to the permitted category (graying out the unpermitted option).

### 3. Single-Tenant Local Profile Overwrite on Sign Up — **DEFERRED TO BACKEND**
- **Affected Views**: **Sign Up** (`AuthSignUpScreen`), `AuthViewModel`, and Room schema (`UserProfileEntity`, `EventSpaceEntity`, `BidProposalEntity`, `ConfirmedBookingEntity`, `TeamRoleEntity`, `TeamMemberEntity`)
- **Problem**: Currently only one local Owner profile row (`OWNER_PROFILE_ID`) and one Customer profile row (`CUSTOMER_PROFILE_ID`) exist, and entities lack `ownerId` / `customerId` foreign keys. Signing up a new account overwrites the previous local profile and inherits its venues/bookings/roles.
- **Status**: Deferred to Backend integration (`docs/backend_roadmap.md`, Section 1: Multi-Tenant Data Model & Cloud Database) per user confirmation.

---

## Priority 2 — Behavioral & Security Hygiene Gaps

### 4. ~~Active Team Member Session Not Force-Signed-Out When Disabled or Deleted~~ — **RESOLVED**
- **Affected Views**: **Owner / Seller View (Team Member Session)** (`MainActivity`, `AuthViewModel`, `AuthEngine`) & **`Login`** (`AuthLoginScreen`)
- **Resolution**: Added `AuthEngine.evaluateTeamMemberSessionRevocation(...)` and wired `AuthSessionUiState.teamMemberRevocationReason` into a continuous top-level observer in `MainActivity`. Whenever a signed-in Team Member account becomes `DISABLED` or is permanently deleted, `AuthViewModel.forceSignOutWithNotice(...)` immediately clears the session, routes back to **`Login`**, and displays a dismissible notice banner explaining why their session ended.

### 5. ~~No Self-Bidding Guard (Owner Bidding on Own Event Space)~~ — **RESOLVED**
- **Affected View**: **Customer View ➔ Event Space Details ➔ Place a Bid** (`CustomerSpaceDetailScreen`, `MainActivity`, `AuthEngine`)
- **Resolution**: Added `AuthEngine.isSelfOwnedListing(...)` checking Owner/Team Member sessions and matching Owner email. On **Customer View ➔ `Event Space Details`**, the **`Place a Bid` / `Request Booking`** button is replaced by a clear `"This is your own listing. Owners cannot place bids on their own event spaces."` notice banner, and `MainActivity` also blocks opening `BidSubmission` directly on own listings. (Customers signed in on the Customer account can still bid freely; multi-tenant `ownerId` comparison remains tracked in `docs/backend_roadmap.md`.)

### 6. Destructive Local Room Migrations (`fallbackToDestructiveMigration()`) — **DEFERRED TO BACKEND / PRODUCTION RELEASE**
- **Affected File**: `AppDatabase.kt`
- **Problem**: Schema version upgrades wipe local database tables instead of migrating user data safely.
- **Status**: Deferred to Backend / Production Release (`docs/backend_roadmap.md`, Section 6) once the cloud-synced production schema is locked.

---

## Priority 3 — Dead Code & Release Cleanup

### 7. ~~Four Unused Legacy Screens Remaining in Codebase~~ — **RESOLVED**
- **Resolution**: Extracted the 3 active shared status-style/countdown helper functions (`proposalStatusStyle`, `formatRemainingGateCountdown`, `confirmedBookingStatusStyle`) into a lean `BookingStatusStyles.kt` file and deleted all 4 unused legacy screens:
  - `EvidenceSubmissionScreen.kt` (removed)
  - `OwnerBidsListScreen.kt` (removed)
  - `CustomerBidsScreen.kt` (removed)
  - `BookingsListScreen.kt` (removed)

### 8. Client-Side-Only Lifecycle Timers & Slot Exclusivity Locks — **DEFERRED TO BACKEND**
- **Affected Flows**: 2-minute private-minimum silent auto-reject & 24-hour Two-Way Mutual Agreement gate expiry (`UnifiedBookingsViewModel` / `NegotiationViewModel` / `BidRepository`)
- **Problem**: Timers only evaluate when a user opens the screen, and double-booking protection is local-only.
- **Status**: Tracked for server-side scheduled jobs and atomic transactions in `docs/backend_roadmap.md` (Section 4).
