# LLD: M24 Admin Portal & Control Tower Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M24 |
| Module Name | Admin Portal & Control Tower |
| Purpose | Admin dashboard, live control tower, user/vehicle management, roles, audit log, content, notification templates |
| Requirements | FR-35 (alerts), FR-79 – FR-85, W1 – W11 |
| Web Screens | WS-ADM-01 … WS-ADM-23 |
| APIs | API-ADM-01 … API-ADM-10 |
| Tables | T-audit_logs, T-roles, T-permissions, T-content_pages, T-notification_templates |

---

## 2. Business Rules

### 2.1 Dashboard KPIs (FR-79)
Active trips, vehicles online, deliveries today, delays, revenue, requests pending/on hold, hold-expiry rate.

### 2.2 Control Tower (FR-82)
Live map of all trips with colour by status + alert panel (SOS first, then incidents, delays, GPS lost, deviation).

### 2.3 RBAC & Strict Admin Role Separation (FR-84)
1. **`ADMIN_SUPER`:** Creates and manages Admin staff (`ADMIN_OPS`, `ADMIN_FINANCE`, `ADMIN_SUPPORT`) and `BIZ_ADMIN` accounts with unique **`username`** + initial BCrypt **`password_hash`** (`must_change_password = TRUE` so enrolled users sign in from the Customer Login page `/`, auto-route directly to their respective HTML page, and change their Admin-created password), terminates/deletes accounts (`DELETE /api/v1/admin/users/{userId}`), manages platform Master Data & operational timeouts (`M05`), Partner ERP keys, and system audit/reports. **`ADMIN_SUPER` does NOT onboard Vehicle Owners or add/approve Vehicles.**
2. **`ADMIN_OPS`:** Onboards & registers **Vehicle Owners (`OWNER`)** (preserving `users.phone UNIQUE`, optionally provisioning `username` + initial password with `must_change_password = TRUE` for direct `/owner/dashboard.html` routing), adds **Vehicles** under Owners with all 5 required compliance documents (RC, Insurance, Permit, Fitness, PUC) uploaded to MinIO (`status = 'UNAVAILABLE'`), verifies **Driver KYC** (`drivers.kyc_status = 'APPROVED'`), and monitors live Control Tower & incidents.
3. **`ADMIN_FINANCE`:** Escrow, payouts, refunds, and settlements (`M14`).
4. **`ADMIN_SUPPORT`:** Support tickets, claims assistance, and user account status (`is_active`).

### 2.4 Audit (FR-85)
Who, when, IP, entity, before/after JSON; read-only; retained for 8 years.

---

## 3. Class Diagram

```
com.transtrack.core.admin/
├── api/
│   ├── AdminController.java
│   ├── dto/
│   │   ├── DashboardResponse.java
│   │   ├── ControlTowerResponse.java
│   │   ├── UserManagementResponse.java
│   │   ├── VehicleManagementResponse.java
│   │   ├── RoleRequest.java
│   │   ├── RoleResponse.java
│   │   ├── AuditLogResponse.java
│   │   ├── ContentPageRequest.java
│   │   ├── NotificationTemplateRequest.java
│   │   └── CancellationPolicyRequest.java
│   └── OpenAPI annotations
├── application/
│   ├── GetDashboardUseCase.java
│   ├── GetControlTowerUseCase.java
│   ├── ManageUsersUseCase.java
│   ├── ManageVehiclesUseCase.java
│   ├── ManageRolesUseCase.java
│   ├── GetAuditLogsUseCase.java
│   ├── ManageContentUseCase.java
│   ├── ManageNotificationTemplatesUseCase.java
│   └── ManageCancellationPoliciesUseCase.java
├── domain/
///   ├── Role.java (Entity)
///   ├── Permission.java (Entity)
///   ├── AuditLog.java (Entity)
///   ├── ContentPage.java (Entity)
///   ├── NotificationTemplate.java (Entity)
///   ├── AdminPolicy.java (Domain service)
///   └── AuditService.java
├── infrastructure/
///   ├── RoleRepository.java (JPA)
///   ├── PermissionRepository.java (JPA)
///   ├── AuditLogRepository.java (JPA)
///   ├── ContentPageRepository.java (JPA)
///   ├── NotificationTemplateRepository.java (JPA)
///   └── ControlTowerRepository.java (Custom queries)
├── events/
///   └── (none)
├── jobs/
///   └── (none)
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-ADM-01: Admin Dashboard
```yaml
api_id: API-ADM-01
name: Admin Dashboard KPIs
method: GET
path: /api/v1/admin/dashboard
roles: [ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE, ADMIN_SUPPORT]
headers: { Authorization: Bearer <jwt> }
validations:
  - admin role
