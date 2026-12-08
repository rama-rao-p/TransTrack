# LLD: M20 Expenses, Driver Advances & Driver Payments Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M20 |
| Module Name | Expenses, Driver Advances & Driver Payments |
| Purpose | Trip expenses, FASTag tolls, driver advances & settlement, profit and fuel reports, driver payments, export |
| Requirements | FR-201 – FR-207 |
| Web Screens | WS-OWN-14, WS-OWN-15 |
| APIs | API-EXP-01 … API-EXP-06 |
| Tables | T-expenses, T-driver_advances, T-toll_transactions, T-driver_payments |
| Jobs | JOB-17 FastagSyncJob |

---

## 2. Business Rules

### 2.1 Expenses (FR-201)
- Category from master data (EXPENSE_CATEGORY)
- Amount, receipt photo, trip and vehicle
- Driver entries need owner approval

### 2.2 Driver Advance (FR-203)
- Given → spent (expenses) → settled
- Balance carried forward

### 2.3 Profit (FR-204)
- Freight − commission − expenses = net profit per trip / vehicle / month

### 2.4 Fuel Efficiency (FR-205)
- GPS km ÷ fuel litres

### 2.5 Driver Payments (FR-206)
- Salary or per-trip, with advances and deductions → monthly statement PDF

### 2.6 Export (FR-207)
- XLSX and Tally XML

---

## 3. Class Diagram

