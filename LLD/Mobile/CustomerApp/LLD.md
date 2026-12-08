# LLD: Customer Mobile App (Flutter)

## 1. Module Overview

| Item | Detail |
|------|--------|
| App | Customer App |
| Package ID | `in.transtrack.customer` |
| Users | Goods owners, business bookers/approvers |
| Main Jobs | Search vehicles, send requests, see countdown, pay advance, **track live**, documents, claims, ratings |
| Tech | Flutter, Riverpod, go_router, Dio (OpenAPI client), google_maps_flutter, stomp_dart_client, firebase_messaging, flutter_local_notifications, razorpay_flutter |

---

## 2. Screen Catalogue

### 2.1 MS-COM-01: Splash & Language
- **Route**: `/splash`
- **Main Contents**: Language picker (first run), app version check, force-update
- **APIs**: —
- **Requirements**: FR-07, NFR-14
- **State**: `SplashNotifier` → checks version, navigates to login or home

### 2.2 MS-COM-02: Login / Register
- **Route**: `/login`
- **Main Contents**: Phone, OTP (auto-read), name, role, policy acceptance
- **APIs**: API-AUTH-01, 02, 03, 08, API-USR-07
- **Requirements**: FR-01, FR-02, FR-06, LC-03
- **State**: `AuthNotifier` (AsyncNotifier)
- **Features**: SMS Retriever API (Android), one-time-code autofill (iOS), 30s resend timer

### 2.3 MS-COM-03: Biometric & App Lock
- **Route**: `/biometric`
- **Main Contents**: Enable fingerprint/face; unlock screen
- **APIs**: —
- **Requirements**: A20
- **State**: `BiometricNotifier` → stores `biometric_enabled` in secure storage

### 2.4 MS-COM-04: Profile & Settings
- **Route**: `/settings`
- **Main Contents**: Profile, photo, addresses, language, notification prefs, bank account, sessions/logout all
- **APIs**: API-USR-01 – 05, API-PAY-09, API-AUTH-06
- **Requirements**: FR-04, FR-05, FR-19, FR-66
- **State**: `ProfileNotifier` → cached profile (L-profile)

### 2.5 MS-COM-05: KYC Document Capture
- **Route**: `/kyc`
- **Main Contents**: Document list, camera with frame, status, expiry
- **APIs**: API-FILE-01, API-KYC-01, 02, 05
- **Requirements**: FR-08, FR-09, FR-10
- **State**: `KycNotifier` → offline queue (L-upload_queue)
- **Features**: Document frame overlay, auto-crop, compress ≤500KB

### 2.6 MS-COM-06: Notification Centre
- **Route**: `/notifications`
- **Main Contents**: Inbox, read/unread, tap → deep link
- **APIs**: API-NOT-01, 02
- **Requirements**: FR-63
- **State**: `NotificationNotifier` → cached inbox (L-notifications)

### 2.7 MS-COM-07: Help & Support
- **Route**: `/help`
- **Main Contents**: FAQ, tickets, chat with support, grievance officer
- **APIs**: API-SUP-01, 02
- **Requirements**: FR-76 – FR-78, LC-11
- **State**: `SupportNotifier`

### 2.8 MS-COM-08: Legal & Privacy
- **Route**: `/legal`
- **Main Contents**: Policies, consents, data request, delete account
- **APIs**: API-USR-06, 07, 08
- **Requirements**: LC-03, LC-04, LC-05, LC-12
- **State**: `LegalNotifier`

### 2.9 MS-COM-09: Report User / Listing
- **Route**: `/report` (dialog)
- **Main Contents**: Reason, details, photo
- **APIs**: API-TRS-03
- **Requirements**: FR-167
- **State**: `ReportNotifier`

### 2.10 MS-COM-10: Payment Checkout
- **Route**: `/payment/checkout`
- **Main Contents**: Razorpay SDK, coupon, result → escrow status
- **APIs**: API-PAY-01, 02, 04, 11
- **Requirements**: FR-30, FR-68
- **State**: `PaymentNotifier` → polls API-PAY-04 after payment

### 2.11 MS-COM-11: Chat & Call
- **Route**: `/chat/:tripId`
- **Main Contents**: In-trip chat, masked call button
- **APIs**: API-COM-01, 02
- **Requirements**: FR-65
- **State**: `ChatNotifier` → STOMP `/user/queue/chat` + REST history

### 2.12 MS-COM-12: Rate & Review
- **Route**: `/rate/:tripId`
- **Main Contents**: Stars, tags, comment
- **APIs**: API-RAT-01
- **Requirements**: FR-74
- **State**: `RatingNotifier`

