# Master Features and Flows Catalog

This document defines all features and their independent end-to-end flows for the Venue Management & Booking Platform.

- **Feature**: A broad category of functionality.
- **Flow**: An independent process representing the pathway of pages and interactions required to complete a specific task.
- **Perspective**: Explicitly tagged as **Seller / Provider (Owner)** or **Customer**.
- **UI Button Labelling Uniformity Rule (App-Wide)**:
  1. **Small / Compact Buttons** (e.g., TopAppBar actions, search-row filter icon): **Icon only**.
  2. **1/3 or 1/2 Width Row Buttons** (e.g., `View` | `Edit`, `Cancel` | `Save`): **Text words only** (no icons).
  3. **Full-Width Row Buttons** (e.g., full-width primary action): **Icon + descriptive words**.
- **Top-Level Navigation & Header Uniformity Rule (Customer-First & Venue Management Views)**:
  1. **Default App Launch**: Launches directly into **Customer View ➔ `Explore`** (`CustomerShell`).
  2. **Top App Bar**: Displays strictly the application name (`VenueOps`) on the left, plus a subtle non-interactive `"Venue Management"` badge when inside Owner / Venue Management mode (no top-bar mode switcher pill, no account icon, no count pill, no `?` help icon, and no feature-jump icons crowding the header). Switching between Customer View and Venue Management lives exclusively inside the **`Profile`** tab.
  3. **Bottom Navigation Bar** (adaptive `NavigationRail` on screens `>= 600dp`): Fuses Bids and Confirmed Orders into a single `Bookings` tab (with live `Needs Action` badge) and combines `Profile`, `Venue Management` toggle/switcher, and reserved `Settings` into the `Profile` tab:
     - **Customer View (3 tabs — Default)**: `Explore`, `Bookings`, `Profile`.
     - **Owner / Seller (Venue Management) View (4 tabs)**: `Venues`, `Bookings`, `Roles`, `Profile`.
  4. **Sub-Screens**: Detail, filter, form, negotiation, snapshot, public profile, and editor screens hide the bottom bar and return cleanly to the originating tab on Back navigation.
- **Composite Creation FAB Pattern (Owner / Seller List Views)**:
  - Primary creation actions on Owner list tabs use a uniform floating action button displaying **`+` alongside the entity icon**:
    - `Venues` tab (`ProviderSpacesScreen`): **`+` + Venue icon** (`Domain`) ➔ creates a new Event Space.
    - `Roles` tab ➔ `Roles` sub-tab (`RoleManagementScreen`): **`+` + Role icon** (`AdminPanelSettings`) ➔ creates a new Reusable Role.
    - `Roles` tab ➔ `People` sub-tab (`RoleManagementScreen`): **`+` + Person icon** (`Person`) ➔ invites/adds a new Team Member.

---

## Feature 1: Event Spaces Management (Owner / Seller)
*Category: Creation, configuration, listing, editing, and visibility control of rentable physical event spaces.*

### Flow 1.1: Browse Owner Event Spaces
- **Perspective**: Owner / Seller
- **Location**: Owner Shell — `Venues` Bottom Tab (`ProviderSpacesScreen`)
- **Pathway**: Customer View (`Profile` tab ➔ Enable Venue Management ➔ `Switch to Venue Management`) ➔ Owner Shell (`Venues` tab)
- **Page Elements & Actions**:
  - Minimal top app bar displaying `VenueOps` with a non-interactive `"Venue Management"` badge; persistent bottom navigation bar (`Venues`, `Bookings`, `Roles`, `Profile`).
  - Clean single list of owner event spaces (account-level `Catalogue` sub-tab removed because Facilities & Services belong directly to each Event Space) with contextual **`+` + Venue** FAB, bordered Venue Cards (dimmed when `Disabled`, Active/Disabled `Switch` toggle + Undo `Snackbar`, 1 cover picture, semantic badge row showing `Active`/`Disabled` & `Bidding Open`/`Fixed Rate`, type/capacity/rate specs, suitable-use tags, and 1/3-width text-only `View`, `Schedule`, `Edit` buttons).

