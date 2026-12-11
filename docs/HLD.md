# High-Level Design (HLD): TransTrack — Open-Source Goods Transport & Vehicle Booking Platform

## 1. System Overview & 100% Open-Source Tech Stack

### 1.1 Business Goal
Build **TransTrack**, a 100% open-source **Vehicle Availability Marketplace, Return Load & Live Goods Tracking Platform** where:
- **Vehicle Owners** onboard vehicles, link drivers (`vehicle_driver_links`, supporting both hired drivers and Owner-Drivers), and publish **Listings** (`FTL` / `PTL`).
- **Customers & Business Users** search listings, send **Booking Requests** (with optional B2B approval), and track shipments live.
- **Vehicle Owners always decide** on every booking request (**Accept / Reject / Counter-Offer / 30-min Hold "Will Be Back Soon"**).
- **Drivers** execute trips via a **mobile-only Flutter Driver App**, streaming batch GPS pings (`POST /pings`) and capturing Pickup/Delivery OTP + Proof of Delivery (POD).
- Upon delivery, the vehicle transitions to `AVAILABLE_FOR_RETURN_LOAD` and the owner is prompted to publish a **`RETURN_LOAD` listing at the destination** so vehicles do not return empty.

### 1.2 Actors, Roles & Portals
| Actor / Role | Portal / App | Key Responsibilities |
| :--- | :--- | :--- |
| **Customer** (`CUSTOMER`) | Customer Portal (`/customer`), Customer App | Search FTL/PTL listings, send booking requests, pay into escrow, track shipments live, view trip history. |
| **Business Customer** (`BIZ_ADMIN`, `BIZ_BOOKER`, `BIZ_APPROVER`, `BIZ_FINANCE`, `BIZ_VIEWER`) | Business Portal (`/business`), Customer App | Multi-user corporate booking with role-based approval workflows (`BIZ_BOOKER` -> `BIZ_APPROVER`), corporate billing, and audit trails. |
| **Vehicle Owner** (`OWNER`) | Vehicle Owner Portal (`/owner`), Owner App | Complete Owner & Vehicle KYC, link/assign drivers (`vehicle_driver_links`), create `FTL`/`PTL` & `RETURN_LOAD` listings, respond to booking requests, monitor earnings. |
| **Driver** (`DRIVER`) | **Driver App (Mobile Only)** | Drives assigned vehicle (hired or Owner-Driver), verifies Pickup/Delivery OTP, sends REST batch GPS pings (`POST /pings`), uploads POD, reports incidents. |
| **Platform Admin** (`ADMIN_SUPER`, `ADMIN_OPS`, `ADMIN_FINANCE`, `ADMIN_SUPPORT`) | Admin Portal (`/admin`) | KYC verification, live fleet & incident monitoring, escrow/payout operations, pricing & cancellation policy config. |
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
    Start(["Start: Fleet Onboarding & Listing"]) --> KYC["1. Owner & Vehicle KYC + Driver Assignment\n(vehicle_driver_links: Hired Driver or Owner-Driver)"]
    KYC --> Listing["Owner Creates Listing\n(FTL or PTL, Capacity, Route, Price)"]

    Listing --> Search["2. Customer / Business Searches Listings\n(Customer Portal/App or Business Portal)"]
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
- **KYC & Driver Linking:** Manages Owner/Vehicle KYC documents in MinIO and links vehicles to drivers via `vehicle_driver_links` (supporting multi-vehicle owners, hired drivers, and Owner-Drivers).
- **Listings (`FTL` / `PTL` / `RETURN_LOAD`):** Publishes available vehicle listings with material types, capacity, pricing model, and PostGIS spatial indexing.
- **Booking Request & Owner Response Workflow:** Handles Customer/Business booking requests (including `BIZ_APPROVER` gate for corporate accounts). Enforces Owner decision (**Accept / Reject / Counter-Offer / 30-min Hold**). Quartz Scheduler manages 30-minute Hold reminders and automatic expiry.
- **Concurrency & Double-Booking Prevention:** Uses PostgreSQL pessimistic row locking (`SELECT ... FOR UPDATE`) combined with JPA optimistic locking (`@Version`) when accepting a booking, guaranteeing zero double-booking.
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
- **Authentication & Multi-Role RBAC:** JWT tokens carry a list of roles (`CUSTOMER`, `BIZ_*`, `OWNER`, `DRIVER`, `ADMIN_*`) so users such as Owner-Drivers can switch contexts seamlessly. `PARTNER_API` uses scoped HMAC/API keys.
- **Resource Ownership:** Only the owning `OWNER` can manage their vehicles, `vehicle_driver_links`, listings, and accept/reject requests. Only the linked `DRIVER` can submit `POST /pings`, Pickup/Delivery OTP, and POD via the mobile-only Driver App.
- **Transport & Storage Security:** Traefik enforces HTTPS/WSS via Let's Encrypt; MinIO stores KYC and POD artifacts in private buckets accessed via short-lived pre-signed URLs.

### 5.2 Test & Production Deployment Topology
- **Local / Student Test Environment (Docker Compose):**
  - Runs `Core Service`, `Tracking Service`, `Notification Service`, `React Portals`, `PostgreSQL + PostGIS + TimescaleDB`, `Redis`, `Kafka`, `MinIO`, `OSRM`, and `Traefik` via a single `docker-compose.yml`.
- **Production Environment (Self-Hosted Coolify / K3s):**
  - Deployed on open-source **Coolify** or **K3s** (lightweight Kubernetes) behind **Traefik** with automated SSL.
  - Stateless Spring Boot services scale horizontally; **Kafka** and **Redis** coordinate real-time STOMP broadcasts across replicas, while **PostgreSQL/TimescaleDB** and **MinIO** run on persistent volumes with automated backups.
