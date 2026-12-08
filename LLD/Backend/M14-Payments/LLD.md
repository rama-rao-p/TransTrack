# LLD: M14 Payments, Escrow, Invoicing & Payouts Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M14 |
| Module Name | Payments, Escrow, Invoicing & Payouts |
| Purpose | Collect advance/balance, hold in escrow, release/freeze/split, refunds, invoices, owner payouts, wallet, coupons, COD |
| Requirements | FR-30, FR-60, FR-68 – FR-73, FR-153 – FR-160, FR-197 (escrow side), FR-211 (credit), LC-07, LC-08 |
| Web Screens | WS-CUS-09, WS-OWN-13, WS-COM-08, WS-ADM-08, WS-ADM-09 |
| APIs | API-PAY-01 … API-PAY-14 |
| Tables | T-payments, T-escrows, T-escrow_ledger, T-refunds, T-invoices, T-payouts, T-bank_accounts, T-wallets, T-wallet_txns, T-coupons, T-cash_collections |
| Events | EVT-25 PaymentCaptured, EVT-26 EscrowStatusChanged, EVT-27 PayoutCompleted, EVT-28 RefundProcessed |
| Jobs | JOB-06 AdvancePaymentTimeoutJob, JOB-07 EscrowReleaseJob, JOB-10 PayoutBatchJob, JOB-24 CreditStatementJob |
| Config | CFG-10, CFG-11, CFG-12, CFG-13, CFG-14, CFG-27 |
| Errors | ERR-PAY-SIGNATURE_INVALID, ERR-PAY-AMOUNT_MISMATCH, ERR-PAY-ESCROW_FROZEN, ERR-PAY-ADVANCE_LIMIT |

---

## 2. Business Rules

### 2.1 Escrow Status (FR-160)
```
PENDING → HELD → PARTIALLY_RELEASED → RELEASED
                ↘ FROZEN
                ↘ REFUNDED
                ↘ CANCELLED_UNPAID
```

### 2.2 Key Rules
1. On EVT-11 (accepted): create escrow `PENDING` with `advance = fare × CFG-10%`, N-06 "Pay advance within 30 min". JOB-06 releases booking if unpaid (CFG-11).
2. **Payment** (FR-68): API-PAY-01 creates Razorpay order → client pays → API-PAY-02 verify + **webhook API-PAY-03** (signature check, idempotent). **Webhook is source of truth**.
3. Funds held using **Razorpay Route (on-hold transfers)** (FR-154). Ledger entries double-entry in T-escrow_ledger.
4. **Release** (FR-155): JOB-07 runs when `delivered_at + claim window (CFG-12)` passed and no open claim → release `amount − commission (CFG-14)` to owner → EVT-26.
5. **Balance** (FR-156): online at delivery, or cash/to-pay recorded by driver (API-PAY-06).
6. **Cancellation split** (FR-157): M15 returns `{customerRefund, ownerCredit, platformFee}` → refunds to original method.
7. **Freeze** (FR-158): EVT on claim/dispute → FROZEN until M16 decides.
8. **Driver advance** (FR-159): ≤ CFG-13% of escrow, after PICKED_UP → partial transfer.
9. **Invoices** (FR-70, LC-08): freight invoice to customer after delivery; commission/subscription invoice to owner. GST lines, sequential numbering per FY; PDF via M17 template engine.
10. **Earnings & payouts** (FR-71): JOB-10 daily/weekly per owner preference; bank account verified by penny-drop.
11. **Credit billing** (FR-69, FR-211): business accounts with `credit_limit`; JOB-24 monthly consolidated invoice; due date reminders.
12. **Coupons** (FR-30) and **wallet/loyalty credits** (FR-220): applied before tax; validated by API-PAY-11.
13. **Reconciliation** (W8): daily settlement report matching gateway vs ledger (API-PAY-14).

---

## 3. Class Diagram

