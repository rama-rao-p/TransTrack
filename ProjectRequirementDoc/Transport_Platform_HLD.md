# TransTrack: High-Level Requirements & Design Document (HLD)

| Item | Detail |
|------|--------|
| Document | High-Level Requirements & Design Document (HLD) |
| Product | **TransTrack**: Vehicle Availability Marketplace, Return Load & Live Goods Tracking Platform |
| Source requirements | [Transport_Platform_Requirements.md](./Transport_Platform_Requirements.md) (PRS v1.4). FR / NFR / LC / AC IDs below refer to that document |
| Version | 1.1 (Draft): adds companion HLD-Web and HLD-App documents |
| Date | 07-Dec-2026 |
| Status | For review |
| Audience | Business owner, Product owner, Solution architect, Dev leads (Web, Mobile, Backend), QA lead, DevOps |

> 📘 **Companion detailed HLDs (use these to write the LLD):**
>
> | Document | Covers | Use it for |
> |----------|--------|------------|
> | [Transport_Platform_HLD_Web.md](./Transport_Platform_HLD_Web.md) | Spring Boot backend (shared by web and apps) + Owner, Customer, Business, Admin portals + public pages: 25 modules, 74 web screens, 175 APIs, tables, events, jobs, config, error codes, notifications | Backend LLD + web LLD |
> | [Transport_Platform_HLD_App.md](./Transport_Platform_HLD_App.md) | Flutter Customer, Owner and Driver apps: 29 feature modules, 64 mobile screens, GPS engine, offline sync, push & deep links, local storage, device security | Mobile LLD |
>
> Both documents contain a **full traceability matrix**: every PRS requirement (FR-01 – FR-221, NFR-01 – NFR-14, LC-01 – LC-12, A1 – A22, W1 – W20, C1 – C30) mapped to modules, screens and APIs, with **0 missing**.

---

## Table of Contents

