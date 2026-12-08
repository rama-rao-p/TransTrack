# LLD: M21 Business (Corporate) Accounts Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M21 |
| Module Name | Business (Corporate) Accounts |
| Purpose | Company account, users and roles, approvals, contract rates, credit billing, bulk booking, partner API & webhooks, cost centres, dashboard |
| Requirements | FR-03, FR-69 (monthly), FR-208 – FR-215 |
| Web Screens | WS-BIZ-01 … WS-BIZ-08 |
| APIs | API-BIZ-01 … API-BIZ-09 |
| Tables | T-companies, T-company_users, T-approval_rules, T-approvals, T-contracts, T-contract_lanes, T-credit_accounts, T-billing_statements, T-bulk_jobs, T-api_clients, T-webhooks, T-cost_centres |
| Events | EVT-39 BookingApprovalRequired |

---

## 2. Business Rules

### 2.1 Company & Users (FR-03, FR-208)
- Company has GSTIN, billing address, users with roles: `BIZ_ADMIN/BOOKER/APPROVER/FINANCE/VIEWER`

### 2.2 Approval Workflow (FR-209)
- `amount > limit` or `vehicle type in list` → approver sign-off (WS-BIZ-02, or one-tap in app)

### 2.3 Contract Rates (FR-210)
- Preferred owners + fixed rate per lane for period → shown first in search with contract price

### 2.4 Credit Billing (FR-211)
- Credit limit; bookings consume limit; monthly statement; overdue → new bookings blocked

### 2.5 Bulk Booking (FR-212)
- Excel → validation → creates requests (async job)

### 2.6 Partner API (FR-213)
- API key + HMAC signature; endpoints mirror create booking/status/tracking/documents; webhooks with retries and signing secret

### 2.7 Cost Centres (FR-214)
- Tag bookings; dashboard (FR-215)

---

## 3. Class Diagram

```
com.transtrack.core.business/
├── api/
│   ├── BusinessController.java
│   ├── PartnerController.java
│   ├── dto/
│   │   ├── CompanyRequest.java
│   │   ├── CompanyResponse.java
│   │   ├── CompanyUserRequest.java
│   │   ├── ApprovalRuleRequest.java
│   │   ├── ApprovalResponse.java
│   │   ├── ContractRequest.java
│   │   ├── ContractResponse.java
│   │   ├── CreditAccountResponse.java
│   │   ├── BulkBookingRequest.java
│   │   ├── BulkJobResponse.java
│   │   ├── ApiClientRequest.java
│   │   ├── WebhookRequest.java
│   │   ├── CostCentreRequest.java
│   │   └── DashboardResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── ManageCompanyUseCase.java
│   ├── ManageCompanyUsersUseCase.java
│   ├── ManageApprovalRulesUseCase.java
│   ├── ProcessApprovalUseCase.java
│   ├── ManageContractsUseCase.java
│   ├── GetCreditAccountUseCase.java
│   ├── BulkBookingUseCase.java
│   ├── ManageApiClientsUseCase.java
│   ├── ManageWebhooksUseCase.java
│   ├── ManageCostCentresUseCase.java
│   └── GetBusinessDashboardUseCase.java
├── domain/
│   ├── Company.java (Entity)
///   ├── CompanyUser.java (Entity)
///   ├── CompanyRole.java (Enum: BIZ_ADMIN, BOOKER, APPROVER, FINANCE, VIEWER)
///   ├── ApprovalRule.java (Entity)
///   ├── Approval.java (Entity)
///   ├── Contract.java (Entity)
///   ├── ContractLane.java (Entity)
///   ├── CreditAccount.java (Entity)
///   ├── BillingStatement.java (Entity)
///   ├── BulkJob.java (Entity)
///   ├── ApiClient.java (Entity)
///   ├── Webhook.java (Entity)
///   ├── CostCentre.java (Entity)
///   ├── BusinessPolicy.java (Domain service)
///   ├── ApprovalEngine.java (Domain service)
///   └── CreditLimitService.java
├── infrastructure/
///   ├── CompanyRepository.java (JPA)
///   ├── CompanyUserRepository.java (JPA)
///   ├── ApprovalRuleRepository.java (JPA)
///   ├── ApprovalRepository.java (JPA)
///   ├── ContractRepository.java (JPA)
///   ├── ContractLaneRepository.java (JPA)
///   ├── CreditAccountRepository.java (JPA)
///   ├── BillingStatementRepository.java (JPA)
///   ├── BulkJobRepository.java (JPA)
///   ├── ApiClientRepository.java (JPA)
///   ├── WebhookRepository.java (JPA)
///   ├── CostCentreRepository.java (JPA)
///   └── HmacValidator.java
├── events/
///   └── BookingApprovalRequiredEvent.java
├── jobs/
///   └── (none)
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-BIZ-01: Company & Users
```yaml
api_id: API-BIZ-01
name: Company Profile & Users
method: GET/PUT /company  ·  GET/POST/PUT /company/users
roles: [BIZ_ADMIN]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (write) }
request_body (PUT /company):
  name: string
  gstin: string
  billingAddress: object