```
com.transtrack.core.payment/
├── api/
│   ├── PaymentController.java
│   ├── AdminPaymentController.java
│   ├── dto/
│   │   ├── PaymentOrderRequest.java
│   │   ├── PaymentOrderResponse.java
│   │   ├── PaymentVerifyRequest.java
│   │   ├── EscrowResponse.java
│   │   ├── DriverAdvanceRequest.java
│   │   ├── CashCollectionRequest.java
│   │   ├── InvoiceResponse.java
│   │   ├── EarningsResponse.java
│   │   ├── PayoutResponse.java
│   │   ├── BankAccountRequest.java
│   │   ├── WalletResponse.java
│   │   ├── CouponValidateRequest.java
│   │   ├── ReconciliationResponse.java
│   │   └── EscrowOverrideRequest.java
│   └── OpenAPI annotations
├── application/
│   ├── CreatePaymentOrderUseCase.java
│   ├── VerifyPaymentUseCase.java
│   ├── HandlePaymentWebhookUseCase.java
│   ├── GetEscrowUseCase.java
│   ├── RequestDriverAdvanceUseCase.java
│   ├── RecordCashCollectionUseCase.java
│   ├── GetInvoicesUseCase.java
│   ├── GetEarningsUseCase.java
│   ├── GetPayoutsUseCase.java
│   ├── ManageBankAccountUseCase.java
│   ├── GetWalletUseCase.java
│   ├── ValidateCouponUseCase.java
│   ├── GetReconciliationUseCase.java
│   ├── OverrideEscrowUseCase.java
│   └── ProcessRefundUseCase.java
├── domain/
│   ├── Payment.java (Entity)
│   ├── PaymentStatus.java (Enum: PENDING, CAPTURED, FAILED, REFUNDED)
│   ├── PaymentMethod.java (Enum: UPI, CARD, NETBANKING, WALLET, CASH, TO_PAY, CREDIT)
│   ├── Escrow.java (Entity)
│   ├── EscrowStatus.java (Enum: PENDING, HELD, PARTIALLY_RELEASED, RELEASED, FROZEN, REFUNDED, CANCELLED_UNPAID)
│   ├── EscrowLedgerEntry.java (Entity)
│   ├── Refund.java (Entity)
│   ├── Invoice.java (Entity)
│   ├── InvoiceType.java (Enum: FREIGHT, COMMISSION, SUBSCRIPTION, CREDIT_STATEMENT)
│   ├── Payout.java (Entity)
│   ├── BankAccount.java (Entity)
│   ├── Wallet.java (Entity)
│   ├── WalletTransaction.java (Entity)
│   ├── Coupon.java (Entity)
│   ├── CashCollection.java (Entity)
│   ├── PaymentPolicy.java (Domain service)
│   ├── EscrowPolicy.java (Domain service)
│   ├── InvoiceGenerator.java (Domain service)
│   └── ReconciliationService.java
├── infrastructure/
│   ├── PaymentRepository.java (JPA)
│   ├── EscrowRepository.java (JPA)
│   ├── EscrowLedgerRepository.java (JPA)
│   ├── RefundRepository.java (JPA)
│   ├── InvoiceRepository.java (JPA)
│   ├── PayoutRepository.java (JPA)
│   ├── BankAccountRepository.java (JPA)
│   ├── WalletRepository.java (JPA)
│   ├── WalletTransactionRepository.java (JPA)
│   ├── CouponRepository.java (JPA)
│   ├── CashCollectionRepository.java (JPA)
│   ├── RazorpayAdapter.java (Resilience4j)
│   ├── PennyDropAdapter.java
│   └── PdfInvoiceGenerator.java (Thymeleaf + Flying Saucer)
├── events/
│   ├── PaymentCapturedEvent.java
│   ├── EscrowStatusChangedEvent.java
│   ├── PayoutCompletedEvent.java
│   └── RefundProcessedEvent.java
├── jobs/
│   ├── AdvancePaymentTimeoutJob.java
│   ├── EscrowReleaseJob.java
│   ├── PayoutBatchJob.java
│   └── CreditStatementJob.java
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-PAY-01: Create Payment Order
```yaml
api_id: API-PAY-01
name: Create Gateway Order
method: POST
path: /api/v1/payments/orders
roles: [CUSTOMER, OWNER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  purpose: enum [ADVANCE, BALANCE, SUBSCRIPTION, INSURANCE, CREDIT_BILL, DRIVER_ADVANCE]
  shipmentId: uuid (optional)
  amount: number (required)
  currency: string (default INR)
  couponCode: string (optional)
  walletAmount: number (optional, use wallet balance)
validations:
  - amount > 0
  - if shipmentId: shipment accessible, escrow status allows payment
  - coupon valid (API-PAY-11)
  - walletAmount ≤ wallet balance
effects:
  - call Razorpay to create order
  - create Payment record with status=PENDING
response_200: { orderId, amount, currency, keyId (Razorpay), serverTime }
errors: [ERR-VALIDATION, ERR-PAY-AMOUNT_MISMATCH]
requirements: [FR-68, FR-153]
```

### 4.2 API-PAY-02: Verify Payment
```yaml
api_id: API-PAY-02
name: Client-Side Payment Verification
method: POST
path: /api/v1/payments/verify
roles: [CUSTOMER, OWNER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  orderId: string
  paymentId: string
  signature: string
validations:
  - order exists, status=PENDING
effects:
  - verify signature locally (secondary check)
  - actual verification in webhook
response_200: { verified: boolean, serverTime }
errors: [ERR-PAY-SIGNATURE_INVALID]
requirements: [FR-68]
```

### 4.3 API-PAY-03: Razorpay Webhook
```yaml
api_id: API-PAY-03
name: Payment Gateway Webhook
method: POST
path: /api/v1/payments/webhooks/razorpay
roles: [SYSTEM]
headers: { X-Razorpay-Signature: string }
request_body: Razorpay webhook payload
validations:
  - signature verification (HMAC)
  - idempotency (event idempotency key)
effects:
  - payment.captured: update Payment status=CAPTURED, update Escrow status=HELD, publish EVT-25
  - payment.failed: update Payment status=FAILED
  - refund.processed: update Refund status=PROCESSED, publish EVT-28
response_200: { received: true }
errors: [ERR-PAY-SIGNATURE_INVALID]
requirements: [FR-154, LC-07]
```

### 4.4 API-PAY-04: Get Escrow Status
```yaml
api_id: API-PAY-04
name: Get Escrow Status
method: GET
path: /api/v1/escrow/{shipmentId}
roles: [CUSTOMER, OWNER, BIZ_BOOKER, BIZ_ADMIN, ADMIN_FINANCE]
headers: { Authorization: Bearer <jwt> }
validations:
  - caller has access to shipment
effects:
  - return escrow with ledger entries
response_200: { escrowId, shipmentId, total, advancePct, held, released, refunded, status, releaseDueAt, ledger: [...] }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-160]
```

### 4.5 API-PAY-05: Driver Advance from Escrow
```yaml
api_id: API-PAY-05
name: Driver Advance from Escrow
method: POST
path: /api/v1/escrow/{shipmentId}/driver-advance
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  amount: number (required)
  driverId: uuid (required)
validations:
  - shipment belongs to caller
  - escrow status=HELD
  - trip status=PICKED_UP
  - amount ≤ escrow.held × CFG-13 (ERR-PAY-ADVANCE_LIMIT)
effects:
  - create ledger entry: DRIVER_ADVANCE (debit escrow, credit driver wallet)
  - escrow status=PARTIALLY_RELEASED
  - publish EVT-26
response_200: { escrowId, status: PARTIALLY_RELEASED, advanceAmount, serverTime }
errors: [ERR-PAY-ESCROW_FROZEN, ERR-PAY-ADVANCE_LIMIT, ERR-ACCESS-NOT_OWNER]
requirements: [FR-159]
```

### 4.6 API-PAY-06: Cash Collections (COD/To-Pay)
```yaml
api_id: API-PAY-06
name: Record Cash/To-Pay Collection
method: POST
path: /api/v1/trips/{tripId}/cash-collections
roles: [DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  amount: number (required)
  mode: enum [CASH, TO_PAY]
validations:
  - trip assigned to caller
  - trip status=DELIVERED
  - amount ≤ balance due
effects:
  - create CashCollection record
  - update escrow balance due
response_200: { collectionId, remainingBalance, serverTime }
errors: [ERR-VALIDATION, ERR-ACCESS-NOT_OWNER]
requirements: [FR-60, FR-156]
```

### 4.7 API-PAY-07: Invoices
```yaml
api_id: API-PAY-07
name: Get Invoices
method: GET
path: /api/v1/invoices  ·  /api/v1/invoices/{invoiceId}/pdf
roles: [CUSTOMER, OWNER, BIZ_FINANCE, BIZ_ADMIN, ADMIN_FINANCE]
headers: { Authorization: Bearer <jwt> }
query_params:
  type: enum [FREIGHT, COMMISSION, SUBSCRIPTION, CREDIT_STATEMENT]
  page: int
  size: int
validations:
  - caller has access
effects:
  - return paginated invoices or PDF stream
response_200: { invoices: [{ invoiceId, number, type, party, lines, gst, pdfUrl, status }] }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-70]
```

### 4.8 API-PAY-08: Earnings & Payouts
```yaml
api_id: API-PAY-08
name: Get Earnings / Payouts
method: GET
path: /api/v1/earnings  ·  /api/v1/payouts
roles: [OWNER]
headers: { Authorization: Bearer <jwt> }
query_params:
  period: string (optional)
  page: int
  size: int
validations:
  - owner authenticated
effects:
  - return earnings per trip, payout history
response_200: { earnings: [{ tripId, freight, commission, expenses, net, status }], payouts: [...] }
errors: []
requirements: [FR-71]
```

### 4.9 API-PAY-09: Bank Account
```yaml
api_id: API-PAY-09
name: Manage Payout Bank Account
method: GET/PUT
path: /api/v1/me/bank-accounts
roles: [OWNER, DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (PUT) }
request_body (PUT):
  accountNumber: string (encrypted)
  ifsc: string
  accountHolderName: string
validations:
  - penny-drop verification (async)
effects:
  - store encrypted account details
  - trigger penny-drop
response_200: { bankAccountId, verified: boolean, serverTime }
errors: [ERR-VALIDATION, ERR-UPSTREAM-UNAVAILABLE]
requirements: [FR-71]
```

### 4.10 API-PAY-10: Wallet
```yaml
api_id: API-PAY-10
name: Get Wallet
method: GET
path: /api/v1/wallet
roles: [CUSTOMER, OWNER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt> }
validations:
  - user authenticated
effects:
  - return wallet balance, credits, refunds pending
response_200: { balance, credits, loyaltyPoints, refundsPending }
errors: []
requirements: [FR-72]
```

### 4.11 API-PAY-11: Validate Coupon
```yaml
api_id: API-PAY-11
name: Validate Coupon / Discount
method: POST
path: /api/v1/coupons/validate
roles: [CUSTOMER, OWNER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt> }
request_body:
  code: string (required)
  amount: number (required)
  purpose: enum [ADVANCE, BALANCE, SUBSCRIPTION, INSURANCE]
validations:
  - code exists, active, not expired
  - usage limit not exceeded
  - applicable to purpose
effects:
  - return discount amount
response_200: { valid: true, discountAmount, discountType, serverTime }
errors: [ERR-VALIDATION]
requirements: [FR-30]
```

### 4.12 API-PAY-12: Admin Payouts
```yaml
api_id: API-PAY-12
name: Admin Payout Management
method: GET/POST
path: /api/v1/admin/payouts
roles: [ADMIN_FINANCE, ADMIN_SUPER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
request_body (POST):
  ownerId: uuid (required)
  period: string (required)
  action: enum [PROCESS, RETRY]
validations:
  - admin role
effects:
  - GET: return payout batches
  - POST: process/retry payout batch
response_200: { batches: [...] }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-71, W8]
```

### 4.13 API-PAY-13: Admin Escrow Override
```yaml
api_id: API-PAY-13
name: Admin Escrow Freeze/Release Override
method: POST
path: /api/v1/admin/escrow/{escrowId}/override
roles: [ADMIN_FINANCE, ADMIN_SUPER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  action: enum [FREEZE, RELEASE]
  reason: string (required)
validations:
  - admin role
  - escrow exists
effects:
  - update escrow status
  - audit log
  - publish EVT-26
response_200: { escrowId, status, serverTime }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-158, W7]
```

### 4.14 API-PAY-14: Reconciliation
```yaml
api_id: API-PAY-14
name: Settlement Reconciliation
method: GET
path: /api/v1/admin/reconciliation
roles: [ADMIN_FINANCE, ADMIN_SUPER]
headers: { Authorization: Bearer <jwt> }
query_params:
  date: date (required)
validations:
  - admin role
effects:
  - match gateway settlements vs escrow ledger
  - return discrepancies
response_200: { date, gatewayTotal, ledgerTotal, discrepancies: [...] }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [W8]
```

---

## 5. Database Schema (DDL)

```sql
-- V55__payment_payments.sql
CREATE TABLE payments (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    shipment_id             uuid REFERENCES shipments(id),
    purpose                 varchar(30) NOT NULL,
    payer_id                uuid NOT NULL REFERENCES users(id),
    amount                  numeric(14,2) NOT NULL,
    currency                varchar(3) NOT NULL DEFAULT 'INR',
    method                  varchar(20) NOT NULL,
    gateway_order_id        varchar(100),
    gateway_payment_id      varchar(100) UNIQUE,
    status                  varchar(20) NOT NULL DEFAULT 'PENDING',
    coupon_id               uuid REFERENCES coupons(id),
    wallet_amount           numeric(14,2) DEFAULT 0,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_payments_gateway ON payments(gateway_payment_id);
CREATE INDEX ix_payments_shipment ON payments(shipment_id);
CREATE INDEX ix_payments_payer ON payments(payer_id);

-- V56__payment_escrows.sql
CREATE TABLE escrows (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    shipment_id             uuid NOT NULL UNIQUE REFERENCES shipments(id),
    total                   numeric(14,2) NOT NULL,
    advance_pct             numeric(5,2) NOT NULL,
    held                    numeric(14,2) NOT NULL DEFAULT 0,
    released                numeric(14,2) NOT NULL DEFAULT 0,
    refunded                numeric(14,2) NOT NULL DEFAULT 0,
    status                  varchar(30) NOT NULL DEFAULT 'PENDING',
    release_due_at          timestamptz,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_escrows_status ON escrows(status);
CREATE INDEX ix_escrows_release_due ON escrows(release_due_at) WHERE status IN ('HELD', 'PARTIALLY_RELEASED');

-- V57__payment_escrow_ledger.sql
CREATE TABLE escrow_ledger (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    escrow_id               uuid NOT NULL REFERENCES escrows(id),
    entry_type              varchar(30) NOT NULL,  -- ADVANCE, RELEASE, DRIVER_ADVANCE, REFUND, COMMISSION, FREEZE, UNFREEZE
    debit_account           varchar(50) NOT NULL,
    credit_account          varchar(50) NOT NULL,
    amount                  numeric(14,2) NOT NULL,
    ref                     uuid,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_escrow_ledger_escrow ON escrow_ledger(escrow_id);

-- V58__payment_refunds.sql
CREATE TABLE refunds (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_id              uuid NOT NULL REFERENCES payments(id),
    amount                  numeric(14,2) NOT NULL,
    reason                  varchar(100),
    gateway_refund_id       varchar(100),
    status                  varchar(20) NOT NULL DEFAULT 'PENDING',
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_refunds_payment ON refunds(payment_id);

-- V59__payment_invoices.sql
CREATE TABLE invoices (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    number                  varchar(50) NOT NULL,
    type                    varchar(30) NOT NULL,  -- FREIGHT, COMMISSION, SUBSCRIPTION, CREDIT_STATEMENT
    party_id                uuid NOT NULL REFERENCES users(id),
    lines_json              jsonb NOT NULL,
    gst_json                jsonb NOT NULL,
    pdf_file_id             uuid REFERENCES files(id),
    status                  varchar(20) NOT NULL DEFAULT 'DRAFT',
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_invoices_number_fy ON invoices(number, type);  -- per financial year

-- V60__payment_payouts.sql
CREATE TABLE payouts (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id                uuid NOT NULL REFERENCES users(id),
    period                  varchar(20) NOT NULL,
    amount                  numeric(14,2) NOT NULL,
    status                  varchar(20) NOT NULL DEFAULT 'SCHEDULED',
    gateway_transfer_id     varchar(100),
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_payouts_owner ON payouts(owner_id);

-- V61__payment_bank_accounts.sql
CREATE TABLE bank_accounts (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 uuid NOT NULL REFERENCES users(id),
    account_enc             text NOT NULL,  -- KMS encrypted
    ifsc                    varchar(11) NOT NULL,
    verified                boolean NOT NULL DEFAULT false,
    linked_account_id       uuid,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_bank_accounts_user ON bank_accounts(user_id);

-- V62__payment_wallets.sql
CREATE TABLE wallets (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 uuid NOT NULL UNIQUE REFERENCES users(id),
    balance                 numeric(14,2) NOT NULL DEFAULT 0,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE wallet_txns (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    wallet_id               uuid NOT NULL REFERENCES wallets(id),
    type                    varchar(30) NOT NULL,  -- CREDIT, DEBIT
    amount                  numeric(14,2) NOT NULL,
    ref                     uuid,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_wallet_txns_wallet ON wallet_txns(wallet_id);

-- V63__payment_coupons.sql
CREATE TABLE coupons (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    code                    varchar(30) NOT NULL UNIQUE,
    rule_json               jsonb NOT NULL,
    valid_from              timestamptz NOT NULL,
    valid_to                timestamptz NOT NULL,
    usage_limit             integer,
    used_count              integer NOT NULL DEFAULT 0,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);

-- V64__payment_cash_collections.sql
CREATE TABLE cash_collections (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id                 uuid NOT NULL REFERENCES trips(id),
    amount                  numeric(14,2) NOT NULL,
    mode                    varchar(10) NOT NULL,  -- CASH, TO_PAY
    collected_by            uuid NOT NULL REFERENCES users(id),
    at                      timestamptz NOT NULL DEFAULT now(),
    version                 integer NOT NULL DEFAULT 0
);
CREATE INDEX ix_cash_collections_trip ON cash_collections(trip_id);
```

---

## 6. Events

### EVT-25: PaymentCaptured
```json
{
  "eventId": "uuid",
  "type": "PaymentCaptured",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "paymentId": "uuid",
    "purpose": "ADVANCE",
    "shipmentId": "uuid",
    "amount": 10000
  }
}
```
- Topic: `payment-events`
- Producer: M14 (webhook)
- Consumers: M08/M10 (booking release), M13 (notifications)

### EVT-26: EscrowStatusChanged
```json
{
  "eventId": "uuid",
  "type": "EscrowStatusChanged",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "shipmentId": "uuid",
    "status": "HELD",
    "held": 10000,
    "released": 0
  }
}
```
- Topic: `payment-events`
- Producer: M14
- Consumers: M13 (N-06, N-18)

### EVT-27: PayoutCompleted
```json
{
  "eventId": "uuid",
  "type": "PayoutCompleted",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "payoutId": "uuid",
    "ownerId": "uuid",
    "amount": 45000
  }
}
```
- Topic: `payment-events`
- Producer: M14 (JOB-10)
- Consumers: M13 (N-18)

### EVT-28: RefundProcessed
```json
{
  "eventId": "uuid",
  "type": "RefundProcessed",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "refundId": "uuid",
    "paymentId": "uuid",
    "amount": 5000
  }
}
```
- Topic: `payment-events`
- Producer: M14
- Consumers: M13 (N-19)

---

## 7. Jobs

### JOB-06: AdvancePaymentTimeoutJob
- **Trigger**: One-shot at accept + CFG-11 (30 min)
- **Action**: If escrow still PENDING → cancel booking, publish EVT-14, notify customer

### JOB-07: EscrowReleaseJob
- **Schedule**: Every 5 min
- **Action**: Find escrows where `release_due_at < now` and status IN (HELD, PARTIALLY_RELEASED) and no open claim → release to owner (minus commission), publish EVT-26

### JOB-10: PayoutBatchJob
- **Schedule**: Daily/weekly per owner preference (CFG-27)
- **Action**: Aggregate released escrows per owner → create payout batch → Razorpay Route transfer → publish EVT-27

### JOB-24: CreditStatementJob
- **Schedule**: Monthly, 1st 06:00
- **Action**: Generate consolidated invoices for business credit accounts, send due reminders

---

## 8. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| CFG-10 | escrow.advance-percent | 20% | Global/Company | Advance % |
| CFG-11 | escrow.advance-payment-timeout | 30 min | Global | Advance payment timeout |
| CFG-12 | claim.window | 48 h | Global | Claim window |
| CFG-13 | escrow.driver-advance-max | 30% | Global | Driver advance limit |
| CFG-14 | commission.percent | 5-8% | Vehicle×Listing | Commission matrix |
| CFG-27 | payout.schedule | weekly | Owner | Payout frequency |

---

## 9. Error Codes

| Code | HTTP | When |
|------|------|------|
| ERR-PAY-SIGNATURE_INVALID | 400 | Payment/webhook signature mismatch |
| ERR-PAY-AMOUNT_MISMATCH | 409 | Paid amount ≠ order amount |
| ERR-PAY-ESCROW_FROZEN | 409 | Release/advance on frozen escrow |
| ERR-PAY-ADVANCE_LIMIT | 422 | Driver advance above CFG-13 |

---

## 10. Sequence Diagrams

### 10.1 Payment Flow (Advance)
```mermaid
sequenceDiagram
    actor C as Customer
    participant FE as Frontend
    participant API as PaymentController
    participant RZ as Razorpay
    participant KF as Kafka
    participant M14 as PaymentModule
    
    C->>FE: Tap "Pay Advance"
    FE->>API: POST /payments/orders {purpose: ADVANCE, shipmentId}
    API->>RZ: Create order
    RZ-->>API: {orderId, keyId}
    API-->>FE: {orderId, keyId}
    FE->>RZ: Razorpay Checkout (UPI/Card)
    RZ-->>FE: Payment success (paymentId, signature)
    FE->>API: POST /payments/verify {orderId, paymentId, signature}
    API->>RZ: Verify signature
    RZ-->>API: Verified
    API-->>FE: {verified: true}
    
    Note over RZ: Async webhook
    RZ->>API: POST /payments/webhooks/razorpay {payment.captured}
    API->>API: Verify signature, idempotency
    API->>DB: Update Payment=CAPTURED, Escrow=HELD
    API->>KF: EVT-25 PaymentCaptured
    API->>KF: EVT-26 EscrowStatusChanged
    KF->>M13: N-06 "Advance paid" (if was pending)
```

### 10.2 Escrow Release Flow
```mermaid
sequenceDiagram
    participant JOB07 as EscrowReleaseJob
    participant ER as EscrowRepository
    participant RZ as Razorpay
    participant KF as Kafka
    participant M13 as NotificationService
    
    loop every 5 min
        JOB07->>ER: Find escrows due for release (no open claim)
        ER-->>JOB07: List
        JOB07->>ER: For each: calculate ownerAmount = held - commission
        JOB07->>RZ: Route transfer to owner bank account
        RZ-->>JOB07: Transfer success
        JOB07->>ER: Update escrow status=RELEASED, released=ownerAmount
        JOB07->>KF: EVT-26 EscrowStatusChanged
        JOB07->>KF: EVT-27 PayoutCompleted
        KF->>M13: N-18 "Payout completed"
    end
```

---

## 11. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M14-01 | Create payment order (advance) | 200 + orderId, keyId |
| TC-M14-02 | Verify payment (valid) | 200 + verified=true |
| TC-M14-03 | Webhook payment.captured | Escrow=HELD, EVT-25,26 |
| TC-M14-04 | Webhook payment.failed | Payment=FAILED |
| TC-M14-05 | Webhook refund.processed | Refund=PROCESSED, EVT-28 |
| TC-M14-06 | Get escrow status | 200 + escrow with ledger |
| TC-M14-07 | Driver advance (valid) | 200 + PARTIALLY_RELEASED |
| TC-M14-08 | Driver advance (exceeds limit) | 422 ERR-PAY-ADVANCE_LIMIT |
| TC-M14-09 | Driver advance (frozen escrow) | 409 ERR-PAY-ESCROW_FROZEN |
| TC-M14-10 | Cash collection (COD) | 200 + collectionId |
| TC-M14-11 | Get invoices | 200 + paginated invoices |
| TC-M14-12 | Get earnings/payouts | 200 + earnings breakdown |
| TC-M14-13 | Bank account penny-drop | 200 + verified pending |
| TC-M14-14 | Validate coupon (valid) | 200 + discountAmount |
| TC-M14-15 | Validate coupon (expired) | 400 ERR-VALIDATION |
| TC-M14-16 | Admin escrow override (FREEZE) | 200 + FROZEN, audit |
| TC-M14-17 | Reconciliation report | 200 + discrepancies |
| TC-M14-18 | JOB-06 advance timeout | Booking cancelled, EVT-14 |
| TC-M14-19 | JOB-07 escrow release | Owner paid, EVT-26,27 |
| TC-M14-20 | JOB-10 payout batch | Payouts processed, EVT-27 |

---

## 12. Traceability

| Requirement | API | Table | Event | Job | Test |
|-------------|-----|-------|-------|-----|------|
| FR-30 | API-PAY-11 | T-coupons | - | - | TC-M14-14,15 |
| FR-60 | API-PAY-06 | T-cash_collections | - | - | TC-M14-10 |
| FR-68 | API-PAY-01,02,03 | T-payments | EVT-25 | - | TC-M14-01 to 03 |
| FR-69 | - | T-credit_accounts | - | JOB-24 | - |
| FR-70 | API-PAY-07 | T-invoices | - | - | TC-M14-11 |
| FR-71 | API-PAY-08, 12 | T-payouts | EVT-27 | JOB-10 | TC-M14-12, 19 |
| FR-72 | API-PAY-10 | T-wallets | - | - | TC-M14-10 |
| FR-73 | - | T-system_config | - | - | - |
| FR-153 | API-PAY-01 | T-escrows | EVT-25 | JOB-06 | TC-M14-01, 18 |
| FR-154 | API-PAY-03 | T-escrows, T-escrow_ledger | - | - | TC-M14-03 |
| FR-155 | - | T-escrows | EVT-26 | JOB-07 | TC-M14-19 |
| FR-156 | API-PAY-06 | T-cash_collections | - | - | TC-M14-10 |
| FR-157 | - | T-escrows | - | - | - |
| FR-158 | API-PAY-13 | T-escrows | EVT-26 | - | TC-M14-16 |
| FR-159 | API-PAY-05 | T-escrows, T-escrow_ledger | EVT-26 | - | TC-M14-07,08,09 |
| FR-160 | API-PAY-04 | T-escrows | EVT-26 | - | TC-M14-06 |
| FR-197 | - | T-escrows | EVT-26 | - | - |
| FR-211 | - | T-credit_accounts | - | JOB-24 | - |
| LC-07 | API-PAY-03 | T-payments | - | - | TC-M14-03 |
| LC-08 | API-PAY-07 | T-invoices | - | - | TC-M14-11 |