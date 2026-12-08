# LLD: Admin Portal

## 1. Module Overview

| Item | Detail |
|------|--------|
| Portal | Admin Portal |
| Route Prefix | `/admin` |
| Users | Super Admin, Ops, Finance, Support |
| Main Features | Dashboard, control tower, user/vehicle management, KYC review, moderation, trips, payments, payouts, cancellations, claims, pricing, config, master data, monetization, fraud, reports, tickets, content, roles, audit, notification templates |
| Tech | React SPA (role-based menus) |

---

## 2. Screen Catalogue

### 2.1 WS-ADM-01: Admin Dashboard
- **Route**: `/admin`
- **Main Contents**: KPIs, charts
- **APIs**: API-ADM-01
- **Requirements**: FR-79
- **Components**: KPICards (active trips, vehicles online, deliveries, delays, revenue), Charts (requests pending/on hold, hold-expiry rate)

### 2.2 WS-ADM-02: Control Tower
- **Route**: `/admin/control-tower`
- **Main Contents**: Live map of all trips, alert panel (SOS, incidents, delays, GPS lost, deviation), action buttons
- **APIs**: API-ADM-02, API-TRK-04, WS `/topic/admin/control-tower`
- **Requirements**: FR-82, FR-180, W1
- **Components**: ControlTowerMap, AlertPanel (priority: SOS > incidents > delays > GPS lost > deviation), TripDetailDrawer, ActionButtons (reassign, transship, cancel)

### 2.3 WS-ADM-03: Users / Owners / Drivers
- **Route**: `/admin/users`
- **Main Contents**: Search, view, edit, approve, warn/suspend/block
- **APIs**: API-ADM-05, API-TRS-06
- **Requirements**: FR-80, FR-168, W2
- **Components**: UsersTable (filters: role, status), UserDetailModal, SanctionModal (Warn/Suspend/Block)

### 2.4 WS-ADM-04: Vehicles
- **Route**: `/admin/vehicles`
- **Main Contents**: Search, documents, status, duplicates
- **APIs**: API-ADM-05
- **Requirements**: FR-80, W2
- **Components**: VehiclesTable, VehicleDetailModal, DuplicateAlert

### 2.5 WS-ADM-05: KYC Review Queue
- **Route**: `/admin/kyc`
- **Main Contents**: Document viewer, approve/reject with reason
- **APIs**: API-KYC-03, 04
- **Requirements**: FR-08, FR-09, W3
- **Components**: KYCQueueTable, DocumentViewer (pre-signed URL, audited), DecisionModal

### 2.6 WS-ADM-06: Listing Moderation
- **Route**: `/admin/moderation`
- **Main Contents**: Pending/flagged listings, approve/reject
- **APIs**: API-TRS-04
- **Requirements**: FR-166, W3
- **Components**: ModerationQueueTable, ListingPreview, DecisionModal

### 2.7 WS-ADM-07: Requests & Trips
- **Route**: `/admin/trips`
- **Main Contents**: Search, timeline, manual assign/re-offer, transshipment, incidents
- **APIs**: API-TRP-26, 19, 25, API-REQ-03
- **Requirements**: FR-35, FR-83, FR-181, W11
- **Components**: TripsTable, TripTimeline, ManualAssignModal, TransshipmentPanel, IncidentPanel

### 2.8 WS-ADM-08: Payments, Escrow & Reconciliation
- **Route**: `/admin/payments`
- **Main Contents**: Payments, escrow states, overrides, settlement report
- **APIs**: API-PAY-13, 14
- **Requirements**: FR-154 – FR-158, W7, W8
- **Components**: PaymentsTable, EscrowTable, OverrideModal, ReconciliationReport

### 2.9 WS-ADM-09: Payouts
- **Route**: `/admin/payouts`
- **Main Contents**: Payout batches, failures, retry
- **APIs**: API-PAY-12
- **Requirements**: FR-71, W8
- **Components**: PayoutBatchesTable, RetryButton, FailureDetails

### 2.10 WS-ADM-10: Cancellations & Disputes
- **Route**: `/admin/cancellations`
- **Main Contents**: Cancellations, applied rule, waive, disputes
- **APIs**: API-CNL-04
- **Requirements**: FR-152, W7
- **Components**: CancellationsTable, DisputeModal, WaiveButton

### 2.11 WS-ADM-11: Claims
- **Route**: `/admin/claims`
- **Main Contents**: Claim queue, evidence, decision, settlement, SLA
- **APIs**: API-CLM-04
- **Requirements**: FR-195 – FR-200, W7
- **Components**: ClaimsTable, ClaimDetailModal (with auto-evidence), DecisionModal, SettlementPanel