request_body (POST /company/users):
  userId: uuid (existing user) or phone (invite new)
  role: enum [BIZ_ADMIN, BOOKER, APPROVER, FINANCE, VIEWER]
  costCentreId: uuid (optional)
validations:
  - caller is BIZ_ADMIN of company
  - GSTIN valid format
  - role valid
effects:
  - CRUD company profile and users
  - invite sends SMS/email
response_200: GET: { company, users: [...] } / POST: { userId, role, invited: boolean }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-03, FR-208]
```

### 4.2 API-BIZ-02: Approvals
```yaml
api_id: API-BIZ-02
name: Booking Approvals
method: GET /company/approvals  ·  POST /company/approvals/{approvalId}/decision  ·  GET/PUT /company/approval-rules
roles: [BIZ_ADMIN, BIZ_APPROVER, BIZ_BOOKER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST/PUT) }
query_params (GET):
  status: enum [PENDING, APPROVED, REJECTED]
  page: int
  size: int
request_body (POST decision):
  action: enum [APPROVE, REJECT]
  reason: string (if REJECT)
request_body (PUT rules):
  ruleJson: object (amount limit, vehicle types, required approvers)
validations:
  - caller has appropriate role
  - approval belongs to company
effects:
  - GET: return pending/approved/rejected approvals
  - POST: update approval status; if APPROVE → request status=REQUESTED (M08)
  - PUT: update approval rules
response_200: GET: { approvals: [...] } / POST: { approvalId, status, serverTime } / PUT: { ruleId, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-209]
```

### 4.3 API-BIZ-03: Contract Rates
```yaml
api_id: API-BIZ-03
name: Contract Rates
method: GET/POST/PUT
path: /api/v1/company/contracts
roles: [BIZ_ADMIN, BIZ_FINANCE]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST/PUT) }
request_body (POST):
  ownerId: uuid (required)
  name: string
  validFrom: date
  validTo: date
  lanes: array of {fromCity, toCity, vehicleType, rate, rateType}
validations:
  - owner exists, verified
  - lanes valid
effects:
  - create Contract + ContractLanes
  - search (M06) shows contract rates first
response_200: GET: { contracts: [...] } / POST: { contractId, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-210]
```

### 4.4 API-BIZ-04: Credit Billing
```yaml
api_id: API-BIZ-04
name: Credit Account & Statements
method: GET
path: /api/v1/company/billing
roles: [BIZ_ADMIN, BIZ_FINANCE, BIZ_APPROVER]
headers: { Authorization: Bearer <jwt> }
query_params:
  period: string (optional)
validations:
  - caller has finance role
effects:
  - return credit limit, used, available, statements
response_200: { creditAccount: {limit, used, available, status}, statements: [{period, amount, dueAt, status, pdfUrl}] }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-69, FR-211]
```

### 4.5 API-BIZ-05: Bulk Booking
```yaml
api_id: API-BIZ-05
name: Bulk Booking via Excel
method: POST
path: /api/v1/company/bulk-bookings
roles: [BIZ_ADMIN, BIZ_BOOKER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  fileId: uuid (from API-FILE-01, category=BULK)
validations:
  - file exists, valid Excel
effects:
  - create T-bulk_jobs
  - async: parse, validate each row, create booking requests (M08)
  - result file with errors
response_200: { jobId, status: PROCESSING, serverTime }
errors: [ERR-VALIDATION, ERR-ACCESS-NOT_OWNER]
requirements: [FR-212]
```

### 4.6 API-BIZ-06: API Keys & Webhooks
```yaml
api_id: API-BIZ-06
name: Partner API Keys & Webhooks
method: GET/POST/DELETE
path: /api/v1/company/api-keys  ·  /api/v1/company/webhooks
roles: [BIZ_ADMIN]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (write) }
request_body (POST api-keys):
  name: string
  scopes: array of string
request_body (POST webhooks):
  url: string (required)
  events: array of string
  secret: string (for HMAC signing)
validations:
  - URL valid, HTTPS
  - events valid
effects:
  - create ApiClient (key hashed) or Webhook
  - return keyId/secret (only once)
response_200: GET: { apiKeys: [...], webhooks: [...] } / POST: { keyId, secret?, webhookId }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-213]
```

### 4.7 API-BIZ-07: Cost Centres
```yaml
api_id: API-BIZ-07
name: Cost Centres
method: GET/POST/PUT
path: /api/v1/company/cost-centres
roles: [BIZ_ADMIN, BIZ_FINANCE]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (write) }
request_body (POST):
  code: string (required)
  name: string (required)
