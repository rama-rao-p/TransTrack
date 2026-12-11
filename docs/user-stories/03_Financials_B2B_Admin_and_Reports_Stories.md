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
- **Step-by-Step User & System Flow:**
  1. `M08-Request` emits `RequestAcceptedEvent` (`EVT-11`) to Kafka after creating `shipments` and `trips` (`status = 'CREATED'`).
  2. `M14-Payments` consumes `EVT-11`, initializes a pending `escrow_accounts` record (`status = 'AWAITING_FUNDING'`), and pushes a payment-required notification via `M13-Notifications`.
  3. Customer (`CUSTOMER`) or `BIZ_FINANCE` opens the Shipment Checkout view, selects a payment method (`UPI`, `NETBANKING`, `CARD`, or `CORPORATE_CREDIT` for B2B), and clicks **Pay & Fund Escrow**.
  4. Frontend generates a UUID v4 `Idempotency-Key` header and calls `POST /api/v1/payments/shipments/{shipmentId}/escrow/fund`.
  5. Backend checks Redis (`idem:escrow:fund:{idempotencyKey}`); if not present, verifies `shipments.status = 'CREATED'` and `escrow_accounts.status = 'AWAITING_FUNDING'`.
  6. For gateway payments, `M14` creates a `payment_transactions` row (`INITIATED`) and returns a gateway checkout session; upon gateway webhook (`POST /api/v1/payments/webhooks/gateway`), `M14` verifies the HMAC-SHA256 signature. For `CORPORATE_CREDIT`, `M14` atomically reserves credit against `companies.credit_limit`.
  7. Within a single PostgreSQL `@Transactional` boundary, `M14` inserts balanced double-entry rows into `ledger_entries` (`DEBIT` Customer/Corporate Clearing, `CREDIT` Platform Escrow Liability, `entry_type = 'ESCROW_HOLD'`), updates `escrow_accounts.status = 'FUNDED'`, and updates `shipments.funding_status = 'FUNDED'`.
  8. `M14` emits `EscrowFundedEvent` (`EVT-21`) to Kafka, caches the idempotency response in Redis (TTL 24h), and the UI transitions to a **Funded & Ready for Pickup** confirmation screen.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/customer/shipments/{shipmentId}/checkout`, `/business/shipments/{shipmentId}/checkout`, Flutter `EscrowCheckoutScreen`.
  - **Controls:** Payment method radio cards (`UPI` / `Card` / `NetBanking` / `Corporate Credit`), itemized fare breakdown (Base Fare + Taxes), read-only `shipmentId` & `offered_price`, **Pay & Fund Escrow** primary CTA.
  - **Client Validation:** Payment method must be selected; for `CORPORATE_CREDIT`, disable option with inline helper `"Insufficient corporate credit limit"` if `availableCredit < amount`.
  - **Loading / Disabled States:** Disable **Pay & Fund Escrow** button with spinner (`"Securing escrow..."`) during API call and webhook polling to prevent double-clicks.
  - **Confirmation & Feedback:** Show confirmation modal for `CORPORATE_CREDIT` (`"Reserve ₹{amount} from corporate credit?"`). On success, show green banner `"Payment secured in TransTrack Escrow"`. On failure, show user-friendly message (`"Payment could not be completed. No funds were captured."`) without exposing raw `code` or `traceId`.
- **API Contract & Error Handling:**
  - `POST /api/v1/payments/shipments/{shipmentId}/escrow/fund` (Auth: `CUSTOMER`, `BIZ_BOOKER`, `BIZ_FINANCE`; Header: `Idempotency-Key: <uuid>`)
    - **Request:** `{ "paymentMethod": "UPI|CARD|NETBANKING|CORPORATE_CREDIT", "returnUrl": "string" }`
    - **Response (`201 Created` / `200 OK`):** `{ "escrowId": "uuid", "shipmentId": "uuid", "amount": 15000.00, "currency": "INR", "status": "FUNDED|PENDING_GATEWAY", "gatewaySessionUrl": "string|null", "fundedAt": "timestamptz|null" }`
  - `POST /api/v1/payments/webhooks/gateway` (Public behind Traefik; HMAC-SHA256 signature header `X-Gateway-Signature`)
  - **Errors:** Standardized `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-PAY-MISSING_IDEMPOTENCY_KEY`), `403 Forbidden` (`ERR-AUTH-FORBIDDEN`), `404 Not Found` (`ERR-SHP-NOT_FOUND`), `409 Conflict` (`ERR-PAY-ALREADY_FUNDED`), `422 Unprocessable Entity` (`ERR-PAY-INSUFFICIENT_CREDIT`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:**
    - `escrow_accounts` (`id` UUID PK, `shipment_id` UUID UNIQUE NOT NULL REFERENCES `shipments(id)`, `payer_user_id` UUID NOT NULL, `company_id` UUID, `amount` NUMERIC(12,2) CHECK (`amount > 0`), `currency` VARCHAR(3) DEFAULT `'INR'`, `status` VARCHAR(25) CHECK (`status IN ('AWAITING_FUNDING','FUNDED','FROZEN','RELEASED','PARTIAL_REFUNDED','REFUNDED')`), `version` BIGINT NOT NULL DEFAULT 0, `updated_at` TIMESTAMPTZ).
    - `ledger_entries` (append-only immutable: `id` UUID PK, `escrow_id` UUID REFERENCES `escrow_accounts(id)`, `shipment_id` UUID NOT NULL, `trip_id` UUID, `account_code` VARCHAR(40) NOT NULL, `entry_type` VARCHAR(30) CHECK (`entry_type IN ('ESCROW_HOLD','ESCROW_RELEASE','PLATFORM_COMMISSION','OWNER_PAYOUT','REFUND','CANCELLATION_FEE','CLAIM_SETTLEMENT')`), `direction` VARCHAR(6) CHECK (`direction IN ('DEBIT','CREDIT')`), `amount` NUMERIC(12,2) CHECK (`amount > 0`), `idempotency_key` VARCHAR(100) NOT NULL, `created_at` TIMESTAMPTZ NOT NULL DEFAULT NOW(), UNIQUE (`idempotency_key`, `account_code`, `direction`)).
    - `payment_transactions` (`id`, `escrow_id`, `gateway_ref`, `payment_method`, `amount`, `status`, `raw_payload` JSONB, `created_at`).
  - **Redis Keys:** `idem:escrow:fund:{idempotencyKey}` (JSON response, TTL 24h).
  - **Kafka Events:** Consumes `EVT-11` (`RequestAcceptedEvent`); publishes `EVT-21` (`EscrowFundedEvent`).

---

### US-M14-02
- **Story ID:** `US-M14-02`
- **Title & Priority:** Automated Escrow Release & Owner Payout on POD (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Owner App (Flutter)
- **User Story:** As an `OWNER`, I want the escrowed trip amount (net of platform commission) to be automatically released to my payout ledger when the Driver submits a valid Delivery OTP and POD, so that I get paid promptly without manual follow-up.
- **Acceptance Criteria:**
  - **Given** a trip has `pods.remarks = 'OK'` and `trips.status = 'DELIVERED'` verified via `delivery_otp_hash`,
  - **When** `TripDeliveredEvent` (`EVT-20`) is consumed by `M14-Payments`,
  - **Then** the escrow is released, platform commission from `M22` is deducted, an `OWNER_PAYOUT` ledger entry is created, and `trips.status` transitions to `COMPLETED`.
- **Technical Notes:** Module `M14-Payments`. Event-driven via Apache Kafka (`EVT-20`) with idempotent consumer guard in Spring Boot Modulith; if `pods.remarks` is `DAMAGED`/`SHORT`/`WET`/`TAMPERED`, payout is paused pending `M16-Claims`.
- **Step-by-Step User & System Flow:**
  1. Driver submits Delivery OTP + POD in `M10-Trip` (`POST /api/v1/trips/{tripId}/pod`); `M10` inserts `pods` and emits `TripDeliveredEvent` (`EVT-20`) to Kafka.
  2. `M14-Payments` consumes `EVT-20` with an idempotent consumer guard (`processed_events` table keyed by `event_id`).
  3. `M14` loads `trips`, `pods`, `listings` (`listing_type`, `load_type`), and `escrow_accounts` (`SELECT ... FOR UPDATE`).
  4. If `pods.remarks != 'OK'`, `M14` updates `escrow_accounts.status = 'FROZEN'` and skips release, notifying Owner & Customer that payout is held pending claim window/review.
  5. If `pods.remarks = 'OK'` and `escrow_accounts.status = 'FUNDED'`, `M14` queries `M22-Monetization` for the applicable commission rate (e.g., `5%` for `REGULAR`/`FTL` or `2%` for `RETURN_LOAD`).
  6. `M14` calculates `commissionAmount = round(grossAmount * rate, 2)` and `netOwnerPayout = grossAmount - commissionAmount`.
  7. In a single PostgreSQL transaction, `M14` writes balanced `ledger_entries`: `DEBIT` Platform Escrow Liability (`grossAmount`), `CREDIT` Platform Commission Revenue (`commissionAmount`, `PLATFORM_COMMISSION`), `CREDIT` Owner Payable (`netOwnerPayout`, `OWNER_PAYOUT`), updates `escrow_accounts.status = 'RELEASED'`, and creates an `owner_payouts` record (`QUEUED`).
  8. `M14` emits `EscrowReleasedEvent` (`EVT-22`), `M10` transitions `trips.status` to `COMPLETED`, and Owner's Payout Ledger UI updates with the net credit.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/owner/payouts`, `/owner/trips/{tripId}/financials`, Flutter `OwnerPayoutLedgerScreen`.
  - **Controls:** Filterable Payout Ledger table (Trip ID, Gross Fare, Commission %, Net Payout, Status badge: `QUEUED` / `SETTLED` / `FROZEN_CLAIM`), expandable ledger breakdown drawer.
  - **Client Validation:** Date-range filter enforces `fromDate <= toDate` with inline validation `"Start date must be before end date"`.
  - **Loading / Disabled States:** Skeleton rows while fetching ledger; disable **Download Statement** button during export generation.
  - **Feedback States:** For `FROZEN` payouts, display amber info banner: `"Payout is on hold due to POD remark ({remarks}). Check Claims for details."` Never display internal stack traces or `traceId` to the Owner.
- **API Contract & Error Handling:**
  - `GET /api/v1/payments/owner/payouts` (Auth: `OWNER`; Query: `status`, `fromDate`, `toDate`, `page`, `size`)
    - **Response (`200 OK`):** `{ "content": [{ "payoutId": "uuid", "tripId": "uuid", "grossAmount": 15000.00, "commissionRate": 2.0, "commissionAmount": 300.00, "netAmount": 14700.00, "status": "QUEUED|SETTLED|FROZEN", "releasedAt": "timestamptz" }], "totalElements": 12 }`
  - `GET /api/v1/payments/trips/{tripId}/ledger` (Auth: `OWNER`, `ADMIN_FINANCE`)
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-PAY-INVALID_DATE_RANGE`), `403 Forbidden` (`ERR-AUTH-FORBIDDEN`), `404 Not Found` (`ERR-TRP-NOT_FOUND`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `escrow_accounts`, `ledger_entries` (immutable double-entry), `owner_payouts` (`id` UUID PK, `owner_id` UUID NOT NULL REFERENCES `users(id)`, `trip_id` UUID UNIQUE NOT NULL REFERENCES `trips(id)`, `escrow_id` UUID NOT NULL, `gross_amount` NUMERIC(12,2), `commission_amount` NUMERIC(12,2), `net_amount` NUMERIC(12,2), `status` VARCHAR(20) CHECK (`status IN ('QUEUED','PROCESSING','SETTLED','FAILED')`), `settled_at` TIMESTAMPTZ), `processed_events` (`event_id` UUID PK, `processed_at` TIMESTAMPTZ).
  - **Redis Keys:** `owner:{ownerId}:payout_summary` (TTL 5m, invalidated on `EVT-22`).
  - **Kafka Events:** Consumes `EVT-20` (`TripDeliveredEvent`); publishes `EVT-22` (`EscrowReleasedEvent`).
  - **Quartz Job:** `PayoutSettlementBatchJob` (`JOB-15`, runs every 15 min) dispatches `QUEUED` `owner_payouts` to bank/UPI rail.

---

### US-M14-03
- **Story ID:** `US-M14-03`
- **Title & Priority:** Corporate Monthly Consolidated Invoicing & Ledger Reconciliation (`P1`) | **Story Points:** `3` | **Target Portal/App:** Business Portal (`/business`), Admin Portal (`/admin`)
- **User Story:** As a `BIZ_FINANCE` user, I want to view an itemized monthly statement of all corporate shipments, escrow holds, and refunds, so that I can reconcile transport spend against our ERP.
- **Acceptance Criteria:**
  - **Given** a corporate account (`company_id`) has completed or cancelled shipments in a billing cycle,
  - **When** `BIZ_FINANCE` opens the Billing & Ledger tab in `/business`,
  - **Then** the system displays all line-item ledger entries (`ESCROW_HOLD`, `ESCROW_RELEASE`, `REFUND`, `CANCELLATION_FEE`) with downloadable invoice summaries.
- **Technical Notes:** Module `M14-Payments` integrating with `M21-Business` (`company_id`) and `M17-Documents` (OpenPDF invoice generation stored in MinIO).
- **Step-by-Step User & System Flow:**
  1. On the 1st of each month (02:00 UTC), Quartz `MonthlyCorporateInvoiceJob` (`JOB-16`) queries all `companies` with `ledger_entries` in the prior month, generates a consolidated `corporate_invoices` record, renders a PDF via `M17-Documents` (OpenPDF), and uploads it to MinIO.
  2. `BIZ_FINANCE` navigates to `/business/billing` and selects a billing month/year or custom date filter.
  3. Frontend calls `GET /api/v1/payments/corporate/statements?month=YYYY-MM`.
  4. Backend extracts `company_id` from the authenticated JWT, queries `corporate_invoices` and `ledger_entries` scoped strictly to `company_id`, and returns paginated line items + summary totals.
  5. When `BIZ_FINANCE` clicks **Download Monthly Invoice PDF**, frontend calls `GET /api/v1/payments/corporate/invoices/{invoiceId}/download`.
  6. Backend verifies `corporate_invoices.company_id == jwt.companyId`, requests a 5-minute MinIO pre-signed URL from `M17-Documents`, and returns it for secure browser download.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/business/billing`, `/admin/finance/corporate-invoices`.
  - **Controls:** Month/Year selector, Entry Type multi-select (`ESCROW_HOLD`, `ESCROW_RELEASE`, `REFUND`, `CANCELLATION_FEE`), KPI summary cards (Total Spend, Refunds, Net Payable), itemized ledger table, **Download PDF** & **Export CSV** buttons.
  - **Client Validation:** Month selector cannot be in the future; disable **Download PDF** if `invoiceStatus === 'GENERATING'`.
  - **Loading / Feedback States:** Inline spinner on **Download PDF** button; toast `"Invoice ready"` or friendly error `"Unable to fetch invoice right now. Please try again."` (hiding internal `code`/`traceId`).
