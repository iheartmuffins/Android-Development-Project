# Flows Review

This document contains the user's reviews, feedback, and notes regarding the flows across all features. Any additions, adjustments, or feedback on specific flows are recorded here.

---

## Status Overview
- **Current Active Feature**: Feature 6: Role Management & Team Access (Owner / Seller)
- **Implementation Status**: **ALL 6 FEATURES (Features 1–6) COMPLETED & VERIFIED** — Full End-to-End Working Prototype Ready for Review & Demo.
- **Ready for Review**: Feature 6 (`RoleManagementScreen` with `Roles` and `People` tabs, `RoleCreateEditScreen` Basic/Advanced permission builder, inline custom role creation, venue scope assignment, and TopAppBar Team & Roles button on `ProviderSpacesScreen`) completes the full 6-feature prototype.

### Round 2 Design Architecture Playbook Notes (Applied to Feature 1)
- **Kept / Adapted**:
  - Emerald/Amber/Slate semantic color system (`Color.kt` / `Theme.kt`) with layered Light/Dark surfaces.
  - Pattern 2 Two-Column Inline Builder + Confirmed List for Custom Specifications and Operating Windows (`EventSpaceCreateEditScreen`).
  - Pattern 8 Read-Only Native Material 3 `TimePicker` and `DatePickerDialog` modals + `AnimatedVisibility` on Bidding and Platform Payments sections (`EventSpaceCreateEditScreen`).
  - Pattern 4 & 10 Card Hygiene (`1.dp` `outlineVariant` borders, dimmed disabled opacity, single-line title truncation + dedicated status/mode badge row, TopAppBar `?` help dialogs) while strictly keeping VenueOps's 3-tier button rule and **no Delete button**.
- **Dropped (Bloat / Out of Scope)**: Pattern 5 (social engagement/reviews), Pattern 6 (comment edit bubble), Pattern 3's 2-page split + scroll-to-bottom gating, and Pattern 4's Delete button on spaces.
- **Deferred to Upcoming Features**: Pattern 1 (`HorizontalPager` carousels) for Features 2/4, Pattern 7 (Customer↔Owner pill + 4-tab `NavigationBar` + sticky Customer search header) for Feature 3, Pattern 9 (State-Morphing Proposal/Gate headers) for Features 4/5.

---

## Feature 1: Event Spaces Management (Owner / Seller)

### Owner-Side Review Items (Round 1):

1. **Button Labelling Uniformity Rule (Owner UI)**:
   - *Very small / compact buttons* (e.g., TopAppBar icon actions): **Icon only**.
   - *1/3 or 1/2 width buttons* (side-by-side buttons in a row): **Words only** (no icon).
   - *Full-width row buttons*: **Icon + descriptive words**.

2. **Flow 1.1 (Browse Spaces — Owner View on `ProviderSpacesScreen`)**:
   - **Remove Search & Filtering from Owner View**: Remove the search bar and `All / Active / Disabled` filter chips from `ProviderSpacesScreen`.
   - **One Cover Picture per Space**: Display **1 picture** on each space card showing what the space looks like.
   - **Disable Control as Toggle**: Replace the `Disable / Re-enable` button with a simple **Toggle (`Switch`)**.
   - **Card Navigation Actions**: Needs confirmation between direct **`View` / `Edit` (/ `Schedule`)** buttons on the card vs. a **`Manage`** button opening a sub-page with **`View`**, **`Edit`**, and **`Schedule`**.

3. **Flow 1.2 (Standard Event Space Creation — Owner View on `EventSpaceCreateEditScreen`)**:
   - Add **1 cover picture** selection for the event space.
   - Enforce the 3-tier button labelling rule on the bottom action bar (`Cancel` / `Create Event Space` or `Save Changes`).

4. **Flow 1.3 (View Event Space Details — Owner View on `EventSpaceDetailScreen`)**:
   - Details page must be a **view-only version** mirroring the exact sections and fields provided when creating the event space (`EventSpaceCreateEditScreen`), including the 1 cover picture.

5. **Flow 1.4 (Edit Event Space Configuration — Owner View on `EventSpaceCreateEditScreen`)**:
   - Accessible from the space card / management options as well as from `EventSpaceDetailScreen`.

