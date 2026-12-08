# LLD: M09 Return Load (Core Purpose 2) Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M09 |
| Module Name | Return Load |
| Purpose | After delivery, offer the vehicle for the next pickup at the destination; pre-announce; chain trips |
| Requirements | FR-114 – FR-119, FR-128 – FR-131, FR-134, FR-174 |
| Web Screens | WS-OWN-10, WS-OWN-20 (auto-list setting), WS-OWN-09 (suggestions) |
| APIs | API-TRP-13, API-LST-01 (type RETURN_LOAD), API-PRC-04 |
| Tables | T-listings (listing_type=RETURN_LOAD, source_trip_id), T-owner_settings, T-trips |
| Events | Consumes EVT-20 TripDelivered; publishes EVT-05 ListingPublished |
| Jobs | JOB-05 ReturnLoadPromptReminderJob, JOB-26 PreAnnounceVisibilityJob |
| Config | CFG-16, CFG-17, CFG-18 |

---

## 2. Business Rules

### 2.1 Post-Delivery Prompt (FR-114)
On EVT-20 (POD done):
- If owner has **auto-list = ON** (FR-118) → create ACTIVE RETURN_LOAD listing immediately, copied from source trip's listing
- Else → send N-10 "Vehicle free at <city>. Available for next pickup?" and schedule JOB-05 (+30 min reminder N-11)

### 2.2 Owner Answer (API-TRP-13)
- `YES` → create RETURN_LOAD listing in DRAFT pre-filled (location = drop point, time = now, materials/qty/price copied). Owner edits and publishes.
- `NO` → vehicle `INACTIVE/RETURNING`, not searchable
- `LATER` → keep prompt open

### 2.3 Pre-Announce (FR-119)
- Owner can create RETURN_LOAD listing with `available_from = trip ETA` before delivery
- JOB-26 sets it visible when ETA ≤ CFG-17 (6 h)

### 2.4 Pickup Requests on Return-Load Listings
- Use M08 exactly the same way (Accept / Reject / Will Be Back Soon)

### 2.5 Expiry & Chaining
- Wait-until passed and nothing accepted → listing EXPIRED (JOB-04) + N-12 with extend/return-empty options
- **Chaining** (FR-130): every delivered trip triggers rule 1 again

### 2.6 Reports (FR-131)
- `% trips with return load`, `empty km saved`, extra earnings

---

## 3. Class Diagram

```
com.transtrack.core.returnload/
├── api/
│   ├── ReturnLoadController.java
│   ├── dto/
│   │   ├── ReturnLoadPromptResponse.java
│   │   ├── ReturnLoadAnswerRequest.java
│   │   ├── PreAnnounceListingRequest.java
│   │   └── ReturnLoadSuggestionsResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── HandleDeliveryEventUseCase.java
│   ├── AnswerReturnLoadPromptUseCase.java
│   ├── CreatePreAnnounceListingUseCase.java
│   ├── GetReturnLoadSuggestionsUseCase.java
│   └── ManageAutoListSettingUseCase.java
├── domain/
│   ├── ReturnLoadPrompt.java (Entity/Value Object)
│   ├── PromptAnswer.java (Enum: YES, NO, LATER)
│   ├── ReturnLoadPolicy.java (Domain service)
│   └── PreAnnounceVisibilityPolicy.java
├── infrastructure/
│   ├── OwnerSettingsRepository.java (JPA)
│   ├── TripRepository.java (JPA)
│   └── ListingRepository.java (JPA - from M06)
├── events/
│   └── ReturnLoadPromptSentEvent.java
├── jobs/
│   ├── ReturnLoadPromptReminderJob.java
│   └── PreAnnounceVisibilityJob.java
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-TRP-13: Owner Answers Return-Load Prompt
```yaml
api_id: API-TRP-13
name: Answer Return-Load Prompt
method: POST
path: /api/v1/trips/{tripId}/return-load
roles: [OWNER, DRIVER] (if owner allows driver to answer)
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  answer: enum [YES, NO, LATER]
  // If YES, the following are editable pre-fill values:
  materials: array of string (optional)
  loadType: enum [FTL, PTL] (optional)
  capacityKg: integer (optional)
  capacityM3: number (optional)
  priceModel: enum [PER_TRIP, PER_TON, PER_KM, PER_PACKAGE] (optional)
  priceAmount: number (optional)
  negotiable: boolean (optional)
  includesLoading: boolean (optional)
  includesToll: boolean (optional)
  includesTax: boolean (optional)
  pickupRadiusKm: integer (optional, default CFG-16)
  waitUntil: timestamptz (optional)
  preferredDirection: string (optional)
  anyDestination: boolean (optional)
