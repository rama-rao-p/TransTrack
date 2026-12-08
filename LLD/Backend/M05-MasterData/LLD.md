# LLD: M05 Master Data & System Configuration Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M05 |
| Module Name | Master Data & System Configuration |
| Purpose | One place for all lists (vehicle types, materials, cities, reasons, restricted goods) and all configurable values |
| Requirements | FR-13, FR-81, FR-92 (material list), FR-143, FR-150, FR-170, NFR-14 |
| Web Screens | WS-ADM-13, WS-ADM-14, WS-ADM-15 |
| APIs | API-MST-01, API-ADM-03, API-ADM-04, API-ADM-10 |
| Tables | T-master_data, T-system_config, T-cancellation_policies |
| Config | All CFG-xx (see §12) |

---

## 2. Business Rules

### 2.1 Master Data Structure
`T-master_data(type, code, labels_json{en,hi,…}, sort, active)` types:
- `VEHICLE_CATEGORY`
- `BODY_TYPE`
- `MATERIAL_TYPE`
- `CITY`
- `CANCEL_REASON`
- `REJECT_REASON`
- `ISSUE_TYPE`
- `INCIDENT_TYPE`
- `CLAIM_TYPE`
- `EXPENSE_CATEGORY`
- `RESTRICTED_GOODS`
- `REPORT_REASON`

### 2.2 System Configuration
`T-system_config(key, value_json, scope{GLOBAL/CITY/VEHICLE_TYPE}, scope_value, valid_from)`
- Most specific scope wins: City + Vehicle type > City > Global
- Every change audited and cached in Redis (evicted on change)

### 2.3 Cancellation Policies
Versioned per city/vehicle type with rules_json containing CP-1 to CP-9 values

---

## 3. Class Diagram

```
com.transtrack.core.masterdata/
├── api/
│   ├── MasterDataController.java
│   ├── AdminConfigController.java
│   ├── dto/
│   │   ├── MasterDataItemResponse.java
│   │   ├── MasterDataRequest.java
│   │   ├── ConfigValueResponse.java
│   │   ├── ConfigUpdateRequest.java
│   │   ├── CancellationPolicyRequest.java
│   │   └── CancellationPolicyResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── GetMasterDataUseCase.java
│   ├── ManageMasterDataUseCase.java
│   ├── GetConfigUseCase.java
│   ├── UpdateConfigUseCase.java
│   ├── GetCancellationPoliciesUseCase.java
│   └── UpdateCancellationPolicyUseCase.java
├── domain/
│   ├── MasterData.java (Entity)
│   ├── MasterDataType.java (Enum)
│   ├── SystemConfig.java (Entity)
│   ├── ConfigScope.java (Enum: GLOBAL, CITY, VEHICLE_TYPE, CITY_VEHICLE_TYPE)
│   ├── CancellationPolicy.java (Entity)
│   ├── ConfigResolutionService.java (Domain service for scope resolution)
│   └── MasterDataValidationService.java
├── infrastructure/
│   ├── MasterDataRepository.java (JPA)
│   ├── SystemConfigRepository.java (JPA)
│   ├── CancellationPolicyRepository.java (JPA)
│   └── ConfigCacheService.java (Redis)
├── events/
│   └── ConfigChangedEvent.java
├── jobs/
│   └── (none)
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-MST-01: Get Master Data
```yaml
api_id: API-MST-01
name: Get Master Data List
method: GET
path: /api/v1/master/{type}
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER, ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE, ADMIN_SUPPORT, PARTNER_API]
headers: { Authorization: Bearer <jwt> }
request_body: {}
validations:
  - type valid enum
effects:
  - return cached master data (Redis → DB)
response_200: { type, items: [{ code, labels: {en, hi, ...}, sort, active, attributes }] }
errors: [ERR-VALIDATION]
requirements: [FR-13, FR-92]
```

### 4.2 API-ADM-03: Get/Update System Config
```yaml
api_id: API-ADM-03
name: Get/Update System Configuration
method: GET/PUT
path: /api/v1/admin/config
roles: [ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE] (GET: all admin)
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (PUT) }
request_body (PUT):
  configs: array of { key, value, scope, scopeValue, validFrom }
validations:
  - key valid CFG-xx
  - scope valid
  - value JSON matches schema for key