### Flow 1.2: Standard Event Space Creation
- **Perspective**: Owner / Seller
- **Location**: 3-Step Creation/Edit Wizard (`EventSpaceCreateEditScreen` + `EventSpaceStepComponents` + `EventSpaceAddOnsComponents` + `CatalogueCreateEditScreen` + `FacilityServiceDetailScreen`)
- **Pathway**: `ProviderSpacesScreen` ➔ Tap **`+` + Venue** FAB ➔ `EventSpaceCreateEditScreen` (`Step 1: Details` ➔ `Step 2: Schedule` ➔ `Step 3: Bidding`) ➔ Tap `Create Event Space` / `Save Changes` (enabled only once a change has been made) ➔ Validation (auto-jumps to first step with an error if invalid) ➔ Saved to Room DB ➔ Return to `EventSpaceDetailScreen`
- **Page Elements & Steps (Shown for both Create and Edit)**:
  - TopAppBar with icon-only `?` Help tooltip button and icon-only `Check` save button (enabled only when `hasUnsavedChanges`), plus a persistent **3-Step Navigation Bar** (`1. Details` | `2. Schedule` | `3. Bidding`) directly below the TopAppBar with active highlight and error indicators.
  - **Step 1 — Details**:
    1. **Event Space Details** (standalone section): Event Space Name (mandatory), **Multiple Space Pictures** (`VenuePhotoCarousel` with swipe/left-right arrows, `1 / N` badge, per-photo remove `X`, and zero-permission Android Photo Picker `PickMultipleVisualMedia`), and Description.
    2. **Event Tags** (standalone section): Suitable Event Tags (FilterChips + custom tag addition).
    3. **Specifications** (standalone section): Space Type (Indoor/Outdoor/Hybrid), Guest Capacity, and **Custom Specifications** featuring a Two-Column Inline Drafting Box (`Specification Name` + `Details` + circular `+` button) paired with a **single-pair editable carousel** (`HorizontalPager`) showing 1 added specification at a time with Left/Right navigation arrows (`1 / N` counter + dots + remove button) where both `Specification Name` and `Details` are openly editable `OutlinedTextField` boxes in place.
    4. **Create Additional Question** (standalone section): 2-tab `Open` (Short text / Long text / Number) & `Fixed` (`Single-select` / `Multi-select`) builder with `Required` / `Optional` toggle. Fixed-choice option entry uses a compact **`+`** button (not `"Add"`), and drafted options render in their own **single-column stacked rows** with a `RadioButton` preview (Single-select) or `Checkbox` preview (Multi-select) and remove `X`.
    5. **Added Questions Carousel** (standalone read-only section): Displays all added questions **one at a time** in a swipeable `HorizontalPager` carousel with Left/Right arrows, `1 / N` counter, indicator dots, single-column radio/checkbox option previews, and a read-only remove `X` button.
  - **Step 2 — Schedule**:
    6. **Location**: Physical address and optional zone/access notes.
    7. **Operating Availability & Time-Slot Sizing**: Two-Column Inline Builder with read-only native Material 3 **Time Pickers** (`From`/`To`), Mon–Sun day toggles, circular `+` confirm button, confirmed editable window cards, Slot Duration (`Minutes` max 1440, `Hours` max 24), and Starting Price per Slot + currency selector.
    8. **Unavailable Dates**: Read-only clickable trigger launching a native Material 3 **`DatePickerDialog`**, rendering removable blocked date chips below.
  - **Step 3 — Bidding**:
    9. **Bidding & Reservations (Reservations-Only v1)**: Bidding Toggle (`AnimatedVisibility` expands private Minimum Acceptable Bid per slot) plus Reservations-Only Two-Way Mutual Agreement info notice (Direct/Platform Payments removed for v1).
    10. **Additional Information**: Venue rules, instructions, equipment notes.
    11. **Additional Event Spaces**: Master **`Enable Additional Event Spaces`** toggle revealing an `ExposedDropdownMenuBox` dropdown listing already-configured Event Spaces (excluding self), where each dropdown item and each selected card displays the space's **photo thumbnail + event space name** (no inline creation).
    12. **Facilities & Services (Space-Owned — Strict Isolation)**: Master **`Enable Facilities & Services`** toggle revealing facilities/services owned exclusively by **this** Event Space (never inherited or auto-filled from linked Additional Event Spaces). Each card displays **photo thumbnail**, **name**, **`Facility` / `Service` badge**, pricing summary, **Active/Disabled `Switch` toggle**, and 1/3-width text-only **`View`** (opens read-only `FacilityServiceDetailScreen`), **`Alter`** (opens dedicated full-page `CatalogueCreateEditScreen`), and **`Delete`** buttons, followed at the bottom by a full-width icon+words **`Add Facility / Service`** button navigating to the dedicated `CatalogueCreateEditScreen` to configure another space-owned facility or service.
  - **Action Bar**: Inline `Previous Step` / `Next Step` navigation at the bottom of each step plus a sticky bottom bar with 1/2-width text-only `Cancel` and `Create Event Space` / `Save Changes` buttons (**disabled until something has changed** on any step).

### Flow 1.3: View Event Space Details & Manage Space-Owned Facilities / Services
- **Perspective**: Owner / Seller
- **Location**: Detail Screen (`EventSpaceDetailScreen`), Dedicated Facility/Service Detail Screen (`FacilityServiceDetailScreen`), & Facility/Service Editor (`CatalogueCreateEditScreen`)
- **Pathway**: `ProviderSpacesScreen` ➔ Tap `View` on Venue Card ➔ `EventSpaceDetailScreen`
- **Page Elements & Actions**:
  - TopAppBar with single-line truncated title, icon-only `?` Help tooltip button, and icon-only `Edit` action.
  - Displays all venue sections (`EVENT SPACE DETAILS` with multi-photo `VenuePhotoCarousel`, `EVENT TAGS`, `SPECIFICATIONS`, `ADDITIONAL BIDDER QUESTIONS`, `LOCATION`, `OPERATING AVAILABILITY & TIME-SLOT SIZING`, `UNAVAILABLE DATES`, `BIDDING & RESERVATIONS`, `ADDITIONAL INFORMATION`, `ADDITIONAL EVENT SPACES` with photo+name cards, and interactive **`FACILITIES & SERVICES`**), including status/mode badge pills and Active/Disabled `Switch` toggle.
  - **`FACILITIES & SERVICES` Management Section**: Directly manages this space's Facilities & Services with the master `Enable Facilities & Services` toggle, per-item cards (photo, name, Facility/Service badge, enable/disable toggle, `View` / `Alter` / `Delete` actions), and the bottom **`Add Facility / Service`** button opening `CatalogueCreateEditScreen`.
  - Bottom bar with full-width icon+words `Edit Event Space` button per the 3-tier button rule.

