# Module-Wise User Stories: Financials, B2B, Admin & Reports (`M14`–`M25`)

**Platform:** TransTrack — 100% Open-Source Goods Transport & Vehicle Booking Platform  
**Architecture Alignment:** [HLD.md](../HLD.md) & [LLD.md](../LLD.md) (`com.transtrack.core.*` Spring Boot 3.x Modulith + `M11` Tracking Service)  
**Scope:** 12 Modules (`M14`–`M25`) | **Total Stories:** 29

---

## Summary Table

| Module | Name | Story Count | Story IDs |
| :--- | :--- | :---: | :--- |
| **M14** | Payments & Escrow | 3 | `US-M14-01` .. `US-M14-03` |
| **M15** | Cancellation & Refunds | 2 | `US-M15-01` .. `US-M15-02` |
| **M16** | Claims & Disputes | 2 | `US-M16-01` .. `US-M16-02` |
| **M17** | Digital Documents & Public Share | 3 | `US-M17-01` .. `US-M17-03` |
| **M18** | Dynamic Pricing & Negotiation | 3 | `US-M18-01` .. `US-M18-03` |
| **M19** | Trust, Safety & Anti-Fraud | 2 | `US-M19-01` .. `US-M19-02` |
| **M20** | Driver & Trip Expenses | 2 | `US-M20-01` .. `US-M20-02` |
| **M21** | B2B Corporate & Partner ERP | 3 | `US-M21-01` .. `US-M21-03` |
| **M22** | Monetization & Commissions | 2 | `US-M22-01` .. `US-M22-02` |
| **M23** | Ratings & Reviews | 2 | `US-M23-01` .. `US-M23-02` |
| **M24** | Admin Control Tower & Ops | 3 | `US-M24-01` .. `US-M24-03` |
| **M25** | Analytics & Reports | 2 | `US-M25-01` .. `US-M25-02` |

---

## M14-Payments: Escrow, Payouts & Corporate Billing

