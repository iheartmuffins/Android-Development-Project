# Confirmed Features and Flows

This document records the features and flows that have been reviewed, verified, and officially confirmed in code.

---

## Confirmed Features & Flows

### Feature 1: Event Spaces Management (Owner / Seller)
*Status: Round 1 Owner-side alterations & Round 2 Design Playbook polish **IMPLEMENTED & VERIFIED**.*
- **Flow 1.1: Browse Owner Event Spaces (`ProviderSpacesScreen`)** — **IMPLEMENTED & VERIFIED**
  - Clean single list inside Owner `Venues` tab (separate `Catalogue` sub-tab removed) with contextual **`+` + Venue** FAB, bordered venue cards with Active/Disabled `Switch` toggle (Undo `Snackbar`), 1 cover picture, semantic badge row (`Active`/`Disabled`, `Bidding Open`/`Fixed Rate`), and 1/3-width text-only `View` | `Schedule` | `Edit` buttons.
- **Flow 1.2: Standard Event Space Creation (`EventSpaceCreateEditScreen` + `EventSpaceStepComponents` + `EventSpaceAddOnsComponents` + `CatalogueCreateEditScreen` + `FacilityServiceDetailScreen`)** — **IMPLEMENTED & VERIFIED**
  - Top 3-step navigation bar (`1. Details` | `2. Schedule` | `3. Bidding`) displayed for both Create and Edit, with inline Previous/Next navigation and automatic jump to the first step containing a validation error.
  - **Step 1**: Standalone `EVENT SPACE DETAILS` (Name + multi-photo `VenuePhotoCarousel` via zero-permission `PickMultipleVisualMedia` + Description), standalone `EVENT TAGS`, standalone `SPECIFICATIONS` (inline drafting box + single-pair editable `HorizontalPager` carousel), standalone **`CREATE ADDITIONAL QUESTION`** (`Open`: Short/Long/Number; `Fixed`: Single/Multi-select with compact **`+`** button and single-column stacked radio/checkbox option rows; Required/Optional), and standalone read-only **`ADDED QUESTIONS CAROUSEL`** (`HorizontalPager` showing 1 question at a time with arrows, dots, and remove `X`).
  - **Step 2**: `LOCATION`, `OPERATING AVAILABILITY & TIME-SLOT SIZING` (native Material 3 `TimePicker` modals), and `UNAVAILABLE DATES` (native Material 3 `DatePickerDialog`).
  - **Step 3**: `BIDDING & RESERVATIONS` (Reservations-Only v1 — Bidding toggle + private minimum + Two-Way Mutual Agreement notice; Direct Payments removed), `ADDITIONAL INFORMATION`, **`ADDITIONAL EVENT SPACES`** (master enable toggle + `ExposedDropdownMenuBox` dropdown & selected cards showing **photo thumbnail + event space name**), and **`FACILITIES & SERVICES` (Space-Owned — Strict Isolation)** (master enable toggle + per-item cards with photo, name, `Facility`/`Service` badge, Active/Disabled toggle, `View` / `Alter` / `Delete`, plus bottom **`Add Facility / Service`** button opening dedicated `CatalogueCreateEditScreen`).
  - TopAppBar `Check` and bottom `Create Event Space` / `Save Changes` buttons activate **only when something has changed** (`hasUnsavedChanges`), obeying the 3-tier button labelling rule.
- **Flow 1.3: View Event Space Details & Manage Space-Owned Facilities / Services (`EventSpaceDetailScreen` + `FacilityServiceDetailScreen`)** — **IMPLEMENTED & VERIFIED**
  - Displays all venue sections with multi-photo `VenuePhotoCarousel` (dimmed when Disabled), semantic status/mode badge strip, TopAppBar `?` Help tooltip, header Active/Disabled `Switch` toggle, Additional Event Spaces photo+name summary cards, and interactive **`FACILITIES & SERVICES`** management (enable toggle, item toggle, `View` ➔ read-only `FacilityServiceDetailScreen`, `Alter` ➔ `CatalogueCreateEditScreen`, `Delete`, and bottom **`Add Facility / Service`** button).