validations:
  - code unique within company
effects:
  - CRUD T-cost_centres
response_200: { costCentres: [...] }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-214]
```

### 4.8 API-BIZ-08: Business Dashboard
```yaml
api_id: API-BIZ-08
name: Business Dashboard
method: GET
path: /api/v1/company/dashboard
roles: [BIZ_ADMIN, BIZ_FINANCE, BIZ_APPROVER, BIZ_VIEWER]
headers: { Authorization: Bearer <jwt> }
query_params:
  fromDate: date (optional)
  toDate: date (optional)
validations:
  - caller has business role
effects:
  - return spend, on-time %, damage rate, top owners, lane costs
response_200: { spend, onTimePct, damageRate, topOwners, laneCosts, costCentreBreakdown }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-215]
```

### 4.9 API-BIZ-09: Partner (ERP) API
```yaml
api_id: API-BIZ-09
name: Partner ERP Integration
method: POST/GET
path: /api/v1/partner/v1/bookings  ·  /partner/v1/bookings/{id}/status  ·  /partner/v1/tracking  ·  /partner/v1/documents
roles: [PARTNER_API]
headers: { Authorization: Bearer <api-key>, X-Signature: string, X-Timestamp: string }
request_body (POST bookings):
  // Mirrors API-REQ-01 with company context
validations:
  - HMAC signature valid
  - timestamp within 5 min
  - API key active, scopes allow
effects:
  - create booking request (M08)
  - return requestId