6. **Flow 1.5 (Disable / Re-enable Event Space — Owner View)**:
   - Handled via a simple **Toggle (`Switch`)**. *(Needs confirmation: immediate toggle with Undo Snackbar vs. confirmation dialog).*

---

## Feature 3 Confirmed Scope Decisions
- **Slot Selection UI**: Tappable generated continuous slot chips on `BidSubmissionScreen` (disabled/held slots dimmed and unselectable).
- **Multi-Date Rule**: Repeatable booking periods with **one continuous period per date** for first release.
- **Below-Minimum Rule**: Any period below its private minimum (`min × slots`) auto-rejects the **entire proposal** after 2 minutes with strictly `"Your bid has been rejected."`
- **Deferred (Anti-Bloat)**: Linked Additional Event Spaces, Account-Level Facilities/Services Catalogue, Provider-Defined Custom Questions (Open/Fixed builder), and 4-tab bottom `NavigationBar`.
- **Added**: Lightweight `CustomerBidsScreen` ("My Bids") so customers can view submitted proposals and 2-minute auto-rejection status immediately.

---

## Cross-App Navigation & Header Review (Owner & Customer Views)
- **User Review Feedback**:
  - Remove crowded top-bar feature icons (Roles shield, Bookings calendar, Bids gavel, Help `?`, Space count pill) and keep **no account icon** in the top bar.
  - Top bar on top-level views should display strictly the app name (`VenueOps`) on the left and the mode switcher pill on the right.
  - Move top-level destinations into a persistent bottom navigation bar (adaptive rail on wide screens), including an unpopulated `Settings` tab reserved for later:
    - **Owner / Seller View**: `Venues` (`ProviderSpacesScreen`), `Bids` (`OwnerBidsListScreen`), `Orders` (`BookingsListScreen`), `Roles` (`RoleManagementScreen`), `Settings` (unpopulated).
    - **Customer View (Pattern Propagated)**: `Explore` (`CustomerMarketplaceScreen`), `Bids` (`CustomerBidsScreen`), `Orders` (`BookingsListScreen`), `Settings` (unpopulated).
- **Workflow Preference Confirmed**: When the user gives design pattern instructions and says proceed, implement all steps at once, propagate the pattern to all other applicable screens, and report every place applied.
- **Composite Creation FAB Pattern**: Replace inline creation buttons on `RoleManagementScreen` (`Roles` and `People` sub-tabs) with a contextual Floating Action Button pairing **`+` + entity icon**, and apply the same `+` + entity icon pattern to the `Venues` FAB (`+` + Venue, `+` + Role, `+` + Person).
- **Feature 6 Editor Review (Owner / Seller View)**:
  - **Approved**: `RoleCreateEditScreen` ("Create Reusable Role" full page with Full Name / Role Name, Basic & Advanced options) is approved as-is.
  - **People Editor Redesign (`PersonCreateEditScreen`)**:
    - Convert People creation/editing from a bottom sheet (`InviteOrEditPersonBottomSheet`) into a **full dedicated page** matching `RoleCreateEditScreen` and `EventSpaceCreateEditScreen`.
    - Provide separate **Full Name**, **Email Address**, **Contact Number**, and **Password** fields.
    - Role section uses **`Predefined`** and **`Custom`** tabs:
      - `Predefined` shows all saved roles directly below in **checkbox format**.
      - `Custom` shows a **collapsible** inline role builder taken from `RoleCreateEditScreen` with an **`Enable Advanced`** toggle switch (Basic section switches when OFF; granular Advanced sections for Event Spaces, Schedule Management, Bid Management, Confirmed Bookings & Payouts, and Role Management when ON).
    - Event Spaces section replaces the `"All Event Spaces"` tag with a clean **`+X`** count badge (`X` = number of chosen event spaces).
