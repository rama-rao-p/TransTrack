# LLD: M19 Trust & Safety Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M19 |
| Module Name | Trust & Safety |
| Purpose | Badges, reliability scores, fraud rules, moderation, user reports, sanctions, restricted goods, selfie check |
| Requirements | FR-151 (sanction), FR-161 – FR-170, FR-144 (response metrics) |
| Web Screens | WS-OWN-17, WS-COM-07, WS-ADM-06, WS-ADM-17 |
| APIs | API-TRS-01 … API-TRS-06 |
| Tables | T-reliability_scores, T-badges, T-fraud_alerts, T-user_reports, T-moderation_queue, T-sanctions |
| Events | EVT-37 ReliabilityScoreChanged, EVT-38 UserSanctioned |
| Jobs | JOB-09 ReliabilityScoreJob |
| Config | CFG-22 |

---

## 2. Business Rules

### 2.1 Badges (FR-161)
KYC_VERIFIED, DOCS_VALID, TOP_RATED (rating ≥ 4.5 with ≥ 20 trips), RELIABLE_OWNER (score ≥ 80).

### 2.2 Owner Score (FR-162)
25% response rate + 15% (1 − expired-hold rate) + 20% (1 − cancel-after-accept rate) + 15% on-time pickup + 15% on-time delivery + 5% (1 − claim rate) + 5% rating. Recalculated on events + nightly (JOB-09).

### 2.3 Customer Score (FR-163)
Cancellations, no-shows, payment delays, disputes, rating.

### 2.4 Ranking/Visibility (FR-164)
Score < 50 → warning; < 30 → reduced ranking; < 15 → suspension review.

### 2.5 Fraud Rules (FR-165)
Duplicate phone/ID/bank/vehicle number; price outside min/max ×3; mock GPS; expired docs → T-fraud_alerts → WS-ADM-17.

### 2.6 Moderation (FR-166)
Owner's first listing + flagged listings → `PENDING_REVIEW`.

### 2.7 User Reports (FR-167)
Ticket with SLA.

### 2.8 Sanctions (FR-168)
WARN / SUSPEND(until) / BLOCK, with reason shown to user and audited.

### 2.9 Restricted Goods (FR-170)
Master list + mandatory declaration in M08.

### 2.10 Selfie Check (FR-169)
Face-match adapter score ≥ threshold, else admin alert.

---

## 3. Class Diagram

```
com.transtrack.core.trust/
├── api/
│   ├── TrustController.java
│   ├── AdminTrustController.java
│   ├── dto/
│   │   ├── TrustProfileResponse.java
│   │   ├── ReliabilityScoreResponse.java
│   │   ├── ReportRequest.java
│   │   ├── ReportResponse.java
│   │   ├── FraudAlertResponse.java
│   │   ├── SanctionRequest.java
│   │   └── SanctionResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── GetTrustProfileUseCase.java
│   ├── GetReliabilityScoreUseCase.java
│   ├── ReportUserUseCase.java
│   ├── ModerateListingUseCase.java
│   ├── InvestigateFraudUseCase.java
│   ├── ApplySanctionUseCase.java
│   └── RunSelfieCheckUseCase.java
├── domain/
│   ├── ReliabilityScore.java (Entity)
│   ├── Badge.java (Entity)
│   ├── BadgeType.java (Enum: KYC_VERIFIED, DOCS_VALID, TOP_RATED, RELIABLE_OWNER)
│   ├── FraudAlert.java (Entity)
│   ├── UserReport.java (Entity)
///   ├── ModerationQueue.java (Entity)
///   ├── Sanction.java (Entity)
///   ├── SanctionType.java (Enum: WARN, SUSPEND, BLOCK)
///   ├── TrustPolicy.java (Domain service)
///   ├── ReliabilityCalculator.java (Domain service)
///   ├── FraudDetector.java (Domain service)
///   └── SelfieCheckService.java
├── infrastructure/
│   ├── ReliabilityScoreRepository.java (JPA)
│   ├── BadgeRepository.java (JPA)
│   ├── FraudAlertRepository.java (JPA)
│   ├── UserReportRepository.java (JPA)
│   ├── ModerationQueueRepository.java (JPA)
│   ├── SanctionRepository.java (JPA)
│   └── FaceMatchAdapter.java (Resilience4j)
├── events/
│   ├── ReliabilityScoreChangedEvent.java
│   └── UserSanctionedEvent.java
├── jobs/
│   └── ReliabilityScoreJob.java
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-TRS-01: Public Trust Profile
```yaml
api_id: API-TRS-01
name: Get Public Badges & Score Band
method: GET
path: /api/v1/users/{userId}/trust
roles: [CUSTOMER, OWNER, DRIVER, BIZ_BOOKER, BIZ_ADMIN, ADMIN_OPS]
headers: { Authorization: Bearer <jwt> }
validations:
  - user exists
