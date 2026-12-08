# LLD: Vehicle Owner Web Portal

## 1. Module Overview

| Item | Detail |
|------|--------|
| Portal | Vehicle Owner Portal |
| Route Prefix | `/owner` |
| Users | Vehicle owners, fleet owners |
| Main Features | Fleet & drivers, listings (incl. bulk), requests inbox with countdown, fleet map, earnings, expenses, reports |
| Tech | React SPA, React Query, STOMP.js, MUI, Google Maps JS API, Recharts, i18next |

---

## 2. Screen Catalogue

### 2.1 WS-OWN-01: Owner Dashboard
- **Route**: `/owner`
- **Main Contents**: Pending requests (with countdowns), active trips, today's earnings, document alerts, reliability score
- **APIs**: API-REQ-03, API-TRP-01, API-PAY-08, API-TRS-02
- **Requirements**: FR-71, FR-79 (owner view)
- **Components**: RequestInboxSummary, ActiveTripsList, EarningsCard, DocumentAlerts, ReliabilityScoreWidget
- **Real-time**: STOMP `/user/queue/requests` for request updates

### 2.2 WS-OWN-02: My Vehicles
- **Route**: `/owner/vehicles`
- **Main Contents**: List, add/edit/deactivate, documents, status, maintenance log
- **APIs**: API-FLT-01, 02, 05, 07, API-KYC-01
- **Requirements**: FR-12, FR-13, FR-15, FR-16
- **Components**: VehicleTable, VehicleForm (modal), DocumentUploader, MaintenanceLogTable
- **Validation**: Unique reg number, capacity > 0, deactivate blocked if BOOKED/ON_TRIP

### 2.3 WS-OWN-03: Bulk Upload
- **Route**: `/owner/vehicles/bulk`
- **Main Contents**: Template download, upload, job result
- **APIs**: API-FLT-06
- **Requirements**: W17
- **Components**: FileUploader, BulkJobStatus, ResultDownload

### 2.4 WS-OWN-04: My Drivers
- **Route**: `/owner/drivers`
- **Main Contents**: Invite, KYC status, link to vehicle, performance
- **APIs**: API-FLT-03, 04
- **Requirements**: FR-14
- **Components**: DriverTable, InviteDriverModal, DriverKYCStatus, VehicleLinkSelector

### 2.5 WS-OWN-05: Create / Edit Listing
- **Route**: `/owner/listings/new` | `/owner/listings/:id/edit`
- **Main Contents**: Vehicle, materials, quantity, FTL/PTL, price model, fixed/negotiable, inclusions, location (map), dates, routes, driver, **price suggestion panel**
- **APIs**: API-LST-01, 03, 08, API-PRC-01, API-MST-01
- **Requirements**: FR-90 – FR-100, FR-171, FR-177
- **Components**: ListingForm, MaterialMultiSelect, QuantityInputs, PriceModelSelector, MapLocationPicker, DateTimePickers, RouteSelector, DriverSelector, PriceSuggestionPanel
- **Validation**: Verified vehicle required, quantity ≤ capacity, dates valid

### 2.6 WS-OWN-06: My Listings
- **Route**: `/owner/listings`
- **Main Contents**: Active/paused/expired/pending review; pause/activate/renew/delete; feature (boost)
- **APIs**: API-LST-02, 04, 09, API-MON-02
- **Requirements**: FR-101, FR-103, FR-218
- **Components**: ListingTable, StatusBadge, ActionMenu (pause/activate/renew/delete/boost), FeaturedBadge

### 2.7 WS-OWN-07: Bulk Listing
- **Route**: `/owner/listings/bulk`
- **Main Contents**: Select vehicles + common fields
- **APIs**: API-LST-05
- **Requirements**: FR-102
- **Components**: VehicleMultiSelect, CommonFieldsForm, BulkPreview

