# High-Level Design (HLD): TransTrack — Open-Source Goods Transport & Vehicle Booking Platform

## 1. System Overview & 100% Open-Source Tech Stack

### 1.1 Business Goal
Build **TransTrack**, a 100% open-source **Vehicle Availability Marketplace, Return Load & Live Goods Tracking Platform** where:
- **Super Admin (`ADMIN_SUPER`)** provisions **Admin Operations (`ADMIN_OPS`)** users (plus Finance/Support Admins and `BIZ_ADMIN` accounts) with database **Username & temporary BCrypt Password** (`must_change_password = TRUE`) and governs platform configuration & audit—without directly onboarding or approving vehicles.
- **Unified Login Entry, Instant Role-Based HTML Routing & Self-Service Password Change:** Individual Customers self-register/login via Mobile OTP on the main Customer Login page (`/`), while **Admin-enrolled users** (`ADMIN_OPS`, `ADMIN_FINANCE`, `ADMIN_SUPPORT`, `ADMIN_SUPER`, `BIZ_ADMIN`, and credential-provisioned `OWNER` accounts) can sign in directly on the **same Customer Login page (`/`) using their Username & Password** (plus TOTP MFA when enabled). Immediately upon database credential verification—with zero extra clicks or time waste—the platform identifies their role from `user_roles`, navigates straight to their respective HTML portal (`/admin/dashboard.html`, `/business/dashboard.html`, `/owner/dashboard.html`, or `/customer/dashboard.html`), and provides a **Change Password** option (`POST /api/v1/auth/password/change`) so they can replace the Admin-assigned password.
- **Admin Operations (`ADMIN_OPS`)** onboards & registers **Vehicle Owners (`OWNER`)**, adds **Vehicles** under each Owner with all required compliance documents (RC, Insurance, Permit, Fitness, PUC) uploaded to private **MinIO** storage (starting as `UNAVAILABLE`), and verifies Driver KYC.
- **Vehicle Owners (`OWNER`)** onboard/invite **Drivers (`DRIVER`)** under their fleet (supporting new phone creation, existing-phone OTP/App consent invites, multi-Owner driver relationships via `owner_driver_relationships`, and **"I drive this vehicle myself"** Owner-Driver mode), assign active verified drivers to vehicles (`vehicle_driver_links`), and toggle vehicles **`Available` / `Unavailable`**—**only `Available` vehicles display to Customers**.
- **Customers & Business Users** self-register (or use B2B portals), search available vehicles, send **Booking Requests** (with optional B2B approval), and track shipments live.
- **Vehicle Owners always decide** on every booking request (**Accept / Reject / Counter-Offer / 30-min Hold "Will Be Back Soon"**).
- **Drivers** execute trips via a **mobile-only Flutter Driver App**, streaming batch GPS pings (`POST /pings`) and capturing Pickup/Delivery OTP + Proof of Delivery (POD).
- Upon delivery, the vehicle transitions to `AVAILABLE_FOR_RETURN_LOAD` and the owner is prompted to publish a **`RETURN_LOAD` listing at the destination** so vehicles do not return empty.

