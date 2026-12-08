# LLD: M15 Cancellation & No-Show Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M15 |
| Module Name | Cancellation & No-Show |
| Purpose | Apply cancellation rules CP-1 – CP-9 automatically, preview charges, disputes, waivers, repeat-offender warnings |
| Requirements | FR-26, FR-72, FR-145 – FR-152 |
| Web Screens | WS-CUS-08 (cancel dialog), WS-OWN-12, WS-ADM-10, WS-ADM-14 |
| APIs | API-CNL-01 … API-CNL-04, API-ADM-10 |
| Tables | T-cancellations, T-cancellation_policies, T-cancellation_disputes |
| Events | EVT-29 BookingCancelled |
| Config | CFG-08, CFG-09, CFG-22 |
| Errors | ERR-CNL-NOT_ALLOWED, ERR-CNL-NO_GEOFENCE_PROOF |

---

## 2. Business Rules

### 2.1 Cancellation Policy Engine
`CancellationPolicyEngine.evaluate(actor, request/trip state, timestamps, city, vehicleType)` → `{ruleCode CP-n, charge, penalty, beneficiary}`
Same engine used for **preview** (FR-146) and **final** cancellation (FR-145).

### 2.2 Mandatory Reason (FR-147)
User must choose cancellation reason from master data (CANCEL_REASON).

### 2.3 CP-5 No-Show Proof (FR-148)
Customer no-show needs geofence proof of driver arrival, else ERR-CNL-NO_GEOFENCE_PROOF.

### 2.4 Re-offer (FR-149)
Owner cancels after acceptance → re-offer + reliability penalty (M19).

### 2.5 Versioned Policies (FR-150)
Policies versioned per city/vehicle type. Cancellation stores policy version used.

### 2.6 Repeat Cancellations (FR-151)
≥ 3 in 7 days → warning, then temporary suspension (CFG-22, M19).

### 2.7 Disputes (FR-152)
User uploads evidence → admin waives (API-CNL-04) → refund via M14.

---

## 3. Class Diagram

```
com.transtrack.core.cancellation/
├── api/
│   ├── CancellationController.java
│   ├── AdminCancellationController.java
│   ├── dto/
│   │   ├── CancellationPreviewResponse.java
│   │   ├── CancellationRequest.java
│   │   ├── CancellationResponse.java
│   │   ├── DisputeRequest.java
│   │   ├── DisputeResponse.java
│   │   └── WaiveRequest.java
│   └── OpenAPI annotations
├── application/
│   ├── PreviewCancellationUseCase.java
│   ├── CancelBookingUseCase.java
│   ├── RaiseDisputeUseCase.java
│   ├── WaiveCancellationChargeUseCase.java
│   └── GetCancellationPoliciesUseCase.java
├── domain/
│   ├── Cancellation.java (Entity)
│   ├── CancellationPolicy.java (Entity)
│   ├── CancellationDispute.java (Entity)
│   ├── CancellationRuleCode.java (Enum: CP-1 through CP-9)
│   ├── CancellationPolicyEngine.java (Domain service)
│   ├── CancellationEvaluator.java (Domain service)
│   └── RepeatCancellationMonitor.java
├── infrastructure/
│   ├── CancellationRepository.java (JPA)
│   ├── CancellationPolicyRepository.java (JPA)
│   ├── CancellationDisputeRepository.java (JPA)
│   └── PolicyCacheService.java (Redis)
├── events/
│   └── BookingCancelledEvent.java
├── jobs/
│   └── (none)
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-CNL-01: Cancellation Preview
```yaml
api_id: API-CNL-01
name: Cancellation Charge Preview
method: GET
path: /api/v1/cancellations/preview
roles: [CUSTOMER, OWNER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt> }
query_params:
  requestId: uuid (exclusive with tripId)
  tripId: uuid (exclusive with requestId)
validations:
  - caller owns the request/trip
  - request/trip in cancellable state
effects:
  - load policy version for city/vehicleType
  - evaluate engine with current state/timestamps
  - return charge breakdown
