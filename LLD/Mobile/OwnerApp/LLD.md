# LLD: Vehicle Owner Mobile App (Flutter)

## 1. Module Overview

| Item | Detail |
|------|--------|
| App | Vehicle Owner App |
| Package ID | `in.transtrack.owner` |
| Users | Vehicle owners, fleet owners |
| Main Jobs | Vehicles, drivers, **listings**, **requests inbox with Accept / Reject / Will Be Back Soon**, **return-load prompt**, fleet map, earnings, expenses |
| Tech | Flutter, Riverpod, go_router, Dio, google_maps_flutter, stomp_dart_client, firebase_messaging, flutter_local_notifications (action buttons) |

---

## 2. Screen Catalogue

### 2.1 Shared Screens (same as Customer App)
- MS-COM-01: Splash & Language
- MS-COM-02: Login / Register
- MS-COM-03: Biometric & App Lock
- MS-COM-04: Profile & Settings
- MS-COM-05: KYC Document Capture
- MS-COM-06: Notification Centre
- MS-COM-07: Help & Support
- MS-COM-08: Legal & Privacy
- MS-COM-09: Report User / Listing
- MS-COM-10: Payment Checkout
- MS-COM-11: Chat & Call
- MS-COM-12: Rate & Review
- MS-COM-13: Permissions Onboarding

---

### 2.2 MS-OWN-01: Owner Dashboard
- **Route**: `/owner/home`
- **Main Contents**: Pending requests with timers, active trips, earnings today, alerts, score
- **APIs**: API-REQ-03, API-TRP-01, API-PAY-08, API-TRS-02
- **Requirements**: FR-71, FR-79
- **State**: `OwnerDashboardNotifier` → real-time via STOMP `/user/queue/requests`

### 2.3 MS-OWN-02: My Vehicles
- **Route**: `/owner/vehicles`
- **Main Contents**: List, add/edit, document capture, status, maintenance
- **APIs**: API-FLT-01, 02, 05, 07, API-KYC-01
- **Requirements**: FR-12, FR-13, FR-15, FR-16
- **State**: `VehiclesNotifier`
- **Features**: Camera capture for documents, status badge

### 2.4 MS-OWN-03: My Drivers
- **Route**: `/owner/drivers`
- **Main Contents**: Invite, KYC status, link vehicle
- **APIs**: API-FLT-03, 04
- **Requirements**: FR-14
- **State**: `DriversNotifier`
- **Features**: SMS invite with deep link

### 2.5 MS-OWN-04: Create / Edit Listing
- **Route**: `/owner/listings/new` | `/owner/listings/:id/edit`
- **Main Contents**: Quick form, GPS pin, materials, qty, FTL/PTL, price + suggestion, dates, routes, driver
- **APIs**: API-LST-01, 03, 08, API-PRC-01
- **Requirements**: FR-90 – FR-100, FR-171
- **State**: `ListingFormNotifier` → draft in L-drafts
- **Features**: Current GPS as default location, price suggestion chip

### 2.6 MS-OWN-05: My Listings
- **Route**: `/owner/listings`
- **Main Contents**: Active/paused/expired; pause, activate, renew, delete, boost
- **APIs**: API-LST-02, 04, 09, API-MON-02
- **Requirements**: FR-101, FR-103, FR-218
- **State**: `MyListingsNotifier`

### 2.7 MS-OWN-06: **Requests Inbox**
- **Route**: `/owner/requests`
- **Main Contents**: New / On Hold (countdown) / Decided
- **APIs**: API-REQ-03, STOMP `/user/queue/requests`
- **Requirements**: FR-110, FR-126, FR-135, FR-141
- **State**: `RequestsInboxNotifier` → tabs with live updates
- **Features**: Pull-to-refresh, countdown timers per card

### 2.8 MS-OWN-07: **Request Detail & Decision**
- **Route**: `/owner/requests/:requestId`
- **Main Contents**: FR-125 details, **Accept / Reject (reason) / Will Be Back Soon**, counter-offer
- **APIs**: API-REQ-02, 04, 05, 06, 08
- **Requirements**: FR-124, FR-125, FR-136, FR-137, FR-142
- **State**: `RequestDetailNotifier` → STOMP `/topic/request/{id}`
- **Actions**: 
  - Accept → confirm dialog (assign driver now/later) → API-REQ-04 → navigate to MS-OWN-11
  - Reject → reason sheet (FR-142) → API-REQ-05
  - Hold → API-REQ-06 → toast "30 minutes to decide"