- **API Contract & Error Handling:**
  - `GET /api/v1/payments/corporate/statements` (Auth: `BIZ_FINANCE`, `ADMIN_FINANCE`; Query: `month` `YYYY-MM`, `entryType`, `page`, `size`)
    - **Response (`200 OK`):** `{ "invoiceId": "uuid", "companyId": "uuid", "billingMonth": "2026-11", "totalHold": 250000.00, "totalRefund": 12000.00, "totalFees": 1500.00, "netSpend": 239500.00, "entries": [{ "entryId": "uuid", "shipmentId": "uuid", "entryType": "ESCROW_HOLD", "direction": "DEBIT", "amount": 15000.00, "createdAt": "timestamptz" }] }`
  - `GET /api/v1/payments/corporate/invoices/{invoiceId}/download` (Auth: `BIZ_FINANCE`, `ADMIN_FINANCE`) -> `200 OK` `{ "downloadUrl": "https://...", "expiresInSeconds": 300 }`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-PAY-INVALID_BILLING_PERIOD`), `403 Forbidden` (`ERR-AUTH-TENANT_MISMATCH`), `404 Not Found` (`ERR-PAY-INVOICE_NOT_FOUND`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `corporate_invoices` (`id` UUID PK, `company_id` UUID NOT NULL REFERENCES `companies(id)`, `billing_month` VARCHAR(7) NOT NULL, `invoice_number` VARCHAR(40) UNIQUE NOT NULL, `net_amount` NUMERIC(12,2) NOT NULL, `minio_object_key` VARCHAR(500), `status` VARCHAR(20) CHECK (`status IN ('GENERATING','ISSUED','PAID')`), `created_at` TIMESTAMPTZ, UNIQUE (`company_id`, `billing_month`)), `ledger_entries`.
  - **MinIO Bucket:** `transtrack-docs-private` (`invoices/corporate/{companyId}/{billingMonth}.pdf`).
  - **Quartz Job:** `MonthlyCorporateInvoiceJob` (`JOB-16`).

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
- **Step-by-Step User & System Flow:**
  1. Customer opens an active shipment (`CREATED`, `DRIVER_ASSIGNED`, or `EN_ROUTE_TO_PICKUP`) and clicks **Cancel Booking**.
  2. Frontend calls `GET /api/v1/cancellations/shipments/{shipmentId}/preview` to fetch the exact tiered fee (e.g., `0%` if `CREATED`, `5%` if `DRIVER_ASSIGNED`, `10%` if `EN_ROUTE_TO_PICKUP`).
  3. Customer selects a cancellation reason, reviews the fee and net refund in a confirmation modal, and clicks **Confirm Cancellation**.
  4. Frontend sends `POST /api/v1/cancellations/shipments/{shipmentId}` with `Idempotency-Key` and `{ reasonCode, reasonText }`.
  5. Inside `@Transactional`, `M15` locks `trips`, `shipments`, and `listings` (`SELECT ... FOR UPDATE`), verifies `trips.status` is still pre-pickup (`< PICKED_UP`), and inserts into `cancellation_records`.
  6. `M15` updates `shipments.status = 'CANCELLED'`, `trips.status = 'CANCELLED'`, restores `listings.remaining_kg += booking_requests.qty_kg` (and `remaining_m3`), sets `listings.status = 'ACTIVE'` if it was `BOOKED`, and sets `vehicles.status = 'AVAILABLE'` if no other active trip exists.
  7. `M15` invokes `M14-Payments` to write `REFUND` (net refund) and `CANCELLATION_FEE` (owner/platform split) `ledger_entries` and update `escrow_accounts.status = 'PARTIAL_REFUNDED'` or `'REFUNDED'`.
  8. `M15` emits `ShipmentCancelledEvent` (`EVT-23`) to Kafka for `M13-Notifications` (notifying Owner & Driver) and returns the cancellation receipt to the UI.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/customer/shipments/{shipmentId}`, `/business/shipments/{shipmentId}`, Flutter `ShipmentDetailScreen`.
  - **Controls:** **Cancel Booking** danger button (hidden once `trips.status >= 'PICKED_UP'`), confirmation dialog showing Gross Escrow, Cancellation Fee, and Net Refund, reason dropdown (`SCHEDULE_CHANGE`, `FOUND_ALTERNATIVE`, `CARGO_NOT_READY`, `OTHER`), optional notes textarea (max 500 chars).
  - **Client Validation:** Reason dropdown is required; if `OTHER` is chosen, notes field requires at least 10 characters (`"Please provide a brief reason (min 10 characters)"`).
  - **Loading / Disabled States:** Disable **Confirm Cancellation** while preview or submit is in flight.
  - **Feedback States:** On `409 Conflict` (e.g., driver already confirmed pickup), show `"Your cargo has already been picked up and can no longer be cancelled."` On success, show `"Booking cancelled. Refund of ₹{netRefund} initiated."`
- **API Contract & Error Handling:**
  - `GET /api/v1/cancellations/shipments/{shipmentId}/preview` (Auth: `CUSTOMER`, `BIZ_BOOKER`, `BIZ_ADMIN`) -> `200 OK` `{ "shipmentId": "uuid", "tripStatus": "EN_ROUTE_TO_PICKUP", "escrowAmount": 15000.00, "feePercent": 10.0, "cancellationFee": 1500.00, "refundAmount": 13500.00 }`
  - `POST /api/v1/cancellations/shipments/{shipmentId}` (Auth: `CUSTOMER`, `BIZ_BOOKER`, `BIZ_ADMIN`; Header: `Idempotency-Key`)
    - **Request:** `{ "reasonCode": "SCHEDULE_CHANGE", "reasonText": "Warehouse delayed" }`
    - **Response (`200 OK`):** `{ "cancellationId": "uuid", "shipmentStatus": "CANCELLED", "cancellationFee": 1500.00, "refundAmount": 13500.00, "cancelledAt": "timestamptz" }`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-CAN-REASON_REQUIRED`), `403 Forbidden` (`ERR-AUTH-FORBIDDEN`), `409 Conflict` (`ERR-CAN-ALREADY_PICKED_UP`, `ERR-CAN-ALREADY_CANCELLED`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `cancellation_policies` (`id`, `initiated_by` `CUSTOMER`/`OWNER`, `trip_status`, `fee_percent` NUMERIC(5,2), `is_active`), `cancellation_records` (`id` UUID PK, `shipment_id` UUID UNIQUE NOT NULL REFERENCES `shipments(id)`, `initiated_by_user_id` UUID NOT NULL, `initiator_role` VARCHAR(20), `reason_code` VARCHAR(40), `reason_text` VARCHAR(500), `fee_amount` NUMERIC(12,2), `refund_amount` NUMERIC(12,2), `created_at` TIMESTAMPTZ), `shipments`, `trips`, `listings`, `vehicles`, `escrow_accounts`, `ledger_entries`.
  - **Redis Keys:** Invalidates `listing:{listingId}:availability` cache.
  - **Kafka Events:** Publishes `EVT-23` (`ShipmentCancelledEvent`).

---

### US-M15-02
- **Story ID:** `US-M15-02`
- **Title & Priority:** Owner-Initiated Cancellation Penalty & Full Customer Refund (`P1`) | **Story Points:** `3` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Admin Portal (`/admin`)
- **User Story:** As an `ADMIN_OPS` or `CUSTOMER`, I want Owner-initiated cancellations after acceptance to issue a 100% refund to the customer and record a reliability penalty on the Owner, so that marketplace trust is maintained.
- **Acceptance Criteria:**
  - **Given** an `OWNER` cancels an `ACCEPTED` trip before `PICKED_UP`,
  - **When** the cancellation is processed,
  - **Then** `M14` refunds 100% of escrow to the customer, `M15` records a cancellation strike in `M19-Trust`, and an alert is pushed to `/admin` Control Tower.
- **Technical Notes:** Module `M15-Cancellation`. Emits Kafka cancellation event consumed by `M14-Payments`, `M19-Trust`, and `M13-Notifications`.
- **Step-by-Step User & System Flow:**
  1. Owner opens an accepted trip in `/owner/trips/{tripId}` (pre-pickup) and clicks **Cancel Assignment**.
  2. UI displays a warning modal explaining that cancelling after acceptance triggers a 100% customer refund and a reliability strike on their Owner Trust Score.
  3. Owner selects a reason (`VEHICLE_BREAKDOWN`, `DRIVER_UNAVAILABLE`, `OTHER`) and confirms; frontend calls `POST /api/v1/cancellations/trips/{tripId}/owner-cancel` with `Idempotency-Key`.
  4. `M15` acquires `FOR UPDATE` locks on `trips`, `shipments`, and `listings`, validates `trips.driver_id` / `vehicles.owner_id == jwt.userId` and `trips.status < 'PICKED_UP'`.
  5. `M15` records the `cancellation_records` row (`initiator_role = 'OWNER'`, `fee_amount = 0.00`, `refund_amount = escrow.amount`), cancels `trips`/`shipments`, and restores `listings` capacity (or marks `vehicles.status = 'UNDER_MAINTENANCE'` if `VEHICLE_BREAKDOWN` is selected).
  6. `M15` emits `OwnerCancelledTripEvent` (`EVT-24`) to Kafka.
  7. `M14-Payments` consumes `EVT-24` and executes a 100% `REFUND` ledger entry to the Customer.
  8. `M19-Trust` consumes `EVT-24`, increments the Owner's cancellation strike counter, deducts trust score points, and broadcasts an `OWNER_CANCEL_STRIKE` alert to STOMP `/topic/admin/control-tower`.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/owner/trips/{tripId}`, `/admin/control-tower`.
  - **Controls:** **Cancel Assignment** button, warning dialog with impact summary (`"100% refund to customer; -10 Trust Score penalty"`), reason select, optional breakdown toggle, **Confirm Cancel** button.
  - **Client Validation:** Mandatory reason selection; require typing `"CANCEL"` in confirmation input if Owner already has `>= 2` strikes in 30 days.
  - **Loading / Feedback States:** Spinner during submission; success banner `"Trip cancelled. Customer has been refunded in full."` Admin Control Tower shows a live red badge alert.