response_200: { ruleCode, charge, penalty, beneficiary, policyVersion, breakdown: {customerRefund, ownerCredit, platformFee} }
errors: [ERR-CNL-NOT_ALLOWED, ERR-ACCESS-NOT_OWNER]
requirements: [FR-146]
```

### 4.2 API-CNL-02: Execute Cancellation
```yaml
api_id: API-CNL-02
name: Cancel with Reason
method: POST
path: /api/v1/cancellations
roles: [CUSTOMER, OWNER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  requestId: uuid (optional)
  tripId: uuid (optional)
  reasonCode: string (required, from CANCEL_REASON master data)
  reasonText: string (if reasonCode=OTHER)
validations:
  - caller owns request/trip
  - state allows cancellation (REQUESTED, ON_HOLD, PENDING_APPROVAL for requests; CREATED through ARRIVED_AT_DROP for trips)
  - if CP-5 (customer no-show): geofence proof exists (ERR-CNL-NO_GEOFENCE_PROOF)
effects:
  - evaluate engine → {ruleCode, charge, penalty, beneficiary}
  - create Cancellation record
  - update request/trip status=CANCELLED
  - if request: publish EVT-14
  - if trip: publish EVT-18 (CANCELLED), trigger re-offer if owner cancelled after accept
  - invoke M14 for refund/split
  - check repeat cancellations (CFG-22)
response_200: { cancellationId, ruleCode, charge, penalty, beneficiary, serverTime }
errors: [ERR-CNL-NOT_ALLOWED, ERR-CNL-NO_GEOFENCE_PROOF, ERR-ACCESS-NOT_OWNER]
requirements: [FR-26, FR-145, FR-147, FR-148, FR-149]
```

### 4.3 API-CNL-03: Raise Dispute
```yaml
api_id: API-CNL-03
name: Dispute Cancellation Charge
method: POST
path: /api/v1/cancellations/{cancellationId}/disputes
roles: [CUSTOMER, OWNER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  evidenceFiles: array of fileId
  description: string
validations:
  - cancellation belongs to caller
  - dispute not already raised
effects:
  - create CancellationDispute
  - notify admin
response_200: { disputeId, status: PENDING, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-152]
```

### 4.4 API-CNL-04: Admin Waive Charge
```yaml
api_id: API-CNL-04
name: Admin Waive Cancellation Charge
method: POST
path: /api/v1/admin/cancellations/{cancellationId}/waive
roles: [ADMIN_FINANCE, ADMIN_SUPER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  waiveAmount: number (required)
  reason: string (required)
validations:
  - admin role
  - cancellation exists
effects:
  - update dispute status=WAIVED
  - invoke M14 for refund of waived amount
  - audit log
response_200: { cancellationId, waivedAmount, serverTime }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED, ERR-VALIDATION]
requirements: [FR-152]
```

### 4.5 API-ADM-10: Cancellation Policy Management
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
  rulesJson: object (CP-1..CP-9 with values)
  activeFrom: date
validations:
  - version unique per city+vehicleType
  - rulesJson contains all CP-1..CP-9
effects:
  - create CancellationPolicy
  - evict policy cache
response_200: GET: { policies: [...] } / POST: { policyId, serverTime }
errors: [ERR-VALIDATION, ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-150]
```

---

## 5. Database Schema (DDL)

```sql
-- V65__cancellation_cancellations.sql
CREATE TABLE cancellations (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    request_id              uuid REFERENCES booking_requests(id),
    trip_id                 uuid REFERENCES trips(id),
    actor_id                uuid NOT NULL REFERENCES users(id),
    reason_code             varchar(30) NOT NULL,
    rule_code               varchar(10) NOT NULL,  -- CP-1 .. CP-9
    policy_version          varchar(20) NOT NULL,
    charge                  numeric(14,2) NOT NULL DEFAULT 0,
    penalty                 numeric(14,2) NOT NULL DEFAULT 0,
    beneficiary             varchar(20) NOT NULL,  -- CUSTOMER, OWNER, PLATFORM
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_cancellations_request ON cancellations(request_id);
CREATE INDEX ix_cancellations_trip ON cancellations(trip_id);
CREATE INDEX ix_cancellations_actor ON cancellations(actor_id);

-- V66__cancellation_policies.sql
CREATE TABLE cancellation_policies (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    version                 varchar(20) NOT NULL,
    city                    varchar(50),
    vehicle_type            varchar(30),
    rules_json              jsonb NOT NULL,
    active_from             date NOT NULL,
    version_num             integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_cancel_policy ON cancellation_policies(version, city, vehicle_type, active_from);
CREATE INDEX ix_cancel_policy_lookup ON cancellation_policies(city, vehicle_type, active_from);

-- V67__cancellation_disputes.sql
CREATE TABLE cancellation_disputes (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    cancellation_id         uuid NOT NULL REFERENCES cancellations(id),
    evidence_files          uuid[],
    description             text,
    status                  varchar(20) NOT NULL DEFAULT 'PENDING',  -- PENDING, WAIVED, REJECTED
    decision                text,
    decided_by              uuid REFERENCES users(id),
    decided_at              timestamptz,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_cancel_disputes_cancellation ON cancellation_disputes(cancellation_id);
```

---

## 6. Events

### EVT-29: BookingCancelled
```json
{
  "eventId": "uuid",
  "type": "BookingCancelled",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "ref": "uuid",  // requestId or tripId
    "rule": "CP-4",
    "charge": 500,
    "penalty": 0,
    "beneficiary": "OWNER"
  }
}
```
- Topic: `request-events`
- Producer: M15
- Consumers: M14 (refund/split), M19 (reliability), M13 (N-25), M08 (re-offer)

---

## 7. Cancellation Rules (CP-1 to CP-9)

| Rule | Scenario | Customer Charge | Owner Credit | Platform Fee |
|------|----------|-----------------|--------------|--------------|
| CP-1 | Customer cancels before acceptance | 0 | 0 | 0 |
| CP-2 | Customer cancels after acceptance, >24h before pickup | 0 | 0 | 0 |
| CP-3 | Customer cancels after acceptance, <24h before pickup | 50% of advance | 50% of advance | 0 |
| CP-4 | Customer cancels after pickup started | 100% of fare | 100% of fare | 0 |
| CP-5 | Customer no-show (driver arrived) | 100% of fare | 100% of fare | 0 |
| CP-6 | Owner cancels after acceptance, >24h before pickup | 0 | 0 | 0 |
| CP-7 | Owner cancels after acceptance, <24h before pickup | 0 | 0 | Penalty to platform |
| CP-8 | Driver no-show (owner accepted) | 0 | 0 | Penalty to platform |
| CP-9 | Force majeure / admin waiver | 0 | 0 | 0 |

---

## 8. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| CFG-08 | waiting.free-minutes / rate | 60 min / ₹/hr | City+Vehicle | Waiting charges |
| CFG-09 | cancellation.policy | CP-1..CP-9 values | City+Vehicle | Cancellation rules |
| CFG-22 | trust.cancellation-warning | 3 in 7d → warn, 5 in 7d → 7d suspension | Global | Repeat cancellation threshold |

---

## 9. Error Codes

| Code | HTTP | When |
|------|------|------|
| ERR-CNL-NOT_ALLOWED | 409 | Cancellation not allowed in current state |
| ERR-CNL-NO_GEOFENCE_PROOF | 422 | No-show claimed without arrival proof |

---

## 10. Sequence Diagrams

### 10.1 Cancellation with Preview
```mermaid
sequenceDiagram
    actor C as Customer
    participant FE as Frontend
    participant API as CancellationController
    participant CE as CancellationEngine
    participant KF as Kafka
    participant M14 as PaymentModule
    
    C->>FE: Tap "Cancel" on trip
    FE->>API: GET /cancellations/preview?tripId=xxx
    API->>CE: Evaluate(actor=CUSTOMER, tripState=PICKED_UP, ...)
    CE-->>API: {ruleCode: CP-4, charge: 100%, beneficiary: OWNER}
    API-->>FE: Preview shown
    
    C->>FE: Confirm cancel (select reason)
    FE->>API: POST /cancellations {tripId, reasonCode}
    API->>CE: Evaluate (same logic)
    API->>DB: Create Cancellation record
    API->>DB: UPDATE trip SET status=CANCELLED
    API->>KF: EVT-29 BookingCancelled
    KF->>M14: Process refund/split per rule
    KF->>M13: N-25 to both parties
```

---

## 11. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M15-01 | Preview cancellation (CP-1) | 200 + charge=0 |
| TC-M15-02 | Preview cancellation (CP-4) | 200 + charge=100% |
| TC-M15-03 | Execute cancellation (customer, before accept) | 200 + CP-1, request=CANCELLED |
| TC-M15-04 | Execute cancellation (owner, after accept) | 200 + CP-6/7, trip=CANCELLED, re-offer |
| TC-M15-05 | Execute cancellation (CP-5, no geofence) | 422 ERR-CNL-NO_GEOFENCE_PROOF |
| TC-M15-06 | Execute cancellation (CP-5, with geofence) | 200 + CP-5, charge=100% |
| TC-M15-07 | Raise dispute | 200 + disputeId |
| TC-M15-08 | Admin waive charge | 200 + waived, refund via M14 |
| TC-M15-09 | Repeat cancellation warning (3 in 7d) | Warning notification |
| TC-M15-10 | Repeat cancellation suspension (5 in 7d) | 7-day suspension |
| TC-M15-11 | Policy versioning (city+vehicle) | Correct policy applied |
| TC-M15-12 | Cancellation stores policy version | T-cancellations.policy_version set |

---

## 12. Traceability

| Requirement | API | Table | Event | Test |
|-------------|-----|-------|-------|------|
| FR-26 | API-CNL-02 | T-cancellations | EVT-29 | TC-M15-03, 04 |
| FR-72 | - | - | EVT-29 | - |
| FR-145 | API-CNL-02 | T-cancellations | EVT-29 | TC-M15-03, 04 |
| FR-146 | API-CNL-01 | - | - | TC-M15-01, 02 |
| FR-147 | API-CNL-02 | T-cancellations.reason_code | - | TC-M15-03 |
| FR-148 | API-CNL-02 | - | - | TC-M15-05, 06 |
| FR-149 | API-CNL-02 | - | EVT-29 | TC-M15-04 |
| FR-150 | API-ADM-10 | T-cancellation_policies | - | TC-M15-11 |
| FR-151 | - | - | - | TC-M15-09, 10 |
| FR-152 | API-CNL-03, 04 | T-cancellation_disputes | - | TC-M15-07, 08 |