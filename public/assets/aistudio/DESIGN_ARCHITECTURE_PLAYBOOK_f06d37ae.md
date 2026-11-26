# Shop Market — Design Architecture Playbook

This playbook captures the **high-level UI/UX design architecture** used across the **Shop Market** application. Rather than literal code or pixel specs, each pattern explains **when you face a given product/UX situation, what architecture to choose, why it works, and where it appears across Customer vs. Seller views**.

---

## 1. Multi-Option & Multi-Variant Selection: The Single-Card Carousel Architecture

### Situation / Problem
An item or entity needs to display **multiple selectable configurations or historical records** (for example: multiple currencies & unit prices, multiple delivery/pickup blocks, multiple configured discount rules, poll options during editing, or chronological status history / previous review thoughts). Listing them all vertically creates massive page height, visual fatigue, and cramped radio lists.

### Design Architecture & Rationale
- **One Card at a Time (`HorizontalPager` Carousel)**: Show a single rich card in the viewport with:
  1. **Header Strip**: Section title on the left, a **`1/N` page counter pill** and **`<` / `>` arrow steppers** on the right.
  2. **Jump-to-Selected Pill**: When a selection is made (e.g., `"Selected 2 (EUR) • Tap to View"`), tapping the summary pill smoothly scrolls the carousel back to the active card so the user never gets lost while browsing other options.
  3. **Clear Active Card Affordance**: The chosen card highlights with a thicker primary border, subtle tonal fill, and a circled checkmark badge.
- **Compact Card Collapsing (`+N` Indicator)**: On dense feed cards or management summary cards where a carousel doesn't fit, render **only the primary option** paired with a small **`+N`** or **`+ N other rates`** superscript badge.

### Viewer Context & App Locations
- **Customer View**:
  - `ProductDetailScreen`: **Select Currency & Amount Rate** carousel and **Delivery & Pickup Options** carousel.
  - `WriteReviewScreen`: **Previous Thoughts** carousel (editable within 24h, locked thereafter).
  - `OrderDetailScreen`: **Chronological Status History** carousel (oldest-to-latest).
- **Seller View**:
  - `ProductDiscountsConfigDialog` (`ProductEditorScreen`): **Unified Configured Discounts** carousel combining all price discounts and loyalty rules.
  - `SellerPollCreationForm`: **Poll Options** carousel (1 editable, color-washed option card at a time).
  - `SellerOrderDetailScreen`: **Chronological Status History** carousel with authorized staff attribution.
  - `SellerHubScreen` / `ProductManagementCardPrototype`: Compact **`+ N other rates`** pill on listing summary cards.

---

## 2. Variable-Length Structured Inputs: Two-Column Inline Builder + Confirmed List

### Situation / Problem
A creator needs to add **1 to N structured sub-rules** where each entry requires 2–3 fields (for example: Currency + Quantity Type + Unit Price; Currency + Reject Below + Accept Above thresholds; Delivery Fee per km; Poll Option text). Rendering inline editable rows for every entry makes forms noisy and error-prone.

### Design Architecture & Rationale
- **Separate Drafting from Confirmed Items**:
  - **Drafting Box (Two-Column Layout)**: Place stacked, 100%-width input fields in the **left column** (`weight(1f)`), and a single, centered circular **`✔` or `+` confirmation button** in a narrow **right column**.
  - **Confirmed List Below**: Confirming validates the inputs and appends a clean, bordered summary pill/row below with an individual **`[X]` remove button**.
- **Master Designer + Added Config Chips (For Heavy Sub-Objects)**: When each sub-entry is an entire multi-field form (like a Delivery/Pickup Block), keep the `"Add"` button **inside the Master Designer border**, render added items as a horizontal row of **`FilterChip` tags** (`"delivery 1"`, `"pickup 1"`), and tapping any chip opens its read-only configuration card below for inspection or `[X]` removal.