- **Flow 1.4: Edit Event Space Configuration (`EventSpaceCreateEditScreen`)** — **IMPLEMENTED & VERIFIED**
  - Zero-blank-slate pre-hydration using the identical 3-step top navigation bar, accessible directly via `Edit` on any venue card or from `EventSpaceDetailScreen`, with `Save Changes` enabled only once a field is modified.
- **Flow 1.5: Disable / Re-enable Event Space (`ProviderSpacesScreen` & `EventSpaceDetailScreen`)** — **IMPLEMENTED & VERIFIED**
  - Instant `Switch` toggle persisted to Room DB with an Undo `Snackbar` noting marketplace visibility change while confirmed bookings remain intact.

---

### Feature 2: Date & Schedule Management (Owner / Seller)
*Status: Steps 1–5 **IMPLEMENTED & VERIFIED**.*
- **Flow 2.1: 7-Day Overview & Date Search Navigation (`DateManagementOverviewScreen`)** — **IMPLEMENTED & VERIFIED**
  - Accessible via `Schedule` on any space card in `ProviderSpacesScreen`.
  - Shows horizontally scrollable Next 7 Calendar Days cards (status, compact hours, total/available/reserved/held counts, pending bid count), From/To native `DatePickerDialog` search with quick presets (`Next 7 days`, `This month`, `Next month`, `Full year`, `Custom`), direct open when `From == To`, and month-grouped results.
- **Flow 2.2: Day Configuration Override (`DateManagementScreen`, Tab 1)** — **IMPLEMENTED & VERIFIED**
  - Open/Closed date toggle (can override closed weekdays or unavailable dates for that single day), Pattern 2+8 Two-Column Operating Window builder with native `TimePicker`s, date-level overrides for slot duration, starting price, and private min bid, `Inherited`/`Custom Override` indicators, and confirmation-gated Reset Defaults.
- **Flow 2.3: Time Slots Inventory & On/Off Toggle (`DateManagementScreen`, Tab 2)** — **IMPLEMENTED & VERIFIED**
  - Single top summary banner for effective slot duration & price, chronological complete-slot cards with status pills (`No bids`, `Off`, etc.), `View details` action, and per-slot ON/OFF `Switch` requiring typing `CONFIRM` to turn a slot OFF.
- **Flow 2.4: View Slot Proposals List (`SlotProposalsScreen`)** — **IMPLEMENTED & VERIFIED**
  - Displays slot inventory header, ON/OFF guard, and slot-scoped proposals state (empty state ready for Feature 3/4 bids).

---

### Feature 3: Customer Space Discovery & Bid Submission (Customer + Owner Slot Sync)
*Status: Steps 1–5 **IMPLEMENTED & VERIFIED**.*
- **Flow 3.1: Marketplace Listing Discovery, Homepage Multi-Select Filter Tags & Live Date-Range Availability Filtering (`CustomerMarketplaceScreen` & `CustomerMarketplaceFilterScreen`)** — **IMPLEMENTED & VERIFIED**
  - Default launch view (`CustomerShell` ➔ `Explore`) with minimal `VenueOps` TopAppBar.
  - Tokenized search bar matching Venue Name, Address (streets, districts, cities), Event Tags, Space Type, Description, and Custom Specifications (keys & values), followed directly by horizontally scrollable **highlight-only multi-select filter tags** (no checkbox box icons — tags light up when selected) for **Event Tags** + **Space Attributes & Specifications** + `Clear` chip that filter the feed immediately.
  - Right-end icon-only Filter button (deep filter count badge) opens `CustomerMarketplaceFilterScreen` with side-by-side **`From Date` | `To Date` (`DatePickerDialog`) & `From`–`To` Time Slots (`TimePicker`) live availability filtering**, dedicated numeric rows for **Guest Capacity (`Min Guests` | `Max Guests`)** and **Price per Slot (`Min Price` | `Max Price`)**, synced Space Attributes, Space Type, Sort By, and live match count on `Apply (N)` (redundant Address & Location and Direct Payments sections removed).
  - Horizontally scrollable removable active deep filter chips strip on `Explore` (`Dates: From – To`, `Time`, `Space Type`, `Guests`, `Price`, `Sort`) plus active-only venue cards showing cover picture, address, mode badge (`Bidding Open`/`Fixed Rate`), capacity/rate, suitable-use tags, and custom specification attributes summary.