validations:
  - trip belongs to caller's vehicle (or caller is driver with permission)
  - trip status = DELIVERED
  - prompt not already answered
effects:
  - store answer on trip
  - YES: create RETURN_LOAD listing (DRAFT) via M06 API-LST-01, return listingId
  - NO: vehicle status=INACTIVE/RETURNING
  - LATER: keep prompt open, cancel JOB-05
  - publish ReturnLoadPromptSentEvent
response_200: { tripId, answer, listingId?, serverTime }
errors: [ERR-VALIDATION, ERR-ACCESS-NOT_OWNER, ERR-TRP-INVALID_STATE]
requirements: [FR-114, FR-115, FR-116, FR-117]
```

### 4.2 API-PRC-04: Return-Load Suggestions
```yaml
api_id: API-PRC-04
name: Get Return-Load Suggestions
method: GET
path: /api/v1/demand/return-load-suggestions
roles: [OWNER]
headers: { Authorization: Bearer <jwt> }
query_params:
  tripId: uuid (required)
validations:
  - trip belongs to caller, status IN (IN_TRANSIT, ARRIVED_AT_DROP, DELIVERED)
effects:
  - find OPEN loads near trip's drop point going towards owner's home base
  - return with match score
response_200: { suggestions: [{ loadId, material, qty, from, to, matchScore, distanceFromDrop, directionMatch }] }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-174]
```

---

## 5. Database Schema (DDL)

```sql
-- V33__returnload_owner_settings.sql
CREATE TABLE owner_settings (
    id                          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id                    uuid NOT NULL UNIQUE REFERENCES users(id),
    auto_list_return_load       boolean NOT NULL DEFAULT false,
    default_radius_km           integer NOT NULL DEFAULT 25,
    payout_frequency            varchar(20) NOT NULL DEFAULT 'WEEKLY',  -- DAILY, WEEKLY
    home_base_point             geography(Point, 4326),
    driver_may_answer_return_load boolean NOT NULL DEFAULT false,
    version                     integer NOT NULL DEFAULT 0,
    created_at                  timestamptz NOT NULL DEFAULT now(),
    updated_at                  timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_owner_settings_owner ON owner_settings(owner_id);

-- T-listings already has:
-- listing_type: REGULAR | RETURN_LOAD
-- source_trip_id: uuid REFERENCES trips(id)
-- (from M06 schema)
```

---

## 6. Events

### ReturnLoadPromptSentEvent
```json
{
  "eventId": "uuid",
  "type": "ReturnLoadPromptSent",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "tripId": "uuid",
    "vehicleId": "uuid",
    "ownerId": "uuid",
    "dropCity": "Chennai",
    "answer": "PENDING"
  }
}
```
- Topic: `returnload-events`
- Producer: M09
- Consumers: M13 (N-10), M18 (suggestions)

---

## 7. Jobs

### JOB-05: ReturnLoadPromptReminderJob
- **Trigger**: One-shot at delivery + 30 min (CFG-18)
- **Action**: If prompt still unanswered → send N-11 reminder to owner

### JOB-26: PreAnnounceVisibilityJob
- **Schedule**: Every 5 min
- **Action**: Find RETURN_LOAD listings with `available_from > now` and `available_from - now <= CFG-17 (6h)` and status=DRAFT/PENDING_REVIEW → set visible (status=ACTIVE), publish EVT-05

---

## 8. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| CFG-16 | return-load.pickup-radius-km | 25 km | Global | Pickup radius for return loads |
| CFG-17 | return-load.preannounce-eta | 6 h | Global | Pre-announce visibility threshold |
| CFG-18 | return-load.prompt-reminder | 30 min | Global | Prompt reminder delay |

---

## 9. Sequence Diagrams

### 9.1 Post-Delivery Return Load Flow
```mermaid
sequenceDiagram
    participant M10 as TripModule
    participant KF as Kafka
    participant M09 as ReturnLoadModule
    participant M13 as NotificationService
    participant O as Owner
    participant M06 as ListingModule
    
    M10->>KF: EVT-20 TripDelivered (tripId, dropCity)
    KF->>M09: Consume
    M09->>M09: Check owner_settings.auto_list_return_load
    alt auto_list = true
        M09->>M06: Create RETURN_LOAD listing (ACTIVE, pre-filled)
        M06->>KF: EVT-05 ListingPublished
        M09->>M13: N-10 "Listed for return load"
    else auto_list = false
        M09->>M13: N-10 "Vehicle free at {city}. Available?" (Yes/No/Later)
        M09->>Quartz: Schedule JOB-05 (+30 min)
    end
    
    O->>M09: POST /trips/{tripId}/return-load {answer: YES, ...edits}
    M09->>M06: Create RETURN_LOAD listing (DRAFT with edits)
    M09->>M13: N-10 "Listing created, publish when ready"