- **Error Handling**: ERR-REQ-INVALID_STATE → refresh + show final status; ERR-REQ-HOLD_USED → hide hold button

### 2.9 MS-OWN-08: **Return-Load Prompt & Listing**
- **Route**: `/owner/return-load/:tripId`
- **Main Contents**: Yes/No/Later, pre-filled editable listing, direction, radius, wait-until
- **APIs**: API-TRP-13, API-LST-01, 03
- **Requirements**: FR-114 – FR-117, FR-129
- **State**: `ReturnLoadNotifier`
- **Push**: N-10 (actions Yes/No/Later), N-11, N-12
- **Features**: Pre-filled from trip, editable before publish

### 2.10 MS-OWN-09: Load Board & Suggestions
- **Route**: `/owner/loads`
- **Main Contents**: Matching loads, match score, quote, return-load suggestions
- **APIs**: API-LOAD-02, 03, API-PRC-04
- **Requirements**: FR-29, FR-122, FR-123, FR-174
- **State**: `LoadBoardNotifier`

### 2.11 MS-OWN-10: Fleet Map
- **Route**: `/owner/fleet-map`
- **Main Contents**: All vehicles live, status colours
- **APIs**: API-TRK-04, STOMP `/topic/fleet/{ownerId}`
- **Requirements**: FR-53
- **State**: `FleetMapNotifier` → live markers

### 2.12 MS-OWN-11: Trip Detail
- **Route**: `/owner/trips/:id`
- **Main Contents**: Timeline, map, assign driver, incidents, transshipment, docs, cancel, chat/call
- **APIs**: API-TRP-02, 03, 16, 19, API-TRK-02, API-DOC-01, API-CNL-01, 02, API-COM-01, 02
- **Requirements**: FR-33, FR-48, FR-181
- **State**: `TripDetailNotifier`

### 2.13 MS-OWN-12: Earnings & Escrow
- **Route**: `/owner/earnings`
- **Main Contents**: Escrow per trip, payouts, invoices, driver advance from escrow
- **APIs**: API-PAY-04, 05, 08, API-MON-05
- **Requirements**: FR-71, FR-159, FR-160, FR-221
- **State**: `EarningsNotifier`

### 2.14 MS-OWN-13: Expenses & Advances
- **Route**: `/owner/expenses`
- **Main Contents**: Add expense (receipt photo), approve driver expenses, advances, tolls
- **APIs**: API-EXP-01, 02, 05
- **Requirements**: FR-201 – FR-203
- **State**: `ExpensesNotifier` → offline queue for receipts

### 2.15 MS-OWN-14: Demand & Price Alerts
- **Route**: `/owner/demand`
- **Main Contents**: Heatmap, alert routes
- **APIs**: API-PRC-03, 05
- **Requirements**: FR-173, FR-175
- **State**: `DemandNotifier`

### 2.16 MS-OWN-15: Reliability & Badges
- **Route**: `/owner/trust`
- **Main Contents**: Score breakdown, badges, warnings
- **APIs**: API-TRS-02
- **Requirements**: FR-161, FR-162
- **State**: `TrustNotifier`

### 2.17 MS-OWN-16: Claims & Disputes
- **Route**: `/owner/claims`
- **Main Contents**: Respond to claims, dispute charges
- **APIs**: API-CLM-02, 03, API-CNL-03
- **Requirements**: FR-152, FR-195
- **State**: `ClaimsNotifier`

### 2.18 MS-OWN-17: Plans & Referral
- **Route**: `/owner/plans`
- **Main Contents**: Plans, subscribe, referral code
- **APIs**: API-MON-01, 03
- **Requirements**: FR-217, FR-219
- **State**: `PlansNotifier`