- **Flow 3.2: View Space Details & Rules (`CustomerSpaceDetailScreen`)** — **IMPLEMENTED & VERIFIED**
  - Customer-facing read-only detail view with multi-photo `VenuePhotoCarousel`, tappable **`HOSTED BY` Owner Card** opening `OwnerPublicProfileScreen`, read-only **`OPTIONAL ADD-ON SPACES, FACILITIES & SERVICES`** swipeable **`1/X` carousel (`HorizontalPager`)** positioned directly **below `LOCATION`** combining enabled Additional Event Spaces and this Main Space's own enabled Facilities & Services (strict isolation — omitting private minimums and owner controls), Reservations-Only Two-Way Mutual Agreement notice, and full-width icon+words `Place a Bid` / `Request Booking` CTA.
- **Flow 3.3: Compose & Submit Multi-Period Bid Proposal & Dedicated Add-On Selection (`BidSubmissionScreen` + `BidAddOnComponents` + `BidAddOnSelectionScreen`)** — **IMPLEMENTED & VERIFIED**
  - Repeatable booking-period builder (native `DatePickerDialog`, **independent ON/OFF highlight-only time slot tabs with no checkmark icon** supporting disconnected slots and auto-grouping adjacent runs), plus two dedicated add-on cards (**`Additional Event Spaces`** and **`Additional Facilities & Services`**, strictly isolated to Main Event Space A) displaying empty state or tappable saved summary cards (**photo thumbnail, name, chosen subset times, total amount, quick remove `X`**) and bottom **`Add Additional Event Space`** / **`Add Facility / Service`** buttons opening the dedicated **2-tab (`Details` | `Pricing & Bids`) 2-column selection page (`BidAddOnSelectionScreen`)** where customers select only available subset times linked from the main space's selected times, enter a **Total Amount**, and tap **Save** to return directly to `Place a Bid`, standalone **`2. ADDED BOOKING PERIODS`** read-only swipeable **carousel** (`HorizontalPager` displaying attached add-ons with subset times & combined totals), Standard Intended Use fields, **Provider-Defined Additional Questions** answered once and locked after submission, **Contact Information section & toggle**, live slot + add-on subset-time + minimum revalidation on submit, and immediate surfacing in Owner View schedule and unified `Bookings` tab.
- **Flow 3.4: View Unified Bookings Feed (`UnifiedBookingsScreen`)** — **IMPLEMENTED & VERIFIED**
  - Fuses active/closed Bids and Confirmed Reservations into a single deduplicated feed on the `Bookings` tab for both Owner and Customer views, featuring **5 highlight-only multi-select filter tags** (no checkbox box icons; `Needs Action`, `Negotiating`, `Reserved`, `Completed`, `Closed`) + quick `Clear`, uniform `BidSummaryCard` cards, and smart tap routing (`ProposalReviewScreen` vs. `BookingSnapshotScreen`).

---