### US-M14-01
- **Story ID:** `US-M14-01`
- **Title & Priority:** Fund Trip Escrow on Booking Acceptance (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Customer Portal (`/customer`), Customer App (Flutter), Business Portal (`/business`)
- **User Story:** As a `CUSTOMER` or `BIZ_FINANCE`, I want my booking payment to be securely held in platform escrow once the Vehicle Owner accepts my request, so that my funds are protected until the goods are safely delivered.
- **Acceptance Criteria:**
  - **Given** a `booking_requests` record transitions to `ACCEPTED` and a `shipments` + `trips` record is created,
  - **When** the customer completes payment checkout (or corporate credit is reserved),
  - **Then** an immutable `ESCROW_HOLD` ledger entry is recorded in PostgreSQL, `Idempotency-Key` prevents duplicate charges, and the shipment is marked funded for pickup.
- **Technical Notes:** Module `M14-Payments`. Integrates with `M08-Request` (`RequestAcceptedEvent` `EVT-11`) and `M10-Trip`. Uses PostgreSQL 16 ACID double-entry ledger tables and open-source payment gateway webhook adapters behind Traefik TLS.

### US-M14-02
- **Story ID:** `US-M14-02`
- **Title & Priority:** Automated Escrow Release & Owner Payout on POD (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Owner App (Flutter)
- **User Story:** As an `OWNER`, I want the escrowed trip amount (net of platform commission) to be automatically released to my payout ledger when the Driver submits a valid Delivery OTP and POD, so that I get paid promptly without manual follow-up.
- **Acceptance Criteria:**
  - **Given** a trip has `pods.remarks = 'OK'` and `trips.status = 'DELIVERED'` verified via `delivery_otp_hash`,
  - **When** `TripDeliveredEvent` (`EVT-20`) is consumed by `M14-Payments`,
  - **Then** the escrow is released, platform commission from `M22` is deducted, an `OWNER_PAYOUT` ledger entry is created, and `trips.status` transitions to `COMPLETED`.
- **Technical Notes:** Module `M14-Payments`. Event-driven via Apache Kafka (`EVT-20`) with idempotent consumer guard in Spring Boot Modulith; if `pods.remarks` is `DAMAGED`/`SHORT`/`WET`/`TAMPERED`, payout is paused pending `M16-Claims`.

### US-M14-03
- **Story ID:** `US-M14-03`
- **Title & Priority:** Corporate Monthly Consolidated Invoicing & Ledger Reconciliation (`P1`) | **Story Points:** `3` | **Target Portal/App:** Business Portal (`/business`), Admin Portal (`/admin`)
- **User Story:** As a `BIZ_FINANCE` user, I want to view an itemized monthly statement of all corporate shipments, escrow holds, and refunds, so that I can reconcile transport spend against our ERP.
- **Acceptance Criteria:**
  - **Given** a corporate account (`company_id`) has completed or cancelled shipments in a billing cycle,
  - **When** `BIZ_FINANCE` opens the Billing & Ledger tab in `/business`,
  - **Then** the system displays all line-item ledger entries (`ESCROW_HOLD`, `ESCROW_RELEASE`, `REFUND`, `CANCELLATION_FEE`) with downloadable invoice summaries.
- **Technical Notes:** Module `M14-Payments` integrating with `M21-Business` (`company_id`) and `M17-Documents` (OpenPDF invoice generation stored in MinIO).

---

## M15-Cancellation: Policies, Fees & Capacity Release

### US-M15-01
- **Story ID:** `US-M15-01`
- **Title & Priority:** Customer Booking Cancellation & Tiered Refund (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Customer Portal (`/customer`), Customer App (Flutter), Business Portal (`/business`)
- **User Story:** As a `CUSTOMER`, I want to cancel an accepted booking prior to pickup and see the exact cancellation fee and refund amount before confirming, so that I can handle schedule changes transparently.
- **Acceptance Criteria:**
  - **Given** a trip is in `CREATED`, `DRIVER_ASSIGNED`, or `EN_ROUTE_TO_PICKUP` (before `PICKED_UP`),
  - **When** the customer clicks "Cancel Booking" and confirms the displayed tiered fee,
  - **Then** `M15` calculates the refund, triggers `M14` partial/full escrow refund, updates `shipments.status = 'CANCELLED'`, and restores `listings.remaining_kg` / `vehicles.status = 'AVAILABLE'`.
- **Technical Notes:** Module `M15-Cancellation`. Uses `SELECT ... FOR UPDATE` on `listings` and `trips` to prevent race conditions with driver pickup confirmation (`M10`).

### US-M15-02
- **Story ID:** `US-M15-02`
- **Title & Priority:** Owner-Initiated Cancellation Penalty & Full Customer Refund (`P1`) | **Story Points:** `3` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Admin Portal (`/admin`)
- **User Story:** As an `ADMIN_OPS` or `CUSTOMER`, I want Owner-initiated cancellations after acceptance to issue a 100% refund to the customer and record a reliability penalty on the Owner, so that marketplace trust is maintained.
- **Acceptance Criteria:**
  - **Given** an `OWNER` cancels an `ACCEPTED` trip before `PICKED_UP`,
  - **When** the cancellation is processed,
  - **Then** `M14` refunds 100% of escrow to the customer, `M15` records a cancellation strike in `M19-Trust`, and an alert is pushed to `/admin` Control Tower.
- **Technical Notes:** Module `M15-Cancellation`. Emits Kafka cancellation event consumed by `M14-Payments`, `M19-Trust`, and `M13-Notifications`.

---

## M16-Claims: Cargo Damage, Shortage & Dispute Resolution

### US-M16-01
- **Story ID:** `US-M16-01`
- **Title & Priority:** Raise Cargo Damage or Shortage Claim from POD (`P1`) | **Story Points:** `5` | **Target Portal/App:** Customer Portal (`/customer`), Business Portal (`/business`)
- **User Story:** As a `CUSTOMER` or `BIZ_BOOKER`, I want to raise a cargo claim with supporting photos whenever the POD remarks indicate `DAMAGED`, `SHORT`, `WET`, or `TAMPERED`, so that escrow is held while the issue is investigated.
- **Acceptance Criteria:**
  - **Given** a trip is `DELIVERED` with `pods.remarks != 'OK'` (or within the configured claim window),
  - **When** the customer submits a claim with description, claimed amount, and photo evidence,
  - **Then** `M16` creates a `CLAIM_OPEN` record, uploads evidence to MinIO, and instructs `M14` to freeze `OWNER_PAYOUT` until resolution.
- **Technical Notes:** Module `M16-Claims`. Uses MinIO pre-signed URLs for secure evidence upload and PostgreSQL transactional state lock on `M14` escrow release.

### US-M16-02
- **Story ID:** `US-M16-02`
- **Title & Priority:** Admin Claim Investigation & Split Escrow Settlement (`P1`) | **Story Points:** `5` | **Target Portal/App:** Admin Portal (`/admin`)
- **User Story:** As an `ADMIN_SUPPORT` or `ADMIN_FINANCE` user, I want to review POD photos, TimescaleDB trip telemetry/alerts, and resolve a claim with a split settlement, so that disputes are closed fairly and audibly.
- **Acceptance Criteria:**
  - **Given** an open claim in `/admin`,
  - **When** the admin inspects `pods`, `tracking_alerts`, and `location_pings` replay and approves a settlement (e.g., 30% refund to customer, 70% payout to owner),
  - **Then** `M16` marks the claim `RESOLVED`, triggers `M14` split ledger transfers, and transitions `trips.status` to `COMPLETED`.
- **Technical Notes:** Module `M16-Claims`. Reads historical breadcrumbs from TimescaleDB (`location_pings`) and POD artifacts from MinIO; enforces immutable audit log in `M24-Admin`.

---

## M17-Documents: Digital LR/Bilty, Public Verification & Live Share

### US-M17-01
- **Story ID:** `US-M17-01`
- **Title & Priority:** Auto-Generate Digital LR (Lorry Receipt / Bilty) PDF (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Driver App (Flutter), Customer Portal (`/customer`)
- **User Story:** As an `OWNER` or `DRIVER`, I want a tamper-evident Digital LR (Bilty) PDF with a unique verification QR code to be generated upon Pickup Confirmation, so that we operate paperlessly and pass highway inspections.
- **Acceptance Criteria:**
  - **Given** a driver confirms Pickup OTP (`trips.status = 'PICKED_UP'`),
  - **When** `M17-Documents` receives the pickup event,
  - **Then** it generates a PDF LR containing shipment, vehicle, driver, and consignee details plus a QR code pointing to `/verify/{code}`, stores it in MinIO, and exposes a pre-signed download link.
- **Technical Notes:** Module `M17-Documents`. Uses 100% open-source **OpenPDF** (or Flying Saucer) + **ZXing** for QR code generation and **MinIO** private bucket storage.

### US-M17-02
- **Story ID:** `US-M17-02`
- **Title & Priority:** Public QR Verification of Digital LR & POD (`/verify/{code}`) (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Public Pages (`/verify/{code}`)
- **User Story:** As a `PUBLIC` consignee or inspector, I want to scan the QR code on an LR or POD and view its verified authenticity on `/verify/{code}` without logging in, so that I can confirm the document is genuine.
- **Acceptance Criteria:**
  - **Given** a valid verification code `{code}` embedded in an LR or POD QR code,
  - **When** anyone opens `/verify/{code}` in a browser,
  - **Then** the Thymeleaf SSR page displays document status (`VALID` / `REVOKED`), vehicle registration, trip status, and SHA-256 checksum match without exposing private PII.
- **Technical Notes:** Module `M17-Documents`. Served via Spring Boot **Thymeleaf SSR** behind Traefik with rate limiting; zero proprietary auth required.

### US-M17-03
- **Story ID:** `US-M17-03`
- **Title & Priority:** Shareable Public Live Tracking Link (`/track/{token}`) (`P1`) | **Story Points:** `2` | **Target Portal/App:** Public Pages (`/track/{token}`), Customer Portal (`/customer`)
- **User Story:** As a `CUSTOMER` or `OWNER`, I want to generate a time-limited `/track/{token}` link for my consignee, so that they can watch the live vehicle location and ETA on an OpenStreetMap view without creating an account.
- **Acceptance Criteria:**
  - **Given** an active trip (`PICKED_UP` or `IN_TRANSIT`),
  - **When** the customer clicks "Share Tracking Link" and sends `/track/{token}` to the consignee,
  - **Then** opening the link renders a Leaflet/OSM map subscribed to STOMP `/topic/trip/{tripId}/location`, and the token auto-expires after `DELIVERED`.
- **Technical Notes:** Module `M17-Documents` + `M11-Tracking`. Thymeleaf SSR page + Leaflet/OpenStreetMap + WebSocket STOMP (`<= 2s` live update SLA).

---

## M18-Pricing: OSRM Fare Quotes, Guardrails & Counter-Offers

### US-M18-01
- **Story ID:** `US-M18-01`
- **Title & Priority:** OSRM Road-Distance Fare Estimation (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Customer Portal (`/customer`), Vehicle Owner Portal (`/owner`), Customer App (Flutter)
- **User Story:** As a `CUSTOMER`, I want to see an accurate road-distance and fare estimate calculated from my pickup and drop locations before sending a booking request, so that I know the expected cost upfront.
- **Acceptance Criteria:**
  - **Given** a `listing` with `price_model` (`PER_TRIP`, `PER_TON`, `PER_KM`, `PER_PACKAGE`) and `price_amount`,
  - **When** the customer selects pickup and drop coordinates,
  - **Then** `M18` queries OSRM `/route/v1/driving/{pickup};{drop}` for `distance_km` and `duration_min` and returns the itemized estimated fare.
- **Technical Notes:** Module `M18-Pricing`. Uses self-hosted **OSRM (Open Source Routing Machine)** + OpenStreetMap data; caches route quotes in Redis 7 to reduce OSRM load.

### US-M18-02
- **Story ID:** `US-M18-02`
- **Title & Priority:** Return-Load Discount & Corridor Rate Configuration (`P1`) | **Story Points:** `3` | **Target Portal/App:** Admin Portal (`/admin`), Vehicle Owner Portal (`/owner`)
- **User Story:** As an `ADMIN_FINANCE` user, I want to configure suggested discount bands for `RETURN_LOAD` listings, so that Owners price return trips competitively to avoid empty backhauls.
- **Acceptance Criteria:**
  - **Given** an `OWNER` answers `YES` to the `M09` Return-Load prompt after delivery,
  - **When** the pre-filled `RETURN_LOAD` listing form opens,
  - **Then** `M18` suggests a discounted `price_amount` based on the configured `RETURN_LOAD` band (editable by the Owner).
- **Technical Notes:** Module `M18-Pricing` integrating with `M09-ReturnLoad` (`POST /api/v1/trips/{tripId}/return-load`).

### US-M18-03
- **Story ID:** `US-M18-03`
- **Title & Priority:** Counter-Offer Price Negotiation Within Guardrails (`P1`) | **Story Points:** `3` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Customer Portal (`/customer`)
- **User Story:** As an `OWNER`, I want to send a Counter-Offer price on a booking request within platform min/max guardrails, so that I can negotiate fair rates for difficult routes or loads.
- **Acceptance Criteria:**
  - **Given** a `booking_requests` record is in `REQUESTED` or `ON_HOLD`,
  - **When** the Owner submits a counter-offer `offered_price` within `M18` guardrails,
  - **Then** the Customer is notified via `M13` to accept or reject the counter-offer before `response_deadline` expires.
- **Technical Notes:** Module `M18-Pricing` + `M08-Request`. Enforces `response_deadline` via Quartz `ResponseWindowExpiryJob` (`JOB-03`).

---

## M19-Trust: Anti-Fraud GPS Checks & Trust Scoring

### US-M19-01
- **Story ID:** `US-M19-01`
- **Title & Priority:** Anti-Fraud Mock GPS (`is_mock`) & Anomaly Trust Scoring (`P1`) | **Story Points:** `3` | **Target Portal/App:** Admin Portal (`/admin`), Driver App (Flutter)
- **User Story:** As an `ADMIN_OPS` user, I want the system to detect mock-location GPS pings (`is_mock = true`) and repeated route deviations to lower a driver/vehicle's trust score, so that GPS spoofing is caught early.
- **Acceptance Criteria:**
  - **Given** `M11-Tracking` ingests `location_pings` with `is_mock = true` or emits `DEVIATION` / `GPS_LOST` `tracking_alerts` to Kafka,
  - **When** `M19-Trust` consumes those events,
  - **Then** it increments the risk counter, lowers the entity's trust score, and raises a fraud alert on `/admin` Control Tower.
- **Technical Notes:** Module `M19-Trust`. Consumes `LocationUpdatedEvent` (`EVT-30`) and tracking alert events from Apache Kafka; stores trust audit trail in PostgreSQL.

### US-M19-02
- **Story ID:** `US-M19-02`
- **Title & Priority:** Verified Trust Badge & KYC Compliance Gate (`P1`) | **Story Points:** `3` | **Target Portal/App:** Customer Portal (`/customer`), Vehicle Owner Portal (`/owner`)
- **User Story:** As a `CUSTOMER`, I want to see a "Verified & Trusted" badge on listings whose Owner, Vehicle, and Driver have passed KYC and maintain a high trust score, so that I can book with confidence.
- **Acceptance Criteria:**
  - **Given** an Owner has `vehicles.is_verified = true`, linked `drivers.kyc_status = 'VERIFIED'`, and `M19` trust score `>= 80`,
  - **When** their listing appears in `GET /api/v1/listings/search`,
  - **Then** the API returns `trustBadge: true` and the UI displays the Verified badge.
- **Technical Notes:** Module `M19-Trust` reading `M03-KYC` and `M04-Fleet` state; cached in Redis with event-driven invalidation on KYC/trust changes.

---

## M20-Expenses: Driver Trip Expenses & Profitability

### US-M20-01
- **Story ID:** `US-M20-01`
- **Title & Priority:** Driver Trip Expense Logging with Receipt Upload (`P1`) | **Story Points:** `3` | **Target Portal/App:** Driver App (Flutter), Vehicle Owner Portal (`/owner`)
- **User Story:** As a `DRIVER`, I want to log fuel, toll, and weighbridge expenses with a receipt photo during an active trip, so that my Vehicle Owner can reimburse or account for them accurately.
- **Acceptance Criteria:**
  - **Given** a trip is in `PICKED_UP`, `IN_TRANSIT`, or `DELIVERED`,
  - **When** the Driver submits an expense (`FUEL`, `TOLL`, `WEIGHBRIDGE`, `OTHER`) with amount and receipt photo,
  - **Then** the receipt is uploaded to MinIO and the expense appears in the Owner's trip expense queue as `PENDING_APPROVAL`.
- **Technical Notes:** Module `M20-Expenses`. Uses MinIO pre-signed URLs for Flutter Driver App uploads; offline queue supported in Flutter SQLite/Hive when network is unavailable.

### US-M20-02
- **Story ID:** `US-M20-02`
- **Title & Priority:** Owner Trip Net Profit & Expense Breakdown (`P2`) | **Story Points:** `3` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Owner App (Flutter)
- **User Story:** As an `OWNER`, I want to approve or reject driver-submitted expenses and view net profit per trip, so that I know the true margin of each regular and return-load trip.
- **Acceptance Criteria:**
  - **Given** a completed trip has `M14` payout data and `M20` approved expenses,
  - **When** the Owner opens the Trip Financials view,
  - **Then** the system displays Gross Fare, Platform Commission, Approved Expenses, and Net Trip Profit.
- **Technical Notes:** Module `M20-Expenses` joining `M14-Payments` ledger entries in PostgreSQL 16.

---

## M21-Business: Corporate Multi-User, Approval Workflows & Partner API

### US-M21-01
- **Story ID:** `US-M21-01`
- **Title & Priority:** Corporate Multi-User Onboarding & Role Assignment (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Business Portal (`/business`)
- **User Story:** As a `BIZ_ADMIN`, I want to invite employees and assign granular corporate roles (`BIZ_BOOKER`, `BIZ_APPROVER`, `BIZ_FINANCE`, `BIZ_VIEWER`), so that our logistics team has least-privilege access.
- **Acceptance Criteria:**
  - **Given** an authenticated `BIZ_ADMIN` for `company_id`,
  - **When** they invite a colleague by phone/email and select a `BIZ_*` role,
  - **Then** `M21` creates/links the `users` record and inserts `(user_id, role, company_id)` into `user_roles`, scoping all queries to `company_id`.
- **Technical Notes:** Module `M21-Business` + `M01-Identity`. Enforces multi-tenant `company_id` isolation in Spring Boot Modulith JWT claims.

### US-M21-02
- **Story ID:** `US-M21-02`
- **Title & Priority:** Threshold-Based B2B Booking Approval Workflow (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Business Portal (`/business`)
- **User Story:** As a `BIZ_APPROVER`, I want booking requests submitted by `BIZ_BOOKER` above our corporate spend threshold to require my approval before reaching the Vehicle Owner, so that corporate budgets are controlled.
- **Acceptance Criteria:**
  - **Given** a `BIZ_BOOKER` submits a booking request with `offered_price > company_approval_limit`,
  - **When** the request is saved,
  - **Then** `booking_requests.status` is set to `PENDING_APPROVAL` (not yet visible to the Owner); once `BIZ_APPROVER` approves, it transitions to `REQUESTED`, schedules Quartz `JOB-03`, and notifies the Owner.
- **Technical Notes:** Module `M21-Business` + `M08-Request`. Matches `RequestSM` state machine (`PENDING_APPROVAL -> REQUESTED`) in `LLD.md`.

### US-M21-03
- **Story ID:** `US-M21-03`
- **Title & Priority:** Partner ERP REST API Key & Milestone Webhooks (`P1`) | **Story Points:** `5` | **Target Portal/App:** Partner REST API (`PARTNER_API`)
- **User Story:** As a `PARTNER_API` integrator, I want to create bookings programmatically using a scoped API key and receive signed webhooks on trip milestones, so that our corporate ERP stays synchronized in real time.
- **Acceptance Criteria:**
  - **Given** a `BIZ_ADMIN` generates a scoped `PARTNER_API` key and registers a webhook URL,
  - **When** the ERP calls `POST /api/v1/listings/{id}/requests` with valid HMAC/API key headers,
  - **Then** Traefik/Core Service authenticates the request, and `M13-Notifications` dispatches signed JSON webhooks on `ACCEPTED`, `PICKED_UP`, `DELIVERED`, and `POD` events.
- **Technical Notes:** Module `M21-Business` + `M13-Notifications`. Uses Apache Kafka domain events for reliable webhook delivery with exponential backoff retries.

---

## M22-Monetization: Commissions & Fleet SaaS Plans

### US-M22-01
- **Story ID:** `US-M22-01`
- **Title & Priority:** Tiered Commission Rules (`FTL`, `PTL`, `RETURN_LOAD`) (`P1`) | **Story Points:** `3` | **Target Portal/App:** Admin Portal (`/admin`), Vehicle Owner Portal (`/owner`)
- **User Story:** As an `ADMIN_FINANCE` user, I want to configure lower platform commission rates for `RETURN_LOAD` trips compared to `REGULAR` `FTL`/`PTL` trips, so that Vehicle Owners are incentivized to eliminate empty return miles.
- **Acceptance Criteria:**
  - **Given** commission rules are configured (e.g., `REGULAR_FTL = 5%`, `RETURN_LOAD = 2%`),
  - **When** `M14-Payments` settles a `DELIVERED` trip linked to `listings.listing_type = 'RETURN_LOAD'`,
  - **Then** `M22` returns the `2%` commission rate and records the exact fee breakdown on the payout ledger.
- **Technical Notes:** Module `M22-Monetization`. Read by `M14-Payments` during `EVT-20` settlement; rule history versioned in PostgreSQL for auditability.

### US-M22-02
- **Story ID:** `US-M22-02`
- **Title & Priority:** Optional Fleet SaaS & Featured Listing Subscriptions (`P2`) | **Story Points:** `3` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Business Portal (`/business`)
- **User Story:** As an `OWNER` with multiple vehicles, I want to subscribe to a monthly Fleet Pro plan for advanced telemetry replay and featured load-board placement, so that I maximize fleet utilization.
- **Acceptance Criteria:**
  - **Given** an `OWNER` selects a monthly SaaS plan in `/owner`,
  - **When** the subscription payment succeeds,
  - **Then** `M22` activates the entitlement with an expiry date managed by a Quartz renewal/expiry job and boosts listing visibility in `M07-LoadBoard`.
- **Technical Notes:** Module `M22-Monetization`. Uses Quartz Scheduler for subscription expiry checks and PostgreSQL entitlement flags.

---

## M23-Ratings: Post-Trip Ratings & Reviews

### US-M23-01
- **Story ID:** `US-M23-01`
- **Title & Priority:** Post-Delivery 5-Star Rating for Owner & Driver (`P1`) | **Story Points:** `2` | **Target Portal/App:** Customer Portal (`/customer`), Customer App (Flutter), Business Portal (`/business`)
- **User Story:** As a `CUSTOMER`, I want to rate the Vehicle Owner and Driver (1–5 stars + tags) after delivery, so that reliable transporters build reputation on the platform.
- **Acceptance Criteria:**
  - **Given** a trip has reached `DELIVERED` or `COMPLETED`,
  - **When** the Customer submits a 1–5 star rating and optional comment,
  - **Then** `M23` persists the review (one per trip per rater) and recalculates `drivers.rating` and Owner average rating.
- **Technical Notes:** Module `M23-Ratings`. Unique constraint `(trip_id, rater_user_id)` in PostgreSQL; updates `drivers.rating` (`NUMERIC(3,2)`).

### US-M23-02
- **Story ID:** `US-M23-02`
- **Title & Priority:** Owner Rating of Customer Pickup/Drop Readiness (`P2`) | **Story Points:** `2` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Owner App (Flutter)
- **User Story:** As an `OWNER`, I want to rate a Customer on cargo readiness and unloading turnaround time after trip completion, so that other Owners know what to expect before accepting their requests.
- **Acceptance Criteria:**
  - **Given** a trip is `DELIVERED` or `COMPLETED`,
  - **When** the Owner submits a 1–5 star rating for the Customer,
  - **Then** `M23` stores the rating and displays the Customer's aggregate readiness score on incoming `booking_requests`.
- **Technical Notes:** Module `M23-Ratings`. Consumed by `M08-Request` when rendering incoming request cards in `/owner`.

---

## M24-Admin: Control Tower, KYC Queue & System Config

### US-M24-01
- **Story ID:** `US-M24-01`
- **Title & Priority:** Live Control Tower Map & Incident Alert Triage (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Admin Portal (`/admin`)
- **User Story:** As an `ADMIN_OPS` user, I want a live Control Tower map displaying all active trips and real-time `DEVIATION`, `LONG_STOP`, and `GPS_LOST` alerts, so that I can intervene immediately on stalled or off-route shipments.
- **Acceptance Criteria:**
  - **Given** `ADMIN_OPS` is logged into `/admin`,
  - **When** `M11-Tracking` publishes fleet updates and `tracking_alerts` to STOMP `/topic/admin/control-tower`,
  - **Then** the React + Leaflet/OSM Control Tower map updates vehicle markers in `<= 2s`, highlights alert severity, and allows assigning an incident ticket (`M12-Incidents`).
- **Technical Notes:** Module `M24-Admin` + `M11-Tracking` + `M12-Incidents`. Uses React 18 + Leaflet/OSM + STOMP WebSocket over Traefik.

### US-M24-02
- **Story ID:** `US-M24-02`
- **Title & Priority:** Owner, Vehicle & Driver KYC Verification Queue (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Admin Portal (`/admin`)
- **User Story:** As an `ADMIN_OPS` user, I want to review pending Owner, Vehicle, and Driver KYC documents and approve or reject them with a reason, so that only verified fleets operate on TransTrack.
- **Acceptance Criteria:**
  - **Given** a pending KYC submission with documents stored in MinIO,
  - **When** `ADMIN_OPS` inspects the pre-signed document images and clicks "Approve" or "Reject (with reason)",
  - **Then** `vehicles.is_verified` or `drivers.kyc_status` (`VERIFIED` / `REJECTED`) is updated, `M13` notifies the Owner, and an audit log entry is saved.
- **Technical Notes:** Module `M24-Admin` + `M03-KYC`. Uses short-lived MinIO pre-signed URLs for secure document viewing.

### US-M24-03
- **Story ID:** `US-M24-03`
- **Title & Priority:** Platform Configuration & Immutable Audit Trail (`P1`) | **Story Points:** `3` | **Target Portal/App:** Admin Portal (`/admin`)
- **User Story:** As an `ADMIN_SUPER` user, I want to update platform parameters (such as response window `CFG01`, 30-min hold duration, and 200m geofence radius) with an immutable audit log, so that operations can tune thresholds without code deployments.
- **Acceptance Criteria:**
  - **Given** `ADMIN_SUPER` updates a configuration parameter in `/admin/settings`,
  - **When** the change is saved,
  - **Then** the new value takes effect for subsequent Quartz jobs/geofences, and an immutable audit record (`actor_id`, `old_value`, `new_value`, `timestamp`) is written to PostgreSQL.
- **Technical Notes:** Module `M24-Admin`. Configuration cached in Redis 7 and invalidated on update.

---

## M25-Reports: Return-Load Analytics & Financial Exports

### US-M25-01
- **Story ID:** `US-M25-01`
- **Title & Priority:** Return-Load Utilization & Empty-Mile Reduction Report (`P1`) | **Story Points:** `5` | **Target Portal/App:** Admin Portal (`/admin`), Vehicle Owner Portal (`/owner`)
- **User Story:** As an `ADMIN_FINANCE` or `OWNER` user, I want a report comparing `REGULAR` vs `RETURN_LOAD` trips, empty kilometers avoided, and incremental revenue, so that I can measure the business impact of return-load matching.
- **Acceptance Criteria:**
  - **Given** completed trips across `M06-Listing`, `M09-ReturnLoad`, and `M10-Trip`,
  - **When** the user selects a date range in the Analytics dashboard,
  - **Then** `M25` aggregates total trips, `%` converted to `RETURN_LOAD`, OSRM-calculated km utilized, and net revenue earned.
- **Technical Notes:** Module `M25-Reports`. Executes read-only analytical queries against PostgreSQL 16 (and TimescaleDB continuous aggregates for distance/telemetry metrics).

### US-M25-02
- **Story ID:** `US-M25-02`
- **Title & Priority:** Exportable Tax-Ready Trip & Financial CSV/PDF Reports (`P1`) | **Story Points:** `3` | **Target Portal/App:** Business Portal (`/business`), Admin Portal (`/admin`), Vehicle Owner Portal (`/owner`)
- **User Story:** As a `BIZ_FINANCE`, `ADMIN_FINANCE`, or `OWNER` user, I want to export filtered trip, escrow, commission, and expense reports as CSV or PDF, so that I can file taxes and complete financial audits.
- **Acceptance Criteria:**
  - **Given** a user applies date, status, and `company_id`/`owner_id` filters in the Reports tab,
  - **When** they click "Export CSV" or "Export PDF",
  - **Then** `M25` generates the file using open-source libraries (Apache Commons CSV / OpenPDF) and streams the download securely.
- **Technical Notes:** Module `M25-Reports`. 100% open-source **Apache Commons CSV** and **OpenPDF**; large async exports can be stored in MinIO with a pre-signed download notification.