### Flow 1.4: Edit Event Space Configuration
- **Perspective**: Owner / Seller
- **Location**: 3-Step Edit Wizard (`EventSpaceCreateEditScreen` pre-filled with zero blank slates)
- **Pathway**: `ProviderSpacesScreen` (tap `Edit`) OR `EventSpaceDetailScreen` (tap `Edit`) ➔ `EventSpaceCreateEditScreen` (same 3-step top bar: `Step 1: Details`, `Step 2: Schedule`, `Step 3: Bidding`) ➔ Modify any field on any step (activating `Save Changes`) ➔ Tap `Save Changes` ➔ Updated in Room DB ➔ Return to `EventSpaceDetailScreen`.

### Flow 1.5: Disable / Re-enable Event Space
- **Perspective**: Owner / Seller
- **Location**: Venue Card Header (`ProviderSpacesScreen`) or Detail Screen (`EventSpaceDetailScreen`)
- **Pathway**: Flip Active/Disabled `Switch` toggle ➔ Updates Room DB immediately and displays an **Undo `Snackbar`** noting that marketplace visibility is updated while existing confirmed bookings remain intact.

---

## Feature 2: Date & Schedule Management (Provider / Seller)
*Category: Day-to-day schedule overrides, operational slot generation, and slot availability management.*

### Flow 2.1: 7-Day Overview & Date Search Navigation
- **Perspective**: Seller / Provider
- **Location**: Date Management Entry (`DateManagementOverviewScreen`)
- **Pathway**: `ProviderSpacesScreen` ➔ Tap `Schedule` on space card ➔ `DateManagementOverviewScreen`
- **Page Elements & Actions**:
  - TopAppBar with venue name, `?` Help tooltip button, and Back navigation.
  - Horizontally scrollable 7-day cards showing date, weekday, Open/Closed status, compact operating-hours summary, total generated slots, available slots, confirmed reservations, pending holds (payment/agreement), and pending bid counts (`"N bids across M slots"`).
  - From/To Date Range search via read-only native `DatePickerDialog` triggers with quick selections (`Next 7 days`, `This month`, `Next month`, `Full year`, `Custom range`) and `From <= To` validation.
  - Single-date search (`From == To`) opens `DateManagementScreen` directly; multi-date search displays daily summary cards grouped by month headings.
  - Selecting any date card opens that date's 2-tab page.

### Flow 2.2: Day Configuration Override
- **Perspective**: Seller / Provider
- **Location**: Selected Date Page (`DateManagementScreen`, Tab 1: `Day configuration`)
- **Pathway**: Date Card ➔ Tab 1 (`Day configuration`)
- **Page Elements & Actions**:
  - Top banner indicating `Inherited` vs `Custom Override`, with confirmation-gated `Reset Defaults` action.
  - Active/Inactive (`Open`/`Closed`) `Switch` toggle for the selected date (can override closed weekdays or unavailable dates for that single day).
  - Two-Column Operating Time Windows builder + confirmed list with read-only native `TimePicker` dialogs (Pattern 2 + Pattern 8).
  - Date-level overrides for Slot duration (`Minutes` max 1,440 / `Hours` max 24), Starting price per slot, and private Minimum acceptable bid per slot (when bidding is enabled), each labeled `Inherited` or `Overridden`.
  - Full-width `Save Day Configuration` CTA.

### Flow 2.3: Time Slots Inventory & On/Off Toggle
- **Perspective**: Seller / Provider
- **Location**: Selected Date Page (`DateManagementScreen`, Tab 2: `Time slots`)
- **Pathway**: Date Card ➔ Tab 2 (`Time slots`)
- **Page Elements & Actions**:
  - Top summary banner showing effective slot duration & price once for the date (`Inherited` vs `Overridden`).
  - Chronological list of complete generated slots (merging overlapping windows; unused shorter leftover gaps excluded) with status tags (`No bids`, `Off`, `Pending bids`, `Accepted — Awaiting payment`, `Accepted — Awaiting agreement`, `Accepted — Reserved`).
  - Individual slot ON/OFF `Switch` toggle with warning `AlertDialog` requiring typing `CONFIRM` to turn a slot OFF.
  - Text-only `View details` button on each slot card.

### Flow 2.4: View Slot Proposals List
- **Perspective**: Seller / Provider
- **Location**: Slot Detail Page (`SlotProposalsScreen`)
- **Pathway**: Tap `View details` on a slot card ➔ `SlotProposalsScreen` (slot inventory header, ON/OFF toggle with typed-`CONFIRM` guard, and slot-scoped proposals list — empty state until Feature 3/4 customer bidding is active).

---

## Feature 3: Customer Space Discovery & Bid Submission (Customer)
*Category: Switching into Customer Mode, discovering active venues, inspecting public details, submitting multi-period booking proposals, and tracking submitted bids.*

