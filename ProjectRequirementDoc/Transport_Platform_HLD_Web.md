# TransTrack: Web Application High-Level Design (HLD-Web)

### Spring Boot + Java + Maven (Backend for all channels + Web Portals)

| Item | Detail |
|------|--------|
| Document | HLD-Web: High-Level Design for the Web Application and the shared backend |
| Product | **TransTrack**: Vehicle Availability Marketplace, Return Load & Live Goods Tracking |
| Parent documents | [Transport_Platform_Requirements.md](./Transport_Platform_Requirements.md) (PRS v1.4) · [Transport_Platform_HLD.md](./Transport_Platform_HLD.md) (Master HLD) |
| Companion document | [Transport_Platform_HLD_App.md](./Transport_Platform_HLD_App.md) (HLD-App: Flutter mobile apps) |
| Version | 1.0 (Draft) |
| Date | 07-Dec-2026 |
| Audience | Java/Spring developers, React developers, QA, DevOps, LLD authors |

> 📝 **Easy note: what this document is**
> The **backend (Spring Boot)** serves **both** the web portals **and** the mobile apps. That is why **every API, database table, event, scheduled job, configuration value and error code is defined here, once.**
> The App HLD only refers to these IDs (for example `API-REQ-06`), so the two teams always use the same contract.

---

## Table of Contents

