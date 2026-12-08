# LLD: Customer (Goods Owner) Web Portal

## 1. Module Overview

| Item | Detail |
|------|--------|
| Portal | Customer Portal |
| Route Prefix | `/customer` |
| Users | Goods owners (individuals & small businesses) |
| Main Features | Search/book, request status, tracking, payments/escrow, documents, claims, reports |
| Tech | React SPA, React Query, STOMP.js, MUI, Google Maps JS API, Recharts, i18next |

---

## 2. Screen Catalogue

### 2.1 WS-CUS-01: Customer Home
- **Route**: `/customer`
- **Main Contents**: Search box, post load, active shipments, pending requests
- **APIs**: API-TRP-01, API-REQ-03
- **Requirements**: FR-18
- **Components**: SearchHero, PostLoadButton, ActiveShipmentsList, PendingRequestsList

### 2.2 WS-CUS-02: Search Vehicles
- **Route**: `/customer/search`
- **Main Contents**: Filters (location+radius, destination, date, material, qty, vehicle type, FTL/PTL, price), list + map, sort, return-load badge, saved searches
- **APIs**: API-LST-06, 10
- **Requirements**: FR-105, FR-106, FR-113, FR-120, FR-164
- **Components**: SearchFilters, ResultsToggle (List/Map), VehicleList, VehicleMap, SortDropdown, SaveSearchButton, ReturnLoadBadge

### 2.3 WS-CUS-03: Listing Detail
- **Route**: `/customer/listings/:id`
- **Main Contents**: Vehicle, owner badges & rating, materials, capacity, price breakdown, availability
- **APIs**: API-LST-07, API-TRS-01, API-RAT-02
- **Requirements**: FR-91, FR-107, FR-161
- **Components**: VehicleDetails, OwnerProfile, MaterialsTags, CapacityDisplay, PriceBreakdown, AvailabilityPanel, RequestButton

### 2.4 WS-CUS-04: Booking Request Wizard (≤ 5 steps)
- **Route**: `/customer/request/new`
- **Main Contents**: 
  1. **Locations**: Pickup/drops (map, saved, multi-stop)
  2. **Goods**: Material, qty, dims, handling, photos, value, restricted declaration
  3. **Schedule**: Instant/Scheduled/Recurring
  4. **Consignee**: Name, phone, from contacts
  5. **Review**: Vehicle suggestion, price + taxes, typical price, insurance, counter-offer, approval note
- **APIs**: API-REQ-09, 01, API-REQ-08, API-PRC-02, API-CLM-05, API-FILE-01
- **Requirements**: FR-18 – FR-25, FR-27, FR-31, FR-108, FR-109, FR-121, FR-170, FR-172, FR-198, NFR-08
- **Components**: Stepper, LocationStep (MapPicker, SavedAddresses, MultiStop), GoodsStep (MaterialSelect, QuantityInputs, HandlingCheckboxes, PhotoUploader, ValueInput, RestrictedGoodsCheckbox), ScheduleStep (DateTimePicker, RecurringOptions), ConsigneeStep (ContactPicker, ManualEntry), ReviewStep (VehicleSuggestion, PriceBreakdown, TypicalPrice, InsuranceToggle, CounterOfferInput, ApprovalBanner)

### 2.5 WS-CUS-05: My Loads & Quotes
- **Route**: `/customer/loads`
- **Main Contents**: Post load requirement, quotes received, accept quote
- **APIs**: API-LOAD-01, 02, 04
- **Requirements**: FR-29, FR-112
- **Components**: LoadForm, LoadsTable, QuotesTable, AcceptQuoteButton

### 2.6 WS-CUS-06: Request Status
- **Route**: `/customer/requests/:id`
- **Main Contents**: Status chip, **30-min countdown when On Hold**, cancel request, alternatives on reject/expiry
- **APIs**: API-REQ-02, 07, WS `/topic/request/{id}`
- **Requirements**: FR-133, FR-138, FR-140
- **Components**: StatusChip, CountdownTimer (uses serverTime offset), CancelButton, AlternativesList
- **Real-time**: STOMP `/topic/request/{id}` for status updates

### 2.7 WS-CUS-07: My Shipments
- **Route**: `/customer/shipments`
- **Main Contents**: List with status filters
- **APIs**: API-TRP-01
- **Requirements**: FR-86
- **Components**: ShipmentTabs (Active/Completed/Cancelled), ShipmentsTable, StatusFilter

### 2.8 WS-CUS-08: Shipment Detail & Live Tracking
- **Route**: `/customer/shipments/:id`
- **Main Contents**: Live map, ETA, route, timeline, driver card (masked call), pickup OTP/QR, share link, alerts, modify, cancel with charge preview, chat
- **APIs**: API-TRP-02, 14, 15, 16, 24, API-TRK-02, API-CNL-01, 02, API-COM-01, 02
- **Requirements**: FR-26, FR-36, FR-39, FR-43 – FR-48, FR-52, FR-145 – FR-147
- **Components**: LiveTrackingMap (STOMP `/topic/trip/{id}/location`), ETADisplay, RouteDisplay, Timeline, DriverCard, PickupOTPDisplay (large + QR), ShareLinkButton, AlertsPanel, ModifyModal, CancelPreviewModal, ChatPanel
- **Real-time**: STOMP for location, ETA, alerts