effects:
  - return KPIs: active trips, vehicles online, deliveries today, delays, revenue, pending requests, hold expiry rate
response_200: { activeTrips, vehiclesOnline, deliveriesToday, delays, revenue, pendingRequests, holdExpiryRate, requestsOnHold, serverTime }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-79]
```

### 4.2 API-ADM-02: Control Tower
```yaml
api_id: API-ADM-02
name: Control Tower Snapshot
method: GET
path: /api/v1/admin/control-tower
roles: [ADMIN_SUPER, ADMIN_OPS]
headers: { Authorization: Bearer <jwt> }
query_params:
  status: string (optional)
validations:
  - admin role
effects:
  - return all active trips with location, status, alerts
  - for real-time: use STOMP /topic/admin/control-tower
response_200: { trips: [{ tripId, vehicleId, driverId, status, location, eta, alerts: [...] }], alerts: [{ tripId, type, severity, message, at }], serverTime }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-82]
```

### 4.3 API-ADM-03: System Configuration
```yaml
api_id: API-ADM-03
name: Get/Update System Config (CFG)
method: GET/PUT
path: /api/v1/admin/config
roles: [ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE] (GET: all admin)
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (PUT) }
request_body (PUT):
  configs: array of { key, value, scope, scopeValue, validFrom }
validations:
  - key valid CFG-xx
  - scope valid
effects:
  - upsert T-system_config
  - evict Redis cache
  - publish ConfigChangedEvent
response_200: GET: { configs: [...] } / PUT: { updated: int, serverTime }
errors: [ERR-VALIDATION, ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-81, FR-143]
```

### 4.4 API-ADM-04: Master Data Management
```yaml
api_id: API-ADM-04
name: Admin Master Data
method: GET/POST/PUT
path: /api/v1/admin/master/{type}
roles: [ADMIN_SUPER, ADMIN_OPS]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (write) }
request_body (POST/PUT):
  code: string
  labels: object {en, hi, ...}
  sort: integer
  active: boolean
  attributes: object
validations:
  - type valid
  - code unique within type
effects:
  - CRUD T-master_data
  - evict cache
response_200: { items: [...] }
errors: [ERR-VALIDATION, ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-81]
```

### 4.5 API-ADM-05: User Provisioning, Status, Termination & Ops Fleet Management
```yaml
api_id: API-ADM-05
name: Admin User Provisioning, Termination & Ops Vehicle Registry
method: GET/POST/PATCH/DELETE
path: /api/v1/admin/users  ·  /api/v1/admin/users/{userId}/status  ·  /api/v1/admin/users/{userId}  ·  /api/v1/admin/ops/vehicles
roles:
  - POST /api/v1/admin/users: [ADMIN_SUPER] (ADMIN_*, BIZ_ADMIN, PARTNER_API only; sets username, BCrypt password_hash, must_change_password = true)
  - PATCH /api/v1/admin/users/{userId}/status: [ADMIN_SUPER, ADMIN_SUPPORT] (Activate / Deactivate)
  - DELETE /api/v1/admin/users/{userId}: [ADMIN_SUPER] (Permanent database termination after confirmation; self-termination blocked)
  - POST /api/v1/admin/ops/owners & POST /api/v1/admin/ops/vehicles: [ADMIN_OPS] (Owner onboarding + Vehicle registration as UNAVAILABLE with 5 compliance docs)
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body (POST /api/v1/admin/users):
  fullName: string
  phone: string (10 digits, UNIQUE)
  username: string (UNIQUE, for unified Customer-Login credential sign-in)
  email: string (UNIQUE)
  password: string (initial Admin-created password -> stored as BCrypt with must_change_password = true)
  role: enum [ADMIN_OPS, ADMIN_FINANCE, ADMIN_SUPPORT, ADMIN_SUPER, BIZ_ADMIN, PARTNER_API]