### Viewer Context & App Locations
- **Seller View**:
  - `ProductEditorScreen` (Page 1): **Currency & Price per Amount** builder and **Bargain Thresholds** builder.
  - `ProductEditorScreen` (Page 2) & `MilestoneRewardConfigSubScreen` (Tab 1 Step 2): **Master Delivery & Pickup Designer** + **Added Configs** chip strip + Delivery Price per KM builder.
  - `SellerPollCreationForm`: **Poll Options** 2-part builder (input + `+` button feeding the carousel).

---

## 3. Multi-Step Creation, Scroll-to-Bottom Gating & Zero-Blank-Slate Edit Pre-Hydration

### Situation / Problem
Complex entities (listings with logistics, product bundles, multi-step promotional rewards) cannot fit cleanly on a single screen without overwhelming the user, and editing existing records risks accidental overwrites if fields reset or users save prematurely without checking lower sections.

### Design Architecture & Rationale
- **2-Page Separation of Concerns**: Keep **Identity, Media, Pricing & Core Rules** on **Page 1**, and **Logistics, Catalog Assignments & Scheduling** on **Page 2**.
- **Scroll-to-Bottom Gating**: Keep the sticky bottom CTA (`"Next"` on Page 1, `"Save"` on Page 2) disabled with an instructive prompt (*"Scroll to Bottom to Continue →"* / *"Scroll to Bottom to Save"*) until the user has scrolled to the bottom of the list—preventing users from overlooking lower optional/conditional sections.
- **Zero-Blank-Slate Edit Pre-Hydration**: Entering Edit mode **never** starts from an empty form. Every text field, image list, multi-currency rate, chip, toggle, date, and sub-block is pre-hydrated from the saved record. When editing inside a tabbed creator (e.g., editing an Announcement inside the 3-tab Socials creator), **lock/dim sibling creation tabs** (`Polls`, `Milestone`) so the user cannot accidentally switch entity types mid-edit.
- **Confirm-and-Lock Sub-Screens**: High-stakes nested configurations (such as Milestone or Poll Rewards) lock behind a prominent **Confirmed (Locked)** emerald banner upon saving; altering them requires tapping **`[🔓 Unlock & Reconfigure]`** with an `AlertDialog` safeguard.

### Viewer Context & App Locations
- **Seller View**:
  - `ProductEditorScreen`: 2-page editor with scroll-to-bottom gating and full Edit pre-hydration.
  - `GroupEditorScreen`: 2-step creator (Step 1 Catalog Selection ➔ Step 2 Bundle Config & Schedule) with pre-selected items on Edit.
  - `SellerHubScreen` (Full-Screen Social Broadcast Modal): 3-tab creation workspace that locks non-Announcement tabs when editing an existing broadcast.
  - `MilestoneRewardConfigSubScreen`: Locked reward state with confirmation-gated unlock flow.

---

## 4. Standardized Management Card & 2-Row Action Hierarchy

### Situation / Problem
Owners manage multiple distinct object types (Listings, Product Groups/Bundles, Broadcasts, Polls, Milestones, Physical Hubs) and need predictable controls without hunting for hidden swipe gestures or crowded 5-icon rows.

### Design Architecture & Rationale
- **Consistent Header + Non-Destructive Status Toggle**:
  - Top row pairs **Thumbnail / Emblem** + **Title & Core Summary** + an explicit **Status Tag** (`Active` / `Paused` or `Inactive`) above a **`Switch`**.
  - Deactivating dims/pauses the card cleanly (e.g., `0.55f` alpha on `SellerLocationCard`) **without deleting** underlying data.
- **Standardized 2-Row Action Footer**:
  - **Row 1**: Full-width filled-tonal primary CTA (`[📊 Statistics & Comments]`) for high-frequency performance inspection and audience replies.
  - **Row 2**: Three equal-width secondary buttons (`[👁 Details]`, `[✏ Edit]`, `[🗑 Delete]`), separating destructive **Delete** in error red and gating it behind an `AlertDialog` confirmation.
- **Dedicated High-Contrast Utility Buttons (Location Hubs)**: Where external system actions apply (`Maps`, `Change`, `Delete`), use solid color-coded action pills (Ocean Blue `#1565C0`, Emerald `#2E7D32`, Crimson `#C62828`) paired with a standalone `Switch` column on the right.