### 2.19 MS-OWN-18: Owner Settings
- **Route**: `/owner/settings`
- **Main Contents**: Auto-list return load, home base, radius, payout frequency, driver may answer return prompt
- **APIs**: API-USR-02, API-PAY-09
- **Requirements**: FR-118
- **State**: `OwnerSettingsNotifier`

### 2.20 MS-OWN-19: My Summary
- **Route**: `/owner/summary`
- **Main Contents**: Trips, earnings, utilization, return-load %, response metrics (summary)
- **APIs**: API-RPT-02, API-EXP-03
- **Requirements**: FR-87, FR-131, FR-144, FR-204
- **State**: `SummaryNotifier`

---

## 3. Feature Modules (from HLD-App §5)

### F15: Fleet: Vehicles & Drivers
### F16: Listings (⭐ Purpose 1)
### F17: Requests Inbox & Owner Decision (⭐ Accept / Reject / Will Be Back Soon)
### F18: Return Load (⭐ Purpose 2)
### F19: Load Board, Suggestions & Demand
### F20: Owner Trips & Fleet Map
### F21: Earnings, Escrow, Payouts & Expenses
### F22: Trust, Claims, Plans, Settings & Reports (Owner)

---

## 4. Actionable Push Notifications (Critical)

| Category | Types | Actions | Background Handler |
|----------|-------|---------|-------------------|
| PN-01 `requests` | N-01, N-30 | Accept · Reject · Will Be Back Soon | Calls API-REQ-04/05/06 with Idempotency-Key |
| PN-02 `request-reminders` | N-09 | Accept · Reject | Same as above |
| PN-03 `return-load` | N-10, N-11 | Yes · No · Later | Calls API-TRP-13 |

**Implementation**: FCM data message → background isolate → read token from secure storage → API call → update notification

---

## 5. Offline Behaviour

- **Drafts**: Listing drafts in L-drafts (7 days)
- **Expenses/Receipts**: Queued in L-sync_queue / L-upload_queue
- **Decisions**: **Never queued** - buttons disabled with "You're offline" banner (avoid late accepts)

---

## 6. Local Storage (Drift + Secure)

| Store | Content | Retention |
|-------|---------|-----------|
| L-profile | User, roles, flags | Until logout |
| L-addresses | Saved addresses | Until logout |
| L-master | Master data + version | Refresh daily |
| L-drafts | Listing drafts | 7 days |
| L-notifications | Inbox cache | 30 days |
| L-trips | Active trips snapshot | Until completed + 7 days |
| L-documents | Cached PDFs, wallet docs | Trip + 30 days |
| Secure keys | refresh_token, device_id, biometric_enabled | Until logout |

---

## 7. Traceability

| Screen | Requirements | Feature |
|--------|--------------|---------|
| MS-OWN-01 | FR-71, FR-79 | F22 |
| MS-OWN-02 | FR-12, FR-13, FR-15, FR-16 | F15 |
| MS-OWN-03 | FR-14 | F15 |
| MS-OWN-04 | FR-90 – FR-100, FR-171 | F16 |
| MS-OWN-05 | FR-101, FR-103, FR-218 | F16 |
| MS-OWN-06 | FR-110, FR-126, FR-135, FR-141 | F17 |
| MS-OWN-07 | FR-124, FR-125, FR-136, FR-137, FR-142 | F17 |
| MS-OWN-08 | FR-114 – FR-117, FR-129 | F18 |
| MS-OWN-09 | FR-29, FR-122, FR-123, FR-174 | F19 |
| MS-OWN-10 | FR-53 | F20 |
| MS-OWN-11 | FR-33, FR-48, FR-181 | F20 |
| MS-OWN-12 | FR-71, FR-159, FR-160, FR-221 | F21 |
| MS-OWN-13 | FR-201 – FR-203 | F21 |
| MS-OWN-14 | FR-173, FR-175 | F19 |
| MS-OWN-15 | FR-161, FR-162 | F22 |
| MS-OWN-16 | FR-152, FR-195 | F22 |
| MS-OWN-17 | FR-217, FR-219 | F22 |
| MS-OWN-18 | FR-118 | F22 |
| MS-OWN-19 | FR-87, FR-131, FR-144, FR-204 | F22 |