### Flow 3.1: Marketplace Listing Discovery, Homepage Multi-Select Filter Tags & Live Date-Range Availability Filtering
- **Perspective**: Customer
- **Location**: Customer Shell — `Explore` Bottom Tab (`CustomerMarketplaceScreen`) & Full-Page Filter Screen (`CustomerMarketplaceFilterScreen`)
- **Pathway**: App Launch ➔ Customer Shell (`Explore` tab) ➔ Type in Smart Search Bar OR tap one or more **highlight-only multi-select filter tags** directly below the search bar OR tap right-end Filter icon ➔ `CustomerMarketplaceFilterScreen` ➔ Set criteria ➔ Tap `Apply (N)` ➔ Filtered `Explore` feed
- **Page Elements & Actions**:
  - Minimal `VenueOps` TopAppBar (mode switching moved to `Profile` tab).
  - **Smart Search Bar**: Tokenized search matching across **Venue Name, Address (streets, districts, cities), Event Tags, Space Type, Description, and Custom Specification Attributes (both attribute names and detail values)**.
  - **Homepage Multi-Select Filter Tags (Directly Below Search Bar)**: Horizontally scrollable **highlight-only** multi-select `FilterChip`s (no checkbox box icon — tapping lights up the tag with `primaryContainer` fill & `primary` border) for **Event Tags** and **Space Attributes & Specifications** (plus a `Clear` chip when selected) allowing instant multi-select filtering right from the Customer homepage.
  - **Right-End Icon-Only Filter Button (with deep filter count badge)**: Opens the dedicated full-page `CustomerMarketplaceFilterScreen` (`BackHandler`, TopAppBar `?` help tooltip, live validation, and sticky 1/2-width text-only `Reset` | `Apply (liveCount)` bottom bar) covering:
    1. **Date Range & Time Slots**: Side-by-side **`From Date`** and **`To Date`** native Material 3 **`DatePickerDialog`** triggers (with `To Date >= From Date` validation and `Clear Dates`) + side-by-side **`From`** and **`To`** native **`TimePicker`** dialogs checking **live open slot availability** across the date range (matching spaces with open continuous bookable slots on at least one day in the range, excluding closed days, date overrides, disabled slots, and slots with accepted bids).
    2. **Guest Capacity**: Dedicated numeric input row — **`Min Guests`** | **`Max Guests`** (no preset chips).
    3. **Price per Slot**: Dedicated numeric input row — **`Min Price`** | **`Max Price`**.
    4. **Space Attributes & Specifications**: Highlight-only multi-select tags synced with the homepage filter tags.
    5. **Space Type**: Highlight-only multi-select tags (`Indoor`, `Outdoor`, `Hybrid`).
    6. **Sort By**: Highlight-only tags (`Recommended`, `Price: Low to High`, `Price: High to Low`, `Capacity: High to Low`).
  - **Active Deep Filter Chips Strip**: Horizontally scrollable removable `InputChip`s for every active deep filter (`Dates: From – To`, `Time From–To`, `Space Type`, `Guests Min–Max`, `Price Min–Max`, `Sort`, plus `Clear All`).
  - **Active Venue Cards**: Displays only **Active** spaces with 1 cover picture, address, customer mode badge (`Bidding Open`/`Fixed Rate`), space type/capacity/starting price, suitable-use tags, and a compact custom specification attributes summary line.

### Flow 3.2: View Space Details & Rules
- **Perspective**: Customer
- **Location**: Space Details (`CustomerSpaceDetailScreen`)
- **Pathway**: Marketplace Card ➔ `CustomerSpaceDetailScreen`
- **Page Elements & Actions**:
  - Read-only customer view featuring the **multi-photo `VenuePhotoCarousel`** (swipeable + left/right arrows), suitable-use tags, description, a tappable **`HOSTED BY` Owner Card** (owner avatar/initials, Owner/Business Name, Host Type badge, city, and active venue count tapping through to the read-only `OwnerPublicProfileScreen`), specifications, **`LOCATION`**, directly followed below `LOCATION` by the read-only **`OPTIONAL ADD-ON SPACES, FACILITIES & SERVICES`** swipeable **carousel (`HorizontalPager`)** displaying all enabled linked Additional Event Spaces and this Main Space's own enabled Facilities & Services (strict isolation; public starting prices only, never exposing private minimums) with a **`1/X`** counter badge (`X` = combined total add-on spaces, facilities, and services), left/right navigation arrows, and indicator dots, then typical operating schedule, public starting rate, Reservations-Only Two-Way Mutual Agreement notice, and venue rules.
  - Sticky bottom bar with full-width icon+words `Place a Bid` / `Request Booking` CTA.