effects:
  - return badges and score band (not exact score for privacy)
response_200: { userId, badges: [...], scoreBand: "HIGH|MEDIUM|LOW|CRITICAL" }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-161]
```

### 4.2 API-TRS-02: My Reliability Score
```yaml
api_id: API-TRS-02
name: Get My Reliability Score Breakdown
method: GET
path: /api/v1/me/reliability
roles: [CUSTOMER, OWNER, DRIVER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt> }
validations:
  - user authenticated
effects:
  - return score with component breakdown, warnings
response_200: { userId, role, score, components: {responseRate, expiredHoldRate, cancelAfterAcceptRate, onTimePickup, onTimeDelivery, claimRate, rating}, warnings: [...], badges: [...] }
errors: []
requirements: [FR-162, FR-163]
```

### 4.3 API-TRS-03: Report User/Listing
```yaml
api_id: API-TRS-03
name: Report User or Listing
method: POST
path: /api/v1/reports
roles: [CUSTOMER, OWNER, DRIVER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  subjectType: enum [USER, LISTING]
  subjectId: uuid
  reason: string (from REPORT_REASON master data)
  details: string
  evidenceFiles: array of fileId
validations:
  - subject exists
  - reason valid
effects:
  - create UserReport with status=OPEN
  - notify admin (SLA)
response_200: { reportId, status: OPEN, slaDueAt, serverTime }
errors: [ERR-VALIDATION]
requirements: [FR-167]
```

### 4.4 API-TRS-04: Listing Moderation
```yaml
api_id: API-TRS-04
name: Admin Listing Moderation
method: GET/POST
path: /api/v1/admin/moderation  ·  /admin/moderation/{moderationId}/decision
roles: [ADMIN_OPS, ADMIN_SUPER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
query_params (GET):
  status: enum [PENDING_REVIEW, FLAGGED] (optional)
  page: int
  size: int
request_body (POST):
  action: enum [APPROVE, REJECT]
  rejectReason: string (if REJECT)
validations:
  - admin role
effects:
  - GET: return moderation queue
  - POST: update listing status, notify owner
response_200: GET: { items: [...] } / POST: { moderationId, action, serverTime }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-166]
```

### 4.5 API-TRS-05: Fraud Alerts
```yaml
api_id: API-TRS-05
name: Fraud Alerts & Investigation
method: GET/POST
path: /api/v1/admin/fraud-alerts  ·  /admin/fraud-alerts/{alertId}/action
roles: [ADMIN_OPS, ADMIN_SUPER, ADMIN_FINANCE]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
query_params (GET):
  status: enum [OPEN, INVESTIGATING, RESOLVED, FALSE_POSITIVE] (optional)
  page: int
  size: int
request_body (POST):
  action: enum [INVESTIGATE, MARK_FALSE_POSITIVE, ESCALATE]
  notes: string
validations:
  - admin role
effects:
  - GET: return fraud alerts
  - POST: update alert status, take action
response_200: GET: { alerts: [...] } / POST: { alertId, action, serverTime }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-165]
```

### 4.6 API-TRS-06: Apply Sanction
```yaml
api_id: API-TRS-06
name: Warn/Suspend/Block User
method: POST
path: /api/v1/admin/users/{userId}/sanctions
roles: [ADMIN_SUPER, ADMIN_OPS]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  type: enum [WARN, SUSPEND, BLOCK]
  until: timestamptz (required for SUSPEND)
  reason: string (required)
  vehicleId: uuid (optional, for vehicle-specific)
validations:
  - admin role
  - SUSPEND requires until date
effects:
  - create Sanction record
  - if SUSPEND/BLOCK: update user status, revoke tokens
  - publish EVT-38
  - notify user (N-28)