effects:
  - upsert T-system_config
  - evict Redis cache for affected keys
  - publish ConfigChangedEvent
response_200: GET: { configs: [...] } / PUT: { updated: int, serverTime }
errors: [ERR-VALIDATION, ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-81, FR-143]
```

### 4.3 API-ADM-04: Manage Master Data (Admin)
```yaml
api_id: API-ADM-04
name: Admin Manage Master Data
method: GET/POST/PUT
path: /api/v1/admin/master/{type}
roles: [ADMIN_SUPER, ADMIN_OPS]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST/PUT) }
request_body (POST/PUT):
  code: string
  labels: object (required, {en, hi, ...})
  sort: integer
  active: boolean
  attributes: object (optional)
validations:
  - type valid
  - code unique within type
  - labels contain at least 'en'
effects:
  - CRUD on T-master_data
  - evict Redis cache
response_200: { items: [...] }
errors: [ERR-VALIDATION, ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-81, FR-170]
```

### 4.4 API-ADM-10: Cancellation Policy Management
```yaml
api_id: API-ADM-10
name: Cancellation Policy Versions
method: GET/POST
path: /api/v1/admin/cancellation-policies
roles: [ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
request_body (POST):
  version: string
  city: string (optional)
  vehicleType: string (optional)
  rules: object (CP-1 to CP-9 with values)
  activeFrom: date
validations:
  - version unique per city+vehicleType
  - rules contain all CP-1..CP-9
  - activeFrom >= today
effects:
  - create T-cancellation_policies
  - evict config cache
response_200: GET: { policies: [...] } / POST: { policyId, serverTime }
errors: [ERR-VALIDATION, ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-150]
```

---

## 5. Database Schema (DDL)

```sql
-- V19__master_data.sql
CREATE TABLE master_data (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    type                varchar(30) NOT NULL,
    code                varchar(50) NOT NULL,
    labels_json         jsonb NOT NULL,
    sort_order          integer NOT NULL DEFAULT 0,
    active              boolean NOT NULL DEFAULT true,
    attributes_json     jsonb,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_master_data_type_code ON master_data(type, code);
CREATE INDEX ix_master_data_type_active ON master_data(type, active);

-- V20__system_config.sql
CREATE TABLE system_config (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    key                 varchar(50) NOT NULL,
    scope               varchar(20) NOT NULL,  -- GLOBAL, CITY, VEHICLE_TYPE, CITY_VEHICLE_TYPE
    scope_value         varchar(100),
    value_json          jsonb NOT NULL,
    valid_from          date NOT NULL DEFAULT CURRENT_DATE,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_system_config ON system_config(key, scope, scope_value, valid_from);
CREATE INDEX ix_system_config_key ON system_config(key);

-- V21__cancellation_policies.sql
CREATE TABLE cancellation_policies (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    version             varchar(20) NOT NULL,
    city                varchar(50),
    vehicle_type        varchar(30),
    rules_json          jsonb NOT NULL,
    active_from         date NOT NULL,
    version_num         integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_cancel_policy ON cancellation_policies(version, city, vehicle_type, active_from);
CREATE INDEX ix_cancel_policy_lookup ON cancellation_policies(city, vehicle_type, active_from);
```

---

## 6. Events

### ConfigChangedEvent
```json
{
  "eventId": "uuid",
  "type": "ConfigChanged",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "keys": ["request.hold-duration", "escrow.advance-percent"],
    "scope": "CITY",
    "scopeValue": "Bengaluru"
  }
}
```
- Topic: `config-events`
- Producer: M05
- Consumers: All modules (cache eviction)

---

## 7. Configuration Resolution Logic

```java
// ConfigResolutionService.resolve(key, context)
// context: { city, vehicleType, userId, companyId }
// Priority: CITY_VEHICLE_TYPE > CITY > VEHICLE_TYPE > GLOBAL
// Within same priority: latest valid_from <= today wins
```

---

## 8. Configuration Parameters (Key CFG-XX)

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| CFG-01 | request.response-window | 30 min | Global/City | Response deadline for requests |
| CFG-02 | request.hold-duration | 30 min | Global | Hold (Will Be Back Soon) duration |
| CFG-03 | request.hold-reminders | +15, +25 min | Global | Reminder offsets |
| CFG-04 | driver.assignment-ack-timeout | 60 s | Global | Driver ack timeout |
| CFG-05 | tracking.ping-interval | 10-30 s | Global | GPS ping interval |
| CFG-06 | geofence.radius | 200 m | City | Geofence radius |
| CFG-07 | tracking.alerts | deviation/stop/overspeed | Vehicle type | Alert thresholds |
| CFG-08 | waiting.free-minutes/rate | 60 min / ₹/hr | City+Vehicle | Waiting charges |
| CFG-09 | cancellation.policy | CP-1..CP-9 | City+Vehicle | Cancellation rules |
| CFG-10 | escrow.advance-percent | 20% | Global/Company | Advance % |
| CFG-11 | escrow.advance-payment-timeout | 30 min | Global | Advance payment timeout |
| CFG-12 | claim.window | 48 h | Global | Claim window |
| CFG-13 | escrow.driver-advance-max | 30% | Global | Driver advance limit |
| CFG-14 | commission.percent | 5-8% | Vehicle×Listing | Commission matrix |
| CFG-15 | listing.default-validity | 72 h | Global | Listing default validity |
| CFG-16 | return-load.pickup-radius-km | 25 km | Global | Return load radius |
| CFG-17 | return-load.preannounce-eta | 6 h | Global | Pre-announce ETA threshold |
| CFG-18 | return-load.prompt-reminder | 30 min | Global | Return load prompt reminder |
| CFG-19 | transshipment.delay-threshold | 4 h | Global | Transshipment trigger |
| CFG-20 | claim.sla | 24h/7d | Global | Claim SLA |
| CFG-21 | kyc.expiry-reminder-days | [30,15,7] | Global | KYC reminders |
| CFG-22 | trust.cancellation-warning | 3 in 7d | Global | Cancellation warning threshold |
| CFG-23 | otp.* | 6 digits, 5min, 3 tries | Global | OTP config |
| CFG-24 | retention.* | 12m/8y | Global | Data retention |
| CFG-25 | share-link.expiry | on DELIVERED+2h | Global | Share link expiry |
| CFG-26 | ticket.sla | P1:4h, P2:24h, P3:72h | Global | Ticket SLA |
| CFG-27 | payout.schedule | weekly | Owner | Payout frequency |
| CFG-28 | pricing.limits | surge 1.0-1.5 | Lane | Price limits |
| CFG-29 | media.limits | 300KB, 10/stage | Global | Media limits |
| CFG-30 | auth.tokens | 15m/30d/30m | Global | Token config |

---

## 9. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M05-01 | Get master data (VEHICLE_CATEGORY) | 200 + items with labels |
| TC-M05-02 | Get config (CITY scope) | 200 + city-specific value |
| TC-M05-03 | Get config (CITY_VEHICLE_TYPE) | Most specific wins |
| TC-M05-04 | Update config (admin) | 200 + cache evicted, event published |
| TC-M05-05 | Update config (invalid key) | 400 ERR-VALIDATION |
| TC-M05-06 | Manage master data (add material) | 200 + item created |
| TC-M05-07 | Duplicate master data code | 400 ERR-VALIDATION |
| TC-M05-08 | Cancellation policy (versioned) | 200 + policy stored |
| TC-M05-09 | Config resolution priority | CITY_VEHICLE_TYPE > CITY > GLOBAL |
| TC-M05-10 | ConfigChangedEvent consumed | Cache evicted in other modules |

---

## 10. Traceability

| Requirement | API | Table | Event | Test |
|-------------|-----|-------|-------|------|
| FR-13 | API-MST-01, API-ADM-04 | T-master_data | - | TC-M05-01, 06 |
| FR-81 | API-ADM-03, API-ADM-04 | T-system_config, T-master_data | ConfigChanged | TC-M05-02 to 05, 06, 07 |
| FR-92 | API-MST-01 | T-master_data | - | TC-M05-01 |
| FR-143 | API-ADM-03 | T-system_config | ConfigChanged | TC-M05-04 |
| FR-150 | API-ADM-10 | T-cancellation_policies | - | TC-M05-08 |
| FR-170 | API-ADM-04 | T-master_data | - | TC-M05-06 |
| NFR-14 | API-MST-01 | T-master_data (labels_json) | - | TC-M05-01 |