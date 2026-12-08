# LLD: Business (Corporate) Customer Web Portal

## 1. Module Overview

| Item | Detail |
|------|--------|
| Portal | Business Portal |
| Route Prefix | `/business` |
| Users | Corporate customers (Admin, Booker, Approver, Finance, Viewer) |
| Main Features | Company & users, approvals, contract rates, credit billing, bulk booking, API keys & webhooks, cost centres, dashboard |
| Tech | React SPA (same app as Customer/Owner/Admin, role-based) |

---

## 2. Screen Catalogue

### 2.1 WS-BIZ-01: Company & Users
- **Route**: `/business/company`
- **Main Contents**: Company profile (GSTIN), invite users, roles
- **APIs**: API-BIZ-01
- **Requirements**: FR-03, FR-208
- **Components**: CompanyProfileForm, UsersTable, InviteUserModal, RoleSelector

### 2.2 WS-BIZ-02: Approvals
- **Route**: `/business/approvals`
- **Main Contents**: Pending approvals, approve/reject, approval rules
- **APIs**: API-BIZ-02
- **Requirements**: FR-209
- **Components**: ApprovalsTable, ApprovalDetailModal (Approve/Reject), ApprovalRulesForm
- **Real-time**: STOMP for new approval requests (N-22)

### 2.3 WS-BIZ-03: Contract Rates
- **Route**: `/business/contracts`
- **Main Contents**: Preferred owners, lanes, rates, period
- **APIs**: API-BIZ-03
- **Requirements**: FR-210
- **Components**: ContractsTable, ContractForm (lanes with rate per vehicle type), LaneEditor

### 2.4 WS-BIZ-04: Credit Billing
- **Route**: `/business/billing`
- **Main Contents**: Credit limit, usage, monthly statements, pay
- **APIs**: API-BIZ-04, API-PAY-01
- **Requirements**: FR-69, FR-211
- **Components**: CreditLimitCard, UsageProgressBar, StatementsTable, PayStatementButton

### 2.5 WS-BIZ-05: Bulk Booking
- **Route**: `/business/bulk`
- **Main Contents**: Excel template, upload, results
- **APIs**: API-BIZ-05
- **Requirements**: FR-212
- **Components**: TemplateDownload, FileUploader, BulkJobStatus, ResultDownload

### 2.6 WS-BIZ-06: API Keys & Webhooks
- **Route**: `/business/integrations`
- **Main Contents**: Create/rotate keys, webhook URLs, delivery logs
- **APIs**: API-BIZ-06
- **Requirements**: FR-213
- **Components**: ApiKeysTable, CreateKeyModal (shows secret once), WebhooksTable, WebhookForm, DeliveryLogsModal

### 2.7 WS-BIZ-07: Cost Centres
- **Route**: `/business/cost-centres`
- **Main Contents**: Manage branches/cost centres
- **APIs**: API-BIZ-07
- **Requirements**: FR-214
- **Components**: CostCentresTable, CostCentreForm

### 2.8 WS-BIZ-08: Business Dashboard
- **Route**: `/business/dashboard`
- **Main Contents**: Spend, on-time %, damage rate, top owners, lane costs
- **APIs**: API-BIZ-08
- **Requirements**: FR-215
- **Components**: KPICards, SpendChart, OnTimeChart, DamageRateChart, TopOwnersTable, LaneCostsTable

---

## 3. Role-Based Access

| Screen | BIZ_ADMIN | BIZ_BOOKER | BIZ_APPROVER | BIZ_FINANCE | BIZ_VIEWER |
|--------|-----------|------------|--------------|-------------|------------|
| WS-BIZ-01 | ✅ R/W | ❌ | ❌ | ❌ | ✅ R |
| WS-BIZ-02 | ✅ R/W | ❌ | ✅ R/W (approve) | ❌ | ✅ R |
| WS-BIZ-03 | ✅ R/W | ❌ | ❌ | ✅ R | ✅ R |
| WS-BIZ-04 | ✅ R/W | ❌ | ❌ | ✅ R/W | ✅ R |
| WS-BIZ-05 | ✅ R/W | ✅ R/W | ❌ | ❌ | ✅ R |
| WS-BIZ-06 | ✅ R/W | ❌ | ❌ | ❌ | ❌ |
| WS-BIZ-07 | ✅ R/W | ❌ | ❌ | ✅ R | ✅ R |
| WS-BIZ-08 | ✅ R | ✅ R | ✅ R | ✅ R | ✅ R |

---

## 4. Shared Components

- Uses same layout, real-time, map components as other portals
- Role-based menu rendering via React Context

---

## 5. Routing

```typescript
/business/company          → Company & Users
/business/approvals        → Approvals
/business/contracts        → Contract Rates
/business/billing          → Credit Billing
/business/bulk             → Bulk Booking
/business/integrations     → API Keys & Webhooks
/business/cost-centres     → Cost Centres
/business/dashboard        → Dashboard
```

---

## 6. Traceability

| Screen | Requirements | APIs |
|--------|--------------|------|
| WS-BIZ-01 | FR-03, FR-208 | API-BIZ-01 |
| WS-BIZ-02 | FR-209 | API-BIZ-02 |
| WS-BIZ-03 | FR-210 | API-BIZ-03 |
| WS-BIZ-04 | FR-69, FR-211 | API-BIZ-04, API-PAY-01 |
| WS-BIZ-05 | FR-212 | API-BIZ-05 |
| WS-BIZ-06 | FR-213 | API-BIZ-06 |
| WS-BIZ-07 | FR-214 | API-BIZ-07 |
| WS-BIZ-08 | FR-215 | API-BIZ-08 |