## Feature 4: Bid Management & Negotiation (Owner / Seller & Customer — Reservations-Only v1)
*Status: Flows 4.1–4.5 **IMPLEMENTED & VERIFIED**.*
- **Flow 4.1: Proposal Review Entry (`UnifiedBookingsScreen`, `SlotProposalsScreen`)** — **IMPLEMENTED & VERIFIED**
  - Owner Shell `Bookings` tab, `SlotProposalsScreen`, and Customer Shell `Bookings` tab all render the uniform Venue Bid Summary Card (**venue main/first picture**, **venue name**, **bidder**, status pill, **date & total hours**, **total price**) opening `ProposalReviewScreen` in the appropriate role context.
- **Flow 4.2: Staged Negotiation, Alterations & Contact Information Sharing (`ProposalReviewScreen`)** — **IMPLEMENTED & VERIFIED**
  - Pattern 9 `StateMorphingProposalHeader` with live version, status pill, turn indicator, and gate countdown.
  - Non-destructive per-block staging (`Accept`/`Reject` incoming changes, `AlterPeriodBottomSheet` with native `DatePickerDialog` + **independent ON/OFF highlight-only time slot tabs without checkmark icons** + offer, and `Remove` with minimum-1-period guard), committing immutable versions (`v+1`) and transitioning to `TERMS_AGREED` once all terms match. Any attached Additional Spaces / Facilities / Services and Additional Question answers are strictly **read-only**, while `NegotiationEngine` automatically re-checks live availability of attached add-ons whenever a period's date/time is altered.
  - **`CONTACT INFORMATION` Section (`ContactInformationSharingCard`)** for both Owner and Customer with `Enable Contact Information` toggle, mutual status pill, editable personal contact details, and direct `Call` | `Message` | `Email` actions when both parties enable sharing.
- **Flow 4.3: Per-Block & Proposal-Level Negotiation History (`BlockHistoryScreen`)** — **IMPLEMENTED & VERIFIED**
  - Chronological immutable version audit trail (`v1`, `v2`, ...) filtered per block (including removed blocks) or across the full proposal with actor, timestamp, old value, proposed value, and outcome badges.
- **Flow 4.4: Final Review Accuracy Check (`FinalReviewScreen`)** — **IMPLEMENTED & VERIFIED**
  - Strictly read-only summary of `Version #N`, intended use, read-only additional question answers, agreed booking periods (with read-only attached add-ons), total agreed rate, Two-Way Mutual Agreement confirmation notice, and read-only Contact Information sharing status before gate execution.
- **Flow 4.5: Two-Way Mutual Agreement Gate (`FinalReviewScreen`)** — **IMPLEMENTED & VERIFIED**
  - Enforces overlapping-slot exclusivity before opening the gate. Owner taps `Send Agreement Invitation` (24h invitation window, `ACCEPTED_AWAITING_AGREEMENT`) ➔ Customer reviews & taps `Agree & Confirm Reservation` ➔ `RESERVED`, with live countdown timer and automatic expiry release back to `TERMS_AGREED`.

---

### Feature 5: Confirmed Booking Management (Owner / Seller & Customer — Reservations-Only v1)
*Status: Flows 5.1–5.3 **IMPLEMENTED & VERIFIED** (Flow 5.4 Direct Payments / Unusability Refund Claims deferred).*
- **Flow 5.1: View Confirmed Reservations (`UnifiedBookingsScreen`)** — **IMPLEMENTED & VERIFIED**
  - Accessible via the unified `Bookings` bottom tab on Owner and Customer Shells with highlight-only multi-select filter tags (`Reserved`, `Completed`, `Closed`, etc.), rendering the uniform `BidSummaryCard` without duplicating confirmed bids, and automatically taking over after Feature 4 Two-Way Mutual Agreement confirmation.
- **Flow 5.2: View Read-Only Agreement Snapshot, Contact Sharing & Completion (`BookingSnapshotScreen`)** — **IMPLEMENTED & VERIFIED**
  - Displays locked `Version #N` agreement snapshot (including immutable read-only attached add-ons per period and read-only additional question answers), synchronized `Enable Contact Information` section/toggle for both Owner and Customer (`Call` | `Message` | `Email` when mutually enabled), Owner `Mark Reservation Completed` CTA, read-only `View Immutable Negotiation History` link into `BlockHistoryScreen`, and a separate Post-Confirmation Activity Log.