### 2.12 WS-ADM-12: Pricing & Commission
- **Route**: `/admin/pricing`
- **Main Contents**: Fare rules, surge, min/max per lane, commission matrix
- **APIs**: API-PRC-06, API-ADM-03
- **Requirements**: FR-28, FR-73, FR-176, FR-216, W4
- **Components**: PricingRulesTable, PricingRuleForm, CommissionMatrix, SurgeConfig

### 2.13 WS-ADM-13: System Configuration
- **Route**: `/admin/config`
- **Main Contents**: All CFG keys by scope (hold duration, reminders, response window, advance %, claim window…)
- **APIs**: API-ADM-03
- **Requirements**: FR-143, FR-81, W4
- **Components**: ConfigTable (grouped by scope), ConfigForm (JSON editor for value)

### 2.14 WS-ADM-14: Cancellation Policy
- **Route**: `/admin/cancellation-policy`
- **Main Contents**: CP-1 – CP-9 values per city/vehicle type, versions
- **APIs**: API-ADM-10
- **Requirements**: FR-150, W4
- **Components**: PolicyVersionTable, PolicyForm (CP-1..CP-9 editor)

### 2.15 WS-ADM-15: Master Data
- **Route**: `/admin/master-data`
- **Main Contents**: Vehicle types, materials, cities, reasons, restricted goods
- **APIs**: API-ADM-04
- **Requirements**: FR-13, FR-81, FR-170, W4
- **Components**: MasterDataTabs (per type), MasterDataTable, MasterDataForm

### 2.16 WS-ADM-16: Monetization
- **Route**: `/admin/monetization`
- **Main Contents**: Plan definitions, prices, rules
- **APIs**: API-ADM-09
- **Requirements**: FR-217 – FR-220, W5
- **Components**: PlansTable, PlanForm, FeaturedConfig, ReferralConfig, LoyaltyConfig

### 2.17 WS-ADM-17: Fraud Alerts & Sanctions
- **Route**: `/admin/fraud`
- **Main Contents**: Alerts, investigate, sanction
- **APIs**: API-TRS-05, 06
- **Requirements**: FR-165, FR-168, W6
- **Components**: FraudAlertsTable, InvestigationModal, SanctionModal

### 2.18 WS-ADM-18: Reports & Analytics
- **Route**: `/admin/reports`
- **Main Contents**: Revenue, commission, cancellations, delays, demand heatmap; schedules
- **APIs**: API-RPT-03, 04, 05
- **Requirements**: FR-88, FR-89, W18
- **Components**: ReportSelector, ReportTable, ExportButtons, ScheduleReportModal

### 2.19 WS-ADM-19: Support Tickets
- **Route**: `/admin/tickets`
- **Main Contents**: Queue, SLA, assign, reply
- **APIs**: API-SUP-03
- **Requirements**: FR-76, FR-77, FR-167
- **Components**: TicketsTable (SLA indicators), TicketDetailModal, AssignModal, ReplyForm

### 2.20 WS-ADM-20: Content Management
- **Route**: `/admin/content`
- **Main Contents**: FAQ, T&C/Privacy versions per language, grievance officer
- **APIs**: API-ADM-08
- **Requirements**: FR-78, LC-03, LC-11, LC-12, W10
- **Components**: ContentTabs (Policies, FAQ, Grievance), ContentForm (versioned, multi-language)

### 2.21 WS-ADM-21: Roles & Admin Users
- **Route**: `/admin/roles`
- **Main Contents**: Roles, permissions, admin users, MFA reset
- **APIs**: API-ADM-06
- **Requirements**: FR-84, W9
- **Components**: RolesTable, RoleForm (permissions), AdminUsersTable, MFAResetButton

### 2.22 WS-ADM-22: Audit Log
- **Route**: `/admin/audit`
- **Main Contents**: Search by user/entity/date, before/after
- **APIs**: API-ADM-07
- **Requirements**: FR-85, W9
- **Components**: AuditLogTable, AuditDetailModal (JSON diff viewer)

### 2.23 WS-ADM-23: Notification Templates
- **Route**: `/admin/notification-templates`
- **Main Contents**: Template per type/channel/language, preview
- **APIs**: API-ADM-08
- **Requirements**: FR-63, FR-64
- **Components**: TemplatesTable, TemplateForm (variables, multi-language), PreviewModal

---

## 3. Role-Based Menu Access