### 2.13 MS-COM-13: Permissions Onboarding
- **Route**: `/permissions`
- **Main Contents**: Prominent disclosure, location always, battery optimisation (OEM guide), notifications, camera
- **APIs**: API-USR-07
- **Requirements**: LC-01, LC-02, NFR-06
- **State**: `PermissionsNotifier`

---

### 2.14 MS-CUS-01: Home
- **Route**: `/customer/home`
- **Main Contents**: Search box (pickup/drop), "Post a load", active shipments, pending requests
- **APIs**: API-TRP-01, API-REQ-03
- **Requirements**: FR-18
- **State**: `HomeNotifier` → cached shipments, requests

### 2.15 MS-CUS-02: Search Results
- **Route**: `/customer/search`
- **Main Contents**: Filters, list ⇄ map, sort, return-load badge, save search
- **APIs**: API-LST-06, 10
- **Requirements**: FR-105, FR-106, FR-113, FR-120
- **State**: `SearchNotifier` → filters in URL, results cached
- **Features**: Map with clustering, list with infinite scroll

### 2.16 MS-CUS-03: Listing Detail
- **Route**: `/customer/listings/:id`
- **Main Contents**: Vehicle, badges, rating, materials, capacity, price breakdown, availability, reviews, report
- **APIs**: API-LST-07, API-TRS-01, API-RAT-02
- **Requirements**: FR-91, FR-107, FR-161
- **State**: `ListingDetailNotifier`

### 2.17 MS-CUS-04: Booking Request Wizard (5 steps)
- **Route**: `/customer/request/new`
- **Main Contents**: 
  1. Locations (pickup + drops, map pin, saved, multi-stop)
  2. Goods (material, qty, dims, handling, photos, value, restricted declaration)
  3. Schedule (Instant/Scheduled/Recurring)
  4. Consignee (name, phone, contacts)
  5. Review (vehicle suggestion, price + taxes, typical price, insurance, counter-offer, approval note)
- **APIs**: API-REQ-09, 01, 08, API-PRC-02, API-CLM-05, API-FILE-01
- **Requirements**: FR-18 – FR-25, FR-108, FR-109, FR-170
- **State**: `BookingWizardNotifier` → draft saved locally (L-drafts)
- **Validation**: Client-side mirrors server fit check

### 2.18 MS-CUS-05: Post Load & Quotes
- **Route**: `/customer/loads`
- **Main Contents**: Load form, quotes list, accept quote
- **APIs**: API-LOAD-01, 02, 04
- **Requirements**: FR-29, FR-112
- **State**: `LoadBoardNotifier`

### 2.19 MS-CUS-06: Request Status
- **Route**: `/customer/requests/:id`
- **Main Contents**: Status, **30-min countdown**, cancel, alternatives, pay advance button
- **APIs**: API-REQ-02, 07, API-LST-06 (alternatives), STOMP `/topic/request/{id}`
- **Requirements**: FR-133, FR-138, FR-140
- **State**: `RequestStatusNotifier` → countdown uses `holdExpiresAt` + server offset
- **Real-time**: STOMP subscription

### 2.20 MS-CUS-07: My Shipments
- **Route**: `/customer/shipments`
- **Main Contents**: Tabs: Active / Completed / Cancelled
- **APIs**: API-TRP-01
- **Requirements**: FR-86
- **State**: `ShipmentsNotifier` → filtered lists

### 2.21 MS-CUS-08: Live Tracking & Shipment Detail
- **Route**: `/customer/shipments/:id`
- **Main Contents**: Map, ETA, timeline, driver card, **pickup OTP/QR**, share link, alerts, modify, cancel (preview), chat
- **APIs**: API-TRP-02, 14, 15, 16, 24, API-TRK-02, 03, 05, API-CNL-01, 02, API-COM-01, 02
- **Requirements**: FR-26, FR-36, FR-39, FR-43 – FR-48
- **State**: `TrackingNotifier` → STOMP `/topic/trip/{id}/location`, fallback polling
- **Features**: Large OTP/QR display, screen brightness boost, native share sheet

### 2.22 MS-CUS-09: Payments & Wallet
- **Route**: `/customer/payments`
- **Main Contents**: Pay advance/balance, escrow status, invoices, refunds, wallet, loyalty
- **APIs**: API-PAY-01, 04, 07, 10, API-MON-04
- **Requirements**: FR-68 – FR-72, FR-153, FR-160, FR-220
- **State**: `PaymentsNotifier`