- **Flow 5.3: Simple Reservation Cancellation (`BookingSnapshotScreen`)** — **IMPLEMENTED & VERIFIED**
  - Allows Customer or Owner to cancel an active reservation with an optional reason note, records a separate lifecycle audit event, and immediately frees underlying schedule slots without altering negotiation history.

---

### Feature 6: Role Management & Team Access (Owner / Seller)
*Status: Flows 6.1–6.2 **IMPLEMENTED & VERIFIED**.*
- **Flow 6.1: Roles Definition Management (`RoleManagementScreen` Tab 1, `RoleDetailScreen` & `RoleCreateEditScreen`)** — **IMPLEMENTED & VERIFIED**
  - Accessible via the `Roles` bottom tab (`Roles` sub-tab) with a scoped search bar matching **role name** and the **`+` + Role** FAB (`CompositeAddFab`).
  - Role cards are tappable and feature an immediate Active/Inactive `Switch` toggle (dimmed card when inactive + Undo `Snackbar`), strictly **3 tags** (`Basic`/`Advanced`, `X assigned`, `Y permissions`), and 1/3-width text-only `View` | `Edit` | `Delete` buttons.
  - **`RoleDetailScreen`** displays a complete read-only view of Role Overview (with Active/Inactive toggle), full grouped Permissions Breakdown across all 5 operational domains, Assigned Team Accounts (tappable to view account info), and a full-width `Edit Role` CTA.
  - Supports creating, editing (with impacted-people preview banner and member snapshot sync across single- and multi-role assignments), and deleting (blocked while any team member remains assigned) reusable named roles using Basic or Advanced permission modes that preserve selections across mode switches and enforce complete-operation view dependencies (no Delete permission on Event Spaces). `Create Role` / `Save Role` activates only once a change has been made.
- **Flow 6.2: Manual Team Accounts & Access Assignment (`RoleManagementScreen` Tab 2, `PersonDetailScreen` & `PersonCreateEditScreen`)** — **IMPLEMENTED & VERIFIED**
  - Accessible via the `Roles` bottom tab (`People` sub-tab) with a scoped search bar matching **person name**, **role name**, or **email**, protected non-removable `Account Owner (You)` card, and **`+` + Person** FAB opening the dedicated full-page `PersonCreateEditScreen` (also opened from `Edit`), with `Add Member` / `Save Changes` activated only once a change has been made.
  - Accounts are manually provisioned directly as `Active` (no access requests or invitations). Each team member card is tappable and features an immediate Active/Disabled `Switch` toggle (dimmed card when disabled + Undo `Snackbar`) and 1/3-width text-only `View` | `Edit` | `Delete` buttons (permanent deletion with confirmation dialog).
  - **`PersonDetailScreen`** (propagated read-only info pattern) displays Account Information (with Active/Disabled toggle), Assigned Roles (tappable to view role info) + Effective Permissions Breakdown, Event Spaces Access (`+X` space list), and a full-width `Edit Team Member` CTA.
  - Collects Full Name, Email Address, Contact Number, and Password (with visibility toggle, stored as a SHA-256 hash; optional when editing).
  - Provides **`Predefined` / `Custom`** role tabs (`Predefined` checkbox list with `Inactive` badge on deactivated roles; collapsible `Custom` inline role builder with `Enable Advanced` toggle) and an **Event Spaces Access Dropdown** displaying a compact **`+X`** chosen-space count badge, propagated uniformly to team member cards.
  - Prototype launches with realistic pre-seeded Venues, Owner & Customer Profiles, Bids, Confirmed Orders, Reusable Roles, and Active/Disabled Team Accounts when tables are empty. The protected Account Owner card on `People` stays synced to the Owner Profile.