### 2.9 WS-CUS-09: Payments & Escrow
- **Route**: `/customer/payments`
- **Main Contents**: Pay advance/balance, escrow status, invoices, refunds, wallet, loyalty
- **APIs**: API-PAY-01, 04, 07, 10, API-MON-04
- **Requirements**: FR-68 – FR-72, FR-153, FR-156, FR-160, FR-220
- **Components**: PayAdvanceButton (30-min countdown), EscrowStatusCard, InvoicesTable, RefundsTable, WalletBalance, LoyaltyPoints

### 2.10 WS-CUS-10: Trip Documents
- **Route**: `/customer/documents`
- **Main Contents**: LR, e-way bill, invoice, POD, pack download, bulk download
- **APIs**: API-DOC-01, 02, 06
- **Requirements**: FR-61, FR-190, W20
- **Components**: DocumentsTable, DocumentViewer, PackDownloadButton, BulkDownloadModal

### 2.11 WS-CUS-11: Rate & Review
- **Route**: `/customer/ratings`
- **Main Contents**: Rate owner/driver after delivery
- **APIs**: API-RAT-01
- **Requirements**: FR-74
- **Components**: RatingForm (stars, tags, comment), RatingHistory

### 2.12 WS-CUS-12: Claims
- **Route**: `/customer/claims`
- **Main Contents**: Raise claim (within window), evidence, status
- **APIs**: API-CLM-01, 02
- **Requirements**: FR-194, FR-195, FR-199
- **Components**: ClaimForm, ClaimsTable, ClaimDetailModal, EvidenceUploader

### 2.13 WS-CUS-13: Customer Reports
- **Route**: `/customer/reports`
- **Main Contents**: Shipment history, spend, on-time %; export; schedule
- **APIs**: API-RPT-01, 04, 05
- **Requirements**: FR-86, FR-89
- **Components**: ReportSelector, ReportTable, ExportButtons, ScheduleReportModal

---

## 3. Shared Components

### 3.1 Layout
- **Sidebar Navigation**: Home, Search, Loads, Requests, Shipments, Payments, Documents, Ratings, Claims, Reports
- **Header**: User avatar, notifications, language selector

### 3.2 Real-time Infrastructure
- **STOMP Topics**: `/topic/trip/{id}/location`, `/topic/request/{id}`, `/user/queue/chat`
- **Fallback**: 15s polling

### 3.3 Map Integration
- **Components**: SearchMap, LiveTrackingMap, MultiStopMap
- **Markers**: Pickup (green), Drops (red), Vehicle (blue, animated)

---

## 4. State Management

- **React Query**: Queries per screen, invalidation on mutations
- **Wizard State**: React Context for multi-step form data
- **URL State**: Search filters, pagination via query params

---

## 5. Routing

```typescript
/customer                    → Home
/customer/search             → Search vehicles
/customer/listings/:id       → Listing detail
/customer/request/new        → Booking wizard
/customer/loads              → My loads & quotes
/customer/requests/:id       → Request status
/customer/shipments          → My shipments
/customer/shipments/:id      → Shipment detail & tracking
/customer/payments           → Payments & escrow
/customer/documents          → Trip documents
/customer/ratings            → Rate & review
/customer/claims             → Claims
/customer/reports            → Reports
```

---

## 6. Error Handling

- **Wizard Validation**: Client-side mirrors server; inline errors on step
- **API Errors**: Problem Details mapping to toast/field errors
- **Offline**: Draft auto-saved to localStorage

---

## 7. Accessibility

- **WCAG 2.1 AA**: 5-step wizard with clear progress, large touch targets
- **Countdown Timer**: Live region for screen readers
- **Map**: Keyboard navigation, ARIA labels

---

## 8. Traceability

| Screen | Requirements | APIs |
|--------|--------------|------|
| WS-CUS-01 | FR-18 | API-TRP-01, API-REQ-03 |
| WS-CUS-02 | FR-105, FR-106, FR-113, FR-120, FR-164 | API-LST-06, 10 |
| WS-CUS-03 | FR-91, FR-107, FR-161 | API-LST-07, API-TRS-01, API-RAT-02 |
| WS-CUS-04 | FR-18 – FR-25, FR-27, FR-31, FR-108, FR-109, FR-121, FR-170, FR-172, FR-198, NFR-08 | API-REQ-09, 01, 08, API-PRC-02, API-CLM-05, API-FILE-01 |
| WS-CUS-05 | FR-29, FR-112 | API-LOAD-01, 02, 04 |
| WS-CUS-06 | FR-133, FR-138, FR-140 | API-REQ-02, 07, STOMP |
| WS-CUS-07 | FR-86 | API-TRP-01 |
| WS-CUS-08 | FR-26, FR-36, FR-39, FR-43 – FR-48, FR-52, FR-145 – FR-147 | API-TRP-02, 14, 15, 16, 24, API-TRK-02, API-CNL-01, 02, API-COM-01, 02 |
| WS-CUS-09 | FR-68 – FR-72, FR-153, FR-156, FR-160, FR-220 | API-PAY-01, 04, 07, 10, API-MON-04 |
| WS-CUS-10 | FR-61, FR-190, W20 | API-DOC-01, 02, 06 |
| WS-CUS-11 | FR-74 | API-RAT-01 |
| WS-CUS-12 | FR-194, FR-195, FR-199 | API-CLM-01, 02 |
| WS-CUS-13 | FR-86, FR-89 | API-RPT-01, 04, 05 |