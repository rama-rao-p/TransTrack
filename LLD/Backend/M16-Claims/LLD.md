# LLD: M16 Claims & Insurance Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M16 |
| Module Name | Claims & Insurance |
| Purpose | Damage/shortage/loss/delay claims, automatic evidence, owner response, admin decision, settlement; goods insurance |
| Requirements | FR-27, FR-184 (link), FR-193 – FR-200 |
| Web Screens | WS-CUS-12, WS-OWN-18, WS-ADM-11 |
| APIs | API-CLM-01 … API-CLM-05 |
| Tables | T-claims, T-claim_evidence, T-insurance_policies |
| Events | EVT-34 ClaimRaised, EVT-35 ClaimDecided |
| Jobs | JOB-11 ClaimSlaEscalationJob |
| Config | CFG-12, CFG-20 |
| Errors | ERR-CLM-WINDOW_CLOSED, ERR-CLM-DUPLICATE |

---

## 2. Business Rules

### 2.1 Claim Window & Types
- Claim raised up to `delivered_at + CFG-12 (48h)` (FR-194)
- Types: DAMAGE, SHORTAGE, LOSS, DELAY

### 2.2 Workflow (FR-195)
`RAISED → UNDER_REVIEW → OWNER_RESPONSE → DECIDED (APPROVED / PARTIAL / REJECTED) → SETTLED → CLOSED`

### 2.3 Auto-Evidence (FR-196)
Pickup photos, POD photos/remarks, incidents, GPS route, stoppages, sensor data linked automatically.

### 2.4 Escrow Freeze (FR-197)
Escrow frozen while claim open. Settlement: escrow → owner payouts → insurer.

### 2.5 Insurance (FR-27, FR-198)
- Quote at booking (API-CLM-05) → premium added to payment
- Policy stored → certificate added to documents
- Insured claims sent to insurer adapter (FR-199)

### 2.6 SLA (FR-200)
First response 24h, decision 7 days → JOB-11 escalates.

---

## 3. Class Diagram

