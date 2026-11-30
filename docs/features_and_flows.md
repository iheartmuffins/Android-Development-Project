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
  1. **Default App Launch & Landing Pages**: App launches directly into **Customer View ➔ `Explore`** (`CustomerShell`, venues home page). Switching into **Owner / Seller (Venue Management) View** (`OwnerShell`) lands on **`Profile`** (which also serves as the Owner shell Back-home tab).
  2. **Top App Bar**: Displays strictly the application name (`VenueOps`) on the left across both Customer View and Owner / Seller View (no top-bar mode switcher pill, no `Venue Management` badge pill, no account icon, no count pill, no `?` help icon, and no feature-jump icons crowding the header). Switching between Customer View and Venue Management lives inside the **`Profile`** tab.
  3. **Bottom Navigation Bar** (adaptive `NavigationRail` on screens `>= 600dp`): Fuses Bids and Confirmed Orders into a single `Bookings` tab (with live `Needs Action` badge) and provides dedicated **`Profile`** and **`Settings`** bottom tabs on both views:
     - **Customer View (4 tabs — Default, lands on `Explore`)**: `Explore`, `Bookings`, `Profile`, `Settings`.
     - **Owner / Seller (Venue Management) View (5 tabs — lands on `Profile`)**: `Venues`, `Bookings`, `Roles`, `Profile`, `Settings`.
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
  - Clean `VenueOps`-only top app bar; persistent bottom navigation bar (`Venues`, `Bookings`, `Roles`, `Profile`, `Settings`).
  - Clean single list of owner event spaces with contextual **`+` + Venue** FAB and streamlined Venue Cards: Venue Name + Location + Active/Disabled `Switch` toggle (Undo `Snackbar`), 1 cover picture (dimmed when `Disabled`), **strictly 1 single non-wrapping row of 3 crucial pills** (`Space Type` | `Capacity` | `Price / Slot`), secondary details below in **`x: y`** text format (`Pricing: ...`, `Events: ...`, `Specs: ...`), and 1/3-width text-only `View`, `Schedule`, `Edit` buttons.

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
    7. **Operating Availability & Time-Slot Sizing**: Two-Column Inline Builder with read-only native Material 3 **Time Pickers** (`From`/`To`), Mon–Sun day toggles, circular `+` confirm button, confirmed **Operating Time Windows** presented inside an **editable `1 / N` swipeable carousel** (`HorizontalPager` with Left/Right arrows, `1 / N` counter, auto-scroll to newest window, dot indicators, directly editable `From`/`To` time pickers, Mon–Sun day chips, and remove `X`), Slot Duration (`Minutes` max 1440, `Hours` max 24), and Starting Price per Slot + currency selector.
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
  - Two-Column Operating Time Windows builder + confirmed windows rendered inside an **editable `1 / N` swipeable carousel** (`HorizontalPager` with Left/Right arrows, `1 / N` counter, auto-scroll to newest window, dot indicators, directly editable `From`/`To` native `TimePicker` triggers, and remove `X`).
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
  - **Active Venue Cards**: Displays only **Active** spaces with 1 cover picture, Venue Name, Location, **strictly 1 single non-wrapping row of 3 crucial pills** (`Space Type` | `Capacity` | `Price / Slot`), and secondary details below in clean **`x: y`** text format (`Pricing: Bidding Open` / `Fixed Rate`, `Events: ...`, and `Specs: ...`).

### Flow 3.2: View Space Details & Rules
- **Perspective**: Customer
- **Location**: Space Details (`CustomerSpaceDetailScreen`)
- **Pathway**: Marketplace Card ➔ `CustomerSpaceDetailScreen`
- **Page Elements & Actions**:
  - Read-only customer view featuring the **multi-photo `VenuePhotoCarousel`** (swipeable + left/right arrows), suitable-use tags, description, a tappable **`HOSTED BY` Owner Card** (owner avatar/initials, Owner/Business Name, Host Type badge, city, and active venue count tapping through to the read-only `OwnerPublicProfileScreen`), specifications, **`LOCATION`**, directly followed below `LOCATION` by the read-only **`OPTIONAL ADD-ON SPACES, FACILITIES & SERVICES`** swipeable **carousel (`HorizontalPager`)** displaying all enabled linked Additional Event Spaces and this Main Space's own enabled Facilities & Services (strict isolation; public starting prices only, never exposing private minimums) with a **`1/X`** counter badge (`X` = combined total add-on spaces, facilities, and services), left/right navigation arrows, and indicator dots, then typical operating schedule, public starting rate, Reservations-Only Two-Way Mutual Agreement notice, and venue rules.
  - Sticky bottom bar with full-width icon+words `Place a Bid` / `Request Booking` CTA (replaced with `"This is your own listing. Owners cannot place bids on their own event spaces."` when an Owner views their own listing, with navigation to `BidSubmission` blocked).