- **Prototype Preview Population**: Populate realistic initial sample records across the **Bids**, **Orders**, and **Roles / People** pages on launch when empty so the visual design and workflows can be evaluated directly.
- **Event Space Create/Edit Redesign & Pattern Propagation (Owner / Seller & Customer Views)**:
  - **Multi-Photo Gallery**: Allow adding more than one picture per event space (zero-permission multi-photo picker) and browse via a swipeable carousel; propagated to Owner `EventSpaceDetailScreen` and Customer `CustomerSpaceDetailScreen`.
  - **Separated Step 1 Sections**: Split `Event Space Details` (Name + Pictures + Description), `Event Tags`, and `Specifications` into their own standalone cards (mirrored on Owner `EventSpaceDetailScreen`).
  - **Editable Custom Specifications Carousel**: Added custom specifications render inside a single-item left/right carousel displaying openly editable `Specification Name` and `Details` text fields directly inside each slide.
  - **3-Step Multi-Page Wizard (Both Create & Edit)**: Top step navigation (`Step 1: Details`, `Step 2: Schedule` [Location + Operating Availability & Time Slots + Unavailable Dates], `Step 3: Bidding` [Bidding & Platform Payments + Additional Info]).
  - **Dirty-Only Save Activation**: `Save Changes` / `Create` actions stay disabled until something has changed; propagated to `RoleCreateEditScreen` and `PersonCreateEditScreen` as well.
- **Roles & People Tab Redesign (Owner / Seller View — `RoleManagementScreen`)**:
  - **Role Cards**: Add an Active/Inactive `Switch` toggle on each role card (dimmed when inactive + Undo `Snackbar`) and restrict card tags strictly to **3 tags**: `Basic`/`Advanced`, number of people assigned, and number of permissions (no extra section-breakdown badges).
  - **Manual Accounts (No Invitations/Requests)**: Remove all invitation / access-request statuses and the `"Accept Invite (Mark Active)"` button; accounts are manually created directly as `Active`.
  - **Account Enable/Disable Toggle & Permanent Delete**: Add an Active/Disabled `Switch` toggle on each team member card (dimmed when disabled + Undo `Snackbar`) and replace `Revoke` with permanent **`Delete`** (confirm dialog + full Room DB deletion).
  - **Scoped Search Bars**: Add a search bar on the `Roles` sub-tab scoped strictly to **role name**, and a search bar on the `People` sub-tab scoped strictly to **person name**, **role name**, and **email**.
  - **Read-Only Info Pages (Pattern Propagated Across Roles & People)**: Add a dedicated read-only **`RoleDetailScreen`** accessible from Role cards (`View` or tapping the card) displaying overview, active toggle, full grouped permissions breakdown, and assigned team accounts, and propagate the identical read-only detail pattern to **`PersonDetailScreen`** on the `People` tab (`View` | `Edit` | `Delete`).
- **Venue Bid Summary Cards, Time Slot Tabs & Contact Information Sharing (Owner / Seller & Customer Views)**:
  - **Venue Bid Summary Cards (`BidSummaryCard`)**: Every venue bid card displays strictly the **venue main/first picture**, **venue name**, **bidder name**, compact status badge, **date & total number of hours**, and **total price** — applied uniformly across Owner `Bids`, Customer `Bids`, Owner `Slot Proposals`, and propagated to Owner & Customer `Orders`.
  - **Time Slot Tabs (Highlight-Only & Filtered)**: Remove the checkmark icon from selected time slot chips (highlight only so chip widths stay stable), and hide time slots with accepted bids (`TERMS_AGREED`, `ACCEPTED_AWAITING_PAYMENT`, `ACCEPTED_AWAITING_AGREEMENT`, `PAID`, `RESERVED`), closed/disabled slots, same-day/past slots, and dates already used by another period in the same bid — applied to Proposed Alteration (`ProposalReviewScreen`) and propagated to Customer `BidSubmissionScreen`.
  - **Enable Contact Information Section & Toggle (Owner & Customer)**: Add a dedicated `CONTACT INFORMATION` section with an `Enable Contact Information` toggle on `ProposalReviewScreen` for **both Owner and Customer** (propagated to Customer `BidSubmissionScreen`, read-only `FinalReviewScreen`, and `BookingSnapshotScreen`), allowing parties to edit their own contact details and speak directly (`Call` | `Message` | `Email`) using personal contact details once both parties enable sharing.