### Viewer Context & App Locations
- **Seller View**:
  - `SellerHubScreen` (Listings, Groups, Socials, Locations tabs).
  - `SellerCardComponentsSandboxScreen` (`ProductManagementCardPrototype`, `CommunityPollCardPrototype`).
  - `CommunityMilestoneCardComponents` (`CommunityMilestoneCardPrototype`).

---

## 5. Role-Aware Asymmetric Social Engagement & Zero-Redundancy Modals

### Situation / Problem
Both Sellers and Customers view the same social content (Broadcasts, Polls, Milestones), and Sellers need both **configuration inspection** and **engagement metrics** without exposing buyer personal information (PII) or duplicating identical stats across multiple modals.

### Design Architecture & Rationale
- **Asymmetric Engagement Row**:
  - **Seller View**: Heart (Like) and Comment counters are strictly **view-only** (non-clickable, no ripple) so owners cannot artificially inflate likes or open redundant popups; **Share** sits anchored at the **far right** as the sole interactive control in that row.
  - **Customer View**: Heart, Comment, Share, and 3-dots moderation are all interactive.
- **Zero-Redundancy Modal Split (`Details` vs. `Statistics & Comments`)**:
  - **Read-Only `[Details]` Modal**: Surfaces live results/progress (option vote bars, milestone backer progress, attached media) **immediately at the top without scrolling**, followed by rules and reward configuration.
  - **`[Statistics & Comments]` Modal**: Omits progress/goal counts already shown in Details. **Tab 0 (Statistics)** strictly presents **direct single-variable counts** (no equations/ratios, zero buyer PII—e.g., Unique Participants, Unique Reward Redemptions, Unique Hearts, Unique + Total Shares, Unique + Total Comments). **Tab 1 (Comments)** houses clean username + timestamp threads and `"Your Reply:"` seller responses.
- **Dedicated High-Contrast Dark Reading Sheet**: For dense buyer feedback streams (`ProductReviewsModalBottomSheet`), use a dark container (`#1E1F20`) with crisp white typography, subtle dividers (`#5E6368`), and status filter chips.

### Viewer Context & App Locations
- **Seller View**: `CommunityPollStatisticsAndCommentsDialog`, `CommunityPollReadOnlyDetailsDialog`, `CommunityMilestoneStatisticsAndCommentsDialog`, `CommunityMilestoneReadOnlyDetailsDialog`, `PollSocialEngagementRow`.
- **Customer View**: `HypeGaugeSandboxPreviewScreen`, `ProductDetailScreen` (`ProductReviewsModalBottomSheet`, `RatingBreakdownModalBottomSheet`).

---

## 6. WhatsApp-Style Floating Bubble Quick-Edit Pop-up

### Situation / Problem
Editing a comment or owner reply inline inside a scrolling list causes cramped keyboards and lost scroll position, while opening a full-screen editor feels disproportionately heavy for a short text fix.

### Design Architecture & Rationale
- **Owner-Only Scoped Action Menu**: Show the 3-dots (`MoreVert`) edit/delete trigger **only** on the active user's own comments or seller replies.
- **Dimmed Scrim + Auto-Focused Chat Bubble**: Selecting `"Edit"` launches a modal overlay with a `0.72f` black scrim (blocking accidental background taps), floating a chat-bubble-shaped container (`20.dp` corners with a `4.dp` bottom-end tail), a borderless transparent-indicator text field matching the bubble surface, **automatic keyboard focus**, and `"Cancel"` / `"Save Changes"` buttons.

### Viewer Context & App Locations
- **Seller View**: `CommunityPollStatisticsAndCommentsDialog` (Tab 1: Comments & `"Your Reply:"`), `CommunityMilestoneStatisticsAndCommentsDialog` (Tab 1: Comments & Replies).
- **Customer View**: `PollCommentsDialog` and Milestone comment dialogs.

---

## 7. Persistent Navigation Chrome, Dual-Role Mode Switching & Contextual FABs

### Situation / Problem
Users who act as both Consumers and Creators/Owners need instant context switching without losing navigation orientation, and multi-tab management hubs need primary creation triggers without cluttering section headers.