1. [Purpose & Scope](#1-purpose--scope)
2. [Business Context](#2-business-context)
3. [High-Level Requirements (HLR)](#3-high-level-requirements-hlr)
4. [High-Level Non-Functional Requirements](#4-high-level-non-functional-requirements)
5. [Technology Decisions](#5-technology-decisions)
6. [Solution Architecture](#6-solution-architecture)
7. [Backend Design (Spring Boot)](#7-backend-design-spring-boot)
8. [Web Application Design](#8-web-application-design)
9. [Mobile App Design (Flutter)](#9-mobile-app-design-flutter)
10. [Key Process Flows](#10-key-process-flows)
11. [Data Architecture](#11-data-architecture)
12. [Integration Architecture](#12-integration-architecture)
13. [Security Architecture](#13-security-architecture)
14. [Deployment & Infrastructure](#14-deployment--infrastructure)
15. [Observability & Operations](#15-observability--operations)
16. [How NFRs Are Met](#16-how-nfrs-are-met)
17. [Testing Approach](#17-testing-approach)
18. [Delivery Roadmap & Team](#18-delivery-roadmap--team)
19. [Architecture Decision Records (ADR) Summary](#19-architecture-decision-records-adr-summary)
20. [Risks, Assumptions & Open Items](#20-risks-assumptions--open-items)

---

## 1. Purpose & Scope

### 1.1 Purpose
This document turns the detailed product requirements (PRS) into:
- a short list of **High-Level Requirements (HLR)** that the business can sign off, and
- a **High-Level Design**: technology choices, architecture, modules, data, integrations, security, deployment and delivery plan that the engineering team can build from.

### 1.2 In Scope
- **Web Application**: Vehicle Owner Web Portal, Customer (Goods Owner / Business) Web Portal, Admin Portal and Public Tracking Page. Built with **Java + Spring Boot + Maven**.
- **Mobile Apps**: Customer App, Vehicle Owner App and Driver App for **Android and iOS**.
- **Backend services**, database, messaging, integrations and cloud infrastructure.

### 1.3 Out of Scope
Same as PRS §5.2: warehouse management, customs, GPS hardware manufacturing and multi-depot route optimization in v1.

---

## 2. Business Context

### 2.1 Vision
A marketplace where **vehicle owners list vehicles that are ready for transport** (material type, quantity, price). **Goods owners find and book them.** Every vehicle is **tracked live** from pickup to delivery. **After delivery, the vehicle is offered for a return load from the destination**, so it doesn't drive back empty. **The vehicle owner always decides** with **Accept / Reject / Will Be Back Soon (decide within 30 min)**.

### 2.2 Context Diagram

```mermaid
flowchart LR
    GO["Goods Owner / Business Customer"] -- "search, book, pay, track" --> TT(("TransTrack Platform"))
    VO["Vehicle Owner / Fleet Owner"] -- "list vehicles, accept/reject, earnings" --> TT
    DR["Driver"] -- "GPS, pickup/drop OTP, POD, incidents" --> TT
    CN["Consignee / Receiver"] -- "tracking link, delivery OTP" --> TT
    AD["Admin / Support / Finance"] -- "operate, configure, moderate" --> TT
    TT -- "maps, ETA" --> MAP["Maps API"]
    TT -- "payments, escrow, payouts" --> PG["Payment Gateway"]
    TT -- "OTP, SMS, WhatsApp, email, push" --> MSG["Messaging Providers"]
    TT -- "KYC, VAHAN, SARATHI, e-way bill" --> GOV["Govt / KYC APIs"]
    TT -- "goods insurance" --> INS["Insurance Partner"]
    TT -- "FASTag, accounting" --> OTH["FASTag / Tally / ERP"]
```

---

## 3. High-Level Requirements (HLR)

> **Channel**: 📱 App, 🖥️ Web, 🔁 Both (see PRS §6.3 – §6.5). **Phase**: 1 = MVP, 2, 3 (see PRS §13).

### 3.1 Core Marketplace (the two core purposes)

| HLR | High-Level Requirement | Detailed Reqs (PRS) | Channel | Phase |
|-----|------------------------|---------------------|---------|-------|
| **HLR-01** | ⭐ Vehicle owners can **list vehicles ready for transport** with material types, quantity/capacity (FTL/PTL), price (model + fixed/negotiable), available location/time and preferred routes. | FR-90 – FR-104 | 🔁 | 1 |
| **HLR-02** | Goods owners can **search listings** (location radius, route, date, material, quantity, vehicle type, price) on a list and map, and **send booking requests**. Requests that don't fit the listing are blocked. | FR-105 – FR-113, FR-18 – FR-27 | 🔁 | 1 |
| **HLR-03** | ⭐ The vehicle owner **responds to every request** with **Accept / Reject / Will Be Back Soon**. "Will Be Back Soon" puts the request **On Hold for 30 minutes**, with reminders. If there is no decision in that time, the request **expires** (it is never auto-accepted). | FR-110, FR-124, FR-135 – FR-144 | 🔁 + 📱 push | 1 |
| **HLR-04** | ⭐ After delivery, the owner is prompted to make the vehicle **available for a return load at the destination**. The vehicle is re-listed (pre-filled and editable), matched with nearby loads, and the owner decides on each pickup request. Trips can chain. | FR-114 – FR-131 | 🔁 + 📱 prompt | 1 (matching: 2) |
| **HLR-05** | Pricing is configurable by admin. **Smart price suggestions** and a **demand heatmap** help owners and customers. The owner sets the final price. | FR-28 – FR-31, FR-171 – FR-177 | 🔁 | 1 / 2 |

### 3.2 Trip Execution & Tracking

| HLR | High-Level Requirement | Detailed Reqs (PRS) | Channel | Phase |
|-----|------------------------|---------------------|---------|-------|
| **HLR-06** | **Pickup** with navigation, geofenced arrival, **pickup OTP**, goods photos, weighbridge slip and overload check. | FR-37 – FR-42, FR-188, FR-189 | 📱 Driver | 1 |
| **HLR-07** | **Live vehicle tracking**: location every 10–30 s, route, ETA, timeline, share link, geofence, deviation and stoppage alerts, offline buffering and trip replay. | FR-43 – FR-55 | 📱 send / 🔁 view | 1 |
| **HLR-08** | **Delivery** with geofenced arrival, **delivery OTP**, **POD** (signature, photos, remarks), partial/returned goods. The POD is shared automatically. | FR-56 – FR-62, FR-193 | 📱 Driver | 1 |
| **HLR-09** | **Incidents & breakdowns**: report, SOS, "On Hold – Incident" status, **transshipment** to a replacement vehicle with continuous tracking. | FR-178 – FR-185, FR-67 | 📱 / 🖥️ Admin | 1 / 2 |
| **HLR-10** | **Digital transport documents**: LR/bilty, e-way bill, invoice, POD and document pack, plus a driver document wallet. | FR-186 – FR-192 | 🔁 | 1 / 2 |

### 3.3 Money & Policies

| HLR | High-Level Requirement | Detailed Reqs (PRS) | Channel | Phase |
|-----|------------------------|---------------------|---------|-------|
| **HLR-11** | **Payments & escrow**: the customer pays an advance on acceptance, the money is held in escrow, released after POD, frozen on a claim, and split on cancellation. Invoices, refunds and owner payouts are included. | FR-68 – FR-73, FR-153 – FR-160 | 🔁 / 🖥️ Finance | 1 |
| **HLR-12** | **Cancellation & no-show policy** (rules CP-1 – CP-9), applied automatically with a charge preview. Admin can configure it. | FR-145 – FR-152 | 🔁 / 🖥️ config | 1 |
| **HLR-13** | **Damage/loss claims & goods insurance**, with evidence collected automatically and an SLA. | FR-193 – FR-200 | 🔁 / 🖥️ Admin | 1 / 2 |
| **HLR-14** | **Owner expenses & driver advances**: fuel, toll (FASTag), profit per trip. | FR-201 – FR-207 | 📱 entry / 🖥️ reports | 2 / 3 |
| **HLR-15** | **Monetization**: commission (lower for return loads), subscriptions, featured listings, referrals, loyalty. | FR-216 – FR-221 | 🔁 / 🖥️ config | 1 – 3 |

### 3.4 Users, Trust & Operations

| HLR | High-Level Requirement | Detailed Reqs (PRS) | Channel | Phase |
|-----|------------------------|---------------------|---------|-------|
| **HLR-16** | **Onboarding & identity**: OTP login, role-based sign-up, profiles, languages and biometric login (app). | FR-01 – FR-07 | 🔁 | 1 |
| **HLR-17** | **KYC & fleet management**: driver/owner/vehicle documents, expiry reminders. Only verified vehicles can be listed. | FR-08 – FR-17 | 🔁 | 1 |
| **HLR-18** | **Trust & safety**: verified badges, reliability score, fraud checks, moderation, reporting, suspension, restricted goods. | FR-161 – FR-170 | 🔁 / 🖥️ Admin | 1 / 2 |
| **HLR-19** | **Notifications**: push (with action buttons), SMS, WhatsApp, email and in-app, for every status change and request. | FR-63 – FR-67, FR-132 – FR-134 | 🔁 | 1 |
| **HLR-20** | **Ratings, support tickets, FAQ and chat.** | FR-74 – FR-78 | 🔁 | 1 / 2 |
| **HLR-21** | **Admin portal & control tower**: dashboards, live map of all trips, user/vehicle management, configuration, roles, audit log. | FR-79 – FR-85 | 🖥️ | 1 |
| **HLR-22** | **Reports & analytics** with exports. | FR-86 – FR-89 | 🖥️ (summary 🔁) | 1 / 2 |
| **HLR-23** | **Business customer features**: multiple users, approvals, contract rates, credit billing, bulk booking, API/ERP integration. | FR-208 – FR-215 | 🖥️ | 2 / 3 |
| **HLR-24** | **Legal & compliance**: location consent, T&C/privacy, account deletion, DPDP Act, PCI-DSS via the gateway, GST, transport law, data retention, grievance officer. | LC-01 – LC-12 | 🔁 | 1 |

---

## 4. High-Level Non-Functional Requirements

| ID | Category | Target | PRS |
|----|----------|--------|-----|
| HNFR-01 | Performance | API p95 ≤ 500 ms; tracking update visible ≤ 2 s after it is received; search ≤ 1 s | NFR-01 |
| HNFR-02 | Scalability | 10,000 concurrent trips at launch, growing to 100,000+ (≈ 700 → 7,000 location pings/sec) | NFR-02 |
| HNFR-03 | Availability | 99.9% for booking, request and tracking services | NFR-03 |
| HNFR-04 | Security & Privacy | OWASP Top 10, TLS 1.2+, encryption at rest, RBAC, masked PII, DPDP Act | NFR-04, NFR-05, LC |
| HNFR-05 | Mobile efficiency | Driver App battery use < 5% per hour while tracking; works on 2G/3G and offline | NFR-06, NFR-07 |
| HNFR-06 | Usability & Accessibility | Booking in ≤ 5 steps; regional languages; WCAG 2.1 AA on web | NFR-08, NFR-09 |
| HNFR-07 | Compatibility | Android 8+, iOS 14+, latest 2 versions of major browsers | NFR-10 |
| HNFR-08 | Data retention, backup & DR | RPO ≤ 15 min, RTO ≤ 1 h; retention as in LC-10 | NFR-11, NFR-13 |
| HNFR-09 | Observability | Centralized logs, metrics, traces, alerts, crash reporting | NFR-12 |
| HNFR-10 | Time accuracy | The 30-min hold, reminders, response windows and claim windows are accurate to ±30 s and survive restarts | FR-136 – FR-140 |

---

## 5. Technology Decisions

### 5.1 Web Application: Java + Spring Boot + Maven (chosen by the business)

| Layer | Technology | Why |
|-------|-----------|-----|
| Language | **Java 21 LTS** (or the latest LTS at project start) | Long-term support; virtual threads (Project Loom) handle many concurrent I/O calls (maps, SMS, payments) |
| Framework | **Spring Boot 3.x** (latest stable) | Production-ready, huge ecosystem, matches the team's choice |
| Build | **Maven** (multi-module, parent POM + BOM) | Chosen by the business; standard for Spring; one `mvn clean install` builds everything, including the web UI |
| Modular structure | **Spring Modulith** | Enforces clean module boundaries inside one deployable (modular monolith) |
| REST API | Spring Web MVC + **springdoc-openapi** (Swagger UI) | Contract-first, documented APIs shared by the web and mobile apps |
| Real-time | **Spring WebSocket + STOMP** (Redis relay) and Server-Sent Events | Live tracking map and request countdown pushed to web clients |
| Security | **Spring Security 6** + OAuth2 Resource Server (JWT) | OTP login, RBAC, method-level security |
| Data access | **Spring Data JPA (Hibernate)** + **Hibernate Spatial** + **Flyway** | ORM with PostGIS geo queries and versioned DB migrations |
| Messaging | **Spring for Apache Kafka** | Event-driven: location stream, domain events, notifications |
| Scheduling | **Quartz Scheduler (clustered, JDBC store)** | Reliable 30-min hold expiry, reminders, listing expiry and claim windows that survive restarts |
| Resilience | **Resilience4j** (circuit breaker, retry, rate limiter) | Protects calls to maps, SMS, payments and government APIs |
| Caching | **Spring Cache + Redis** | Latest vehicle location, config, sessions/OTP, rate limits |
| Validation & mapping | Jakarta Bean Validation, **MapStruct**, Lombok | Less boilerplate, safe DTO mapping |
| PDF generation | **OpenPDF / Flying Saucer (Thymeleaf templates → PDF)** | LR, invoice, POD and document pack |
| Excel | **Apache POI** | Bulk upload and exports |
| Web UI | **React 18 + TypeScript (Vite)**, built by Maven via **frontend-maven-plugin** | Rich interactive UI (live maps, countdowns, dashboards). Packaged and versioned with the Maven build |
| Web UI components | **MUI (Material UI)**, **React Query**, **Google Maps JS API**, **Recharts**, **i18next** | Fast UI building, server-state caching, maps, charts, multi-language |
| Server-rendered pages | **Thymeleaf** (for the public tracking page and emails/PDF templates) | Fast, SEO-free, lightweight page for consignees with no login |

> **Note on the web UI:** Spring Boot + Java + Maven is the backbone of the web application (APIs, business logic, security, build and deployment). The browser UI is built in **React + TypeScript** and **bundled by Maven** into the same release, so the team still runs one Maven build. *Alternative:* if the team is Java-only, the Admin Portal can be built with **Thymeleaf + HTMX** server-side pages. It would be less interactive for the live maps.

### 5.2 Mobile Apps: **Flutter** (decision)

**Decision: Flutter (Dart)** for all three apps (Customer, Vehicle Owner, Driver), from one shared codebase for Android and iOS. Small native modules (Kotlin/Swift) are used only where the device needs special handling (background location service).

#### 5.2.1 Options Compared

| Criteria (weight) | **Flutter** | React Native | Native (Kotlin + Swift) | Ionic / Capacitor |
|-------------------|:-----------:|:------------:|:-----------------------:|:-----------------:|
| One codebase for Android + iOS (high) | ✅ Yes | ✅ Yes | ❌ Two codebases | ✅ Yes |
| Performance on **low-cost Android phones** used by drivers (high) | ✅ Very good (compiled to native ARM, own rendering) | 🟡 Good (new architecture) | ✅ Best | ❌ Weaker (WebView) |
| **Background GPS, offline, camera, signature, push with action buttons** (high) | ✅ Mature plugins + easy native channels | ✅ Mature libraries | ✅ Full control | 🟡 Limited |
| Consistent UI on all devices (medium) | ✅ Pixel-identical | 🟡 Uses platform widgets | 🟡 Built twice | ✅ |
| Development speed & cost (high) | ✅ Fast (hot reload, one team) | ✅ Fast | ❌ ~1.8× effort | ✅ Fast |
| Fit with Java backend team (medium) | ✅ Dart is easy for Java developers (typed, OOP, similar syntax) | 🟡 JavaScript/TypeScript | ✅ Kotlin is close to Java | 🟡 JS/TS |
| Long-term support & community (medium) | ✅ Google, very large | ✅ Meta, very large | ✅ | 🟡 |
| **Overall** | **⭐ Best fit** | Good alternative | Too costly for 3 apps × 2 platforms | Not suitable for driver tracking |

#### 5.2.2 Why Flutter
1. **Three apps × two platforms from one codebase.** Shared login, maps, payments, notifications and UI components reduce effort by about 40–50% compared with native.
2. **Driver phones are often low-cost Android devices.** Flutter's compiled code and own rendering give smooth maps and forms on them.
3. **All needed device features are available**: background location, camera, signature, local database, biometrics and actionable push notifications.
4. **Dart is easy for a Java team** (static types, classes, async/await), so backend developers can help on the apps.
5. **Native fallback is simple.** The Android foreground location service and iOS significant-location monitoring can be written in Kotlin/Swift and called from Flutter.

#### 5.2.3 Mobile Technology Stack

| Need | Package / Technology |
|------|----------------------|
| Language / SDK | **Flutter 3.x (latest stable), Dart 3** |
| App structure | One Flutter **mono-repo** (managed by **Melos**): `customer_app`, `owner_app`, `driver_app` + shared packages `core_api`, `core_ui`, `core_auth`, `core_maps`, `core_notifications` |
| State management | **Riverpod** (or BLoC) |
| Networking | **Dio** + OpenAPI-generated Dart client (from springdoc) |
| Background location (Driver) | **flutter_background_geolocation** (Transistor Software; commercial licence for Android release builds) *or* a custom Kotlin foreground service + Swift CoreLocation via platform channels |
| Maps & navigation | **google_maps_flutter**; navigation hand-off to Google Maps / Apple Maps (or Google Navigation SDK) |
| Offline storage & sync queue | **Drift (SQLite)** for queued GPS points, status updates and POD uploads; **WorkManager** for background sync |
| Camera, images, documents | **camera**, **image_picker**, **flutter_image_compress**, **file_picker** |
| Signature (POD) | **signature** package |
| Push notifications | **Firebase Cloud Messaging (firebase_messaging)** + **flutter_local_notifications** (action buttons: Accept / Reject / Will Be Back Soon) |
| Secure storage & biometrics | **flutter_secure_storage**, **local_auth** |
| Mock-location detection | Native check via platform channel (Android `isFromMockProvider` / `isMock`) |
| Payments | **Razorpay Flutter SDK** (UPI intent, cards) |
| Localization | **flutter_localizations + intl (ARB files)** |
| Crash & analytics | **Firebase Crashlytics**, Firebase Analytics |
| Masked calling | Phone dialler with the virtual number from the backend (Exotel/Twilio) |
| App distribution | Google Play, Apple App Store; **Firebase App Distribution** for QA builds |

### 5.3 Common Platform Technology

| Area | Technology | Notes |
|------|-----------|-------|
| Primary database | **PostgreSQL 16 + PostGIS** | Transactions, geo search (`ST_DWithin`) for listings near a location |
| Location history | **TimescaleDB** extension on PostgreSQL (hypertables) | High-volume GPS pings with compression and retention policy (12 months) |
| Cache / real-time | **Redis 7** | Latest location per vehicle, WebSocket relay, OTP, rate limiting, distributed locks |
| Event streaming | **Apache Kafka** (managed: AWS MSK / Confluent Cloud) | Location stream, domain events, notification fan-out |
| Object storage | **Amazon S3** (or Azure Blob) + **CloudFront CDN** | Photos, POD, KYC docs (encrypted), PDFs, web UI static files |
| Search (Phase 2+) | **OpenSearch** | Full-text and faceted search when listings grow large; PostGIS is enough for the MVP |
| Containers | **Docker**; images built with **Jib Maven plugin** | No Dockerfile needed for Java services |
| Orchestration | **Kubernetes (AWS EKS)** + **Helm** | Auto-scaling per service |
| Cloud | **AWS, Mumbai region (ap-south-1)**; DR in Hyderabad (ap-south-2) | Low latency and data stays in India |
| CI/CD | **Azure DevOps Pipelines** or **GitHub Actions** | Maven build, tests, SonarQube, image build, Helm deploy; Flutter build with **Fastlane** |
| Code quality | **SonarQube**, Checkstyle, SpotBugs, JaCoCo; `flutter analyze`, `dart test` coverage | Quality gate in the pipeline |
| Secrets | **AWS Secrets Manager** (or HashiCorp Vault) | No secrets in code or config files |
| API gateway / edge | **AWS ALB + Spring Cloud Gateway**, AWS WAF | Routing, rate limiting, JWT check, WAF protection |

---

## 6. Solution Architecture

### 6.1 Architecture Style
**Modular monolith first, with targeted separate services.**
- The **core business logic** (listings, requests, trips, payments, etc.) runs in one Spring Boot application, **split into strict modules** (Spring Modulith). This makes development, transactions and testing simpler for the MVP.
- Workloads that have **very different scale or reliability needs** run as **separate Spring Boot services** from day 1:
  - **Tracking Service**: high-volume GPS ingest and real-time broadcast
  - **Notification Service**: fan-out to push/SMS/WhatsApp/email with retries
- Any module can be **extracted into its own microservice later** (e.g., Payments, Search) without a rewrite, because modules talk through events and defined interfaces.

### 6.2 Logical Architecture

```mermaid
flowchart TB
    subgraph Clients
        CA["📱 Customer App - Flutter"]
        OA["📱 Owner App - Flutter"]
        DA["📱 Driver App - Flutter"]
        WEB["🖥️ Web Portals - React (Owner, Customer, Admin)"]
        PUB["🌐 Public Tracking Page - Thymeleaf"]
    end

    CDN["CloudFront CDN + AWS WAF"]
    GW["API Gateway - Spring Cloud Gateway: routing, JWT check, rate limit"]

    subgraph Backend["Backend - Java 21 / Spring Boot / Maven"]
        CORE["Core Service - Spring Modulith<br/>Identity · KYC · Fleet · Listing · Request · Trip<br/>Payment & Escrow · Cancellation · Claims · Documents<br/>Pricing · Trust · Business · Admin · Reports"]
        TRK["Tracking Service<br/>GPS ingest · Geofence · ETA · Alerts · WebSocket"]
        NOTI["Notification Service<br/>Push · SMS · WhatsApp · Email"]
        SCH["Quartz Scheduler (inside Core, clustered)<br/>Hold expiry · Reminders · Listing expiry · Claim window"]
    end

    subgraph Data
        PG[("PostgreSQL + PostGIS")]
        TS[("TimescaleDB - location history")]
        RD[("Redis - latest location, cache, WS relay")]
        KF{{"Kafka - events and location stream"}}
        S3[("S3 - photos, POD, KYC, PDFs")]
    end

    subgraph External
        MAPS["Google Maps Platform"]
        PAY["Razorpay - Payments, Escrow, Payouts"]
        SMS["MSG91 / Twilio / WhatsApp API"]
        FCM["Firebase Cloud Messaging / APNs"]
        GOVT["KYC, VAHAN, SARATHI, e-way bill (GSP)"]
        INSP["Insurance Partner"]
    end

    CA & OA & DA --> GW
    WEB --> CDN --> GW
    PUB --> CDN
    GW --> CORE
    GW --> TRK
    CORE <--> PG
    CORE --> S3
    CORE <--> RD
    CORE -- "domain events" --> KF
    TRK -- "location pings" --> KF
    TRK <--> RD
    TRK --> TS
    KF --> NOTI
    KF --> CORE
    NOTI --> FCM & SMS
    CORE --> MAPS & PAY & GOVT & INSP
    TRK --> MAPS
    SCH --- CORE
```

### 6.3 Why This Architecture

| Concern | How the architecture handles it |
|---------|---------------------------------|
| Fast MVP delivery | One core deployable, one database, local transactions; Spring Modulith keeps the code clean |
| Tracking scale (≈ 7,000 pings/s at peak) | Separate, horizontally scaled **Tracking Service**; Kafka buffers bursts; Redis holds the latest positions; TimescaleDB stores history |
| Reliable 30-min hold | **Quartz clustered jobs** stored in PostgreSQL, so timers survive restarts and run exactly once across nodes; optimistic locking prevents races |
| Notifications must not slow requests | Core publishes events to Kafka; the **Notification Service** sends them asynchronously with retries and fallback channels |
| Future growth | Modules can be extracted into microservices; OpenSearch can be added for search; read replicas for reports |

---

## 7. Backend Design (Spring Boot)

### 7.1 Maven Multi-Module Project Structure

```
transtrack-platform/                     ← parent POM (Spring Boot parent, dependency BOMs, plugins)
├── pom.xml
├── transtrack-common/                    ← shared DTOs, error model, event contracts, utilities
├── transtrack-core-service/              ← Spring Boot app (Spring Modulith modules below)
│   └── src/main/java/com/transtrack/core/
│       ├── identity/        (users, OTP login, JWT, roles, profiles)
│       ├── kyc/             (documents, verification, expiry)
│       ├── fleet/           (vehicles, drivers, availability status)
│       ├── listing/         ⭐ (vehicle availability & return-load listings, search)
│       ├── request/         ⭐ (booking/pickup requests, Accept / Reject / Will Be Back Soon, hold timer)
│       ├── trip/            (shipments, pickup, delivery, POD, status lifecycle, transshipment)
│       ├── payment/         (payments, escrow, refunds, payouts, invoices)
│       ├── cancellation/    (policy rules CP-1 – CP-9, charges, penalties)
│       ├── claims/          (damage/loss claims, insurance)
│       ├── documents/       (LR, e-way bill, PDF generation, document pack)
│       ├── pricing/         (fare rules, commission, price suggestion, heatmap)
│       ├── trust/           (reliability score, fraud rules, moderation, reports)
│       ├── expenses/        (trip expenses, driver advances)
│       ├── business/        (company accounts, approvals, contract rates, credit billing, API keys)
│       ├── rating/          (ratings, support tickets)
│       ├── admin/           (configuration, audit log, control-tower APIs)
│       ├── reporting/       (reports, exports, scheduled reports)
│       └── scheduler/       (Quartz job definitions)
├── transtrack-tracking-service/          ← Spring Boot app (GPS ingest, geofence, ETA, WebSocket)
├── transtrack-notification-service/      ← Spring Boot app (Kafka consumer → FCM/SMS/WhatsApp/email)
├── transtrack-gateway/                   ← Spring Cloud Gateway
├── transtrack-web-ui/                    ← React + TypeScript; built by frontend-maven-plugin, served via CDN
└── transtrack-e2e-tests/                 ← API & UI automation (RestAssured, Playwright)
```

**Build commands:**

| Purpose | Command |
|---------|---------|
| Full build + unit tests | `mvn clean verify` |
| Build one service | `mvn -pl transtrack-core-service -am clean package` |
| Run locally | `mvn -pl transtrack-core-service spring-boot:run` (with Docker Compose for Postgres, Redis, Kafka) |
| Build container images | `mvn -pl transtrack-core-service jib:build` |
| Integration tests (Testcontainers) | `mvn verify -P integration-tests` |

### 7.2 Module Responsibilities

| Module | Responsibility | Key PRS Reqs | Publishes events |
|--------|----------------|--------------|------------------|
| identity | Registration, OTP, JWT, roles, profile, account deletion | FR-01 – FR-07, LC-04 | `UserRegistered` |
| kyc | Upload, verify (API + manual), expiry reminders | FR-08 – FR-11 | `KycApproved`, `DocumentExpiring` |
| fleet | Vehicles, drivers, vehicle status | FR-12 – FR-17 | `VehicleStatusChanged` |
| **listing** | Create/edit/pause/expire listings; return-load listing; geo search | FR-90 – FR-107, FR-114 – FR-123 | `ListingPublished`, `ListingExpired` |
| **request** | Booking/pickup requests; **Accept / Reject / Will Be Back Soon**; 30-min hold; expiry; FTL/PTL capacity | FR-108 – FR-110, FR-124 – FR-129, FR-135 – FR-144 | `RequestCreated`, `RequestOnHold`, `RequestAccepted`, `RequestRejected`, `RequestExpired` |
| trip | Shipment lifecycle, pickup/delivery OTP, POD, incidents, transshipment, return-load prompt | FR-37 – FR-42, FR-56 – FR-62, FR-114, FR-178 – FR-185 | `TripStatusChanged`, `TripDelivered`, `IncidentReported` |
| payment | Advance, escrow hold/release/freeze/split, refunds, invoices, payouts | FR-68 – FR-73, FR-153 – FR-160 | `PaymentCaptured`, `EscrowReleased` |
| cancellation | Rules CP-1 – CP-9, charge preview, penalties | FR-145 – FR-152 | `BookingCancelled` |
| claims | Claim workflow, evidence, insurance | FR-193 – FR-200 | `ClaimRaised`, `ClaimSettled` |
| documents | LR, e-way bill, invoice/POD PDFs, document pack | FR-186 – FR-192 | `DocumentGenerated` |
| pricing | Fare rules, commission, price suggestion, heatmap | FR-28 – FR-31, FR-171 – FR-177, FR-216 | — |
| trust | Reliability score, fraud rules, moderation, suspensions | FR-161 – FR-170 | `UserSuspended` |
| business | Company users, approvals, contract rates, credit billing, API keys | FR-208 – FR-215 | `BookingApprovalRequired` |
| expenses / rating / admin / reporting | As named | FR-74 – FR-89, FR-201 – FR-207 | — |
| **Tracking Service** | GPS ingest (batch REST), validation, mock-location flag, latest-location cache, history, geofence, ETA, deviation/stoppage alerts, WebSocket broadcast | FR-43 – FR-55 | `GeofenceEntered`, `TripDelayed`, `RouteDeviated` |
| **Notification Service** | Templates, user preferences, channel routing (push → WhatsApp → SMS fallback), retries, delivery status | FR-63 – FR-67, FR-132 – FR-134 | — |

### 7.3 API Design Standards

| Topic | Standard |
|-------|----------|
| Style | REST/JSON, resource-oriented, **`/api/v1/...`** versioning |
| Contract | OpenAPI 3 generated by springdoc. The **Dart client for Flutter** and the **TypeScript client for React** are generated from it |
| Auth | `Authorization: Bearer <JWT>`; refresh-token endpoint |
| Errors | RFC 7807 *Problem Details* with error codes (e.g., `REQ_HOLD_ALREADY_USED`, `LISTING_CAPACITY_EXCEEDED`) |
| Idempotency | `Idempotency-Key` header on payments, request actions and POD upload (safe retries from mobile) |
| Concurrency | Entity `@Version` (optimistic locking); `If-Match` ETag on updates |
| Pagination | Cursor-based for feeds; page/size for admin tables |
| Real-time | WebSocket/STOMP topics: `/topic/trip/{tripId}/location`, `/topic/request/{requestId}`, `/user/queue/requests` (owner inbox) |
| Location ingest | `POST /api/v1/tracking/trips/{tripId}/pings` with a batch of points (driver app sends every 10–30 s; offline batches later) |
| Rate limiting | Per user/IP at the gateway (Redis token bucket) |

**Key endpoints (examples):**

| Method & Path | Purpose |
|---------------|---------|
| `POST /api/v1/auth/otp` · `POST /api/v1/auth/verify` | OTP login |
| `POST /api/v1/listings` · `GET /api/v1/listings/search?lat=&lng=&radiusKm=&material=&qty=&date=` | Create listing / geo search |
| `POST /api/v1/listings/{id}/requests` | Send a booking/pickup request |
| `POST /api/v1/requests/{id}/accept` · `/reject` · `/hold` | Owner response (hold = Will Be Back Soon) |
| `POST /api/v1/trips/{id}/pickup/verify-otp` · `/delivery/verify-otp` · `/pod` | Pickup / delivery / POD |
| `POST /api/v1/trips/{id}/return-load` | Owner answers the return-load prompt (yes/no + edits) |
| `POST /api/v1/payments/{bookingId}/advance` · `GET /api/v1/escrow/{bookingId}` | Advance payment / escrow status |
| `GET /track/{publicToken}` | Public tracking page (Thymeleaf, no login) |

### 7.4 Request State Machine (Accept / Reject / Will Be Back Soon)

```mermaid
stateDiagram-v2
    [*] --> REQUESTED : customer sends request
    REQUESTED --> ACCEPTED : owner Accept
    REQUESTED --> REJECTED : owner Reject
    REQUESTED --> ON_HOLD : owner Will Be Back Soon (start 30-min timer)
    REQUESTED --> CANCELLED : customer cancels
    REQUESTED --> EXPIRED : no action in response window
    ON_HOLD --> ACCEPTED : owner Accept within 30 min
    ON_HOLD --> REJECTED : owner Reject within 30 min
    ON_HOLD --> CANCELLED : customer cancels
    ON_HOLD --> EXPIRED : 30 min passed (Quartz job), never auto-accept
    ON_HOLD --> AUTO_DECLINED : another FTL request accepted
    REQUESTED --> AUTO_DECLINED : another FTL request accepted
    ACCEPTED --> [*] : shipment created + advance payment requested
    REJECTED --> [*]
    EXPIRED --> [*]
    CANCELLED --> [*]
    AUTO_DECLINED --> [*]
```

**Implementation rules:**
- The state machine is implemented in the `request` module with explicit allowed transitions. Illegal transitions return `409 Conflict`.
- **Hold**: allowed once per request (`hold_used = true`). `hold_expires_at = now + 30 min` (configurable, FR-143).
- **Quartz jobs** are scheduled when the request goes on hold: reminder at +15 min, reminder at +25 min, expiry at +30 min. Jobs are cancelled when the owner decides.
- **Race safety**: accept and expiry both run in a DB transaction with `SELECT … FOR UPDATE` on the request (and the listing for capacity). Whichever commits first wins; the other gets `409`.
- **FTL**: accepting locks the listing, sets the capacity to 0 and auto-declines all other open requests in the same transaction. **PTL**: reduces the remaining capacity.

---

## 8. Web Application Design

| Portal | Users | Main Features (PRS §6.4 / §6.5) | Tech |
|--------|-------|-----------------------------------|------|
| **Vehicle Owner Portal** | Owners, fleet owners | Fleet & drivers, listings (incl. bulk), requests inbox with countdown, fleet map, earnings, expenses, reports | React SPA |
| **Customer Portal** | Goods owners, business customers | Search/book, request status, tracking, payments/escrow, documents, claims, company users, approvals, bulk booking, API keys, credit billing | React SPA |
| **Admin Portal** | Admin, Ops, Finance, Support | Control tower, user/vehicle management, KYC & moderation, configuration, fraud, claims, payouts, audit, CMS | React SPA (role-based menus) |
| **Public Tracking Page** | Consignee | Live map, ETA, masked driver info, delivery OTP | Thymeleaf + small JS (WebSocket) |

**Front-end architecture:**
- A single React app with **route-based code splitting** per portal (`/owner`, `/customer`, `/admin`). Menus are driven by the user's role from the JWT.
- **React Query** for API calls and caching; **STOMP.js** for live location and request countdown updates.
- **Responsive design**, so the portals also work in mobile browsers. Web Push (browser notifications) for request alerts.
- Built by **frontend-maven-plugin** (`npm ci` → `npm run build`), then uploaded to **S3 + CloudFront** by the pipeline.

---

## 9. Mobile App Design (Flutter)

### 9.1 App Structure

```
transtrack-mobile/                (Melos mono-repo)
├── apps/
│   ├── customer_app/      → Goods owner: search, book, request status, tracking, pay, documents, claims
│   ├── owner_app/         → Vehicle owner: listings, requests (actionable push), return-load prompt, fleet map, earnings
│   └── driver_app/        → Driver: trip, navigation, OTP, photos, POD, GPS, offline, incidents, SOS, wallet
└── packages/
    ├── core_api/          → Generated OpenAPI client (Dio), auth interceptor, idempotency keys
    ├── core_auth/         → OTP login, token storage, biometrics
    ├── core_ui/           → Design system, widgets, themes, localization (EN + regional languages)
    ├── core_maps/         → Map widgets, live marker animation, route drawing
    ├── core_notifications/→ FCM, local notifications with action buttons, deep links
    └── core_offline/      → Drift DB, sync queue, WorkManager jobs
```

> *Decision point (PRS Q21):* the **Customer** and **Owner** apps can also be shipped as **one app with role switching**. The Driver App stays separate because of its special permissions (background location) and simple UI.

### 9.2 Driver App Location & Offline Design

```mermaid
flowchart LR
    GPS["Device GPS"] --> SVC["Foreground location service<br/>(Android) / CoreLocation (iOS)"]
    SVC --> FIL["Filter: accuracy, mock-location flag,<br/>adaptive interval 10-30 s by speed"]
    FIL --> Q[("Drift SQLite queue")]
    Q --> UP{"Network?"}
    UP -- "Yes" --> API["POST batch to Tracking Service"]
    UP -- "No" --> WAIT["WorkManager retry with backoff"]
    WAIT --> UP
    API --> ACK["Server ACK → delete from queue"]
```

- **Adaptive frequency**: 10 s when moving fast, 30 s when slow, paused when stationary (motion detection). This saves battery (HNFR-05).
- **Status actions** (Arrived, Picked Up, Delivered, POD) are also queued with idempotency keys, so nothing is lost or duplicated when offline.
- Photos are **compressed** (≤ 300 KB) before upload; they upload in the background and resume if interrupted.
- An Android **foreground-service notification** ("Trip in progress – location sharing on") satisfies the Play Store background-location policy and LC-01/LC-02.

### 9.3 Actionable Notifications (Owner App)
- The FCM data message carries `requestId`, the customer's summary and the expiry time.
- `flutter_local_notifications` shows the **Accept / Reject / Will Be Back Soon** buttons. Tapping one calls the API in the background (with an idempotency key) and updates the notification.
- On iOS, notification categories with actions are used. The app opens if authentication is needed.

---

## 10. Key Process Flows

### 10.1 Booking Request with Owner Decision (Purpose 1)

```mermaid
sequenceDiagram
    actor C as Customer (App/Web)
    participant API as Core Service
    participant Q as Quartz
    participant K as Kafka
    participant N as Notification Svc
    actor O as Vehicle Owner (App/Web)

    C->>API: POST /listings/{id}/requests
    API->>API: validate material, capacity, date (FR-109)
    API->>K: RequestCreated
    K->>N: consume
    N-->>O: Push with Accept / Reject / Will Be Back Soon
    alt Owner taps Will Be Back Soon
        O->>API: POST /requests/{id}/hold
        API->>Q: schedule reminders (+15, +25) and expiry (+30 min)
        API->>K: RequestOnHold
        N-->>C: "Owner will respond within 30 min" + countdown
        Q-->>N: reminders to owner
    end
    alt Owner accepts (within time)
        O->>API: POST /requests/{id}/accept
        API->>Q: cancel hold jobs
        API->>API: lock listing, create Shipment, auto-decline others (FTL)
        API->>K: RequestAccepted
        N-->>C: Accepted, pay advance into escrow
    else Owner rejects
        O->>API: POST /requests/{id}/reject (reason)
        N-->>C: Rejected, show other vehicles
    else 30 min passed
        Q->>API: expire request (never auto-accept)
        N-->>C: Expired, show other vehicles
    end
```

### 10.2 Live Tracking

```mermaid
sequenceDiagram
    participant D as Driver App
    participant T as Tracking Service
    participant R as Redis
    participant K as Kafka
    participant TS as TimescaleDB
    participant W as Customer/Owner (App/Web)

    loop every 10-30 s (batched)
        D->>T: POST /trips/{id}/pings [points]
        T->>T: validate, drop bad accuracy, flag mock location
        T->>R: SET latest location (vehicle, trip)
        T->>K: location events
        T-->>W: WebSocket /topic/trip/{id}/location
        K->>TS: persist history (batch consumer)
        T->>T: geofence check, ETA refresh, deviation/stoppage rules
    end
    T->>K: GeofenceEntered / TripDelayed
```

### 10.3 Delivery → Return Load (Purpose 2)

```mermaid
sequenceDiagram
    actor DR as Driver
    participant API as Core Service
    participant N as Notification Svc
    actor O as Vehicle Owner
    actor C2 as Customer near Destination

    DR->>API: Delivery OTP + POD
    API->>API: Trip = DELIVERED, start claim window, schedule escrow release
    API->>N: TripDelivered
    N-->>O: "Vehicle free at Destination. Available for next pickup?"
    O->>API: POST /trips/{id}/return-load {yes, edits}
    API->>API: create RETURN_LOAD listing at the destination (pre-filled)
    API->>N: match nearby open loads → suggestions to owner
    C2->>API: pickup request
    N-->>O: Accept / Reject / Will Be Back Soon
    O->>API: Accept
    API->>API: new Trip (Destination → customer's location), tracking starts
```

### 10.4 Escrow Lifecycle

```mermaid
stateDiagram-v2
    [*] --> PENDING : owner accepted, advance requested
    PENDING --> HELD : customer pays advance
    PENDING --> CANCELLED_UNPAID : not paid in time (booking released)
    HELD --> PARTIALLY_RELEASED : driver advance (FR-159)
    HELD --> FROZEN : claim/dispute raised
    PARTIALLY_RELEASED --> FROZEN : claim/dispute raised
    HELD --> RELEASED : POD + claim window over
    PARTIALLY_RELEASED --> RELEASED : POD + claim window over
    FROZEN --> RELEASED : claim rejected
    FROZEN --> REFUNDED : claim approved (full/partial)
    HELD --> REFUNDED : cancellation (split per CP-1 to CP-9)
    RELEASED --> [*]
    REFUNDED --> [*]
    CANCELLED_UNPAID --> [*]
```

---

## 11. Data Architecture

### 11.1 Main Entities (simplified)

```mermaid
erDiagram
    USER ||--o{ VEHICLE : owns
    USER ||--o{ DRIVER_PROFILE : "is"
    COMPANY ||--o{ USER : has
    VEHICLE ||--o{ LISTING : "listed as"
    LISTING ||--o{ BOOKING_REQUEST : receives
    BOOKING_REQUEST ||--o| SHIPMENT : "creates on accept"
    SHIPMENT ||--|{ TRIP : "has (1+ if transshipped)"
    TRIP ||--o{ LOCATION_PING : records
    TRIP ||--o{ INCIDENT : has
    TRIP ||--o{ TRANSPORT_DOCUMENT : has
    TRIP ||--o| POD : has
    SHIPMENT ||--o| ESCROW : "secured by"
    SHIPMENT ||--o{ PAYMENT : has
    SHIPMENT ||--o{ CLAIM : has
    SHIPMENT ||--o| CANCELLATION : may
    TRIP ||--o| LISTING : "return-load source"
    USER ||--o| RELIABILITY_SCORE : has
    TRIP ||--o{ EXPENSE : has
```

### 11.2 Storage Mapping

| Data | Store | Notes |
|------|-------|-------|
| Users, vehicles, listings, requests, shipments, trips, payments, claims, config | **PostgreSQL** | ACID; Flyway migrations; `@Version` on request/listing/escrow |
| Listing location & search | **PostGIS** `geography(Point)` + GiST index | `ST_DWithin` for "vehicles near me" and return-load matching |
| GPS history | **TimescaleDB** hypertable `location_ping (trip_id, ts, lat, lng, speed, heading, accuracy, is_mock)` | Compression after 7 days; retention 12 months (LC-10) |
| Latest location | **Redis** hash `veh:{id}:loc`, TTL 5 min | Fast map reads; "GPS lost" if expired |
| Quartz jobs | PostgreSQL (`QRTZ_*` tables) | Clustered, survives restarts |
| Files | **S3** (`kyc/` encrypted with KMS + restricted access; `trips/{id}/photos`, `pod/`, `docs/`) | Pre-signed URLs; lifecycle rules |
| Reports | PostgreSQL **read replica** (+ materialized views) | Keeps reports off the primary DB |
| Audit log | PostgreSQL append-only table (+ S3 archive) | FR-85, LC-06 |

---

## 12. Integration Architecture

All external systems are called through **adapter interfaces** (ports & adapters), so a provider can be swapped without changing business logic. Each adapter has **Resilience4j** retry, a circuit breaker, a timeout and a fallback.

| Integration | Provider (primary / fallback) | Pattern | Used by |
|-------------|-------------------------------|---------|---------|
| Maps, geocoding, routes, ETA | Google Maps Platform / MapmyIndia (Mappls) | REST, cached results | listing, tracking, pricing |
| Payments, escrow, payouts | **Razorpay** (Payments + Route) / Cashfree | REST + **webhooks** (signature-verified, idempotent) | payment |
| OTP & SMS | MSG91 / Twilio | REST | identity, notification |
| WhatsApp | WhatsApp Business API (via Gupshup/Twilio) | REST templates | notification |
| Push | Firebase Cloud Messaging (Android + iOS via APNs) | Firebase Admin SDK | notification |
| Email | AWS SES | SMTP/API | notification |
| Masked calling | Exotel / Twilio | REST (virtual numbers) | trip |
| KYC | DigiLocker, IDfy/Signzy; VAHAN (RC), SARATHI (DL) | REST | kyc, trust |
| E-way bill | NIC API via GSP (ClearTax / Masters India) | REST | documents |
| Insurance | Partner API (e.g., Digit / ICICI Lombard) | REST | claims |
| FASTag | Bank / NPCI FASTag API | REST / batch | expenses |
| Accounting / ERP | Tally export, customer ERP via webhooks | File / webhook | reporting, business |

---

## 13. Security Architecture

| Area | Design |
|------|--------|
| Authentication | Mobile OTP login → **JWT access token (15 min)** + **refresh token (30 days, rotating, stored hashed)**. Biometric unlock on the app. Admin users: password + **MFA (TOTP)** + optional SSO |
| Authorization | RBAC roles: `CUSTOMER`, `BUSINESS_ADMIN`, `BUSINESS_BOOKER`, `BUSINESS_APPROVER`, `OWNER`, `DRIVER`, `ADMIN`, `OPS`, `FINANCE`, `SUPPORT`. Spring Security method security + **ownership checks** (prevents IDOR: an owner can only act on their own listings and requests) |
| Transport | TLS 1.2+ everywhere; HSTS; certificate pinning in the mobile apps |
| Data at rest | RDS/S3 encryption (KMS); **field-level encryption** for ID numbers, bank details and KYC images |
| PII | Phone numbers masked in UI/API; masked calling; public tracking page shows only masked driver/vehicle info; the link token expires after delivery |
| Payments | No card data stored (PCI-DSS handled by the gateway); webhook signature verification; idempotency keys |
| API protection | AWS WAF, gateway rate limiting, request size limits, input validation, OWASP dependency check in CI |
| Mobile | Root/jailbreak detection (warning), mock-location detection, obfuscation (`--obfuscate`), no secrets in the app bundle |
| Secrets | AWS Secrets Manager; rotated; never in Git |
| Audit | All admin actions, KYC views, escrow overrides and config changes logged (who, what, when, before/after) |
| Compliance | DPDP Act consent records, data-access/erasure requests, breach-notification runbook, VAPT before go-live and every year |

---

## 14. Deployment & Infrastructure

### 14.1 Environments

| Env | Purpose | Data | Deploy trigger |
|-----|---------|------|----------------|
| **DEV** | Developer integration | Synthetic | Every merge to `develop` |
| **QA** | Functional & automation testing | Synthetic + test fixtures | Nightly / on demand |
| **UAT** | Business acceptance, pilot rehearsal | Masked production-like | Release candidate |
| **PROD** | Live | Real | Approved release (manual gate) |
| **DR** | Disaster recovery (warm standby) | Replicated | Failover only |

### 14.2 Production Deployment (AWS)

```mermaid
flowchart TB
    U["Users: Apps and Browsers"] --> R53["Route 53 DNS"]
    R53 --> CF["CloudFront CDN + WAF"]
    CF --> S3W["S3: React web build"]
    CF --> ALB["Application Load Balancer"]
    subgraph EKS["AWS EKS (Kubernetes) - Multi-AZ, ap-south-1"]
        GWP["gateway pods (HPA)"]
        CORP["core-service pods (HPA)"]
        TRKP["tracking-service pods (HPA on pings/sec)"]
        NOTP["notification-service pods (HPA on Kafka lag)"]
    end
    ALB --> GWP --> CORP & TRKP
    CORP --> RDS[("RDS PostgreSQL + PostGIS<br/>Multi-AZ + read replica")]
    TRKP --> TSDB[("Timescale on RDS / Timescale Cloud")]
    CORP & TRKP --> EC[("ElastiCache Redis - cluster")]
    CORP & TRKP & NOTP --> MSK{{"Amazon MSK - Kafka"}}
    CORP --> S3F[("S3 files + KMS")]
    RDS -. "cross-region replica" .-> DR[("DR: ap-south-2")]
```

### 14.3 CI/CD Pipeline

```mermaid
flowchart LR
    PR["Pull Request"] --> B["mvn clean verify<br/>unit + Testcontainers tests"]
    B --> Q["SonarQube quality gate<br/>OWASP dependency check"]
    Q --> IMG["Jib → container image (ECR)"]
    IMG --> DEV["Helm deploy → DEV"]
    DEV --> AT["API + Playwright smoke tests"]
    AT --> QA["Deploy → QA → regression suite"]
    QA --> UAT["Deploy → UAT (approval)"]
    UAT --> PROD["Deploy → PROD (blue/green or canary, manual approval)"]
```

- **Mobile pipeline**: `flutter analyze` → `flutter test` → integration tests on emulators → **Fastlane** builds (AAB/IPA) → Firebase App Distribution (QA) → Play Console internal track / TestFlight → staged rollout (10% → 50% → 100%).
- **Database migrations**: Flyway runs on deploy; only backward-compatible migrations (expand → migrate → contract).
- **Feature flags** (e.g., Unleash / FF4J) to enable Phase 2 features city by city.

---

## 15. Observability & Operations

| Area | Tooling |
|------|---------|
| Metrics | **Micrometer → Prometheus → Grafana** (API latency, pings/sec, Kafka lag, hold expiries, escrow states) |
| Tracing | **OpenTelemetry** (Spring Boot auto-instrumentation) → Grafana Tempo / AWS X-Ray |
| Logs | Structured JSON logs (Logback) → **Grafana Loki** or ELK; correlation ID per request |
| Mobile | Firebase Crashlytics, performance monitoring, ANR tracking |
| Alerts | PagerDuty/Opsgenie: API error rate, p95 latency, tracking ingest lag, Kafka lag, payment webhook failures, Quartz misfires |
| Business dashboards | Active trips, requests pending/on hold, hold-expiry rate, return-load acceptance %, GMV, escrow held |
| Health | Spring Boot Actuator (`/actuator/health`, liveness/readiness probes) |
| Runbooks | Payment gateway down, SMS provider down, tracking lag, DB failover, data-breach response |

---

## 16. How NFRs Are Met

| HNFR | Design measures |
|------|-----------------|
| HNFR-01 Performance | Redis for hot reads; PostGIS GiST indexes; read replica for reports; CDN for static files; async notifications; virtual threads |
| HNFR-02 Scalability | Stateless pods + HPA; separate Tracking Service; Kafka partitions by `tripId`; Timescale compression; batch ping ingest |
| HNFR-03 Availability | Multi-AZ EKS, RDS Multi-AZ, Redis cluster, MSK multi-AZ; circuit breakers and provider fallbacks; blue/green deploys |
| HNFR-04 Security | §13 |
| HNFR-05 Mobile efficiency | Adaptive GPS interval, batching, motion detection, image compression, offline queue |
| HNFR-06 Usability | Design system, regional languages, large-button driver UI, voice prompts, WCAG checks (axe) |
| HNFR-07 Compatibility | Flutter min SDK Android 8 / iOS 14; device-cloud test matrix; browser matrix in Playwright |
| HNFR-08 Backup & DR | RDS automated backups + PITR (RPO ≤ 5 min), cross-region replica, S3 versioning + CRR; DR drill every 6 months |
| HNFR-09 Observability | §15 |
| HNFR-10 Time accuracy | Quartz clustered JDBC store, NTP-synced nodes, server-side timestamps only, misfire handling = fire now |

---

## 17. Testing Approach

| Level | Web / Backend (Java) | Mobile (Flutter) |
|-------|----------------------|------------------|
| Unit | **JUnit 5, Mockito, AssertJ**; Spring Modulith module tests | `flutter_test`, **mocktail** |
| Integration | **Testcontainers** (PostgreSQL+PostGIS, Redis, Kafka); `@SpringBootTest` slices | Package tests with mocked API |
| Contract | **Spring Cloud Contract** / OpenAPI diff check in CI (protects the app clients) | Generated client compiled in CI |
| API automation | **RestAssured** (Java) or Playwright API (TS), with BDD **Cucumber** | — |
| UI automation | **Playwright + Cucumber** for Owner, Customer and Admin portals | **Flutter `integration_test` / Patrol**, and **Appium** or **Maestro** on a real-device cloud |
| Time-based | Quartz with a controllable `Clock` bean; tests for hold +15 / +25 / +30 min | Fake clock for countdown UI |
| GPS / location | Simulated ping streams; geofence and deviation scenarios | Emulator GPX route playback; offline toggling |
| Performance | **Gatling** (Java/Scala DSL fits Maven) or k6: 10k trips, 1,000+ pings/s, search load | Flutter DevTools profiling on low-end devices |
| Security | OWASP ZAP in CI; yearly third-party VAPT | MobSF static scan |
| Coverage gates | JaCoCo ≥ 80% on business modules (SonarQube) | ≥ 70% on shared packages |

Traceability: PRS §19.2 (requirements ↔ acceptance criteria ↔ test cases) is maintained in Azure DevOps Test Plans.

---

## 18. Delivery Roadmap & Team

### 18.1 Indicative Roadmap

| Phase | Duration (indicative) | Scope (PRS §13) | Exit |
|-------|----------------------|-----------------|------|
| **Phase 0: Foundation** | 4 weeks | Architecture setup, Maven multi-module skeleton, CI/CD, environments, design system, OpenAPI baseline, Flutter mono-repo | Hello-world deployed to DEV on both channels |
| **Phase 1: MVP** | 16–20 weeks | HLR-01 – HLR-04, 06 – 08, 11, 12, 16 – 19, 21, 24 (+ basic parts of 09, 10, 13, 15, 22) | UAT sign-off; pilot in 1–2 cities |
| **Pilot** | 4 weeks | Real owners, drivers and customers on selected routes (PRS §19.4) | Go-live criteria met |
| **Phase 2** | 12–16 weeks | Matching, PTL, negotiation, smart pricing, heatmap, transshipment, e-way bill, insurance, expenses, subscriptions, business accounts | Release per city via feature flags |
| **Phase 3** | Ongoing | ERP/API, bulk booking, FASTag, IoT, route optimization, loyalty, AI pricing | — |

### 18.2 Suggested MVP Team

| Role | Count |
|------|-------|
| Product Owner / Business Analyst | 1 + 1 |
| Solution Architect (part-time after Phase 0) | 1 |
| Java / Spring Boot backend developers | 4 |
| React web developers | 2 |
| Flutter mobile developers | 3 |
| UI/UX designer | 1 |
| QA engineers (1 manual + 2 automation: Playwright/RestAssured, Appium/Maestro) | 3 |
| DevOps / Cloud engineer | 1 |
| Scrum Master (can be shared) | 1 |

---

## 19. Architecture Decision Records (ADR) Summary

| ADR | Decision | Alternatives considered | Reason |
|-----|----------|------------------------|--------|
| ADR-01 | **Java 21 + Spring Boot 3 + Maven** for the backend and web build | Node.js, .NET | Business choice; mature ecosystem; strong typing; team skills |
| ADR-02 | **Flutter** for all mobile apps | React Native, Native Kotlin/Swift, Ionic | One codebase, low-end Android performance, all device features, easy for Java developers (§5.2) |
| ADR-03 | **Modular monolith (Spring Modulith) + separate Tracking & Notification services** | Full microservices from day 1 | Faster MVP and simpler transactions, while the high-load parts still scale separately |
| ADR-04 | **React + TypeScript** web UI built through Maven | Thymeleaf only, Angular | Interactive maps/countdowns; large talent pool; Maven still drives the build |
| ADR-05 | **PostgreSQL + PostGIS + TimescaleDB** | MongoDB, Cassandra | One database engine for transactions, geo and time-series in the MVP |
| ADR-06 | **Kafka** for events and location stream | RabbitMQ, Redis Streams | Throughput, replay, partitioning by trip; managed MSK |
| ADR-07 | **Quartz clustered** for hold/reminder/expiry timers | `@Scheduled` polling, Kafka delay topics | Exact timing, persistence, cluster-safe; well known in Spring |
| ADR-08 | **REST batch ping ingest** (not WebSocket) from the Driver App | MQTT, WebSocket upload | Works better on flaky mobile networks with offline batches; simple to secure and scale |
| ADR-09 | **Razorpay (Payments + Route)** for escrow and payouts | Cashfree, Stripe Connect | India UPI coverage, split/escrow support, payouts API |
| ADR-10 | **AWS Mumbai (ap-south-1)** with DR in Hyderabad | Azure Central India, GCP Mumbai | Data stays in India; managed services (EKS, RDS, MSK) |

---

## 20. Risks, Assumptions & Open Items

### 20.1 Technical Risks

| # | Risk | Mitigation |
|---|------|------------|
| T1 | Background location is killed by aggressive Android battery savers (Xiaomi, Oppo, Vivo…) | Foreground service, an onboarding guide to disable battery optimization, hardware GPS fallback, "GPS lost" alerts |
| T2 | Licence cost of the background-geolocation plugin | Budget it, or build a custom Kotlin/Swift service (about 3–4 extra weeks) |
| T3 | Race conditions on Accept vs. expiry vs. another FTL accept | Row locks + optimistic locking + state machine + concurrency tests |
| T4 | Third-party API costs (maps, SMS) | Caching, push/WhatsApp before SMS, map-provider abstraction |
| T5 | Store rejection for the background-location permission | Clear in-app disclosure, foreground notification, Play Console declaration video |
| T6 | Modular monolith grows too large | Spring Modulith boundary tests in CI; extract modules when needed |

### 20.2 Assumptions
1. Launch in India first (INR, GST, Indian KYC/transport APIs). The design supports more countries later.
2. AWS is acceptable as the cloud provider. The design can move to Azure (AKS, Azure Database for PostgreSQL, Event Hubs for Kafka) if needed.
3. The business provides accounts for Google Maps, Razorpay, SMS/WhatsApp, Firebase, Apple and Google developer programs.

### 20.3 Open Items (to close before Phase 1 build)
1. PRS **Q11**: response window when the owner takes no action at all (proposal: 30 min, configurable).
2. PRS **Q15 – Q17**: advance %, cancellation values and commission %.
3. PRS **Q21**: one combined Customer + Owner app or two separate apps; Owner Web Portal in the MVP or Phase 2.
4. Buy the **flutter_background_geolocation** licence, or build the native location service?
5. Cloud provider confirmation (AWS vs Azure) and budget.
6. Brand name, logo and app-store accounts.

---

*End of document.*