### 2.8 WS-OWN-08: **Requests Inbox**
- **Route**: `/owner/requests`
- **Main Contents**: Tabs: New / On Hold / Decided; per request: customer, rating, pickup distance, drop, total km, material, qty, offered price, estimated earnings, **Accept / Reject (reason) / Will Be Back Soon**, live 30-min countdown, counter-offer
- **APIs**: API-REQ-03 – 06, 08, WS `/user/queue/requests`
- **Requirements**: FR-110, FR-124, FR-125, FR-126, FR-135 – FR-142
- **Components**: RequestTabs, RequestCard (with countdown timer), ActionButtons (Accept/Reject/Hold), CounterOfferModal, RejectReasonSelector
- **Real-time**: STOMP `/user/queue/requests` for new requests and status changes

### 2.9 WS-OWN-09: Load Board & Suggestions
- **Route**: `/owner/loads`
- **Main Contents**: Matching loads with match score, return-load suggestions, send quote
- **APIs**: API-LOAD-02, 03, API-PRC-04
- **Requirements**: FR-29, FR-112, FR-122, FR-123, FR-174
- **Components**: LoadBoardTable, MatchScoreIndicator, QuoteModal, ReturnLoadSuggestions

### 2.10 WS-OWN-10: Return-Load Listing
- **Route**: `/owner/return-load/:tripId`
- **Main Contents**: Prompt answer (Yes / No / Later); pre-filled editable listing; pre-announce
- **APIs**: API-TRP-13, API-LST-01
- **Requirements**: FR-114 – FR-117, FR-119, FR-129
- **Components**: ReturnLoadPrompt (Yes/No/Later), ReturnLoadForm (pre-filled), PreAnnounceToggle
- **Real-time**: Triggered by EVT-20 via notification

### 2.11 WS-OWN-11: Live Fleet Map
- **Route**: `/owner/fleet-map`
- **Main Contents**: All vehicles, colour by status, click → trip
- **APIs**: API-TRK-04, WS `/topic/fleet/{ownerId}`
- **Requirements**: FR-53
- **Components**: FleetMap (Google Maps), VehicleMarkers (colored by status), TripDetailPanel

### 2.12 WS-OWN-12: Trip Detail
- **Route**: `/owner/trips/:id`
- **Main Contents**: Timeline, live map, assign/reassign driver, documents, incidents, transshipment, expenses, cancel (preview), chat/call
- **APIs**: API-TRP-02, 03, 16, 19, 25, API-TRK-02, 03, API-DOC-01, API-CNL-01, 02, API-COM-01, 02
- **Requirements**: FR-33, FR-48, FR-54, FR-181, FR-185
- **Components**: TripTimeline, LiveTrackingMap, DriverAssignmentPanel, DocumentViewer, IncidentPanel, TransshipmentPanel, ExpensePanel, CancelPreviewModal, ChatPanel, MaskedCallButton

### 2.13 WS-OWN-13: Earnings, Escrow & Payouts
- **Route**: `/owner/earnings`
- **Main Contents**: Escrow per trip, payouts, platform invoices, bank account
- **APIs**: API-PAY-04, 05, 08, 09, API-MON-05
- **Requirements**: FR-71, FR-159, FR-160, FR-221
- **Components**: EscrowTable, PayoutHistory, PlatformInvoices, BankAccountForm

### 2.14 WS-OWN-14: Expenses & Driver Advances
- **Route**: `/owner/expenses`
- **Main Contents**: Expense list/approve, advances, settlement, FASTag, driver payments
- **APIs**: API-EXP-01, 02, 05, 06
- **Requirements**: FR-201 – FR-203, FR-206
- **Components**: ExpenseTable, ApproveExpenseModal, AdvancePanel, TollTransactions, DriverPaymentForm

### 2.15 WS-OWN-15: Owner Reports
- **Route**: `/owner/reports`
- **Main Contents**: Trips, earnings, utilization, driver performance, fuel, profit, return-load utilization, response metrics; export
- **APIs**: API-RPT-02, 04, 05, API-EXP-03, 04
- **Requirements**: FR-87, FR-131, FR-144, FR-204, FR-205, FR-207
- **Components**: ReportSelector, ReportTable, ExportButtons, ScheduleReportModal