### Design Architecture & Rationale
- **Permanent 4-Tab Bottom `NavigationBar`**: Never hides across detail or sub-screens; swaps its 4 top-level destinations dynamically depending on active role (Consumer: Home, Saved, Orders, Account vs. Owner: Hub, Orders, Roles, Account).
- **Multi-Entry Role Switching**:
  - **One-Tap Top Header Pill**: Color-coded (`Emerald` = Buyer Mode, `Amber` = Seller Mode) with `SwapHoriz` icon in the Discovery feed header and Seller Hub TopAppBar.
  - **Account Segmented Scope & Launch Config**: `AccountScreen` separates Buyer vs. Seller settings via an inline segmented toggle (`"Buyer Scope"` / `"Seller Scope"`), plus `AppModeConfigScreen` for default launch role and active storefront selection.
- **Sticky Hub Header + Tab-Contextual Circular FAB**:
  - `SellerHubScreen` pins the Shop Identity Banner and 4-tab rounded segmented pill strip while swapping feed content underneath.
  - Replaces inline rectangular `"Create"` buttons with a single `60.dp` **`CircleShape` FAB** displaying a paired `+` + domain icon whose color/action adapts to the active tab (with `84.dp` bottom scroll padding so the last card is never covered).
- **Search-First Sticky Feed Header**: `DiscoveryScreen` stacks Location Pill + Mode Pill (Row 1), Search Input + Badged Filter Trigger (Row 2), and `"Home" / "Following"` `TabRow` (Row 3) inside a sticky top `Surface`.

### Viewer Context & App Locations
- **Global**: `MainActivity` (persistent role-adaptive `NavigationBar`).
- **Customer View**: `DiscoveryScreen` (top header + sticky search/filter/tabs), `AccountScreen`.
- **Seller View**: `SellerHubScreen` (TopAppBar switch, pinned 4-tab pill strip, tab-contextual `60.dp` FABs), `AppModeConfigScreen`.

---

## 8. Progressive Disclosure, Split-View Switches & Input Guardrails

### Situation / Problem
Feature-rich forms and filter sheets quickly become intimidating if every sub-option is visible at once, and free-text entry for dates, times, or bulk selections leads to malformed data and repetitive tapping.

### Design Architecture & Rationale
- **Animated Progressive Disclosure (`AnimatedVisibility`)**: Keep secondary sub-controls hidden until their parent condition is active:
  - *Filters*: Saved address checkboxes appear **only** when a distance radius other than `"Any"` is chosen and `"Location Bank"` radio is active.
  - *Availability*: Date picker sub-section expands **only** when `"Coming Soon"` is selected.
  - *Fulfillment Time Preferences*: Only render input fields relevant to the chosen fulfillment subtype (Pickup vs. Same-Day vs. Deadline vs. Flexible).
- **Split-View Connected Switches**: For mutually exclusive configuration modes (Percentage vs. Flat Discount; Price Discount vs. Loyalty Points; Pickup vs. Delivery), use a zero-padding 50/50 split toggle with a center divider that swaps the form body cleanly.
- **Read-Only Native Pickers**: Never let users type dates or times into raw text fields; enforce `readOnly = true` with native Material 3 `DatePickerDialog` / Time Pickers, explicit `"Clear"` buttons, and range validation (`endDate >= startDate`).
- **Single Bulk Toggle Switch**: Replace dual `"Select All"` / `"Clear All"` button pairs with a single reactive `"Select All"` `Switch` reflecting current list state.

### Viewer Context & App Locations
- **Customer View**: `DiscoveryScreen` (Filter `ModalBottomSheet`), `OrderReviewScreen` & `BargainAgreementScreen` (contextual Time Preferences).
- **Seller View**: `ProductEditorScreen` (Availability DatePicker, Split-View Switches in Discounts & Delivery), `GroupEditorScreen` (`Select All` switch, read-only start/end DatePickers, 20-word counter), `LocationBankScreen` (pure time pickers & geocoding buttons).

---

## 9. State-Morphing Detail Headers, Two-Way Verification Gates & Milestone Telemetry