effects:
  - POST user: creates user with must_change_password = true (+ TOTP QR for ADMIN_*) so user logs in at / and routes directly to their role's HTML page with Change Password option
  - PATCH status: toggles users.is_active
  - DELETE user: permanently deletes user_roles and users rows from database
response_200: GET: { items: [...] } / POST: 201 Created / DELETE: { userId, terminated: true }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED, ERR-AUTH-PHONE_EXISTS, ERR-VALIDATION]
requirements: [FR-80, FR-84]
```

### 4.6 API-ADM-06: Roles & Admin Users
```yaml
api_id: API-ADM-06
name: Roles & Admin Users
method: GET/POST/PUT
path: /api/v1/admin/roles  ·  /admin/admin-users
roles: [ADMIN_SUPER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (write) }
request_body (POST role):
  code: string
  name: string
  permissions: array of string
request_body (POST admin-user):
  userId: uuid
  roleCodes: array of string
validations:
  - super admin
  - permissions valid
effects:
  - CRUD roles and admin user assignments
response_200: { roles: [...], adminUsers: [...] }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-84]
```

### 4.7 API-ADM-07: Audit Log
```yaml
api_id: API-ADM-07
name: Audit Log Search
method: GET
path: /api/v1/admin/audit-logs
roles: [ADMIN_SUPER, ADMIN_OPS]
headers: { Authorization: Bearer <jwt> }
query_params:
  actorId: uuid (optional)
  entity: string (optional)
  entityId: uuid (optional)
  fromDate: date (optional)
  toDate: date (optional)
  page: int
  size: int
validations:
  - admin role
effects:
  - search T-audit_logs with before/after JSON
response_200: { logs: [{ id, actorId, action, entity, entityId, beforeJson, afterJson, ip, at }], page, size, total }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-85]
```

### 4.8 API-ADM-08: Content & Notification Templates
```yaml
api_id: API-ADM-08
name: CMS & Notification Templates
method: GET/POST/PUT
path: /api/v1/admin/content  ·  /admin/notification-templates
roles: [ADMIN_SUPER, ADMIN_OPS, ADMIN_SUPPORT]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (write) }
request_body (POST content):
  key: string (TNC, PRIVACY, REFUND, RESTRICTED, GRIEVANCE, FAQ_*)
  language: string
  version: string
  body: string
request_body (POST template):
  type: string (N-01..N-33)
  channel: enum [PUSH, SMS, WHATSAPP, EMAIL]
  language: string
  subject: string
  body: string
validations:
  - admin role
effects:
  - CRUD T-content_pages and T-notification_templates
response_200: { items: [...] }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [LC-03, LC-11]
```

### 4.9 API-ADM-09: Monetization Config
```yaml
api_id: API-ADM-09
name: Admin Monetization Configuration
method: GET/POST/PUT
path: /api/v1/admin/plans
roles: [ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (write) }
request_body (POST):
  name: string
  price: number
  benefitsJson: object
  durationDays: integer
validations:
  - admin role
effects:
  - CRUD T-plans, T-featured_listings config, T-referrals config, T-loyalty_points config