### Flow 3.3: Compose & Submit Multi-Period Bid Proposal & Dedicated Add-On Selection
- **Perspective**: Customer
- **Location**: Bid Submission Form (`BidSubmissionScreen` + `BidAddOnComponents`) & Dedicated Add-On Selection Page (`BidAddOnSelectionScreen`)
- **Pathway**: `CustomerSpaceDetailScreen` ➔ Tap `Place a Bid` / `Request Booking` ➔ `BidSubmissionScreen` ➔ **`1. BOOKING PERIODS & TIME SLOTS`**: Pick Date (`DatePickerDialog`) ➔ Tap any available time slot tabs independently ON/OFF (**highlight-only with no checkmark icon**; far-apart slots automatically group into clean continuous blocks while slots with accepted bids, closed/disabled slots, same-day/past dates, and slots already added in the bid are hidden) ➔ Enter bid offer ➔ Optionally configure two dedicated add-on cards:
  - **`Additional Event Spaces`** (when enabled on this space): Displays empty state or tappable saved summary cards (**photo thumbnail**, **name**, **chosen subset times**, **total amount**, and quick remove `X`), with a bottom **`Add Additional Event Space`** row button opening the dedicated **`BidAddOnSelectionScreen`** (`ADDITIONAL_SPACES` mode).
  - **`Additional Facilities & Services`** (when enabled on this space; strictly owned by Main Event Space A and never inherited from linked Space B): Displays empty state or tappable saved summary cards (**photo thumbnail**, **name**, **chosen subset times**, **total amount**, and quick remove `X`), with a bottom **`Add Facility / Service`** row button opening the dedicated **`BidAddOnSelectionScreen`** (`FACILITIES_AND_SERVICES` mode).
  - **Dedicated 2-Column Add-On Selection Page (`BidAddOnSelectionScreen`)**: 2-column split (**left column 35% = flat edge-to-edge name-only scrollable item list separated strictly by a single 1.dp horizontal border between rows**, with active/saved highlight styling; **right column 65% = square, full-width, flush-bottom connected `Details` | `Pricing` switches concentrated strictly at the top of the second column alone**, switching the right pane between `Details` [photo gallery, description, category/specs, public starting rate] and `Pricing` [freely showing **all** time slots chosen for that day on the main event space without cross-transaction reservation filtering, live starting subtotal, **Total Amount** input, `Save` returning directly to `Place a Bid` with the updated summary card, or `Remove` if already saved]). Tapping any saved summary card on `Place a Bid` reopens the selection page with that exact item and **`Pricing`** pre-selected.
  ➔ Tap `Add Booking Period` ➔ **`2. ADDED BOOKING PERIODS`**: Review added periods (including read-only attached add-ons with their chosen subset times & combined totals) in a standalone read-only **swipeable carousel** (`HorizontalPager` with left/right arrows, `1 / N` counter, dots, remove button, and overall proposal total — bid creation only) ➔ **`3. INTENDED USE & EVENT DETAILS`**: Fill Standard Intended Use fields once ➔ **`4. ADDITIONAL QUESTIONS FROM VENUE OWNER`** (shown when configured): **Collapsible** card displaying a live **`answered/X`** progress pill and a **`Y mandatory`** pill that **disappears automatically once all mandatory questions are filled**; expanding reveals **numbered questions (`1.`, `2.`, ...)** cleanly bounded by **horizontal divider lines** at the start and end of each question, where Open questions take Short text / Long text / Number input and Fixed-answer questions display each answer in its **own full-width single row with a `RadioButton` (single-select) or `Checkbox` (multi-select)** (locked read-only after submission) ➔ **Contact Information**: Configure name & optional `Enable Contact Information` toggle (pre-filled from Customer Profile) ➔ Tap `Submit Bid` / `Submit Request` ➔ Revalidates live primary slots, attached add-on subset-time availability, custom questions, and private minimums (including attached add-on minimums) & saves immutable snapshots to Room DB ➔ Customer Shell (`Bookings` tab)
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