### Situation / Problem
Transactional workflows pass through incompatible lifecycle phases (Negotiation ➔ Active Transit ➔ In-Person Verification ➔ Terminal Archive), and continuous background GPS tracking drains battery and backend usage.

### Design Architecture & Rationale
- **State-Morphing Top Section**: Reserve the top slot of the detail screen for the **highest-priority active state**:
  1. Pending negotiation renders a high-contrast purple-bordered Proposal Card with Accept/Reject controls.
  2. Accepting immediately **morphs** that exact slot into the **In-Person Verification Gate**.
  3. Terminal states (`Completed`, `Rejected`, `Cancelled`) replace interactive gates/buttons with a clear status banner, cancellation reason, and disabled/grayed action state.
- **Two-Way Sequential Verification Gate with Cooldowns**:
  - Starts **empty by default** (no pre-revealed codes) and locks both sides when deactivated by the owner.
  - Enforces a **sequential two-step handshake** (Step 1 verified before Step 2 unlocks), a **1-minute code refresh cooldown**, immediate code wipe on deactivation, and a **2-minute cooling-off lockout** with live countdown before reactivation.
- **Asymmetric Milestone Telemetry**: Replace continuous GPS polling with **500m milestone proximity updates**, local Haversine distance calculations, timestamped coordinate snapshots, and one-tap external Maps intent buttons. Terminal cards automatically surface a deep-link banner straight into the review flow.

### Viewer Context & App Locations
- **Customer View**: `OrderDetailScreen` (`BuyerTransitTelemetryCard`, `BuyerOtpSection`, Terminal Review Banner).
- **Seller View**: `SellerOrderDetailScreen` (Bargain Proposal ➔ `SellerOtpSection` transition, `SellerTransitTelemetryCard`).

---

## 10. Trust-Tagged Feedback, Scannable Card Hygiene & Global Explainability

### Situation / Problem
Users scanning feeds or evaluating listings need instant trust signals without reading walls of text, long titles must never collide with status tags, and specialized features need built-in explanations without onboarding clutter.

### Design Architecture & Rationale
- **3-Tag Clickable Header Strip**: On detail pages, place **Availability Badge** + **Icon-Only Comment Count Pill** + **Star Rating Pill** in one bordered row; tapping the comment pill opens the Reviews sheet, while tapping the rating pill opens the Rating Breakdown sheet featuring an **auto-cycling (3s) status trust showcase**.
- **Single-Record + Chronological Update Timeline**: Enforce one review per user; follow-up edits append as numbered **`Update #N`** blocks, paired with **24-hour edit locks** (`padlock` notice), **empty-text auto-delete**, **star omission for non-purchasers**, and **anti-gaming time thresholds** (e.g., 3-hour cancellation gate).
- **Single-Line Truncation + Dedicated Tag Row**: On compact list cards (`BuyerOrderCard`, `SellerOrdersScreen`), enforce `maxLines = 1` with `Ellipsis` on titles/IDs and move all status/type badges onto a dedicated row below so badges never overlap text.
- **Global `?` Explainable Tooltips & Actionable Empty States**: Every screen `TopAppBar` includes a subtle `HelpTooltipButton` (`?`) launching a concise `AlertDialog`; empty lists center a `48.dp` icon, bold title, muted guidance copy, and a one-tap recovery button (`"Show All"` / `"Start Drop"`) when filters are active.
- **Semantic Color Coding**: Maintain consistent color meaning across the app—**Emerald** (Primary / Buyer / Active / Available), **Amber** (Secondary / Seller / Ratings / Bundles / Coming Soon), **Blue** (Maps / Upcoming Dates), **Purple** (Negotiation / Bargain), **Red** (Destructive / Rejected / Validation Error), and **Slate Grey** (Paused / Cancelled / Ineligible).

### Viewer Context & App Locations
- **Customer View**: `ProductDetailScreen`, `WriteReviewScreen`, `OrderHistoryScreen`, `WishlistScreen`, `DiscoveryScreen`.
- **Seller View**: `SellerOrdersScreen`, `SellerHubScreen`, and `HelpTooltipButton` across all screens.