- **API Contract & Error Handling:**
  - `POST /api/v1/cancellations/trips/{tripId}/owner-cancel` (Auth: `OWNER`; Header: `Idempotency-Key`)
    - **Request:** `{ "reasonCode": "VEHICLE_BREAKDOWN|DRIVER_UNAVAILABLE|OTHER", "reasonText": "string", "markVehicleMaintenance": true }`
    - **Response (`200 OK`):** `{ "cancellationId": "uuid", "tripId": "uuid", "customerRefundAmount": 15000.00, "trustPenaltyApplied": 10, "cancelledAt": "timestamptz" }`
  - **Errors:** `{ "code", "message", "traceId" }`: `403 Forbidden` (`ERR-AUTH-NOT_OWNER`), `409 Conflict` (`ERR-CAN-ALREADY_PICKED_UP`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `cancellation_records`, `trips`, `shipments`, `listings`, `vehicles`, `escrow_accounts`, `ledger_entries`, `trust_scores`, `trust_audit_logs`.
  - **Kafka Events:** Publishes `EVT-24` (`OwnerCancelledTripEvent`), consumed by `M14-Payments`, `M19-Trust`, `M13-Notifications`.
  - **STOMP Topic:** `/topic/admin/control-tower` receives `{ alertType: "OWNER_CANCEL_STRIKE", ownerId, tripId, createdAt }`.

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
- **Step-by-Step User & System Flow:**
  1. Customer opens a `DELIVERED` trip in `/customer/shipments/{shipmentId}` (or `/business/shipments/{shipmentId}`) where `pods.remarks` is `DAMAGED`, `SHORT`, `WET`, or `TAMPERED` (within the 48-hour claim window).
  2. Customer clicks **Raise Cargo Claim**, enters `claimType`, `claimedAmount`, `description`, and selects up to 5 evidence photos (`.jpg`/`.png`, max 5 MB each).
  3. Frontend calls `POST /api/v1/claims/upload-urls` to obtain short-lived MinIO `PUT` pre-signed URLs and uploads images directly to MinIO bucket `transtrack-claims-private`.
  4. Frontend submits `POST /api/v1/claims` with `tripId`, `claimType`, `claimedAmount`, `description`, and `evidenceObjectKeys[]`.
  5. `M16` validates `trips.status = 'DELIVERED'`, `claimedAmount <= escrow.amount`, and that no duplicate active claim exists for `trip_id`.
  6. Inside `@Transactional`, `M16` inserts `claims` (`status = 'CLAIM_OPEN'`) and `claim_evidence` rows, then calls `M14` (locking `escrow_accounts FOR UPDATE`) to set `escrow_accounts.status = 'FROZEN'`.
  7. `M16` emits `ClaimOpenedEvent` (`EVT-25`) to Kafka so `M13-Notifications` alerts the Owner and `ADMIN_SUPPORT` queue.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/customer/shipments/{shipmentId}/claim`, `/business/shipments/{shipmentId}/claim`.
  - **Controls:** Claim category dropdown (`DAMAGED`, `SHORT`, `WET`, `TAMPERED`), numeric `claimedAmount` input (capped at trip escrow amount), description textarea (min 20, max 1000 chars), drag-and-drop photo uploader with thumbnail previews.
  - **Client Validation:** `claimedAmount > 0 && claimedAmount <= escrowAmount` (`"Claimed amount cannot exceed trip value"`), at least 1 photo required (`"Please upload at least one photo of the damaged/short cargo"`), file size `<= 5 MB` and MIME `image/jpeg|image/png`.
  - **Loading / Feedback States:** Progress bar per photo upload; disable **Submit Claim** until all uploads finish. Success screen shows Claim Reference ID and `"Escrow has been frozen pending review."`
- **API Contract & Error Handling:**
  - `POST /api/v1/claims/upload-urls` (Auth: `CUSTOMER`, `BIZ_BOOKER`, `BIZ_ADMIN`) -> `200 OK` `{ "uploads": [{ "objectKey": "claims/...", "uploadUrl": "https://...", "expiresInSeconds": 300 }] }`
  - `POST /api/v1/claims` (Auth: `CUSTOMER`, `BIZ_BOOKER`, `BIZ_ADMIN`; Header: `Idempotency-Key`)
    - **Request:** `{ "tripId": "uuid", "claimType": "DAMAGED|SHORT|WET|TAMPERED", "claimedAmount": 4500.00, "description": "string", "evidenceObjectKeys": ["string"] }`
    - **Response (`201 Created`):** `{ "claimId": "uuid", "tripId": "uuid", "status": "CLAIM_OPEN", "escrowStatus": "FROZEN", "createdAt": "timestamptz" }`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-CLM-INVALID_AMOUNT`), `409 Conflict` (`ERR-CLM-ALREADY_EXISTS`), `422 Unprocessable Entity` (`ERR-CLM-WINDOW_EXPIRED`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `claims` (`id` UUID PK, `trip_id` UUID UNIQUE NOT NULL REFERENCES `trips(id)`, `shipment_id` UUID NOT NULL, `claimant_user_id` UUID NOT NULL, `claim_type` VARCHAR(20) CHECK (`claim_type IN ('DAMAGED','SHORT','WET','TAMPERED')`), `claimed_amount` NUMERIC(12,2) CHECK (`claimed_amount > 0`), `description` TEXT NOT NULL, `status` VARCHAR(25) CHECK (`status IN ('CLAIM_OPEN','UNDER_REVIEW','RESOLVED','REJECTED')`), `created_at` TIMESTAMPTZ), `claim_evidence` (`id` UUID PK, `claim_id` UUID REFERENCES `claims(id)`, `minio_object_key` VARCHAR(500) NOT NULL, `uploaded_at` TIMESTAMPTZ), `escrow_accounts`.
  - **MinIO Bucket:** `transtrack-claims-private` (`claims/{tripId}/{uuid}.jpg`).
  - **Kafka Events:** Publishes `EVT-25` (`ClaimOpenedEvent`).

---

### US-M16-02
- **Story ID:** `US-M16-02`
- **Title & Priority:** Admin Claim Investigation & Split Escrow Settlement (`P1`) | **Story Points:** `5` | **Target Portal/App:** Admin Portal (`/admin`)
- **User Story:** As an `ADMIN_SUPPORT` or `ADMIN_FINANCE` user, I want to review POD photos, TimescaleDB trip telemetry/alerts, and resolve a claim with a split settlement, so that disputes are closed fairly and audibly.
- **Acceptance Criteria:**
  - **Given** an open claim in `/admin`,
  - **When** the admin inspects `pods`, `tracking_alerts`, and `location_pings` replay and approves a settlement (e.g., 30% refund to customer, 70% payout to owner),
  - **Then** `M16` marks the claim `RESOLVED`, triggers `M14` split ledger transfers, and transitions `trips.status` to `COMPLETED`.
- **Technical Notes:** Module `M16-Claims`. Reads historical breadcrumbs from TimescaleDB (`location_pings`) and POD artifacts from MinIO; enforces immutable audit log in `M24-Admin`.
- **Step-by-Step User & System Flow:**
  1. `ADMIN_SUPPORT` or `ADMIN_FINANCE` opens `/admin/claims` and selects a `CLAIM_OPEN` / `UNDER_REVIEW` case.
  2. Frontend calls `GET /api/v1/admin/claims/{claimId}` to load claim details, MinIO pre-signed URLs for POD signature/claim photos, `tracking_alerts`, and TimescaleDB `location_pings` route replay.
  3. Admin inspects the evidence on a split-pane UI (Leaflet map replay + photo lightbox + timeline) and enters settlement amounts (`customerRefundAmount` + `ownerGrossRelease` where sum equals `escrow.amount`) plus resolution notes.
  4. Admin clicks **Approve Split Settlement** and confirms in a two-step modal; frontend sends `POST /api/v1/admin/claims/{claimId}/resolve`.
  5. Inside `@Transactional`, `M16` locks `claims` and `escrow_accounts` (`FOR UPDATE`), verifies `customerRefundAmount + ownerGrossRelease == escrow.amount`, and inserts `claim_settlements`.
  6. `M16` invokes `M14-Payments` to write balanced `CLAIM_SETTLEMENT` (`REFUND` to Customer, `PLATFORM_COMMISSION` + `OWNER_PAYOUT` to Owner) `ledger_entries` and sets `escrow_accounts.status = 'RELEASED'`.
  7. `M16` updates `claims.status = 'RESOLVED'`, `trips.status = 'COMPLETED'`, writes an immutable entry to `M24` `audit_logs`, and emits `ClaimResolvedEvent` (`EVT-26`).
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/admin/claims`, `/admin/claims/{claimId}`.
  - **Controls:** Split-pane investigation workspace (Leaflet route replay, `tracking_alerts` timeline, photo gallery), percentage slider or exact amount inputs for Customer Refund vs. Owner Payout, mandatory `resolutionNotes` textarea, **Approve Split Settlement** & **Reject Claim** buttons.
  - **Client Validation:** `customerRefundAmount >= 0`, `ownerGrossRelease >= 0`, `customerRefundAmount + ownerGrossRelease === escrowAmount` (inline error `"Split amounts must equal total escrow ₹{escrowAmount}"`), `resolutionNotes` min 15 chars.
  - **Confirmation & Feedback:** High-impact confirmation dialog (`"This financial settlement is final and cannot be reversed."`). Success toast `"Claim resolved and ledger settled."`
- **API Contract & Error Handling:**
  - `GET /api/v1/admin/claims/{claimId}` (Auth: `ADMIN_SUPPORT`, `ADMIN_FINANCE`) -> `200 OK` `{ "claim": {...}, "pod": {...}, "evidenceUrls": ["https://..."], "alerts": [...], "routeBreadcrumbs": [...] }`
  - `POST /api/v1/admin/claims/{claimId}/resolve` (Auth: `ADMIN_SUPPORT`, `ADMIN_FINANCE`; Header: `Idempotency-Key`)
    - **Request:** `{ "customerRefundAmount": 4500.00, "ownerGrossRelease": 10500.00, "resolutionNotes": "string" }`
    - **Response (`200 OK`):** `{ "claimId": "uuid", "status": "RESOLVED", "customerRefundAmount": 4500.00, "ownerNetPayout": 10290.00, "resolvedAt": "timestamptz" }`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-CLM-SPLIT_MISMATCH`), `403 Forbidden` (`ERR-AUTH-FORBIDDEN`), `409 Conflict` (`ERR-CLM-ALREADY_RESOLVED`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL / TimescaleDB Tables:** `claims`, `claim_evidence`, `claim_settlements` (`id` UUID PK, `claim_id` UUID UNIQUE REFERENCES `claims(id)`, `resolved_by` UUID NOT NULL, `customer_refund_amount` NUMERIC(12,2), `owner_gross_release` NUMERIC(12,2), `resolution_notes` TEXT NOT NULL, `resolved_at` TIMESTAMPTZ), `location_pings` (TimescaleDB hypertable), `tracking_alerts`, `pods`, `escrow_accounts`, `ledger_entries`, `audit_logs`.
  - **Kafka Events:** Publishes `EVT-26` (`ClaimResolvedEvent`).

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
- **Step-by-Step User & System Flow:**
  1. Driver verifies Pickup OTP in `M10-Trip` (`POST /api/v1/trips/{tripId}/pickup/confirm`); `M10` updates `trips.status = 'PICKED_UP'` and emits `TripPickedUpEvent` (`EVT-18`) to Kafka.
  2. `M17-Documents` consumes `EVT-18` (idempotently via `processed_events`), fetches `trips`, `shipments`, `booking_requests`, `vehicles`, `drivers`, and `users` metadata.
  3. `M17` generates a cryptographically random 12-char alphanumeric `verification_code` (e.g., `LR-9F4K2M8P1Q`) and uses **ZXing** to encode `https://{domain}/verify/{verification_code}` as a PNG QR image.
  4. `M17` renders the Digital LR/Bilty PDF using **OpenPDF**, computes the `SHA-256` checksum of the PDF bytes, and uploads the PDF to MinIO (`transtrack-docs-private/lr/{tripId}/{verification_code}.pdf`).
  5. `M17` inserts a row into `digital_documents` (`doc_type = 'LR'`, `status = 'VALID'`, `sha256_checksum`, `verification_code`) and emits `DocumentGeneratedEvent` (`EVT-27`).
  6. Driver, Owner, and Customer see the **View / Download Digital LR** button enabled on their trip details screen; clicking it calls `GET /api/v1/documents/trips/{tripId}/lr/download`, which returns a 5-minute MinIO pre-signed URL.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/owner/trips/{tripId}`, `/customer/shipments/{shipmentId}`, Flutter `ActiveTripScreen` (Driver).
  - **Controls:** **Download Digital LR (Bilty)** button + **Show Inspection QR** modal (for highway checkpoints even offline after initial fetch).
  - **Loading / Disabled States:** While `EVT-18` is processing (typically `< 2s`), show `"Generating Digital LR..."` badge with auto-refresh/STOMP update; disable download until `status === 'VALID'`.
  - **Feedback States:** Friendly error `"Digital LR is still being prepared. Please retry in a moment."` if accessed before generation finishes.
- **API Contract & Error Handling:**
  - `GET /api/v1/documents/trips/{tripId}/lr/download` (Auth: `OWNER`, `DRIVER`, `CUSTOMER`, `BIZ_*`, `ADMIN_*` scoped to trip)
    - **Response (`200 OK`):** `{ "documentId": "uuid", "verificationCode": "LR-9F4K2M8P1Q", "sha256Checksum": "hex", "downloadUrl": "https://...", "expiresInSeconds": 300 }`
  - **Errors:** `{ "code", "message", "traceId" }`: `403 Forbidden` (`ERR-AUTH-FORBIDDEN`), `404 Not Found` (`ERR-DOC-NOT_READY`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `digital_documents` (`id` UUID PK, `trip_id` UUID NOT NULL REFERENCES `trips(id)`, `doc_type` VARCHAR(15) CHECK (`doc_type IN ('LR','POD','INVOICE')`), `verification_code` VARCHAR(32) UNIQUE NOT NULL, `sha256_checksum` VARCHAR(64) NOT NULL, `minio_bucket` VARCHAR(100) NOT NULL, `minio_object_key` VARCHAR(500) NOT NULL, `status` VARCHAR(15) NOT NULL DEFAULT `'VALID'` CHECK (`status IN ('VALID','REVOKED')`), `created_at` TIMESTAMPTZ NOT NULL DEFAULT NOW(), UNIQUE (`trip_id`, `doc_type`)).
  - **MinIO Bucket:** `transtrack-docs-private`.
  - **Kafka Events:** Consumes `EVT-18` (`TripPickedUpEvent`); publishes `EVT-27` (`DocumentGeneratedEvent`).

---

### US-M17-02
- **Story ID:** `US-M17-02`
- **Title & Priority:** Public QR Verification of Digital LR & POD (`/verify/{code}`) (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Public Pages (`/verify/{code}`)
- **User Story:** As a `PUBLIC` consignee or inspector, I want to scan the QR code on an LR or POD and view its verified authenticity on `/verify/{code}` without logging in, so that I can confirm the document is genuine.
- **Acceptance Criteria:**
  - **Given** a valid verification code `{code}` embedded in an LR or POD QR code,
  - **When** anyone opens `/verify/{code}` in a browser,
  - **Then** the Thymeleaf SSR page displays document status (`VALID` / `REVOKED`), vehicle registration, trip status, and SHA-256 checksum match without exposing private PII.
- **Technical Notes:** Module `M17-Documents`. Served via Spring Boot **Thymeleaf SSR** behind Traefik with rate limiting; zero proprietary auth required.
- **Step-by-Step User & System Flow:**
  1. Highway inspector or consignee scans the QR code on a Digital LR or POD, opening `GET /verify/{code}` in a mobile browser.
  2. Traefik applies IP rate limiting (e.g., 30 req/min) and routes to `M17-Documents` Thymeleaf controller.
  3. `M17` checks Redis (`doc:verify:{code}`); on cache miss, queries `digital_documents` joined with `trips` and `vehicles` (fetching only non-PII fields: `doc_type`, `status`, `sha256_checksum`, `vehicles.registration_no`, `trips.status`, `created_at`).
  4. `M17` caches the sanitized DTO in Redis (TTL 5m) and renders the `verify-document.html` Thymeleaf SSR template.
  5. If `{code}` is not found, `M17` renders a clear **Document Not Found / Unverified** warning page (`404 Not Found`) without leaking internal DB details.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/verify/{code}` (Public SSR).
  - **Controls:** Read-only verification card with green **VERIFIED & VALID** or red **REVOKED** status badge, Document Type, Vehicle Registration, Trip Status, Timestamp, and truncated/full SHA-256 checksum.
  - **Privacy Guard:** Never render driver phone, customer phone, consignee address, or fare amounts on `/verify/{code}`.
  - **Error States:** Friendly `"This verification code is invalid or has expired"` page on `404`; `"Too many verification requests, please wait a minute"` on `429`.
- **API Contract & Error Handling:**
  - `GET /verify/{code}` (Public; Thymeleaf SSR `text/html`) -> `200 OK` (HTML), `404 Not Found` (HTML), `429 Too Many Requests` (Traefik rate limit).
  - `GET /api/v1/public/verify/{code}` (Optional JSON endpoint for mobile scanners; Public, rate-limited)
    - **Response (`200 OK`):** `{ "verificationCode": "LR-9F4K2M8P1Q", "docType": "LR", "status": "VALID", "vehicleRegistration": "KA01AB1234", "tripStatus": "IN_TRANSIT", "sha256Checksum": "hex", "issuedAt": "timestamptz" }`
  - **Errors:** `{ "code", "message", "traceId" }`: `404 Not Found` (`ERR-DOC-INVALID_CODE`), `429 Too Many Requests` (`ERR-SYS-RATE_LIMITED`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `digital_documents`, `trips`, `vehicles`.
  - **Redis Keys:** `doc:verify:{code}` (JSON sanitized verification DTO, TTL 5m; invalidated if `digital_documents.status` changes to `REVOKED`).

---

### US-M17-03
- **Story ID:** `US-M17-03`
- **Title & Priority:** Shareable Public Live Tracking Link (`/track/{token}`) (`P1`) | **Story Points:** `2` | **Target Portal/App:** Public Pages (`/track/{token}`), Customer Portal (`/customer`)
- **User Story:** As a `CUSTOMER` or `OWNER`, I want to generate a time-limited `/track/{token}` link for my consignee, so that they can watch the live vehicle location and ETA on an OpenStreetMap view without creating an account.
- **Acceptance Criteria:**
  - **Given** an active trip (`PICKED_UP` or `IN_TRANSIT`),
  - **When** the customer clicks "Share Tracking Link" and sends `/track/{token}` to the consignee,
  - **Then** opening the link renders a Leaflet/OSM map subscribed to STOMP `/topic/trip/{tripId}/location`, and the token auto-expires after `DELIVERED`.
- **Technical Notes:** Module `M17-Documents` + `M11-Tracking`. Thymeleaf SSR page + Leaflet/OpenStreetMap + WebSocket STOMP (`<= 2s` live update SLA).
- **Step-by-Step User & System Flow:**
  1. Customer or Owner opens an active trip (`PICKED_UP`, `IN_TRANSIT`, or `ARRIVED_AT_DROP`) and clicks **Share Tracking Link**.
  2. Frontend calls `POST /api/v1/documents/trips/{tripId}/share-link`.
  3. `M17` verifies trip ownership and active status, generates a 32-byte URL-safe `token`, inserts into `public_share_tokens`, and caches `track:token:{token} -> tripId` in Redis.
  4. UI displays the `/track/{token}` URL with a **Copy Link** button.
  5. Consignee opens `GET /track/{token}` in a browser; `M17` validates the token (not expired/revoked) and renders the Thymeleaf SSR Leaflet/OSM map page with the initial `veh:{vehicleId}:loc` and `trip:{tripId}:eta` from Redis.
  6. The page connects via WebSocket STOMP to `/topic/trip/{tripId}/location` (`M11-Tracking`) and animates the vehicle marker + live ETA every `<= 2s`.
  7. When `M14`/`M10` emits `TripDeliveredEvent` (`EVT-20`), `M17` sets `public_share_tokens.expires_at = NOW() + INTERVAL '1 hour'` (or revokes) and removes the Redis key after grace period so the link auto-expires.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/customer/shipments/{shipmentId}`, `/owner/trips/{tripId}`, Public `/track/{token}`.
  - **Controls:** **Share Tracking Link** button, **Copy Link** icon with `"Copied!"` tooltip, **Revoke Link** option; on `/track/{token}`: full-bleed Leaflet/OSM map, ETA pill, Vehicle Registration, and Trip Status badge.
  - **Client Validation:** Disable **Share Tracking Link** if `trips.status` is `DELIVERED`, `COMPLETED`, or `CANCELLED`.
  - **Error States:** Expired/revoked token renders a friendly SSR page: `"This live tracking link has expired because the trip was completed or revoked."`
- **API Contract & Error Handling:**
  - `POST /api/v1/documents/trips/{tripId}/share-link` (Auth: `CUSTOMER`, `BIZ_BOOKER`, `OWNER`) -> `201 Created` `{ "token": "string", "shareUrl": "https://.../track/{token}", "expiresAt": "timestamptz" }`
  - `DELETE /api/v1/documents/trips/{tripId}/share-link/{token}` (Auth: `CUSTOMER`, `OWNER`) -> `204 No Content`
  - `GET /track/{token}` (Public SSR `text/html`) -> `200 OK` or `410 Gone` (expired/revoked).
  - **Errors:** `{ "code", "message", "traceId" }`: `403 Forbidden` (`ERR-AUTH-FORBIDDEN`), `409 Conflict` (`ERR-TRK-TRIP_NOT_ACTIVE`), `410 Gone` (`ERR-DOC-SHARE_EXPIRED`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `public_share_tokens` (`id` UUID PK, `trip_id` UUID NOT NULL REFERENCES `trips(id)`, `token` VARCHAR(64) UNIQUE NOT NULL, `created_by` UUID NOT NULL, `revoked` BOOLEAN NOT NULL DEFAULT FALSE, `expires_at` TIMESTAMPTZ NOT NULL, `created_at` TIMESTAMPTZ NOT NULL DEFAULT NOW()).
  - **Redis Keys:** `track:token:{token}` (stores `{ tripId, vehicleId }`, TTL matching `expires_at`), `veh:{vehicleId}:loc`, `trip:{tripId}:eta`.
  - **STOMP Topic:** `/topic/trip/{tripId}/location`.
  - **Kafka Events:** Consumes `EVT-20` (`TripDeliveredEvent`) to expire active share tokens.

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
- **Step-by-Step User & System Flow:**
  1. Customer selects a listing from `/customer/search` and picks Pickup & Drop coordinates on the Leaflet/OSM map, plus `qtyKg` / `qtyM3` (for `PTL`) or package count.
  2. Frontend debounces map pin changes (400ms) and calls `POST /api/v1/pricing/estimate`.
  3. `M18-Pricing` rounds coordinates to 4 decimal places to build a Redis cache key `osrm:route:{pLat},{pLng}:{dLat},{dLng}` and checks Redis.
  4. On cache miss, `M18` calls self-hosted OSRM `GET /route/v1/driving/{pLng},{pLat};{dLng},{dLat}?overview=false`, extracts `distance_km` and `duration_min`, and caches them in Redis (TTL 6h).
  5. `M18` fetches `listings` (`price_model`, `price_amount`, `load_type`) and computes `estimatedFare` according to `price_model` (`PER_TRIP`, `PER_TON`, `PER_KM`, `PER_PACKAGE`), plus `minGuardrail` and `maxGuardrail`.
  6. Backend returns the itemized quote + guardrail bounds to the UI, which renders the route distance, ETA, and estimated fare.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/customer/listings/{listingId}/book`, `/business/listings/{listingId}/book`, Flutter `BookingQuoteScreen`.
  - **Controls:** Interactive Leaflet/OSM Pickup & Drop pin pickers, cargo weight (`qty_kg`), volume (`qty_m3`), read-only Fare Breakdown card (Road Distance km, Est. Transit Time, Base Rate, Estimated Total).
  - **Client Validation:** Pickup and Drop coordinates must be distinct (`distance > 0.5 km`), `qty_kg > 0 && qty_kg <= listing.remaining_kg`.
  - **Loading / Feedback States:** Shimmer skeleton in Fare Breakdown card while OSRM calculates; if OSRM is unreachable, show `"Route estimation is temporarily unavailable. Please try again."` without exposing internal URLs or `traceId`.
- **API Contract & Error Handling:**
  - `POST /api/v1/pricing/estimate` (Auth: `CUSTOMER`, `BIZ_BOOKER`, `OWNER`)
    - **Request:** `{ "listingId": "uuid", "pickupLat": 12.9716, "pickupLng": 77.5946, "dropLat": 13.0827, "dropLng": 80.2707, "qtyKg": 2500, "packageCount": 10 }`
    - **Response (`200 OK`):** `{ "distanceKm": 346.4, "durationMin": 395, "priceModel": "PER_KM", "unitPrice": 45.00, "estimatedFare": 15588.00, "minAllowedPrice": 12470.40, "maxAllowedPrice": 18705.60, "currency": "INR" }`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-PRC-INVALID_COORDS`), `404 Not Found` (`ERR-LST-NOT_FOUND`), `503 Service Unavailable` (`ERR-PRC-ROUTING_UNAVAILABLE`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `listings` (`price_model`, `price_amount`, `remaining_kg`, `remaining_m3`), `pricing_corridor_configs` (`id`, `origin_region`, `dest_region`, `min_multiplier`, `max_multiplier`).
  - **Redis Keys:** `osrm:route:{pLat},{pLng}:{dLat},{dLng}` (`{ distanceKm, durationMin }`, TTL 6h).

---

### US-M18-02
- **Story ID:** `US-M18-02`
- **Title & Priority:** Return-Load Discount & Corridor Rate Configuration (`P1`) | **Story Points:** `3` | **Target Portal/App:** Admin Portal (`/admin`), Vehicle Owner Portal (`/owner`)
- **User Story:** As an `ADMIN_FINANCE` user, I want to configure suggested discount bands for `RETURN_LOAD` listings, so that Owners price return trips competitively to avoid empty backhauls.
- **Acceptance Criteria:**
  - **Given** an `OWNER` answers `YES` to the `M09` Return-Load prompt after delivery,
  - **When** the pre-filled `RETURN_LOAD` listing form opens,
  - **Then** `M18` suggests a discounted `price_amount` based on the configured `RETURN_LOAD` band (editable by the Owner).
- **Technical Notes:** Module `M18-Pricing` integrating with `M09-ReturnLoad` (`POST /api/v1/trips/{tripId}/return-load`).
- **Step-by-Step User & System Flow:**
  1. `ADMIN_FINANCE` opens `/admin/pricing/return-load-bands`, configures the default/corridor `RETURN_LOAD` discount percentage band (e.g., `15%`–`30%`, suggested `20%`), and saves via `PUT /api/v1/admin/pricing/return-load-config`.
  2. Backend persists the new band in `pricing_corridor_configs`, writes an audit entry in `M24` `audit_logs`, and invalidates Redis key `pricing:return_load:config`.
  3. Later, an `OWNER` answers `YES` to the `M09` Return-Load prompt after delivery (`POST /api/v1/trips/{tripId}/return-load`).
  4. `M09` calls `M18-Pricing` to compute a suggested `price_amount` by applying the configured discount band to the outbound trip's rate/corridor benchmark.
  5. The `/owner/listings/new?sourceTripId={tripId}` form opens pre-filled with `listing_type = 'RETURN_LOAD'` and the suggested discounted `price_amount`, which the Owner can adjust before publishing.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/admin/pricing/return-load-bands`, `/owner/listings/new`.
  - **Controls:** Admin: Min/Max/Suggested Discount % numeric inputs, Corridor selector, **Save Config** button. Owner: Pre-filled `price_amount` input with helper badge `"Suggested 20% Return-Load discount applied"`.
  - **Client Validation:** Admin: `0 <= minDiscount <= suggestedDiscount <= maxDiscount <= 60` (`"Discount must be between 0% and 60%"`).
  - **Loading / Feedback States:** Confirmation dialog on Admin save; green toast `"Return-load pricing band updated"`.
- **API Contract & Error Handling:**
  - `PUT /api/v1/admin/pricing/return-load-config` (Auth: `ADMIN_FINANCE`, `ADMIN_SUPER`)
    - **Request:** `{ "corridorCode": "DEFAULT", "minDiscountPct": 15.0, "suggestedDiscountPct": 20.0, "maxDiscountPct": 30.0 }`
    - **Response (`200 OK`):** `{ "id": "uuid", "corridorCode": "DEFAULT", "suggestedDiscountPct": 20.0, "updatedAt": "timestamptz" }`
  - `GET /api/v1/pricing/return-load-suggestion?sourceTripId={tripId}` (Auth: `OWNER`) -> `200 OK` `{ "basePrice": 15000.00, "suggestedDiscountPct": 20.0, "suggestedPrice": 12000.00 }`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-PRC-INVALID_BAND`), `403 Forbidden` (`ERR-AUTH-FORBIDDEN`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `pricing_corridor_configs` (`id` UUID PK, `corridor_code` VARCHAR(50) UNIQUE NOT NULL, `min_discount_pct` NUMERIC(5,2), `suggested_discount_pct` NUMERIC(5,2), `max_discount_pct` NUMERIC(5,2), `updated_by` UUID, `updated_at` TIMESTAMPTZ), `audit_logs`.
  - **Redis Keys:** `pricing:return_load:config` (TTL 1h, invalidated on `PUT`).

---

### US-M18-03
- **Story ID:** `US-M18-03`
- **Title & Priority:** Counter-Offer Price Negotiation Within Guardrails (`P1`) | **Story Points:** `3` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Customer Portal (`/customer`)
- **User Story:** As an `OWNER`, I want to send a Counter-Offer price on a booking request within platform min/max guardrails, so that I can negotiate fair rates for difficult routes or loads.
- **Acceptance Criteria:**
  - **Given** a `booking_requests` record is in `REQUESTED` or `ON_HOLD`,
  - **When** the Owner submits a counter-offer `offered_price` within `M18` guardrails,
  - **Then** the Customer is notified via `M13` to accept or reject the counter-offer before `response_deadline` expires.
- **Technical Notes:** Module `M18-Pricing` + `M08-Request`. Enforces `response_deadline` via Quartz `ResponseWindowExpiryJob` (`JOB-03`).
- **Step-by-Step User & System Flow:**
  1. Owner opens an incoming booking request (`status = 'REQUESTED'` or `'ON_HOLD'`) in `/owner/requests/{requestId}` and clicks **Send Counter-Offer**.
  2. Owner enters `counterPrice` and optional `note` and clicks **Submit Counter-Offer**.
  3. Frontend calls `POST /api/v1/requests/{requestId}/counter-offer`.
  4. `M18` validates `counterPrice` against the listing's min/max guardrail band (e.g., `±25%` of quoted fare) and `M08` locks `booking_requests` (`FOR UPDATE`), verifying `status IN ('REQUESTED', 'ON_HOLD')` and `NOW() < response_deadline`.
  5. `M18` inserts a `counter_offers` record (`status = 'PENDING_CUSTOMER'`), emits `CounterOfferSentEvent` (`EVT-28`), and `M13-Notifications` pushes a real-time alert to the Customer.
  6. Customer opens the request in `/customer/requests/{requestId}` and clicks **Accept Counter-Offer** (`POST /api/v1/requests/{requestId}/counter-offer/accept`) or **Reject** (`.../reject`).
  7. On Customer acceptance, `booking_requests.offered_price` is updated to `counterPrice` and `M08` executes atomic acceptance (`AcceptRequestUseCase`: creates `shipments` + `trips`, cancels `JOB-03`, emits `EVT-11`).
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/owner/requests/{requestId}`, `/customer/requests/{requestId}`.
  - **Controls:** Numeric `counterPrice` input displaying allowed min/max guardrail range, countdown timer to `response_deadline`, **Submit Counter-Offer** button; Customer sees **Accept ₹{counterPrice}** and **Decline** buttons.
  - **Client Validation:** `counterPrice >= minAllowed && counterPrice <= maxAllowed` (`"Counter-offer must be between ₹{min} and ₹{max}"`).
  - **Loading / Feedback States:** Disable buttons while submitting; if `response_deadline` passed (`409`), show `"This request has already expired."`
- **API Contract & Error Handling:**
  - `POST /api/v1/requests/{requestId}/counter-offer` (Auth: `OWNER`)
    - **Request:** `{ "counterPrice": 16500.00, "note": "Hill route surcharge" }`
    - **Response (`201 Created`):** `{ "counterOfferId": "uuid", "requestId": "uuid", "counterPrice": 16500.00, "status": "PENDING_CUSTOMER", "expiresAt": "timestamptz" }`
  - `POST /api/v1/requests/{requestId}/counter-offer/accept` (Auth: `CUSTOMER`, `BIZ_BOOKER`) -> `200 OK` `{ "requestId": "uuid", "status": "ACCEPTED", "shipmentId": "uuid", "tripId": "uuid" }`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-PRC-OUTSIDE_GUARDRAILS`), `409 Conflict` (`ERR-REQ-EXPIRED`, `ERR-REQ-INVALID_STATE`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `counter_offers` (`id` UUID PK, `booking_request_id` UUID NOT NULL REFERENCES `booking_requests(id)`, `offered_by` UUID NOT NULL, `counter_price` NUMERIC(12,2) NOT NULL, `note` VARCHAR(300), `status` VARCHAR(20) CHECK (`status IN ('PENDING_CUSTOMER','ACCEPTED','REJECTED','EXPIRED')`), `created_at` TIMESTAMPTZ), `booking_requests` (`offered_price`, `response_deadline`, `version`).
  - **Kafka Events:** Publishes `EVT-28` (`CounterOfferSentEvent`); on accept publishes `EVT-11` (`RequestAcceptedEvent`).
  - **Quartz Job:** `ResponseWindowExpiryJob` (`JOB-03`).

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
- **Step-by-Step User & System Flow:**
  1. `M11-Tracking` ingests GPS pings (`POST /api/v1/tracking/trips/{tripId}/pings`) and detects `is_mock = true` or generates `DEVIATION` / `GPS_LOST` in `tracking_alerts`, publishing `EVT-30` / `TrackingAlertEvent` (`EVT-31`) to Kafka.
  2. `M19-Trust` consumes `EVT-30` / `EVT-31` and checks a Redis deduplication window (`trust:dedup:{tripId}:{eventType}`, TTL 5m) to avoid double-penalizing burst pings.
  3. `M19` inserts an immutable `trust_audit_logs` record (`delta = -15` for `MOCK_GPS`, `-5` for `DEVIATION`, `-3` for `GPS_LOST`), increments `risk_counter`, and clamps `trust_scores.score` between `0` and `100`.
  4. `M19` invalidates Redis trust badge cache (`trust:badge:vehicle:{vehicleId}`, `trust:badge:owner:{ownerId}`).
  5. If `is_mock = true` or `score < 50`, `M19` pushes a high-severity `FRAUD_RISK` alert to STOMP `/topic/admin/control-tower` for `ADMIN_OPS` triage.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/admin/control-tower`, `/admin/trust-alerts`, Flutter `DriverActiveTripScreen` (displays non-blocking warning `"Mock location detected. Please disable mock GPS apps."`).
  - **Controls:** Admin Control Tower Fraud Alert feed with severity pills (`HIGH` for `MOCK_GPS`, `MEDIUM` for `DEVIATION`), **View Trip Replay** & **Suspend Driver/Vehicle** quick actions.
  - **Feedback States:** Real-time badge counter updates on `/admin/control-tower` without page reload.
- **API Contract & Error Handling:**
  - `GET /api/v1/admin/trust/alerts` (Auth: `ADMIN_OPS`, `ADMIN_SUPER`; Query: `severity`, `entityType`, `page`, `size`)
    - **Response (`200 OK`):** `{ "content": [{ "alertId": "uuid", "entityType": "DRIVER", "entityId": "uuid", "reason": "MOCK_GPS_DETECTED", "scoreDelta": -15, "newScore": 65, "tripId": "uuid", "createdAt": "timestamptz" }] }`
  - **Errors:** `{ "code", "message", "traceId" }`: `403 Forbidden` (`ERR-AUTH-FORBIDDEN`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `trust_scores` (`id` UUID PK, `entity_type` VARCHAR(15) CHECK (`entity_type IN ('OWNER','VEHICLE','DRIVER')`), `entity_id` UUID NOT NULL, `score` INTEGER NOT NULL DEFAULT 100 CHECK (`score BETWEEN 0 AND 100`), `risk_counter` INTEGER NOT NULL DEFAULT 0, `updated_at` TIMESTAMPTZ, UNIQUE (`entity_type`, `entity_id`)), `trust_audit_logs` (`id` UUID PK, `entity_type`, `entity_id`, `trip_id` UUID, `reason_code` VARCHAR(40), `score_delta` INTEGER, `resulting_score` INTEGER, `created_at` TIMESTAMPTZ).
  - **Redis Keys:** `trust:dedup:{tripId}:{eventType}` (TTL 5m), `trust:badge:{entityType}:{entityId}` (invalidated on score change).
  - **Kafka Events:** Consumes `EVT-30` (`LocationUpdatedEvent`), `EVT-31` (`TrackingAlertEvent`).
  - **STOMP Topic:** `/topic/admin/control-tower`.

---

### US-M19-02
- **Story ID:** `US-M19-02`
- **Title & Priority:** Verified Trust Badge & KYC Compliance Gate (`P1`) | **Story Points:** `3` | **Target Portal/App:** Customer Portal (`/customer`), Vehicle Owner Portal (`/owner`)
- **User Story:** As a `CUSTOMER`, I want to see a "Verified & Trusted" badge on listings whose Owner, Vehicle, and Driver have passed KYC and maintain a high trust score, so that I can book with confidence.
- **Acceptance Criteria:**
  - **Given** an Owner has `vehicles.is_verified = true`, linked `drivers.kyc_status = 'VERIFIED'`, and `M19` trust score `>= 80`,
  - **When** their listing appears in `GET /api/v1/listings/search`,
  - **Then** the API returns `trustBadge: true` and the UI displays the Verified badge.
- **Technical Notes:** Module `M19-Trust` reading `M03-KYC` and `M04-Fleet` state; cached in Redis with event-driven invalidation on KYC/trust changes.
- **Step-by-Step User & System Flow:**
  1. Customer searches for available trucks via `GET /api/v1/listings/search` (`M06-Listing`).
  2. For each active listing, `M06` queries `M19-Trust` (batch lookup) to evaluate `trustBadge`.
  3. `M19` checks Redis cache `trust:badge:listing:{listingId}`; on cache miss, verifies `vehicles.is_verified = true`, `drivers.kyc_status = 'VERIFIED'` (if driver assigned), and `trust_scores.score >= 80` for Owner, Vehicle, and Driver.
  4. `M19` caches `trustBadge` boolean + `ownerTrustScore` in Redis (TTL 10m).
  5. `GET /api/v1/listings/search` returns `trustBadge: true|false` and `trustScore` on each listing card.
  6. Whenever `M03-KYC` updates KYC status or `M19` updates `trust_scores`, an event invalidates the affected `trust:badge:*` keys in Redis.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/customer/search`, `/business/search`, `/owner/listings`.
  - **Controls:** Green **Verified & Trusted** shield badge with tooltip `"KYC Verified + Trust Score ≥ 80"`, plus optional `"Verified Only"` toggle filter in search sidebar.
  - **Loading / Feedback States:** If `trustBadge: false`, omit the badge cleanly (do not show a negative badge on search cards unless score `< 50`).
- **API Contract & Error Handling:**
  - `GET /api/v1/listings/search` (Auth: `CUSTOMER`, `BIZ_*`; Query: `lat`, `lng`, `radiusKm`, `qtyKg`, `verifiedOnly`)
    - **Response (`200 OK`):** `{ "content": [{ "listingId": "uuid", "vehicleRegNo": "KA01AB1234", "trustBadge": true, "trustScore": 92, "priceAmount": 15000.00 }] }`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-LST-INVALID_SEARCH_PARAMS`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `vehicles` (`is_verified`), `drivers` (`kyc_status`), `listings` (`owner_id`, `vehicle_id`, `driver_id`), `trust_scores` (`score`).
  - **Redis Keys:** `trust:badge:listing:{listingId}` (TTL 10m; invalidated on KYC or trust score update events).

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
- **Step-by-Step User & System Flow:**
  1. Driver opens an active or recently delivered trip (`PICKED_UP`, `IN_TRANSIT`, `DELIVERED`) in the Flutter Driver App and taps **Log Expense**.
  2. Driver selects `category` (`FUEL`, `TOLL`, `WEIGHBRIDGE`, `OTHER`), enters `amount` and optional `notes`, and captures/selects a receipt photo.
  3. If offline, Flutter persists the payload + local image path in Hive/SQLite and queues it for background sync; when online, app calls `POST /api/v1/expenses/upload-url` to get a MinIO `PUT` pre-signed URL.
  4. App uploads the receipt image directly to MinIO (`transtrack-expenses-private/expenses/{tripId}/{uuid}.jpg`).
  5. App calls `POST /api/v1/trips/{tripId}/expenses` with `Idempotency-Key`, `{ category, amount, notes, receiptObjectKey }`.
  6. `M20-Expenses` verifies `trips.driver_id == jwt.driverId` and `trips.status IN ('PICKED_UP','IN_TRANSIT','ARRIVED_AT_DROP','DELIVERED')`, inserts into `trip_expenses` (`status = 'PENDING_APPROVAL'`), and notifies the Owner via `M13-Notifications`.
- **UI/UX & Client Validation Rules:**
  - **Routes:** Flutter `DriverExpenseScreen`, `/owner/trips/{tripId}/expenses`.
  - **Controls:** Category chips (`FUEL`, `TOLL`, `WEIGHBRIDGE`, `OTHER`), numeric amount input, camera/gallery receipt picker, **Submit Expense** button.
  - **Client Validation:** `amount > 0 && amount <= 100000` (`"Enter a valid expense amount"`), receipt photo required (`"Receipt photo is required"`), image `<= 5 MB`.
  - **Loading / Feedback States:** Show `"Saved offline — will sync automatically"` when offline; show upload progress bar when online. Friendly error `"Could not submit expense. Saved to retry queue."`
- **API Contract & Error Handling:**
  - `POST /api/v1/expenses/upload-url` (Auth: `DRIVER`) -> `200 OK` `{ "objectKey": "expenses/...", "uploadUrl": "https://...", "expiresInSeconds": 300 }`
  - `POST /api/v1/trips/{tripId}/expenses` (Auth: `DRIVER`; Header: `Idempotency-Key`)
    - **Request:** `{ "category": "FUEL|TOLL|WEIGHBRIDGE|OTHER", "amount": 2450.00, "notes": "NH48 Toll", "receiptObjectKey": "expenses/..." }`
    - **Response (`201 Created`):** `{ "expenseId": "uuid", "tripId": "uuid", "status": "PENDING_APPROVAL", "createdAt": "timestamptz" }`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-EXP-INVALID_AMOUNT`), `403 Forbidden` (`ERR-AUTH-NOT_TRIP_DRIVER`), `409 Conflict` (`ERR-EXP-TRIP_NOT_ELIGIBLE`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `trip_expenses` (`id` UUID PK, `trip_id` UUID NOT NULL REFERENCES `trips(id)`, `driver_id` UUID NOT NULL REFERENCES `drivers(id)`, `category` VARCHAR(20) CHECK (`category IN ('FUEL','TOLL','WEIGHBRIDGE','OTHER')`), `amount` NUMERIC(12,2) CHECK (`amount > 0`), `notes` VARCHAR(300), `receipt_object_key` VARCHAR(500) NOT NULL, `status` VARCHAR(20) NOT NULL DEFAULT `'PENDING_APPROVAL'` CHECK (`status IN ('PENDING_APPROVAL','APPROVED','REJECTED')`), `reviewed_by` UUID, `rejection_reason` VARCHAR(300), `reviewed_at` TIMESTAMPTZ, `created_at` TIMESTAMPTZ NOT NULL DEFAULT NOW()).
  - **MinIO Bucket:** `transtrack-expenses-private`.
  - **Kafka Events:** Publishes `EVT-29` (`ExpenseSubmittedEvent`) for `M13-Notifications`.

---

### US-M20-02
- **Story ID:** `US-M20-02`
- **Title & Priority:** Owner Trip Net Profit & Expense Breakdown (`P2`) | **Story Points:** `3` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Owner App (Flutter)
- **User Story:** As an `OWNER`, I want to approve or reject driver-submitted expenses and view net profit per trip, so that I know the true margin of each regular and return-load trip.
- **Acceptance Criteria:**
  - **Given** a completed trip has `M14` payout data and `M20` approved expenses,
  - **When** the Owner opens the Trip Financials view,
  - **Then** the system displays Gross Fare, Platform Commission, Approved Expenses, and Net Trip Profit.
- **Technical Notes:** Module `M20-Expenses` joining `M14-Payments` ledger entries in PostgreSQL 16.
- **Step-by-Step User & System Flow:**
  1. Owner opens `/owner/trips/{tripId}/financials` (or Flutter `OwnerTripFinancialsScreen`).
  2. Frontend calls `GET /api/v1/trips/{tripId}/financials`.
  3. `M20` joins `owner_payouts` / `ledger_entries` (`M14`) with `trip_expenses` (`M20`), generates short-lived MinIO pre-signed URLs for receipt thumbnails, and computes `netProfit = grossFare - commission - totalApprovedExpenses`.
  4. For any `PENDING_APPROVAL` expense, Owner clicks **Approve** or **Reject** (with reason), calling `POST /api/v1/expenses/{expenseId}/decision`.
  5. `M20` verifies `vehicles.owner_id == jwt.userId`, updates `trip_expenses.status` (`APPROVED` or `REJECTED`), `reviewed_by`, and `reviewed_at`, and returns the recalculated `netProfit` to the UI.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/owner/trips/{tripId}/financials`, Flutter `OwnerTripFinancialsScreen`.
  - **Controls:** Financial Summary cards (Gross Fare, Platform Commission, Approved Expenses, Net Profit), Expense table with receipt lightbox preview, **Approve** (green) and **Reject** (red) action buttons.
  - **Client Validation:** Rejecting an expense requires a `rejectionReason` (min 5 chars, `"Please enter a rejection reason"`).
  - **Loading / Feedback States:** Disable action buttons on the row during API call; toast `"Expense approved. Net profit updated."`
- **API Contract & Error Handling:**
  - `GET /api/v1/trips/{tripId}/financials` (Auth: `OWNER`) -> `200 OK` `{ "tripId": "uuid", "listingType": "RETURN_LOAD", "grossFare": 15000.00, "platformCommission": 300.00, "approvedExpenses": 3200.00, "pendingExpenses": 500.00, "netProfit": 11500.00, "expenses": [...] }`
  - `POST /api/v1/expenses/{expenseId}/decision` (Auth: `OWNER`)
    - **Request:** `{ "decision": "APPROVED|REJECTED", "rejectionReason": "string|null" }`
    - **Response (`200 OK`):** `{ "expenseId": "uuid", "status": "APPROVED", "reviewedAt": "timestamptz" }`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-EXP-REASON_REQUIRED`), `403 Forbidden` (`ERR-AUTH-NOT_OWNER`), `409 Conflict` (`ERR-EXP-ALREADY_REVIEWED`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `trip_expenses`, `owner_payouts`, `ledger_entries`, `trips`, `vehicles`.
  - **MinIO Bucket:** `transtrack-expenses-private` (short-lived `GET` pre-signed URLs, 5m TTL).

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
- **Step-by-Step User & System Flow:**
  1. `BIZ_ADMIN` navigates to `/business/team` and clicks **Invite Team Member**.
  2. Admin enters `fullName`, `phone` (E.164), optional `email`, and selects one or more roles (`BIZ_BOOKER`, `BIZ_APPROVER`, `BIZ_FINANCE`, `BIZ_VIEWER`).
  3. Frontend calls `POST /api/v1/business/team/members`.
  4. `M21-Business` extracts `company_id` from the caller's JWT, verifies `BIZ_ADMIN` role, and within `@Transactional` looks up `users` by `phone` (creating an active `users` row if new).
  5. `M21` inserts `(user_id, role, company_id)` into `user_roles` (respecting `UNIQUE (user_id, role, company_id)`).
  6. `M13-Notifications` sends an onboarding SMS/email invite, and the new member appears in the `/business/team` roster.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/business/team`.
  - **Controls:** Team Members table with role badges, **Invite Team Member** modal (`fullName`, `phone`, `email`, role checkboxes), **Revoke Role** action.
  - **Client Validation:** Valid E.164 phone (`^\+[1-9]\d{7,14}$`), valid email format if provided, at least one `BIZ_*` role selected.
  - **Loading / Feedback States:** Disable **Send Invite** while submitting; show `"Duplicate role already assigned to this user"` on `409 Conflict`.
- **API Contract & Error Handling:**
  - `POST /api/v1/business/team/members` (Auth: `BIZ_ADMIN`)
    - **Request:** `{ "fullName": "string", "phone": "+919876543210", "email": "string|null", "roles": ["BIZ_BOOKER", "BIZ_APPROVER"] }`
    - **Response (`201 Created`):** `{ "userId": "uuid", "companyId": "uuid", "roles": ["BIZ_BOOKER", "BIZ_APPROVER"], "grantedAt": "timestamptz" }`
  - `GET /api/v1/business/team/members` (Auth: `BIZ_ADMIN`) -> `200 OK`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-BIZ-INVALID_ROLE`), `403 Forbidden` (`ERR-AUTH-FORBIDDEN`), `409 Conflict` (`ERR-BIZ-ROLE_ALREADY_EXISTS`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `companies` (`id` UUID PK, `name` VARCHAR(150) NOT NULL, `gstin` VARCHAR(20), `approval_limit` NUMERIC(12,2) NOT NULL DEFAULT 0, `credit_limit` NUMERIC(12,2) NOT NULL DEFAULT 0, `created_at` TIMESTAMPTZ), `users` (`id`, `phone` UNIQUE, `email`, `full_name`, `is_active`), `user_roles` (`id`, `user_id`, `role`, `company_id`, `granted_at`, `UNIQUE (user_id, role, company_id)`).

---

### US-M21-02
- **Story ID:** `US-M21-02`
- **Title & Priority:** Threshold-Based B2B Booking Approval Workflow (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Business Portal (`/business`)
- **User Story:** As a `BIZ_APPROVER`, I want booking requests submitted by `BIZ_BOOKER` above our corporate spend threshold to require my approval before reaching the Vehicle Owner, so that corporate budgets are controlled.
- **Acceptance Criteria:**
  - **Given** a `BIZ_BOOKER` submits a booking request with `offered_price > company_approval_limit`,
  - **When** the request is saved,
  - **Then** `booking_requests.status` is set to `PENDING_APPROVAL` (not yet visible to the Owner); once `BIZ_APPROVER` approves, it transitions to `REQUESTED`, schedules Quartz `JOB-03`, and notifies the Owner.
- **Technical Notes:** Module `M21-Business` + `M08-Request`. Matches `RequestSM` state machine (`PENDING_APPROVAL -> REQUESTED`) in `LLD.md`.
- **Step-by-Step User & System Flow:**
  1. `BIZ_BOOKER` submits a booking request (`POST /api/v1/listings/{id}/requests`) with `offered_price`.
  2. `M08-Request` checks `companies.approval_limit` for `jwt.companyId`. Because `offered_price > approval_limit`, `M08` saves `booking_requests` with `status = 'PENDING_APPROVAL'` and `company_id = jwt.companyId` (withholding it from the Owner's inbox and NOT scheduling `JOB-03` yet).
  3. `M13-Notifications` alerts all `BIZ_APPROVER` users in `company_id`.
  4. `BIZ_APPROVER` opens `/business/approvals`, reviews the request details and fare, and clicks **Approve** (`POST /api/v1/business/approvals/{requestId}/approve`) or **Reject** (`.../reject`).
  5. `M21` + `M08` acquire `SELECT ... FOR UPDATE` on `booking_requests`, verify `company_id == jwt.companyId` and `status = 'PENDING_APPROVAL'`, transition `status` to `REQUESTED`, set `response_deadline = NOW() + CFG01`, and schedule Quartz `ResponseWindowExpiryJob` (`JOB-03`).
  6. `M13-Notifications` notifies the Vehicle Owner of the new booking request.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/business/approvals`, `/business/requests/{requestId}`.
  - **Controls:** Pending Approvals queue showing Booker name, Route, Cargo Weight, Offered Price, and Company Threshold; **Approve & Dispatch to Owner** and **Reject** buttons.
  - **Client Validation:** Reject requires a `reason` (min 5 chars).
  - **Confirmation & Feedback States:** Confirmation modal on **Approve** (`"Approve ₹{offered_price} and send to Vehicle Owner?"`). Toast `"Request approved and sent to Vehicle Owner."`
- **API Contract & Error Handling:**
  - `POST /api/v1/business/approvals/{requestId}/approve` (Auth: `BIZ_APPROVER`, `BIZ_ADMIN`) -> `200 OK` `{ "requestId": "uuid", "status": "REQUESTED", "responseDeadline": "timestamptz" }`
  - `POST /api/v1/business/approvals/{requestId}/reject` (Auth: `BIZ_APPROVER`, `BIZ_ADMIN`) -> `200 OK` `{ "requestId": "uuid", "status": "REJECTED" }`
  - **Errors:** `{ "code", "message", "traceId" }`: `403 Forbidden` (`ERR-AUTH-TENANT_MISMATCH`), `409 Conflict` (`ERR-REQ-INVALID_STATE`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `companies` (`approval_limit`), `booking_requests` (`company_id`, `offered_price`, `status`, `response_deadline`, `version`), `b2b_approval_logs` (`id`, `booking_request_id`, `approver_id`, `decision`, `reason`, `decided_at`).
  - **Quartz Job:** `ResponseWindowExpiryJob` (`JOB-03`) scheduled only upon `PENDING_APPROVAL -> REQUESTED`.

---

### US-M21-03
- **Story ID:** `US-M21-03`
- **Title & Priority:** Partner ERP REST API Key & Milestone Webhooks (`P1`) | **Story Points:** `5` | **Target Portal/App:** Partner REST API (`PARTNER_API`)
- **User Story:** As a `PARTNER_API` integrator, I want to create bookings programmatically using a scoped API key and receive signed webhooks on trip milestones, so that our corporate ERP stays synchronized in real time.
- **Acceptance Criteria:**
  - **Given** a `BIZ_ADMIN` generates a scoped `PARTNER_API` key and registers a webhook URL,
  - **When** the ERP calls `POST /api/v1/listings/{id}/requests` with valid HMAC/API key headers,
  - **Then** Traefik/Core Service authenticates the request, and `M13-Notifications` dispatches signed JSON webhooks on `ACCEPTED`, `PICKED_UP`, `DELIVERED`, and `POD` events.
- **Technical Notes:** Module `M21-Business` + `M13-Notifications`. Uses Apache Kafka domain events for reliable webhook delivery with exponential backoff retries.
- **Step-by-Step User & System Flow:**
  1. `BIZ_ADMIN` opens `/business/integrations`, clicks **Generate API Key**, selects scopes (`bookings:write`, `trips:read`), and registers an HTTPS `webhookUrl` + subscribed events (`ACCEPTED`, `PICKED_UP`, `DELIVERED`, `POD`).
  2. `M21` generates a `PARTNER_API` key (`tt_live_...`), stores its SHA-256 `key_hash` and encrypted HMAC signing secret in `partner_api_keys` / `partner_webhooks`, and returns the plaintext key **once** to the UI.
  3. Partner ERP calls `POST /api/v1/listings/{id}/requests` with `X-Api-Key`, `X-Timestamp`, and `X-Signature` (`HMAC-SHA256`) headers.
  4. Spring Security `PartnerApiAuthFilter` validates the key hash, checks timestamp skew (`<= 5m`), verifies HMAC signature, and injects a `PARTNER_API` principal scoped to `company_id`.
  5. When Kafka emits `EVT-11` (`ACCEPTED`), `EVT-18` (`PICKED_UP`), or `EVT-20` (`DELIVERED`/`POD`), `M13-Notifications` matches active `partner_webhooks` for `company_id` and dispatches a signed JSON `POST` (`X-TransTrack-Signature`) with exponential backoff retries (up to 5 attempts).
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/business/integrations`.
  - **Controls:** API Keys table (prefix, scopes, last used, **Revoke** button), **Generate Key** modal with one-time copy box, Webhook URL input + **Test Webhook** button + Delivery Logs drawer.
  - **Client Validation:** `webhookUrl` must be `https://` (`"Webhook URL must use HTTPS"`), at least one scope/event selected.
  - **Feedback States:** Warning banner `"Copy your API key now — it will not be shown again."`
- **API Contract & Error Handling:**
  - `POST /api/v1/business/integrations/api-keys` (Auth: `BIZ_ADMIN`) -> `201 Created` `{ "keyId": "uuid", "apiKey": "tt_live_...", "hmacSecret": "whsec_...", "scopes": ["bookings:write"] }`
  - `POST /api/v1/business/integrations/webhooks` (Auth: `BIZ_ADMIN`) -> `201 Created` `{ "webhookId": "uuid", "url": "https://...", "events": ["ACCEPTED","PICKED_UP","DELIVERED","POD"] }`
  - **Errors:** `{ "code", "message", "traceId" }`: `401 Unauthorized` (`ERR-AUTH-INVALID_API_KEY`), `403 Forbidden` (`ERR-AUTH-INSUFFICIENT_SCOPE`), `422 Unprocessable Entity` (`ERR-BIZ-INVALID_WEBHOOK_URL`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `partner_api_keys` (`id` UUID PK, `company_id` UUID NOT NULL REFERENCES `companies(id)`, `key_prefix` VARCHAR(16), `key_hash` VARCHAR(128) UNIQUE NOT NULL, `hmac_secret_enc` TEXT NOT NULL, `scopes` TEXT[] NOT NULL, `is_active` BOOLEAN DEFAULT TRUE, `created_at` TIMESTAMPTZ), `partner_webhooks` (`id`, `company_id`, `url`, `events` TEXT[], `is_active`), `webhook_deliveries` (`id`, `webhook_id`, `event_type`, `http_status`, `attempt_count`, `next_retry_at`).
  - **Redis Keys:** `partner:key:{keyHash}` (cached auth metadata, TTL 5m; evicted on revoke).
  - **Kafka Events:** Consumes `EVT-11`, `EVT-18`, `EVT-20`.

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
- **Step-by-Step User & System Flow:**
  1. `ADMIN_FINANCE` opens `/admin/monetization/commissions` and views active rules for `(REGULAR, FTL)`, `(REGULAR, PTL)`, `(RETURN_LOAD, FTL)`, and `(RETURN_LOAD, PTL)`.
  2. Admin edits a rate (e.g., `RETURN_LOAD` = `2.00%`) and clicks **Publish New Rule Version**.
  3. Frontend calls `POST /api/v1/admin/monetization/commission-rules`.
  4. `M22` closes the previous rule version (`effective_to = NOW()`), inserts the new version (`effective_from = NOW()`, `version + 1`), records an `audit_logs` entry, and invalidates Redis `monetization:commission:active`.
  5. When `M14-Payments` settles a `DELIVERED` trip (`EVT-20`), it queries `M22` (`getApplicableRate(listingType, loadType, trip.startedAt)`), deducts the exact percentage, and records `PLATFORM_COMMISSION` in `ledger_entries`.
  6. Owners view the applicable commission rate preview when creating listings in `/owner/listings/new`.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/admin/monetization/commissions`, `/owner/listings/new`.
  - **Controls:** Rule matrix table by `listing_type` × `load_type`, numeric `ratePercent` input, **Publish New Rule Version** button, Version History drawer.
  - **Client Validation:** `ratePercent >= 0 && ratePercent <= 25` (`"Commission rate must be between 0% and 25%"`).
  - **Confirmation & Feedback States:** Confirmation modal `"New commission rate will apply to all trips started after publication."`
- **API Contract & Error Handling:**
  - `POST /api/v1/admin/monetization/commission-rules` (Auth: `ADMIN_FINANCE`, `ADMIN_SUPER`)
    - **Request:** `{ "listingType": "RETURN_LOAD", "loadType": "FTL", "ratePercent": 2.00 }`
    - **Response (`201 Created`):** `{ "ruleId": "uuid", "listingType": "RETURN_LOAD", "loadType": "FTL", "ratePercent": 2.00, "version": 3, "effectiveFrom": "timestamptz" }`
  - `GET /api/v1/monetization/commission-rules/active` (Auth: `OWNER`, `ADMIN_FINANCE`) -> `200 OK`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-MON-INVALID_RATE`), `403 Forbidden` (`ERR-AUTH-FORBIDDEN`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `commission_rules` (`id` UUID PK, `listing_type` VARCHAR(20) CHECK (`listing_type IN ('REGULAR','RETURN_LOAD')`), `load_type` VARCHAR(10) CHECK (`load_type IN ('FTL','PTL')`), `rate_percent` NUMERIC(5,2) CHECK (`rate_percent BETWEEN 0 AND 25`), `effective_from` TIMESTAMPTZ NOT NULL, `effective_to` TIMESTAMPTZ, `version` INTEGER NOT NULL, `created_by` UUID NOT NULL), `audit_logs`.
  - **Redis Keys:** `monetization:commission:active` (TTL 1h, invalidated on rule update).

---

### US-M22-02
- **Story ID:** `US-M22-02`
- **Title & Priority:** Optional Fleet SaaS & Featured Listing Subscriptions (`P2`) | **Story Points:** `3` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Business Portal (`/business`)
- **User Story:** As an `OWNER` with multiple vehicles, I want to subscribe to a monthly Fleet Pro plan for advanced telemetry replay and featured load-board placement, so that I maximize fleet utilization.
- **Acceptance Criteria:**
  - **Given** an `OWNER` selects a monthly SaaS plan in `/owner`,
  - **When** the subscription payment succeeds,
  - **Then** `M22` activates the entitlement with an expiry date managed by a Quartz renewal/expiry job and boosts listing visibility in `M07-LoadBoard`.
- **Technical Notes:** Module `M22-Monetization`. Uses Quartz Scheduler for subscription expiry checks and PostgreSQL entitlement flags.
- **Step-by-Step User & System Flow:**
  1. `OWNER` opens `/owner/subscription`, compares `FREE` vs `FLEET_PRO` (monthly) plans, and clicks **Subscribe to Fleet Pro**.
  2. Frontend calls `POST /api/v1/monetization/subscriptions` with `Idempotency-Key` and `{ planCode: 'FLEET_PRO' }`.
  3. `M22` creates a `fleet_subscriptions` row (`status = 'PENDING_PAYMENT'`) and initiates payment via `M14-Payments`.
  4. Upon payment webhook confirmation, `M22` sets `status = 'ACTIVE'`, `starts_at = NOW()`, `expires_at = NOW() + INTERVAL '30 days'`, and updates Redis entitlement cache `owner:{ownerId}:entitlements`.
  5. `M07-LoadBoard` reads `owner:{ownerId}:entitlements` to apply featured placement boost for the Owner's active listings.
  6. Quartz `SubscriptionExpiryJob` (`JOB-17`, runs hourly) expires overdue subscriptions (`expires_at < NOW()`) and invalidates Redis entitlements.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/owner/subscription`, `/business/subscription`.
  - **Controls:** Plan comparison cards, active entitlement badge (`FLEET_PRO` + renewal date), **Subscribe** / **Cancel Auto-Renew** buttons.
  - **Loading / Feedback States:** Disable **Subscribe** during payment redirect; show `"Fleet Pro activated! Featured placement is now live."`
- **API Contract & Error Handling:**
  - `POST /api/v1/monetization/subscriptions` (Auth: `OWNER`, `BIZ_ADMIN`; Header: `Idempotency-Key`)
    - **Request:** `{ "planCode": "FLEET_PRO", "paymentMethod": "UPI|CARD" }`
    - **Response (`201 Created`):** `{ "subscriptionId": "uuid", "planCode": "FLEET_PRO", "status": "ACTIVE|PENDING_PAYMENT", "expiresAt": "timestamptz" }`
  - `GET /api/v1/monetization/subscriptions/me` (Auth: `OWNER`, `BIZ_ADMIN`) -> `200 OK`
  - **Errors:** `{ "code", "message", "traceId" }`: `409 Conflict` (`ERR-MON-ALREADY_SUBSCRIBED`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `fleet_subscriptions` (`id` UUID PK, `subscriber_user_id` UUID NOT NULL REFERENCES `users(id)`, `plan_code` VARCHAR(30) CHECK (`plan_code IN ('FREE','FLEET_PRO','ENTERPRISE')`), `status` VARCHAR(20) CHECK (`status IN ('PENDING_PAYMENT','ACTIVE','EXPIRED','CANCELLED')`), `featured_boost_enabled` BOOLEAN NOT NULL DEFAULT FALSE, `starts_at` TIMESTAMPTZ, `expires_at` TIMESTAMPTZ, `created_at` TIMESTAMPTZ).
  - **Redis Keys:** `owner:{ownerId}:entitlements` (TTL 1h, invalidated on activation/expiry).
  - **Quartz Job:** `SubscriptionExpiryJob` (`JOB-17`).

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
- **Step-by-Step User & System Flow:**
  1. Customer opens a `DELIVERED` or `COMPLETED` shipment in `/customer/shipments/{shipmentId}` (or Flutter prompt) and taps **Rate Delivery**.
  2. Customer selects `ownerStars` (1–5), `driverStars` (1–5), optional tags (`ON_TIME`, `CAREFUL_HANDLING`, `POLITE_DRIVER`), and optional `comment` (max 500 chars), then clicks **Submit Rating**.
  3. Frontend calls `POST /api/v1/ratings/trips/{tripId}/customer-review`.
  4. `M23-Ratings` verifies `shipments.customer_id == jwt.userId` and `trips.status IN ('DELIVERED','COMPLETED')`.
  5. Inside `@Transactional`, `M23` inserts rows into `trip_ratings` (enforcing `UNIQUE (trip_id, rater_user_id, ratee_role)`), recalculates `drivers.rating` (`NUMERIC(3,2)` average) and Owner's aggregate rating in `owner_rating_summaries`.
  6. UI hides the rating prompt and displays `"Thank you for your feedback!"`
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/customer/shipments/{shipmentId}`, `/business/shipments/{shipmentId}`, Flutter `RateDeliveryModal`.
  - **Controls:** Interactive 1–5 star widgets, multi-select tag pills, comment textarea (max 500 chars), **Submit Rating** button.
  - **Client Validation:** Both star ratings must be `1..5` (`"Please select a star rating"`).
  - **Loading / Feedback States:** Disable **Submit Rating** during API call; on `409 Conflict`, show `"You have already rated this trip."`
- **API Contract & Error Handling:**
  - `POST /api/v1/ratings/trips/{tripId}/customer-review` (Auth: `CUSTOMER`, `BIZ_BOOKER`)
    - **Request:** `{ "ownerStars": 5, "driverStars": 5, "tags": ["ON_TIME"], "comment": "Smooth delivery" }`
    - **Response (`201 Created`):** `{ "tripId": "uuid", "driverNewRating": 4.88, "submittedAt": "timestamptz" }`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-RAT-INVALID_STARS`), `409 Conflict` (`ERR-RAT-ALREADY_SUBMITTED`, `ERR-RAT-TRIP_NOT_DELIVERED`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `trip_ratings` (`id` UUID PK, `trip_id` UUID NOT NULL REFERENCES `trips(id)`, `rater_user_id` UUID NOT NULL REFERENCES `users(id)`, `ratee_user_id` UUID NOT NULL, `ratee_role` VARCHAR(15) CHECK (`ratee_role IN ('OWNER','DRIVER','CUSTOMER')`), `stars` INTEGER NOT NULL CHECK (`stars BETWEEN 1 AND 5`), `tags` TEXT[], `comment` VARCHAR(500), `created_at` TIMESTAMPTZ NOT NULL DEFAULT NOW(), UNIQUE (`trip_id`, `rater_user_id`, `ratee_role`)), `drivers` (`rating` NUMERIC(3,2)).
  - **Redis Keys:** Invalidates `driver:{driverId}:profile` and `owner:{ownerId}:rating`.

---

### US-M23-02
- **Story ID:** `US-M23-02`
- **Title & Priority:** Owner Rating of Customer Pickup/Drop Readiness (`P2`) | **Story Points:** `2` | **Target Portal/App:** Vehicle Owner Portal (`/owner`), Owner App (Flutter)
- **User Story:** As an `OWNER`, I want to rate a Customer on cargo readiness and unloading turnaround time after trip completion, so that other Owners know what to expect before accepting their requests.
- **Acceptance Criteria:**
  - **Given** a trip is `DELIVERED` or `COMPLETED`,
  - **When** the Owner submits a 1–5 star rating for the Customer,
  - **Then** `M23` stores the rating and displays the Customer's aggregate readiness score on incoming `booking_requests`.
- **Technical Notes:** Module `M23-Ratings`. Consumed by `M08-Request` when rendering incoming request cards in `/owner`.
- **Step-by-Step User & System Flow:**
  1. Owner opens a `DELIVERED` or `COMPLETED` trip in `/owner/trips/{tripId}` and clicks **Rate Customer**.
  2. Owner selects `1–5` stars, optional tags (`CARGO_READY`, `FAST_UNLOAD`, `DELAYED_DOCK`), and optional comment, then clicks **Submit Rating**.
  3. Frontend calls `POST /api/v1/ratings/trips/{tripId}/owner-review`.
  4. `M23` verifies `vehicles.owner_id == jwt.userId` and `trips.status IN ('DELIVERED','COMPLETED')`, inserts into `trip_ratings` (`ratee_role = 'CUSTOMER'`), and updates Redis `customer:{customerId}:readiness_score`.
  5. When `M08-Request` renders incoming `booking_requests` in `/owner/requests`, it reads the Customer's aggregate readiness score (`avgStars`, `ratingCount`) and displays it on the request card.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/owner/trips/{tripId}`, `/owner/requests`, Flutter `OwnerRateCustomerModal`.
  - **Controls:** 1–5 star selector, tag chips, comment input; incoming request card displays `★ 4.7 (18 trips)` readiness badge.
  - **Client Validation:** `stars` between `1` and `5`.
  - **Feedback States:** Show `"Rating saved"` toast; if already rated (`409`), show `"Already rated"`.
- **API Contract & Error Handling:**
  - `POST /api/v1/ratings/trips/{tripId}/owner-review` (Auth: `OWNER`)
    - **Request:** `{ "stars": 4, "tags": ["CARGO_READY"], "comment": "Quick loading" }`
    - **Response (`201 Created`):** `{ "tripId": "uuid", "customerAvgScore": 4.70, "submittedAt": "timestamptz" }`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-RAT-INVALID_STARS`), `409 Conflict` (`ERR-RAT-ALREADY_SUBMITTED`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `trip_ratings` (`UNIQUE (trip_id, rater_user_id, ratee_role)`), `trips`, `shipments`.
  - **Redis Keys:** `customer:{customerId}:readiness_score` (TTL 1h, invalidated on new rating).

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
- **Step-by-Step User & System Flow:**
  1. `ADMIN_OPS` opens `/admin/control-tower`.
  2. Frontend calls `GET /api/v1/admin/control-tower/snapshot` to load all active trips (`PICKED_UP`, `IN_TRANSIT`, `ARRIVED_AT_DROP`) with latest `veh:{vehicleId}:loc` from Redis and open `tracking_alerts`.
  3. Frontend opens a WebSocket STOMP connection over Traefik and subscribes to `/topic/admin/control-tower`.
  4. As `M11-Tracking` ingests GPS pings and detects `DEVIATION`, `LONG_STOP`, `OVERSPEED`, or `GPS_LOST`, it broadcasts updates to `/topic/admin/control-tower` within `<= 2s`.
  5. React + Leaflet/OSM moves vehicle markers smoothly and highlights alerted vehicles in red/amber.
  6. `ADMIN_OPS` clicks an alert and clicks **Create & Assign Incident Ticket**, calling `POST /api/v1/admin/incidents` (`M12-Incidents`), which creates an `incident_tickets` record and writes to `audit_logs`.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/admin/control-tower`.
  - **Controls:** Full-width Leaflet/OSM map with marker clustering, collapsible right-hand Live Alerts drawer (filter by `DEVIATION`, `LONG_STOP`, `GPS_LOST`), **Assign Incident** modal.
  - **Client Validation:** Incident assignment requires `assigneeUserId` and `severity` (`LOW|MEDIUM|HIGH|CRITICAL`).
  - **Loading / Feedback States:** Show live WebSocket connection status pill (`Connected` green / `Reconnecting...` amber).
- **API Contract & Error Handling:**
  - `GET /api/v1/admin/control-tower/snapshot` (Auth: `ADMIN_OPS`, `ADMIN_SUPER`) -> `200 OK` `{ "activeTrips": [...], "openAlerts": [...] }`
  - `POST /api/v1/admin/incidents` (Auth: `ADMIN_OPS`, `ADMIN_SUPER`)
    - **Request:** `{ "tripId": "uuid", "alertId": "uuid|null", "severity": "HIGH", "assigneeUserId": "uuid", "notes": "Calling driver" }`
    - **Response (`201 Created`):** `{ "ticketId": "uuid", "status": "OPEN", "createdAt": "timestamptz" }`
  - **Errors:** `{ "code", "message", "traceId" }`: `403 Forbidden` (`ERR-AUTH-FORBIDDEN`), `404 Not Found` (`ERR-TRP-NOT_FOUND`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `trips`, `tracking_alerts`, `incident_tickets` (`id` UUID PK, `trip_id` UUID REFERENCES `trips(id)`, `alert_id` UUID REFERENCES `tracking_alerts(id)`, `severity` VARCHAR(15), `assignee_user_id` UUID, `status` VARCHAR(20) DEFAULT `'OPEN'`, `notes` TEXT, `created_at` TIMESTAMPTZ), `audit_logs`.
  - **Redis Keys:** `veh:{vehicleId}:loc`.
  - **STOMP Topic:** `/topic/admin/control-tower` (`<= 2s` SLA).

---

### US-M24-02
- **Story ID:** `US-M24-02`
- **Title & Priority:** Owner, Vehicle & Driver KYC Verification Queue (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Admin Portal (`/admin`)
- **User Story:** As an `ADMIN_OPS` user, I want to review pending Owner, Vehicle, and Driver KYC documents and approve or reject them with a reason, so that only verified fleets operate on TransTrack.
- **Acceptance Criteria:**
  - **Given** a pending KYC submission with documents stored in MinIO,
  - **When** `ADMIN_OPS` inspects the pre-signed document images and clicks "Approve" or "Reject (with reason)",
  - **Then** `vehicles.is_verified` or `drivers.kyc_status` (`VERIFIED` / `REJECTED`) is updated, `M13` notifies the Owner, and an audit log entry is saved.
- **Technical Notes:** Module `M24-Admin` + `M03-KYC`. Uses short-lived MinIO pre-signed URLs for secure document viewing.
- **Step-by-Step User & System Flow:**
  1. `ADMIN_OPS` opens `/admin/kyc-queue` (`GET /api/v1/admin/kyc/pending`).
  2. Admin selects a pending `VEHICLE` or `DRIVER` submission; frontend calls `GET /api/v1/admin/kyc/{kycId}` to fetch metadata and 5-minute MinIO pre-signed `GET` URLs for RC/Permit/DL images.
  3. Admin inspects the document images and clicks **Approve** or **Reject** (entering `rejectionReason` if rejecting).
  4. Frontend calls `POST /api/v1/admin/kyc/{kycId}/decision`.
  5. Inside `@Transactional`, `M24` + `M03-KYC` update `kyc_documents.status` (`VERIFIED` / `REJECTED`), set `vehicles.is_verified = TRUE` (for vehicle) or `drivers.kyc_status = 'VERIFIED'|'REJECTED'` (for driver), write an immutable `audit_logs` record, and invalidate `trust:badge:*` in Redis.
  6. `M03` emits `KycDecisionEvent` (`EVT-05`) to Kafka so `M13-Notifications` notifies the Owner.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/admin/kyc-queue`, `/admin/kyc-queue/{kycId}`.
  - **Controls:** Filter tabs (`ALL`, `VEHICLE`, `DRIVER`), document zoom/rotate viewer, **Approve** (green) and **Reject** (red) buttons, rejection reason modal.
  - **Client Validation:** `rejectionReason` is mandatory on Reject (min 10 chars, `"Please provide a clear rejection reason for the Owner"`).
  - **Loading / Feedback States:** Disable decision buttons during submission; toast `"KYC approved"` or `"KYC rejected and Owner notified"`.
- **API Contract & Error Handling:**
  - `GET /api/v1/admin/kyc/pending` (Auth: `ADMIN_OPS`, `ADMIN_SUPER`) -> `200 OK`
  - `POST /api/v1/admin/kyc/{kycId}/decision` (Auth: `ADMIN_OPS`, `ADMIN_SUPER`)
    - **Request:** `{ "decision": "VERIFIED|REJECTED", "rejectionReason": "string|null" }`
    - **Response (`200 OK`):** `{ "kycId": "uuid", "entityType": "VEHICLE|DRIVER", "status": "VERIFIED|REJECTED", "reviewedAt": "timestamptz" }`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-KYC-REASON_REQUIRED`), `403 Forbidden` (`ERR-AUTH-FORBIDDEN`), `409 Conflict` (`ERR-KYC-ALREADY_REVIEWED`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `kyc_documents` (`id` UUID PK, `entity_type` VARCHAR(15), `entity_id` UUID NOT NULL, `doc_type` VARCHAR(30), `minio_object_key` VARCHAR(500) NOT NULL, `status` VARCHAR(20) DEFAULT `'PENDING'`, `rejection_reason` VARCHAR(500), `reviewed_by` UUID, `reviewed_at` TIMESTAMPTZ), `vehicles` (`is_verified`), `drivers` (`kyc_status`), `audit_logs`.
  - **MinIO Bucket:** `transtrack-kyc-private`.
  - **Kafka Events:** Publishes `EVT-05` (`KycDecisionEvent`).

---

### US-M24-03
- **Story ID:** `US-M24-03`
- **Title & Priority:** Platform Configuration & Immutable Audit Trail (`P1`) | **Story Points:** `3` | **Target Portal/App:** Admin Portal (`/admin`)
- **User Story:** As an `ADMIN_SUPER` user, I want to update platform parameters (such as response window `CFG01`, 30-min hold duration, and 200m geofence radius) with an immutable audit log, so that operations can tune thresholds without code deployments.
- **Acceptance Criteria:**
  - **Given** `ADMIN_SUPER` updates a configuration parameter in `/admin/settings`,
  - **When** the change is saved,
  - **Then** the new value takes effect for subsequent Quartz jobs/geofences, and an immutable audit record (`actor_id`, `old_value`, `new_value`, `timestamp`) is written to PostgreSQL.
- **Technical Notes:** Module `M24-Admin`. Configuration cached in Redis 7 and invalidated on update.
- **Step-by-Step User & System Flow:**
  1. `ADMIN_SUPER` opens `/admin/settings` (`GET /api/v1/admin/configs`) and views current platform parameters (`CFG01_RESPONSE_WINDOW_MIN`, `HOLD_DURATION_MIN`, `GEOFENCE_RADIUS_M`, `CLAIM_WINDOW_HOURS`).
  2. Admin modifies a value (e.g., `GEOFENCE_RADIUS_M` from `200` to `250`) and clicks **Save Changes**.
  3. Frontend sends `PUT /api/v1/admin/configs/{configKey}`.
  4. `M24-Admin` validates `ADMIN_SUPER` role and range bounds, updates `platform_configs`, inserts an append-only row into `audit_logs` (`actor_id`, `action = 'CONFIG_UPDATE'`, `old_value`, `new_value`, `created_at`), and deletes `config:{configKey}` from Redis.
  5. Subsequent Quartz jobs (`JOB-01`..`JOB-04`) and `M11-Tracking` geofence checks read the refreshed value from Redis/DB.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/admin/settings`, `/admin/audit-logs`.
  - **Controls:** Key-value configuration form with unit labels (`minutes`, `meters`, `hours`), **Save Changes** button, and read-only **Audit Trail** tab.
  - **Client Validation:** `GEOFENCE_RADIUS_M` (`50..2000`), `HOLD_DURATION_MIN` (`5..120`), `CFG01_RESPONSE_WINDOW_MIN` (`5..1440`).
  - **Confirmation & Feedback States:** Confirmation modal showing `Old Value -> New Value` before saving; green toast `"Configuration updated and audited."`
- **API Contract & Error Handling:**
  - `GET /api/v1/admin/configs` (Auth: `ADMIN_SUPER`, `ADMIN_OPS`) -> `200 OK`
  - `PUT /api/v1/admin/configs/{configKey}` (Auth: `ADMIN_SUPER`)
    - **Request:** `{ "value": "250", "reason": "Widen rural depot geofence" }`
    - **Response (`200 OK`):** `{ "configKey": "GEOFENCE_RADIUS_M", "oldValue": "200", "newValue": "250", "updatedAt": "timestamptz" }`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-CFG-OUT_OF_RANGE`), `403 Forbidden` (`ERR-AUTH-SUPER_ADMIN_REQUIRED`), `404 Not Found` (`ERR-CFG-KEY_NOT_FOUND`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `platform_configs` (`config_key` VARCHAR(60) PK, `config_value` VARCHAR(200) NOT NULL, `value_type` VARCHAR(20) NOT NULL, `updated_by` UUID NOT NULL, `updated_at` TIMESTAMPTZ NOT NULL DEFAULT NOW()), `audit_logs` (append-only: `id` UUID PK, `actor_id` UUID NOT NULL, `action` VARCHAR(50) NOT NULL, `target_entity` VARCHAR(80), `old_value` JSONB, `new_value` JSONB, `created_at` TIMESTAMPTZ NOT NULL DEFAULT NOW()).
  - **Redis Keys:** `config:{configKey}` (TTL 1h, evicted on `PUT`).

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
- **Step-by-Step User & System Flow:**
  1. `ADMIN_FINANCE` opens `/admin/analytics` or `OWNER` opens `/owner/analytics` and selects a date range (`fromDate`, `toDate`).
  2. Frontend calls `GET /api/v1/reports/return-load-utilization?fromDate=...&toDate=...`.
  3. `M25-Reports` checks Redis cache (`report:rl:{scopeId}:{fromDate}:{toDate}`, TTL 10m), scoping strictly to `ownerId = jwt.userId` when caller is `OWNER`.
  4. On cache miss, `M25` runs a read-only SQL aggregation joining `trips`, `shipments`, `booking_requests`, `listings` (`listing_type`), and `owner_payouts`, plus TimescaleDB distance aggregates, computing `totalTrips`, `returnLoadTrips`, `conversionPct`, `emptyKmAvoided`, and `incrementalRevenue`.
  5. UI renders KPI cards and a grouped bar/line chart comparing `REGULAR` vs `RETURN_LOAD` performance.
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/admin/analytics`, `/owner/analytics`.
  - **Controls:** Date-range preset picker (`Last 7d`, `Last 30d`, `Quarter`, `Custom`), KPI summary cards, interactive chart (`REGULAR` vs `RETURN_LOAD`).
  - **Client Validation:** `fromDate <= toDate` and range `<= 365 days` (`"Date range cannot exceed 365 days"`).
  - **Loading / Feedback States:** Chart skeleton while loading; empty-state illustration `"No completed trips found for this date range."`
- **API Contract & Error Handling:**
  - `GET /api/v1/reports/return-load-utilization` (Auth: `ADMIN_FINANCE`, `ADMIN_SUPER`, `OWNER`; Query: `fromDate`, `toDate`)
    - **Response (`200 OK`):** `{ "totalTrips": 120, "regularTrips": 84, "returnLoadTrips": 36, "returnLoadConversionPct": 30.0, "emptyKmAvoided": 12450.5, "incrementalRevenue": 418000.00, "series": [...] }`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-RPT-INVALID_DATE_RANGE`), `403 Forbidden` (`ERR-AUTH-FORBIDDEN`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL / TimescaleDB:** Read-only queries across `trips`, `listings`, `owner_payouts`, and TimescaleDB continuous aggregate `trip_distance_daily_cagg` (derived from `location_pings`).
  - **Redis Keys:** `report:rl:{scopeId}:{fromDate}:{toDate}` (TTL 10m).

---

### US-M25-02
- **Story ID:** `US-M25-02`
- **Title & Priority:** Exportable Tax-Ready Trip & Financial CSV/PDF Reports (`P1`) | **Story Points:** `3` | **Target Portal/App:** Business Portal (`/business`), Admin Portal (`/admin`), Vehicle Owner Portal (`/owner`)
- **User Story:** As a `BIZ_FINANCE`, `ADMIN_FINANCE`, or `OWNER` user, I want to export filtered trip, escrow, commission, and expense reports as CSV or PDF, so that I can file taxes and complete financial audits.
- **Acceptance Criteria:**
  - **Given** a user applies date, status, and `company_id`/`owner_id` filters in the Reports tab,
  - **When** they click "Export CSV" or "Export PDF",
  - **Then** `M25` generates the file using open-source libraries (Apache Commons CSV / OpenPDF) and streams the download securely.
- **Technical Notes:** Module `M25-Reports`. 100% open-source **Apache Commons CSV** and **OpenPDF**; large async exports can be stored in MinIO with a pre-signed download notification.
- **Step-by-Step User & System Flow:**
  1. `BIZ_FINANCE`, `ADMIN_FINANCE`, or `OWNER` opens the Reports tab, sets `reportType` (`TRIPS`, `ESCROW_LEDGER`, `COMMISSIONS`, `EXPENSES`), `fromDate`, `toDate`, and `status` filters, and clicks **Export CSV** or **Export PDF**.
  2. Frontend calls `POST /api/v1/reports/exports` with `{ reportType, format: 'CSV'|'PDF', filters }`.
  3. `M25` enforces tenant/owner isolation (`company_id` for `BIZ_FINANCE`, `owner_id` for `OWNER`) and checks row count.
  4. For small exports (`<= 5,000` rows), `M25` streams the **Apache Commons CSV** or **OpenPDF** output synchronously (`200 OK`, `Content-Disposition: attachment`).
  5. For large exports (`> 5,000` rows), `M25` inserts a `report_export_jobs` row (`QUEUED`), returns `202 Accepted` `{ jobId }`, generates the file asynchronously, uploads it to MinIO (`transtrack-reports-private`), and notifies the user via `M13-Notifications` with a 15-minute pre-signed download URL (`GET /api/v1/reports/exports/{jobId}/download`).
- **UI/UX & Client Validation Rules:**
  - **Routes:** `/business/reports`, `/admin/reports`, `/owner/reports`.
  - **Controls:** Report Type select, Date Range picker, Status filter, **Export CSV** & **Export PDF** buttons, Recent Async Exports table with download links.
  - **Client Validation:** Mandatory `fromDate` and `toDate` (`fromDate <= toDate`).
  - **Loading / Feedback States:** Spinner on clicked export button; if async (`202`), show toast `"Large report queued. We will notify you when it is ready to download."`
- **API Contract & Error Handling:**
  - `POST /api/v1/reports/exports` (Auth: `BIZ_FINANCE`, `ADMIN_FINANCE`, `OWNER`)
    - **Request:** `{ "reportType": "TRIPS|ESCROW_LEDGER|COMMISSIONS|EXPENSES", "format": "CSV|PDF", "fromDate": "2026-11-01", "toDate": "2026-11-30", "status": "COMPLETED" }`
    - **Response:** `200 OK` (binary stream) or `202 Accepted` `{ "jobId": "uuid", "status": "QUEUED" }`
  - `GET /api/v1/reports/exports/{jobId}/download` (Auth: `BIZ_FINANCE`, `ADMIN_FINANCE`, `OWNER`) -> `200 OK` `{ "downloadUrl": "https://...", "expiresInSeconds": 900 }`
  - **Errors:** `{ "code", "message", "traceId" }`: `400 Bad Request` (`ERR-RPT-INVALID_FILTERS`), `403 Forbidden` (`ERR-AUTH-FORBIDDEN`), `404 Not Found` (`ERR-RPT-EXPORT_NOT_FOUND`).
- **Database, Cache & Event Specifications:**
  - **PostgreSQL Tables:** `report_export_jobs` (`id` UUID PK, `requested_by` UUID NOT NULL REFERENCES `users(id)`, `company_id` UUID, `report_type` VARCHAR(30) NOT NULL, `format` VARCHAR(10) CHECK (`format IN ('CSV','PDF')`), `filters` JSONB NOT NULL, `status` VARCHAR(20) CHECK (`status IN ('QUEUED','PROCESSING','COMPLETED','FAILED')`), `minio_object_key` VARCHAR(500), `created_at` TIMESTAMPTZ NOT NULL DEFAULT NOW()), `trips`, `ledger_entries`, `owner_payouts`, `trip_expenses`.
  - **MinIO Bucket:** `transtrack-reports-private`.