```

### 9.2 Pre-Announce Flow
```mermaid
sequenceDiagram
    actor O as Owner
    participant M09 as ReturnLoadModule
    participant M06 as ListingModule
    participant JOB26 as PreAnnounceVisibilityJob
    participant KF as Kafka
    
    O->>M09: Create pre-announce listing {availableFrom: tripETA, ...}
    M09->>M06: Create listing (DRAFT, available_from=ETA)
    Note over JOB26: Every 5 min
    JOB26->>M06: Find pre-announce listings with ETA <= 6h
    JOB26->>M06: Update status=ACTIVE
    M06->>KF: EVT-05 ListingPublished
```

---

## 10. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M09-01 | Trip delivered, auto-list ON | RETURN_LOAD listing created ACTIVE, N-10 sent |
| TC-M09-02 | Trip delivered, auto-list OFF | N-10 sent with Yes/No/Later, JOB-05 scheduled |
| TC-M09-03 | Owner answers YES | RETURN_LOAD listing created DRAFT, editable |
| TC-M09-04 | Owner answers NO | Vehicle status=INACTIVE/RETURNING |
| TC-M09-05 | Owner answers LATER | Prompt stays open, JOB-05 cancelled |
| TC-M09-06 | Pre-announce listing | Created DRAFT, JOB-26 activates at ETA<=6h |
| TC-M09-07 | Return-load pickup request (M08) | Same Accept/Reject/Hold flow |
| TC-M09-08 | Wait-until expires, no accepts | Listing EXPIRED, N-12 with extend/return-empty |
| TC-M09-09 | Chained trip (return trip delivered) | Prompt triggers again |
| TC-M09-10 | Return-load suggestions (API-PRC-04) | Loads near destination towards home base |

---

## 11. Traceability

| Requirement | API | Table | Event | Job | Test |
|-------------|-----|-------|-------|-----|------|
| FR-114 | API-TRP-13 | T-trips | EVT-20 (consume) | - | TC-M09-01, 02 |
| FR-115 | API-TRP-13 | T-trips | - | - | TC-M09-03 to 05 |
| FR-116 | API-TRP-13, API-LST-01 | T-listings | EVT-05 | - | TC-M09-03 |
| FR-117 | API-TRP-13 | T-listings | - | - | TC-M09-03 |
| FR-118 | API-USR-02 | T-owner_settings | - | - | TC-M09-01 |
| FR-119 | API-LST-01 | T-listings | EVT-05 | JOB-26 | TC-M09-06 |
| FR-120 | API-LST-06 | T-listings | - | - | - |
| FR-124 | API-REQ-04,05,06 | - | - | - | TC-M09-07 |
| FR-125 | API-REQ-02 | - | - | - | - |
| FR-126 | API-REQ-04 | - | EVT-15 | - | - |
| FR-127 | - | - | EVT-13 | JOB-02,03 | - |
| FR-128 | API-REQ-04 | - | EVT-11 | - | - |
| FR-129 | API-LST-09 | T-listings | EVT-06 | JOB-04 | TC-M09-08 |
| FR-130 | API-TRP-13 | T-trips | EVT-20 | - | TC-M09-09 |
| FR-131 | API-RPT-02 | - | - | - | - |
| FR-134 | - | - | - | JOB-05 | TC-M09-02 |
| FR-174 | API-PRC-04 | - | - | - | TC-M09-10 |