---

### Feature 7: Owner & Customer Profiles (Owner / Seller & Customer)
*Status: Flows 7.1–7.3 **IMPLEMENTED & VERIFIED**.*
- **Flow 7.1: Profile, Venue Management Switch & Settings Tab (`ProfileTabScreen`)** — **IMPLEMENTED & VERIFIED**
  - Accessible via the `Profile` bottom tab in both Customer and Owner Shells. Displays Avatar/initials, Display/Business Name, Host Type badge (Owner), City, Member/Hosting Since, Bio, auto-computed Owner trust stats (`Active Venues`, `Completed Bookings`), **`VENUE MANAGEMENT`** section (persisted `Enable Venue Management` toggle revealing `Switch to Venue Management` in Customer View; active toggle + `Switch to Customer View` in Owner View), `PRIVATE CONTACT INFORMATION` card with privacy lock note, and reserved unpopulated `SETTINGS` section below.
- **Flow 7.2: Full-Page Profile Editor (`ProfileEditScreen`)** — **IMPLEMENTED & VERIFIED**
  - Accessible via `Edit Profile` on both Owner and Customer `Profile` tabs. Features zero-permission Android Photo Picker (`PickVisualMedia`), public identity fields (plus Owner Host Type selector), private email/phone fields, and dirty-only `Save Changes` activation.
- **Flow 7.3: Read-Only Owner Public Profile (`OwnerPublicProfileScreen`)** — **IMPLEMENTED & VERIFIED**
  - Accessible by Customers from the tappable **`HOSTED BY`** card on `CustomerSpaceDetailScreen` and by Owners via `Public Preview` on `ProfileTabScreen`. Displays public host overview, auto-computed trust stats, and tappable active venues while strictly hiding private email and phone numbers.

---

## Cross-App Top-Level Navigation Shell (Customer-First & Venue Management)
- **Customer Shell (`CustomerShell` — Default Launch — `VenueTabbedShell`)** — **IMPLEMENTED & VERIFIED**
  - Minimal TopAppBar displaying strictly `VenueOps` (mode switching lives in the `Profile` tab).
  - Persistent adaptive Bottom Navigation Bar (3 tabs; `NavigationRail` on wide screens): `Explore` (`CustomerMarketplaceScreen` ➔ `CustomerMarketplaceFilterScreen`), `Bookings` (`UnifiedBookingsScreen` with `Needs Action` badge), and `Profile` (`ProfileTabScreen` with `Enable Venue Management` toggle/switch & reserved `Settings` section).
- **Owner / Seller (Venue Management) Shell (`OwnerShell` — `VenueTabbedShell`)** — **IMPLEMENTED & VERIFIED**
  - Minimal TopAppBar displaying `VenueOps` + subtle non-interactive `"Venue Management"` badge.
  - Persistent adaptive Bottom Navigation Bar (4 tabs; `NavigationRail` on wide screens): `Venues` (`ProviderSpacesScreen`), `Bookings` (`UnifiedBookingsScreen` with `Needs Action` badge), `Roles` (`RoleManagementScreen`), and `Profile` (`ProfileTabScreen` with `Switch to Customer View`, disable Venue Management toggle, & reserved `Settings` section).
  - Uniform contextual **`+` + Entity Icon** Floating Action Button (`CompositeAddFab`): **`+` + Venue** on `Venues`, **`+` + Role** on `Roles` ➔ `Roles`, and **`+` + Person** on `Roles` ➔ `People`.

## Prototype Completion Status
- **All 7 core VenueOps features (Features 1–7, including Step 1 Additional Questions Carousel, Additional Event Spaces Dropdown, Space-Owned Facilities & Services with Strict Isolation, and Reservations-Only v1) and the Customer-first shell with optional Venue Management and multi-criteria Explore filtering are implemented, compiled, and verified.**