```
com.transtrack.core.claims/
├── api/
│   ├── ClaimController.java
│   ├── AdminClaimController.java
│   ├── dto/
│   │   ├── ClaimRequest.java
│   │   ├── ClaimResponse.java
│   │   ├── ClaimEvidenceResponse.java
│   │   ├── OwnerResponseRequest.java
│   │   ├── AdminDecisionRequest.java
│   │   ├── InsuranceQuoteRequest.java
│   │   ├── InsuranceQuoteResponse.java
│   │   └── InsurancePurchaseRequest.java
│   └── OpenAPI annotations
├── application/
│   ├── RaiseClaimUseCase.java
│   ├── GetClaimsUseCase.java
│   ├── OwnerRespondClaimUseCase.java
│   ├── AdminDecideClaimUseCase.java
│   ├── GetInsuranceQuoteUseCase.java
│   ├── PurchaseInsuranceUseCase.java
│   └── SettleClaimUseCase.java
├── domain/
│   ├── Claim.java (Entity)
│   ├── ClaimType.java (Enum: DAMAGE, SHORTAGE, LOSS, DELAY)
│   ├── ClaimStatus.java (Enum: RAISED, UNDER_REVIEW, OWNER_RESPONSE, DECIDED, SETTLED, CLOSED)
│   ├── ClaimDecision.java (Enum: APPROVED, PARTIAL, REJECTED)
│   ├── ClaimEvidence.java (Entity)
│   ├── EvidenceSource.java (Enum: AUTO, CUSTOMER, OWNER)
│   ├── InsurancePolicy.java (Entity)
│   ├── ClaimPolicy.java (Domain service)
│   ├── EvidenceCollector.java (Domain service)
│   └── SettlementCalculator.java
├── infrastructure/
│   ├── ClaimRepository.java (JPA)
│   ├── ClaimEvidenceRepository.java (JPA)
│   ├── InsurancePolicyRepository.java (JPA)
│   └── InsuranceAdapter.java (Resilience4j)
├── events/
│   ├── ClaimRaisedEvent.java
│   └── ClaimDecidedEvent.java
├── jobs/
│   └── ClaimSlaEscalationJob.java
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-CLM-01: Raise Claim
```yaml
api_id: API-CLM-01
name: Raise Claim
method: POST
path: /api/v1/claims
roles: [CUSTOMER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  shipmentId: uuid (required)
  type: enum [DAMAGE, SHORTAGE, LOSS, DELAY] (required)
  amountClaimed: number (required)
  description: string (required)
  evidenceFiles: array of fileId (optional)
validations:
  - shipment belongs to caller (or company)
  - shipment status = DELIVERED
  - within claim window (delivered_at + CFG-12) (ERR-CLM-WINDOW_CLOSED)
  - no duplicate claim for same shipment+type (ERR-CLM-DUPLICATE)
effects:
  - create Claim with status=RAISED
  - auto-collect evidence (photos, POD, incidents, route, sensors)
  - freeze escrow (M14)
  - publish EVT-34
response_200: { claimId, status: RAISED, claimWindowEndsAt, serverTime }
errors: [ERR-CLM-WINDOW_CLOSED, ERR-CLM-DUPLICATE, ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-194]
```

### 4.2 API-CLM-02: Get Claims
```yaml
api_id: API-CLM-02
name: Get Claims List/Detail
method: GET
path: /api/v1/claims  ·  /api/v1/claims/{claimId}
roles: [CUSTOMER, OWNER, BIZ_BOOKER, BIZ_ADMIN, ADMIN_OPS, ADMIN_FINANCE]
headers: { Authorization: Bearer <jwt> }
query_params (list):
  status: string (optional)
  page: int
  size: int
validations:
  - caller has access (customer=own, owner=own shipments, admin=all)
effects:
  - return claims with evidence, auto-evidence linked
response_200: { claims: [{ claimId, shipmentId, type, amountClaimed, status, decision, evidence: [...], autoEvidence: [...], slaDueAt }] }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-195]
```

### 4.3 API-CLM-03: Owner Response
```yaml
api_id: API-CLM-03
name: Owner Response to Claim
method: POST
path: /api/v1/claims/{claimId}/owner-response
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  response: enum [ACCEPT, DISPUTE] (required)
  evidenceFiles: array of fileId (optional)
  description: string (optional)
validations:
  - claim shipment belongs to caller
  - claim status = UNDER_REVIEW
effects:
  - update claim status=OWNER_RESPONSE
  - store owner evidence
  - publish EVT-35 (if decision made)