```
com.transtrack.core.expenses/
├── api/
│   ├── ExpenseController.java
│   ├── dto/
│   │   ├── ExpenseRequest.java
│   │   ├── ExpenseResponse.java
│   │   ├── DriverAdvanceRequest.java
│   │   ├── DriverAdvanceResponse.java
│   │   ├── ProfitReportResponse.java
│   │   ├── ExportRequest.java
│   │   ├── TollTransactionResponse.java
│   │   ├── DriverPaymentRequest.java
│   │   └── DriverPaymentResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── AddExpenseUseCase.java
│   ├── ApproveExpenseUseCase.java
│   ├── GetExpensesUseCase.java
│   ├── ManageDriverAdvanceUseCase.java
│   ├── SettleDriverAdvanceUseCase.java
│   ├── GetProfitReportUseCase.java
│   ├── GetFuelEfficiencyReportUseCase.java
│   ├── ExportExpensesUseCase.java
│   ├── GetTollTransactionsUseCase.java
│   └── ManageDriverPaymentUseCase.java
├── domain/
│   ├── Expense.java (Entity)
│   ├── ExpenseCategory.java (Enum from master data)
│   ├── ExpenseStatus.java (Enum: PENDING_APPROVAL, APPROVED, REJECTED)
│   ├── DriverAdvance.java (Entity)
│   ├── AdvanceStatus.java (Enum: GIVEN, SPENT, SETTLED)
│   ├── TollTransaction.java (Entity)
│   ├── DriverPayment.java (Entity)
│   ├── PaymentType.java (Enum: SALARY, PER_TRIP)
///   ├── ExpensePolicy.java (Domain service)
///   ├── ProfitCalculator.java (Domain service)
///   └── FuelEfficiencyCalculator.java (Domain service)
├── infrastructure/
│   ├── ExpenseRepository.java (JPA)
│   ├── DriverAdvanceRepository.java (JPA)
│   ├── TollTransactionRepository.java (JPA)
│   ├── DriverPaymentRepository.java (JPA)
│   ├── FastagAdapter.java (Resilience4j)
│   ├── PdfStatementGenerator.java (Thymeleaf + Flying Saucer)
│   └── ExportService.java (Apache POI, Tally XML)
├── events/
│   └── (none)
├── jobs/
│   └── FastagSyncJob.java
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-EXP-01: Trip Expenses
```yaml
api_id: API-EXP-01
name: Add/Get Trip Expenses
method: GET/POST
path: /api/v1/trips/{tripId}/expenses
roles: [OWNER, DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
request_body (POST):
  category: string (required, from EXPENSE_CATEGORY master data)
  amount: number (required)
  receiptFileId: uuid (optional)
  description: string (optional)
validations:
  - trip accessible to caller
  - if driver: status=PENDING_APPROVAL
  - if owner: status=APPROVED directly
effects:
  - create Expense record
  - if driver: notify owner for approval
response_200: GET: { expenses: [...] } / POST: { expenseId, status, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-201]
```

### 4.2 API-EXP-02: Driver Advances
```yaml
api_id: API-EXP-02
name: Driver Advances & Settlement
method: GET/POST
path: /api/v1/driver-advances  ·  /driver-advances/{advanceId}/settle
roles: [OWNER, DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
request_body (POST):
  tripId: uuid (required)
  driverId: uuid (required)
  amount: number (required)
  mode: enum [CASH, UPI]
request_body (settle):
  expenses: array of {expenseId, amount}
validations:
  - caller owns the trip/driver
  - settle: sum of expenses ≤ advance amount
effects:
  - POST: create DriverAdvance (GIVEN)
  - settle: update advance status=SETTLED, link expenses
response_200: GET: { advances: [...] } / POST: { advanceId, status: GIVEN, serverTime } / settle: { advanceId, status: SETTLED, remainingBalance, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-203]
```

### 4.3 API-EXP-03: Profit & Fuel Efficiency Reports
```yaml
api_id: API-EXP-03
name: Profit & Fuel Efficiency Reports
method: GET
path: /api/v1/reports/owner/profit
roles: [OWNER]
headers: { Authorization: Bearer <jwt> }
query_params:
  groupBy: enum [TRIP, VEHICLE, MONTH] (default TRIP)
  fromDate: date (optional)
  toDate: date (optional)
validations:
  - owner authenticated
effects:
  - profit = freight − commission − expenses
  - fuel efficiency = GPS km / fuel litres (from fuel expenses)
response_200: { report: [{ groupKey, freight, commission, expenses, netProfit, fuelKmPerLitre }] }
errors: []
requirements: [FR-204, FR-205]
```

### 4.4 API-EXP-04: Export Expenses
```yaml
api_id: API-EXP-04
name: Export Expenses (XLSX/Tally)
method: GET
path: /api/v1/expenses/export
roles: [OWNER]
headers: { Authorization: Bearer <jwt> }
query_params:
  format: enum [XLSX, TALLY] (required)
  fromDate: date (required)
  toDate: date (required)
  vehicleId: uuid (optional)
validations:
  - owner authenticated
effects:
  - generate export file (async for large datasets)
  - return download URL
response_200: { downloadUrl, expiresAt, serverTime }
errors: [ERR-VALIDATION]
requirements: [FR-207]
```

### 4.5 API-EXP-05: FASTag Toll Transactions
```yaml
api_id: API-EXP-05
name: Get FASTag Toll Transactions
method: GET
path: /api/v1/vehicles/{vehicleId}/tolls
roles: [OWNER, DRIVER]
headers: { Authorization: Bearer <jwt> }
query_params:
  fromDate: date (optional)
  toDate: date (optional)
validations:
  - vehicle belongs to caller
effects:
  - return toll transactions from T-toll_transactions
response_200: { transactions: [{ plaza, amount, at, tripId }] }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-202]
```

### 4.6 API-EXP-06: Driver Payments
```yaml
api_id: API-EXP-06
name: Driver Salary / Per-Trip Payments
method: GET/POST
path: /api/v1/drivers/{driverId}/payments
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
request_body (POST):
  period: string (required, e.g., 2026-12)
  type: enum [SALARY, PER_TRIP] (required)
  amount: number (required)
  deductions: number (default 0)
  advanceDeduction: number (default 0)
validations:
  - driver belongs to caller
effects:
  - create DriverPayment record
  - generate monthly statement PDF
response_200: GET: { payments: [...] } / POST: { paymentId, statementUrl, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-206]
```

---

## 5. Database Schema (DDL)

```sql
-- V83__expenses_expenses.sql
CREATE TABLE expenses (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id                 uuid NOT NULL REFERENCES trips(id),
    vehicle_id              uuid NOT NULL REFERENCES vehicles(id),
    by_user                 uuid NOT NULL REFERENCES users(id),
    category                varchar(50) NOT NULL REFERENCES master_data(code),
    amount                  numeric(14,2) NOT NULL,
    receipt_file_id         uuid REFERENCES files(id),
    approved                boolean NOT NULL DEFAULT false,
    approved_by             uuid REFERENCES users(id),
    approved_at             timestamptz,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_expenses_trip ON expenses(trip_id);
CREATE INDEX ix_expenses_vehicle ON expenses(vehicle_id);
CREATE INDEX ix_expenses_by_user ON expenses(by_user);

-- V84__expenses_driver_advances.sql
CREATE TABLE driver_advances (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id                 uuid NOT NULL REFERENCES trips(id),
    driver_id               uuid NOT NULL REFERENCES drivers(id),
    amount                  numeric(14,2) NOT NULL,
    mode                    varchar(10) NOT NULL,  -- CASH, UPI
    settled_amount          numeric(14,2) NOT NULL DEFAULT 0,
    status                  varchar(20) NOT NULL DEFAULT 'GIVEN',  -- GIVEN, SPENT, SETTLED
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_driver_advances_trip ON driver_advances(trip_id);
CREATE INDEX ix_driver_advances_driver ON driver_advances(driver_id);

-- V85__expenses_toll_transactions.sql
CREATE TABLE toll_transactions (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id              uuid NOT NULL REFERENCES vehicles(id),
    trip_id                 uuid REFERENCES trips(id),
    plaza                   varchar(100),
    amount                  numeric(14,2) NOT NULL,
    at                      timestamptz NOT NULL,
    source                  varchar(20) NOT NULL DEFAULT 'FASTAG',  -- FASTAG, MANUAL
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_toll_transactions_vehicle ON toll_transactions(vehicle_id, at);
CREATE INDEX ix_toll_transactions_trip ON toll_transactions(trip_id);

-- V86__expenses_driver_payments.sql
CREATE TABLE driver_payments (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    driver_id               uuid NOT NULL REFERENCES drivers(id),
    period                  varchar(20) NOT NULL,
    type                    varchar(20) NOT NULL,  -- SALARY, PER_TRIP
    amount                  numeric(14,2) NOT NULL,
    deductions              numeric(14,2) NOT NULL DEFAULT 0,
    advance_deduction       numeric(14,2) NOT NULL DEFAULT 0,
    statement_file_id       uuid REFERENCES files(id),
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_driver_payments_driver ON driver_payments(driver_id, period);
```

---

## 6. Jobs

### JOB-17: FastagSyncJob
- **Schedule**: Every 1 hour
- **Action**: 
  - For each vehicle with active FASTag: call FASTag adapter
  - Store transactions in T-toll_transactions
  - Link to trips based on time/location proximity

---

## 7. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| (uses CFG-08 waiting charges) | - | - | - |

---

## 8. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M20-01 | Add expense (owner) | 200 + expenseId, APPROVED |
| TC-M20-02 | Add expense (driver) | 200 + expenseId, PENDING_APPROVAL |
| TC-M20-03 | Approve driver expense | 200 + APPROVED |
| TC-M20-04 | Give driver advance | 200 + advanceId, GIVEN |
| TC-M20-05 | Settle driver advance | 200 + SETTLED, remainingBalance |
| TC-M20-06 | Profit report (per trip) | 200 + netProfit per trip |
| TC-M20-07 | Profit report (per vehicle/month) | 200 + aggregated |
| TC-M20-08 | Fuel efficiency report | 200 + km per litre |
| TC-M20-09 | Export XLSX | 200 + downloadUrl |
| TC-M20-10 | Export Tally XML | 200 + downloadUrl |
| TC-M20-11 | FASTag sync (JOB-17) | Transactions stored, linked to trips |
| TC-M20-12 | Driver payment (salary) | 200 + paymentId, statement PDF |
| TC-M20-13 | Driver payment (per-trip) | 200 + paymentId, statement PDF |

---

## 9. Traceability

| Requirement | API | Table | Job | Test |
|-------------|-----|-------|-----|------|
| FR-201 | API-EXP-01 | T-expenses | - | TC-M20-01 to 03 |
| FR-202 | API-EXP-05 | T-toll_transactions | JOB-17 | TC-M20-11 |
| FR-203 | API-EXP-02 | T-driver_advances | - | TC-M20-04, 05 |
| FR-204 | API-EXP-03 | - | - | TC-M20-06, 07 |
| FR-205 | API-EXP-03 | - | - | TC-M20-08 |
| FR-206 | API-EXP-06 | T-driver_payments | - | TC-M20-12, 13 |
| FR-207 | API-EXP-04 | - | - | TC-M20-09, 10 |