| Screen | ADMIN_SUPER | ADMIN_OPS | ADMIN_FINANCE | ADMIN_SUPPORT |
|--------|-------------|-----------|---------------|---------------|
| WS-ADM-01 | ✅ | ✅ | ✅ | ✅ |
| WS-ADM-02 | ✅ | ✅ | ❌ | ❌ |
| WS-ADM-03 | ✅ | ✅ | ❌ | ✅ |
| WS-ADM-04 | ✅ | ✅ | ❌ | ✅ |
| WS-ADM-05 | ✅ | ✅ | ✅ | ❌ |
| WS-ADM-06 | ✅ | ✅ | ❌ | ❌ |
| WS-ADM-07 | ✅ | ✅ | ❌ | ❌ |
| WS-ADM-08 | ✅ | ❌ | ✅ | ❌ |
| WS-ADM-09 | ✅ | ❌ | ✅ | ❌ |
| WS-ADM-10 | ✅ | ❌ | ✅ | ❌ |
| WS-ADM-11 | ✅ | ❌ | ✅ | ❌ |
| WS-ADM-12 | ✅ | ✅ | ✅ | ❌ |
| WS-ADM-13 | ✅ | ✅ | ✅ | ❌ |
| WS-ADM-14 | ✅ | ✅ | ✅ | ❌ |
| WS-ADM-15 | ✅ | ✅ | ❌ | ❌ |
| WS-ADM-16 | ✅ | ✅ | ✅ | ❌ |
| WS-ADM-17 | ✅ | ✅ | ✅ | ❌ |
| WS-ADM-18 | ✅ | ✅ | ✅ | ❌ |
| WS-ADM-19 | ✅ | ✅ | ❌ | ✅ |
| WS-ADM-20 | ✅ | ✅ | ❌ | ✅ |
| WS-ADM-21 | ✅ | ❌ | ❌ | ❌ |
| WS-ADM-22 | ✅ | ✅ | ❌ | ❌ |
| WS-ADM-23 | ✅ | ✅ | ❌ | ✅ |

---

## 4. Routing

```typescript
/admin                     → Dashboard
/admin/control-tower       → Control Tower
/admin/users               → Users
/admin/vehicles            → Vehicles
/admin/kyc                 → KYC Review
/admin/moderation          → Listing Moderation
/admin/trips               → Requests & Trips
/admin/payments            → Payments & Escrow
/admin/payouts             → Payouts
/admin/cancellations       → Cancellations
/admin/claims              → Claims
/admin/pricing             → Pricing & Commission
/admin/config              → System Configuration
/admin/cancellation-policy → Cancellation Policy
/admin/master-data         → Master Data
/admin/monetization        → Monetization
/admin/fraud               → Fraud & Sanctions
/admin/reports             → Reports
/admin/tickets             → Support Tickets
/admin/content             → Content Management
/admin/roles               → Roles & Admin Users
/admin/audit               → Audit Log
/admin/notification-templates → Notification Templates
```

---

## 5. Traceability

| Screen | Requirements | APIs |
|--------|--------------|------|
| WS-ADM-01 | FR-79 | API-ADM-01 |
| WS-ADM-02 | FR-82, FR-180, W1 | API-ADM-02, API-TRK-04, STOMP |
| WS-ADM-03 | FR-80, FR-168, W2 | API-ADM-05, API-TRS-06 |
| WS-ADM-04 | FR-80, W2 | API-ADM-05 |
| WS-ADM-05 | FR-08, FR-09, W3 | API-KYC-03, 04 |
| WS-ADM-06 | FR-166, W3 | API-TRS-04 |
| WS-ADM-07 | FR-35, FR-83, FR-181, W11 | API-TRP-26, 19, 25, API-REQ-03 |
| WS-ADM-08 | FR-154 – FR-158, W7, W8 | API-PAY-13, 14 |
| WS-ADM-09 | FR-71, W8 | API-PAY-12 |
| WS-ADM-10 | FR-152, W7 | API-CNL-04 |
| WS-ADM-11 | FR-195 – FR-200, W7 | API-CLM-04 |
| WS-ADM-12 | FR-28, FR-73, FR-176, FR-216, W4 | API-PRC-06, API-ADM-03 |
| WS-ADM-13 | FR-143, FR-81, W4 | API-ADM-03 |
| WS-ADM-14 | FR-150, W4 | API-ADM-10 |
| WS-ADM-15 | FR-13, FR-81, FR-170, W4 | API-ADM-04 |
| WS-ADM-16 | FR-217 – FR-220, W5 | API-ADM-09 |
| WS-ADM-17 | FR-165, FR-168, W6 | API-TRS-05, 06 |
| WS-ADM-18 | FR-88, FR-89, W18 | API-RPT-03, 04, 05 |
| WS-ADM-19 | FR-76, FR-77, FR-167 | API-SUP-03 |
| WS-ADM-20 | FR-78, LC-03, LC-11, LC-12, W10 | API-ADM-08 |
| WS-ADM-21 | FR-84, W9 | API-ADM-06 |
| WS-ADM-22 | FR-85, W9 | API-ADM-07 |
| WS-ADM-23 | FR-63, FR-64 | API-ADM-08 |