response_200: { plans: [...] }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-217 – FR-220]
```

### 4.10 API-ADM-10: Cancellation Policies
```yaml
api_id: API-ADM-10
name: Admin Cancellation Policies
method: GET/POST
path: /api/v1/admin/cancellation-policies
roles: [ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
request_body (POST):
  version: string
  city: string (optional)
  vehicleType: string (optional)
  rulesJson: object (CP-1..CP-9)
  activeFrom: date
validations:
  - version unique per city+vehicleType
  - rulesJson contains all CP-1..CP-9
effects:
  - create T-cancellation_policies
  - evict cache
response_200: GET: { policies: [...] } / POST: { policyId, serverTime }
errors: [ERR-VALIDATION, ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-150]
```

---

## 5. Database Schema (DDL)

```sql
-- V109__admin_audit_logs.sql
CREATE TABLE audit_logs (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    actor_id                uuid REFERENCES users(id),
    action                  varchar(100) NOT NULL,
    entity                  varchar(100) NOT NULL,
    entity_id               uuid,
    before_json             jsonb,
    after_json              jsonb,
    ip                      inet,
    at                      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_audit_logs_actor ON audit_logs(actor_id, at);
CREATE INDEX ix_audit_logs_entity ON audit_logs(entity, entity_id, at);
-- Partition by month for retention

-- V110__admin_roles.sql
CREATE TABLE roles (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    code                    varchar(50) NOT NULL UNIQUE,
    name                    varchar(100) NOT NULL,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);

-- V111__admin_permissions.sql
CREATE TABLE permissions (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    role_code               varchar(50) NOT NULL REFERENCES roles(code),
    permission              varchar(100) NOT NULL,
    version                 integer NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX ux_role_permission ON permissions(role_code, permission);

-- T-content_pages already in M02
-- T-notification_templates already in M13
```

---

## 6. Audit Log Format

```json
{
  "actorId": "uuid",
  "action": "USER_SUSPEND",
  "entity": "USER",
  "entityId": "uuid",
  "beforeJson": {"status": "ACTIVE"},
  "afterJson": {"status": "SUSPENDED", "until": "2026-12-14T10:30:00Z"},
  "ip": "192.168.1.1",
  "at": "2026-12-07T10:30:00Z"
}
```

---

## 7. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M24-01 | Admin dashboard KPIs | 200 + all KPIs |
| TC-M24-02 | Control tower snapshot | 200 + trips with alerts |
| TC-M24-03 | Update system config | 200 + cache evicted, event published |
| TC-M24-04 | Manage master data | 200 + CRUD operations |
| TC-M24-05 | Suspend user | 200 + user SUSPENDED, audit logged |
| TC-M24-06 | Create custom role | 200 + role with permissions |
| TC-M24-07 | Search audit logs | 200 + logs with before/after |
| TC-M24-08 | Update content page | 200 + version updated |
| TC-M24-09 | Update notification template | 200 + template updated |
| TC-M24-10 | Manage cancellation policies | 200 + policy versioned |

---

## 8. Traceability

| Requirement | API | Table | Test |
|-------------|-----|-------|------|
| FR-35 | - | - | - |
| FR-79 | API-ADM-01 | - | TC-M24-01 |
| FR-80 | API-ADM-05 | T-users, T-vehicles | TC-M24-05 |
| FR-81 | API-ADM-03, 04 | T-system_config, T-master_data | TC-M24-03, 04 |
| FR-82 | API-ADM-02 | - | TC-M24-02 |
| FR-84 | API-ADM-06 | T-roles, T-permissions | TC-M24-06 |
| FR-85 | API-ADM-07 | T-audit_logs | TC-M24-07 |
| W1 | API-ADM-02 | - | TC-M24-02 |
| W2 | API-ADM-05 | T-users, T-vehicles | TC-M24-05 |
| W3 | - | - | - |
| W4 | API-ADM-03, 04 | T-system_config, T-master_data | TC-M24-03, 04 |
| W5 | API-ADM-09 | T-plans | TC-M24-10 |
| W6 | API-TRS-05 | T-fraud_alerts | - |
| W7 | API-ADM-13, 10, 11 | - | - |
| W8 | API-PAY-14, 12 | - | - |
| W9 | API-ADM-06, 07 | T-roles, T-audit_logs | TC-M24-06, 07 |
| W10 | API-ADM-08 | T-content_pages | TC-M24-08, 09 |
| W11 | API-TRP-26 | - | - |