response_200: { claimId, status: OWNER_RESPONSE, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-195]
```

### 4.4 API-CLM-04: Admin Decision
```yaml
api_id: API-CLM-04
name: Admin Decide & Settle Claim
method: POST
path: /api/v1/admin/claims/{claimId}/decision
roles: [ADMIN_FINANCE, ADMIN_SUPER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  decision: enum [APPROVED, PARTIAL, REJECTED] (required)
  approvedAmount: number (if PARTIAL)
  settlementSource: enum [ESCROW, OWNER_PAYOUT, INSURER] (required)
  notes: string (optional)
validations:
  - claim status IN (OWNER_RESPONSE, UNDER_REVIEW)
  - if PARTIAL: approvedAmount > 0 and ≤ amountClaimed
effects:
  - update claim status=DECIDED, decision, settledAmount
  - unfreeze escrow
  - invoke M14 for settlement (escrow → payouts → insurer)
  - publish EVT-35
  - if insurer: send to insurance adapter
response_200: { claimId, status: DECIDED, decision, settledAmount, serverTime }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED, ERR-VALIDATION]
requirements: [FR-195, FR-197]
```

### 4.5 API-CLM-05: Insurance Quote & Purchase
```yaml
api_id: API-CLM-05
name: Goods Insurance Quote & Purchase
method: POST
path: /api/v1/insurance/quotes  ·  /api/v1/insurance/policies
roles: [CUSTOMER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body (quote):
  shipmentId: uuid (required)
  sumInsured: number (required)
request_body (purchase):
  quoteId: uuid (required)
  paymentOrderId: uuid (from API-PAY-01)
validations:
  - quote: shipment belongs to caller, not yet insured
  - purchase: quote valid, payment verified
effects:
  - quote: call insurance adapter → return premium, terms
  - purchase: create InsurancePolicy, link to shipment, certificate added to documents (M17)
response_200: quote: { quoteId, premium, sumInsured, terms, validUntil } / purchase: { policyId, certificateFileId, serverTime }
errors: [ERR-VALIDATION, ERR-UPSTREAM-UNAVAILABLE]
requirements: [FR-27, FR-198]
```

---

## 5. Database Schema (DDL)

```sql
-- V68__claims_claims.sql
CREATE TABLE claims (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    shipment_id             uuid NOT NULL REFERENCES shipments(id),
    type                    varchar(20) NOT NULL,  -- DAMAGE, SHORTAGE, LOSS, DELAY
    amount_claimed          numeric(14,2) NOT NULL,
    status                  varchar(20) NOT NULL DEFAULT 'RAISED',
    decision                varchar(20),  -- APPROVED, PARTIAL, REJECTED
    settled_amount          numeric(14,2),
    insurer_ref             varchar(100),
    sla_due_at              timestamptz NOT NULL,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now(),
    created_by              uuid,
    updated_by              uuid
);
CREATE INDEX ix_claims_shipment ON claims(shipment_id);
CREATE INDEX ix_claims_status ON claims(status);
CREATE INDEX ix_claims_sla ON claims(sla_due_at) WHERE status NOT IN ('SETTLED', 'CLOSED');

-- V69__claims_claim_evidence.sql
CREATE TABLE claim_evidence (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    claim_id                uuid NOT NULL REFERENCES claims(id),
    source                  varchar(10) NOT NULL,  -- AUTO, CUSTOMER, OWNER
    ref_type                varchar(30),  -- TRIP_PHOTO, POD, INCIDENT, ROUTE, SENSOR
    ref_id                  uuid,
    file_id                 uuid REFERENCES files(id),
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_claim_evidence_claim ON claim_evidence(claim_id);

-- V70__claims_insurance_policies.sql
CREATE TABLE insurance_policies (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    shipment_id             uuid NOT NULL UNIQUE REFERENCES shipments(id),
    insurer                 varchar(100) NOT NULL,
    policy_no               varchar(100) NOT NULL,
    premium                 numeric(14,2) NOT NULL,
    sum_insured             numeric(14,2) NOT NULL,
    certificate_file_id     uuid REFERENCES files(id),
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_insurance_shipment ON insurance_policies(shipment_id);
```

---

## 6. Events

### EVT-34: ClaimRaised
```json
{
  "eventId": "uuid",
  "type": "ClaimRaised",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "claimId": "uuid",
    "shipmentId": "uuid",
    "type": "DAMAGE",
    "amountClaimed": 50000
  }
}
```
- Topic: `claim-events`
- Producer: M16
- Consumers: M14 (freeze escrow), M13 (N-26)

### EVT-35: ClaimDecided
```json
{
  "eventId": "uuid",
  "type": "ClaimDecided",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "claimId": "uuid",
    "decision": "APPROVED",
    "settledAmount": 45000,
    "settlementSource": "ESCROW"
  }
}
```
- Topic: `claim-events`
- Producer: M16
- Consumers: M14 (settlement), M13 (N-26), M19 (reliability)

---

## 7. Jobs

### JOB-11: ClaimSlaEscalationJob
- **Schedule**: Every 15 min
- **Action**: Find claims where `sla_due_at < now` and status NOT IN (SETTLED, CLOSED)
  - First response overdue (24h) → escalate to senior admin
  - Decision overdue (7d) → escalate to senior admin
  - Send notification N-26

---

## 8. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| CFG-12 | claim.window | 48 h | Global | Claim window |
| CFG-20 | claim.sla | first response 24h, decision 7d | Global | Claim SLA |

---

## 9. Error Codes

| Code | HTTP | When |
|------|------|------|
| ERR-CLM-WINDOW_CLOSED | 422 | Claim after window |
| ERR-CLM-DUPLICATE | 409 | Duplicate claim for same shipment+type |

---

## 10. Sequence Diagrams

### 10.1 Claim Flow
```mermaid
sequenceDiagram
    actor C as Customer
    participant API as ClaimController
    participant CR as ClaimRepository
    participant EC as EvidenceCollector
    participant KF as Kafka
    participant M14 as PaymentModule
    participant M13 as NotificationService
    
    C->>API: POST /claims {shipmentId, type: DAMAGE, amount}
    API->>CR: Check window, no duplicate
    API->>CR: Create Claim (RAISED)
    API->>EC: Auto-collect evidence (pickup photos, POD, incidents, route, sensors)
    API->>KF: EVT-34 ClaimRaised
    KF->>M14: Freeze escrow
    KF->>M13: N-26 to Owner
    
    Note over API: Owner responds
    O->>API: POST /claims/{id}/owner-response {response: DISPUTE, evidence}
    API->>CR: status=OWNER_RESPONSE
    
    Note over API: Admin decides
    A->>API: POST /admin/claims/{id}/decision {decision: APPROVED, source: ESCROW}
    API->>CR: status=DECIDED, settledAmount
    API->>KF: EVT-35 ClaimDecided
    KF->>M14: Unfreeze + settle from escrow
    KF->>M13: N-26 to Customer/Owner
```

---

## 11. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M16-01 | Raise claim (within window) | 200 + claimId, RAISED, escrow frozen |
| TC-M16-02 | Raise claim (window closed) | 422 ERR-CLM-WINDOW_CLOSED |
| TC-M16-03 | Raise duplicate claim | 409 ERR-CLM-DUPLICATE |
| TC-M16-04 | Get claims (customer) | 200 + own claims with evidence |
| TC-M16-05 | Get claims (owner) | 200 + claims on own shipments |
| TC-M16-06 | Owner response (accept) | 200 + OWNER_RESPONSE |
| TC-M16-07 | Owner response (dispute) | 200 + OWNER_RESPONSE |
| TC-M16-08 | Admin decision (approved) | 200 + DECIDED, escrow unfrozen, settled |
| TC-M16-09 | Admin decision (partial) | 200 + DECIDED, partial settlement |
| TC-M16-10 | Admin decision (rejected) | 200 + DECIDED, escrow unfrozen |
| TC-M16-11 | Insurance quote | 200 + quoteId, premium |
| TC-M16-12 | Insurance purchase | 200 + policyId, certificate |
| TC-M16-13 | JOB-11 SLA escalation | Escalation notifications sent |

---

## 12. Traceability

| Requirement | API | Table | Event | Job | Test |
|-------------|-----|-------|-------|-----|------|
| FR-27 | API-CLM-05 | T-insurance_policies | - | - | TC-M16-11, 12 |
| FR-184 | - | T-claim_evidence | - | - | - |
| FR-193 | API-TRP-12 | T-pods | - | - | - |
| FR-194 | API-CLM-01 | T-claims | EVT-34 | - | TC-M16-01, 02 |
| FR-195 | API-CLM-02, 03, 04 | T-claims | EVT-35 | - | TC-M16-04 to 10 |
| FR-196 | - | T-claim_evidence | - | - | TC-M16-01 |
| FR-197 | - | T-escrows | EVT-34 | - | TC-M16-01 |
| FR-198 | API-CLM-05 | T-insurance_policies | - | - | TC-M16-11, 12 |
| FR-199 | API-CLM-04 | T-insurance_policies | EVT-35 | - | - |
| FR-200 | - | T-claims.sla_due_at | - | JOB-11 | TC-M16-13 |