response_200: { requestId, status, serverTime }
errors: [ERR-PAY-SIGNATURE_INVALID, ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-213]
```

---

## 5. Database Schema (DDL)

```sql
-- V87__business_companies.sql
CREATE TABLE companies (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name                varchar(200) NOT NULL,
    gstin               varchar(15) NOT NULL UNIQUE,
    billing_address     jsonb,
    status              varchar(20) NOT NULL DEFAULT 'ACTIVE',
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_companies_gstin ON companies(gstin);

-- V88__business_company_users.sql
CREATE TABLE company_users (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id          uuid NOT NULL REFERENCES companies(id),
    user_id             uuid NOT NULL REFERENCES users(id),
    role                varchar(20) NOT NULL,  -- BIZ_ADMIN, BOOKER, APPROVER, FINANCE, VIEWER
    cost_centre_id      uuid REFERENCES cost_centres(id),
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_company_user ON company_users(company_id, user_id);
CREATE INDEX ix_company_users_company ON company_users(company_id);

-- V89__business_approval_rules.sql
CREATE TABLE approval_rules (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id          uuid NOT NULL REFERENCES companies(id),
    rule_json           jsonb NOT NULL,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_approval_rules_company ON approval_rules(company_id);

-- V90__business_approvals.sql
CREATE TABLE approvals (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id          uuid NOT NULL REFERENCES booking_requests(id),
    company_id          uuid NOT NULL REFERENCES companies(id),
    approver_id         uuid REFERENCES users(id),
    status              varchar(20) NOT NULL DEFAULT 'PENDING',
    decided_at          timestamptz,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_approvals_request ON approvals(request_id);
CREATE INDEX ix_approvals_company ON approvals(company_id);

-- V91__business_contracts.sql
CREATE TABLE contracts (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id          uuid NOT NULL REFERENCES companies(id),
    owner_id            uuid NOT NULL REFERENCES users(id),
    name                varchar(200),
    valid_from          date NOT NULL,
    valid_to            date NOT NULL,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_contracts_company ON contracts(company_id);
CREATE INDEX ix_contracts_owner ON contracts(owner_id);

-- V92__business_contract_lanes.sql
CREATE TABLE contract_lanes (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    contract_id         uuid NOT NULL REFERENCES contracts(id),
    from_city           varchar(50) NOT NULL,
    to_city             varchar(50) NOT NULL,
    vehicle_type        varchar(30) NOT NULL,
    rate                numeric(14,2) NOT NULL,
    rate_type           varchar(20) NOT NULL,  -- PER_TRIP, PER_TON, PER_KM, PER_PACKAGE
    version             integer NOT NULL DEFAULT 0
);
CREATE INDEX ix_contract_lanes_contract ON contract_lanes(contract_id);
CREATE INDEX ix_contract_lanes_lane ON contract_lanes(from_city, to_city, vehicle_type);

-- V93__business_credit_accounts.sql
CREATE TABLE credit_accounts (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id              uuid NOT NULL UNIQUE REFERENCES companies(id),
    limit                   numeric(14,2) NOT NULL,
    used                    numeric(14,2) NOT NULL DEFAULT 0,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_credit_accounts_company ON credit_accounts(company_id);

-- V94__business_billing_statements.sql
CREATE TABLE billing_statements (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id              uuid NOT NULL REFERENCES companies(id),
    period                  varchar(20) NOT NULL,
    amount                  numeric(14,2) NOT NULL,
    due_at                  timestamptz NOT NULL,
    status                  varchar(20) NOT NULL DEFAULT 'PENDING',
    pdf_file_id             uuid REFERENCES files(id),
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_billing_statements_company ON billing_statements(company_id, period);

-- V95__business_bulk_jobs.sql
CREATE TABLE bulk_jobs (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id              uuid NOT NULL REFERENCES companies(id),
    type                    varchar(20) NOT NULL,  -- BULK_BOOKING
    file_id                 uuid REFERENCES files(id),
    status                  varchar(20) NOT NULL DEFAULT 'PROCESSING',
    total_rows              integer,
    success_rows            integer DEFAULT 0,
    failed_rows             integer DEFAULT 0,
    result_file_id          uuid REFERENCES files(id),
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_bulk_jobs_company ON bulk_jobs(company_id);

-- V96__business_api_clients.sql
CREATE TABLE api_clients (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id              uuid NOT NULL REFERENCES companies(id),
    name                    varchar(100) NOT NULL,
    key_hash                varchar(64) NOT NULL,
    scopes                  varchar(50)[],
    active                  boolean NOT NULL DEFAULT true,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_api_clients_company ON api_clients(company_id);

-- V97__business_webhooks.sql
CREATE TABLE webhooks (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id              uuid NOT NULL REFERENCES companies(id),
    url                     text NOT NULL,
    secret_enc              text NOT NULL,
    events                  varchar(50)[],
    active                  boolean NOT NULL DEFAULT true,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_webhooks_company ON webhooks(company_id);

-- V98__business_cost_centres.sql
CREATE TABLE cost_centres (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    company_id              uuid NOT NULL REFERENCES companies(id),
    code                    varchar(30) NOT NULL,
    name                    varchar(100) NOT NULL,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_cost_centres_company_code ON cost_centres(company_id, code);
CREATE INDEX ix_cost_centres_company ON cost_centres(company_id);
```

---

## 6. Events

### EVT-39: BookingApprovalRequired
```json
{
  "eventId": "uuid",
  "type": "BookingApprovalRequired",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "requestId": "uuid",
    "companyId": "uuid",
    "approverIds": ["uuid"]
  }
}
```
- Topic: `request-events`
- Producer: M21 (via M08)
- Consumers: M13 (N-22)

---

## 7. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M21-01 | Create company + users | 200 + company, users invited |
| TC-M21-02 | Set approval rules | 200 + rules stored |
| TC-M21-03 | Booking triggers approval | Request=PENDING_APPROVAL, EVT-39, N-22 |
| TC-M21-04 | Approver approves | Request=REQUESTED, EVT-09 |
| TC-M21-05 | Approver rejects | Request=REJECTED |
| TC-M21-06 | Create contract rates | 200 + contract with lanes |
| TC-M21-07 | Search shows contract price first | Contract rate in results |
| TC-M21-08 | Credit limit consumed on booking | Used updated, overdue blocks |
| TC-M21-09 | Monthly statement generated | PDF with details |
| TC-M21-10 | Bulk booking Excel | Job created, async processed |
| TC-M21-11 | API key + HMAC | 200 + keyId, secret |
| TC-M21-12 | Webhook delivery with retry | Delivered, signed |
| TC-M21-13 | Cost centre tagging | Bookings tagged |
| TC-M21-14 | Dashboard metrics | 200 + all KPIs |

---

## 8. Traceability

| Requirement | API | Table | Event | Test |
|-------------|-----|-------|-------|------|
| FR-03 | API-BIZ-01 | T-companies, T-company_users | - | TC-M21-01 |
| FR-69 | API-BIZ-04 | T-credit_accounts, T-billing_statements | - | TC-M21-08, 09 |
| FR-208 | API-BIZ-01 | T-company_users | - | TC-M21-01 |
| FR-209 | API-BIZ-02 | T-approval_rules, T-approvals | EVT-39 | TC-M21-02 to 05 |
| FR-210 | API-BIZ-03 | T-contracts, T-contract_lanes | - | TC-M21-06, 07 |
| FR-211 | API-BIZ-04 | T-credit_accounts | - | TC-M21-08, 09 |
| FR-212 | API-BIZ-05 | T-bulk_jobs | - | TC-M21-10 |
| FR-213 | API-BIZ-06, API-BIZ-09 | T-api_clients, T-webhooks | - | TC-M21-11, 12 |
| FR-214 | API-BIZ-07 | T-cost_centres | - | TC-M21-13 |
| FR-215 | API-BIZ-08 | - | - | TC-M21-14 |