### 1.2 Actors, Roles & Portals
| Actor / Role | Portal / App | Key Responsibilities |
| :--- | :--- | :--- |
| **Customer** (`CUSTOMER`) | Customer Portal (`/customer`), Customer App | Individual self-service OTP onboarding; search `Available` FTL/PTL vehicles, send booking requests, pay into escrow, track shipments live, view trip history. |
| **Business Customer** (`BIZ_ADMIN`, `BIZ_BOOKER`, `BIZ_APPROVER`, `BIZ_FINANCE`, `BIZ_VIEWER`) | Business Portal (`/business/dashboard.html`), Customer App | Enrolled with Username & Password; signs in on `/` -> auto-routed to `/business/dashboard.html` with Change Password support; multi-user corporate booking (`BIZ_BOOKER` -> `BIZ_APPROVER`), corporate billing, and audit trails. |
| **Vehicle Owner** (`OWNER`) | Vehicle Owner Portal (`/owner/dashboard.html`), Owner App | Onboarded by `ADMIN_OPS` (supports Username & Password login on `/` -> instant redirect to `/owner/dashboard.html` + Change Password, or Phone OTP); creates/invites Drivers (`owner_driver_relationships`) or self-enrolls ("I drive this vehicle myself"), links active KYC-verified drivers to vehicles (`vehicle_driver_links`), toggles vehicles **Available / Unavailable** (controlling Customer visibility), responds to booking requests, monitors earnings. |
| **Driver** (`DRIVER`) | **Driver App (Mobile Only)** | Accepts Owner fleet invitations (can hold relationships with multiple Owners, blocked while `ON_TRIP`), completes Driver KYC, drives assigned vehicle, verifies Pickup/Delivery OTP, sends REST batch GPS pings (`POST /pings`), uploads POD, reports incidents. |
| **Super Admin** (`ADMIN_SUPER`) | Admin Portal (`/admin/dashboard.html`) | Signs in with credentials (+ TOTP MFA) -> routed to `/admin/dashboard.html`; provisions & manages `ADMIN_OPS`, `ADMIN_FINANCE`, `ADMIN_SUPPORT`, and `BIZ_ADMIN` users with Username + temporary Password, master data & operational thresholds (`M05`), Partner ERP keys, and audit logs (does not onboard/approve vehicles). |
| **Admin Operations & Staff** (`ADMIN_OPS`, `ADMIN_FINANCE`, `ADMIN_SUPPORT`) | Admin Portal (`/admin/dashboard.html`) | Enrolled by `ADMIN_SUPER` with Username + initial Password (`must_change_password = TRUE`); signs in on `/` -> instantly routed to `/admin/dashboard.html` with **Change Password** option. `ADMIN_OPS`: Onboards Vehicle Owners (`OWNER`), registers Vehicles & uploads 5 compliance documents to MinIO, verifies Driver KYC, monitors Control Tower. `ADMIN_FINANCE`: Escrow/payouts. `ADMIN_SUPPORT`: Tickets & account status. |
| **Public / Consignee** (`PUBLIC`) | Public Pages (`/track/{token}`, `/verify/{code}`) | View live shared tracking link and verify digital LR/POD documents without login. |
| **Partner ERP** (`PARTNER_API`) | Partner REST API | Programmatic booking, tracking, and ERP integration using scoped API keys. |