### 2.16 WS-OWN-16: Demand Heatmap & Price Alerts
- **Route**: `/owner/demand`
- **Main Contents**: Heatmap (24/48/72 h), alerts per route
- **APIs**: API-PRC-03, 05
- **Requirements**: FR-173, FR-175
- **Components**: HeatmapMap (H3 hexagons), PriceAlertForm, AlertList

### 2.17 WS-OWN-17: Reliability & Badges
- **Route**: `/owner/trust`
- **Main Contents**: Score breakdown, badges, warnings/sanctions
- **APIs**: API-TRS-02
- **Requirements**: FR-161, FR-162
- **Components**: ScoreBreakdown, BadgeDisplay, WarningBanner

### 2.18 WS-OWN-18: Claims & Disputes
- **Route**: `/owner/claims`
- **Main Contents**: Claims against the owner, respond with evidence, cancellation disputes
- **APIs**: API-CLM-02, 03, API-CNL-03
- **Requirements**: FR-152, FR-195
- **Components**: ClaimsTable, ClaimDetailModal, EvidenceUploader, DisputeForm

### 2.19 WS-OWN-19: Plans & Referral
- **Route**: `/owner/plans`
- **Main Contents**: Subscription plans, buy/renew, referral code
- **APIs**: API-MON-01, 03
- **Requirements**: FR-217, FR-219
- **Components**: PlanCards, SubscribeModal, ReferralCodeDisplay

### 2.20 WS-OWN-20: Owner Settings
- **Route**: `/owner/settings`
- **Main Contents**: Auto-list return load, default pickup radius, home base, payout frequency
- **APIs**: API-USR-02, API-PAY-09
- **Requirements**: FR-118
- **Components**: SettingsForm (toggle auto-list, radius input, map for home base, payout frequency selector)

---

## 3. Shared Components

### 3.1 Layout
- **Sidebar Navigation**: Dashboard, Vehicles, Drivers, Listings, Requests, Loads, Return Load, Fleet Map, Trips, Earnings, Expenses, Reports, Demand, Trust, Claims, Plans, Settings
- **Header**: User avatar, role switcher (if multiple roles), notifications bell, language selector
- **Responsive**: Collapsible sidebar on mobile, drawer navigation

### 3.2 Real-time Infrastructure
- **STOMP Client**: Auto-reconnect, subscription management
- **Topics**: `/user/queue/requests`, `/topic/fleet/{ownerId}`, `/topic/trip/{tripId}/location`
- **Fallback**: 15s polling via React Query

### 3.3 Form Validation
- **React Hook Form** + **Zod** schemas
- **Server error mapping**: Map Problem Details `code` to field errors

### 3.4 Map Integration
- **Google Maps JS API**: Loaded via script tag with API key
- **Components**: MapLocationPicker, LiveTrackingMap, FleetMap, HeatmapMap
- **Markers**: Custom icons per vehicle status

---

## 4. State Management

### 4.1 React Query
- **Queries**: Cached per screen, invalidated on mutations
- **Mutations**: Optimistic updates for listings, requests
- **Keys**: Structured by entity (`['listings', 'mine']`, `['requests', 'inbox']`)

### 4.2 Local State
- **React Context**: User session, feature flags, theme
- **URL State**: Filters, pagination, tabs via query params

---

## 5. Routing & Navigation

```typescript
// Route structure
/owner                    → Dashboard
/owner/vehicles           → Vehicles list
/owner/vehicles/bulk      → Bulk upload
/owner/drivers            → Drivers
/owner/listings/new       → Create listing
/owner/listings/:id/edit  → Edit listing
/owner/listings           → My listings
/owner/listings/bulk      → Bulk listing
/owner/requests           → Requests inbox
/owner/loads              → Load board
/owner/return-load/:tripId → Return load prompt
/owner/fleet-map          → Fleet map
/owner/trips/:id          → Trip detail
/owner/earnings           → Earnings
/owner/expenses           → Expenses
/owner/reports            → Reports
/owner/demand             → Demand heatmap
/owner/trust              → Reliability
/owner/claims             → Claims
/owner/plans              → Plans
/owner/settings           → Settings
```