### Flow 4.2: Granular Staged Negotiation, Atomic Price/Time Cards, Version #1 Acceptance Gating, Full-Row `Undo Change` & Price Ledger
- **Perspective**: Owner / Seller OR Customer (turn-based via `awaitingParty`; strictly turn-locked mid-review once sent; uniform design shared across both views)
- **Location**: Negotiation Review (`ProposalReviewScreen` + `NegotiationPeriodComponents`) & Full-Page Edit Screen (`AlterPeriodScreen`)
- **Pathway**:
  - Top Pattern 9 `StateMorphingProposalHeader` displays active version (`v#`), live status pill, turn/lock guidance, or active gate countdown timer, plus full-proposal history icon button.
  - Each negotiable booking period card (`NegotiablePeriodCard`) uses clean neutral surfaces (zero tinted background overlays behind text for Light & Dark Mode contrast) and features:
    - **Compact Top-Right Icon Actions (Option A Removal Hygiene)**: Overall-edit **`Tune` (sliders)** icon (replaces pencil icon; opens all configurable fields for that period when current user's turn), `Remove` (**Customer View multi-period direct-remove only** — omitted on Owner View where Owners can only Reject incoming changes or tap `Propose Remove` on an attached add-on inside full `Edit Booking Period`), and `History`.
    - **Current Configuration & Attached Add-Ons**: Displays bolder, high-contrast **Date**, **Time**, and **Main Space Offer** rows plus attached Additional Spaces / Facilities & Services (`ReadOnlyPeriodAddOnsList`).
    - **Version #1 Initial Period Accept / Reject Toggles (Owner View `PENDING_REVIEW`)**: Displays paired on/off **`Accept`** | **`Reject`** controls on each initial Booking Period card (rejecting a period on a multi-period bid proposes removing that period; rejecting all initial periods cleanly switches the bottom CTA to **`Reject Entire Bid`**).
    - **Atomic 2-Column Change Cards (`From ➔ To`)**: Splits attached Event Space, Facility, and Service changes into **separate atomic cards** for **Time** (`[Item] — Time`), **Price** (`[Item] — Price`), **Addition** (`[Item] — Add`), and **Removal**, alongside Schedule and Main Space Price. Each card uses **Column 1 = Field Label** and **Column 2 = `From ➔ To` data**, paired strictly with 3 compact buttons (**on/off toggleable `✓`**, **on/off toggleable `✕`**, and mutually exclusive **pencil icon `✎`**) — including on Owner-proposed total removals (`ADD_ON_REMOVE` / `PERIOD_REMOVE`) and proposed additions (`ADD_ON_ADD`), where the counterparty can **Accept (`✓`)**, **Reject (`✕`)**, or **Edit (`✎`)**.
    - **Staged Edit Summary Cards (Full-Row `Undo Change` + Smart Overall-Edit Routing)**:
      - Editing an item that overlaps an incoming Change Card (whether via that card's `✎` pencil button OR via the top-right `Tune` overall-edit icon) replaces all buttons on that matching Change Card with a clean summary card and a single full-width **`Undo Change`** button row (clearing any prior `✓`/`✕` decision); tapping **`Undo Change`** restores the counterparty's original incoming Change Card.
      - Editing or proposing a new add-on not in the incoming changes (via top-right `Tune` overall edit on either Owner or Customer View) creates **its own individual atomic card** under `YOUR ADDITIONAL EDITS` (or `YOUR PROPOSED EDITS` on Version #1) with **its own full-width `Undo Change`** button that removes strictly that specific change without affecting other staged edits.
    - **Turn-Locked Read-Only Sent Summary**: Once sent, neither Customer nor Owner can edit mid-review; the sent changes render in a read-only summary card until the counterparty responds.
    - **Read-Only Direct Customer Removals**: Customer direct removals of an attached add-on or extra booking period apply immediately and render a read-only **`Removed`** notice card with no Owner Accept/Reject buttons.
    - **Bulk `Accept All` / `Reject All` On/Off Toggle Row**: Positioned at the bottom of each period's changes section (strictly `Accept All` and `Reject All` only).
  - **Full-Page & Focused Single-Section Edit Screen (`AlterPeriodScreen`)**:
    - Opened via the top-right **`Tune`** icon: displays **all** configurable fields for that period (`Edit Booking Period` — Current Configuration, Date `DatePickerDialog` + independent ON/OFF time slot chips, Main Space Offer Price, plus **two separated add-on sections**: **`ADDITIONAL EVENT SPACES`** and **`FACILITIES & SERVICES`**). Each attached or newly proposed add-on bundles its own **Time slots + Amount** modules with **`Reject` / `Undo Reject`** (Owner) or **`Remove` / `Undo Remove`** (Customer), and each section includes a bottom **`Add Additional Event Space`** or **`Add Facility / Service`** button (available to both Owner and Customer) opening the uniform 2-column **`NegotiationAddOnSelectionScreen`** (exact 35% item list / 65% `Details` | `Pricing` picker reused from Bid Creation).
    - Opened via **`✎`** on a specific Change Card: renders **strictly the single section matching that changed item** with a focused title (`Edit Schedule`, `Edit Main Space Price`, `Edit [Item] — Time`, `Edit [Item] — Price`, `Edit [Item] — Add`, `Edit [Item]` for Add-On Removal counter, or `Edit Period Terms` for Period Removal counter), plus an inline add-on alignment notice if a focused Schedule edit clips any attached add-on.
    - `Cancel` | **`Save Edit`** stays **strictly greyed out / disabled** until an actual change is made to the visible section(s).
  - **Collapsible Supporting Information (`CollapsibleSupportingInfoCard`)**: Collapsed by default (`INTENDED USE (SUPPORTING INFO)` + activity preview + expand/collapse chevron); expanding reveals planned use description, expected attendees, setup/equipment notes, and read-only additional question answers.
  - **Itemized Price Breakdown / Ledger (`ProposalPriceLedgerCard`)**: Directly below Supporting Info, itemizing every active period's Main Space price and each attached/proposed Additional Event Space, Facility, and Service contributing to the **Current Total Offer** (plus **Proposed Total (with edits)** when price adjustments or new add-ons are pending or staged).
  - **Contact Information Section (`ContactInformationSharingCard`)**: Available to **both Owner and Customer** with an **`Enable Contact Information` toggle**, live mutual sharing status pill, editable personal contact details, and—once enabled by both parties—counterparty contact details with 1/3-width text-only **`Call`**, **`Message`**, and **`Email`** actions.
  - **Bottom Primary Action Gating (`Accept Terms` vs. `Send Proposal` vs. `Back to Edit` | `Final Review`)**: `Reject Bid` (Owner) / `Cancel Bid` (Customer) paired with **`Accept Terms`** — which stays **disabled (greyed out)** until ALL incoming alterations (Version #2+) or ALL initial period proposals (Version #1) are explicitly accepted — and automatically morphs into **`Send Proposal`** whenever any edit, addition, removal, or partial rejection is staged (or full-width **`Reject Entire Bid`** if all Version #1 periods are rejected). Once terms are agreed (`TERMS_AGREED`), Owner sees paired **`Back to Edit`** (cleanly reopens negotiation & logs it) | **`Final Review`** buttons; consistent `"Bid"` terminology is used throughout.

### Flow 4.3: Per-Block & Proposal-Level Grouped Immutable Negotiation History
- **Perspective**: Owner / Seller OR Customer
- **Location**: Negotiation History (`BlockHistoryScreen`)
- **Pathway**: `ProposalReviewScreen` ➔ Tap top-right `History` icon on any period card (or header `History` icon) ➔ `BlockHistoryScreen` grouping events into immutable **Round Cards** by `(versionNumber, actor)`:
  - Displays viewer-relative **`You`** vs. **Customer Name (or `Customer #ID`)** in Owner View, and **`You`** vs. **Owner Name** in Customer View, alongside version badge (`v1`, `v2`, ...) and timestamp.
  - Strictly orders sections inside every Round Card: **`REJECTED`** (if present) ➔ **`ACCEPTED`** (if present) ➔ **`ALTERED`** (`Proposed ➔ Altered`, if present), omitting empty sections (with `SUBMITTED` and `STATUS` sections for initial submissions and lifecycle milestones), preserving complete history even for removed blocks.

### Flow 4.4: Final Review Read-Only Accuracy Check
- **Perspective**: Owner / Seller & Customer
- **Location**: Final Review (`FinalReviewScreen`)
- **Pathway**: `ProposalReviewScreen` ➔ Tap `Final Review` (Owner when `TERMS_AGREED`) OR `Open Final Review & Confirm` (Customer when agreement invitation is active) ➔ Strictly read-only verification of `Version #N`, intended use, every agreed booking period (with bolder Date/Time/Price and read-only attached add-ons), read-only additional question answers, total agreed rate, Two-Way Mutual Agreement confirmation notice, and read-only Contact Information status before gate execution. Bottom bar pairs a **`Back`** button alongside **`Send Agreement Invitation`** (Owner) or **`Agree & Confirm`** (Customer) so users can return cleanly before committing.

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
- **Pathway**: Owner Shell (`Roles` tab, sub-tab `Roles`) ➔ Search roles scoped strictly to **role name** ➔ Toggle any role **Active/Inactive** directly via the card header `Switch` (dimmed card when inactive + Undo `Snackbar`) ➔ Tap a role card or `View` to open **`RoleDetailScreen`** (3-tab info page: **`Overview`** [Role Overview with Active/Inactive toggle & 3 summary tags + grouped Permissions Breakdown], **`People (N)`** [Assigned Team Accounts linked to each member's info page], and **`History (N)`** [complete audit timeline showing both role-definition/assignment changes and operational actions performed by assigned team members, with collapsible Search, Date Range `From`–`To`, Activity Source, Permission Areas, and Specific Permissions highlight-only filters], plus a full-width `Edit Role` bottom button) ➔ Or tap **`+` + Role** FAB / `Edit` ➔ `RoleCreateEditScreen` ➔ Enter name/description, configure permissions in **Basic** (section-level ordinary toggles) or **Advanced** (granular child checkboxes with automatic View-dependency completeness across Event Spaces [no Delete], Date Management, Bid Management, Confirmed Bookings, and Role Administration), preserving selections when switching modes ➔ Tap `Create Role` / `Save Role` (enabled only once a change has been made).
- **Card Tags & Actions**: Strictly 3 tags only on each role card (`Basic` / `Advanced`, `X assigned`, `Y permissions`) and 1/3-width text-only `View` | `Edit` | `Delete` buttons.
- **Safeguards**: Editing an assigned role displays an impacted-people warning banner before saving and syncs snapshots (including multi-role assignments); deleting a role is blocked if any team members remain assigned to it until reassigned or their accounts are deleted.

### Flow 6.2: Manual Team Accounts & Access Assignment
- **Perspective**: Owner / Seller
- **Location**: Owner Shell — `Roles` Bottom Tab (`RoleManagementScreen`, Tab 2: `People`), Read-Only Info Page (`PersonDetailScreen`), & Full-Page Person Editor (`PersonCreateEditScreen`)
- **Pathway**: Owner Shell (`Roles` tab, sub-tab `People`, displaying protected non-removable `Account Owner (You)` card) ➔ Search accounts scoped strictly to **person name**, **role name**, or **email** ➔ Toggle any team member account **Active/Disabled** directly via the card header `Switch` (dimmed card when disabled + Undo `Snackbar`) ➔ Tap a member card or `View` to open **`PersonDetailScreen`** (2-tab info page: **`Permissions`** [Account Information with Active/Disabled toggle, Assigned Roles linked to each role's info page + Effective Permissions breakdown, and Event Spaces Access `+X`] and **`History (N)`** [all actions performed by this team member with collapsible Search, Date Range `From`–`To`, Permission Areas, and Specific Permissions highlight-only filters], plus a full-width `Edit Team Member` bottom button) ➔ Or tap **`+` + Person** FAB / `Edit` ➔ `PersonCreateEditScreen` (full dedicated page; accounts are manually provisioned with credentials — **no access request or invitation flow**) ➔ Fill **Person Information** (`Full Name`, `Email Address`, `Contact Number`, and `Password` with visibility toggle — stored as a SHA-256 hash; optional when editing to keep existing password) ➔ Choose **Role** via the **`Predefined`** / **`Custom`** tabs:
  - **`Predefined` Tab**: Displays all saved reusable roles directly below in **checkbox format** for single or multi-role assignment (showing an `Inactive` pill next to deactivated roles).
  - **`Custom` Tab**: Displays a **collapsible** inline Custom Role Configuration builder (reusing the exact permission cards from `RoleCreateEditScreen`) with `Custom Role Name`, optional `Description`, an **`Enable Advanced`** toggle switch (OFF = Basic section toggles; ON = granular Advanced permissions across Event Spaces, Date & Schedule Management, Bid Management, Confirmed Bookings & Payouts, and Role Management), automatically saving and assigning the custom role on submit.
  ➔ Open **Event Spaces Access Dropdown** (`ExposedDropdownMenuBox`) to check event spaces, displaying a compact **`+X`** count badge (`X` = number of chosen spaces, no `"All Event Spaces"` tag) ➔ Tap `Add Member` / `Save Changes` (1/2-width text-only bottom bar paired with `Cancel`; enabled only once a change has been made).
- **Card Actions & Account Removal**: 1/3-width text-only `View` | `Edit` | `Delete` buttons; `Delete` opens a confirmation dialog and permanently deletes the team member account from the database.
- **Owner Identity Sync**: The protected Account Owner card on `People` syncs live with the Owner's saved Display/Business Name and Private Email from Feature 7.

---

## Feature 7: Owner & Customer Profiles (Owner / Seller & Customer)
*Category: Persistent host and customer identity management with strict separation between public trust details and private contact information.*

### Flow 7.1: Manage Profile & Venue Management Switch (Profile Tab) + Role-Scoped Settings Tab
- **Perspective**: Customer AND Owner / Seller (Venue Management); Team Member uses `Profile` for account overview, Appearance, and Sign Out
- **Location**: Customer Shell & Owner Shell — `Profile` Bottom Tab (`ProfileTabScreen`) & `Settings` Bottom Tab (`SettingsScreen`, hidden for Team Member sessions)
- **Pathway**: Tap `Profile` bottom tab ➔ View public identity card (Avatar/initials, Display/Business Name, City, Member/Hosting Since, Bio, auto-computed Owner Trust Stats), **`VENUE MANAGEMENT`** role card, and `PRIVATE CONTACT INFORMATION` card (Email & Phone with privacy lock note). Tap **`Settings`** bottom tab on Customer View or Owner / Seller View (Account Owner only) to open the role-scoped `SettingsScreen`.
- **Venue Management Role Toggle & Switching**:
  - *Customer View (`Profile` tab)*: Provides an **`Enable Venue Management`** `Switch` toggle (persisted in Room, OFF by default for occasional hosts). When toggled ON, reveals a full-width icon+words **`Switch to Venue Management`** button (`AnimatedVisibility`) that enters the Owner / Venue Management Shell (`Venues`, `Bookings`, `Roles`, `Profile`, `Settings`).
  - *Owner / Seller View (`Profile` tab)*: Displays the active toggle (`Venue Management Active` — turning OFF disables Venue Management and returns to Customer View ➔ `Profile`) plus a full-width icon+words **`Switch to Customer View`** button returning to Customer View ➔ `Explore`.
- **Profile Actions**:
  - *Owner*: 1/2-width text-only `Edit Profile` | `Public Preview` buttons.
  - *Customer*: Full-width icon+words `Edit Profile` button.

### Flow 7.2: Edit Profile Information
- **Perspective**: Owner / Seller AND Customer
- **Location**: Dedicated Full-Page Editor (`ProfileEditScreen`)
- **Pathway**: `ProfileTabScreen` ➔ Tap `Edit Profile` ➔ `ProfileEditScreen` ➔ Choose/change profile photo via zero-permission Android Photo Picker (`PickVisualMedia`), edit Display/Business Name, Primary City, Short Bio, and Private Email/Phone ➔ Tap `Save Changes` (1/2-width text-only bottom bar paired with `Cancel`, enabled only once a change has been made) ➔ Saved to Room DB ➔ Return to `ProfileTabScreen` with confirmation `Snackbar`.

### Flow 7.3: View Public Owner Profile (Read-Only Host Info Page)
- **Perspective**: Customer (from `CustomerSpaceDetailScreen`) AND Owner / Seller (`Public Preview` from `ProfileTabScreen`)
- **Location**: Read-Only Owner Public Profile (`OwnerPublicProfileScreen`)
- **Pathway**:
  - *Customer*: `CustomerSpaceDetailScreen` ➔ Tap **`HOSTED BY`** card ➔ `OwnerPublicProfileScreen` displaying Owner Avatar/initials, Owner/Business Name, City, Hosting Since, About the Host bio, auto-computed Trust Stats (`Active Venues`, `Completed Bookings`), privacy reminder (strictly omitting private email & phone), and tappable cards for all of the Owner's Active Venues.
  - *Owner*: `ProfileTabScreen` ➔ Tap `Public Preview` ➔ Identical read-only `OwnerPublicProfileScreen` with a preview banner showing exactly what customers see.

---

## Feature 8: VenueBay Authentication & Active Session (Customer, Owner / Seller & Team Member)
*Category: Separate Login and Sign Up entry flows with role-specific tabs, active session persistence, Team Member workspace scoping, and Sign Out.*

### Flow 8.1: Login (3 Single-Select Account Tabs + VenueBay Logo + Owner ID)
- **Perspective**: Customer, Owner / Seller, OR Team Member
- **Location**: Dedicated Full-Page `Login` Screen (`AuthLoginScreen`)
- **Pathway**: Launch VenueBay (when signed out) ➔ Displays custom **VenueBay** logo mark and selects strictly **one** tab: **`Customer`** | **`Owner`** | **`Team Member`** ➔ Enter Email Address and Password (plus **`Owner ID`**, e.g. `VB-1042`, when **`Team Member`** is selected; or use the per-tab demo credential quick-fill helper) ➔ Tap **`Log In`** ➔ Verified against salted PBKDF2 hashes in Room DB (enforces matching Owner ID and blocks `DISABLED` Team Member accounts) ➔ Persists `AuthSessionEntity` and routes into `CustomerShell` (`Explore`) for Customer or `OwnerShell` (`Venues`) for Owner / Team Member.

### Flow 8.2: Sign Up (2 Single-Select Account Tabs — Customer & Owner Only)
- **Perspective**: Customer OR Owner / Seller (strictly NO Team Member self-registration)
- **Location**: Dedicated Full-Page `Sign Up` Screen (`AuthSignUpScreen`)
- **Pathway**: From `Login`, tap **`Sign Up`** ➔ Displays custom **VenueBay** logo mark and selects strictly **one** tab: **`Customer`** | **`Owner`** ➔ Fill required profile & credential details (Full Name or Owner/Business Name, Email Address, Phone Number, **`Location / City *`** required for Owner / **`Location / City (Optional)`** for Customer, Password + Confirm Password — `Host Type` removed app-wide) ➔ Tap **`Create Account`** ➔ Auto-generates an **`Owner ID`** (e.g. `VB-XXXX`) for Owner accounts, saves salted PBKDF2 credentials & active session ➔ Routes directly into `CustomerShell` (`Explore`) or `OwnerShell` (`Venues`).

### Flow 8.3: Sign Out, Owner ID Sharing & Role/History Upgrades (Entry 035 & Entry 036 Summary)
- **VenueBay Logo & Branding**: Custom **VenueBay** brand logo displayed on **`Login`**, **`Sign Up`**, the top app bar in both **Customer View** and **Owner / Seller View**, and the Android adaptive launcher icon.
- **Owner ID Sharing**: Auto-generated **`Owner ID`** displayed with a one-tap **Copy** button on **Owner / Seller View ➔ `Profile`** and inside the protected Account Owner card on **Owner / Seller View ➔ `Roles` ➔ `People`**, and automatically stamped onto newly created Team Member accounts.
- **Sign Out & Live Team Member Revocation**: Available at the bottom of `Profile` (`ProfileTabScreen`) on both Customer View and Owner / Team Member View with a confirmation dialog, returning cleanly to `Login`. Active Team Member sessions are also continuously monitored and automatically force-signed-out back to `Login` with a dismissible notice banner if the account is disabled or deleted.
- **Owner / Seller View ➔ `Role Details` ➔ `People` tab & `Assign People`**: Includes a name-only Search bar, a per-role Disable toggle on each assigned person card, a single full-width `Delete` button on the last row of each card, and a `+` + Person FAB opening `AssignPeopleToRoleScreen` (`Select All` / **`Reset`** + individual checkboxes).
- **Owner / Seller View ➔ `Role Details` ➔ `History` & `Person Details` ➔ `History` ➔ `Filter History` (Option B Scoped Checkbox Rows)**: All history filters live inside `FilterHistoryScreen` with `From` / `To` `DatePickerDialog` fields and **scoped collapsible dropdown sections** showing **only** sections that have at least one permission enabled on that Role/Person or present in their historical logs (hiding unused sections completely). Inside each shown dropdown, every applicable permission renders on its own **full-width Checkbox row** (with `Select All` / **`Reset`** per section and a subtle `"From past activity"` label for historical-only items).

### Flow 8.4: Live Role Permission Enforcement, Team Member `Profile` Cleanup, Unified Bordered `Specifications` Table & Option A GPS Location Tagging (Entry 037)
- **Live Role Permission Enforcement (Owner / Seller View — All Tabs & Screens)**:
  - **Bottom Navigation Tabs**: Any top-level Owner tab with zero granted permissions is completely hidden (e.g., Devon Brooks no longer sees `Roles`, and any Team Member without `ES_VIEW` or `BM_VIEW`/`CB_VIEW` automatically lands on their first permitted tab).
  - **Action-Level & Partial Enforcement**: Unauthorized action buttons, FABs, and switches (`+ Venue`, `Edit`, `Schedule`, Active/Disabled switches, Facility/Service add/alter/delete/toggle controls, `Save Day Configuration`, `Reset`, window edits, slot toggles, negotiation actions, `Cancel Reservation`, `Assign People`, and Role/Person create/edit/delete controls) are removed cleanly, and partially restricted inputs on **Date Management** are disabled. Inside **`Create / Edit Event Space`** and **`Create / Edit Facility / Service`**, optional sections (`Additional Questions`, `Additional Event Spaces`, `Facilities & Services`) are hidden when unpermitted, and Facility vs. Service category controls lock to the permitted category when only one is granted. Owner **Bookings** is strictly filtered by space scope (`accessibleSpaceIds`) and `BM_VIEW` / `CB_VIEW`.
  - **Team Member `Profile` Tab**: Completely hides `OWNER PROFILE` (`Edit Profile`, `Public Preview`, `Owner ID`, Owner stats), `VENUE MANAGEMENT`, and Owner's `PRIVATE CONTACT INFORMATION`, displaying strictly the Team Member's own **Team Member Account** card (roles, space scope, active permission badges, own email/phone), compact **`APPEARANCE`** theme selector, and **Sign Out**.
- **Unified Bordered 2-Column `Specifications` Table**:
  - **Customer View ➔ Event Space Details (`SPECIFICATIONS`)** and **Owner / Seller View ➔ Event Space Details (`3. SPECIFICATIONS`)** combine `Space Type`, `Guest Capacity`, and all custom specifications into a single bordered 2-column table (`SpecificationsTable`) with horizontal row borders and a full-height vertical column divider separating Label | Value (also applied to **Owner / Seller View ➔ Facility / Service Details**).
- **Option A GPS Location Tagging & Conditional `View Location` (Google Maps)**:
  - **Owner / Seller View ➔ Create / Edit Event Space (Step 2: `LOCATION`)**: Adds **`Use Current Location`** (foreground location runtime permission via `LocationManager` + optional reverse-geocoded address fill), **`Tag Typed Address`** (Android `Geocoder`), **`Preview in Maps`**, and **`Remove GPS Tag`**, persisted to Room DB v21 (`EventSpaceEntity.latitude` / `longitude`).
  - **Customer View ➔ Event Space Details (`LOCATION`)** & **Owner / Seller View ➔ Event Space Details (`4. LOCATION`)**: Displays a full-width **`View Location`** button row directly below the address that launches Google Maps (with browser HTTPS fallback) **strictly when GPS coordinates are tagged** (omitted completely when untagged). Demo venues *Grand Oak Ballroom* and *Sunset Garden Courtyard* are GPS-tagged; *Downtown Creative Loft* is untagged.

---

## Feature 9: Role-Scoped App Settings & Preferences (Customer, Owner / Seller & Team Member)
*Category: Non-redundant device appearance, role-scoped defaults wired strictly to real existing VenueBay features, and account password security.*

### Flow 9.1: Customer Settings (`SettingsScreen`, Customer View)
- **Perspective**: Customer
- **Location**: Customer Shell — `Settings` Bottom Tab (`SettingsScreen`)
- **Pathway**: Customer Shell ➔ Tap **`Settings`** bottom tab ➔ Configure:
  - **`APPEARANCE`**: Live App Theme (`System Default` | `Light` | `Dark`) applied immediately across the entire app via `VenueOpsTheme`.
  - **`DISCOVERY PREFERENCES`**: Default **`Explore`** Sort Order (`Recommended`, `Price: Low to High`, `Price: High to Low`, `Capacity: High to Low`) persisted in `SharedPreferences` and applied live to `CustomerMarketplaceScreen` and `Clear All` resets.
  - **`BIDDING PRIVACY`**: **`Auto-Enable Contact Sharing`** toggle that pre-enables `Enable Contact Information` on newly created bids in `Place a Bid` (`BidSubmissionScreen`).
  - **`ACCOUNT SECURITY`**: **`Change Password`** dialog verifying the current password against the Customer's salted PBKDF2 hash and saving a new PBKDF2 hash to Room DB.

### Flow 9.2: Owner Settings (`SettingsScreen`, Owner / Seller View — Account Owner Only)
- **Perspective**: Owner / Seller (Account Owner only)
- **Location**: Owner Shell — `Settings` Bottom Tab (`SettingsScreen`)
- **Pathway**: Owner Shell ➔ Tap **`Settings`** bottom tab ➔ Configure:
  - **`APPEARANCE`**: Live App Theme (`System Default` | `Light` | `Dark`).
  - **`NEW EVENT SPACE DEFAULTS`**: Default Currency (`USD` / `EUR` / `GBP` / `CAD` / `AUD`), Default Slot Duration (`30 min` / `60 min` / `90 min` / `2 hours` / `4 hours`), and Default Pricing Mode (`Bidding Open` | `Fixed Rate`) — automatically pre-filled whenever opening **Create Event Space** without altering existing venues.
  - **`NEGOTIATION PRIVACY`**: **`Auto-Enable Contact Sharing`** toggle that pre-enables the Owner's side of contact sharing (`ownerContactSharingEnabled`) on newly submitted bids.
  - **`ACCOUNT SECURITY`**: **`Change Password`** dialog verifying the current password against the Owner's salted PBKDF2 hash and updating Room DB.

### Flow 9.3: Team Member Appearance (Option B — No `Settings` Bottom Tab)
- **Perspective**: Team Member
- **Location**: Owner Shell (Team Member Session) — `Profile` Bottom Tab (`ProfileTabScreen`)
- **Pathway**: When signed in as a Team Member, the **`Settings`** bottom tab is hidden completely (`OwnerTab.SETTINGS` omitted from `ownerDestinations`). A compact **`APPEARANCE`** card (`System Default` | `Light` | `Dark`) is placed directly inside **Owner / Seller View ➔ `Profile`** below the `TEAM MEMBER ACCOUNT` card.