- **Unified Bookings Tab (Multi-Select Checkbox Filters) & Owner/Customer Profiles (Option A Navigation)**:
  - **Fuse `Bids` + `Orders` into a single `Bookings` Tab (Owner & Customer Views)**: Deduplicate records so each booking appears once (showing the confirmed booking once confirmed, or the bid record while active/closed), route taps smartly (`ProposalReviewScreen` vs. `BookingSnapshotScreen`), and provide **6 multi-select checkbox-style filter chips** (`Needs Action`, `Negotiating`, `Paid`, `Reserved`, `Completed`, `Closed`) plus a quick `Clear` chip instead of single-select radio buttons.
  - **Option A Bottom Navigation (Profile absorbs Settings)**: Owner View has 4 tabs (`Venues`, `Bookings`, `Roles`, `Profile`); Customer View has 3 tabs (`Explore`, `Bookings`, `Profile`). The `Profile` tab houses the user's Profile plus a reserved unpopulated `Settings` section below.
  - **Owner Profile & Propagated Customer Profile**: Persist Owner & Customer profiles in Room (`UserProfileEntity`) with a strict public-vs-private split (public: Photo/Logo, Display/Business Name, Host Type, Bio, City, Hosting Since, auto-computed Active Venues & Completed Bookings stats; private: Direct Email & Phone kept off public profiles and synced to bid defaults, contact sharing, and `RoleManagementScreen`'s Account Owner card). Add a tappable `"Hosted By"` card on Customer `Venue Details` opening a dedicated read-only `OwnerPublicProfileScreen` (also previewable by the Owner via `Public Preview`).
- **Customer-First Shell, Profile Venue Management Toggle & Upgraded Customer Explore Search/Filter**:
  - **Customer-First Launch & Clean Top Bar**: Launch the app directly into **Customer View ➔ `Explore`** (`CustomerShell`). Remove the clickable `Owner`/`Customer` pill from `VenuePrimaryTopBar` (show strictly `VenueOps`, plus a subtle non-interactive `"Venue Management"` badge when inside Owner / Venue Management mode).
  - **Occasional Venue Management Role Toggle in `Profile` Tab**: Persist `isVenueManagementEnabled` in Room (`UserProfileEntity`, OFF by default). On **Customer View ➔ `Profile`**, show an `Enable Venue Management` toggle switch that reveals a full-width `Switch to Venue Management` button when enabled. On **Owner / Seller View ➔ `Profile`**, show the toggle (turning OFF disables Venue Management and returns to Customer View) plus a full-width `Switch to Customer View` button.
  - **Homepage Multi-Select Checkbox Tabs & Rebuilt `Filter Event Spaces` (`CustomerMarketplaceScreen` & `CustomerMarketplaceFilterScreen`)**:
    - Place multi-select checkbox-format filter tabs (**Event Tags** + **Space Attributes & Specifications**, with a quick `Clear` chip) directly below the search bar on **Customer View ➔ `Explore`** so tapping one or more filters immediately.
    - Rebuild **Filter Event Spaces** with: **Date & Time Slots** (side-by-side **`From Date`** | **`To Date`** native `DatePickerDialog` triggers + `From` | `To` `TimePicker` dialogs matching live open continuous bookable slots on at least one day in the date range), dedicated numeric rows for **Guest Capacity (`Min Guests` | `Max Guests`)** and **Price per Slot (`Min Price` | `Max Price`)** (removing preset chips), strictly 2 **Booking & Payment Options** (`Reservations` and `Direct Payments`), **Space Attributes & Specifications**, **Space Type**, and **Sort By**, with live match count on `Apply (N)`.
    - **Removed Address & Location from Filter Event Spaces**: Addresses, streets, districts, and cities are searched directly in the top Search Bar on **Customer View ➔ `Explore`**, avoiding duplication.
    - **Highlight-Only Multi-Select Tags (No Checkbox Box Icons — App-Wide Uniformity)**: Removed checkbox box icons (`CheckBox` / `CheckBoxOutlineBlank`) from all multi-select filter tags so selected tags cleanly light up (`primaryContainer` fill + `primary` border) without visual clutter across **Customer View ➔ `Explore`**, **Customer View ➔ `Filter Event Spaces`**, and propagated to **Owner / Seller & Customer View ➔ `Bookings`**.
  - **Bid Creation Independent Slot Toggling & Added Booking Periods Carousel (`BidSubmissionScreen` & `AlterPeriodBottomSheet`)**:
    - Replaced range-anchor slot selection with **independent ON/OFF slot toggling** (tap any slot freely, including disconnected slots like `08:00–09:00` and `18:00–19:00`, without auto-filling gaps or resetting on a 3rd tap); separated slots auto-group into clean continuous period blocks with proportional offer splitting, and the same independent ON/OFF toggle fix was propagated to **Proposal Review ➔ `Propose Period Alteration`**.
    - Moved **Added Booking Periods** out of Section 1 into its own standalone read-only section (`2. ADDED BOOKING PERIODS`) using the left/right swipeable carousel pattern (`HorizontalPager`, `1 / N` counter, arrows, dots, remove button, and overall bid total) strictly during **Bid Creation**, leaving **Bid Negotiations** stacked cards untouched.
    - **Approved & Implemented (Step 1 Questions Carousel, Space-Owned Facilities/Services with Strict Isolation & Reservations-Only v1)**:
      - **Additional Questions in Step 1 (Owner / Seller View ➔ Create / Edit Event Space)**: Moved from Step 3 to **Step 1** and split into two sections — **Create Question** (with a `+` button instead of `"Add"`, and Fixed-choice options stacked in single-column rows showing `RadioButton` for Single-select or `Checkbox` for Multi-select) and a standalone read-only **Added Questions Carousel** (`HorizontalPager` displaying 1 question at a time with left/right arrows and exit/remove `X`).
      - **Additional Event Spaces Dropdown (Owner / Seller View ➔ Create / Edit Event Space Step 3)**: Master `Enable Additional Event Spaces` toggle revealing an `ExposedDropdownMenuBox` dropdown where each dropdown item and each selected space card displays a **photo thumbnail + event space name** (strictly selecting already-configured spaces, no creation).
      - **Space-Owned Facilities & Services — Strict Isolation (Owner / Seller View ➔ Create / Edit Event Space Step 3 & Event Space Details)**: Removed the separate account-level `Catalogue` sub-tab from `Venues`. Facilities & Services are strictly owned by each Event Space (**Main Event Space A only — NEVER inherited or auto-filled from linked Additional Event Space B**). Both Create/Edit Step 3 and Event Space Details feature an `Enable Facilities & Services` toggle, item cards with **photo, name, Facility/Service badge, enable/disable toggle, View / Alter / Delete**, a dedicated read-only **Facility/Service Detail screen** for `View`, and a bottom **`Add Facility / Service`** button opening a dedicated configuration page.
      - **Reservations-Only v1 (Cut Direct Payments)**: Removed Direct/Platform Payments, payment/refund toggles, `Reservations`/`Direct Payments` filter chips, `Online Payment`/`Direct Agreement` badges, `Paid` filter chip, Payment Gate buttons, Stage 1/2 payouts, holding-cost refund math, and monetary unusability refund claims across Owner and Customer views — keeping Two-Way Mutual Agreement (`RESERVED`), Mark Completed, simple Cancel Reservation with reason note, Immutable Negotiation History, and Contact Sharing.
    - **Approved & Implemented (Customer Space Details 1/X Add-Ons Carousel & Bid Creation 2-Column Tabbed Add-On Selection)**:
      - **Customer Space Details (`CustomerSpaceDetailScreen`)**: Moved Optional Add-Ons directly **below `LOCATION`** and rendered all combined add-on spaces, facilities, and services in a swipeable `HorizontalPager` carousel with a **`1/X`** indicator (`X` = total add-on spaces + facilities + services).
      - **Customer Bid Creation (`BidSubmissionScreen` & `BidAddOnSelectionScreen`)**: Replaced the inline add-on selector with two separate sections (**`Additional Event Spaces`** and **`Additional Facilities & Services`**), each displaying either an empty state or tappable saved summary cards (**photo thumbnail, name, chosen subset times, total price, quick remove `X`**) and a bottom **`Add Additional Event Space`** / **`Add Facility / Service`** row button opening a dedicated **2-tab (`Details` | `Pricing & Bids`) 2-column selection page** where customers pick only available times linked from the main space's selected times, enter the **Total Amount**, and press **Save** to return directly to `Place a Bid`.

## Upcoming Features
- *All 7 core features of the VenueOps prototype (Event Spaces with Step 1 Additional Questions Carousel, Additional Event Spaces Dropdown & Space-Owned Facilities/Services, Date & Schedule Management, Customer Discovery & Bidding with Space Details 1/X Add-Ons Carousel & Dedicated 2-Column Tabbed Add-On Selection Pages, Reservations-Only Bid Negotiation & Confirmed Reservations, Role Management & Team Access, and Owner/Customer Profiles) are implemented under the Customer-first shell with optional Venue Management and ready for review.*