### 2.23 MS-CUS-10: Trip Documents
- **Route**: `/customer/documents`
- **Main Contents**: LR, e-way bill, invoice, POD, pack (offline cache)
- **APIs**: API-DOC-01, 02
- **Requirements**: FR-61, FR-190
- **State**: `DocumentsNotifier` → PDFs cached (L-documents)

### 2.24 MS-CUS-11: Claims
- **Route**: `/customer/claims`
- **Main Contents**: Raise claim, evidence, status
- **APIs**: API-CLM-01, 02
- **Requirements**: FR-194, FR-195
- **State**: `ClaimsNotifier` → claim window check

### 2.25 MS-CUS-12: Approvals (Business Approver)
- **Route**: `/customer/approvals`
- **Main Contents**: Pending approvals, approve/reject
- **APIs**: API-BIZ-02
- **Requirements**: FR-209
- **State**: `ApprovalsNotifier` → push N-22 with actions

### 2.26 MS-CUS-13: My Summary
- **Route**: `/customer/summary`
- **Main Contents**: Spend, shipments, on-time % (summary only)
- **APIs**: API-RPT-01
- **Requirements**: FR-86
- **State**: `SummaryNotifier`

---

## 3. Feature Modules (from HLD-App §5)

### F09: Search Vehicles & Listing Detail
### F10: Booking Request & Load Posting
### F11: Request Status & Countdown
### F12: My Shipments & Live Tracking
### F13: Documents & Claims
### F14: Business Approver & Customer Reports (light)

---

## 4. Offline Behaviour

- **Drafts**: Booking wizard draft saved in L-drafts (7 days)
- **Documents**: PDFs cached for offline viewing (L-documents)
- **Notifications**: Inbox cached (L-notifications)
- **Search**: Recent searches cached (L-recent_searches)
- **Actions**: No queuing for decisions (need network)

---

## 5. Push Notifications

| Category | Types | Actions | Deep Link |
|----------|-------|---------|-----------|
| PN-04 `request-updates` | N-02, N-03, N-04, N-05 | Pay now / See vehicles | `/customer/requests/{id}` |
| PN-05 `payments` | N-06, N-18, N-19 | Pay now | `/customer/payments` |
| PN-06 `trip-updates` | N-07, N-08, N-13, N-14, N-17 | Track | `/customer/shipments/{id}` |
| PN-07 `alerts` | N-15, N-16 | View | `/customer/shipments/{id}` |
| PN-09 `approvals` | N-22 | Approve / Reject | `/customer/approvals` |
| PN-10 `marketing` | N-12, N-20, N-21, N-23–N-29, N-32, N-33 | — | Relevant screen |

---

## 6. Local Storage (Drift + Secure)

| Store | Content | Retention |
|-------|---------|-----------|
| L-profile | User, roles, flags | Until logout |
| L-addresses | Saved addresses | Until logout |
| L-master | Master data + version | Refresh daily |
| L-recent_searches | Recent search criteria | 30 days |
| L-drafts | Booking/listing drafts | 7 days |
| L-notifications | Inbox cache | 30 days |
| L-trips | Active trips snapshot | Until completed + 7 days |
| L-documents | Cached PDFs | Trip + 30 days |
| Secure keys | refresh_token, device_id, biometric_enabled | Until logout |

---

## 7. Traceability

| Screen | Requirements | Feature |
|--------|--------------|---------|
| MS-CUS-01 | FR-18 | F14 |
| MS-CUS-02 | FR-105, FR-106, FR-113, FR-120 | F09 |
| MS-CUS-03 | FR-91, FR-107, FR-161 | F09 |
| MS-CUS-04 | FR-18 – FR-25, FR-27, FR-31, FR-108, FR-109, FR-170 | F10 |
| MS-CUS-05 | FR-29, FR-112 | F10 |
| MS-CUS-06 | FR-133, FR-138, FR-140 | F11 |
| MS-CUS-07 | FR-86 | F12 |
| MS-CUS-08 | FR-26, FR-36, FR-39, FR-43 – FR-48 | F12 |
| MS-CUS-09 | FR-68 – FR-72, FR-153, FR-160, FR-220 | F05 |
| MS-CUS-10 | FR-61, FR-190 | F13 |
| MS-CUS-11 | FR-194, FR-195 | F13 |
| MS-CUS-12 | FR-209 | F14 |
| MS-CUS-13 | FR-86 | F14 |