0. [How to Use This Document to Prepare the LLD](#0-how-to-use-this-document-to-prepare-the-lld)
1. [Scope](#1-scope)
2. [Users, Roles & Permissions](#2-users-roles--permissions)
3. [Web Architecture](#3-web-architecture)
4. [Technology Stack (Web & Backend)](#4-technology-stack-web--backend)
5. [Module Designs (M01 – M25)](#5-module-designs-m01--m25)
6. [Web Screen Catalogue](#6-web-screen-catalogue)
7. [API Catalogue (shared by Web & App)](#7-api-catalogue-shared-by-web--app)
8. [Data Model: Table Catalogue](#8-data-model-table-catalogue)
9. [Status & Enum Catalogue](#9-status--enum-catalogue)
10. [Event Catalogue (Kafka)](#10-event-catalogue-kafka)
11. [Scheduled Job Catalogue (Quartz)](#11-scheduled-job-catalogue-quartz)
12. [Configuration Parameter Catalogue](#12-configuration-parameter-catalogue)
13. [Error Code Catalogue](#13-error-code-catalogue)
14. [Notification Catalogue](#14-notification-catalogue)
15. [Security Design (Web & Backend)](#15-security-design-web--backend)
16. [Acceptance Criteria Mapping](#16-acceptance-criteria-mapping)
17. [Full Requirement Traceability (every requirement)](#17-full-requirement-traceability-every-requirement)
18. [LLD Checklist & Templates](#18-lld-checklist--templates)

---

## 0. How to Use This Document to Prepare the LLD

> 📝 **Easy note:** HLD = **what** we build and **where** it lives. LLD = **exactly how** to code it (classes, methods, SQL, JSON).
> Every requirement in the PRS has a row in **§17**. Each row tells you the **module**, **screens**, **APIs**, **tables** and a **design note**. To write the LLD for a requirement, follow the row.

**Step-by-step for an LLD author:**

| Step | Do this | Where in this document |
|------|---------|------------------------|
| 1 | Pick a module (e.g., **M08 Booking Request & Owner Response**) | §5 |
| 2 | List all requirements of that module | §5 "Requirements covered" + §17 |
| 3 | Design classes: `Controller → Service → Domain → Repository`, plus `EventPublisher`, `Job`, `Adapter` | §3.3 package template |
| 4 | Write the **API spec** (request/response JSON, validation, errors) for each API ID | §7 + §13 |
| 5 | Write the **DDL** (columns, types, constraints, indexes) for each table | §8 |
| 6 | Draw the **state machine** and **sequence diagrams** | §9 + Master HLD §10 |
| 7 | Define the **events**, **jobs**, **config keys** and **notifications** used | §10, §11, §12, §14 |
| 8 | Design the **web screens** (wireframe, fields, validations, API calls) | §6 |
| 9 | Write **unit/integration test cases** per acceptance criteria | §16 + §18 |

**ID conventions used in all documents:**

| Prefix | Meaning | Example |
|--------|---------|---------|
| `FR-`, `NFR-`, `LC-`, `AC-` | Requirement IDs from the PRS | FR-136 |
| `A#`, `W#`, `C#` | App-only / Web-only / Common feature IDs from PRS §6 | A15, W4, C10 |
| `CP-#` | Cancellation policy rule (PRS §7.17) | CP-4 |
| `M##` | Backend module (this document) | M08 |
| `WS-xxx-##` | **Web screen** | WS-OWN-08 |
| `MS-xxx-##` | **Mobile screen** (defined in HLD-App) | MS-DRV-06 |
| `API-xxx-##` | API endpoint | API-REQ-06 |
| `T-xxx` | Database table | T-booking_requests |
| `EVT-##` | Kafka event | EVT-12 |
| `JOB-##` | Scheduled job | JOB-02 |
| `CFG-##` | Configuration parameter | CFG-02 |
| `ERR-xxx` | Error code | ERR-REQ-HOLD_USED |
| `N-##` | Notification type | N-05 |

---

## 1. Scope

### 1.1 What Is in the Web Application

| Part | Users | Delivered as |
|------|-------|--------------|
| **Vehicle Owner Portal** (`/owner`) | Vehicle owners, fleet owners | React SPA |
| **Customer Portal** (`/customer`) | Goods owners (individuals & small businesses) | React SPA |
| **Business Portal** (`/business`) | Corporate customers (admin, booker, approver, finance, viewer) | React SPA (same app, role-based) |
| **Admin Portal** (`/admin`) | Super Admin, Ops, Finance, Support | React SPA |
| **Public pages** (`/track/{token}`, `/verify/{code}`) | Consignee, checkpoint officers, anyone with a link | Thymeleaf (server-rendered) |
| **Backend services** | All web **and** mobile clients | Spring Boot: Core Service, Tracking Service, Notification Service, Gateway |

### 1.2 Channel Split (from PRS §6)
- **Web-only features**: W1 – W20 → fully designed here.
- **Common features**: C1 – C30 → web screens designed here; app screens in HLD-App; **same APIs**.
- **App-only features**: A1 – A22 → app screens in HLD-App; the **server-side APIs, tables and rules are designed here** (e.g., GPS ingest, POD upload).

---

## 2. Users, Roles & Permissions

### 2.1 Roles

| Role code | Who | Portal / App |
|-----------|-----|--------------|
| `CUSTOMER` | Individual goods owner | Customer Portal, Customer App |
| `BIZ_ADMIN` · `BIZ_BOOKER` · `BIZ_APPROVER` · `BIZ_FINANCE` · `BIZ_VIEWER` | Business customer users (FR-208) | Business Portal, Customer App |
| `OWNER` | Vehicle owner / fleet owner | Owner Portal, Owner App |
| `DRIVER` | Driver | Driver App only |
| `ADMIN_SUPER` · `ADMIN_OPS` · `ADMIN_FINANCE` · `ADMIN_SUPPORT` | Platform staff (FR-84) | Admin Portal |
| `PUBLIC` | No login: consignee, verifier | Public pages |
| `PARTNER_API` | Business ERP system using an API key (FR-213) | Partner API |

> 📝 **Easy note:** one person can have more than one role (e.g., an owner who also drives). The JWT carries a list of roles, and the UI shows a **role switcher**.

### 2.2 Permission Matrix (high level)

| Capability | CUSTOMER | BIZ_* | OWNER | DRIVER | ADMIN_OPS | ADMIN_FIN | ADMIN_SUP | ADMIN_SUPER |
|-----------|:-------:|:-----:|:-----:|:------:|:---------:|:---------:|:---------:|:-----------:|
| Search listings / send requests | ✅ | ✅ Booker | — | — | view | — | view | ✅ |
| Create listings / respond to requests | — | — | ✅ | — | view | — | view | ✅ |
| Execute trip (OTP, POD, GPS) | — | — | (if also driver) | ✅ | — | — | — | — |
| Track own shipments / fleet | ✅ own | ✅ company | ✅ own fleet | ✅ own trip | ✅ all | — | ✅ all | ✅ |
| Payments & escrow (own) | ✅ | ✅ Finance | ✅ earnings | — | view | ✅ all | view | ✅ |
| Approve bookings | — | ✅ Approver | — | — | — | — | — | — |
| KYC review, moderation, sanctions | — | — | — | — | ✅ | — | ✅ (view) | ✅ |
| Configuration (pricing, policy, timers) | — | — | — | — | — | ✅ pricing/commission | — | ✅ |
| Payouts, reconciliation, waivers | — | — | — | — | — | ✅ | — | ✅ |
| Claims decision | — | — | respond | — | ✅ | ✅ (settle) | ✅ (review) | ✅ |
| Audit log, roles | — | — | — | — | — | — | — | ✅ |

**Ownership rule (prevents IDOR):** every query is filtered by the caller's `userId` / `companyId` / `ownerId`, unless the caller has an admin role. The LLD must add an ownership check in each service method (`AccessGuard.assertOwner(...)`).

---

## 3. Web Architecture

### 3.1 Components

```mermaid
flowchart LR
    subgraph Browser
        SPA["React SPA - Owner / Customer / Business / Admin"]
        PUBP["Public pages - Thymeleaf"]
    end
    SPA -- "REST + JWT" --> GW["Spring Cloud Gateway"]
    SPA -- "WebSocket STOMP" --> GW
    PUBP --> CORE
    GW --> CORE["Core Service - Spring Modulith M01-M25"]
    GW --> TRK["Tracking Service - M11"]
    CORE -- "outbox → Kafka" --> KF{{Kafka}}
    TRK --> KF
    KF --> NOTI["Notification Service - M13"]
    CORE --> PG[(PostgreSQL + PostGIS)]
    TRK --> TS[(TimescaleDB)]
    CORE & TRK --> RD[(Redis)]
    CORE --> S3[(S3)]
```

### 3.2 Request Flow (typical)
1. The browser calls `https://api.transtrack.in/api/v1/...` with a JWT.
2. **Gateway**: checks the JWT signature, applies the rate limit, adds `X-Correlation-Id`, and routes to the service.
3. **Controller**: validates the DTO (`@Valid`) and maps it to a command (MapStruct).
4. **Service**: checks ownership and permissions, runs business rules **in one DB transaction**, and writes **outbox events** in the same transaction.
5. **Outbox relay**: publishes events to Kafka → the Notification Service and other modules react.
6. The response is returned as JSON, or **RFC 7807 Problem Details** on error.

### 3.3 Package Template (use the same template for every module)

```
com.transtrack.core.<module>/
├── api/            ← @RestController, request/response DTOs, OpenAPI annotations
├── application/    ← @Service use-cases (one class per use case is OK: AcceptRequestUseCase)
├── domain/         ← Entities, value objects, enums, state machine, domain rules (no Spring imports)
├── infrastructure/ ← JPA repositories, external adapters (Razorpay, Maps…), Kafka publishers
├── events/         ← Event classes published by this module (Spring Modulith @Externalized)
├── jobs/           ← Quartz jobs owned by this module
└── package-info.java  ← @ApplicationModule (allowed dependencies)
```

> 📝 **Easy note:** modules **must not** call each other's repositories. They call another module's **public service interface** or **listen to its events**. Spring Modulith tests fail the build if this rule is broken.

### 3.4 Cross-Cutting Design

| Concern | Design |
|---------|--------|
| Validation | Jakarta Bean Validation on DTOs + domain checks in services |
| Errors | `@RestControllerAdvice` → RFC 7807 `application/problem+json` with `code` (see §13) and a localized `message` |
| i18n | `messages_{lang}.properties` for API messages; `Accept-Language` header; React i18next for UI (NFR-14, FR-07) |
| Time | All timestamps are stored in **UTC** (`timestamptz`) and shown in the user's time zone; only server time is used for timers |
| Money | `BigDecimal` + currency code; stored as `numeric(14,2)`; taxes as separate lines (FR-31) |
| Units | Weight in kg, volume in m³, distance in metres stored; converted in the UI (NFR-14) |
| Idempotency | `Idempotency-Key` header stored in `T-idempotency_keys` (24 h) for POST on payments, request actions, POD, pings |
| Concurrency | `@Version` optimistic locking + `SELECT … FOR UPDATE` on critical rows (request, listing, escrow) |
| Audit | `@Audited` aspect writes `T-audit_logs` for admin actions and sensitive reads (FR-85, LC-06) |
| Outbox | `T-outbox_events` is written in the same transaction; a relay publishes to Kafka (no lost events) |
| Files | Upload via **pre-signed S3 URLs** (`API-FILE-01`); the backend stores only metadata in `T-files` |
| Caching | Redis: master data (1 h), config (5 min), latest location (live), search results (30 s) |
| Feature flags | FF4J/Unleash: enable Phase 2/3 features per city |

---

## 4. Technology Stack (Web & Backend)

| Layer | Technology | Version policy |
|-------|-----------|----------------|
| Language / runtime | Java (virtual threads on) | **21 LTS** (or latest LTS at start) |
| Framework | Spring Boot, Spring Modulith, Spring Security, Spring Data JPA, Spring Kafka, Spring WebSocket | Spring Boot **3.x** latest stable |
| Build | **Maven** multi-module, `frontend-maven-plugin`, Jib, JaCoCo, Checkstyle, SpotBugs | Maven 3.9+ |
| DB | PostgreSQL + PostGIS + TimescaleDB; Flyway | PG 16 |
| Cache | Redis | 7.x |
| Messaging | Apache Kafka (AWS MSK) | 3.x |
| Scheduler | Quartz (clustered JDBC) | 2.3+ |
| API docs | springdoc-openapi (OpenAPI 3.1) | latest |
| PDF / Excel | Thymeleaf + Flying Saucer/OpenPDF; Apache POI | latest |
| Resilience | Resilience4j | latest |
| Web UI | React 18 + TypeScript + Vite, MUI, React Query, React Router, i18next, STOMP.js, Google Maps JS API, Recharts | latest stable |
| Web UI testing | Vitest + React Testing Library; Playwright + Cucumber (E2E) | latest |
| Backend testing | JUnit 5, Mockito, AssertJ, Testcontainers, RestAssured, Spring Cloud Contract, Gatling | latest |

## 5. Module Designs (M01 – M25)

> 📝 **Easy note:** each module below uses the same layout: **Purpose → Requirements → Screens → APIs → Tables → Business rules → Events / Jobs / Config / Errors → LLD notes.** If something is not listed for a module, the module does not need it.

### M01 Identity & Access

| Item | Detail |
|------|--------|
| Purpose | Sign up and log in with mobile OTP, issue tokens, manage roles and sessions |
| Requirements | FR-01, FR-02, FR-05, FR-06, FR-84 (admin roles), NFR-04 |
| Web screens | WS-COM-01, WS-COM-02, WS-ADM-21 |
| APIs | API-AUTH-01 … API-AUTH-08 |
| Tables | T-users, T-user_roles, T-otp_challenges, T-refresh_tokens, T-devices |
| Events | EVT-01 UserRegistered |
| Config | CFG-23 (OTP), CFG-30 (token/session) |
| Errors | ERR-AUTH-OTP_INVALID, ERR-AUTH-OTP_EXPIRED, ERR-AUTH-OTP_LOCKED, ERR-AUTH-ROLE_NOT_ALLOWED |

**Business rules**
1. OTP = 6 digits, valid for **5 min**, max **3 wrong attempts**, then locked for 15 min. Max 5 OTPs per phone per hour.
2. The first OTP verify for a new phone returns `registrationRequired=true`. `API-AUTH-03` then sets the name and role(s): `CUSTOMER` / `OWNER` / `DRIVER` (FR-02). A driver can also be **invited by an owner** (M04), which pre-creates the user.
3. Access token (JWT, RS256) **15 min**; refresh token **30 days**, rotating, stored **hashed**, and linked to a device.
4. **Logout all devices** (FR-05) revokes all refresh tokens of the user. The web session times out after **30 min idle**.
5. Admin login = email + password (BCrypt) + **TOTP MFA** (API-AUTH-07).
6. Email/password and Google/Apple sign-in are optional (FR-01). API-AUTH-08 links them to the same user by verified phone.

**LLD notes:** `OtpService` (generate, hash with HMAC, verify), `TokenService` (JWT sign/verify with keys from Secrets Manager), `RefreshTokenRepository`. Use Redis for OTP rate counters.

---

### M02 User Profile, Consent & Privacy

| Item | Detail |
|------|--------|
| Purpose | Profile, addresses, language, notification preferences, legal acceptance, consent, data requests, account deletion |
| Requirements | FR-04, FR-07, FR-19 (saved addresses), FR-66, NFR-05, NFR-14, LC-01, LC-03, LC-04, LC-05, LC-10, LC-11, LC-12 |
| Web screens | WS-COM-02, WS-COM-06 |
| APIs | API-USR-01 … API-USR-08 |
| Tables | T-users, T-addresses, T-notification_prefs, T-consents, T-data_requests, T-content_pages |
| Jobs | JOB-18 DataRetentionJob, JOB-19 AccountDeletionJob |
| Config | CFG-24 (retention) |

**Business rules**
1. At sign-up, the user must accept the **current versions** of T&C, Privacy, Cancellation & Refund and Restricted Goods policies. The system stores the `version + timestamp + IP/device` (LC-03).
2. When a new policy version is published (WS-ADM-20), users must re-accept it at their next login.
3. **Location consent** (LC-01) is stored per driver/device. Tracking APIs reject pings if consent is missing.
4. **Account deletion** (LC-04): a 7-day cooling-off period, then JOB-19 anonymises the PII (name → "Deleted user", phone hashed). Invoices and trip records are kept as the law requires (LC-10). Deletion is blocked while a trip, escrow or claim is active.
5. **Data requests** (LC-05): access (export JSON/PDF) or correction, with a 30-day SLA, tracked in T-data_requests.
6. **Grievance officer** details are shown from T-content_pages (LC-11). Legal texts are stored per language (LC-12).

---

### M03 KYC & Verification

| Item | Detail |
|------|--------|
| Purpose | Collect and verify owner, driver and vehicle documents; track expiry |
| Requirements | FR-08, FR-09, FR-10, FR-11, FR-104, LC-06, LC-09 |
| Web screens | WS-COM-03, WS-ADM-05 |
| APIs | API-KYC-01 … API-KYC-05, API-FILE-01, API-FILE-02 |
| Tables | T-kyc_documents, T-files |
| Events | EVT-02 KycStatusChanged, EVT-03 DocumentExpiring |
| Jobs | JOB-08 DocumentExpiryReminderJob |
| Config | CFG-21 |
| Errors | ERR-KYC-NOT_VERIFIED, ERR-KYC-DOC_EXPIRED |

**Business rules**
1. Document types: Driver: `DL`, `ID_PROOF`, `PHOTO`. Owner: `ID_PROOF`, `PAN`, `GST` (optional), `BANK_PROOF`. Vehicle: `RC`, `INSURANCE`, `PERMIT`, `FITNESS`, `PUC`.
2. Auto-verify through adapters where possible (VAHAN for RC, SARATHI for DL, DigiLocker for ID). Otherwise it goes to the manual queue (WS-ADM-05).
3. Statuses: `UPLOADED → AUTO_VERIFIED / UNDER_REVIEW → APPROVED / REJECTED (reason) → EXPIRED`.
4. **Gate rule** (FR-11, FR-104): a vehicle is "verified" only if RC, Insurance, Permit, Fitness and PUC are `APPROVED` and not expired. A driver is "verified" only if DL + ID + Photo are approved. The DL class must match the vehicle class (LC-09).
5. KYC files are stored in the S3 `kyc/` prefix, **KMS-encrypted**; download URLs last 5 min, and every view is audited (LC-06).
6. JOB-08 runs daily and sends reminders 30/15/7 days before expiry (FR-10). On expiry, the vehicle is set to non-verified, its active listings are paused and the owner is notified.

---

### M04 Fleet (Vehicles & Drivers)

| Item | Detail |
|------|--------|
| Purpose | Owners manage vehicles, drivers, links between them, vehicle status and maintenance; telematics devices |
| Requirements | FR-12, FR-13, FR-14, FR-15, FR-16, FR-17, FR-100 |
| Web screens | WS-OWN-02, WS-OWN-03, WS-OWN-04, WS-ADM-04 |
| APIs | API-FLT-01 … API-FLT-07, API-MST-01, API-TRK-08 |
| Tables | T-vehicles, T-drivers, T-vehicle_driver_links, T-maintenance_logs, T-telematics_devices, T-bulk_jobs |
| Events | EVT-04 VehicleStatusChanged |
| Errors | ERR-FLT-DUPLICATE_VEHICLE, ERR-FLT-VEHICLE_IN_USE |

**Business rules**
1. Vehicle number is **unique across the platform** (fraud rule FR-165). A duplicate goes to admin review.
2. Category (FR-13) and body type come from master data (M05). Capacity is in kg and m³.
3. Vehicle status (FR-15): `AVAILABLE, LISTED, BOOKED, ON_TRIP, AVAILABLE_FOR_RETURN_LOAD, UNDER_MAINTENANCE, INACTIVE`. Status changes come **only from domain events** (listing published, request accepted, trip started/delivered), except for manual Maintenance/Inactive.
4. A vehicle cannot be deactivated while it is `BOOKED` or `ON_TRIP`.
5. **Driver invite**: the owner enters the driver's phone → an SMS invite → the driver logs in to the Driver App and completes KYC.
6. Bulk upload (W17): an Excel template → async job (T-bulk_jobs) → result file with row errors.
7. Maintenance log & service reminders (FR-16, Phase 3).
8. Telematics (FR-17): device pings are received at API-TRK-08 and mapped to the vehicle via T-telematics_devices.

---

### M05 Master Data & System Configuration

| Item | Detail |
|------|--------|
| Purpose | One place for all lists (vehicle types, materials, cities, reasons, restricted goods) and all configurable values |
| Requirements | FR-13, FR-81, FR-92 (material list), FR-143, FR-150, FR-170, NFR-14 |
| Web screens | WS-ADM-13, WS-ADM-14, WS-ADM-15 |
| APIs | API-MST-01, API-ADM-03, API-ADM-04, API-ADM-10 |
| Tables | T-master_data, T-system_config, T-cancellation_policies |
| Config | All CFG-xx (see §12) |

**Business rules**
1. `T-master_data(type, code, labels_json{en,hi,…}, sort, active)` types: `VEHICLE_CATEGORY, BODY_TYPE, MATERIAL_TYPE, CITY, CANCEL_REASON, REJECT_REASON, ISSUE_TYPE, INCIDENT_TYPE, CLAIM_TYPE, EXPENSE_CATEGORY, RESTRICTED_GOODS, REPORT_REASON`.
2. `T-system_config(key, value_json, scope{GLOBAL/CITY/VEHICLE_TYPE}, scope_value, valid_from)`. The **most specific scope wins** (City + Vehicle type > City > Global).
3. Every change is audited and cached in Redis (evicted on change).

---

### M06 Listing (⭐ Core Purpose 1)

| Item | Detail |
|------|--------|
| Purpose | Owners publish vehicles that are ready for transport, with material, quantity and price; customers search them |
| Requirements | FR-90 – FR-107, FR-113, FR-120, FR-164 (ranking), FR-218 (featured) |
| Web screens | WS-OWN-05, WS-OWN-06, WS-OWN-07, WS-CUS-02, WS-CUS-03 |
| APIs | API-LST-01 … API-LST-10 |
| Tables | T-listings, T-listing_materials, T-listing_routes, T-saved_searches |
| Events | EVT-05 ListingPublished, EVT-06 ListingStatusChanged |
| Jobs | JOB-04 ListingExpiryJob |
| Config | CFG-15 |
| Errors | ERR-LST-VEHICLE_NOT_VERIFIED, ERR-LST-ACTIVE_BOOKING, ERR-LST-INVALID_WINDOW |

**Listing fields (T-listings):** `id, owner_id, vehicle_id, listing_type {REGULAR, RETURN_LOAD}, source_trip_id, load_type {FTL, PTL}, capacity_kg, capacity_m3, capacity_packages, remaining_kg, remaining_m3, price_model {PER_TRIP, PER_TON, PER_KM, PER_PACKAGE}, price_amount, negotiable, includes_loading, includes_toll, includes_tax, available_location geography(Point), available_address, available_from, available_until, pickup_radius_km, any_destination, driver_id, status, featured_until, version`.

**Listing status:** `DRAFT → PENDING_REVIEW (first listing / flagged, FR-166) → ACTIVE ⇄ PAUSED → BOOKED (FTL full) → EXPIRED / DELETED`.

**Business rules**
1. Publishing needs a verified owner + verified vehicle (FR-104), else ERR-LST-VEHICLE_NOT_VERIFIED.
2. Materials: ≥ 1 from MATERIAL_TYPE (FR-92). Quantity > 0 and ≤ the vehicle's capacity (FR-93, FR-189).
3. PTL: `remaining_*` is reduced when a request is accepted, and the listing stays ACTIVE until it reaches 0 (FR-94).
4. `available_until` > `available_from`. JOB-04 expires listings at `available_until` and notifies the owner (FR-103).
5. A listing with an accepted booking cannot be deleted (FR-101): ERR-LST-ACTIVE_BOOKING.
6. Public view masks the vehicle number (e.g., `TS09 ** **12`) (FR-91).
7. **Search** (FR-105, FR-106): PostGIS `ST_DWithin(available_location, :pickupPoint, :radius)` + filters (date overlap, material, remaining ≥ qty, vehicle type, load type, price range, destination match or `any_destination`). Sort by price, distance, rating, available time. **Ranking** = match score → featured (FR-218) → reliability score (FR-164).
8. Return-load listings show the badge **"Return Load – Available Now / Arriving Soon"** (FR-120).
9. Saved searches (FR-113): on EVT-05, matching saved searches trigger N-20.
10. Bulk listing (FR-102, W17): select many vehicles with common fields → one listing each.

---

### M07 Load Board & Quotes

| Item | Detail |
|------|--------|
| Purpose | Customers post Load Requirements; owners see matching loads and send quotes (bids); matching engine for return loads |
| Requirements | FR-29, FR-112, FR-122, FR-123 |
| Web screens | WS-CUS-05, WS-OWN-09 |
| APIs | API-LOAD-01 … API-LOAD-04 |
| Tables | T-load_requirements, T-quotes |
| Events | EVT-07 LoadPosted, EVT-08 QuoteSubmitted |

**Business rules**
1. Load requirement: `material, qty, from(point), to(point), date window, budget, vehicle_type?`. Status: `OPEN → QUOTED → BOOKED / EXPIRED / CANCELLED`.
2. **Matching** (FR-122): for each ACTIVE listing (especially RETURN_LOAD), find OPEN loads where the pickup is within `pickup_radius_km` and the date, material and capacity fit. **Match score** = 40% distance to pickup + 30% direction towards the owner's preferred route/home base (FR-123) + 20% time fit + 10% price fit.
3. A quote = the owner's price for a load. It counts as **the owner's acceptance at that price**. When the customer accepts a quote → `API-LOAD-04` creates a request already in `ACCEPTED` state → shipment (M10).

---

### M08 Booking Request & Owner Response (⭐ Accept / Reject / Will Be Back Soon)

| Item | Detail |
|------|--------|
| Purpose | Customers send requests on listings; owners respond; 30-min hold; expiry; capacity lock; counter-offers; booking quote |
| Requirements | FR-18 – FR-27, FR-32 – FR-35, FR-108 – FR-111, FR-121, FR-124 – FR-127, FR-132 (trigger), FR-133 (trigger), FR-135 – FR-142, FR-170 (declaration), FR-209 (approval gate) |
| Web screens | WS-CUS-04, WS-CUS-06, WS-OWN-08, WS-BIZ-02, WS-ADM-07 |
| APIs | API-REQ-01 … API-REQ-09 |
| Tables | T-booking_requests, T-request_events, T-counter_offers, T-shipment_stops, T-approvals |
| Events | EVT-09 RequestCreated, EVT-10 RequestOnHold, EVT-11 RequestAccepted, EVT-12 RequestRejected, EVT-13 RequestExpired, EVT-14 RequestCancelled, EVT-15 RequestAutoDeclined |
| Jobs | JOB-01 HoldReminderJob, JOB-02 HoldExpiryJob, JOB-03 ResponseWindowExpiryJob, JOB-22 RecurringBookingJob, JOB-27 CounterOfferExpiryJob |
| Config | CFG-01, CFG-02, CFG-03 |
| Errors | ERR-REQ-NOT_FIT_MATERIAL, ERR-REQ-NOT_FIT_CAPACITY, ERR-REQ-NOT_FIT_DATE, ERR-REQ-INVALID_STATE, ERR-REQ-HOLD_USED, ERR-REQ-OVERLOAD, ERR-REQ-RESTRICTED_GOODS |

**Request fields (T-booking_requests):** `id, listing_id, customer_id, company_id, request_type {BOOKING, RETURN_PICKUP}, booking_mode {INSTANT, SCHEDULED, RECURRING}, pickup_point, pickup_address, drop_point(s) (T-shipment_stops for multi-stop FR-20), material_code, qty_kg, qty_m3, packages, goods_desc, goods_value, special_handling {FRAGILE, PERISHABLE, HAZARDOUS}, photos[], consignee_name, consignee_phone, preferred_pickup_at, offered_price, quoted_price_breakdown_json, insurance_opt_in, restricted_goods_declared, status, hold_used, hold_started_at, hold_expires_at, response_deadline, decided_at, reject_reason_code, version`.

**State machine:** see §9.1 and Master HLD §7.4.

**Business rules**
1. **Before sending**: API-REQ-09 returns the suggested vehicle type (FR-21), estimated distance/time (Maps), the price breakdown with taxes shown separately (FR-22, FR-31) and the typical route price (FR-172).
2. **Fit check** (FR-109): the material is in the listing's materials; qty ≤ remaining; the pickup time is inside the availability window; weight ≤ the vehicle's capacity (FR-189). Restricted goods must be declared "not restricted" (FR-170).
3. **Business approval** (FR-209): if the company rule says amount > limit → the status is `PENDING_APPROVAL` and approver N-22 is sent. Once approved → `REQUESTED`.
4. On `REQUESTED`: set `response_deadline = now + CFG-01`, schedule JOB-03, publish EVT-09 → N-01 to the owner (push with actions).
5. **Accept** (API-REQ-04): lock the request and listing rows; check the state is `REQUESTED/ON_HOLD`; reduce capacity (PTL) or set it to 0 + auto-decline the others (FTL, FR-126/FR-141); cancel the Quartz jobs; create the **Shipment + Trip** (M10, FR-111/FR-128); create the escrow `PENDING` (M14); publish EVT-11.
6. **Reject** (API-REQ-05): optional reason (FR-142) → EVT-12 → N-04 to the customer with alternatives.
7. **Will Be Back Soon** (API-REQ-06): only from `REQUESTED`, only if `hold_used = false` (else ERR-REQ-HOLD_USED, FR-137). Set `ON_HOLD`, `hold_expires_at = now + CFG-02`, schedule JOB-01 at +15 and +25 min (FR-139), JOB-02 at +30 min, cancel JOB-03 → EVT-10 → N-03 to the customer with the countdown (FR-138).
8. **Expiry** (FR-127, FR-140): JOB-02/JOB-03 move it to `EXPIRED` **only if it is still** `REQUESTED/ON_HOLD` (never auto-accept) → EVT-13 → N-05 + alternative vehicles.
9. **Cancel by customer** (API-REQ-07) is allowed in `REQUESTED/ON_HOLD/PENDING_APPROVAL` at no charge (CP-1).
10. **Counter-offer** (FR-96, Phase 2): the owner or customer proposes a price, max 3 rounds, each valid for 30 min (JOB-27).
11. **Driver assignment acknowledgement** (FR-34): after acceptance, the assigned driver must acknowledge within CFG-04 (JOB-20). If they decline or time out → the owner is notified to assign another driver.
12. **Re-offer** (FR-35, FR-149): if the owner cancels after accepting, or there's a driver no-show (CP-8) → the system suggests other matching listings to the customer (FR-32) and alerts admin (WS-ADM-07). A vehicle is never assigned without that owner's acceptance.
13. **Recurring bookings** (FR-23, Phase 3): JOB-22 creates a new request per schedule.
14. **Modify before pickup** (FR-26): pickup time/drop/consignee can be changed → the owner must re-accept if the price or route changes.

### M09 Return Load (⭐ Core Purpose 2)

| Item | Detail |
|------|--------|
| Purpose | After delivery, offer the vehicle for the next pickup at the destination; pre-announce; chain trips |
| Requirements | FR-114 – FR-119, FR-128 – FR-131, FR-134, FR-174 |
| Web screens | WS-OWN-10, WS-OWN-20 (auto-list setting), WS-OWN-09 (suggestions) |
| APIs | API-TRP-13, API-LST-01 (type RETURN_LOAD), API-PRC-04 |
| Tables | T-listings (`listing_type=RETURN_LOAD`, `source_trip_id`), T-owner_settings, T-trips |
| Events | consumes EVT-20 TripDelivered; publishes EVT-05 ListingPublished |
| Jobs | JOB-05 ReturnLoadPromptReminderJob, JOB-26 PreAnnounceVisibilityJob |
| Config | CFG-16, CFG-17, CFG-18 |

**Business rules**
1. On EVT-20 (POD done): if the owner has **auto-list = ON** (FR-118) → create an ACTIVE RETURN_LOAD listing immediately, copied from the source trip's listing. Otherwise → send N-10 "Vehicle free at <city>. Available for next pickup?" (FR-114) and schedule JOB-05 (+30 min reminder N-11, FR-134).
2. Owner answer (API-TRP-13): `YES` → create the listing in DRAFT pre-filled (location = drop point, time = now, materials/qty/price copied, FR-116). The owner edits and publishes (FR-117). `NO` → vehicle `INACTIVE/RETURNING`, not searchable. `LATER` → keep the prompt open.
3. **Pre-announce** (FR-119): an owner can create a RETURN_LOAD listing with `available_from = trip ETA` before delivery. JOB-26 sets it visible when ETA ≤ CFG-17 (6 h).
4. Pickup requests on return-load listings use **M08 exactly the same way** (Accept / Reject / Will Be Back Soon) (FR-124 – FR-127).
5. Wait-until passed and nothing accepted → listing EXPIRED (JOB-04) + N-12 with extend/return-empty options (FR-129).
6. **Chaining** (FR-130): every delivered trip triggers rule 1 again.
7. Reports (FR-131): `% trips with return load`, `empty km saved = Σ (return-trip distance that would otherwise be empty)`, extra earnings.

---

### M10 Trip Execution (Shipment, Pickup, Delivery, POD)

| Item | Detail |
|------|--------|
| Purpose | Run the trip from assignment to POD: driver assignment, pickup OTP, photos, waiting time, issues, delivery OTP, POD, partial/returned, ratings trigger |
| Requirements | FR-11 (gate), FR-33, FR-34, FR-36 – FR-42, FR-48 (timeline), FR-56 – FR-62, FR-83, FR-111, FR-128, FR-148, FR-169, FR-193 |
| Web screens | WS-OWN-12, WS-CUS-08, WS-ADM-07 |
| APIs | API-TRP-01 … API-TRP-12, API-TRP-14, API-TRP-15, API-TRP-22, API-TRP-24, API-TRP-26 |
| Tables | T-shipments, T-shipment_stops, T-trips, T-trip_events, T-trip_photos, T-pods, T-trip_issues, T-share_links |
| Events | EVT-16 TripCreated, EVT-17 DriverAssigned, EVT-18 TripStatusChanged, EVT-19 PickupConfirmed, EVT-20 TripDelivered, EVT-21 TripIssueReported |
| Jobs | JOB-20 DriverAssignmentAckTimeoutJob, JOB-21 PickupNoShowJob |
| Config | CFG-04, CFG-06, CFG-08, CFG-23, CFG-29 |
| Errors | ERR-TRP-NOT_IN_GEOFENCE, ERR-TRP-OTP_INVALID, ERR-TRP-OTP_LOCKED, ERR-TRP-INVALID_STATE, ERR-TRP-DRIVER_NOT_VERIFIED |

**Trip status (FR-48):** `CREATED → DRIVER_ASSIGNED → EN_ROUTE_TO_PICKUP → ARRIVED_AT_PICKUP → PICKED_UP → IN_TRANSIT → ARRIVED_AT_DROP → DELIVERED → COMPLETED` + exceptions `CANCELLED, PICKUP_FAILED, DELIVERY_FAILED, RETURNED, ON_HOLD_INCIDENT, TRANSSHIPPED, DISPUTED, CLAIM_OPEN`.

**Business rules**
1. **Shipment** = the customer's booking (1); **Trip** = one vehicle leg (1..n, n > 1 after transshipment, FR-181). Return-load pickups create a new Shipment + Trip (FR-128).
2. **Driver assignment** (FR-33, FR-100): the owner picks a verified driver (FR-11, ERR-TRP-DRIVER_NOT_VERIFIED). The driver acknowledges (FR-34, JOB-20).
3. **Driver info to customer** (FR-36): name, photo, masked number (via M13 masked call), vehicle number, rating.
4. **Start trip**: optional selfie check (FR-169, API-TRP-22, face-match adapter) → `EN_ROUTE_TO_PICKUP` → Tracking starts (M11).
5. **Arrived at pickup** (FR-38): the server checks the latest ping is within **200 m** (CFG-06) of the pickup point, else ERR-TRP-NOT_IN_GEOFENCE. Starts the waiting timer (FR-41). JOB-21 handles driver no-show (CP-8).
6. **Pickup OTP** (FR-39): 6-digit OTP (or QR = signed token) generated at trip creation and shown to the customer in the app/web (API-TRP-15). Max 3 wrong attempts → locked + admin alert (AC-02).
7. **Pickup confirm** (FR-40, FR-188): ≥ 1 goods photo, item count, loading confirmation, optional weighbridge slip (weight compared with declared ±10%; overload → block, FR-189) → `PICKED_UP` → EVT-19 → LR generated (M17).
8. **Waiting charges** (FR-41, CP-5): `max(0, waiting_minutes − free_minutes) × rate` added to the bill.
9. **Issues** (FR-42, FR-62): types from master data; photos + note → EVT-21 → notify customer/owner/admin.
10. **Arrived at drop** (FR-56): geofence check. **Delivery OTP** (FR-57): sent to the consignee by SMS/WhatsApp; also visible on the public tracking page.
11. **POD** (FR-58, FR-193): receiver name, signature image, ≥ 1 photo, timestamp, GPS, remarks (`OK / DAMAGED / SHORT / WET / TAMPERED`) → `DELIVERED` → EVT-20 → POD PDF (FR-61), escrow claim-window timer (M14), return-load prompt (M09), rating requests (M23), share link expiry.
12. **Partial / returned** (FR-59): qty delivered < qty picked → `delivered_qty`, `returned_qty`, reason. A return leg can be created.
13. **Modify** (FR-26): allowed before `PICKED_UP`; repeat the M08 re-acceptance rule.
14. **Admin manual assign / re-offer** (FR-83): WS-ADM-07 → API-TRP-26 (audited).

---

### M11 Tracking Service (separate Spring Boot service)

| Item | Detail |
|------|--------|
| Purpose | Receive GPS pings, keep the latest location, store history, push live updates, calculate ETA, geofence and alerts, fleet map, replay, public link, telematics/IoT |
| Requirements | FR-17, FR-43 – FR-55, FR-182, FR-50, NFR-01, NFR-02, NFR-05, NFR-11 |
| Web screens | WS-CUS-08, WS-OWN-11, WS-OWN-12, WS-ADM-02, WS-PUB-01 |
| APIs | API-TRK-01 … API-TRK-09 |
| Tables | T-location_pings (Timescale), T-geofences, T-tracking_alerts, T-sensor_readings, T-duty_sessions, T-telematics_devices |
| Events | EVT-30 LocationUpdated (high volume), EVT-31 GeofenceEntered/Exited, EVT-32 TrackingAlertRaised, EVT-33 EtaUpdated |
| Config | CFG-05, CFG-06, CFG-07, CFG-24, CFG-25 |
| Errors | ERR-TRK-NO_CONSENT, ERR-TRK-TRIP_NOT_ACTIVE |

**Business rules**
1. **Ingest** (API-TRK-01): a batch of 1–500 points `{ts, lat, lng, speed, heading, accuracy, isMock, battery}`. Reject if there's no consent (LC-01) or the trip isn't active (NFR-05: tracking only on an active trip / on duty). Drop points with accuracy > 100 m; flag `isMock` (FR-165).
2. Old (offline) points are accepted in time order (FR-49). Only the newest one updates Redis `veh:{vehicleId}:loc`.
3. **Broadcast**: STOMP `/topic/trip/{tripId}/location` (customer, owner, public page), `/topic/fleet/{ownerId}` (FR-53), `/topic/admin/control-tower` (FR-82). Latency target ≤ 2 s (NFR-01).
4. **ETA** (FR-46): Google Directions with traffic, recalculated every 2 min or on deviation; cached per trip.
5. **Route** (FR-45): the planned polyline is stored at trip start; the travelled breadcrumb comes from pings; remaining distance = the route from the current point.
6. **Geofence** (FR-51): circles around the pickup/drop points (CFG-06) → EVT-31.
7. **Alerts** (FR-52): route deviation > 1 km from the polyline for 5 min; stoppage > 30 min outside a geofence; speed > the limit; no ping for 5 min = GPS lost (CFG-07) → EVT-32 → N-15.
8. **Replay** (FR-54): API-TRK-03 returns down-sampled points (Douglas-Peucker) for a completed trip.
9. **Public link** (FR-47): an opaque random token (128-bit) in T-share_links; expires when the trip is DELIVERED (CFG-25). Shows masked driver/vehicle info only.
10. **Fallback** (FR-50): telematics device pings (API-TRK-08) or SIM-based location adapter are used when the app hasn't sent a ping for 5 min.
11. **Transshipment** (FR-182): the history query joins all trips of the shipment, so the customer sees both segments.
12. **IoT** (FR-55, Phase 3): temperature/humidity via API-TRK-09 → T-sensor_readings → threshold alerts.
13. **Retention** (NFR-11, LC-10): Timescale retention policy 12 months (CFG-24), compression after 7 days.

---

### M12 Incidents, SOS & Transshipment

| Item | Detail |
|------|--------|
| Purpose | Handle problems during a trip: incident report, SOS, replacement vehicle, cost policy, help points |
| Requirements | FR-67, FR-178 – FR-185 |
| Web screens | WS-OWN-12, WS-ADM-02, WS-ADM-07 |
| APIs | API-TRP-17, API-TRP-18, API-TRP-19, API-TRP-21 |
| Tables | T-incidents, T-transshipments, T-emergency_contacts |
| Events | EVT-22 IncidentReported, EVT-23 SosRaised, EVT-24 TransshipmentCompleted |
| Config | CFG-19 |

**Business rules**
1. Incident types (FR-178): BREAKDOWN, ACCIDENT, PUNCTURE, POLICE_CHECK, ROAD_BLOCKED, THEFT, MEDICAL. Each has photos + GPS + note.
2. On incident → trip `ON_HOLD_INCIDENT` + notify customer/owner/admin with the updated ETA (FR-179).
3. **SOS** (FR-67, FR-180): highest priority → admin control-tower alarm + SMS to the emergency contacts with a live link.
4. **Transshipment** (FR-181): when the delay > CFG-19 (4 h) or the vehicle fails, the owner/admin selects a replacement vehicle (same owner or another accepted owner) → a new Trip leg; handover with an OTP between the drivers + photos (API-TRP-19) → the e-way bill vehicle is updated (M17).
5. **Cost policy** (FR-185): `VEHICLE_FAILURE → owner pays`; `ACCIDENT → insurance/shared` (admin decides), recorded in T-transshipments.cost_bearer.
6. **Help points** (FR-183, Phase 3): API-TRP-21 → Google Places (mechanics, tyre shops, hospitals, police).
7. Every incident is stored with a timeline and resolution, and linked to claims (FR-184).

---

### M13 Notification & Communication (separate Notification Service)

| Item | Detail |
|------|--------|
| Purpose | Send every notification on the right channel; user preferences; actionable push; masked calls; chat; browser push |
| Requirements | FR-63, FR-64, FR-65, FR-66, FR-132, FR-133, FR-134, FR-139, FR-175 (delivery) |
| Web screens | WS-COM-04, WS-COM-02 (preferences), WS-ADM-23 |
| APIs | API-NOT-01 … API-NOT-03, API-USR-04, API-USR-05, API-COM-01, API-COM-02 |
| Tables | T-notifications, T-notification_templates, T-notification_prefs, T-devices, T-chat_messages, T-masked_calls |
| Events | consumes all business events; EVT-40 NotificationRequested |

**Business rules**
1. Each event maps to a notification type N-xx (§14), with recipients, channels and template per language.
2. **Channel order**: Push → WhatsApp → SMS (fallback if push isn't delivered in 60 s for **critical** types: N-01, N-03, N-06, N-07, N-08). Email for documents and reports.
3. User preferences (FR-66) can switch off **non-critical** types only. Request, OTP, SOS and payment messages are always sent.
4. **Actionable push** (FR-132): FCM data message with `requestId, actions[ACCEPT, REJECT, HOLD], expiresAt`. The app calls API-REQ-04/05/06.
5. **Browser push** for web users (API-NOT-03, Web Push VAPID).
6. **Masked calling** (FR-65): API-COM-01 returns a virtual number (Exotel) valid while the trip is active. **Chat**: API-COM-02 + STOMP `/user/queue/chat`.
7. All notifications are stored in T-notifications (in-app inbox, read/unread).

---

### M14 Payments, Escrow, Invoicing & Payouts

| Item | Detail |
|------|--------|
| Purpose | Collect advance/balance, hold in escrow, release/freeze/split, refunds, invoices, owner payouts, wallet, coupons, COD |
| Requirements | FR-30, FR-60, FR-68 – FR-73, FR-153 – FR-160, FR-197 (escrow side), FR-211 (credit), LC-07, LC-08 |
| Web screens | WS-CUS-09, WS-OWN-13, WS-COM-08, WS-ADM-08, WS-ADM-09 |
| APIs | API-PAY-01 … API-PAY-14 |
| Tables | T-payments, T-escrows, T-escrow_ledger, T-refunds, T-invoices, T-payouts, T-bank_accounts, T-wallets, T-wallet_txns, T-coupons, T-cash_collections |
| Events | EVT-25 PaymentCaptured, EVT-26 EscrowStatusChanged, EVT-27 PayoutCompleted, EVT-28 RefundProcessed |
| Jobs | JOB-06 AdvancePaymentTimeoutJob, JOB-07 EscrowReleaseJob, JOB-10 PayoutBatchJob, JOB-24 CreditStatementJob |
| Config | CFG-10, CFG-11, CFG-12, CFG-13, CFG-14, CFG-27 |
| Errors | ERR-PAY-SIGNATURE_INVALID, ERR-PAY-AMOUNT_MISMATCH, ERR-PAY-ESCROW_FROZEN, ERR-PAY-ADVANCE_LIMIT |

**Escrow status (FR-160):** `PENDING → HELD → PARTIALLY_RELEASED → RELEASED` / `FROZEN` / `REFUNDED` / `CANCELLED_UNPAID` (Master HLD §10.4).

**Business rules**
1. On EVT-11 (accepted): create the escrow `PENDING` with `advance = fare × CFG-10 %`, and N-06 "Pay advance within 30 min" (FR-153). JOB-06 releases the booking if unpaid (CFG-11).
2. **Payment** (FR-68): API-PAY-01 creates a Razorpay order → the client pays (UPI/card/net banking/wallet) → API-PAY-02 verify + **webhook API-PAY-03** (signature check, idempotent). The **webhook is the source of truth**.
3. Funds are held using **Razorpay Route (on-hold transfers)** (FR-154). Ledger entries are double-entry in T-escrow_ledger.
4. **Release** (FR-155): JOB-07 runs when `delivered_at + claim window (CFG-12)` has passed and there is no open claim → release `amount − commission (CFG-14)` to the owner's linked account → EVT-26.
5. **Balance** (FR-156): online at delivery, or cash/to-pay recorded by the driver (API-PAY-06, FR-60).
6. **Cancellation split** (FR-157): M15 returns `{customerRefund, ownerCredit, platformFee}` → refunds to the original method (FR-72).
7. **Freeze** (FR-158): EVT on claim/dispute → FROZEN until M16 decides.
8. **Driver advance** (FR-159): ≤ CFG-13 % of the escrow, after PICKED_UP → partial transfer.
9. **Invoices** (FR-70, LC-08): freight invoice to the customer after delivery; commission/subscription invoice to the owner (FR-221). GST lines, sequential numbering per financial year; PDF via the M17 template engine.
10. **Earnings & payouts** (FR-71): JOB-10 daily/weekly per owner preference; the bank account is verified by penny-drop.
11. **Credit billing** (FR-69, FR-211): business accounts with `credit_limit`; JOB-24 monthly consolidated invoice; due date reminders.
12. **Coupons** (FR-30) and **wallet/loyalty credits** (FR-220): applied before tax; validated by API-PAY-11.
13. **Reconciliation** (W8): daily settlement report matching gateway vs ledger (API-PAY-14).

---

### M15 Cancellation & No-Show

| Item | Detail |
|------|--------|
| Purpose | Apply cancellation rules CP-1 – CP-9 automatically, preview charges, disputes, waivers, repeat-offender warnings |
| Requirements | FR-26, FR-72, FR-145 – FR-152 |
| Web screens | WS-CUS-08 (cancel dialog), WS-OWN-12, WS-ADM-10, WS-ADM-14 |
| APIs | API-CNL-01 … API-CNL-04, API-ADM-10 |
| Tables | T-cancellations, T-cancellation_policies, T-cancellation_disputes |
| Events | EVT-29 BookingCancelled |
| Config | CFG-08, CFG-09, CFG-22 |
| Errors | ERR-CNL-NOT_ALLOWED, ERR-CNL-NO_GEOFENCE_PROOF |

**Business rules**
1. `CancellationPolicyEngine.evaluate(actor, request/trip state, timestamps, city, vehicleType)` → `{ruleCode CP-n, charge, penalty, beneficiary}`. The same engine is used for the **preview** (FR-146) and the **final** cancellation (FR-145).
2. A reason is mandatory (FR-147).
3. CP-5 (customer no-show) needs geofence proof of the driver's arrival (FR-148), else ERR-CNL-NO_GEOFENCE_PROOF.
4. Owner cancels after acceptance (CP-6/CP-7) → re-offer (FR-149) + reliability penalty (M19).
5. Policies are versioned per city/vehicle type (FR-150). A cancellation stores the policy version it used.
6. ≥ 3 cancellations in 7 days → warning, then a temporary suspension (FR-151, CFG-22, M19).
7. Disputes (FR-152): the user uploads evidence → admin waives (API-CNL-04) → refund via M14.

---

### M16 Claims & Insurance

| Item | Detail |
|------|--------|
| Purpose | Damage/shortage/loss/delay claims, automatic evidence, owner response, admin decision, settlement; goods insurance |
| Requirements | FR-27, FR-184 (link), FR-193 – FR-200 |
| Web screens | WS-CUS-12, WS-OWN-18, WS-ADM-11 |
| APIs | API-CLM-01 … API-CLM-05 |
| Tables | T-claims, T-claim_evidence, T-insurance_policies |
| Events | EVT-34 ClaimRaised, EVT-35 ClaimDecided |
| Jobs | JOB-11 ClaimSlaEscalationJob |
| Config | CFG-12, CFG-20 |
| Errors | ERR-CLM-WINDOW_CLOSED, ERR-CLM-DUPLICATE |

**Business rules**
1. A claim can be raised up to `delivered_at + CFG-12 (48 h)` (FR-194), with types DAMAGE, SHORTAGE, LOSS, DELAY.
2. Workflow (FR-195): `RAISED → UNDER_REVIEW → OWNER_RESPONSE → DECIDED (APPROVED / PARTIAL / REJECTED) → SETTLED → CLOSED`.
3. **Auto-evidence** (FR-196): pickup photos, POD photos/remarks, incidents, GPS route, stoppages and sensor data are linked automatically.
4. Escrow is frozen while open (FR-197). Settlement comes from the escrow, then the owner's payouts, then the insurer.
5. **Insurance** (FR-27, FR-198): quote at booking (API-CLM-05) → premium added to the payment → policy stored → certificate added to the documents. Insured claims are sent to the insurer adapter (FR-199).
6. SLA (FR-200): first response 24 h, decision 7 days → JOB-11 escalates.

### M17 Transport Documents

| Item | Detail |
|------|--------|
| Purpose | Generate and store LR, e-way bill, invoices, POD and document pack; driver wallet; QR verification |
| Requirements | FR-61, FR-186 – FR-192, FR-24 (booking uploads), LC-08 |
| Web screens | WS-CUS-10, WS-OWN-12, WS-PUB-02 |
| APIs | API-DOC-01 … API-DOC-06 |
| Tables | T-transport_documents, T-eway_bills, T-files |
| Events | consumes EVT-19 (→ LR), EVT-20 (→ POD PDF, invoice); publishes EVT-36 DocumentGenerated |

**Business rules**
1. **LR** (FR-186) is generated on PickupConfirmed: number format `LR/{yy}/{owner-code}/{seq}`, with consignor, consignee, vehicle, driver, goods, qty, weight, freight and terms.
2. **E-way bill** (FR-187): if `goods_value ≥ legal limit` → generate via the GSP adapter (or upload an existing one) and update Part-B (vehicle) on transshipment.
3. Weighbridge slips (FR-188) are stored as documents of type `WEIGHBRIDGE`.
4. **Document pack** (FR-190): merge LR + e-way bill + invoice + POD + photos into one PDF (API-DOC-02). Bulk zip for many trips (W20, API-DOC-06), run as an async job.
5. **Driver wallet** (FR-191): API-DOC-04 returns the RC, insurance, permit, DL, LR and e-way bill of the current trip (cached offline in the app).
6. **QR** (FR-192): each PDF has a QR → `/verify/{code}` (WS-PUB-02) showing the document's validity and hash.

---

### M18 Pricing, Price Suggestion & Demand

| Item | Detail |
|------|--------|
| Purpose | Fare calculation rules, commission, suggested price, typical price, demand heatmap, price alerts |
| Requirements | FR-21, FR-22, FR-28, FR-31, FR-73, FR-171 – FR-177, FR-216 (commission rules) |
| Web screens | WS-OWN-05 (suggestion panel), WS-OWN-16, WS-CUS-04, WS-ADM-12 |
| APIs | API-PRC-01 … API-PRC-06, API-REQ-09 |
| Tables | T-pricing_rules, T-price_history, T-demand_snapshots, T-price_alerts |
| Jobs | JOB-14 DemandHeatmapJob, JOB-15 PriceAlertJob |
| Config | CFG-14, CFG-28 |

**Business rules**
1. **Fare** (FR-28) = base + per km × distance + per kg × weight + waiting + toll + loading/unloading; taxes are separate lines (FR-31).
2. **Suggested range** (FR-171) = P25 / P50 / P75 of accepted prices for the same lane (city-pair), vehicle type and material over the last 90 days (T-price_history), adjusted by fuel index and season. It falls back to the rule-based fare if there's little data.
3. **Typical price** (FR-172) = P50 shown to the customer.
4. **Heatmap** (FR-173): JOB-14 every 15 min aggregates OPEN loads and requests by H3 hex cell (res 6) for the next 24–72 h.
5. **Return-load suggestions** (FR-174): for trips with ETA < 6 h → open loads near the destination going towards the owner's home base.
6. **Price alerts** (FR-175): JOB-15 notifies owners when demand on preferred routes is above a threshold.
7. **Admin control** (FR-176): surge factor and min/max per lane. **Suggestions are advisory only** (FR-177): the owner's price is never changed automatically.

---

### M19 Trust & Safety

| Item | Detail |
|------|--------|
| Purpose | Badges, reliability scores, fraud rules, moderation, user reports, sanctions, restricted goods, selfie check |
| Requirements | FR-151 (sanction), FR-161 – FR-170, FR-144 (response metrics) |
| Web screens | WS-OWN-17, WS-COM-07, WS-ADM-06, WS-ADM-17 |
| APIs | API-TRS-01 … API-TRS-06 |
| Tables | T-reliability_scores, T-badges, T-fraud_alerts, T-user_reports, T-moderation_queue, T-sanctions |
| Events | EVT-37 ReliabilityScoreChanged, EVT-38 UserSanctioned |
| Jobs | JOB-09 ReliabilityScoreJob |
| Config | CFG-22 |

**Business rules**
1. **Badges** (FR-161): KYC_VERIFIED, DOCS_VALID, TOP_RATED (rating ≥ 4.5 with ≥ 20 trips), RELIABLE_OWNER (score ≥ 80).
2. **Owner score** (FR-162) = 25% response rate + 15% (1 − expired-hold rate) + 20% (1 − cancel-after-accept rate) + 15% on-time pickup + 15% on-time delivery + 5% (1 − claim rate) + 5% rating. Recalculated on events + nightly (JOB-09).
3. **Customer score** (FR-163): cancellations, no-shows, payment delays, disputes, rating.
4. **Ranking/visibility** (FR-164): score < 50 → warning; < 30 → reduced ranking; < 15 → suspension review.
5. **Fraud rules** (FR-165): duplicate phone/ID/bank/vehicle number; price outside min/max ×3; mock GPS; expired docs → T-fraud_alerts → WS-ADM-17.
6. **Moderation** (FR-166): an owner's first listing + flagged listings → `PENDING_REVIEW`.
7. **User reports** (FR-167) → a ticket with SLA. **Sanctions** (FR-168): WARN / SUSPEND(until) / BLOCK, with reason shown to the user and audited.
8. **Restricted goods** (FR-170): master list + mandatory declaration in M08.
9. **Selfie check** (FR-169): face-match adapter score ≥ threshold, else admin alert.

---

### M20 Expenses, Driver Advances & Driver Payments

| Item | Detail |
|------|--------|
| Purpose | Trip expenses, FASTag tolls, driver advances & settlement, profit and fuel reports, driver payments, export |
| Requirements | FR-201 – FR-207 |
| Web screens | WS-OWN-14, WS-OWN-15 |
| APIs | API-EXP-01 … API-EXP-06 |
| Tables | T-expenses, T-driver_advances, T-toll_transactions, T-driver_payments |
| Jobs | JOB-17 FastagSyncJob |

**Business rules**
1. An expense has a category (master), amount, receipt photo, trip and vehicle (FR-201). The driver's entries need owner approval.
2. **Advance** (FR-203): given → spent (expenses) → settled; the balance is carried forward.
3. **Profit** (FR-204) = freight − commission − expenses (per trip / vehicle / month). **Fuel efficiency** (FR-205) = GPS km ÷ fuel litres.
4. **Driver payments** (FR-206): salary or per-trip, with advances and deductions → monthly statement PDF.
5. **Export** (FR-207): XLSX and Tally XML.

---

### M21 Business (Corporate) Accounts

| Item | Detail |
|------|--------|
| Purpose | Company account, users and roles, approvals, contract rates, credit billing, bulk booking, partner API & webhooks, cost centres, dashboard |
| Requirements | FR-03, FR-69 (monthly), FR-208 – FR-215 |
| Web screens | WS-BIZ-01 … WS-BIZ-08 |
| APIs | API-BIZ-01 … API-BIZ-09 |
| Tables | T-companies, T-company_users, T-approval_rules, T-approvals, T-contracts, T-contract_lanes, T-credit_accounts, T-billing_statements, T-bulk_jobs, T-api_clients, T-webhooks, T-cost_centres |
| Events | EVT-39 BookingApprovalRequired |

**Business rules**
1. A company has a GSTIN, billing address and users with the roles `BIZ_ADMIN/BOOKER/APPROVER/FINANCE/VIEWER` (FR-03, FR-208).
2. **Approval rule** (FR-209): `amount > limit` or `vehicle type in list` → approver sign-off (WS-BIZ-02, or one-tap in the app).
3. **Contracts** (FR-210): preferred owners + fixed rate per lane for the period → shown first in search with the contract price.
4. **Credit** (FR-211): credit limit; bookings consume the limit; a monthly statement; overdue → new bookings are blocked.
5. **Bulk booking** (FR-212): Excel → validation → creates requests (async job).
6. **Partner API** (FR-213): API key + HMAC signature; endpoints mirror create booking/status/tracking/documents; webhooks with retries and signing secret.
7. **Cost centres** (FR-214) tag bookings; **dashboard** (FR-215).

---

### M22 Monetization

| Item | Detail |
|------|--------|
| Purpose | Commission, subscriptions, featured listings, referrals, loyalty, platform invoices |
| Requirements | FR-73, FR-216 – FR-221 |
| Web screens | WS-OWN-19, WS-CUS-09 (loyalty), WS-ADM-16 |
| APIs | API-MON-01 … API-MON-05, API-ADM-09 |
| Tables | T-plans, T-subscriptions, T-featured_listings, T-referrals, T-loyalty_points, T-platform_invoices |
| Jobs | JOB-25 SubscriptionRenewalJob |

**Business rules**
1. Commission % by vehicle type × route type × listing type; RETURN_LOAD is lower (FR-216). Plan benefits can reduce it.
2. Plans (FR-217): Free / Silver / Gold → listing limits, featured credits, commission discount, advanced reports.
3. Featured (FR-218): `featured_until` boosts ranking.
4. Referral (FR-219): a unique code → reward after the referee's first completed trip.
5. Loyalty (FR-220): points per completed trip → redeem as a discount via the wallet.
6. Platform invoice (FR-221) for commission and subscription, with GST.

---

### M23 Ratings, Support & Help

| Item | Detail |
|------|--------|
| Purpose | Ratings both ways, support tickets/disputes with SLA, FAQ/help centre |
| Requirements | FR-74 – FR-78 |
| Web screens | WS-CUS-11, WS-COM-05, WS-ADM-19 |
| APIs | API-RAT-01, API-RAT-02, API-SUP-01 … API-SUP-03 |
| Tables | T-ratings, T-tickets, T-ticket_messages, T-faqs |
| Jobs | JOB-12 TicketSlaEscalationJob |

**Business rules**
1. A rating (1–5 + comment) is allowed only after DELIVERED, once per party per trip; it is editable for 24 h (FR-74, FR-75).
2. Tickets (FR-76): category, linked trip, attachments → status `OPEN → IN_PROGRESS → WAITING_USER → RESOLVED → CLOSED`. SLA by priority; JOB-12 escalates (FR-77).
3. FAQ (FR-78) per language, managed in WS-ADM-20.

---

### M24 Admin Portal & Control Tower

| Item | Detail |
|------|--------|
| Purpose | Admin dashboard, live control tower, user/vehicle management, roles, audit log, content, notification templates |
| Requirements | FR-35 (alerts), FR-79 – FR-85, W1 – W11 |
| Web screens | WS-ADM-01 … WS-ADM-23 |
| APIs | API-ADM-01 … API-ADM-10 |
| Tables | T-audit_logs, T-roles, T-permissions, T-content_pages, T-notification_templates |

**Business rules**
1. Dashboard KPIs (FR-79): active trips, vehicles online, deliveries today, delays, revenue, requests pending/on hold, hold-expiry rate.
2. Control tower (FR-82): a live map of all trips with colour by status + an alert panel (SOS first, then incidents, delays, GPS lost, deviation).
3. RBAC (FR-84): permission-based (`trip.read`, `trip.assign`, `config.write`, …) grouped into roles. Super Admin manages the roles.
4. Audit (FR-85): who, when, IP, entity, before/after JSON; read-only; retained for 8 years.

---

### M25 Reports & Analytics

| Item | Detail |
|------|--------|
| Purpose | Customer, owner, admin and business reports; exports; scheduled emails |
| Requirements | FR-86 – FR-89, FR-131, FR-144, FR-204, FR-205, FR-215 |
| Web screens | WS-CUS-13, WS-OWN-15, WS-ADM-18, WS-BIZ-08 |
| APIs | API-RPT-01 … API-RPT-05 |
| Tables | T-report_schedules + materialized views on the read replica |
| Jobs | JOB-13 ScheduledReportsJob |

**Reports:** Customer (FR-86): shipment history, spend, on-time %. Owner (FR-87): trips, earnings, utilization, driver performance, fuel/distance, return-load utilization (FR-131), response metrics (FR-144). Admin (FR-88): revenue, commission, cancellations, delays, city demand heatmap. All reports export to XLSX/PDF and can be scheduled daily/weekly (FR-89).

## 6. Web Screen Catalogue

> 📝 **Easy note:** every web page has an ID. The LLD for a page = wireframe + fields + validations + the APIs it calls + roles. All portals are **responsive**, so they also work in mobile browsers.

### 6.1 Common & Public Screens

| Screen ID | Route | Name | Main contents | APIs | Requirements |
|-----------|-------|------|---------------|------|--------------|
| WS-COM-01 | `/login` | Login / Register | Phone → OTP; role selection; T&C acceptance; admin email+password+MFA | API-AUTH-01, 02, 03, 07, 08, API-USR-07 | FR-01, FR-02, FR-06, LC-03 |
| WS-COM-02 | `/settings` | Profile & Settings | Name, photo, language, addresses (map pin), notification preferences, bank account, sessions (logout all) | API-USR-01 – 05, API-PAY-09, API-AUTH-06 | FR-04, FR-05, FR-07, FR-19, FR-66, NFR-14 |
| WS-COM-03 | `/kyc` | KYC & Documents | Upload by type, status, expiry, re-upload | API-KYC-01, 02, 05, API-FILE-01 | FR-08, FR-09, FR-10 |
| WS-COM-04 | `/notifications` | Notification Centre | Inbox, read/unread, filter; browser-push opt-in | API-NOT-01 – 03 | FR-63, FR-133 |
| WS-COM-05 | `/help` | Help Centre | FAQ search, tickets list/create/chat, grievance officer | API-SUP-01, 02, API-ADM-08 | FR-76, FR-77, FR-78, LC-11 |
| WS-COM-06 | `/privacy` | Legal & Privacy | Accepted policies, consents, data export/correction requests, delete account | API-USR-06, 07, 08 | LC-03, LC-04, LC-05, LC-12 |
| WS-COM-07 | dialog | Report User / Listing | Reason, details, attachment | API-TRS-03 | FR-167 |
| WS-COM-08 | dialog | Payment Checkout | Razorpay Checkout (UPI QR, card, net banking, wallet), coupon | API-PAY-01, 02, 11 | FR-68, FR-30 |
| WS-PUB-01 | `/track/{token}` | Public Tracking (Thymeleaf) | Live map, ETA, timeline, masked driver/vehicle, delivery OTP display, delivered remarks | API-TRK-07 | FR-47, FR-57, FR-193 |
| WS-PUB-02 | `/verify/{code}` | Document Verification | Document type, number, issued date, valid/invalid, hash | API-DOC-05 | FR-192 |

### 6.2 Vehicle Owner Portal (`/owner`)

| Screen ID | Route | Name | Main contents | APIs | Requirements |
|-----------|-------|------|---------------|------|--------------|
| WS-OWN-01 | `/owner` | Owner Dashboard | Pending requests (with countdowns), active trips, today's earnings, document alerts, reliability score | API-REQ-03, API-TRP-01, API-PAY-08, API-TRS-02 | FR-71, FR-79 (owner view) |
| WS-OWN-02 | `/owner/vehicles` | My Vehicles | List, add/edit/deactivate, documents, status, maintenance log | API-FLT-01, 02, 05, 07, API-KYC-01 | FR-12, FR-13, FR-15, FR-16 |
| WS-OWN-03 | `/owner/vehicles/bulk` | Bulk Upload (vehicles/drivers) | Template download, upload, job result | API-FLT-06 | W17 |
| WS-OWN-04 | `/owner/drivers` | My Drivers | Invite, KYC status, link to vehicle, performance | API-FLT-03, 04 | FR-14 |
| WS-OWN-05 | `/owner/listings/new` | Create / Edit Listing | Vehicle, materials, quantity, FTL/PTL, price model, fixed/negotiable, inclusions, location (map), dates, routes, driver, **price suggestion panel** | API-LST-01, 03, 08, API-PRC-01, API-MST-01 | FR-90 – FR-100, FR-171, FR-177 |
| WS-OWN-06 | `/owner/listings` | My Listings | Active/paused/expired/pending review; pause/activate/renew/delete; feature (boost) | API-LST-02, 04, 09, API-MON-02 | FR-101, FR-103, FR-218 |
| WS-OWN-07 | `/owner/listings/bulk` | Bulk Listing | Select vehicles + common fields | API-LST-05 | FR-102 |
| WS-OWN-08 | `/owner/requests` | **Requests Inbox** | Tabs: New / On Hold / Decided; per request: customer, rating, pickup distance, drop, total km, material, qty, offered price, estimated earnings, **Accept / Reject (reason) / Will Be Back Soon**, live 30-min countdown, counter-offer | API-REQ-03 – 06, 08, WS `/user/queue/requests` | FR-110, FR-124, FR-125, FR-126, FR-135 – FR-142 |
| WS-OWN-09 | `/owner/loads` | Load Board & Suggestions | Matching loads with match score, return-load suggestions, send quote | API-LOAD-02, 03, API-PRC-04 | FR-29, FR-112, FR-122, FR-123, FR-174 |
| WS-OWN-10 | `/owner/return-load/{tripId}` | Return-Load Listing | Prompt answer (Yes / No / Later); pre-filled editable listing; pre-announce | API-TRP-13, API-LST-01 | FR-114 – FR-117, FR-119, FR-129 |
| WS-OWN-11 | `/owner/fleet-map` | Live Fleet Map | All vehicles, colour by status, click → trip | API-TRK-04, WS `/topic/fleet/{ownerId}` | FR-53 |
| WS-OWN-12 | `/owner/trips/{id}` | Trip Detail | Timeline, live map, assign/reassign driver, documents, incidents, transshipment, expenses, cancel (preview), chat/call | API-TRP-02, 03, 16, 19, 25, API-TRK-02, 03, API-DOC-01, API-CNL-01, 02, API-COM-01, 02 | FR-33, FR-48, FR-54, FR-181, FR-185 |
| WS-OWN-13 | `/owner/earnings` | Earnings, Escrow & Payouts | Escrow per trip, payouts, platform invoices, bank account | API-PAY-04, 05, 08, 09, API-MON-05 | FR-71, FR-159, FR-160, FR-221 |
| WS-OWN-14 | `/owner/expenses` | Expenses & Driver Advances | Expense list/approve, advances, settlement, FASTag, driver payments | API-EXP-01, 02, 05, 06 | FR-201 – FR-203, FR-206 |
| WS-OWN-15 | `/owner/reports` | Owner Reports | Trips, earnings, utilization, driver performance, fuel, profit, return-load utilization, response metrics; export | API-RPT-02, 04, 05, API-EXP-03, 04 | FR-87, FR-131, FR-144, FR-204, FR-205, FR-207 |
| WS-OWN-16 | `/owner/demand` | Demand Heatmap & Price Alerts | Heatmap (24/48/72 h), alerts per route | API-PRC-03, 05 | FR-173, FR-175 |
| WS-OWN-17 | `/owner/trust` | Reliability & Badges | Score breakdown, badges, warnings/sanctions | API-TRS-02 | FR-161, FR-162 |
| WS-OWN-18 | `/owner/claims` | Claims & Disputes | Claims against the owner, respond with evidence, cancellation disputes | API-CLM-02, 03, API-CNL-03 | FR-152, FR-195 |
| WS-OWN-19 | `/owner/plans` | Plans & Referral | Subscription plans, buy/renew, referral code | API-MON-01, 03 | FR-217, FR-219 |
| WS-OWN-20 | `/owner/settings` | Owner Settings | Auto-list return load, default pickup radius, home base, payout frequency | API-USR-02, API-PAY-09 | FR-118 |

### 6.3 Customer Portal (`/customer`)

| Screen ID | Route | Name | Main contents | APIs | Requirements |
|-----------|-------|------|---------------|------|--------------|
| WS-CUS-01 | `/customer` | Customer Home | Search box, post load, active shipments, pending requests | API-TRP-01, API-REQ-03 | FR-18 |
| WS-CUS-02 | `/customer/search` | Search Vehicles | Filters (location+radius, destination, date, material, qty, vehicle type, FTL/PTL, price), list + map, sort, return-load badge, saved searches | API-LST-06, 10 | FR-105, FR-106, FR-113, FR-120, FR-164 |
| WS-CUS-03 | `/customer/listings/{id}` | Listing Detail | Vehicle, owner badges & rating, materials, capacity, price breakdown, availability | API-LST-07, API-TRS-01, API-RAT-02 | FR-91, FR-107, FR-161 |
| WS-CUS-04 | `/customer/request/new` | Booking Request Form (≤ 5 steps) | 1 Pickup/drops (map, saved, multi-stop) · 2 Goods (material, qty, dims, handling, photos, value, restricted declaration) · 3 Schedule (instant/scheduled/recurring) · 4 Consignee · 5 Review (vehicle suggestion, price + taxes, typical price, insurance, counter-offer, approval note) | API-REQ-09, 01, API-PRC-02, API-CLM-05, API-FILE-01 | FR-18 – FR-25, FR-27, FR-31, FR-108, FR-109, FR-121, FR-170, FR-172, FR-198, NFR-08 |
| WS-CUS-05 | `/customer/loads` | My Loads & Quotes | Post load requirement, quotes received, accept quote | API-LOAD-01, 02, 04 | FR-29, FR-112 |
| WS-CUS-06 | `/customer/requests/{id}` | Request Status | Status chip, **30-min countdown when On Hold**, cancel request, alternatives on reject/expiry | API-REQ-02, 07, WS `/topic/request/{id}` | FR-133, FR-138, FR-140 |
| WS-CUS-07 | `/customer/shipments` | My Shipments | List with status filters | API-TRP-01 | FR-86 |
| WS-CUS-08 | `/customer/shipments/{id}` | Shipment Detail & Live Tracking | Live map, ETA, route, timeline, driver card (masked call), pickup OTP/QR, share link, alerts, modify, cancel with charge preview, chat | API-TRP-02, 14, 15, 16, 24, API-TRK-02, API-CNL-01, 02, API-COM-01, 02 | FR-26, FR-36, FR-39, FR-43 – FR-48, FR-52, FR-145 – FR-147 |
| WS-CUS-09 | `/customer/payments` | Payments & Escrow | Pay advance/balance, escrow status, invoices, refunds, wallet, loyalty | API-PAY-01, 04, 07, 10, API-MON-04 | FR-68 – FR-72, FR-153, FR-156, FR-160, FR-220 |
| WS-CUS-10 | `/customer/documents` | Trip Documents | LR, e-way bill, invoice, POD, pack download, bulk download | API-DOC-01, 02, 06 | FR-61, FR-190, W20 |
| WS-CUS-11 | `/customer/ratings` | Rate & Review | Rate owner/driver after delivery | API-RAT-01 | FR-74 |
| WS-CUS-12 | `/customer/claims` | Claims | Raise claim (within window), evidence, status | API-CLM-01, 02 | FR-194, FR-195, FR-199 |
| WS-CUS-13 | `/customer/reports` | Customer Reports | Shipment history, spend, on-time %; export; schedule | API-RPT-01, 04, 05 | FR-86, FR-89 |

### 6.4 Business Portal (`/business`)

| Screen ID | Route | Name | Main contents | APIs | Requirements |
|-----------|-------|------|---------------|------|--------------|
| WS-BIZ-01 | `/business/company` | Company & Users | Company profile (GSTIN), invite users, roles | API-BIZ-01 | FR-03, FR-208 |
| WS-BIZ-02 | `/business/approvals` | Approvals | Pending approvals, approve/reject, approval rules | API-BIZ-02 | FR-209 |
| WS-BIZ-03 | `/business/contracts` | Contract Rates | Preferred owners, lanes, rates, period | API-BIZ-03 | FR-210 |
| WS-BIZ-04 | `/business/billing` | Credit Billing | Credit limit, usage, monthly statements, pay | API-BIZ-04, API-PAY-01 | FR-69, FR-211 |
| WS-BIZ-05 | `/business/bulk` | Bulk Booking | Excel template, upload, results | API-BIZ-05 | FR-212 |
| WS-BIZ-06 | `/business/integrations` | API Keys & Webhooks | Create/rotate keys, webhook URLs, delivery logs | API-BIZ-06 | FR-213 |
| WS-BIZ-07 | `/business/cost-centres` | Cost Centres | Manage branches/cost centres | API-BIZ-07 | FR-214 |
| WS-BIZ-08 | `/business/dashboard` | Business Dashboard | Spend, on-time %, damage rate, top owners, lane costs | API-BIZ-08 | FR-215 |

### 6.5 Admin Portal (`/admin`)

| Screen ID | Route | Name | Main contents | APIs | Requirements |
|-----------|-------|------|---------------|------|--------------|
| WS-ADM-01 | `/admin` | Admin Dashboard | KPIs, charts | API-ADM-01 | FR-79 |
| WS-ADM-02 | `/admin/control-tower` | Control Tower | Live map of all trips, alert panel (SOS, incidents, delays, GPS lost, deviation), action buttons | API-ADM-02, API-TRK-04, WS `/topic/admin/control-tower` | FR-82, FR-180, W1 |
| WS-ADM-03 | `/admin/users` | Users / Owners / Drivers | Search, view, edit, approve, warn/suspend/block | API-ADM-05, API-TRS-06 | FR-80, FR-168, W2 |
| WS-ADM-04 | `/admin/vehicles` | Vehicles | Search, documents, status, duplicates | API-ADM-05 | FR-80, W2 |
| WS-ADM-05 | `/admin/kyc` | KYC Review Queue | Document viewer, approve/reject with reason | API-KYC-03, 04 | FR-08, FR-09, W3 |
| WS-ADM-06 | `/admin/moderation` | Listing Moderation | Pending/flagged listings, approve/reject | API-TRS-04 | FR-166, W3 |
| WS-ADM-07 | `/admin/trips` | Requests & Trips | Search, timeline, manual assign/re-offer, transshipment, incidents | API-TRP-26, 19, 25, API-REQ-03 | FR-35, FR-83, FR-181, W11 |
| WS-ADM-08 | `/admin/payments` | Payments, Escrow & Reconciliation | Payments, escrow states, overrides, settlement report | API-PAY-13, 14 | FR-154 – FR-158, W7, W8 |
| WS-ADM-09 | `/admin/payouts` | Payouts | Payout batches, failures, retry | API-PAY-12 | FR-71, W8 |
| WS-ADM-10 | `/admin/cancellations` | Cancellations & Disputes | Cancellations, applied rule, waive, disputes | API-CNL-04 | FR-152, W7 |
| WS-ADM-11 | `/admin/claims` | Claims | Claim queue, evidence, decision, settlement, SLA | API-CLM-04 | FR-195 – FR-200, W7 |
| WS-ADM-12 | `/admin/pricing` | Pricing & Commission | Fare rules, surge, min/max per lane, commission matrix | API-PRC-06, API-ADM-03 | FR-28, FR-73, FR-176, FR-216, W4 |
| WS-ADM-13 | `/admin/config` | System Configuration | All CFG keys by scope (hold duration, reminders, response window, advance %, claim window…) | API-ADM-03 | FR-143, FR-81, W4 |
| WS-ADM-14 | `/admin/cancellation-policy` | Cancellation Policy | CP-1 – CP-9 values per city/vehicle type, versions | API-ADM-10 | FR-150, W4 |
| WS-ADM-15 | `/admin/master-data` | Master Data | Vehicle types, materials, cities, reasons, restricted goods | API-ADM-04 | FR-13, FR-81, FR-170, W4 |
| WS-ADM-16 | `/admin/monetization` | Plans, Featured, Referral, Loyalty | Plan definitions, prices, rules | API-ADM-09 | FR-217 – FR-220, W5 |
| WS-ADM-17 | `/admin/fraud` | Fraud Alerts & Sanctions | Alerts, investigate, sanction | API-TRS-05, 06 | FR-165, FR-168, W6 |
| WS-ADM-18 | `/admin/reports` | Reports & Analytics | Revenue, commission, cancellations, delays, demand heatmap; schedules | API-RPT-03, 04, 05 | FR-88, FR-89, W18 |
| WS-ADM-19 | `/admin/tickets` | Support Tickets | Queue, SLA, assign, reply | API-SUP-03 | FR-76, FR-77, FR-167 |
| WS-ADM-20 | `/admin/content` | Content Management | FAQ, T&C/Privacy versions per language, grievance officer | API-ADM-08 | FR-78, LC-03, LC-11, LC-12, W10 |
| WS-ADM-21 | `/admin/roles` | Roles & Admin Users | Roles, permissions, admin users, MFA reset | API-ADM-06 | FR-84, W9 |
| WS-ADM-22 | `/admin/audit` | Audit Log | Search by user/entity/date, before/after | API-ADM-07 | FR-85, W9 |
| WS-ADM-23 | `/admin/notification-templates` | Notification Templates | Template per type/channel/language, preview | API-ADM-08 | FR-63, FR-64 |

---

## 7. API Catalogue (shared by Web & App)

> 📝 **Easy note:** base URL `https://api.transtrack.in`; all paths start with `/api/v1` unless shown. **Client** = who calls it: **W** web, **A** app, **P** public (no login), **S** system/partner/webhook. The LLD must write the full JSON request/response, validations and error codes for each row.

### 7.1 Identity, User, KYC, Files, Master Data

| API ID | Method & Path | Client | Purpose | Requirements |
|--------|---------------|--------|---------|--------------|
| API-AUTH-01 | `POST /auth/otp/send` | W A | Send OTP (login/register/forgot) | FR-01, FR-06 |
| API-AUTH-02 | `POST /auth/otp/verify` | W A | Verify OTP → tokens or `registrationRequired` | FR-01 |
| API-AUTH-03 | `POST /auth/register` | W A | Complete sign-up with name + role(s) | FR-02 |
| API-AUTH-04 | `POST /auth/token/refresh` | W A | Rotate refresh token | NFR-04 |
| API-AUTH-05 | `POST /auth/logout` | W A | Logout this device | FR-05 |
| API-AUTH-06 | `POST /auth/logout-all` | W A | Logout all devices | FR-05 |
| API-AUTH-07 | `POST /auth/admin/login` | W | Admin email + password + TOTP | FR-84 |
| API-AUTH-08 | `POST /auth/social` | W A | Google/Apple sign-in linked to the phone (optional) | FR-01 |
| API-USR-01 | `GET /me` | W A | Current user, roles, flags | FR-04 |
| API-USR-02 | `PUT /me` | W A | Update profile, language, settings (e.g., auto-list) | FR-04, FR-07, FR-118 |
| API-USR-03 | `GET/POST/PUT/DELETE /me/addresses` | W A | Saved addresses | FR-04, FR-19 |
| API-USR-04 | `GET/PUT /me/notification-preferences` | W A | Preferences | FR-66 |
| API-USR-05 | `POST/DELETE /me/devices` | A | Register FCM token, device info | FR-63 |
| API-USR-06 | `DELETE /me` | W A | Account deletion request | LC-04 |
| API-USR-07 | `GET/POST /me/consents` | W A | Policy acceptance, location consent | LC-01, LC-03 |
| API-USR-08 | `POST /me/data-requests` | W A | Data access/correction (DPDP) | LC-05 |
| API-KYC-01 | `POST /kyc/documents` | W A | Add document (file ID, type, number, expiry) | FR-08, FR-09 |
| API-KYC-02 | `GET /kyc/documents` | W A | My documents + status + expiry | FR-10 |
| API-KYC-03 | `GET /admin/kyc/queue` | W | Review queue | FR-08, W3 |
| API-KYC-04 | `POST /admin/kyc/documents/{id}/decision` | W | Approve/reject | FR-08, FR-09 |
| API-KYC-05 | `POST /kyc/verify/{type}` | W A | Auto-verify (VAHAN/SARATHI/DigiLocker) | LC-09 |
| API-FILE-01 | `POST /files/upload-url` | W A | Pre-signed S3 upload URL | FR-24, FR-40, FR-58 |
| API-FILE-02 | `GET /files/{id}/download-url` | W A | Short-lived download URL (audited for KYC) | LC-06 |
| API-MST-01 | `GET /master/{type}` | W A | Master lists (vehicle types, materials, reasons…) | FR-13, FR-92 |

### 7.2 Fleet, Listing, Load Board, Requests

| API ID | Method & Path | Client | Purpose | Requirements |
|--------|---------------|--------|---------|--------------|
| API-FLT-01 | `GET/POST /vehicles` | W A | List / add vehicles | FR-12 |
| API-FLT-02 | `GET/PUT/DELETE /vehicles/{id}` | W A | View / edit / deactivate | FR-12 |
| API-FLT-03 | `GET/POST /drivers` | W A | List / invite drivers | FR-14 |
| API-FLT-04 | `PUT /vehicles/{id}/driver` | W A | Link driver to vehicle | FR-14 |
| API-FLT-05 | `PUT /vehicles/{id}/status` | W A | Maintenance / inactive | FR-15 |
| API-FLT-06 | `POST /vehicles/bulk` | W | Bulk upload vehicles/drivers (Excel) | W17 |
| API-FLT-07 | `GET/POST /vehicles/{id}/maintenance` | W A | Maintenance log | FR-16 |
| API-LST-01 | `POST /listings` | W A | Create listing (REGULAR / RETURN_LOAD), draft or publish | FR-90 – FR-100, FR-116 |
| API-LST-02 | `GET /listings/mine` | W A | My listings | FR-101 |
| API-LST-03 | `GET/PUT /listings/{id}` | W A | View / edit | FR-101, FR-117 |
| API-LST-04 | `POST /listings/{id}/pause` · `/activate` · `DELETE /listings/{id}` | W A | Pause / activate / delete | FR-101 |
| API-LST-05 | `POST /listings/bulk` | W | Bulk listing | FR-102 |
| API-LST-06 | `GET /listings/search` | W A | Geo search + filters + sort | FR-105, FR-106, FR-120 |
| API-LST-07 | `GET /listings/{id}/public` | W A | Listing detail for customers | FR-107 |
| API-LST-08 | `PUT /listings/{id}/driver` | W A | Assign driver to listing | FR-100 |
| API-LST-09 | `POST /listings/{id}/renew` | W A | Renew expired listing | FR-103 |
| API-LST-10 | `GET/POST/DELETE /saved-searches` | W A | Saved searches & alerts | FR-113 |
| API-LOAD-01 | `POST /loads` | W A | Post load requirement | FR-112 |
| API-LOAD-02 | `GET /loads/mine` · `GET /loads/matching` | W A | Customer's loads / owner's matching loads | FR-112, FR-122 |
| API-LOAD-03 | `POST /loads/{id}/quotes` | W A | Owner sends quote | FR-29 |
| API-LOAD-04 | `POST /loads/{id}/quotes/{quoteId}/accept` | W A | Customer accepts quote → shipment | FR-29 |
| API-REQ-01 | `POST /listings/{id}/requests` | W A | Send booking / pickup request | FR-108, FR-121 |
| API-REQ-02 | `GET /requests/{id}` | W A | Request detail incl. countdown fields | FR-125, FR-138 |
| API-REQ-03 | `GET /requests?as=owner\|customer&status=` | W A | Requests inbox / my requests | FR-110 |
| API-REQ-04 | `POST /requests/{id}/accept` | W A | **Accept** | FR-110, FR-124, FR-135 |
| API-REQ-05 | `POST /requests/{id}/reject` | W A | **Reject** (+ reason) | FR-135, FR-142 |
| API-REQ-06 | `POST /requests/{id}/hold` | W A | **Will Be Back Soon** (30-min hold) | FR-136, FR-137 |
| API-REQ-07 | `POST /requests/{id}/cancel` | W A | Customer cancels request | FR-138, CP-1 |
| API-REQ-08 | `POST /requests/{id}/counter-offers` · `/counter-offers/{cid}/respond` | W A | Counter-offer | FR-96 |
| API-REQ-09 | `POST /requests/quote` | W A | Pre-check fit + vehicle suggestion + price/distance/time + taxes | FR-21, FR-22, FR-31, FR-109 |

### 7.3 Trips, Tracking, Communication

| API ID | Method & Path | Client | Purpose | Requirements |
|--------|---------------|--------|---------|--------------|
| API-TRP-01 | `GET /trips?as=customer\|owner\|driver&status=` | W A | Trip list | FR-86 |
| API-TRP-02 | `GET /trips/{id}` | W A | Trip detail, driver card (masked) | FR-36 |
| API-TRP-03 | `PUT /trips/{id}/assignment` | W A | Owner assigns/reassigns driver & vehicle | FR-33, FR-100 |
| API-TRP-04 | `POST /trips/{id}/driver-ack` | A | Driver accepts/declines assignment | FR-34 |
| API-TRP-05 | `POST /trips/{id}/start` | A | Start trip (tracking on) | FR-44 |
| API-TRP-06 | `POST /trips/{id}/arrived-pickup` | A | Arrived at pickup (geofence check) | FR-38, FR-41 |
| API-TRP-07 | `POST /trips/{id}/pickup/verify-otp` | A | Verify pickup OTP / QR | FR-39 |
| API-TRP-08 | `POST /trips/{id}/pickup/confirm` | A | Photos, count, loading confirmation, weighbridge | FR-40, FR-188, FR-189 |
| API-TRP-09 | `POST /trips/{id}/issues` | A W | Pickup/delivery issue report | FR-42, FR-62 |
| API-TRP-10 | `POST /trips/{id}/arrived-drop` | A | Arrived at drop (geofence check) | FR-56 |
| API-TRP-11 | `POST /trips/{id}/delivery/verify-otp` | A | Verify delivery OTP | FR-57 |
| API-TRP-12 | `POST /trips/{id}/pod` | A | POD: receiver, signature, photos, remarks, partial/returned qty | FR-58, FR-59, FR-193 |
| API-TRP-13 | `POST /trips/{id}/return-load` | W A | Owner answers the return-load prompt | FR-114, FR-115 |
| API-TRP-14 | `POST /trips/{id}/share-links` | W A | Create public tracking link | FR-47 |
| API-TRP-15 | `GET /trips/{id}/handover-code` | W A | Customer's pickup OTP/QR | FR-39 |
| API-TRP-16 | `GET /trips/{id}/timeline` | W A | Status timeline | FR-48 |
| API-TRP-17 | `POST /trips/{id}/incidents` | A W | Report incident | FR-178, FR-179 |
| API-TRP-18 | `POST /trips/{id}/sos` | A | SOS | FR-67, FR-180 |
| API-TRP-19 | `POST /trips/{id}/transshipments` · `/transshipments/{tid}/handover` | W A | Replacement vehicle + handover OTP/photos | FR-181 |
| API-TRP-20 | `POST /trips/{id}/delivery-otp/resend` | A W | Resend consignee OTP | FR-57 |
| API-TRP-21 | `GET /help-points?lat=&lng=&type=` | A | Nearby mechanics, hospitals, police | FR-183 |
| API-TRP-22 | `POST /trips/{id}/selfie-check` | A | Driver selfie face match | FR-169 |
| API-TRP-23 | `GET /drivers/me/trips/current` | A | Driver's current/next trip | FR-34 |
| API-TRP-24 | `PATCH /trips/{id}` | W A | Modify before pickup | FR-26 |
| API-TRP-25 | `PUT /trips/{id}/incidents/{iid}` | W | Resolve incident, cost bearer | FR-184, FR-185 |
| API-TRP-26 | `POST /admin/trips/{id}/assign` | W | Admin manual assign / re-offer | FR-35, FR-83 |
| API-TRK-01 | `POST /tracking/trips/{tripId}/pings` | A | Batch GPS pings (online/offline) | FR-44, FR-49 |
| API-TRK-02 | `GET /tracking/trips/{tripId}/live` | W A | Latest location, ETA, route, remaining km | FR-43, FR-45, FR-46 |
| API-TRK-03 | `GET /tracking/trips/{tripId}/history` | W A | Replay / breadcrumb (all legs) | FR-45, FR-54, FR-182 |
| API-TRK-04 | `GET /tracking/fleet` | W A | Owner/admin fleet positions | FR-53 |
| API-TRK-05 | `WS /ws` (STOMP) | W A | Topics: trip location, fleet, request, control tower, chat | FR-43, FR-138 |
| API-TRK-06 | `POST /tracking/duty` | A | Driver on/off duty | LC-01, NFR-05 |
| API-TRK-07 | `GET /track/{token}` + `GET /public/track/{token}` | P | Public tracking page & data | FR-47 |
| API-TRK-08 | `POST /tracking/devices/{provider}/pings` | S | Telematics GPS device ingest | FR-17, FR-50 |
| API-TRK-09 | `POST /tracking/trips/{tripId}/sensors` | S A | IoT temperature/humidity | FR-55 |
| API-NOT-01 | `GET /notifications` | W A | In-app inbox | FR-63 |
| API-NOT-02 | `POST /notifications/{id}/read` | W A | Mark read | FR-63 |
| API-NOT-03 | `POST /webpush/subscriptions` | W | Browser push subscription | FR-132 |
| API-COM-01 | `POST /trips/{id}/masked-call` | W A | Get masked number | FR-65, FR-36 |
| API-COM-02 | `GET/POST /trips/{id}/chat/messages` | W A | In-trip chat | FR-65 |

### 7.4 Money, Policy, Claims, Documents, Pricing, Trust

| API ID | Method & Path | Client | Purpose | Requirements |
|--------|---------------|--------|---------|--------------|
| API-PAY-01 | `POST /payments/orders` | W A | Create gateway order (advance, balance, subscription, insurance, credit bill) | FR-68, FR-153 |
| API-PAY-02 | `POST /payments/verify` | W A | Client-side payment verification | FR-68 |
| API-PAY-03 | `POST /payments/webhooks/razorpay` | S | Gateway webhook (source of truth) | FR-154, LC-07 |
| API-PAY-04 | `GET /escrow/{shipmentId}` | W A | Escrow status | FR-160 |
| API-PAY-05 | `POST /escrow/{shipmentId}/driver-advance` | W A | Driver advance from escrow | FR-159 |
| API-PAY-06 | `POST /trips/{id}/cash-collections` | A | Record COD / to-pay balance | FR-60, FR-156 |
| API-PAY-07 | `GET /invoices` · `GET /invoices/{id}/pdf` | W A | Invoices | FR-70 |
| API-PAY-08 | `GET /earnings` · `GET /payouts` | W A | Owner earnings & payouts | FR-71 |
| API-PAY-09 | `GET/PUT /me/bank-accounts` | W A | Payout bank account (penny-drop) | FR-71 |
| API-PAY-10 | `GET /wallet` | W A | Wallet, credits, refunds | FR-72 |
| API-PAY-11 | `POST /coupons/validate` | W A | Coupon / discount validation | FR-30 |
| API-PAY-12 | `GET/POST /admin/payouts` | W | Payout batches, retry | FR-71, W8 |
| API-PAY-13 | `POST /admin/escrow/{id}/override` | W | Freeze/release override (audited) | FR-158, W7 |
| API-PAY-14 | `GET /admin/reconciliation` | W | Settlement reconciliation | W8 |
| API-CNL-01 | `GET /cancellations/preview?requestId=\|tripId=` | W A | Charge preview | FR-146 |
| API-CNL-02 | `POST /cancellations` | W A | Cancel with reason | FR-26, FR-145, FR-147 |
| API-CNL-03 | `POST /cancellations/{id}/disputes` | W A | Dispute a charge | FR-152 |
| API-CNL-04 | `POST /admin/cancellations/{id}/waive` | W | Waive charge | FR-152 |
| API-CLM-01 | `POST /claims` | W A | Raise claim | FR-194 |
| API-CLM-02 | `GET /claims` · `GET /claims/{id}` | W A | Claims list/detail | FR-195 |
| API-CLM-03 | `POST /claims/{id}/owner-response` | W A | Owner response + evidence | FR-195 |
| API-CLM-04 | `POST /admin/claims/{id}/decision` | W | Decide & settle | FR-195, FR-197 |
| API-CLM-05 | `POST /insurance/quotes` · `POST /insurance/policies` | W A | Goods insurance quote & purchase | FR-27, FR-198 |
| API-DOC-01 | `GET /trips/{id}/documents` | W A | Trip documents | FR-190 |
| API-DOC-02 | `GET /trips/{id}/documents/pack` | W A | Merged PDF pack | FR-190 |
| API-DOC-03 | `POST /trips/{id}/eway-bills` | W A | Generate/attach/update e-way bill | FR-187 |
| API-DOC-04 | `GET /drivers/me/wallet` | A | Driver document wallet | FR-191 |
| API-DOC-05 | `GET /verify/{code}` | P | QR verification page | FR-192 |
| API-DOC-06 | `POST /documents/bulk-download` | W | Zip of many trips' documents | W20 |
| API-PRC-01 | `POST /pricing/suggest` | W A | Suggested price range for listing | FR-171 |
| API-PRC-02 | `GET /pricing/typical` | W A | Typical route price for customer | FR-172 |
| API-PRC-03 | `GET /demand/heatmap` | W A | Demand heatmap cells | FR-173 |
| API-PRC-04 | `GET /demand/return-load-suggestions?tripId=` | W A | Open loads near destination | FR-174 |
| API-PRC-05 | `GET/PUT /me/price-alerts` | W A | Price alert routes | FR-175 |
| API-PRC-06 | `GET/POST/PUT /admin/pricing-rules` | W | Fare rules, surge, min/max | FR-28, FR-176 |
| API-TRS-01 | `GET /users/{id}/trust` | W A | Public badges & score band | FR-161 |
| API-TRS-02 | `GET /me/reliability` | W A | My score breakdown, warnings | FR-162, FR-163 |
| API-TRS-03 | `POST /reports` | W A | Report user/listing | FR-167 |
| API-TRS-04 | `GET /admin/moderation` · `POST /admin/moderation/{id}/decision` | W | Listing moderation | FR-166 |
| API-TRS-05 | `GET /admin/fraud-alerts` · `POST /admin/fraud-alerts/{id}/action` | W | Fraud alerts | FR-165 |
| API-TRS-06 | `POST /admin/users/{id}/sanctions` | W | Warn/suspend/block | FR-151, FR-168 |

### 7.5 Expenses, Business, Monetization, Ratings, Support, Admin, Reports

| API ID | Method & Path | Client | Purpose | Requirements |
|--------|---------------|--------|---------|--------------|
| API-EXP-01 | `GET/POST /trips/{id}/expenses` | W A | Trip expenses (+receipt) | FR-201 |
| API-EXP-02 | `GET/POST /driver-advances` · `/driver-advances/{id}/settle` | W A | Driver advances & settlement | FR-203 |
| API-EXP-03 | `GET /reports/owner/profit` | W A | Profit & fuel efficiency | FR-204, FR-205 |
| API-EXP-04 | `GET /expenses/export?format=xlsx\|tally` | W | Export | FR-207 |
| API-EXP-05 | `GET /vehicles/{id}/tolls` | W A | FASTag toll transactions | FR-202 |
| API-EXP-06 | `GET/POST /drivers/{id}/payments` | W | Driver salary/statements | FR-206 |
| API-BIZ-01 | `GET/PUT /company` · `GET/POST/PUT /company/users` | W | Company & users | FR-03, FR-208 |
| API-BIZ-02 | `GET /company/approvals` · `POST /company/approvals/{id}/decision` · `GET/PUT /company/approval-rules` | W A | Approvals | FR-209 |
| API-BIZ-03 | `GET/POST/PUT /company/contracts` | W | Contract rates | FR-210 |
| API-BIZ-04 | `GET /company/billing` | W | Credit & statements | FR-211 |
| API-BIZ-05 | `POST /company/bulk-bookings` | W | Bulk booking | FR-212 |
| API-BIZ-06 | `GET/POST/DELETE /company/api-keys` · `/company/webhooks` | W | Partner keys & webhooks | FR-213 |
| API-BIZ-07 | `GET/POST/PUT /company/cost-centres` | W | Cost centres | FR-214 |
| API-BIZ-08 | `GET /company/dashboard` | W | Business dashboard | FR-215 |
| API-BIZ-09 | `/partner/v1/bookings`, `/partner/v1/bookings/{id}/status`, `/tracking`, `/documents` | S | Partner (ERP) API | FR-213 |
| API-MON-01 | `GET /plans` · `POST /subscriptions` | W A | Plans & subscribe | FR-217 |
| API-MON-02 | `POST /listings/{id}/feature` | W A | Boost listing | FR-218 |
| API-MON-03 | `GET /me/referral` · `POST /referrals/apply` | W A | Referral | FR-219 |
| API-MON-04 | `GET /me/loyalty` · `POST /me/loyalty/redeem` | W A | Loyalty points | FR-220 |
| API-MON-05 | `GET /me/platform-invoices` | W A | Commission/subscription invoices | FR-221 |
| API-RAT-01 | `POST /trips/{id}/ratings` | W A | Rate | FR-74, FR-75 |
| API-RAT-02 | `GET /users/{id}/ratings` | W A | Ratings list | FR-107 |
| API-SUP-01 | `GET/POST /tickets` · `/tickets/{id}/messages` | W A | Support tickets | FR-76, FR-77 |
| API-SUP-02 | `GET /faq?lang=` | W A | FAQ | FR-78 |
| API-SUP-03 | `GET/PUT /admin/tickets` | W | Ticket queue | FR-77 |
| API-ADM-01 | `GET /admin/dashboard` | W | KPIs | FR-79 |
| API-ADM-02 | `GET /admin/control-tower` | W | Trips + alerts snapshot | FR-82 |
| API-ADM-03 | `GET/PUT /admin/config` | W | System configuration (CFG) | FR-81, FR-143 |
| API-ADM-04 | `GET/POST/PUT /admin/master/{type}` | W | Master data | FR-81 |
| API-ADM-05 | `GET/PUT /admin/users` · `/admin/vehicles` | W | User & vehicle management | FR-80 |
| API-ADM-06 | `GET/POST/PUT /admin/roles` · `/admin/admin-users` | W | RBAC | FR-84 |
| API-ADM-07 | `GET /admin/audit-logs` | W | Audit log | FR-85 |
| API-ADM-08 | `GET/POST/PUT /admin/content` · `/admin/notification-templates` | W | CMS & templates | LC-03, LC-11 |
| API-ADM-09 | `GET/POST/PUT /admin/plans` | W | Monetization config | FR-217 |
| API-ADM-10 | `GET/POST /admin/cancellation-policies` | W | Cancellation policy versions | FR-150 |
| API-RPT-01 | `GET /reports/customer/{type}` | W A | Customer reports | FR-86 |
| API-RPT-02 | `GET /reports/owner/{type}` | W A | Owner reports | FR-87 |
| API-RPT-03 | `GET /reports/admin/{type}` | W | Admin reports | FR-88 |
| API-RPT-04 | `GET /reports/{type}/export?format=` | W | Export XLSX/PDF | FR-86 |
| API-RPT-05 | `GET/POST/DELETE /report-schedules` | W | Scheduled reports | FR-89 |

## 8. Data Model: Table Catalogue

> 📝 **Easy note:** common columns on **every** table: `id (UUID v7)`, `created_at`, `created_by`, `updated_at`, `updated_by`, `version` (optimistic lock). Soft-delete (`deleted_at`) only where noted. The LLD must turn each row below into DDL (types, NOT NULL, FK, indexes) as a Flyway script `V{n}__{module}_{table}.sql`.

| Table (T-) | Module | Key columns (besides the common ones) | Key indexes / notes |
|------------|--------|----------------------------------------|---------------------|
| T-users | M01 | phone (unique), name, email, photo_file_id, language, status {ACTIVE, SUSPENDED, BLOCKED, DELETED}, deleted_at | unique(phone) |
| T-user_roles | M01 | user_id, role, company_id? | unique(user_id, role, company_id) |
| T-otp_challenges | M01 | phone, purpose, otp_hash, expires_at, attempts | TTL cleanup |
| T-refresh_tokens | M01 | user_id, device_id, token_hash, expires_at, revoked_at | index(user_id) |
| T-devices | M01/M13 | user_id, platform, app, fcm_token, app_version, last_seen_at | index(user_id) |
| T-addresses | M02 | user_id, label, address_text, point geography, contact_name, contact_phone | GiST(point) |
| T-notification_prefs | M02/M13 | user_id, type, channel, enabled | unique(user_id, type, channel) |
| T-consents | M02 | user_id, consent_type, policy_version, accepted_at, device, ip | index(user_id) |
| T-data_requests | M02 | user_id, type {ACCESS, CORRECTION, ERASURE}, status, due_at, result_file_id | |
| T-content_pages | M02/M24 | key (TNC, PRIVACY, REFUND, RESTRICTED, GRIEVANCE, FAQ_*), language, version, body, published_at | unique(key, language, version) |
| T-kyc_documents | M03 | subject_type {USER, VEHICLE}, subject_id, doc_type, doc_number_enc, file_id, expiry_date, status, reject_reason, verified_by, source {AUTO, MANUAL} | index(subject_type, subject_id), index(expiry_date) |
| T-files | Common | owner_id, s3_key, content_type, size, sha256, category, encrypted | |
| T-vehicles | M04 | owner_id, reg_number (unique), category, body_type, capacity_kg, capacity_m3, status, verified, home_base_point | unique(reg_number) |
| T-drivers | M04 | user_id, owner_id, dl_class, verified, emergency_contact | |
| T-vehicle_driver_links | M04 | vehicle_id, driver_id, from, to | |
| T-maintenance_logs | M04 | vehicle_id, type, date, odometer, cost, next_due | |
| T-telematics_devices | M04/M11 | vehicle_id, provider, device_id, active | unique(provider, device_id) |
| T-bulk_jobs | M04/M21 | type, file_id, status, total, success, failed, result_file_id | |
| T-master_data | M05 | type, code, labels_json, sort, active, attributes_json | unique(type, code) |
| T-system_config | M05 | key, scope, scope_value, value_json, valid_from | unique(key, scope, scope_value, valid_from) |
| T-owner_settings | M09 | owner_id, auto_list_return_load, default_radius_km, payout_frequency, home_base_point | |
| T-listings | M06/M09 | see M06 field list | GiST(available_location), index(status, available_from, available_until) |
| T-listing_materials | M06 | listing_id, material_code | |
| T-listing_routes | M06 | listing_id, to_city_code / to_point | |
| T-saved_searches | M06 | user_id, criteria_json, alert_enabled | |
| T-load_requirements | M07 | customer_id, material, qty, from_point, to_point, date_from, date_to, budget, status | GiST(from_point) |
| T-quotes | M07 | load_id, owner_id, listing_id, price, valid_until, status | |
| T-booking_requests | M08 | see M08 field list | index(listing_id, status), index(customer_id), index(hold_expires_at) |
| T-request_events | M08 | request_id, from_status, to_status, actor_id, reason, at | append-only |
| T-counter_offers | M08 | request_id, by_party, price, round, expires_at, status | |
| T-approvals | M08/M21 | request_id, company_id, approver_id, status, decided_at | |
| T-shipments | M10 | request_id, customer_id, owner_id, status, fare_breakdown_json, consignee, goods_json | |
| T-shipment_stops | M08/M10 | shipment_id / request_id, seq, type {PICKUP, DROP}, point, address, contact | |
| T-trips | M10 | shipment_id, leg_no, vehicle_id, driver_id, status, pickup_otp_hash, delivery_otp_hash, otp_attempts, planned_route_polyline, started_at, picked_at, delivered_at, waiting_minutes | index(driver_id, status), index(vehicle_id, status) |
| T-trip_events | M10 | trip_id, status, at, point, actor | timeline (FR-48) |
| T-trip_photos | M10 | trip_id, stage {PICKUP, DROP, INCIDENT, HANDOVER}, file_id, taken_at, point | |
| T-pods | M10 | trip_id, receiver_name, signature_file_id, remarks, delivered_qty, returned_qty, reason, point, at | |
| T-trip_issues | M10 | trip_id, stage, issue_type, note, files, status | |
| T-share_links | M11 | trip_id, token (unique), created_by, expires_at, revoked | unique(token) |
| T-location_pings | M11 | trip_id, vehicle_id, ts, lat, lng, speed, heading, accuracy, is_mock, source {APP, DEVICE, SIM} | **Timescale hypertable** on ts; index(trip_id, ts) |
| T-duty_sessions | M11 | driver_id, on_at, off_at | |
| T-geofences | M11 | trip_id, type, center, radius_m | |
| T-tracking_alerts | M11 | trip_id, type {DEVIATION, LONG_STOP, OVERSPEED, GPS_LOST, GEOFENCE}, at, point, resolved | |
| T-sensor_readings | M11 | trip_id, ts, temperature, humidity | hypertable |
| T-incidents | M12 | trip_id, type, note, point, status, resolution, cost_bearer | |
| T-transshipments | M12 | shipment_id, from_trip_id, to_trip_id, reason, handover_at, cost_bearer, extra_cost | |
| T-emergency_contacts | M12 | user_id, name, phone | |
| T-notifications | M13 | user_id, type, title, body, data_json, channels_sent, read_at | index(user_id, created_at) |
| T-notification_templates | M13 | type, channel, language, subject, body, version | |
| T-chat_messages | M13 | trip_id, sender_id, text, file_id, at | |
| T-masked_calls | M13 | trip_id, caller_id, callee_id, virtual_number, expires_at | |
| T-payments | M14 | shipment_id / purpose, payer_id, amount, currency, method, gateway_order_id, gateway_payment_id, status | unique(gateway_payment_id) |
| T-escrows | M14 | shipment_id (unique), total, advance_pct, held, released, refunded, status, release_due_at | |
| T-escrow_ledger | M14 | escrow_id, entry_type, debit_account, credit_account, amount, ref | append-only |
| T-refunds | M14 | payment_id, amount, reason, gateway_refund_id, status | |
| T-invoices | M14 | number (unique per FY), type {FREIGHT, COMMISSION, SUBSCRIPTION, CREDIT_STATEMENT}, party_id, lines_json, gst_json, pdf_file_id | |
| T-payouts | M14 | owner_id, period, amount, status, gateway_transfer_id | |
| T-bank_accounts | M14 | user_id, account_enc, ifsc, verified, linked_account_id | |
| T-wallets / T-wallet_txns | M14 | user_id, balance / wallet_id, type, amount, ref | |
| T-coupons | M14 | code, rule_json, valid_from, valid_to, usage_limit | |
| T-cash_collections | M14 | trip_id, amount, mode {CASH, TO_PAY}, collected_by, at | |
| T-cancellations | M15 | request_id/trip_id, actor, reason_code, rule_code (CP-n), policy_version, charge, penalty, beneficiary | |
| T-cancellation_policies | M15 | version, city, vehicle_type, rules_json, active_from | |
| T-cancellation_disputes | M15 | cancellation_id, evidence, status, decision | |
| T-claims | M16 | shipment_id, type, amount_claimed, status, decision, settled_amount, insurer_ref, sla_due_at | |
| T-claim_evidence | M16 | claim_id, source {AUTO, CUSTOMER, OWNER}, ref_type, ref_id / file_id | |
| T-insurance_policies | M16 | shipment_id, insurer, policy_no, premium, sum_insured, certificate_file_id | |
| T-transport_documents | M17 | trip_id, type {LR, EWAY, INVOICE, POD, WEIGHBRIDGE, INSURANCE, PACK}, number, file_id, qr_code, hash | unique(qr_code) |
| T-eway_bills | M17 | trip_id, ewb_no, valid_until, part_b_vehicle, status | |
| T-pricing_rules | M18 | lane/city, vehicle_type, base, per_km, per_kg, waiting_rate, surge, min, max, valid_from | |
| T-price_history | M18 | lane, vehicle_type, material, price_per_km, accepted_at | index(lane, vehicle_type, accepted_at) |
| T-demand_snapshots | M18 | h3_cell, window, open_loads, open_requests, computed_at | |
| T-price_alerts | M18 | owner_id, route, threshold | |
| T-reliability_scores | M19 | user_id, role, score, components_json, computed_at | |
| T-badges | M19 | user_id, badge, since | |
| T-fraud_alerts | M19 | rule, subject_type, subject_id, details_json, status | |
| T-user_reports | M19 | reporter_id, subject_type, subject_id, reason, details, status | |
| T-moderation_queue | M19 | listing_id, reason, status, decided_by | |
| T-sanctions | M19 | user_id / vehicle_id, type {WARN, SUSPEND, BLOCK}, until, reason | |
| T-expenses | M20 | trip_id, vehicle_id, by_user, category, amount, receipt_file_id, approved | |
| T-driver_advances | M20 | trip_id, driver_id, amount, mode, settled_amount, status | |
| T-toll_transactions | M20 | vehicle_id, trip_id, plaza, amount, at, source | |
| T-driver_payments | M20 | driver_id, period, type, amount, deductions, statement_file_id | |
| T-companies | M21 | name, gstin, billing_address, status | |
| T-company_users | M21 | company_id, user_id, role, cost_centre_id | |
| T-approval_rules | M21 | company_id, rule_json | |
| T-contracts / T-contract_lanes | M21 | company_id, owner_id, from, to / contract_id, lane, vehicle_type, rate | |
| T-credit_accounts / T-billing_statements | M21 | company_id, limit, used / period, amount, due_at, status | |
| T-api_clients / T-webhooks | M21 | company_id, key_hash, scopes / url, secret_enc, events | |
| T-cost_centres | M21 | company_id, code, name | |
| T-plans / T-subscriptions | M22 | name, price, benefits_json / owner_id, plan_id, start, end, status | |
| T-featured_listings | M22 | listing_id, from, until, payment_id | |
| T-referrals / T-loyalty_points | M22 | code, referrer_id, referee_id, rewarded / user_id, points, source | |
| T-platform_invoices | M22 | owner_id, invoice_id, type | |
| T-ratings | M23 | trip_id, from_user, to_user, stars, comment | unique(trip_id, from_user) |
| T-tickets / T-ticket_messages | M23 | user_id, category, trip_id, priority, status, sla_due_at / ticket_id, sender, text, files | |
| T-faqs | M23 | language, question, answer, sort | |
| T-audit_logs | M24 | actor_id, action, entity, entity_id, before_json, after_json, ip, at | append-only, partition by month |
| T-roles / T-permissions | M24 | code, name / role_code, permission | |
| T-report_schedules | M25 | user_id, report_type, params_json, cron, format, recipients | |
| T-idempotency_keys | Common | key, user_id, response_hash, expires_at | unique(key, user_id) |
| T-outbox_events | Common | aggregate, event_type, payload_json, published_at | index(published_at nulls first) |
| QRTZ_* | Quartz | standard Quartz tables | clustered |

---

## 9. Status & Enum Catalogue

| # | Entity | Values (allowed transitions in the LLD state machine) |
|---|--------|---------------------------------------------------------|
| 9.1 | **Booking request** | `PENDING_APPROVAL → REQUESTED`; `REQUESTED → ACCEPTED / REJECTED / ON_HOLD / CANCELLED / EXPIRED / AUTO_DECLINED`; `ON_HOLD → ACCEPTED / REJECTED / CANCELLED / EXPIRED / AUTO_DECLINED` (never auto-accept) |
| 9.2 | Listing | `DRAFT → PENDING_REVIEW → ACTIVE ⇄ PAUSED → BOOKED → EXPIRED / DELETED` |
| 9.3 | Vehicle | `AVAILABLE, LISTED, BOOKED, ON_TRIP, AVAILABLE_FOR_RETURN_LOAD, UNDER_MAINTENANCE, INACTIVE` |
| 9.4 | Trip | `CREATED → DRIVER_ASSIGNED → EN_ROUTE_TO_PICKUP → ARRIVED_AT_PICKUP → PICKED_UP → IN_TRANSIT → ARRIVED_AT_DROP → DELIVERED → COMPLETED`; exceptions `CANCELLED, PICKUP_FAILED, DELIVERY_FAILED, RETURNED, ON_HOLD_INCIDENT, TRANSSHIPPED, DISPUTED, CLAIM_OPEN` |
| 9.5 | Escrow | `PENDING → HELD → PARTIALLY_RELEASED → RELEASED`; `FROZEN`; `REFUNDED`; `CANCELLED_UNPAID` |
| 9.6 | KYC document | `UPLOADED → AUTO_VERIFIED / UNDER_REVIEW → APPROVED / REJECTED → EXPIRED` |
| 9.7 | Claim | `RAISED → UNDER_REVIEW → OWNER_RESPONSE → DECIDED (APPROVED / PARTIAL / REJECTED) → SETTLED → CLOSED` |
| 9.8 | Load requirement | `OPEN → QUOTED → BOOKED / EXPIRED / CANCELLED` |
| 9.9 | Ticket | `OPEN → IN_PROGRESS → WAITING_USER → RESOLVED → CLOSED` |
| 9.10 | Payout | `SCHEDULED → PROCESSING → PAID / FAILED → RETRIED` |
| 9.11 | Return-load prompt answer | `YES, NO, LATER` |
| 9.12 | Reject reasons (FR-142) | `PRICE_TOO_LOW, ROUTE_NOT_PREFERRED, MATERIAL_NOT_SUITABLE, VEHICLE_OR_DRIVER_NOT_AVAILABLE, OTHER` |

---

## 10. Event Catalogue (Kafka)

> 📝 **Easy note:** events are written to `T-outbox_events` inside the business transaction, then published. The topic key = aggregate ID (keeps the order per request/trip). The payload is JSON with `eventId, type, occurredAt, version, data`.

| Event | Topic | Producer | Main consumers | Payload (key fields) |
|-------|-------|----------|----------------|----------------------|
| EVT-01 UserRegistered | `user-events` | M01 | M19, M22 (referral) | userId, roles |
| EVT-02 KycStatusChanged | `kyc-events` | M03 | M04, M06, M13 | subject, docType, status |
| EVT-03 DocumentExpiring | `kyc-events` | M03 (JOB-08) | M13 | subject, docType, daysLeft |
| EVT-04 VehicleStatusChanged | `fleet-events` | M04 | M06, M11 | vehicleId, status |
| EVT-05 ListingPublished | `listing-events` | M06 | M07 (matching), M06 (saved search), M18 | listingId, type, location |
| EVT-06 ListingStatusChanged | `listing-events` | M06 | M04, M13 | listingId, status |
| EVT-07 LoadPosted | `load-events` | M07 | M07 matching, M13 | loadId |
| EVT-08 QuoteSubmitted | `load-events` | M07 | M13 | loadId, quoteId |
| EVT-09 RequestCreated | `request-events` | M08 | M13 (N-01), M19 | requestId, listingId, ownerId, deadline |
| EVT-10 RequestOnHold | `request-events` | M08 | M13 (N-03) | requestId, holdExpiresAt |
| EVT-11 RequestAccepted | `request-events` | M08 | M10, M14, M13 (N-02), M19, M18 (price history) | requestId, shipmentId |
| EVT-12 RequestRejected | `request-events` | M08 | M13 (N-04), M19 | requestId, reason |
| EVT-13 RequestExpired | `request-events` | M08 | M13 (N-05), M19 | requestId, wasOnHold |
| EVT-14 RequestCancelled | `request-events` | M08 | M13 | requestId |
| EVT-15 RequestAutoDeclined | `request-events` | M08 | M13 (N-04) | requestId |
| EVT-16 TripCreated | `trip-events` | M10 | M11, M17 | tripId |
| EVT-17 DriverAssigned | `trip-events` | M10 | M13 (N-07) | tripId, driverId |
| EVT-18 TripStatusChanged | `trip-events` | M10 | M11, M13 (N-08), M24 | tripId, status |
| EVT-19 PickupConfirmed | `trip-events` | M10 | M17 (LR), M14, M13 | tripId |
| EVT-20 TripDelivered | `trip-events` | M10 | M09, M14, M17, M23, M11, M13 | tripId, deliveredAt |
| EVT-21 TripIssueReported | `trip-events` | M10 | M13, M24 | tripId, issueType |
| EVT-22 IncidentReported | `trip-events` | M12 | M13, M24, M16 | tripId, type |
| EVT-23 SosRaised | `trip-events` | M12 | M13 (critical), M24 | tripId, point |
| EVT-24 TransshipmentCompleted | `trip-events` | M12 | M11, M17 | shipmentId, newTripId |
| EVT-25 PaymentCaptured | `payment-events` | M14 | M08/M10, M13 | paymentId, purpose |
| EVT-26 EscrowStatusChanged | `payment-events` | M14 | M13 | shipmentId, status |
| EVT-27 PayoutCompleted | `payment-events` | M14 | M13 | payoutId |
| EVT-28 RefundProcessed | `payment-events` | M14 | M13 | refundId |
| EVT-29 BookingCancelled | `request-events` | M15 | M14, M19, M13, M08 (re-offer) | ref, rule, charge |
| EVT-30 LocationUpdated | `tracking-location` | M11 | Timescale writer, M18 | tripId, point, ts |
| EVT-31 GeofenceEvent | `tracking-alerts` | M11 | M10, M13 | tripId, type |
| EVT-32 TrackingAlertRaised | `tracking-alerts` | M11 | M13 (N-15), M24 | tripId, alertType |
| EVT-33 EtaUpdated | `tracking-alerts` | M11 | M13 (arriving soon), M09 (pre-announce) | tripId, eta |
| EVT-34 ClaimRaised | `claim-events` | M16 | M14 (freeze), M13 | claimId |
| EVT-35 ClaimDecided | `claim-events` | M16 | M14, M13, M19 | claimId, decision |
| EVT-36 DocumentGenerated | `doc-events` | M17 | M13 | tripId, docType |
| EVT-37 ReliabilityScoreChanged | `trust-events` | M19 | M06 (ranking), M13 | userId, score |
| EVT-38 UserSanctioned | `trust-events` | M19 | M01, M06, M13 | userId, type |
| EVT-39 BookingApprovalRequired | `request-events` | M21 | M13 (N-22) | requestId, approverIds |
| EVT-40 NotificationRequested | `notification-commands` | any | Notification Service | type, recipients, data |

---

## 11. Scheduled Job Catalogue (Quartz)

| Job | Trigger | Owner | What it does | Requirements |
|-----|---------|-------|--------------|--------------|
| JOB-01 HoldReminderJob | One-shot at hold +15 and +25 min | M08 | Remind owner (N-09) if still ON_HOLD | FR-139 |
| JOB-02 HoldExpiryJob | One-shot at hold +30 min | M08 | ON_HOLD → EXPIRED (if still on hold) | FR-140 |
| JOB-03 ResponseWindowExpiryJob | One-shot at response deadline | M08 | REQUESTED → EXPIRED | FR-127 |
| JOB-04 ListingExpiryJob | Every 1 min | M06 | Expire listings past available_until | FR-103, FR-129 |
| JOB-05 ReturnLoadPromptReminderJob | One-shot +30 min after delivery | M09 | Remind owner to answer prompt | FR-134 |
| JOB-06 AdvancePaymentTimeoutJob | One-shot at accept + CFG-11 | M14 | Release booking if advance unpaid | FR-153 |
| JOB-07 EscrowReleaseJob | Every 5 min | M14 | Release escrow after claim window, no open claim | FR-155 |
| JOB-08 DocumentExpiryReminderJob | Daily 09:00 | M03 | 30/15/7-day reminders; expire documents | FR-10 |
| JOB-09 ReliabilityScoreJob | Nightly 02:00 | M19 | Recalculate scores, badges | FR-161 – FR-164 |
| JOB-10 PayoutBatchJob | Daily / weekly | M14 | Owner payouts | FR-71 |
| JOB-11 ClaimSlaEscalationJob | Every 15 min | M16 | Escalate overdue claims | FR-200 |
| JOB-12 TicketSlaEscalationJob | Every 15 min | M23 | Escalate overdue tickets/reports | FR-77, FR-167 |
| JOB-13 ScheduledReportsJob | Cron per schedule | M25 | Email reports | FR-89 |
| JOB-14 DemandHeatmapJob | Every 15 min | M18 | Build heatmap snapshots | FR-173 |
| JOB-15 PriceAlertJob | Every 30 min | M18 | Notify owners of high demand | FR-175 |
| JOB-16 SavedSearchMatcher | Event-driven (EVT-05) | M06 | Alert users with matching saved searches | FR-113 |
| JOB-17 FastagSyncJob | Every 1 h | M20 | Pull toll transactions | FR-202 |
| JOB-18 DataRetentionJob | Daily | M02 | Purge/anonymise past retention | NFR-11, LC-10 |
| JOB-19 AccountDeletionJob | Daily | M02 | Execute deletions after 7-day cooling-off | LC-04 |
| JOB-20 DriverAssignmentAckTimeoutJob | One-shot at assignment + CFG-04 | M10 | Notify owner to reassign | FR-34 |
| JOB-21 PickupNoShowJob | One-shot at pickup time + 60 min | M10 | Driver no-show → CP-8, re-offer | FR-35, FR-149 |
| JOB-22 RecurringBookingJob | Cron per recurrence | M08 | Create recurring requests | FR-23 |
| JOB-23 DataRequestSlaJob | Daily | M02 | Escalate DPDP requests near due date | LC-05 |
| JOB-24 CreditStatementJob | Monthly, 1st 06:00 | M14/M21 | Consolidated statements & due reminders | FR-211 |
| JOB-25 SubscriptionRenewalJob | Daily | M22 | Renew/expire subscriptions | FR-217 |
| JOB-26 PreAnnounceVisibilityJob | Every 5 min | M09 | Make pre-announced return loads visible when ETA ≤ 6 h | FR-119 |
| JOB-27 CounterOfferExpiryJob | One-shot at counter-offer + 30 min | M08 | Expire counter-offer | FR-96 |

> 📝 **Easy note:** one-shot jobs are created with `JobKey = {type}:{requestId}` so they can be **cancelled** when the owner decides. Every job is **idempotent**: it reloads the row, checks the status, and does nothing if the state has already changed.

---

## 12. Configuration Parameter Catalogue

| CFG | Key | Default | Scope | Requirements |
|-----|-----|---------|-------|--------------|
| CFG-01 | `request.response-window` | 30 min (**to confirm, PRS Q11**) | Global/City | FR-127 |
| CFG-02 | `request.hold-duration` | **30 min** | Global | FR-136, FR-143 |
| CFG-03 | `request.hold-reminders` | +15 min, +25 min (i.e., 15 and 5 min left) | Global | FR-139, FR-143 |
| CFG-04 | `driver.assignment-ack-timeout` | 60 s | Global | FR-34 |
| CFG-05 | `tracking.ping-interval` | min 10 s, max 30 s | Global | FR-44 |
| CFG-06 | `geofence.radius` | 200 m | City | FR-38, FR-51, FR-56 |
| CFG-07 | `tracking.alerts` | deviation 1 km/5 min; long stop 30 min; overspeed 80 km/h; GPS lost 5 min | Vehicle type | FR-52 |
| CFG-08 | `waiting.free-minutes` / `waiting.rate` | 60 min / ₹ per hour | City + Vehicle type | FR-41, CP-5, CP-9 |
| CFG-09 | `cancellation.policy` | CP-1 – CP-9 values (PRS §7.17) | City + Vehicle type | FR-150 |
| CFG-10 | `escrow.advance-percent` | 20% (individual), 0% (credit accounts) — **to confirm Q15** | Global/Company | FR-153 |
| CFG-11 | `escrow.advance-payment-timeout` | 30 min | Global | FR-153 |
| CFG-12 | `claim.window` | 48 h | Global | FR-158, FR-194 |
| CFG-13 | `escrow.driver-advance-max` | 30% | Global | FR-159 |
| CFG-14 | `commission.percent` | 5–8%; return load 3–5% — **to confirm Q17** | Vehicle type × listing type | FR-73, FR-216 |
| CFG-15 | `listing.default-validity` | 72 h | Global | FR-103 |
| CFG-16 | `return-load.pickup-radius-km` | 25 km — **to confirm Q12** | Global | FR-117, FR-122 |
| CFG-17 | `return-load.preannounce-eta` | 6 h | Global | FR-119 |
| CFG-18 | `return-load.prompt-reminder` | 30 min | Global | FR-134 |
| CFG-19 | `transshipment.delay-threshold` | 4 h | Global | FR-181 |
| CFG-20 | `claim.sla` | first response 24 h; decision 7 days | Global | FR-200 |
| CFG-21 | `kyc.expiry-reminder-days` | 30, 15, 7 | Global | FR-10 |
| CFG-22 | `trust.cancellation-warning` | 3 in 7 days → warn; 5 in 7 days → 7-day suspension | Global | FR-151 |
| CFG-23 | `otp.*` | 6 digits, 5 min, 3 attempts, 5/h; trip OTP 3 attempts → admin alert | Global | FR-01, FR-39, FR-57 |
| CFG-24 | `retention.*` | location 12 months; financial 8 years | Global | NFR-11, LC-10 |
| CFG-25 | `share-link.expiry` | on DELIVERED (+2 h grace) | Global | FR-47 |
| CFG-26 | `ticket.sla` | P1 4 h, P2 24 h, P3 72 h | Global | FR-77, FR-167 |
| CFG-27 | `payout.schedule` | weekly (owner can choose daily) | Owner | FR-71 |
| CFG-28 | `pricing.limits` | surge 1.0–1.5; min/max per lane | Lane | FR-176 |
| CFG-29 | `media.limits` | photo ≤ 300 KB after compression; max 10 per stage | Global | FR-40, FR-58 |
| CFG-30 | `auth.tokens` | access 15 min; refresh 30 days; web idle 30 min | Global | FR-05, NFR-04 |

---

## 13. Error Code Catalogue

> Format: HTTP status + `code` in Problem Details. Messages are localized.

| Code | HTTP | When |
|------|------|------|
| ERR-AUTH-OTP_INVALID / _EXPIRED / _LOCKED | 400 / 410 / 429 | Wrong / expired OTP; too many attempts |
| ERR-AUTH-ROLE_NOT_ALLOWED | 403 | Role cannot use this API |
| ERR-ACCESS-NOT_OWNER | 403 | Resource belongs to someone else (IDOR guard) |
| ERR-VALIDATION | 400 | DTO validation failed (field list in `errors[]`) |
| ERR-KYC-NOT_VERIFIED / ERR-KYC-DOC_EXPIRED | 422 | Action needs verified/valid documents |
| ERR-FLT-DUPLICATE_VEHICLE | 409 | Vehicle number already registered |
| ERR-FLT-VEHICLE_IN_USE | 409 | Cannot deactivate a booked/on-trip vehicle |
| ERR-LST-VEHICLE_NOT_VERIFIED | 422 | Publish without verified vehicle/owner |
| ERR-LST-ACTIVE_BOOKING | 409 | Delete listing with an accepted booking |
| ERR-LST-INVALID_WINDOW | 400 | available_until ≤ available_from |
| ERR-REQ-NOT_FIT_MATERIAL / _CAPACITY / _DATE | 422 | Request doesn't fit the listing (FR-109) |
| ERR-REQ-OVERLOAD | 422 | Weight above vehicle capacity (FR-189) |
| ERR-REQ-RESTRICTED_GOODS | 422 | Restricted goods declaration missing/failed (FR-170) |
| ERR-REQ-INVALID_STATE | 409 | Action not allowed in current status (e.g., accept after expiry) |
| ERR-REQ-HOLD_USED | 409 | "Will Be Back Soon" already used (FR-137) |
| ERR-TRP-NOT_IN_GEOFENCE | 422 | Driver not within geofence radius |
| ERR-TRP-OTP_INVALID / ERR-TRP-OTP_LOCKED | 400 / 423 | Wrong trip OTP / locked after 3 attempts |
| ERR-TRP-INVALID_STATE | 409 | Trip action out of order |
| ERR-TRP-DRIVER_NOT_VERIFIED | 422 | Assigning unverified driver (FR-11) |
| ERR-TRK-NO_CONSENT / ERR-TRK-TRIP_NOT_ACTIVE | 403 / 409 | Pings without consent / for inactive trip |
| ERR-PAY-SIGNATURE_INVALID | 400 | Payment/webhook signature mismatch |
| ERR-PAY-AMOUNT_MISMATCH | 409 | Paid amount ≠ order amount |
| ERR-PAY-ESCROW_FROZEN | 409 | Release/advance on frozen escrow |
| ERR-PAY-ADVANCE_LIMIT | 422 | Driver advance above CFG-13 |
| ERR-CNL-NOT_ALLOWED | 409 | Cancellation not allowed in state |
| ERR-CNL-NO_GEOFENCE_PROOF | 422 | No-show claimed without arrival proof (FR-148) |
| ERR-CLM-WINDOW_CLOSED / ERR-CLM-DUPLICATE | 422 / 409 | Claim after window / duplicate claim |
| ERR-RATE-LIMITED | 429 | Too many requests |
| ERR-IDEMPOTENCY-CONFLICT | 409 | Same key, different payload |
| ERR-INTERNAL / ERR-UPSTREAM-UNAVAILABLE | 500 / 503 | Unexpected / provider down (circuit open) |

---

## 14. Notification Catalogue

| N | Trigger (event) | To | Channels | Critical | Requirements |
|---|-----------------|----|----------|:--------:|--------------|
| N-01 | New booking/pickup request (EVT-09) | Owner | Push (Accept/Reject/Will Be Back Soon) + WhatsApp/SMS + web push | ✅ | FR-132, FR-135 |
| N-02 | Request accepted (EVT-11) | Customer | Push, SMS, email | ✅ | FR-133 |
| N-03 | Request on hold (EVT-10) | Customer | Push + in-app countdown | ✅ | FR-133, FR-138 |
| N-04 | Request rejected / auto-declined | Customer | Push, SMS | ✅ | FR-133 |
| N-05 | Request expired (EVT-13) | Customer (+ owner info) | Push, SMS | ✅ | FR-127, FR-140 |
| N-06 | Pay advance (escrow PENDING) | Customer | Push, SMS, WhatsApp | ✅ | FR-153 |
| N-07 | Driver assigned | Customer, Driver | Push, SMS | ✅ | FR-63 |
| N-08 | Trip status change (arrived, picked up, in transit, arriving soon, delivered) | Customer, Consignee (link) | Push, SMS, WhatsApp | ✅ | FR-63, FR-64 |
| N-09 | Hold reminder (15 / 5 min left) | Owner | Push + SMS/WhatsApp | ✅ | FR-139 |
| N-10 | Return-load prompt after delivery | Owner (+ driver) | Push (Yes/No/Later) | ✅ | FR-114 |
| N-11 | Return-load prompt reminder | Owner | Push | — | FR-134 |
| N-12 | Listing expired / renew | Owner | Push, email | — | FR-103, FR-129 |
| N-13 | Delivery OTP | Consignee | SMS + WhatsApp | ✅ | FR-57 |
| N-14 | Tracking link shared | Consignee | SMS + WhatsApp | — | FR-47, FR-64 |
| N-15 | Tracking alert (delay, deviation, long stop, GPS lost, overspeed) | Customer, Owner, Admin | Push, web | — | FR-51, FR-52 |
| N-16 | Incident / SOS | Customer, Owner, Admin, emergency contacts | Push, SMS, control tower alarm | ✅ | FR-67, FR-179, FR-180 |
| N-17 | POD + invoice ready | Customer | Push, email (PDF) | — | FR-61, FR-70 |
| N-18 | Escrow released / payout done | Owner | Push, email | — | FR-155, FR-71 |
| N-19 | Refund processed | Customer | Push, SMS | — | FR-72 |
| N-20 | Saved search match | Customer | Push | — | FR-113 |
| N-21 | Matching load / return-load suggestion / price alert | Owner | Push | — | FR-122, FR-174, FR-175 |
| N-22 | Booking approval required | Business approver | Push (Approve/Reject), email | — | FR-209 |
| N-23 | Document expiring / expired | Owner, Driver | Push, email | — | FR-10 |
| N-24 | KYC approved / rejected | User | Push, SMS | — | FR-08 |
| N-25 | Cancellation & charge | Both parties | Push, SMS | — | FR-145 |
| N-26 | Claim updates | Customer, Owner | Push, email | — | FR-195, FR-199 |
| N-27 | Ticket updates | User | Push, email | — | FR-77 |
| N-28 | Warning / suspension | User | Push, SMS, email | — | FR-151, FR-168 |
| N-29 | Rating request | Customer, Driver | Push | — | FR-74, FR-75 |
| N-30 | Counter-offer received | Owner / Customer | Push | — | FR-96 |
| N-31 | Driver assignment request (ack within 60 s) | Driver | Push (Accept/Decline) high priority | ✅ | FR-34 |
| N-32 | Quote received | Customer | Push | — | FR-29 |
| N-33 | Policy update — please re-accept | User | Push, email | — | LC-03 |

---

## 15. Security Design (Web & Backend)

| Area | Design | Requirements |
|------|--------|--------------|
| Authentication | OTP → JWT (RS256, 15 min) + rotating refresh (30 days); admin MFA; web idle timeout 30 min | FR-01, FR-05, NFR-04 |
| Token storage (web) | Access token in memory; refresh token in an **HttpOnly, Secure, SameSite=Strict cookie**; CSRF token for cookie endpoints | NFR-04 |
| Authorization | Spring method security `@PreAuthorize` + `AccessGuard` ownership checks on every resource | FR-84, LC-06 |
| Web security headers | CSP, HSTS, X-Frame-Options DENY, Referrer-Policy, Permissions-Policy | NFR-04 |
| Input safety | Bean Validation, output encoding in React, parameterised JPA queries, file type/size checks + antivirus scan on upload | NFR-04 |
| PII | Masking in DTOs (`@Masked`), field encryption (AES-GCM, KMS) for ID numbers and bank accounts, audit on KYC view | NFR-05, LC-06 |
| Public endpoints | Tracking/verify tokens are random 128-bit, rate-limited, show minimum data, expire | FR-47, FR-192 |
| Webhooks | HMAC signature check, replay protection (timestamp + idempotency) | LC-07 |
| Partner API | API key (hashed) + HMAC request signing + IP allow-list + scopes | FR-213 |
| Secrets & keys | AWS Secrets Manager / KMS; rotation; never in Git | NFR-04 |
| Logging | No PII/OTP/tokens in logs (log masking filter) | LC-05, LC-06 |
| Testing | OWASP ZAP in CI, dependency check, yearly VAPT | NFR-04 |

---

## 16. Acceptance Criteria Mapping

| AC | Title (PRS §14) | Web screens | APIs | What the tests must prove |
|----|-----------------|------|------|---------------------------|
| AC-01 | Live Tracking | WS-CUS-08, WS-OWN-11, WS-PUB-01 | API-TRK-01, API-TRK-02, API-TRK-05 | Ping at least every 30 s; map refresh within 2 s. |
| AC-02 | Pickup Confirmation | WS-CUS-08 | API-TRP-06, API-TRP-07, API-TRP-08 | Geofence check; 3 wrong OTPs lock the trip and alert admin. |
| AC-03 | Delivery & POD | WS-CUS-10 | API-TRP-11, API-TRP-12, API-DOC-02 | POD PDF delivered to the goods owner. |
| AC-04 | Tracking Link | WS-PUB-01 | API-TRP-14, API-TRK-07 | Link opens without login and expires after delivery. |
| AC-05 | Offline Driver | — | API-TRK-01 | 10 minutes offline leaves no gap in route history. |
| AC-06 | Vehicle Availability Listing (Purpose 1) | WS-OWN-05, WS-CUS-02, WS-CUS-04, WS-OWN-08 | API-LST-01, API-LST-06, API-REQ-01, API-REQ-04, API-REQ-05 | Listing searchable; fit errors blocked; accept creates shipment; reject/expiry notifies. |
| AC-07 | Return Load from Destination (Purpose 2) | WS-OWN-10, WS-CUS-02, WS-OWN-08 | API-TRP-13, API-LST-01, API-REQ-04 | Prompt after delivery; listing at destination; never assigned without Accept. |
| AC-08 | Owner Response: Accept / Reject / Will Be Back Soon | WS-OWN-08, WS-CUS-06 | API-REQ-04, API-REQ-05, API-REQ-06 | Hold once; 30-min expiry never auto-accepts; reminders at 15 and 5 min left. |
| AC-09 | Cancellation Policy | WS-CUS-08, WS-OWN-12, WS-ADM-10 | API-CNL-01, API-CNL-02 | CP-2 free; CP-4 preview and credit; CP-7 penalty + re-offer. |
| AC-10 | Escrow | WS-CUS-09, WS-OWN-13, WS-ADM-08 | API-PAY-01, API-PAY-03, API-PAY-04 | Held after payment; released after claim window; frozen on claim. |
| AC-11 | Breakdown & Transshipment | WS-OWN-12, WS-ADM-02, WS-CUS-08 | API-TRP-17, API-TRP-19, API-TRK-03 | Incident status + ETA notice; both legs visible after transshipment. |
| AC-12 | Digital LR & Overload Check | WS-CUS-10, WS-CUS-04 | API-DOC-01, API-REQ-09, API-TRP-08 | LR generated on pickup; overload blocked. |
| AC-13 | Reliability Score & Fraud | WS-OWN-17, WS-ADM-17 | API-TRS-02, API-TRS-05 | Score drops after expired holds; duplicate vehicle goes to review. |

---

## 17. Full Requirement Traceability (every requirement)

> 📝 **Easy note:** this table lists **every** requirement from the PRS: FR-01 – FR-221, NFR-01 – NFR-14, LC-01 – LC-12, plus the channel features A1 – A22, W1 – W20 and C1 – C30.
> **Web coverage**: ✅ Web = built in the web portals; 🔁 Both = web + app (same API); 🖧 Server = backend logic used by the apps (no web screen); ➖ = not a web feature (see HLD-App).
> It was generated from the PRS and checked: every requirement ID appears exactly once in each section.

**Coverage summary:** 233 functional + legal requirements (FR-01 – FR-221, LC-01 – LC-12) → 🔁 Both: **153** · ➖ App only: **5** · 🖧 Server: **41** · ✅ Web: **34**. Plus 14 NFRs, 72 channel features (A/W/C) and 13 acceptance criteria. **Missing: 0.**


#### 17.1 PRS §7.1 · User Registration, Login & Profile

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-01 | M | Users can register with mobile number + OTP. Email/password and Google/Apple sign-in are optional. | M01 | 🔁 Both | WS-COM-01 | API-AUTH-01, API-AUTH-02, API-AUTH-08 | OTP 6 digits, 5 min, 3 tries (CFG-23); Google/Apple sign-in optional, linked by verified phone. |
| FR-02 | M | Role-based sign-up: Goods Owner, Transporter, Driver. | M01 | 🔁 Both | WS-COM-01 | API-AUTH-03 | Role chosen at sign-up; drivers join only via owner invite (M04); one user can hold many roles (JWT list). |
| FR-03 | S | Business accounts can add company name, GST/Tax ID, billing address and multiple users. | M21 | ✅ Web | WS-BIZ-01 | API-BIZ-01 | Company profile with GSTIN and billing address; users invited with BIZ_* roles. |
| FR-04 | M | Users can manage their profile: name, photo, addresses, saved locations and contacts. | M02 | 🔁 Both | WS-COM-02 | API-USR-01, API-USR-02, API-USR-03 | Profile + photo (pre-signed upload) + saved addresses and contacts. |
| FR-05 | M | Secure logout, session timeout and "logout from all devices". | M01 | 🔁 Both | WS-COM-02 | API-AUTH-05, API-AUTH-06 | Logout revokes the device refresh token; logout-all revokes all; web idle timeout 30 min (CFG-30). |
| FR-06 | M | Forgot password / re-verify via OTP. | M01 | 🔁 Both | WS-COM-01 | API-AUTH-01, API-AUTH-02 | OTP re-verification is the reset path; admin password reset via email + MFA. |
| FR-07 | S | Multi-language support (e.g., English, Hindi and regional languages). | M02 | 🔁 Both | WS-COM-02 | API-USR-02 | i18next (web) / ARB (app); master-data labels per language; SMS templates per language. |

#### 17.2 PRS §7.2 · KYC & Verification

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-08 | M | Drivers upload a driving licence, an ID proof and a photo, and admin verifies them. | M03 | 🔁 Both | WS-COM-03, WS-ADM-05 | API-KYC-01, API-KYC-03, API-KYC-04, API-FILE-01 | Driver DL, ID and photo; auto-verify via SARATHI, else manual review queue. |
| FR-09 | M | Transporters upload business documents and vehicle documents (RC, insurance, permit, fitness, PUC). | M03 | 🔁 Both | WS-COM-03, WS-OWN-02, WS-ADM-05 | API-KYC-01, API-KYC-04, API-KYC-05 | Owner and vehicle documents (RC, insurance, permit, fitness, PUC); VAHAN auto-verify. |
| FR-10 | S | Document expiry tracking, with reminders 30/15/7 days before expiry. | M03 | 🔁 Both | WS-COM-03 | API-KYC-02 | JOB-08 daily reminders 30/15/7 days (CFG-21); on expiry the vehicle's listings are paused. |
| FR-11 | M | Unverified drivers and vehicles cannot be assigned to trips. | M03 | 🖧 Server | WS-OWN-12 | API-TRP-03 | Gate in M10 assignment and M06 publish: ERR-TRP-DRIVER_NOT_VERIFIED / ERR-LST-VEHICLE_NOT_VERIFIED. |

#### 17.3 PRS §7.3 · Vehicle & Fleet Management

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-12 | M | Transporters can add, edit and deactivate vehicles: number, type, capacity (kg / volume), body type (open, closed, container, refrigerated). | M04 | 🔁 Both | WS-OWN-02 | API-FLT-01, API-FLT-02 | Unique registration number; capacity kg/m³; deactivation blocked while booked (ERR-FLT-VEHICLE_IN_USE). |
| FR-13 | M | Vehicle categories: Two-wheeler, Mini truck, Pickup, LCV, HCV, Trailer, Container. | M05 | 🔁 Both | WS-OWN-02, WS-ADM-15 | API-MST-01, API-ADM-04 | VEHICLE_CATEGORY master list managed by admin. |
| FR-14 | M | Transporters can add drivers and link them to vehicles. | M04 | 🔁 Both | WS-OWN-04 | API-FLT-03, API-FLT-04 | Driver invited by phone (SMS); linked to vehicle in T-vehicle_driver_links. |
| FR-15 | M | Vehicle availability status: Available / Listed / Booked / On Trip / **Available for Return Load** / Under Maintenance / Inactive. See §7.15 and §7.16. | M04 | 🔁 Both | WS-OWN-02, WS-OWN-11 | API-FLT-05 | Vehicle status machine (HLD-Web 9.3) driven by events; manual only for Maintenance/Inactive. |
| FR-16 | C | Maintenance log and service reminders. | M04 | 🔁 Both | WS-OWN-02 | API-FLT-07 | Maintenance log with next-due reminder (Phase 3). |
| FR-17 | S | Integration with third-party GPS/telematics devices installed in vehicles. | M11 | 🖧 Server | WS-ADM-04 | API-TRK-08 | Telematics device pings mapped via T-telematics_devices; same pipeline as app pings. |

#### 17.4 PRS §7.4 · Shipment Booking (Goods Owner)

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-18 | M | Goods Owners can create a shipment with: pickup address, drop address(es), pickup date/time, goods type, weight, dimensions, quantity, and special handling (fragile, perishable, hazardous). | M08 | 🔁 Both | WS-CUS-01, WS-CUS-04 | API-REQ-01 | Booking request on a listing (or a posted load); fields listed in M08. |
| FR-19 | M | Addresses can be picked on a map (pin drop), by search (autocomplete) or from saved addresses. | M02 | 🔁 Both | WS-COM-02, WS-CUS-04 | API-USR-03 | Map pin, Places autocomplete (backend proxy) or saved address. |
| FR-20 | S | Support for **multiple pickups and multiple drops** in a single trip (multi-stop). | M08 | 🔁 Both | WS-CUS-04 | API-REQ-01 | Multi-stop via T-shipment_stops (Phase 2); one geofence per stop. |
| FR-21 | M | The system suggests a suitable vehicle type based on goods weight and volume. | M18 | 🔁 Both | WS-CUS-04 | API-REQ-09 | Suggest the smallest vehicle category whose capacity covers weight and volume. |
| FR-22 | M | Show an estimated price, distance and travel time before confirmation. | M18 | 🔁 Both | WS-CUS-04 | API-REQ-09 | Price, distance and time from Maps + fare rules, shown before submit. |
| FR-23 | M / S / C | Booking types: Instant (now), Scheduled (future date) and Recurring (daily/weekly). | M08 | 🔁 Both | WS-CUS-04 | API-REQ-01 | INSTANT and SCHEDULED in MVP; RECURRING via JOB-22 (Phase 3). |
| FR-24 | S | Upload goods photos, invoice or e-way bill at booking. | M17 | 🔁 Both | WS-CUS-04 | API-FILE-01, API-DOC-03 | Goods photos, invoice or e-way bill uploaded via pre-signed URL and linked to the request. |
| FR-25 | M | Add consignee (receiver) name and phone for the drop location. | M08 | 🔁 Both | WS-CUS-04 | API-REQ-01 | Consignee name + phone (used for delivery OTP N-13 and tracking link N-14). |
| FR-26 | M | Cancel or modify a booking before pickup, following the cancellation policy and charges. | M15 | 🔁 Both | WS-CUS-08 | API-TRP-24, API-CNL-01, API-CNL-02 | Modify before PICKED_UP (owner re-accepts if price/route changes); cancel through the policy engine. |
| FR-27 | C | Optional goods insurance at booking. | M16 | 🔁 Both | WS-CUS-04 | API-CLM-05 | Insurance quote at booking (see also FR-198). |

#### 17.5 PRS §7.5 · Pricing & Quotes

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-28 | M | Admin-configurable pricing: base fare + per km + per kg + waiting charges + toll + loading/unloading. | M18 | ✅ Web | WS-ADM-12 | API-PRC-06 | Fare = base + per km + per kg + waiting + toll + loading; per lane and vehicle type. |
| FR-29 | S | Option for transporters to **bid / quote** on a shipment (marketplace mode). | M07 | 🔁 Both | WS-OWN-09, WS-CUS-05 | API-LOAD-02, API-LOAD-03, API-LOAD-04 | A quote is the owner's acceptance at that price; customer accepts → shipment created. |
| FR-30 | C | Coupons, discounts and corporate contract rates. | M14 | 🔁 Both | WS-COM-08 | API-PAY-11 | Coupon / contract discount applied before tax. |
| FR-31 | M | Show taxes (GST/VAT) separately on the price breakdown. | M18 | 🔁 Both | WS-CUS-04, WS-CUS-09 | API-REQ-09, API-PAY-07 | Taxes shown as separate lines in the quote and invoice. |

#### 17.6 PRS §7.6 · Dispatch & Vehicle Assignment

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-32 | M | **Suggest** the nearest available verified vehicles that match the vehicle type and material. The vehicle is assigned **only after the Vehicle Owner accepts** (see FR-110, FR-124). | M06 | 🔁 Both | WS-CUS-02, WS-CUS-06 | API-LST-06 | Suggest matching verified vehicles; assignment happens only after the owner accepts. |
| FR-33 | M | Transporters can manually accept or reject a booking and assign a driver/vehicle. | M10 | 🔁 Both | WS-OWN-08, WS-OWN-12 | API-REQ-04, API-REQ-05, API-TRP-03 | Owner accepts/rejects and assigns driver and vehicle. |
| FR-34 | M | Drivers receive a trip request and can accept or reject it within a configurable time (e.g., 60 sec). | M10 | 🖧 Server | WS-OWN-12 | API-TRP-04, API-TRP-23 | Driver acknowledges within CFG-04 (60 s) via N-31; JOB-20 timeout → owner reassigns. |
| FR-35 | M | If no one accepts, re-assign automatically and notify admin. | M08 | ✅ Web | WS-ADM-07 | API-TRP-26 | No acceptance or driver no-show → alternatives offered to customer + admin alert (JOB-21); never auto-assigned. |
| FR-36 | M | Goods Owners can see the assigned driver's name, photo, phone (masked call), vehicle number and rating. | M10 | 🔁 Both | WS-CUS-08 | API-TRP-02, API-COM-01 | Driver card: name, photo, masked call, vehicle number, rating. |

#### 17.7 PRS §7.7 · Pickup of Goods

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-37 | M | The driver app gives turn-by-turn navigation to the pickup location. | M10 | ➖ App only | — (see HLD-App: MS-DRV-04) | API-TRP-05 | Hand-off to Google/Apple Maps turn-by-turn navigation (A3). |
| FR-38 | M | The driver marks **"Arrived at Pickup"**. The system checks this with a geofence (e.g., within 200 m). | M10 | 🖧 Server | — (backend only) | API-TRP-06 | Client and server geofence check (CFG-06, 200 m); starts the waiting timer. |
| FR-39 | M | The pickup is confirmed with an **OTP/QR code** shared by the Goods Owner. | M10 | 🔁 Both | WS-CUS-08 | API-TRP-15, API-TRP-07 | Pickup OTP/QR shown to the customer, entered/scanned by the driver; 3 wrong tries → locked + admin alert. |
| FR-40 | M | The driver captures goods photos, item count and a loading confirmation at pickup. | M10 | 🖧 Server | — (backend only) | API-TRP-08, API-FILE-01 | At least 1 goods photo (camera only, GPS/time watermark), item count, loading confirmation. |
| FR-41 | S | Record waiting time at pickup. Charges apply after the free waiting period. | M10 | 🖧 Server | WS-CUS-09 | API-TRP-06 | Waiting minutes from arrival to pickup confirmation; charged after free time (CFG-08, CP-5). |
| FR-42 | M | The driver can report pickup issues: goods not ready, wrong address, goods mismatch or overweight. | M10 | 🖧 Server | WS-OWN-12 | API-TRP-09 | Issue types: goods not ready, wrong address, goods mismatch, overweight. |

#### 17.8 PRS §7.8 · Live Vehicle Tracking (Core Feature)

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-43 | M | Show the vehicle's live location on a map to the Goods Owner, Transporter and Admin. | M11 | 🔁 Both | WS-CUS-08, WS-OWN-11, WS-ADM-02 | API-TRK-02, API-TRK-05 | Live map over STOMP topic; 15 s polling fallback. |
| FR-44 | M | The location updates every **10–30 seconds** while on trip. The interval is configurable. | M11 | 🖧 Server | WS-ADM-13 | API-TRK-01, API-TRP-05 | Adaptive 10–30 s interval (CFG-05); batched upload. |
| FR-45 | M | Show the planned route, the route actually travelled (breadcrumb trail) and the remaining distance. | M11 | 🔁 Both | WS-CUS-08 | API-TRK-02, API-TRK-03 | Planned polyline + travelled breadcrumb + remaining distance. |
| FR-46 | M | Show a **live ETA** that is recalculated based on traffic. | M11 | 🔁 Both | WS-CUS-08 | API-TRK-02 | ETA from Directions API with traffic; refreshed every 2 min or on deviation. |
| FR-47 | M | Share a **secure tracking link** with the consignee or others. No login needed, and the link expires after delivery. | M11 | 🔁 Both | WS-CUS-08, WS-PUB-01 | API-TRP-14, API-TRK-07 | 128-bit token link, no login, expires on delivery (CFG-25). |
| FR-48 | M | Show the trip timeline: Booked → Assigned → Arrived at Pickup → Picked Up → In Transit → Arrived at Drop → Delivered. | M10 | 🔁 Both | WS-CUS-08, WS-OWN-12 | API-TRP-16 | Timeline built from T-trip_events. |
| FR-49 | M | **Offline handling**: the driver app stores GPS points when there is no network and uploads them when back online. | M11 | 🖧 Server | — (backend only) | API-TRK-01 | Offline buffer L-location_buffer (48 h); server accepts late points in time order. |
| FR-50 | S | Fallback tracking via a vehicle GPS device or the driver's SIM location if the app is closed. | M11 | 🖧 Server | WS-ADM-02 | API-TRK-08 | Fallback to telematics/SIM location when no app ping for 5 min. |
| FR-51 | M | **Geofence alerts** on entry to and exit from pickup/drop zones. | M11 | 🔁 Both | WS-CUS-08, WS-ADM-02 | API-TRK-05 | Geofence enter/exit (EVT-31) → N-08 / N-15. |
| FR-52 | S | Alerts for **route deviation**, **long stoppage** (e.g., > 30 min), **over-speeding** and **GPS signal lost**. | M11 | 🔁 Both | WS-CUS-08, WS-OWN-12, WS-ADM-02 | API-TRK-05 | Deviation, long stop, overspeed, GPS lost rules (CFG-07) → N-15. |
| FR-53 | M | The Transporter/Admin sees a **fleet map** of all vehicles with status colours. | M11 | 🔁 Both | WS-OWN-11, WS-ADM-02 | API-TRK-04 | Fleet positions with status colours; STOMP /topic/fleet/{ownerId}. |
| FR-54 | S | Trip history replay (playback of the route) for completed trips. | M11 | 🔁 Both | WS-OWN-12, WS-CUS-08 | API-TRK-03 | Down-sampled route replay for completed trips. |
| FR-55 | C | Temperature/humidity tracking for refrigerated vehicles using IoT sensors. | M11 | 🖧 Server | WS-OWN-12 | API-TRK-09 | IoT sensor ingest + threshold alerts (Phase 3). |

#### 17.9 PRS §7.9 · Drop / Delivery of Goods

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-56 | M | The driver marks **"Arrived at Drop"**. This is checked by geofence. | M10 | 🖧 Server | — (backend only) | API-TRP-10 | Geofence-checked arrival at the drop point. |
| FR-57 | M | Delivery is confirmed with an **OTP given to the consignee**. | M10 | 🔁 Both | WS-PUB-01 | API-TRP-11, API-TRP-20 | Delivery OTP sent to consignee (N-13) and shown on the public page; 3 wrong tries → locked. |
| FR-58 | M | Capture **Proof of Delivery (POD)**: receiver name, signature, photo of delivered goods, timestamp and GPS location. | M10 | 🖧 Server | WS-CUS-08 | API-TRP-12, API-FILE-01 | POD: receiver name, signature, photos, timestamp, GPS. |
| FR-59 | S | Support **partial delivery** and **rejected/returned goods** with a reason. | M10 | 🖧 Server | WS-CUS-08 | API-TRP-12 | delivered_qty / returned_qty + reason; optional return leg. |
| FR-60 | S | Collect Cash on Delivery (COD) or freight-to-pay, if applicable. | M14 | 🖧 Server | WS-OWN-13 | API-PAY-06 | Cash / to-pay recorded by the driver and reconciled to the owner. |
| FR-61 | M | The POD is automatically shared with the Goods Owner by app, email and download (PDF). | M17 | 🔁 Both | WS-CUS-10 | API-DOC-01, API-DOC-02 | POD PDF generated on EVT-20 and sent via app and email (N-17). |
| FR-62 | M | Report delivery issues: receiver not available, address not found, damaged goods. | M10 | 🖧 Server | WS-OWN-12 | API-TRP-09 | Delivery issues: receiver not available, address not found, damaged goods. |

#### 17.10 PRS §7.10 · Notifications & Communication

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-63 | M | Push, SMS and email notifications on each status change: booked, driver assigned, arrived, picked up, delayed, arriving soon, delivered. | M13 | 🔁 Both | WS-COM-04 | API-NOT-01, API-USR-05 | Event → notification type → channels (HLD-Web 14); in-app inbox. |
| FR-64 | S | WhatsApp notifications with the tracking link. | M13 | 🖧 Server | WS-ADM-23 | — | WhatsApp templates carrying the tracking link (N-08, N-14). |
| FR-65 | S | **Masked calling** and in-app chat between Goods Owner and Driver, so real numbers are not shared. | M13 | 🔁 Both | WS-CUS-08, WS-OWN-12 | API-COM-01, API-COM-02 | Masked virtual number + in-trip chat. |
| FR-66 | S | Users can set notification preferences. | M13 | 🔁 Both | WS-COM-02 | API-USR-04 | Non-critical types can be muted; critical types always sent. |
| FR-67 | S | SOS / emergency button in the Driver App that alerts admin with the location. | M12 | ✅ Web | WS-ADM-02 | API-TRP-18 | SOS → control-tower alarm + emergency-contact SMS; SMS fallback when offline. |

#### 17.11 PRS §7.11 · Payments, Invoicing & Settlement

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-68 | M | Payment methods: UPI, card, net banking, wallet, cash, and credit (for business accounts). | M14 | 🔁 Both | WS-COM-08, WS-CUS-09 | API-PAY-01, API-PAY-02, API-PAY-03 | Razorpay order → checkout → verify + webhook (webhook is the source of truth). |
| FR-69 | M / S | Payment timing: pay at booking, at delivery, or monthly billing for corporate accounts. | M14 | 🔁 Both | WS-CUS-09, WS-BIZ-04 | API-PAY-01, API-BIZ-04 | Advance at acceptance, balance at delivery, or monthly credit for business accounts. |
| FR-70 | M | Auto-generate a tax-compliant invoice (PDF) after delivery. | M14 | 🔁 Both | WS-CUS-09, WS-CUS-10 | API-PAY-07 | GST invoice PDF after delivery with financial-year numbering. |
| FR-71 | M | Transporter/Driver earnings dashboard and payout settlement (weekly/daily). | M14 | 🔁 Both | WS-OWN-13, WS-ADM-09 | API-PAY-08, API-PAY-12 | Earnings dashboard; JOB-10 payouts daily/weekly. |
| FR-72 | M | Refunds for cancellations as per policy. | M14 | 🔁 Both | WS-CUS-09 | API-PAY-10, API-CNL-02 | Refund to the original payment method per the cancellation split. |
| FR-73 | M | Platform commission is configurable by admin. | M22 | ✅ Web | WS-ADM-12 | API-ADM-03 | Commission % configuration (CFG-14). |

#### 17.12 PRS §7.12 · Ratings, Feedback & Support

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-74 | M | Goods Owners rate the driver and service (1–5★ + comments) after delivery. | M23 | 🔁 Both | WS-CUS-11 | API-RAT-01 | Rating after DELIVERED, once per party, editable for 24 h. |
| FR-75 | S | Drivers rate the Goods Owner. | M23 | ➖ App only | — (see HLD-App: MS-DRV-18) | API-RAT-01 | Driver rates the customer (feeds the customer reliability score). |
| FR-76 | M | Raise a support ticket or dispute (damage, delay, overcharge, missing goods) with photo attachments. | M23 | 🔁 Both | WS-COM-05, WS-ADM-19 | API-SUP-01, API-FILE-01 | Tickets and disputes with photo attachments. |
| FR-77 | S | Track ticket status and SLA. Escalate to admin if the SLA is breached. | M23 | 🔁 Both | WS-COM-05, WS-ADM-19 | API-SUP-01, API-SUP-03 | SLA per priority (CFG-26); JOB-12 escalation. |
| FR-78 | S | FAQ / help centre inside the app. | M23 | 🔁 Both | WS-COM-05, WS-ADM-20 | API-SUP-02 | FAQ per language. |

#### 17.13 PRS §7.13 · Admin Portal

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-79 | M | Dashboard: active trips, vehicles online, deliveries today, delays, revenue. | M24 | ✅ Web | WS-ADM-01, WS-OWN-01 | API-ADM-01 | Admin KPIs on web; owner dashboard summary in app. |
| FR-80 | M | Manage users, transporters, drivers and vehicles (approve, block, edit). | M24 | ✅ Web | WS-ADM-03, WS-ADM-04 | API-ADM-05 | User and vehicle management (approve, block, edit), audited. |
| FR-81 | M | Configure pricing, vehicle types, goods categories, cancellation rules and serviceable cities. | M05 | ✅ Web | WS-ADM-13, WS-ADM-15 | API-ADM-03, API-ADM-04 | Configuration and master data per scope. |
| FR-82 | M | Live **control tower** map of all trips with alert panel. | M24 | ✅ Web | WS-ADM-02 | API-ADM-02, API-TRK-05 | Control-tower map + prioritized alert panel. |
| FR-83 | M | Manually assign or re-assign trips. | M10 | ✅ Web | WS-ADM-07 | API-TRP-26 | Admin manual assign / re-offer (audited). |
| FR-84 | M | Role-based access control (Super Admin, Ops, Finance, Support). | M24 | ✅ Web | WS-ADM-21 | API-ADM-06, API-AUTH-07 | Permission-based RBAC; admin MFA. |
| FR-85 | M | Audit log of all admin actions. | M24 | ✅ Web | WS-ADM-22 | API-ADM-07 | Append-only audit log with before/after JSON. |

#### 17.14 PRS §7.14 · Reports & Analytics

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-86 | M | Goods Owners: shipment history, spend report, on-time delivery %. Exportable to Excel/PDF. | M25 | 🔁 Both | WS-CUS-07, WS-CUS-13 | API-RPT-01, API-RPT-04 | Full reports + export on web; summary in app. |
| FR-87 | S | Transporters: trips, earnings, vehicle utilization, driver performance, fuel/distance reports. | M25 | 🔁 Both | WS-OWN-15 | API-RPT-02 | Owner reports (full on web, summary in app). |
| FR-88 | S | Admin: revenue, commission, cancellations, delays, city-wise demand heatmap. | M25 | ✅ Web | WS-ADM-18 | API-RPT-03 | Admin analytics including city demand heatmap. |
| FR-89 | C | Scheduled email reports (daily/weekly). | M25 | ✅ Web | WS-ADM-18, WS-CUS-13 | API-RPT-05 | JOB-13 scheduled email reports. |

#### 17.15 PRS §7.15 · Core Purpose 1: Vehicle Availability Listing (Vehicle Ready for Transport)

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-90 | M | A Vehicle Owner can create a **Vehicle Availability Listing** for any of their verified vehicles that is ready for transport. | M06 | 🔁 Both | WS-OWN-05 | API-LST-01 | One listing per verified vehicle. |
| FR-91 | M | The listing shows **vehicle details** pulled from the vehicle profile: vehicle type, number (partly masked to the public), capacity, body type and photos. | M06 | 🔁 Both | WS-OWN-05, WS-CUS-03 | API-LST-07 | Vehicle details copied from profile; number masked in public view. |
| FR-92 | M | The owner selects one or more **types of material** the vehicle can carry from an admin-managed list (e.g., Cement, Steel, Grains, FMCG, Furniture, Electronics, Textiles, Liquids/Tanker, Perishables/Cold chain, Hazardous) and can add notes. | M06 | 🔁 Both | WS-OWN-05 | API-LST-01, API-MST-01 | At least one MATERIAL_TYPE (T-listing_materials). |
| FR-93 | M | The owner enters the **quantity of material** the vehicle can carry: weight (kg/tons), volume (cubic ft/m³), or number of packages/pallets. | M06 | 🔁 Both | WS-OWN-05 | API-LST-01 | Quantity in kg / m³ / packages, not above vehicle capacity. |
| FR-94 | M / S | The owner chooses **Full Truck Load (FTL)** or **Part Truck Load (PTL)**. For PTL, the remaining capacity is tracked and reduced automatically as bookings are accepted. | M06 | 🔁 Both | WS-OWN-05 | API-LST-01 | FTL or PTL; PTL remaining capacity reduced on each accept. |
| FR-95 | M | The owner enters **price details**, using one pricing model: per trip (fixed), per ton, per km or per package. | M06 | 🔁 Both | WS-OWN-05 | API-LST-01 | Price model PER_TRIP / PER_TON / PER_KM / PER_PACKAGE. |
| FR-96 | M / S | The price can be marked **Fixed** or **Negotiable**. For negotiable prices, goods owners can send a counter-offer. | M08 | 🔁 Both | WS-OWN-05, WS-OWN-08, WS-CUS-04 | API-LST-01, API-REQ-08 | Negotiable flag; counter-offers max 3 rounds, 30 min each (JOB-27). |
| FR-97 | M | The price can include or exclude loading/unloading, tolls and taxes. This is shown clearly to the goods owner. | M06 | 🔁 Both | WS-OWN-05, WS-CUS-03 | API-LST-01, API-LST-07 | Inclusion flags shown in the price breakdown. |
| FR-98 | M | The owner sets the **available-from location** (current city/area, picked on a map), **available date & time**, and an optional **available-until** time. | M06 | 🔁 Both | WS-OWN-05 | API-LST-01 | available_location (map / GPS), available_from / available_until. |
| FR-99 | M | The owner can set **preferred destination(s)/routes** (e.g., "Hyderabad → Bengaluru / Chennai") or "Any destination". | M06 | 🔁 Both | WS-OWN-05 | API-LST-01 | T-listing_routes or any_destination flag. |
| FR-100 | M | The owner can assign a **driver** to the listing now or later, before pickup. | M06 | 🔁 Both | WS-OWN-05 | API-LST-08, API-TRP-03 | Driver assigned now or later (before pickup). |
| FR-101 | M | The owner can **edit, pause, re-activate or delete** a listing. A listing with an accepted booking cannot be deleted. | M06 | 🔁 Both | WS-OWN-06 | API-LST-03, API-LST-04 | Edit, pause, activate, delete; delete blocked with an accepted booking. |
| FR-102 | S | The owner can list **multiple vehicles at once** (bulk listing) from the fleet page. | M06 | ✅ Web | WS-OWN-07 | API-LST-05 | Bulk listing (web only, W17). |
| FR-103 | M | Listings **expire automatically** after the available-until time, and the owner is notified to renew. | M06 | 🔁 Both | WS-OWN-06 | API-LST-09 | JOB-04 expiry + N-12 renew prompt. |
| FR-104 | M | Only **KYC-verified owners and vehicles with valid documents** can publish listings (see FR-11). | M06 | 🖧 Server | WS-OWN-05 | API-LST-01, API-KYC-02 | Publish gate: verified owner + vehicle with valid documents. |
| FR-105 | M | Goods Owners can **search listings** by pickup location (radius), destination, date, material type, quantity required, vehicle type, FTL/PTL and price range. | M06 | 🔁 Both | WS-CUS-02 | API-LST-06 | PostGIS ST_DWithin + filters. |
| FR-106 | M | Results are shown as a **list and a map view**, sortable by price, distance to pickup, rating and available time. | M06 | 🔁 Both | WS-CUS-02 | API-LST-06 | List and map views; sort by price, distance, rating, available time. |
| FR-107 | M | The listing detail page shows the vehicle, owner rating, materials accepted, capacity, price breakdown and availability. | M06 | 🔁 Both | WS-CUS-03 | API-LST-07, API-RAT-02 | Detail page with owner rating, materials, capacity, price breakdown, availability. |
| FR-108 | M | The Goods Owner sends a **Booking Request** with pickup address, drop address, material type, quantity, preferred pickup time and an optional counter-offer price. | M08 | 🔁 Both | WS-CUS-04 | API-REQ-01 | Request fields as listed in M08. |
| FR-109 | M | The system **blocks requests that don't fit the listing**: material type not accepted, quantity above remaining capacity, or date outside the availability window. | M08 | 🔁 Both | WS-CUS-04 | API-REQ-09, API-REQ-01 | Fit check on material, capacity and window (ERR-REQ-NOT_FIT_MATERIAL / _CAPACITY / _DATE). |
| FR-110 | M | The **Vehicle Owner responds** to each booking request with one of three options: **Accept**, **Reject** or **Will Be Back Soon**. "Will Be Back Soon" must be followed by Accept or Reject **within 30 minutes**. The full rules are in §7.16 E (FR-135 – FR-144). Counter-offer is optional, depending on §21 Q4. | M08 | 🔁 Both | WS-OWN-08 | API-REQ-04, API-REQ-05, API-REQ-06 | Three owner options; Will Be Back Soon → decide within 30 min. |
| FR-111 | M | On acceptance, a **Shipment/Trip** is created automatically and continues through the normal pickup → tracking → delivery flow (§7.7–§7.9). | M10 | 🖧 Server | WS-OWN-12, WS-CUS-08 | API-REQ-04 | Accept creates Shipment + Trip + escrow PENDING in one transaction. |
| FR-112 | S | Goods Owners can also **post a Load Requirement** (material, quantity, from, to, date, budget). Matching vehicle owners are notified and can send a quote. | M07 | 🔁 Both | WS-CUS-05, WS-OWN-09 | API-LOAD-01, API-LOAD-02 | Load requirement; matching owners notified (N-21). |
| FR-113 | C | Goods Owners can save searches and get alerts when a matching vehicle is listed. | M06 | 🔁 Both | WS-CUS-02 | API-LST-10 | Saved search; JOB-16 alert N-20 (Phase 3). |

#### 17.16 PRS §7.16 · Core Purpose 2: Return Load / Next Pickup from Destination (Backhaul)

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-114 | M | When a trip is marked **Delivered** (POD captured), the system automatically prompts the **Vehicle Owner (and driver)**: *"Your vehicle is free at <Destination>. Make it available for the next pickup?"* | M09 | 🔁 Both | WS-OWN-10 | API-TRP-13 | On EVT-20 → N-10 prompt with Yes / No / Later. |
| FR-115 | M | The owner chooses **Yes, list for return load**, **No, returning empty / going offline**, or **Decide later**. | M09 | 🔁 Both | WS-OWN-10 | API-TRP-13 | Answer YES / NO / LATER stored on the trip. |
| FR-116 | M | If **Yes**, a new **Return Load Listing** is created and pre-filled with: the vehicle, **available location = the delivery (destination) location**, available time = now (editable), **material types, capacity and price copied from the previous listing**. | M09 | 🔁 Both | WS-OWN-10 | API-TRP-13, API-LST-01 | RETURN_LOAD listing pre-filled from the source trip. |
| FR-117 | M | Before publishing, the owner can **edit** the material type, quantity, price, preferred direction (e.g., "back towards origin city" or "any"), maximum pickup radius (e.g., 25 km from destination) and how long the vehicle can wait. | M09 | 🔁 Both | WS-OWN-10 | API-LST-03 | Edit material, quantity, price, direction, radius (CFG-16), wait-until before publishing. |
| FR-118 | S | The owner can turn on **"Auto-list for return load"** in settings, so the vehicle is re-listed automatically after every delivery. The owner still approves every pickup request. | M09 | 🔁 Both | WS-OWN-20 | API-USR-02 | Auto-list setting stored in T-owner_settings. |
| FR-119 | S | Owners can **pre-announce** a return load before delivery, e.g., "Arriving at Chennai at 6 PM, available for loads to Hyderabad". The listing becomes visible when the trip's ETA is within a set time (e.g., 6 h). | M09 | 🔁 Both | WS-OWN-10 | API-LST-01 | Pre-announce; JOB-26 makes it visible when ETA ≤ 6 h (CFG-17). |
| FR-120 | M | Customers near the destination see the vehicle in search results as **"Return Load – Available Now / Arriving Soon"** with a distinct badge. | M06 | 🔁 Both | WS-CUS-02 | API-LST-06 | Return Load badge: Available Now / Arriving Soon. |
| FR-121 | M | A customer sends a **Pickup Request**: pickup address (near the destination), the customer's drop location, material, quantity, time and an optional offered price. | M08 | 🔁 Both | WS-CUS-04 | API-REQ-01 | request_type = RETURN_PICKUP on a RETURN_LOAD listing. |
| FR-122 | M | The system **auto-matches** open Load Requirements (FR-112) and new pickup requests to the return-load vehicle, by distance to pickup, direction of travel, material type, capacity and time. It then **suggests the best matches** to the owner. | M07 | 🔁 Both | WS-OWN-09 | API-LOAD-02 | Matching engine score (distance, direction, time, price). |
| FR-123 | S | Matched loads that go towards the owner's preferred direction or home base are shown with a higher "match score". | M07 | 🔁 Both | WS-OWN-09 | API-LOAD-02 | 30% weight for direction towards preferred route / home base. |
| FR-124 | M | The **Vehicle Owner decides** on every return-load pickup request: **Accept**, **Reject** (with an optional reason) or **Will Be Back Soon** (must decide within 30 min, see §7.16 E). **No pickup is ever assigned without the owner's acceptance.** | M08 | 🔁 Both | WS-OWN-08 | API-REQ-04, API-REQ-05, API-REQ-06 | Same decision flow as Purpose 1; never assigned without Accept. |
| FR-125 | M | Each request shows the owner: pickup distance from the vehicle's current location, the customer's drop location, total trip distance, material, quantity, offered price, estimated earnings, and the customer's rating. | M08 | 🔁 Both | WS-OWN-08 | API-REQ-02 | Card shows pickup distance from the vehicle's current location, drop, km, material, qty, price, earnings, rating. |
| FR-126 | M | The owner can receive **multiple requests** for the same vehicle. Accepting one **auto-declines the others** for FTL; for PTL, it reduces the remaining capacity. | M08 | 🔁 Both | WS-OWN-08 | API-REQ-04 | FTL accept auto-declines others (row lock); PTL reduces remaining capacity. |
| FR-127 | M | If the owner doesn't respond within the response window, or doesn't Accept/Reject within 30 min after "Will Be Back Soon", the request **expires**. The customer is notified and shown other vehicles. | M08 | 🔁 Both | WS-CUS-06 | API-REQ-02 | JOB-03 / JOB-02 expiry → N-05 + alternative vehicles. |
| FR-128 | M | On acceptance, a **new Trip** is created: **Pickup at the destination area → the customer's location**. It follows the full pickup OTP → live tracking → delivery OTP + POD flow. | M10 | 🖧 Server | WS-OWN-12 | API-REQ-04 | New Shipment/Trip from the destination area to the customer's location. |
| FR-129 | M | If there are no accepted requests before the listing's wait-until time, the listing expires. The owner is notified and can extend it or mark the vehicle as returning empty. | M09 | 🔁 Both | WS-OWN-06, WS-OWN-10 | API-LST-09 | Wait-until passed → N-12 with extend / return empty. |
| FR-130 | M | **Chained trips**: after the return trip is delivered, the same prompt (FR-114) appears again, so the vehicle can keep moving with loads. | M09 | 🖧 Server | WS-OWN-10 | API-TRP-13 | Every delivery re-triggers the prompt (chained trips). |
| FR-131 | S | Reports show **return-load utilization**: % of trips with a return load, empty km saved and extra earnings. | M25 | 🔁 Both | WS-OWN-15 | API-RPT-02 | Return-load utilization, empty km saved, extra earnings. |
| FR-132 | M | The Vehicle Owner gets an instant push, SMS or WhatsApp notification for every new booking request or pickup request, with one-tap **Accept / Reject / Will Be Back Soon**. | M13 | 🔁 Both | WS-OWN-08, WS-COM-04 | API-NOT-03, API-USR-05 | N-01 actionable push + WhatsApp/SMS + browser push. |
| FR-133 | M | The Goods Owner/Customer is notified when a request is accepted, rejected, put on hold ("Will Be Back Soon") or expired. | M13 | 🔁 Both | WS-CUS-06, WS-COM-04 | API-NOT-01 | N-02 / N-03 / N-04 / N-05 to the customer. |
| FR-134 | S | The Vehicle Owner is reminded to list the vehicle for a return load if they haven't responded to the post-delivery prompt within 30 min. | M09 | 🖧 Server | — (backend only) | — | JOB-05 reminder N-11 after 30 min (CFG-18). |

#### 17.17 PRS §7.16 · E. Owner Response Options: Accept / Reject / Will Be Back Soon (applies to Purposes 1 & 2)

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-135 | M | Every booking request (Purpose 1) and return-load pickup request (Purpose 2) shows the owner three buttons: **Accept**, **Reject** and **Will Be Back Soon**. | M08 | 🔁 Both | WS-OWN-08 | API-REQ-04, API-REQ-05, API-REQ-06 | Accept / Reject / Will Be Back Soon on every request (both purposes). |
| FR-136 | M | When the owner taps **Will Be Back Soon**, the request status changes to **On Hold** and a **30-minute countdown** starts. | M08 | 🔁 Both | WS-OWN-08 | API-REQ-06 | Status ON_HOLD; hold_expires_at = now + CFG-02 (30 min). |
| FR-137 | M | While a request is On Hold, the owner sees only **Accept** and **Reject**. "Will Be Back Soon" can be used **only once per request** and **cannot be extended**. | M08 | 🔁 Both | WS-OWN-08 | API-REQ-06 | hold_used once (ERR-REQ-HOLD_USED); only Accept/Reject while on hold. |
| FR-138 | M | The customer sees *"The vehicle owner will respond within 30 minutes"* with a **live countdown**. During this time, the customer can **cancel the request** or browse other vehicles. | M08 | 🔁 Both | WS-CUS-06 | API-REQ-02, API-REQ-07, API-TRK-05 | Customer countdown from holdExpiresAt + server clock offset; customer may cancel. |
| FR-139 | M | The owner gets **reminders** at **15 minutes** and **5 minutes** before the hold ends (push, plus SMS/WhatsApp). | M08 | 🖧 Server | — (backend only) | — | JOB-01 reminders at +15 / +25 min → N-09 push + SMS/WhatsApp. |
| FR-140 | M | If the owner does **not Accept or Reject within 30 minutes**, the request is **automatically Expired**. It is **never auto-accepted**. The customer is notified and shown other matching vehicles. | M08 | 🔁 Both | WS-CUS-06 | API-REQ-02 | JOB-02 → EXPIRED (never auto-accept) → N-05. |
| FR-141 | M | While a request is On Hold, the vehicle **stays listed** and can receive other requests. If the owner accepts another request that uses the full capacity (FTL), all requests on hold for that vehicle are **auto-declined**, and those customers are notified. | M08 | 🔁 Both | WS-OWN-08 | API-REQ-04 | Listing stays ACTIVE during hold; an FTL accept auto-declines on-hold requests. |
| FR-142 | S | On **Reject**, the owner can pick an optional reason: Price too low, Route not preferred, Material not suitable, Vehicle/driver not available, or Other. | M08 | 🔁 Both | WS-OWN-08 | API-REQ-05 | Reject reason enum (HLD-Web 9.12). |
| FR-143 | S | Admin can configure the hold duration (**default 30 min**) and the reminder times. | M05 | ✅ Web | WS-ADM-13 | API-ADM-03 | CFG-02 / CFG-03 configurable by admin. |
| FR-144 | S | Reports show each owner's **average response time**, the % of requests put on hold, and the % of holds that expired. Owners who often let holds expire can get a lower ranking in search results. | M25 | 🔁 Both | WS-OWN-15 | API-RPT-02 | Average response time, % on hold, % holds expired; feeds reliability score. |

#### 17.18 PRS §7.17 · Cancellation & No-Show Policy

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-145 | M | The system applies the cancellation rules above **automatically**, using the request/trip status and timestamps. | M15 | 🔁 Both | WS-CUS-08, WS-OWN-12 | API-CNL-02 | Policy engine applies CP-1 to CP-9 automatically. |
| FR-146 | M | Before confirming a cancellation, the app clearly shows the **charge or penalty that will apply**. | M15 | 🔁 Both | WS-CUS-08, WS-OWN-12 | API-CNL-01 | The same engine produces the preview and the final charge. |
| FR-147 | M | Users must choose a **cancellation reason** (list + "Other"). | M15 | 🔁 Both | WS-CUS-08, WS-OWN-12 | API-CNL-02, API-MST-01 | Mandatory CANCEL_REASON from master data. |
| FR-148 | M | Driver arrival at pickup is **verified by geofence** (FR-38) before a customer no-show (CP-5) can be claimed. | M15 | 🖧 Server | — (backend only) | API-CNL-02, API-TRP-06 | CP-5 needs geofence arrival proof (ERR-CNL-NO_GEOFENCE_PROOF). |
| FR-149 | M | If an owner cancels after accepting, the platform **re-offers the load** to other matching vehicles and notifies the customer. | M08 | 🖧 Server | WS-CUS-06, WS-ADM-07 | API-LST-06 | Owner cancels after accepting → alternatives offered to the customer. |
| FR-150 | M | Admin can configure grace periods, waiting time, percentages, minimums and penalties **per city / vehicle type**. | M15 | ✅ Web | WS-ADM-14 | API-ADM-10 | Versioned policy per city and vehicle type. |
| FR-151 | S | Repeated cancellations (e.g., 3 in 7 days) trigger warnings, then a temporary suspension (see §7.19). | M19 | 🖧 Server | WS-ADM-17 | API-TRS-06 | CFG-22 repeat-cancellation warning then suspension (N-28). |
| FR-152 | S | Users can **dispute** a cancellation charge with evidence. Admin can waive it. | M15 | 🔁 Both | WS-OWN-18, WS-ADM-10 | API-CNL-03, API-CNL-04 | Dispute with evidence; admin can waive. |

#### 17.19 PRS §7.18 · Escrow / Advance Payment

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-153 | M | When the owner **accepts** a request, the customer is asked to **pay an advance** (configurable: 0%, 20%, 50% or 100% of the fare) within a time limit (e.g., 30 min). If they don't pay, the booking is released. | M14 | 🔁 Both | WS-CUS-09 | API-PAY-01 | Advance % (CFG-10) within CFG-11, else booking released (JOB-06). |
| FR-154 | M | The payment is held in **escrow** (a nodal/escrow account with the payment gateway). It is **not** paid to the owner straight away. | M14 | 🖧 Server | WS-ADM-08 | API-PAY-03 | Razorpay Route on-hold transfer; double-entry escrow ledger. |
| FR-155 | M | Escrow is **released to the owner** automatically after a successful delivery (delivery OTP + POD), minus the platform commission. | M14 | 🖧 Server | WS-OWN-13 | API-PAY-04 | JOB-07 releases after the claim window, minus commission. |
| FR-156 | M | The remaining balance (if the advance < 100%) is collected at delivery: online, cash or "to-pay" by the consignee. | M14 | 🔁 Both | WS-CUS-09 | API-PAY-01, API-PAY-06 | Balance paid online, or cash/to-pay recorded at delivery. |
| FR-157 | M | If a cancellation happens, the escrow is **split automatically** according to the cancellation rules (§7.17), and refunds go back to the original payment method. | M14 | 🖧 Server | WS-ADM-08 | API-CNL-02 | Escrow split taken from the policy-engine result; refunds via M14. |
| FR-158 | M | If a **dispute or damage claim** is raised within the claim window (e.g., 48 h), the escrow is **frozen** until the claim is resolved. | M14 | 🖧 Server | WS-ADM-08 | API-CLM-01, API-PAY-13 | Escrow frozen when a claim/dispute is raised inside the window. |
| FR-159 | S | Owners can request a **trip advance for the driver** (fuel/toll) from the escrow, up to a configurable % (e.g., 30%), once the pickup OTP is verified. | M14 | 🔁 Both | WS-OWN-13 | API-PAY-05 | Up to CFG-13 % after PICKED_UP. |
| FR-160 | M | Both parties can see the escrow status: Pending, Held, Partially released, Released, Refunded, Frozen. | M14 | 🔁 Both | WS-CUS-09, WS-OWN-13 | API-PAY-04 | Escrow status visible to both parties. |

#### 17.20 PRS §7.19 · Trust & Safety

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-161 | M | **Verified badges**: "KYC Verified", "Documents Valid", "Top Rated", "Reliable Owner". These are shown on listings and profiles. | M19 | 🔁 Both | WS-CUS-03, WS-OWN-17 | API-TRS-01 | Badges computed by JOB-09. |
| FR-162 | M | **Owner Reliability Score (0–100)**, calculated from: request response rate, expired holds, cancellations after acceptance, on-time pickup %, on-time delivery %, damage claims and average rating. | M19 | 🔁 Both | WS-OWN-17 | API-TRS-02 | Owner score formula (M19 rule 2). |
| FR-163 | S | **Customer Reliability Score**, calculated from: cancellations, no-shows, payment delays, disputes and rating. Owners can see it before accepting a request. | M19 | 🔁 Both | WS-OWN-08 | API-TRS-02, API-TRS-01 | Customer score band shown to the owner before accepting. |
| FR-164 | S | Search results rank by match, then reliability score. Low-score users get warnings, then reduced visibility, then suspension. | M06 | 🖧 Server | WS-CUS-02 | API-LST-06 | Ranking: match → featured → score; low scores get warnings / reduced visibility. |
| FR-165 | M | **Fraud checks**: duplicate accounts (same phone/ID/bank), the same vehicle number on multiple owner accounts, unrealistic prices, fake GPS (mock-location detection), and listings for vehicles with expired documents. | M19 | ✅ Web | WS-ADM-17 | API-TRS-05, API-TRK-01 | Duplicate, price, mock-GPS and expired-document rules; app sends isMock + integrity token. |
| FR-166 | S | **Listing moderation**: new owners' first listings and flagged listings go to an admin review queue. | M19 | ✅ Web | WS-ADM-06 | API-TRS-04 | First listing and flagged listings → PENDING_REVIEW. |
| FR-167 | M | Users can **report** a user or listing (fake, unsafe, abusive, overcharging). Admin investigates within the SLA. | M19 | 🔁 Both | WS-COM-07, WS-ADM-19 | API-TRS-03 | Report creates a ticket with SLA. |
| FR-168 | M | Admin can **warn, suspend or permanently block** users and vehicles, with an audit log and a reason shown to the user. | M19 | ✅ Web | WS-ADM-03, WS-ADM-17 | API-TRS-06 | WARN / SUSPEND / BLOCK with reason + audit; N-28. |
| FR-169 | C | **Driver identity check**: the driver takes a selfie before starting each trip, which is matched with their KYC photo. | M19 | 🖧 Server | WS-ADM-17 | API-TRP-22 | Selfie liveness + face match against KYC photo (Phase 3). |
| FR-170 | M | **Restricted goods list** (e.g., illegal items; hazardous goods without a permit). The customer must declare the goods are not restricted when booking. | M05 | 🔁 Both | WS-CUS-04, WS-ADM-15 | API-MST-01, API-REQ-01 | Restricted-goods list + mandatory declaration (ERR-REQ-RESTRICTED_GOODS). |

#### 17.21 PRS §7.20 · Smart Price Suggestion & Demand Heatmap

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-171 | S | When an owner creates a listing or return-load listing, the system shows a **suggested price range** (low / fair / high) based on route distance, vehicle type, material, weight, fuel cost, tolls, season and recent accepted prices on that route. | M18 | 🔁 Both | WS-OWN-05 | API-PRC-01 | P25 / P50 / P75 of lane history; fallback to fare rules. |
| FR-172 | S | When a customer sends a request, the system shows the **typical price** for that route, so customers can tell whether a price is fair. | M18 | 🔁 Both | WS-CUS-04 | API-PRC-02 | Typical (P50) price shown to the customer. |
| FR-173 | S | The system shows a **demand heatmap** to owners: areas/cities with many open loads in the next 24–72 h, so they can plan their return loads. | M18 | 🔁 Both | WS-OWN-16 | API-PRC-03 | JOB-14 H3 heatmap every 15 min. |
| FR-174 | S | **Return-load suggestions**: before delivery (based on ETA), the system suggests "X open loads near <Destination> going towards <Home city>". | M18 | 🔁 Both | WS-OWN-09 | API-PRC-04 | Suggestions for trips with ETA under 6 h. |
| FR-175 | C | **Price alerts**: owners get notified when demand on their preferred routes is high. | M18 | 🔁 Both | WS-OWN-16 | API-PRC-05 | JOB-15 price alerts → N-21 (Phase 3). |
| FR-176 | S | Admin can view and adjust pricing rules, surge factors and minimum/maximum price limits per route. | M18 | ✅ Web | WS-ADM-12 | API-PRC-06 | Surge and min/max per lane (CFG-28). |
| FR-177 | M | Price suggestions are **advisory only**. Owners always set their own final price. | M18 | 🔁 Both | WS-OWN-05 | API-PRC-01 | Advisory only; the owner's price is never changed automatically. |

#### 17.22 PRS §7.21 · Breakdown / Accident / Emergency Handling During a Trip

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-178 | M | The driver can report an incident from the Driver App: **Breakdown**, **Accident**, **Tyre puncture**, **Police/RTO check**, **Road blocked**, **Theft/Robbery**, **Medical emergency**. The report includes photos and the GPS location. | M12 | 🖧 Server | WS-OWN-12 | API-TRP-17 | Incident types with photos + GPS; queued when offline. |
| FR-179 | M | On an incident, the trip status changes to **"On Hold – Incident"**, and the customer, owner and admin are notified immediately with the updated ETA. | M12 | 🔁 Both | WS-CUS-08, WS-OWN-12, WS-ADM-02 | API-TRP-17 | Trip → ON_HOLD_INCIDENT; N-16 with updated ETA. |
| FR-180 | S | **SOS** (FR-67) also shares the live location with emergency contacts and the admin control tower. | M12 | ✅ Web | WS-ADM-02 | API-TRP-18 | SOS shares live location with emergency contacts + control tower. |
| FR-181 | S | For long delays (e.g., more than 4 h) or vehicle failure, the owner or admin can arrange a **replacement vehicle (transshipment)**. The goods are handed over with photos + OTP, and **the same shipment continues** with the new vehicle and driver. | M12 | 🔁 Both | WS-OWN-12, WS-ADM-07 | API-TRP-19 | Replacement vehicle; handover OTP/QR + photos; same shipment continues. |
| FR-182 | S | Tracking continues seamlessly after transshipment. The customer sees both vehicle segments on the route history. | M11 | 🔁 Both | WS-CUS-08 | API-TRK-03 | History query joins all legs of the shipment. |
| FR-183 | C | Show a list of **nearby help points** (mechanics, tyre shops, hospitals, police stations) on the driver's map. | M12 | ➖ App only | — (see HLD-App: MS-DRV-17) | API-TRP-21 | Places search for nearby help points (Phase 3). |
| FR-184 | M | Every incident is logged with a time, location, evidence and resolution, and feeds into claims (§7.23) and reports. | M12 | 🔁 Both | WS-OWN-12, WS-ADM-07 | API-TRP-25 | Incident log with resolution; linked into claim evidence. |
| FR-185 | S | The extra cost of the replacement vehicle is handled by the policy: owner's responsibility for vehicle failure, shared or insured for accidents. | M12 | ✅ Web | WS-OWN-12, WS-ADM-07 | API-TRP-25 | cost_bearer per policy (owner pays for vehicle failure). |

#### 17.23 PRS §7.22 · Digital Transport Documents

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-186 | M | Auto-generate a **digital Lorry Receipt (LR / Bilty / Consignment Note)** when pickup is confirmed. It includes consignor, consignee, vehicle, driver, goods, quantity, weight, freight, and terms. | M17 | 🔁 Both | WS-CUS-10, WS-OWN-12 | API-DOC-01 | LR generated on EVT-19 (pickup confirmed). |
| FR-187 | S | **E-way bill**: auto-generate or attach an e-way bill (via the government API or GSP) when the goods value is above the legal limit, and update the vehicle number on transshipment. | M17 | 🔁 Both | WS-CUS-10, WS-OWN-12 | API-DOC-03 | GSP e-way bill generate/attach; Part-B update on transshipment. |
| FR-188 | S | **Weighbridge slip upload** at pickup (and optionally drop). The system compares it with the declared weight. | M17 | 🖧 Server | WS-OWN-12 | API-TRP-08, API-FILE-01 | Weighbridge slip photo + weight compared with declared (±10%). |
| FR-189 | M | **Overload check**: warn or block if the declared or weighbridge weight is above the vehicle's registered capacity. | M10 | 🔁 Both | WS-CUS-04 | API-REQ-09, API-TRP-08 | Overload warning/block (ERR-REQ-OVERLOAD). |
| FR-190 | M | Store all trip documents in one place: LR, e-way bill, invoice, POD, weighbridge slip and photos. They can be downloaded as a single PDF pack. | M17 | 🔁 Both | WS-CUS-10, WS-OWN-12 | API-DOC-01, API-DOC-02 | All trip documents + merged PDF pack. |
| FR-191 | S | **Driver document wallet**: the driver can show the RC, insurance, permit, licence, LR and e-way bill digitally at checkpoints. | M17 | ➖ App only | — (see HLD-App: MS-DRV-14) | API-DOC-04 | Wallet cached for offline use at trip start. |
| FR-192 | C | Documents carry a **QR code** to check they are genuine (scan → verification page). | M17 | 🔁 Both | WS-PUB-02 | API-DOC-05 | QR → /verify/{code} validity page. |

#### 17.24 PRS §7.23 · Goods Damage / Loss Claims & Insurance

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-193 | M | The consignee can record **"Delivered with remarks"** (damaged / short / wet / tampered) with photos at the time of POD. | M10 | 🔁 Both | WS-PUB-01, WS-CUS-08 | API-TRP-12 | Delivered-with-remarks + photos captured at POD. |
| FR-194 | M | The customer can raise a **claim** within the claim window (e.g., 48 h after delivery). Claim types: Damage, Shortage, Loss, Delay penalty. | M16 | 🔁 Both | WS-CUS-12 | API-CLM-01 | Allowed within the claim window CFG-12 (48 h). |
| FR-195 | M | Claim workflow: **Raised → Under Review → Owner Response → Decision (Approved / Partially Approved / Rejected) → Settled / Closed**. | M16 | 🔁 Both | WS-CUS-12, WS-OWN-18, WS-ADM-11 | API-CLM-02, API-CLM-03, API-CLM-04 | Claim workflow (HLD-Web 9.7). |
| FR-196 | M | The system collects evidence automatically: pickup photos, POD photos, remarks, incident logs, GPS route, stoppages and temperature (if any). | M16 | 🖧 Server | WS-ADM-11 | API-CLM-02 | Auto-evidence: photos, POD, incidents, route, stoppages, sensors. |
| FR-197 | M | The escrow is frozen while a claim is open (FR-158). The approved amount is paid from the escrow or the owner's payout, or by the insurer. | M16 | 🖧 Server | WS-ADM-11 | API-CLM-04, API-PAY-13 | Escrow frozen; settlement order: escrow → payouts → insurer. |
| FR-198 | S | **Optional goods insurance** at booking through an insurance partner. The premium is shown at booking, and the policy certificate is attached to the trip documents. | M16 | 🔁 Both | WS-CUS-04 | API-CLM-05 | Insurance premium at booking; certificate added to documents. |
| FR-199 | S | Insured claims are sent to the insurer with all the evidence. Status updates are shown to the customer. | M16 | 🔁 Both | WS-CUS-12 | API-CLM-02 | Insurer adapter + status updates (N-26). |
| FR-200 | S | Claim SLA: first response within 24 h, decision within 7 days (configurable). It escalates to a senior admin if breached. | M16 | 🖧 Server | WS-ADM-11 | — | JOB-11 SLA escalation (CFG-20). |

#### 17.25 PRS §7.24 · Owner Expenses & Driver Advances

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-201 | S | Owners and drivers can log **trip expenses**: fuel, toll, loading/unloading labour, parking, repairs, food/allowance, police/RTO fines. Each expense can have a receipt photo. | M20 | 🔁 Both | WS-OWN-14 | API-EXP-01, API-FILE-01 | Expense with receipt photo; driver entries need owner approval. |
| FR-202 | C | **FASTag integration**: toll charges are fetched automatically for the vehicle and linked to the trip. | M20 | 🔁 Both | WS-OWN-14 | API-EXP-05 | JOB-17 FASTag sync (Phase 3). |
| FR-203 | S | **Driver advance**: the owner gives a cash/UPI advance to the driver per trip, and the driver settles it against expenses at trip end. | M20 | 🔁 Both | WS-OWN-14 | API-EXP-02 | Advance given → spent → settled. |
| FR-204 | S | **Trip profit report**: freight earned − commission − expenses = **net profit per trip**, also per vehicle and per month. | M20 | 🔁 Both | WS-OWN-15 | API-EXP-03 | Profit per trip, vehicle and month. |
| FR-205 | C | **Fuel efficiency report**: km per litre per vehicle, using fuel entries and GPS distance. | M20 | ✅ Web | WS-OWN-15 | API-EXP-03 | km per litre from GPS distance and fuel entries. |
| FR-206 | C | **Driver payments**: salary or per-trip payment, advances and deductions, with a driver statement. | M20 | ✅ Web | WS-OWN-14 | API-EXP-06 | Driver salary / per-trip statements. |
| FR-207 | C | Expenses can be exported to Excel or an accounting tool (e.g., Tally). | M20 | ✅ Web | WS-OWN-15 | API-EXP-04 | XLSX and Tally XML export. |

#### 17.26 PRS §7.25 · Business (Corporate) Customer Features

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-208 | S | Company account with **multiple users and roles**: Admin, Booker, Approver, Finance and Viewer. | M21 | ✅ Web | WS-BIZ-01 | API-BIZ-01 | BIZ_ADMIN / BOOKER / APPROVER / FINANCE / VIEWER roles. |
| FR-209 | S | **Booking approval workflow**: bookings above a set amount need an approver's sign-off before the request is sent to owners. | M21 | 🔁 Both | WS-BIZ-02 | API-BIZ-02 | Approval rule → PENDING_APPROVAL → N-22 (Approve/Reject also in app). |
| FR-210 | S | **Contract rates**: preferred owners and fixed rates per lane (route) for a contract period. | M21 | ✅ Web | WS-BIZ-03 | API-BIZ-03 | Contract lanes and preferred owners shown first in search. |
| FR-211 | S | **Monthly credit billing** with a credit limit, a consolidated invoice and a payment due date (extends FR-69). | M21 | ✅ Web | WS-BIZ-04 | API-BIZ-04 | Credit limit; JOB-24 monthly statements. |
| FR-212 | C | **Bulk booking** via Excel upload. | M21 | ✅ Web | WS-BIZ-05 | API-BIZ-05 | Excel bulk booking (async job). |
| FR-213 | C | **API / ERP integration**: REST APIs and webhooks to create bookings, get status and tracking, and download POD and invoices (e.g., SAP, Oracle, Tally). | M21 | ✅ Web | WS-BIZ-06 | API-BIZ-06, API-BIZ-09 | Partner API + signed webhooks (HMAC). |
| FR-214 | C | **Cost-centre / branch tagging** on bookings for internal reporting. | M21 | ✅ Web | WS-BIZ-07 | API-BIZ-07 | Cost-centre tags on bookings. |
| FR-215 | S | Business dashboard: spend, on-time %, damage rate, top owners and lane-wise costs. | M21 | ✅ Web | WS-BIZ-08 | API-BIZ-08 | Business dashboard (summary in app). |

#### 17.27 PRS §7.26 · Platform Monetization Features (see §15 Revenue Model)

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| FR-216 | M | Admin can configure the **commission %** per vehicle type, route type and listing type. Return-load trips can have a lower commission. | M22 | ✅ Web | WS-ADM-12 | API-ADM-03 | Commission matrix; lower % for return loads. |
| FR-217 | S | **Owner subscription plans** (e.g., Free / Silver / Gold): more listings, featured placement, lower commission, advanced reports. | M22 | 🔁 Both | WS-OWN-19, WS-ADM-16 | API-MON-01, API-ADM-09 | Plans Free / Silver / Gold; JOB-25 renewal. |
| FR-218 | C | **Featured / boosted listings**: owners pay to show their listing at the top of search for a period. | M22 | 🔁 Both | WS-OWN-06 | API-MON-02 | featured_until boosts ranking (Phase 3). |
| FR-219 | S | **Referral program**: rewards (credit or a commission discount) for referring new owners or customers who complete their first trip. | M22 | 🔁 Both | WS-OWN-19 | API-MON-03 | Referral reward after the referee's first completed trip. |
| FR-220 | C | **Loyalty points** for customers per completed trip, which can be redeemed as fare discounts. | M22 | 🔁 Both | WS-CUS-09 | API-MON-04 | Loyalty points redeemed via wallet (Phase 3). |
| FR-221 | M | Owners get an invoice from the platform for commission and subscription fees (tax-compliant). | M22 | 🔁 Both | WS-OWN-13 | API-MON-05 | GST invoice for commission and subscription. |

#### 17.28 Legal & Compliance (PRS §17)

| Req | Pri | Requirement (PRS) | Module | Web coverage | Web screens | APIs | Design note |
|-----|-----|-------------------|--------|--------------|-------------|------|-------------|
| LC-01 | M | **Location-tracking consent**: drivers must give explicit consent. Location is tracked **only during active trips** and while "on duty", and a clear indicator shows when tracking is on. | M02 | 🖧 Server | WS-COM-06 | API-USR-07, API-TRK-06 | Explicit driver consent; tracking only on duty/trip; visible indicator. |
| LC-02 | M | Use background location **only as allowed by the Google Play and Apple App Store policies**, with a clear explanation in the app and the store listing. | M11 | ➖ App only | — (see HLD-App: MS-COM-13) | — | Prominent disclosure, foreground service, store declarations (HLD-App 4). |
| LC-03 | M | **Terms & Conditions, Privacy Policy, Cancellation & Refund Policy** and **Restricted Goods Policy** are accepted at sign-up, with versions and timestamps stored. | M02 | 🔁 Both | WS-COM-01, WS-COM-06, WS-ADM-20 | API-USR-07, API-ADM-08 | Versioned policy acceptance with timestamp; re-accept on new version (N-33). |
| LC-04 | M | **Account deletion** from inside the app and web (required by app stores). Data is deleted or anonymised, except records that must be kept by law (invoices, tax, trip records). | M02 | 🔁 Both | WS-COM-06 | API-USR-06 | Deletion from app and web; 7-day cooling-off; JOB-19 anonymises; legal records kept. |
| LC-05 | M | Comply with data-protection law: **India DPDP Act 2023** (and GDPR if launching in the EU). This covers consent management, data-access/correction requests and breach notification. | M02 | 🔁 Both | WS-COM-06 | API-USR-07, API-USR-08 | Consent management, data access/correction (JOB-23 SLA), breach runbook. |
| LC-06 | M | **PII protection**: masked phone numbers, encrypted KYC documents, and role-based access to personal data. Access to KYC documents is logged. | M03 | 🔁 Both | WS-ADM-05 | API-FILE-02 | Masked phones, KMS-encrypted KYC, audited access; apps hide PII and block screenshots on sensitive screens. |
| LC-07 | M | **Payments compliance**: PCI-DSS via the payment gateway (no card data stored on the platform), and RBI guidelines for escrow/nodal accounts and payouts. | M14 | 🖧 Server | WS-COM-08 | API-PAY-03 | PCI via Razorpay (no card data stored); RBI escrow/nodal rules. |
| LC-08 | M | **Tax compliance**: GST invoices for freight and commission, TDS where applicable, and e-invoicing if turnover requires it. | M14 | 🔁 Both | WS-CUS-09, WS-OWN-13 | API-PAY-07, API-MON-05 | GST invoices, TDS, e-invoicing when required. |
| LC-09 | M | **Transport law**: vehicle permits, RC, insurance, PUC and fitness validity are checked (VAHAN). The driver licence class matches the vehicle class (SARATHI). E-way bill rules apply. | M03 | 🖧 Server | WS-ADM-05 | API-KYC-05 | VAHAN / SARATHI checks; DL class must match vehicle class. |
| LC-10 | M | **Data retention policy**: location history for 12 months, financial records for 8 years (or as the law requires), and KYC for as long as the account is active + the legal period. | M02 | 🖧 Server | WS-ADM-13 | — | JOB-18 retention: location 12 months, financial records 8 years. |
| LC-11 | M | **Grievance officer** contact details published in the app (as required by Indian IT Rules), with a complaint SLA. | M02 | 🔁 Both | WS-COM-05, WS-ADM-20 | API-ADM-08 | Grievance officer details from content pages. |
| LC-12 | S | **Accessibility & language**: important legal texts are available in the supported regional languages. | M02 | 🔁 Both | WS-COM-06, WS-ADM-20 | API-ADM-08 | Legal texts available in every supported language. |

#### 17.29 Non-Functional Requirements (PRS §9)

| NFR | Category | Requirement (PRS) | Web / backend design |
|-----|----------|-------------------|------|
| NFR-01 | Performance | API response ≤ 500 ms (p95); map/location refresh ≤ 2 sec after the update is received. | Redis hot reads, PostGIS indexes, read replica, CDN, virtual threads; live updates over WebSocket within 2 s (M11). |
| NFR-02 | Scalability | Support 10,000 concurrent active trips at launch and scale horizontally to 100,000+. | Stateless pods + HPA, separate Tracking Service, Kafka partitioned by tripId, Timescale compression. |
| NFR-03 | Availability | 99.9% uptime for tracking and booking services. | Multi-AZ deployment, circuit breakers, provider fallbacks, blue/green releases (Master HLD 14). |
| NFR-04 | Security | HTTPS/TLS 1.2+, encryption at rest, OWASP Top 10 compliance, JWT/OAuth2 authentication, rate limiting. | Security design (HLD-Web 15): TLS, JWT, RBAC, OWASP, rate limits. |
| NFR-05 | Privacy | Driver location is shared only during an active trip. Phone numbers are masked. Comply with data-protection law (e.g., DPDP Act / GDPR). | Masked DTOs, tracking accepted only for active trips (M11 rule 1), KMS encryption. |
| NFR-06 | Battery & Data | The Driver App uses optimized background location (adaptive frequency) and stays under 5% battery drain per hour. | Server accepts variable ping intervals; never polls the driver device. |
| NFR-07 | Offline | The Driver App works with poor network: it queues status updates, POD and GPS points, and syncs later. | Idempotent APIs; late/out-of-order pings accepted. |
| NFR-08 | Usability | Simple UI for drivers with large buttons, regional languages and voice prompts. The booking flow is ≤ 5 steps. | Booking wizard in 5 steps (WS-CUS-04). |
| NFR-09 | Accessibility | Web portal follows WCAG 2.1 AA. | WCAG 2.1 AA; axe checks in Playwright. |
| NFR-10 | Compatibility | Android 8+, iOS 14+, latest 2 versions of Chrome/Edge/Safari/Firefox. | Browser matrix: latest 2 versions of Chrome, Edge, Safari, Firefox. |
| NFR-11 | Data Retention | Trip and location history kept for 12 months (configurable). POD and invoices kept as per tax law. | Timescale 12-month retention, JOB-18. |
| NFR-12 | Observability | Centralized logging, monitoring, alerting and crash reporting. | Micrometer/Prometheus, OpenTelemetry, Loki, alerts (Master HLD 15). |
| NFR-13 | Backup & DR | Daily backups. RPO ≤ 15 min, RTO ≤ 1 hour. | RDS PITR, cross-region replica, S3 versioning (Master HLD 16). |
| NFR-14 | Localization | Multiple currencies, time zones, distance units (km/miles) and languages. | UTC storage, unit/currency conversion, localized messages (HLD-Web 3.4). |

#### 17.30 Channel Features (PRS §6: A = app only, W = web only, C = common)

| ID | Feature (PRS) | Web coverage | Web screens | Note |
|----|---------------|--------------|-------------|------|
| A1 | Share live GPS location in the background during a trip (adaptive frequency, battery-optimized) | ➖ App only | — (see HLD-App: MS-DRV-07) | Background GPS engine (F24, HLD-App 7); server ingest API-TRK-01. |
| A2 | Offline buffering of GPS points, status updates and POD; auto-sync when back online | ➖ App only | — (see HLD-App: MS-DRV-19) | Offline buffering and sync (F28, HLD-App 8). |
| A3 | Turn-by-turn navigation to pickup and drop | ➖ App only | — (see HLD-App: MS-DRV-04) | Navigation hand-off to Google/Apple Maps. |
| A4 | Arrived at Pickup / Arrived at Drop with geofence validation | ➖ App only | — (see HLD-App: MS-DRV-05, MS-DRV-11) | Client geofence check, server re-check (API-TRP-06 / API-TRP-10). |
| A5 | Enter pickup OTP + capture goods photos, item count, loading confirmation | ➖ App only | — (see HLD-App: MS-DRV-06) | Pickup OTP/QR + goods photos, count, loading confirmation. |
| A6 | Capture the weighbridge slip photo | ➖ App only | — (see HLD-App: MS-DRV-06) | Weighbridge slip photo. |
| A7 | Delivery OTP + POD: signature on screen, photos, receiver name, remarks (damaged/short) | ➖ App only | — (see HLD-App: MS-DRV-12) | Delivery OTP + POD with signature, photos, remarks. |
| A8 | Incident reporting (breakdown, accident, puncture, theft…) with photos + location | ➖ App only | — (see HLD-App: MS-DRV-08) | Incident reporting with photos + location. |
| A9 | SOS / emergency button | ➖ App only | — (see HLD-App: MS-DRV-09) | SOS with SMS fallback when offline. |
| A10 | Goods handover during transshipment (OTP + photos) | ➖ App only | — (see HLD-App: MS-DRV-10) | Handover QR/OTP + photos during transshipment. |
| A11 | Driver selfie check before starting a trip | ➖ App only | — (see HLD-App: MS-DRV-03) | Selfie liveness check before trip start. |
| A12 | Driver document wallet: show RC, licence, LR and e-way bill at checkpoints | ➖ App only | — (see HLD-App: MS-DRV-14) | Document wallet cached offline. |
| A13 | Expense entry with receipt photo (fuel, toll, labour) and settling driver advances | ➖ App only | — (see HLD-App: MS-DRV-13, MS-OWN-13) | Expense entry with receipt photo; settlement of driver advance. |
| A14 | Mock-location / fake-GPS detection | 🖧 Server | WS-ADM-17 | App flags mock locations; server fraud rule raises alerts in WS-ADM-17. |
| A15 | Actionable push notifications: Accept / Reject / Will Be Back Soon straight from the notification | ➖ App only | — (see HLD-App: MS-OWN-06, MS-OWN-07) | Actionable push with Accept / Reject / Will Be Back Soon (web equivalent is the inbox, C10). |
| A16 | Return-Load prompt right after delivery ("Available for next pickup at <Destination>?") | ➖ App only | — (see HLD-App: MS-OWN-08, MS-DRV-16) | Return-load prompt right after delivery (web equivalent WS-OWN-10). |
| A17 | Hold-countdown reminders (15 min / 5 min left) as push alerts | ➖ App only | — (see HLD-App: MS-OWN-06) | Hold-countdown reminder pushes at 15 and 5 minutes left. |
| A18 | Show pickup OTP / QR to the driver at handover | ➖ App only | — (see HLD-App: MS-CUS-08) | Pickup OTP/QR shown big for the driver to scan (web also displays it on WS-CUS-08). |
| A19 | Masked calling (tap to call driver/owner/customer) | ➖ App only | — (see HLD-App: MS-COM-11) | Masked calling via phone dialler. |
| A20 | Biometric login (fingerprint / face) and stay-logged-in | ➖ App only | — (see HLD-App: MS-COM-03) | Biometric login / app lock. |
| A21 | Voice prompts & large-button driver UI in regional languages | ➖ App only | — (see HLD-App: MS-DRV-01, MS-DRV-05, MS-DRV-06, MS-DRV-12) | Voice prompts and large-button driver UI in regional languages. |
| A22 | Driver "On Duty / Off Duty" switch (controls location tracking) | ➖ App only | — (see HLD-App: MS-DRV-01) | On Duty / Off Duty switch controls tracking. |
| W1 | Admin dashboard & control tower: live map of all trips + alert panel | ✅ Web | WS-ADM-02 | Admin control tower. |
| W2 | User, owner, driver and vehicle management: approve, warn, suspend, block | ✅ Web | WS-ADM-03, WS-ADM-04 | User, owner, driver and vehicle management. |
| W3 | KYC review & listing moderation queue | ✅ Web | WS-ADM-05, WS-ADM-06 | KYC review and listing moderation queues. |
| W4 | Configuration: pricing rules, commission, cancellation policy, hold duration, reminder times, vehicle types, material list, cities, restricted goods | ✅ Web | WS-ADM-12, WS-ADM-13, WS-ADM-14, WS-ADM-15 | Configuration of pricing, commission, policy, timers and master data. |
| W5 | Subscription plans & featured-listing setup | ✅ Web | WS-ADM-16 | Subscription plans and featured-listing setup. |
| W6 | Fraud alerts & investigation | ✅ Web | WS-ADM-17 | Fraud alerts and investigation. |
| W7 | Claims & disputes decision, escrow freeze/release override, cancellation waiver | ✅ Web | WS-ADM-08, WS-ADM-10, WS-ADM-11 | Claims/disputes decisions, escrow overrides, cancellation waivers. |
| W8 | Payout processing & payment reconciliation | ✅ Web | WS-ADM-08, WS-ADM-09 | Payout processing and reconciliation. |
| W9 | Roles & permissions, audit log | ✅ Web | WS-ADM-21, WS-ADM-22 | Roles, permissions and audit log. |
| W10 | Content management: FAQ, T&C, privacy policy versions, grievance officer details | ✅ Web | WS-ADM-20 | Content management (FAQ, policies, grievance officer). |
| W11 | Manual assign / re-offer trips, transshipment arranged by admin | ✅ Web | WS-ADM-07 | Manual assign / re-offer; admin-arranged transshipment. |
| W12 | Company users & roles (Admin, Booker, Approver, Finance, Viewer) | ✅ Web | WS-BIZ-01 | Company users and roles. |
| W13 | Approval-workflow rules & contract rates per route | ✅ Web | WS-BIZ-02, WS-BIZ-03 | Approval rules and contract rates (one-tap approve is also in the app, C29). |
| W14 | Bulk booking via Excel upload | ✅ Web | WS-BIZ-05 | Bulk booking via Excel upload. |
| W15 | API keys, webhooks, ERP integration setup | ✅ Web | WS-BIZ-06 | API keys, webhooks, ERP integration. |
| W16 | Monthly credit billing, consolidated invoices, cost-centre reports | ✅ Web | WS-BIZ-04, WS-BIZ-07 | Credit billing, consolidated invoices, cost centres. |
| W17 | Bulk vehicle listing and bulk vehicle/driver upload | ✅ Web | WS-OWN-03, WS-OWN-07 | Bulk vehicle/driver upload and bulk listing. |
| W18 | Advanced reports & analytics (multi-filter, charts, lane-wise costs, fuel efficiency, profit per vehicle) + Excel/PDF/Tally export + scheduled email reports | ✅ Web | WS-ADM-18, WS-OWN-15, WS-CUS-13 | Advanced reports, exports and schedules (apps show summaries only). |
| W19 | Public tracking page for the consignee (no login, link expires after delivery) | ✅ Web | WS-PUB-01 | Public tracking page for the consignee (no app needed). |
| W20 | Trip document pack download (LR + e-way bill + invoice + POD as one PDF) for many trips at once | ✅ Web | WS-CUS-10 | Bulk trip-document download. |
| C1 | Registration & login (mobile OTP), forgot password, logout from all devices | 🔁 Both | WS-COM-01 | Registration and OTP login (+ biometric in app). |
| C2 | Profile, saved addresses, language selection | 🔁 Both | WS-COM-02 | Profile, addresses, language. |
| C3 | KYC & vehicle document upload | 🔁 Both | WS-COM-03 | KYC upload (camera in app, file on web). |
| C4 | Document expiry reminders | 🔁 Both | WS-COM-03, WS-OWN-01 | Document expiry reminders. |
| C5 | Add / edit vehicles and drivers | 🔁 Both | WS-OWN-02, WS-OWN-04 | Vehicles and drivers (bulk is web only). |
| C6 | Create / edit / pause a Vehicle Availability Listing (material, quantity, price, location, date, routes) | 🔁 Both | WS-OWN-05, WS-OWN-06 | Vehicle availability listing. |
| C7 | Return-Load listing: edit material, quantity, price, direction before publishing; auto-list setting | 🔁 Both | WS-OWN-10 | Return-load listing edit and auto-list. |
| C8 | Search vehicle listings (list + map), filters, sort | 🔁 Both | WS-CUS-02, WS-CUS-03 | Search listings (list + map). |
| C9 | Send booking / pickup request, post a Load Requirement | 🔁 Both | WS-CUS-04, WS-CUS-05 | Booking/pickup request and load posting. |
| C10 | Requests inbox: Accept / Reject / Will Be Back Soon with the 30-min countdown | 🔁 Both | WS-OWN-08 | Requests inbox with Accept / Reject / Will Be Back Soon and 30-min countdown. |
| C11 | Request status (Requested / On Hold countdown / Accepted / Rejected / Expired), cancel request | 🔁 Both | WS-CUS-06 | Request status with countdown; cancel. |
| C12 | Cancellation with charge preview and reason | 🔁 Both | WS-CUS-08, WS-OWN-12 | Cancellation with charge preview and reason. |
| C13 | Live tracking of the vehicle on a map, ETA, trip timeline, route history | 🔁 Both | WS-CUS-08, WS-OWN-11 | Live tracking (single trip / fleet). |
| C14 | Share tracking link (SMS / WhatsApp / copy link) | 🔁 Both | WS-CUS-08 | Share tracking link. |
| C15 | Alerts: delay, route deviation, long stop, incident | 🔁 Both | WS-COM-04, WS-ADM-02 | Delay, deviation, long-stop and incident alerts. |
| C16 | Payments & escrow: pay the advance, see escrow status, pay the balance, refunds | 🔁 Both | WS-CUS-09, WS-COM-08 | Payments and escrow. |
| C17 | Earnings, escrow release & payouts view | 🔁 Both | WS-OWN-13 | Earnings, escrow release and payouts. |
| C18 | Trip documents: view & download LR, e-way bill, invoice, POD | 🔁 Both | WS-CUS-10, WS-OWN-12 | Trip documents. |
| C19 | Smart price suggestion & demand heatmap | 🔁 Both | WS-OWN-05, WS-OWN-16 | Price suggestion and demand heatmap. |
| C20 | Ratings & reviews | 🔁 Both | WS-CUS-11 | Ratings and reviews. |
| C21 | Raise and track a damage claim / dispute with evidence | 🔁 Both | WS-CUS-12, WS-OWN-18 | Claims and disputes. |
| C22 | Support tickets, FAQ / help centre, in-app chat | 🔁 Both | WS-COM-05 | Support tickets, FAQ, chat. |
| C23 | Notification centre & preferences | 🔁 Both | WS-COM-04, WS-COM-02 | Notification centre and preferences. |
| C24 | Reliability score & verified badges (own score; badges on listings) | 🔁 Both | WS-OWN-17, WS-CUS-03 | Reliability score and badges. |
| C25 | Report a user / listing | 🔁 Both | WS-COM-07 | Report a user / listing. |
| C26 | Basic dashboard (today's requests, active trips, spend/earnings summary) | 🔁 Both | WS-OWN-01, WS-CUS-01 | Basic dashboard. |
| C27 | Goods insurance purchase at booking | 🔁 Both | WS-CUS-04 | Goods insurance at booking. |
| C28 | Subscription purchase, referral & loyalty | 🔁 Both | WS-OWN-19, WS-CUS-09 | Subscription, referral, loyalty. |
| C29 | Booking approval (approve / reject a booking) | 🔁 Both | WS-BIZ-02 | Business booking approval. |
| C30 | Legal: accept T&C/privacy, consent management, delete account | 🔁 Both | WS-COM-06 | Legal: policies, consent, delete account. |

---

## 18. LLD Checklist & Templates

### 18.1 LLD Checklist per Module

- [ ] Class diagram (Controller, UseCase/Service, Domain entities, Repository, Adapter, Event, Job)
- [ ] Sequence diagram for each main use case
- [ ] State machine with all allowed transitions (§9) and guard conditions
- [ ] API spec for each API ID: path, method, headers (Idempotency-Key), request JSON, response JSON, validations, error codes (§13), roles
- [ ] DDL for each table (§8): types, constraints, FKs, indexes, partitioning; Flyway script name
- [ ] Events produced/consumed (§10) with JSON schema
- [ ] Jobs (§11): trigger, idempotency, failure handling
- [ ] Config keys used (§12) and their default values
- [ ] Notifications (§14): template keys per language
- [ ] Web screens (§6): wireframe, field list, validation messages, empty/loading/error states, accessibility notes
- [ ] Security: roles, ownership check, PII masking, audit
- [ ] Test cases: unit, integration (Testcontainers), API (RestAssured), UI (Playwright), covering each linked AC
- [ ] Traceability: every requirement of the module (§17) is linked to a class/method/test

### 18.2 API Spec Template (copy into the LLD)

```yaml
api_id: API-REQ-06
name: Owner taps "Will Be Back Soon"
method: POST
path: /api/v1/requests/{requestId}/hold
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body: {}            # none
validations:
  - request.owner == caller                 # ERR-ACCESS-NOT_OWNER
  - request.status == REQUESTED             # ERR-REQ-INVALID_STATE
  - request.hold_used == false              # ERR-REQ-HOLD_USED
effects:
  - status = ON_HOLD, hold_used = true, hold_started_at = now, hold_expires_at = now + CFG-02
  - schedule JOB-01 (+15, +25), JOB-02 (+30); cancel JOB-03
  - outbox EVT-10 RequestOnHold → N-03 to customer
response_200: { requestId, status: ON_HOLD, holdExpiresAt, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-REQ-INVALID_STATE, ERR-REQ-HOLD_USED]
requirements: [FR-136, FR-137, FR-138, FR-139]
tests: [AC-08]
```

### 18.3 Table DDL Template

```sql
-- V12__request_booking_requests.sql
CREATE TABLE booking_requests (
  id                uuid PRIMARY KEY,
  listing_id        uuid NOT NULL REFERENCES listings(id),
  customer_id       uuid NOT NULL REFERENCES users(id),
  status            varchar(20) NOT NULL,
  hold_used         boolean NOT NULL DEFAULT false,
  hold_started_at   timestamptz,
  hold_expires_at   timestamptz,
  response_deadline timestamptz NOT NULL,
  -- … other columns from §5 M08 …
  version           integer NOT NULL DEFAULT 0,
  created_at        timestamptz NOT NULL DEFAULT now(),
  updated_at        timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_req_listing_status ON booking_requests(listing_id, status);
CREATE INDEX ix_req_hold_expiry    ON booking_requests(hold_expires_at) WHERE status = 'ON_HOLD';
```

---

*End of HLD-Web.*
