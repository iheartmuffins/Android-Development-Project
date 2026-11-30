# VenueBay — Backend & Production Launch Roadmap

This document is the standalone plan for connecting **VenueBay** to a real cloud backend once all front-end features, UI flows, Settings, and local flaw fixes are complete.

---

## 1. Multi-Tenant Data Model & Cloud Database
- **Target**: Firebase Firestore (or REST/PostgreSQL backend) syncing cleanly with the Android client.
- **Ownership & Tenant Isolation**:
  - Add `ownerId` (`uid`) to `EventSpace`, `CatalogueItem` (space-owned Facilities & Services), `DayScheduleOverride`, `SlotOverride`, `TeamRole`, `TeamMember`, and `TeamActivityLog`.
  - Add `ownerId` + `customerId` to `BidProposal`, `NegotiationHistory`, and `ConfirmedBooking`.
  - Maintain a unique global lookup index for Owner `ownerCode` (`VB-XXXX`) used during Team Member sign-in.
  - Keep `minAcceptablePrice` (private minimum bid) stored in an **owner-only private sub-document / server-only field** so Customer clients can never read it over the wire.

---

## 2. Authentication, Accounts & Server-Side Role Enforcement
- **Real User Authentication**:
  - Customer & Owner sign-up/sign-in with secure server tokens, email verification, and **Forgot Password / Reset Password** email flow.
  - Team Member authentication linked to the Owner's workspace (`ownerCode` + Email + Password) with server-issued custom claims / role membership checks.
  - Real-time session revocation if an Owner disables or deletes a Team Member account.
- **Zero-Trust Server-Side Permission Rules**:
  - Mirror `RolePermissionEngine` (`ES_*`, `DM_*`, `BM_*`, `CB_*`, `RM_*`) AND `SpaceAccessScopeType` (`ALL_SPACES` vs. `SELECTED_SPACES`) in backend security rules / API middleware so unauthorized mutations are rejected server-side even if a client is tampered with.
  - Enforce that Owners cannot bid on their own venues server-side.

---

## 3. Cloud Media Storage
- Replace local device URIs with cloud object storage (e.g., Firebase Storage / S3):
  - Upload Event Space gallery photos, Facility/Service photos, and Customer/Owner Profile avatars.
  - Store permanent HTTPS download URLs + thumbnail variants in the database.
  - Enforce file size/MIME type limits and owner-scoped write rules.

---

## 4. Server-Side Scheduled Jobs & Atomic Booking Concurrency
- **2-Minute Private-Minimum Auto-Reject**:
  - Evaluate private minimum thresholds strictly on the backend when a bid is submitted; schedule a server-side 2-minute delayed status transition to `REJECTED` (`"Your bid has been rejected."`) without ever exposing the minimum price to the Customer client.
- **24-Hour Two-Way Agreement Gate Expiry**:
  - Run a server-side scheduled job / TTL worker to expire unaccepted agreement invitations after 24 hours, releasing held slots back to `TERMS_AGREED` automatically even if neither party opens the app.
- **Atomic Double-Booking Lock**:
  - Perform final reservation confirmation (`Agree & Confirm Reservation`) inside an atomic backend transaction checking slot availability across all periods in the proposal so two customers can never reserve the same slot simultaneously.

---

## 5. Push Notifications (FCM) & Real-Time Updates
- Register device FCM tokens per signed-in account.
- Send push notifications for:
  - **Owner / Permitted Team Members**: New bid submitted, Customer counter-proposal received, Customer confirmed reservation, Customer cancelled reservation.
  - **Customer**: Owner counter-proposal received, Bid rejected (including 2-minute auto-reject), Agreement Invitation sent (with 24h countdown reminder), Reservation marked completed or cancelled.
- Real-time listeners/sync so both parties see negotiation updates immediately without manual refreshes.

---

## 6. Production & Google Play Release Readiness
- Remove demo credential quick-fill buttons and `PrototypeSampleDataSeeder` from release builds.
- Replace Room `fallbackToDestructiveMigration()` with proper schema migrations (or cloud-first cache policy).
- Wire **Settings ➔ Delete Account** to full server-side account & personal data deletion (Google Play requirement for apps supporting account creation).
- Host live Privacy Policy & Terms of Service URLs linked from **Settings** and **Sign Up**.
- Add crash reporting & release signing configuration for Play Console publishing.