response_200: { sanctionId, type, until, serverTime }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED, ERR-VALIDATION]
requirements: [FR-151, FR-168]
```

---

## 5. Database Schema (DDL)

```sql
-- V77__trust_reliability_scores.sql
CREATE TABLE reliability_scores (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             uuid NOT NULL REFERENCES users(id),
    role                varchar(20) NOT NULL,
    score               integer NOT NULL,  -- 0-100
    components_json     jsonb NOT NULL,
    computed_at         timestamptz NOT NULL DEFAULT now(),
    version             integer NOT NULL DEFAULT 0
);
CREATE INDEX ix_reliability_user ON reliability_scores(user_id, role);

-- V78__trust_badges.sql
CREATE TABLE badges (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             uuid NOT NULL REFERENCES users(id),
    badge               varchar(30) NOT NULL,
    since               timestamptz NOT NULL DEFAULT now(),
    version             integer NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX ux_badges_user_badge ON badges(user_id, badge);
CREATE INDEX ix_badges_user ON badges(user_id);

-- V79__trust_fraud_alerts.sql
CREATE TABLE fraud_alerts (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    rule                varchar(50) NOT NULL,
    subject_type        varchar(20) NOT NULL,
    subject_id          uuid NOT NULL,
    details_json        jsonb NOT NULL,
    status              varchar(20) NOT NULL DEFAULT 'OPEN',  -- OPEN, INVESTIGATING, RESOLVED, FALSE_POSITIVE
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_fraud_alerts_subject ON fraud_alerts(subject_type, subject_id);
CREATE INDEX ix_fraud_alerts_status ON fraud_alerts(status);

-- V80__trust_user_reports.sql
CREATE TABLE user_reports (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    reporter_id         uuid NOT NULL REFERENCES users(id),
    subject_type        varchar(20) NOT NULL,
    subject_id          uuid NOT NULL,
    reason              varchar(50) NOT NULL,
    details             text,
    status              varchar(20) NOT NULL DEFAULT 'OPEN',  -- OPEN, IN_PROGRESS, RESOLVED
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_user_reports_subject ON user_reports(subject_type, subject_id);
CREATE INDEX ix_user_reports_reporter ON user_reports(reporter_id);

-- V81__trust_moderation_queue.sql
CREATE TABLE moderation_queue (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id          uuid NOT NULL REFERENCES listings(id),
    reason              varchar(100) NOT NULL,
    status              varchar(20) NOT NULL DEFAULT 'PENDING_REVIEW',  -- PENDING_REVIEW, APPROVED, REJECTED
    decided_by          uuid REFERENCES users(id),
    decided_at          timestamptz,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_moderation_listing ON moderation_queue(listing_id);

-- V82__trust_sanctions.sql
CREATE TABLE sanctions (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id             uuid REFERENCES users(id),
    vehicle_id          uuid REFERENCES vehicles(id),
    type                varchar(20) NOT NULL,  -- WARN, SUSPEND, BLOCK
    until               timestamptz,
    reason              text NOT NULL,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_sanctions_user ON sanctions(user_id);
CREATE INDEX ix_sanctions_vehicle ON sanctions(vehicle_id);
CREATE INDEX ix_sanctions_active ON sanctions(until) WHERE type IN ('SUSPEND', 'BLOCK');
```

---

## 6. Events

### EVT-37: ReliabilityScoreChanged
```json
{
  "eventId": "uuid",
  "type": "ReliabilityScoreChanged",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "userId": "uuid",
    "role": "OWNER",
    "score": 85,
    "previousScore": 88
  }
}
```
- Topic: `trust-events`
- Producer: M19
- Consumers: M06 (ranking), M13 (notifications)

### EVT-38: UserSanctioned
```json
{
  "eventId": "uuid",
  "type": "UserSanctioned",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "userId": "uuid",
    "type": "SUSPEND",
    "until": "2026-12-14T10:30:00Z",
    "reason": "Repeat cancellations"
  }
}
```
- Topic: `trust-events`
- Producer: M19
- Consumers: M01 (revoke tokens), M06 (pause listings), M13 (N-28)

---

## 7. Jobs

### JOB-09: ReliabilityScoreJob
- **Schedule**: Nightly 02:00
- **Action**: Recalculate all reliability scores, update badges, publish EVT-37 for changed scores

---

## 8. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| CFG-22 | trust.cancellation-warning | 3 in 7d → warn, 5 in 7d → 7d suspension | Global | Repeat cancellation threshold |

---

## 9. Reliability Score Calculation

```java
// ReliabilityCalculator.calculate(ownerId)
public ReliabilityScore calculate(UUID ownerId) {
    // Fetch metrics from various modules
    Metrics m = fetchMetrics(ownerId);
    
    double responseRate = m.requestsResponded / m.totalRequests;  // 25%
    double holdExpiryRate = m.holdsExpired / m.totalHolds;        // 15%
    double cancelAfterAcceptRate = m.cancelsAfterAccept / m.acceptedRequests;  // 20%
    double onTimePickup = m.onTimePickups / m.totalPickups;       // 15%
    double onTimeDelivery = m.onTimeDeliveries / m.totalDeliveries; // 15%
    double claimRate = m.claims / m.totalDeliveries;              // 5%
    double avgRating = m.avgRating / 5.0;                         // 5%
    
    int score = (int) Math.round(
        25 * responseRate +
        15 * (1 - holdExpiryRate) +
        20 * (1 - cancelAfterAcceptRate) +
        15 * onTimePickup +
        15 * onTimeDelivery +
        5 * (1 - claimRate) +
        5 * avgRating
    ) * 100;
    
    return ReliabilityScore.builder()
        .score(Math.max(0, Math.min(100, score)))
        .components(m)
        .build();
}
```

---

## 10. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M19-01 | Get public trust profile | 200 + badges, scoreBand |
| TC-M19-02 | Get my reliability score | 200 + breakdown, warnings |
| TC-M19-03 | Report user/listing | 200 + reportId, OPEN |
| TC-M19-04 | Moderate listing (approve) | 200 + listing ACTIVE |
| TC-M19-05 | Moderate listing (reject) | 200 + listing REJECTED |
| TC-M19-06 | Fraud alert investigation | 200 + status updated |
| TC-M19-07 | Apply sanction (WARN) | 200 + sanction, N-28 |
| TC-M19-08 | Apply sanction (SUSPEND) | 200 + user status=SUSPENDED, tokens revoked |
| TC-M19-09 | Apply sanction (BLOCK) | 200 + user status=BLOCKED |
| TC-M19-10 | JOB-09 recalculates scores | Scores updated, EVT-37 for changes |
| TC-M19-11 | Score < 50 → warning | Warning badge |
| TC-M19-12 | Score < 30 → reduced ranking | Listing ranking reduced |
| TC-M19-13 | Score < 15 → suspension review | Admin alert |
| TC-M19-14 | Duplicate vehicle detection | Fraud alert created |
| TC-M19-15 | Mock GPS detection | Fraud alert created |
| TC-M19-16 | Selfie check (match) | 200 + match=true |
| TC-M19-17 | Selfie check (fail) | 200 + match=false, admin alert |

---

## 11. Traceability

| Requirement | API | Table | Event | Job | Test |
|-------------|-----|-------|-------|-----|------|
| FR-151 | API-TRS-06 | T-sanctions | EVT-38 | - | TC-M19-07 to 09 |
| FR-161 | API-TRS-01 | T-badges | EVT-37 | JOB-09 | TC-M19-01 |
| FR-162 | API-TRS-02 | T-reliability_scores | EVT-37 | JOB-09 | TC-M19-02, 10 |
| FR-163 | API-TRS-02 | T-reliability_scores | - | - | TC-M19-02 |
| FR-164 | - | - | EVT-37 | - | TC-M19-11 to 13 |
| FR-165 | API-TRS-05 | T-fraud_alerts | - | - | TC-M19-14, 15 |
| FR-166 | API-TRS-04 | T-moderation_queue | - | - | TC-M19-04, 05 |
| FR-167 | API-TRS-03 | T-user_reports | - | - | TC-M19-03 |
| FR-168 | API-TRS-06 | T-sanctions | EVT-38 | - | TC-M19-07 to 09 |
| FR-169 | - | - | - | - | TC-M19-16, 17 |
| FR-170 | - | T-master_data | - | - | - |
| FR-144 | API-RPT-02 | - | - | - | - |