### 1.3 100% Open-Source Technology Stack
| Layer | Open-Source Technology | Purpose |
| :--- | :--- | :--- |
| **Web Portals & Public SSR** | **React 18 + TypeScript + Vite + Leaflet/OSM + Thymeleaf** | React SPAs for `/customer`, `/business`, `/owner`, `/admin`; Thymeleaf SSR for `/track/{token}` and `/verify/{code}`. |
| **Mobile Apps** | **Flutter 3.x + MapLibre / OpenStreetMap** | Cross-platform Android/iOS apps for Customer, Owner, and Driver (mobile-only) with offline GPS buffering. |
| **Routing & Maps** | **OpenStreetMap (OSM) + OSRM** | Open-source map tiles, route geometry, road distance, and ETA calculation. |
| **Backend Services** | **Java 21 LTS + Spring Boot 3.x (Spring Modulith + Quartz)** | Modular monolith Core Service + Quartz Scheduler (30-min Hold expiry, reminders) + separate Tracking Service & Notification Service. |
| **Relational & Spatial DB** | **PostgreSQL 16 + PostGIS** | ACID storage for users, KYC, `vehicle_driver_links`, listings, bookings, escrow, and spatial search (`ST_DWithin`). |
| **Time-Series Telemetry DB** | **TimescaleDB** | PostgreSQL extension for high-volume GPS breadcrumb hypertables and trip replay. |
| **Cache & Real-Time State** | **Redis 7** | Latest vehicle coordinates, geofence state, session/rate-limit state, and hold timers. |
| **Event Streaming** | **Apache Kafka** | Asynchronous backbone for domain events, GPS ping ingestion, geofence/deviation alerts, and notifications. |
| **Object Storage** | **MinIO (Open-Source S3)** | Self-hosted S3-compatible storage for KYC documents, LR/Bilty PDFs, weighbridge slips, and POD photos/signatures. |
| **Edge & Cloud Deployment** | **Traefik + Docker Compose + Coolify / K3s** | TLS termination (Let's Encrypt), WebSocket/STOMP upgrades, local dev via Docker Compose, and self-hosted Coolify/K3s production. |

---

## 2. System Architecture Diagram

Standalone source: [hld_architecture.mmd](file:///c:/Chari_Local/TrainingPPT/docs/diagrams/hld_architecture.mmd)

```mermaid
flowchart LR
    subgraph WebClients["Web Portals & Public Pages (100% Open-Source)"]
        CustWeb["Customer Portal (/customer)\nReact 18 + Vite + Leaflet/OSM"]
        BizWeb["Business Portal (/business)\nBIZ_ADMIN/BOOKER/APPROVER/FINANCE/VIEWER"]
        OwnerWeb["Vehicle Owner Portal (/owner)\nReact 18 + Vite + Leaflet/OSM"]
        AdminWeb["Admin Portal (/admin)\nADMIN_SUPER/OPS/FINANCE/SUPPORT"]
        PublicWeb["Public Track & Verify (/track, /verify)\nSpring Boot Thymeleaf SSR"]
    end

    subgraph MobileClients["Mobile Apps & Partner ERP"]
        CustApp["Customer App (Flutter 3.x + MapLibre/OSM)"]
        OwnerApp["Owner App (Flutter 3.x + MapLibre/OSM)"]
        DriverApp["Driver App - Mobile Only\n(Flutter 3.x + GPS + Offline Sync)"]
        PartnerAPI["PARTNER_API\n(Business ERP via API Key)"]
    end

    subgraph Edge["Edge & API Gateway"]
        Traefik["Traefik Reverse Proxy\n(TLS Let's Encrypt, Rate Limit, WS Upgrade)"]
    end

    subgraph Backend["Backend Services (Java 21 LTS + Spring Boot 3.x)"]
        CoreSvc["Core Service (Spring Modulith)\nAuth, KYC, Listings, Bookings, Escrow, Quartz Jobs"]
        TrackSvc["Tracking Service\nREST Batch GPS (/pings) + STOMP/WS + Geofence/ETA"]
        NotifSvc["Notification Service\nPush, Email, SMS/Webhook Dispatch"]
    end

    subgraph Data["Data, Messaging & Storage (100% Open-Source)"]
        Postgres[("PostgreSQL 16 + PostGIS\nUsers, Vehicles, vehicle_driver_links, Listings, Trips")]
        Timescale[("TimescaleDB\nGPS Breadcrumb Hypertables & Trip Replay")]
        Redis[("Redis 7\nLatest Vehicle Location, Session & Hold Cache")]
        Kafka[("Apache Kafka\nDomain Events, GPS Stream, Alerts")]
        MinIO[("MinIO (Open-Source S3)\nKYC Docs, LR/Bilty, POD Photos & Signatures")]
        OSRM["OSRM + OpenStreetMap Tiles\nRouting, Distance & ETA"]
    end

    CustWeb & BizWeb & OwnerWeb & AdminWeb & PublicWeb -- "HTTPS + WSS (STOMP)" --> Traefik
    CustApp & OwnerApp & PartnerAPI -- "HTTPS + WSS" --> Traefik
    DriverApp -- "HTTPS REST (POST /pings, OTP, POD)" --> Traefik

    Traefik -- "/api/* & SSR" --> CoreSvc
    Traefik -- "/api/tracking/* & /ws/*" --> TrackSvc

    CoreSvc -- "SELECT ... FOR UPDATE + @Version" --> Postgres
    CoreSvc -- "Quartz 30-min Hold & Cache" --> Redis
    CoreSvc -- "Publish Domain Events" --> Kafka
    CoreSvc -- "KYC, LR & POD Storage" --> MinIO
    CoreSvc -- "Distance & Fare Calc" --> OSRM

    TrackSvc -- "Latest Loc & Geofence State" --> Redis
    TrackSvc -- "Publish GPS & Alert Events" --> Kafka
    TrackSvc -- "Route & ETA" --> OSRM
    TrackSvc -- "STOMP Broadcast" --> Traefik

    Kafka -- "Persist GPS Batches" --> Timescale
    Kafka -- "Consume Alerts & Milestones" --> NotifSvc
    NotifSvc -- "Web/Mobile Push & Alerts" --> Traefik
```

---

## 3. End-to-End User & System Workflow Diagram

Standalone source: [hld_workflow.mmd](file:///c:/Chari_Local/TrainingPPT/docs/diagrams/hld_workflow.mmd)

```mermaid
flowchart TD
    Start(["Start: Admin Governance & Unified Login"]) --> OpsCreate["1. ADMIN_SUPER Enrolls Users (Username + Initial Password)\nUsers Login at Customer Login (/) -> Instant Role Redirect to Respective HTML Page + Change Password"]
    OpsCreate --> OpsFleet["1B. ADMIN_OPS Onboards OWNER + Registers Vehicles & 5 MinIO Docs (UNAVAILABLE)"]
    OpsFleet --> DriverLink["2. OWNER Creates/Invites DRIVER (Consent + Driver KYC)\nor 'I drive myself' -> Assigns via vehicle_driver_links"]
    DriverLink --> Listing["3. OWNER Toggles Vehicle AVAILABLE\n(FTL or PTL, Capacity, Location, Rate -> Visible to Customers)"]

    Listing --> Search["4. Customer / Business Searches Available Vehicles\n(Customer Portal/App or Business Portal)"]
    Search --> Req["Send Booking Request\n(Optional B2B BIZ_APPROVER Step)"]
    Req --> OwnerResp{"Owner Responds\n(Always Decides)"}

    OwnerResp -- "Reject" --> Rejected(["Request Rejected"])
    OwnerResp -- "Counter-Offer" --> Counter["Customer Reviews Counter-Offer"] --> OwnerResp
    OwnerResp -- "Will Be Back Soon" --> Hold["30-Min Hold via Quartz Scheduler\n(Reminders Sent; Auto-Expires if No Decision)"]
    Hold --> OwnerResp

    OwnerResp -- "Accept" --> Lock{"3. Concurrency Lock\n(SELECT ... FOR UPDATE + @Version)"}
    Lock -- "Conflict" --> Conflict(["409 Conflict: Prevent Double-Booking"])
    Lock -- "Acquired" --> Escrow["Create Shipment & Trip\nFund Escrow & Generate Pickup OTP"]

    Escrow --> Pickup["Driver Mobile App: Pickup Arrival\nVerify Pickup OTP + Goods Photos"]
    Pickup --> Pings["4. Driver App Sends REST Batch GPS Pings\n(POST /pings every 10-30s, Offline Buffer)"]
    Pings --> Track["Tracking Service -> Redis (Latest Loc) + Kafka\n-> TimescaleDB + WebSocket/STOMP Broadcast"]
    Track --> Alerts["Geofence, ETA & Route Deviation Alerts\n(Live on Portals, Apps & /track/{token})"]
    Alerts --> Arrived{"Reached Destination?"}
    Arrived -- "No" --> Pings

    Arrived -- "Yes" --> Delivery["5. Driver Captures Delivery OTP + POD\n(Photos, Signature -> MinIO; Escrow Released)"]
    Delivery --> ReturnState["Vehicle Moves to AVAILABLE_FOR_RETURN_LOAD"]
    ReturnState --> Prompt["Owner Prompted: Available for Next Pickup?"]
    Prompt -- "Yes" --> ReturnLoad["RETURN_LOAD Listing Created at Destination\n(Pre-filled & Editable; Trips Chain)"]
    ReturnLoad --> Search
    Prompt -- "No" --> Idle(["Vehicle Idle / Offline"])
```

---

## 4. Core Components & Responsibilities

### 4.1 Core Service (Java 21 + Spring Boot 3.x + Spring Modulith + Quartz)
- **Role-Separated Onboarding & 4-Table Driver Model:** `ADMIN_SUPER` provisions `ADMIN_OPS`; `ADMIN_OPS` onboards `OWNER` accounts and registers `vehicles` (`status = 'UNAVAILABLE'`) with all 5 compliance documents (**RC, Insurance, Permit, Fitness, PUC**) stored in private MinIO. `OWNER` invites/creates Drivers (`owner_driver_relationships`); the Driver uploads DL photo, unique `license_number`, and `license_expiry` to MinIO, verified automatically via **SARATHI API** where available or routed to **`ADMIN_OPS` manual review** (`APPROVED` & non-expired required for trips; Admins can set `SUSPENDED` for compliance violations).
- **6-Point Vehicle Availability Validation & Listings (`FTL` / `PTL` / `RETURN_LOAD`):** Vehicles start as `UNAVAILABLE` (hidden from Customers). When the Owner clicks **Make Available**, the backend validates: (1) RC, Insurance, Permit, Fitness, and PUC are `APPROVED` and non-expired, (2) an `ACTIVE` Driver is linked (`vehicle_driver_links`), (3) Driver KYC is `APPROVED` and non-expired, (4) current vehicle location is set, (5) `FTL`/`PTL` is chosen, and (6) freight rate & capacity are configured—either publishing/activating the listing or returning the exact `missingRequirements[]` checklist.
- **Document Expiry Automation (`JOB-08 DocumentExpiryReminderJob`):** Quartz runs daily to send 30, 15, and 7-day expiry reminders to **both `OWNER` and `ADMIN_OPS`**. Upon expiry, marks the document `EXPIRED`, sets `vehicles.is_verified = FALSE`, automatically pauses active Customer listings (`PAUSED`), and blocks republishing until renewed documents are uploaded and approved.
- **Booking Request & Owner Response Workflow:** Handles Customer/Business booking requests (including `BIZ_APPROVER` gate for corporate accounts). Enforces Owner decision (**Accept / Reject / Counter-Offer / 30-min Hold**). Quartz Scheduler manages 30-minute Hold reminders and automatic expiry.
- **Concurrency, Availability & Booking Race-Condition Prevention:** Uses `@Transactional` + PostgreSQL row locks (`SELECT ... FOR UPDATE`) + JPA `@Version` optimistic locking, rechecking vehicle and listing status before every critical transition. Blocks `UNAVAILABLE` during `BOOKED` or `ON_TRIP` for `FTL` (and hides `FTL` listings once `BOOKED`); for `PTL`, pauses new bookings (`PAUSED`) while allowing existing accepted shipments to complete.
- **Escrow & Return Load Transition:** Creates Shipment & Trip records, funds escrow on acceptance, releases escrow upon Delivery OTP + POD verification, transitions the vehicle to `AVAILABLE_FOR_RETURN_LOAD`, and prompts the owner to publish a pre-filled `RETURN_LOAD` listing at the destination.

### 4.2 Tracking Service (Spring Boot + Redis + Kafka + TimescaleDB + STOMP)
- **REST Batch GPS Ingestion (`POST /pings`):** Receives buffered GPS batches from the Flutter Driver App (optimized for intermittent mobile networks).
- **Real-Time Broadcast & Persistence:** Updates Redis with the latest vehicle coordinates, publishes GPS events to Apache Kafka, persists historical breadcrumbs into TimescaleDB for trip replay, and broadcasts live updates over WebSocket/STOMP to Portals, Apps, and `/track/{token}`.
- **Geofence, ETA & Deviation Engine:** Evaluates pickup/drop geofence entry, recalculates ETA via OSRM, and emits stoppage or route-deviation alerts to Kafka.

### 4.3 Notification Service (Spring Boot + Kafka Consumer)
- Consumes domain and tracking events from Kafka to dispatch push notifications (hold reminders, return-load prompts, arrival alerts), emails, and `PARTNER_API` webhooks.

---

## 5. Security & Test/Prod Deployment Topology

### 5.1 Security Controls
- **Unified Credential Identification, Instant Portal Routing & Change Password (`M01-Identity`):** Supports both Phone-First OTP (for self-service `CUSTOMER` onboarding on `/`) and **Username + BCrypt Password authentication directly from the Customer Login page (`/`)** (`POST /api/v1/auth/login/credentials`) for all Admin-enrolled users. Upon matching `users.username` (or `email`) and `users.password_hash` (plus TOTP code if `mfa_enabled = TRUE`), the backend immediately resolves `user_roles`, returns the deterministic `redirectUrl` (`/admin/dashboard.html`, `/business/dashboard.html`, `/owner/dashboard.html`, or `/customer/dashboard.html`) for instant navigation without extra steps, and flags `mustChangePassword = true` whenever the user still holds an Admin-created password so they can update it via **`POST /api/v1/auth/password/change`**.
- **Authentication & Multi-Role RBAC:** JWT tokens carry a list of roles (`CUSTOMER`, `BIZ_*`, `OWNER`, `DRIVER`, `ADMIN_*`) so users such as Owner-Drivers can switch contexts seamlessly. `PARTNER_API` uses scoped HMAC/API keys.
- **Resource Ownership & Multi-Owner Driver Isolation:** Only `ADMIN_SUPER` manages Admin roles; only `ADMIN_OPS` registers Owners and Vehicles; only the owning `OWNER` can toggle their vehicles `AVAILABLE`/`UNAVAILABLE`, manage their own `owner_driver_relationships` and `vehicle_driver_links` (strictly isolated from other Owners' relationships), and accept/reject requests. Only the linked `DRIVER` can submit `POST /pings`, Pickup/Delivery OTP, and POD via the mobile-only Driver App.
- **Transport & Storage Security:** Traefik enforces HTTPS/WSS via Let's Encrypt; MinIO stores KYC and POD artifacts in private buckets accessed via short-lived pre-signed URLs.

### 5.2 Test & Production Deployment Topology
- **Local / Student Test Environment (Docker Compose):**
  - Runs `Core Service`, `Tracking Service`, `Notification Service`, `React Portals`, `PostgreSQL + PostGIS + TimescaleDB`, `Redis`, `Kafka`, `MinIO`, `OSRM`, and `Traefik` via a single `docker-compose.yml`.
- **Production Environment (Self-Hosted Coolify / K3s):**
  - Deployed on open-source **Coolify** or **K3s** (lightweight Kubernetes) behind **Traefik** with automated SSL.
  - Stateless Spring Boot services scale horizontally; **Kafka** and **Redis** coordinate real-time STOMP broadcasts across replicas, while **PostgreSQL/TimescaleDB** and **MinIO** run on persistent volumes with automated backups.