### Flow 3.3: Compose & Submit Multi-Period Bid Proposal & Dedicated Add-On Selection
- **Perspective**: Customer
- **Location**: Bid Submission Form (`BidSubmissionScreen` + `BidAddOnComponents`) & Dedicated Add-On Selection Page (`BidAddOnSelectionScreen`)
- **Pathway**: `CustomerSpaceDetailScreen` ➔ Tap `Place a Bid` / `Request Booking` ➔ `BidSubmissionScreen` ➔ **`1. BOOKING PERIODS & TIME SLOTS`**: Pick Date (`DatePickerDialog`) ➔ Tap any available time slot tabs independently ON/OFF (**highlight-only with no checkmark icon**; far-apart slots automatically group into clean continuous blocks while slots with accepted bids, closed/disabled slots, same-day/past dates, and slots already added in the bid are hidden) ➔ Enter bid offer ➔ Optionally configure two dedicated add-on cards:
  - **`Additional Event Spaces`** (when enabled on this space): Displays empty state or tappable saved summary cards (**photo thumbnail**, **name**, **chosen subset times**, **total amount**, and quick remove `X`), with a bottom **`Add Additional Event Space`** row button opening the dedicated **`BidAddOnSelectionScreen`** (`ADDITIONAL_SPACES` mode).
  - **`Additional Facilities & Services`** (when enabled on this space; strictly owned by Main Event Space A and never inherited from linked Space B): Displays empty state or tappable saved summary cards (**photo thumbnail**, **name**, **chosen subset times**, **total amount**, and quick remove `X`), with a bottom **`Add Facility / Service`** row button opening the dedicated **`BidAddOnSelectionScreen`** (`FACILITIES_AND_SERVICES` mode).
  - **Dedicated 2-Column Tabbed Add-On Selection Page (`BidAddOnSelectionScreen`)**: Top **`Details`** | **`Pricing & Bids`** tabs above a 2-column split (**left column = scrollable selectable item list** with photo, name, live status pill, & active highlight; **right column = active tab panel** — `Details` shows photo gallery, description, category/specs, and public starting rate; `Pricing & Bids` lets the customer toggle **only available slots linked from the main event space's selected times**, shows the live starting subtotal, accepts a **Total Amount** input, and provides `Save` returning directly to `Place a Bid` with the updated summary card, or `Remove` if already saved). Tapping any saved summary card on `Place a Bid` reopens the selection page with that exact item and the **`Pricing & Bids`** tab pre-selected.
  ➔ Tap `Add Booking Period` ➔ **`2. ADDED BOOKING PERIODS`**: Review added periods (including read-only attached add-ons with their chosen subset times & combined totals) in a standalone read-only **swipeable carousel** (`HorizontalPager` with left/right arrows, `1 / N` counter, dots, remove button, and overall proposal total — bid creation only) ➔ **`3. INTENDED USE & EVENT DETAILS`**: Fill Standard Intended Use fields once ➔ **`4. ADDITIONAL QUESTIONS FROM VENUE OWNER`** (shown when configured): Answer provider-defined Open (Short text / Long text / Number) and Fixed (Single/Multi-select highlight-only tags) questions once (locked read-only after submission) ➔ **Contact Information**: Configure name & optional `Enable Contact Information` toggle (pre-filled from Customer Profile) ➔ Tap `Submit Bid` / `Submit Request` ➔ Revalidates live primary slots, attached add-on subset-time availability, custom questions, and private minimums (including attached add-on minimums) & saves immutable snapshots to Room DB ➔ Customer Shell (`Bookings` tab)
- **Outcome**: Valid bids appear immediately in Owner View schedule counts, `SlotProposalsScreen`, and Owner `Bookings` tab. Proposals where any period (or attached add-on) falls below its private minimum stay hidden from the Owner's active queue and auto-reject after 2 minutes with only `"Your bid has been rejected."`

### Flow 3.4: View Unified Bookings Feed (Fused Bids + Confirmed Orders)
- **Perspective**: Owner / Seller AND Customer
- **Location**: Owner Shell & Customer Shell — `Bookings` Bottom Tab (`UnifiedBookingsScreen`)
- **Pathway**: `Bookings` bottom tab (Owner or Customer Shell) OR after submitting a bid / completing confirmation gate ➔ `UnifiedBookingsScreen`
- **Page Elements & Actions**:
  - **Deduplicated Lifecycle Feed**: Each booking appears **once** — unconfirmed/closed proposals display as bid cards, and confirmed records (`Reserved`, `Completed`, post-confirmation `Cancelled`) display strictly as their confirmed booking record (never duplicated).
  - **5 Highlight-Only Multi-Select Filter Tags** (no checkbox box icon — tapping lights up the tag; OR-combined; none selected = show all; quick `Clear` chip when 1+ filters are active): `Needs Action`, `Negotiating`, `Reserved`, `Completed`, `Closed`.
  - Uniform `BidSummaryCard` rendering (**venue main/first picture**, **venue name**, **bidder name**, compact status badge, **booking date & total number of hours**, **total price**, plus optional alert banner).
  - **Smart Tap Routing**: Tapping an unconfirmed/closed bid opens `ProposalReviewScreen`; tapping a confirmed booking opens `BookingSnapshotScreen`.

---

## Feature 4: Bid Management & Negotiation (Owner / Seller & Customer)
*Category: Unified bookings review entry, staged block-level negotiation with versioned immutable history, read-only final review, and mutually exclusive timed confirmation gates.*

### Flow 4.1: Proposal Review Entry (Unified Bookings & Slot Proposals)
- **Perspective**: Owner / Seller AND Customer
- **Location**: Owner/Customer Shell — `Bookings` Tab (`UnifiedBookingsScreen`) & Owner `SlotProposalsScreen` ➔ `ProposalReviewScreen`
- **Pathway**:
  - *Owner / Seller*: Owner Shell (`Bookings` tab) ➔ filter via highlight-only multi-select tags (`Needs Action`, `Negotiating`, `Closed`, etc.) ➔ Tap any bid card ➔ `ProposalReviewScreen`; OR `SlotProposalsScreen` ➔ Tap card ➔ `ProposalReviewScreen`.
  - *Customer*: Customer Shell (`Bookings` tab) ➔ filter via highlight-only multi-select tags ➔ Tap any bid card ➔ `ProposalReviewScreen`.

### Flow 4.2: Staged Negotiation, Alterations & Contact Information Sharing
- **Perspective**: Owner / Seller OR Customer (turn-based via `awaitingParty`)
- **Location**: Negotiation Review (`ProposalReviewScreen`)
- **Pathway**:
  - Top Pattern 9 `StateMorphingProposalHeader` displays active version (`v#`), live status pill, awaiting-party banner, or active gate countdown timer, plus full-proposal history drill-down.
  - Each negotiable booking period card displays any **attached Additional Spaces / Facilities / Services strictly read-only** (`ReadOnlyPeriodAddOnsList`) and supports:
    - Staging `Accept` / `Reject` on incoming alterations or removal requests without mutating committed values until submission.
    - Opening `AlterPeriodBottomSheet` (native `DatePickerDialog` + **independent ON/OFF highlight-only time slot tabs with no checkmark icon**, automatically hiding slots with accepted bids, closed/disabled slots, same-day/past slots, and slots occupied by another period block in the same bid + proposed offer) to stage a counter-alteration. If a period with attached add-ons has its date/time altered, `NegotiationEngine` automatically re-checks live availability of every attached Linked Space and Facility/Service on the new date/time.
    - Staging `Remove` on a period (enforcing at least 1 active period remains).
  - **Additional Question Answers (`ReadOnlyCustomQuestionAnswersCard`)**: Displayed strictly read-only beneath Intended Use (answered once at bid creation, never editable during negotiation).
  - **Contact Information Section (`ContactInformationSharingCard`)**: Available to **both Owner and Customer** with an **`Enable Contact Information` toggle**, live mutual sharing status pill, editable personal contact details (Name, Email, Phone), and—once enabled by both parties—counterparty personal contact details with 1/3-width text-only **`Call`**, **`Message`**, and **`Email`** actions (with clipboard fallback).
  - Bottom action bar enforces the 3-tier button rule: `Reject Bid` (Owner) / `Cancel Bid` (Customer) | `Send Alteration` / `Accept All` / `Accept Terms` (commits an immutable new version `v+1`, auto-transitioning to `TERMS_AGREED` when all terms match with zero pending counters).

### Flow 4.3: Per-Block & Proposal-Level Immutable Negotiation History
- **Perspective**: Owner / Seller OR Customer
- **Location**: Block History (`BlockHistoryScreen`)
- **Pathway**: `ProposalReviewScreen` ➔ Tap `History` on any period block (or `View Full Timeline` on header) ➔ `BlockHistoryScreen` displaying chronological version badges (`v1`, `v2`, ...), actor (`Owner`/`Customer`/`System`), timestamp, old value, proposed value, and outcome (`SUBMITTED`, `PROPOSED`, `ACCEPTED_APPLIED`, `REJECTED_KEPT`, `REMOVED`, `TERMS_AGREED`, `GATE_OPENED`, `CONFIRMED`, etc.), including history of removed blocks.

### Flow 4.4: Final Review Read-Only Accuracy Check
- **Perspective**: Owner / Seller & Customer
- **Location**: Final Review (`FinalReviewScreen`)
- **Pathway**: `ProposalReviewScreen` ➔ Tap `Proceed to Final Review` (Owner when `TERMS_AGREED`) OR `Open Final Review & Confirm` (Customer when agreement invitation is active) ➔ Strictly read-only verification of `Version #N`, intended use, every agreed booking period (with read-only attached add-ons), read-only additional question answers, total agreed rate, Two-Way Mutual Agreement confirmation notice, and read-only Contact Information status before gate execution.

### Flow 4.5: Two-Way Mutual Agreement Gate & Slot Exclusivity (Reservations-Only v1)
- **Perspective**: Owner / Seller initiates; Customer completes.
- **Location**: Final Review (`FinalReviewScreen`)
- **Pathway**:
  - Before opening the agreement gate, `NegotiationEngine.checkGateExclusivity` blocks activation if any other active agreement gate or `RESERVED` booking overlaps any `(dateIso, slotStartTime)` on the space.
  - **Reservations-Only Path**: Owner taps `Send Agreement Invitation` (locks slots for 24h invitation window, status `ACCEPTED_AWAITING_AGREEMENT`) ➔ Customer reviews & taps `Agree & Confirm Reservation` ➔ Status: `RESERVED` (slots reserved on Owner schedule; payment/settlement handled directly between Owner and Customer outside the app for v1).
  - Expired agreement invitations automatically revert to `TERMS_AGREED` and release slot holds.

---

## Feature 5: Confirmed Booking Management (Owner / Seller & Customer — Reservations-Only v1)
*Category: Immutable confirmed reservation snapshots, contact sharing, completion tracking, simple cancellations with reason notes, and separate post-confirmation activity logs.*

### Flow 5.1: View Confirmed Reservations in Unified Bookings Tab
- **Perspective**: Owner / Seller AND Customer
- **Location**: Owner/Customer Shell — `Bookings` Bottom Tab (`UnifiedBookingsScreen`)
- **Pathway**: `Bookings` tab on Owner or Customer Shell ➔ Select any combination of `Reserved`, `Completed`, `Closed` highlight-only multi-select filter tags ➔ Tap any confirmed reservation card ➔ `BookingSnapshotScreen`.
- **Outcome**: Automatically replaces the bid row with the confirmed reservation record once a negotiated proposal completes Two-Way Mutual Agreement (`Reserved`).

### Flow 5.2: View Read-Only Agreement Snapshot, Contact Sharing & Completion
- **Perspective**: Owner / Seller AND Customer
- **Location**: Reservation Record (`BookingSnapshotScreen`)
- **Pathway**: `UnifiedBookingsScreen` (or `Open Confirmed Booking Record` handover button from `ProposalReviewScreen`) ➔ `BookingSnapshotScreen`
- **Page Elements & Actions**:
  - Locked read-only agreement snapshot (`Version #N`, confirmed timestamp, space & intended use, read-only additional question answers, agreed periods with read-only attached add-ons, total duration, agreed total).
  - **Contact Information Section (`ContactInformationSharingCard`)**: Synchronized toggle and editable personal contact details for both Owner and Customer, exposing direct `Call` / `Message` / `Email` actions when both parties enable contact sharing.
  - Owner action to **`Mark Reservation Completed`** once the event finishes.
  - `View Immutable Negotiation History` full-width button opening `BlockHistoryScreen` read-only without mutating the snapshot.
  - Separate `Post-Confirmation Activity Log` recording reservation confirmation, completion, and cancellation events independently from negotiation history.

### Flow 5.3: Simple Reservation Cancellation (Customer & Owner)
- **Perspective**: Customer & Owner / Seller
- **Location**: Reservation Record (`BookingSnapshotScreen`)
- **Pathway**: Tap `Cancel Reservation` ➔ Confirmation dialog captures an optional cancellation reason note (no platform refund or holding-cost math in Reservations-Only v1) ➔ Confirming records a separate lifecycle event and immediately frees the underlying schedule slots without rewriting the accepted agreement or negotiation history.

### Flow 5.4: Direct Platform Payments, Payouts & Monetary Unusability Claims *(Deferred for Future Payments Release)*
- **Status**: Intentionally cut from v1 per user's Reservations-Only decision to reduce bloat and legal/payment complexity. Can be reintroduced in a future version once real payment processor integration is prioritized.

---

## Feature 6: Role Management & Team Access (Owner / Seller)
*Category: Defining reusable Basic/Advanced permission sets across all operational domains and manually provisioning/managing team member accounts with independent event-space access scopes.*

### Flow 6.1: Roles Definition Management
- **Perspective**: Owner / Seller
- **Location**: Owner Shell — `Roles` Bottom Tab (`RoleManagementScreen`, Tab 1: `Roles`), Read-Only Info Page (`RoleDetailScreen`), & Full-Page Role Editor (`RoleCreateEditScreen`)
- **Pathway**: Owner Shell (`Roles` tab, sub-tab `Roles`) ➔ Search roles scoped strictly to **role name** ➔ Toggle any role **Active/Inactive** directly via the card header `Switch` (dimmed card when inactive + Undo `Snackbar`) ➔ Tap a role card or `View` to open **`RoleDetailScreen`** (read-only info page displaying `1. ROLE OVERVIEW` with Active/Inactive toggle & 3 summary tags, `2. PERMISSIONS` grouped read-only breakdown by operational domain, `3. ASSIGNED TEAM ACCOUNTS` linked to each member's info page, and a full-width `Edit Role` bottom button) ➔ Or tap **`+` + Role** FAB / `Edit` ➔ `RoleCreateEditScreen` ➔ Enter name/description, configure permissions in **Basic** (section-level ordinary toggles) or **Advanced** (granular child checkboxes with automatic View-dependency completeness across Event Spaces [no Delete], Date Management, Bid Management, Confirmed Bookings, and Role Administration), preserving selections when switching modes ➔ Tap `Create Role` / `Save Role` (enabled only once a change has been made).
- **Card Tags & Actions**: Strictly 3 tags only on each role card (`Basic` / `Advanced`, `X assigned`, `Y permissions`) and 1/3-width text-only `View` | `Edit` | `Delete` buttons.
- **Safeguards**: Editing an assigned role displays an impacted-people warning banner before saving and syncs snapshots (including multi-role assignments); deleting a role is blocked if any team members remain assigned to it until reassigned or their accounts are deleted.

### Flow 6.2: Manual Team Accounts & Access Assignment
- **Perspective**: Owner / Seller
- **Location**: Owner Shell — `Roles` Bottom Tab (`RoleManagementScreen`, Tab 2: `People`), Read-Only Info Page (`PersonDetailScreen`), & Full-Page Person Editor (`PersonCreateEditScreen`)
- **Pathway**: Owner Shell (`Roles` tab, sub-tab `People`, displaying protected non-removable `Account Owner (You)` card) ➔ Search accounts scoped strictly to **person name**, **role name**, or **email** ➔ Toggle any team member account **Active/Disabled** directly via the card header `Switch` (dimmed card when disabled + Undo `Snackbar`) ➔ Tap a member card or `View` to open **`PersonDetailScreen`** (read-only info page displaying `1. ACCOUNT INFORMATION` with Active/Disabled toggle, `2. ASSIGNED ROLES & PERMISSIONS` linked to each role's info page + effective permissions breakdown, `3. EVENT SPACES ACCESS (+X)`, and a full-width `Edit Team Member` bottom button) ➔ Or tap **`+` + Person** FAB / `Edit` ➔ `PersonCreateEditScreen` (full dedicated page; accounts are manually provisioned with credentials — **no access request or invitation flow**) ➔ Fill **Person Information** (`Full Name`, `Email Address`, `Contact Number`, and `Password` with visibility toggle — stored as a SHA-256 hash; optional when editing to keep existing password) ➔ Choose **Role** via the **`Predefined`** / **`Custom`** tabs:
  - **`Predefined` Tab**: Displays all saved reusable roles directly below in **checkbox format** for single or multi-role assignment (showing an `Inactive` pill next to deactivated roles).
  - **`Custom` Tab**: Displays a **collapsible** inline Custom Role Configuration builder (reusing the exact permission cards from `RoleCreateEditScreen`) with `Custom Role Name`, optional `Description`, an **`Enable Advanced`** toggle switch (OFF = Basic section toggles; ON = granular Advanced permissions across Event Spaces, Date & Schedule Management, Bid Management, Confirmed Bookings & Payouts, and Role Management), automatically saving and assigning the custom role on submit.
  ➔ Open **Event Spaces Access Dropdown** (`ExposedDropdownMenuBox`) to check event spaces, displaying a compact **`+X`** count badge (`X` = number of chosen spaces, no `"All Event Spaces"` tag) ➔ Tap `Add Member` / `Save Changes` (1/2-width text-only bottom bar paired with `Cancel`; enabled only once a change has been made).
- **Card Actions & Account Removal**: 1/3-width text-only `View` | `Edit` | `Delete` buttons; `Delete` opens a confirmation dialog and permanently deletes the team member account from the database.
- **Owner Identity Sync**: The protected Account Owner card on `People` syncs live with the Owner's saved Display/Business Name and Private Email from Feature 7.

---

## Feature 7: Owner & Customer Profiles (Owner / Seller & Customer)
*Category: Persistent host and customer identity management with strict separation between public trust details and private contact information.*

### Flow 7.1: Manage Profile, Venue Management Switch & Settings (Profile Tab)
- **Perspective**: Customer AND Owner / Seller (Venue Management)
- **Location**: Customer Shell & Owner Shell — `Profile` Bottom Tab (`ProfileTabScreen`)
- **Pathway**: Tap `Profile` bottom tab ➔ View public identity card (Avatar/initials, Display/Business Name, Host Type badge for Owner, City, Member/Hosting Since, Bio, auto-computed Owner Trust Stats), **`VENUE MANAGEMENT`** role card, `PRIVATE CONTACT INFORMATION` card (Email & Phone with privacy lock note), and reserved unpopulated `SETTINGS` section below.
- **Venue Management Role Toggle & Switching**:
  - *Customer View (`Profile` tab)*: Provides an **`Enable Venue Management`** `Switch` toggle (persisted in Room, OFF by default for occasional hosts). When toggled ON, reveals a full-width icon+words **`Switch to Venue Management`** button (`AnimatedVisibility`) that enters the 4-tab Owner / Venue Management Shell (`Venues`, `Bookings`, `Roles`, `Profile`).
  - *Owner / Seller View (`Profile` tab)*: Displays the active toggle (`Venue Management Active` — turning OFF disables Venue Management and returns to Customer View ➔ `Profile`) plus a full-width icon+words **`Switch to Customer View`** button returning to Customer View ➔ `Explore`.
- **Profile Actions**:
  - *Owner*: 1/2-width text-only `Edit Profile` | `Public Preview` buttons.
  - *Customer*: Full-width icon+words `Edit Profile` button.

### Flow 7.2: Edit Profile Information
- **Perspective**: Owner / Seller AND Customer
- **Location**: Dedicated Full-Page Editor (`ProfileEditScreen`)
- **Pathway**: `ProfileTabScreen` ➔ Tap `Edit Profile` ➔ `ProfileEditScreen` ➔ Choose/change profile photo via zero-permission Android Photo Picker (`PickVisualMedia`), edit Display/Business Name, Host Type (`Individual Owner` / `Registered Business / Venue Group` for Owner), Primary City, Short Bio, and Private Email/Phone ➔ Tap `Save Changes` (1/2-width text-only bottom bar paired with `Cancel`, enabled only once a change has been made) ➔ Saved to Room DB ➔ Return to `ProfileTabScreen` with confirmation `Snackbar`.

### Flow 7.3: View Public Owner Profile (Read-Only Host Info Page)
- **Perspective**: Customer (from `CustomerSpaceDetailScreen`) AND Owner / Seller (`Public Preview` from `ProfileTabScreen`)
- **Location**: Read-Only Owner Public Profile (`OwnerPublicProfileScreen`)
- **Pathway**:
  - *Customer*: `CustomerSpaceDetailScreen` ➔ Tap **`HOSTED BY`** card ➔ `OwnerPublicProfileScreen` displaying Owner Avatar/initials, Owner/Business Name, Host Type badge, City, Hosting Since, About the Host bio, auto-computed Trust Stats (`Active Venues`, `Completed Bookings`), privacy reminder (strictly omitting private email & phone), and tappable cards for all of the Owner's Active Venues.
  - *Owner*: `ProfileTabScreen` ➔ Tap `Public Preview` ➔ Identical read-only `OwnerPublicProfileScreen` with a preview banner showing exactly what customers see.