---

## 6. Error Handling

- **Global Error Boundary**: Catches render errors, shows fallback UI
- **API Errors**: React Query `onError` → toast with localized message
- **Problem Details Codes**: Map to user-friendly messages (e.g., `ERR-LST-VEHICLE_NOT_VERIFIED` → "Please complete vehicle KYC first")
- **Network Errors**: Retry with exponential backoff, offline banner

---

## 7. Accessibility

- **WCAG 2.1 AA**: Semantic HTML, ARIA labels, focus management
- **Color Contrast**: MUI theme meets AA ratios
- **Keyboard Navigation**: All interactive elements reachable
- **Screen Readers**: Live regions for countdown timers, notifications

---

## 8. Internationalization

- **i18next**: Translation keys per screen
- **Languages**: English, Hindi, + regional (te, ta, kn, mr, bn)
- **RTL Ready**: CSS logical properties
- **Date/Number/Currency**: Locale-aware formatting

---

## 9. Testing

### 9.1 Unit Tests
- Components with React Testing Library + Vitest
- Custom hooks, utilities

### 9.2 Integration Tests
- Screen flows with MSW (Mock Service Worker)
- Real-time STOMP simulation

### 9.3 E2E Tests
- Playwright + Cucumber
- Critical paths: Create listing → Receive request → Accept → Trip → POD

---

## 10. Traceability

| Screen | Requirements | APIs |
|--------|--------------|------|
| WS-OWN-01 | FR-71, FR-79 | API-REQ-03, API-TRP-01, API-PAY-08, API-TRS-02 |
| WS-OWN-02 | FR-12, FR-13, FR-15, FR-16 | API-FLT-01, 02, 05, 07, API-KYC-01 |
| WS-OWN-03 | W17 | API-FLT-06 |
| WS-OWN-04 | FR-14 | API-FLT-03, 04 |
| WS-OWN-05 | FR-90 – FR-100, FR-171, FR-177 | API-LST-01, 03, 08, API-PRC-01, API-MST-01 |
| WS-OWN-06 | FR-101, FR-103, FR-218 | API-LST-02, 04, 09, API-MON-02 |
| WS-OWN-07 | FR-102 | API-LST-05 |
| WS-OWN-08 | FR-110, FR-124, FR-125, FR-126, FR-135 – FR-142 | API-REQ-03 – 06, 08, STOMP |
| WS-OWN-09 | FR-29, FR-112, FR-122, FR-123, FR-174 | API-LOAD-02, 03, API-PRC-04 |
| WS-OWN-10 | FR-114 – FR-117, FR-119, FR-129 | API-TRP-13, API-LST-01 |
| WS-OWN-11 | FR-53 | API-TRK-04, STOMP |
| WS-OWN-12 | FR-33, FR-48, FR-54, FR-181, FR-185 | API-TRP-02, 03, 16, 19, 25, API-TRK-02, 03, API-DOC-01, API-CNL-01, 02, API-COM-01, 02 |
| WS-OWN-13 | FR-71, FR-159, FR-160, FR-221 | API-PAY-04, 05, 08, 09, API-MON-05 |
| WS-OWN-14 | FR-201 – FR-203, FR-206 | API-EXP-01, 02, 05, 06 |
| WS-OWN-15 | FR-87, FR-131, FR-144, FR-204, FR-205, FR-207 | API-RPT-02, 04, 05, API-EXP-03, 04 |
| WS-OWN-16 | FR-173, FR-175 | API-PRC-03, 05 |
| WS-OWN-17 | FR-161, FR-162 | API-TRS-02 |
| WS-OWN-18 | FR-152, FR-195 | API-CLM-02, 03, API-CNL-03 |
| WS-OWN-19 | FR-217, FR-219 | API-MON-01, 03 |
| WS-OWN-20 | FR-118 | API-USR-02, API-PAY-09 |