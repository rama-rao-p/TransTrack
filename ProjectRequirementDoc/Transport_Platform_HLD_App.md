# TransTrack: Mobile Apps High-Level Design (HLD-App)

### Flutter (Dart) · Android & iOS · Customer App, Vehicle Owner App, Driver App

| Item | Detail |
|------|--------|
| Document | HLD-App: High-Level Design for the mobile applications |
| Product | **TransTrack**: Vehicle Availability Marketplace, Return Load & Live Goods Tracking |
| Parent documents | [Transport_Platform_Requirements.md](./Transport_Platform_Requirements.md) (PRS v1.4) · [Transport_Platform_HLD.md](./Transport_Platform_HLD.md) (Master HLD) |
| Companion document | [Transport_Platform_HLD_Web.md](./Transport_Platform_HLD_Web.md) (HLD-Web: owns **all APIs, tables, events, jobs, config, error codes, notifications**) |
| Version | 1.0 (Draft) |
| Date | 07-Dec-2026 |
| Audience | Flutter developers, Android/iOS native developers, QA (mobile), DevOps, LLD authors |

> 📝 **Easy note: what this document is**
> This document explains **how the three mobile apps are built**: screens, device features, offline mode, GPS tracking, notifications and security.
> The apps **do not have their own backend**. They call the Spring Boot APIs defined in **HLD-Web §7** (IDs like `API-REQ-06`). Error codes come from **HLD-Web §13**, and notification types from **HLD-Web §14**.

---

## Table of Contents

0. [How to Use This Document to Prepare the LLD](#0-how-to-use-this-document-to-prepare-the-lld)
1. [Scope: The Three Apps](#1-scope-the-three-apps)
2. [Mobile Architecture](#2-mobile-architecture)
3. [Technology Stack & Packages](#3-technology-stack--packages)
4. [Device Permissions & Store Compliance](#4-device-permissions--store-compliance)
5. [Feature Module Designs (F01 – F29)](#5-feature-module-designs-f01--f29)
6. [Mobile Screen Catalogue](#6-mobile-screen-catalogue)
7. [Location Tracking Engine (Driver App)](#7-location-tracking-engine-driver-app)
8. [Offline Sync Engine](#8-offline-sync-engine)
9. [Push Notifications & Deep Links](#9-push-notifications--deep-links)
10. [Local Storage Catalogue](#10-local-storage-catalogue)
11. [Security on the Device](#11-security-on-the-device)
12. [Performance, Battery & Low-End Devices](#12-performance-battery--low-end-devices)
13. [Build, Flavors, Environments & Release](#13-build-flavors-environments--release)
14. [Mobile Testing](#14-mobile-testing)
15. [Acceptance Criteria Mapping](#15-acceptance-criteria-mapping)
16. [Full Requirement Traceability (every requirement)](#16-full-requirement-traceability-every-requirement)
17. [LLD Checklist & Templates](#17-lld-checklist--templates)

---

## 0. How to Use This Document to Prepare the LLD

> 📝 **Easy note:** HLD = **what** each app does and **which parts** it uses. LLD = **exact widgets, state classes, providers, local tables and API calls**.
> Every requirement in the PRS has a row in **§16** showing the **app**, **mobile screens**, **APIs** and a **design note**.

| Step | Do this | Where |
|------|---------|-------|
| 1 | Pick a feature module (e.g., **F17 Requests Inbox**) | §5 |
| 2 | List its requirements | §5 + §16 |
| 3 | Design screens: widget tree, states (loading/empty/error/offline), validations | §6 |
| 4 | Design state: Riverpod providers / notifiers, models (freezed), repositories | §2.3 template |
| 5 | Map each user action to an **API ID** (HLD-Web §7), with error-code handling (HLD-Web §13) | §5 |
| 6 | Define local storage (Drift tables, secure keys) and offline behaviour | §8, §10 |
| 7 | Define push types, action buttons and deep links | §9 |
| 8 | Write widget, unit and integration tests per acceptance criteria | §14, §15 |

**ID conventions:** `MS-COM-##` (shared screens), `MS-CUS-##` (Customer App), `MS-OWN-##` (Owner App), `MS-DRV-##` (Driver App), `F##` (feature module), `L-xxx` (local table), `PN-##` (push category). Everything else (`API-`, `ERR-`, `N-`, `CFG-`) is defined in HLD-Web.

---

## 1. Scope: The Three Apps

| App | Package ID (example) | Users | Main jobs | Primary channel for |
|-----|---------------------|-------|-----------|---------------------|
| **Customer App** | `in.transtrack.customer` | Goods owners, business bookers/approvers | Search vehicles, send requests, see countdown, pay advance, **track live**, documents, claims, ratings | Individual goods owners (App first) |
| **Vehicle Owner App** | `in.transtrack.owner` | Vehicle owners, fleet owners | Vehicles, drivers, **listings**, **requests inbox with Accept / Reject / Will Be Back Soon**, **return-load prompt**, fleet map, earnings, expenses | Small owners (App first) |
| **Driver App** | `in.transtrack.driver` | Drivers | Duty on/off, trip assignment, navigation, **pickup OTP + photos**, **background GPS**, **delivery OTP + POD**, incidents, SOS, offline | Drivers (**App only**) |

> 📝 **Easy note (PRS Q21):** the Customer and Owner apps share about 70% of their code. They can ship as **one app with a role switcher** if the business prefers. The design supports both, because each app is just a different `main_*.dart` on top of the same packages. The **Driver App is always separate**: it needs "Always" location permission and a very simple UI.

### 1.1 Channel Split (from PRS §6)
- **App-only features A1 – A22** → fully designed here.
- **Common features C1 – C30** → the app side is designed here (the web side is in HLD-Web).
- **Web-only features W1 – W20** → **not** in the apps (marked ➖ in §16). Some have a light app view, e.g., the business approver can approve from the app (C29).

---

## 2. Mobile Architecture

### 2.1 Mono-Repo Structure (Melos)

```
transtrack-mobile/
├── melos.yaml
├── apps/
│   ├── customer_app/   (lib/main_dev.dart, main_qa.dart, main_uat.dart, main_prod.dart)
│   ├── owner_app/
│   └── driver_app/     (+ android/ Kotlin foreground location service, ios/ Swift CoreLocation bridge)
└── packages/
    ├── core_api/            ← OpenAPI-generated Dart client (Dio), interceptors (auth, idempotency, correlation-id, retry)
    ├── core_auth/           ← OTP login, token storage, refresh, biometric lock, session
    ├── core_ui/             ← Design system: colours, typography, big-button driver theme, widgets, i18n (ARB)
    ├── core_maps/           ← Map widget, markers, polyline, live-marker animation, geocoding/autocomplete
    ├── core_notifications/  ← FCM, local notifications, action buttons, deep-link router
    ├── core_offline/        ← Drift DB, sync queue, connectivity, WorkManager/BGTaskScheduler
    ├── core_media/          ← Camera, image compression, signature pad, file picker, upload manager
    ├── core_payments/       ← Razorpay SDK wrapper
    ├── core_realtime/       ← STOMP over WebSocket client with reconnect
    ├── feature_shared/      ← Profile, KYC, notifications centre, help, legal, chat, ratings, report
    ├── feature_customer/    ← Search, booking, request status, shipments, tracking, payments, documents, claims
    ├── feature_owner/       ← Fleet, listings, requests inbox, return load, load board, earnings, expenses
    └── feature_driver/      ← Duty, assignment, pickup, transit, delivery/POD, incidents, wallet
```

### 2.2 Layers (Clean Architecture, light)

```mermaid
flowchart TB
    UI["Presentation - Widgets / Screens (MS-xxx)"] --> ST["State - Riverpod Notifiers / AsyncNotifiers"]
    ST --> UC["Domain - Use cases + models (freezed)"]
    UC --> REPO["Data - Repositories"]
    REPO --> API["Remote - core_api (Dio, OpenAPI client)"]
    REPO --> DB["Local - Drift (SQLite) + secure storage"]
    REPO --> DEV["Device - GPS, camera, notifications (platform channels)"]
```

> 📝 **Easy note:** widgets never call APIs directly. **Widget → Notifier → UseCase → Repository → API/DB.** This makes offline mode and testing easy.

### 2.3 Feature Folder Template (use for every feature)

```
feature_x/lib/src/<feature>/
├── presentation/   screens/ (MS-xxx-##_*.dart), widgets/
├── application/    <feature>_notifier.dart (Riverpod), state classes (freezed)
├── domain/         models (freezed + json_serializable), use_cases/
└── data/           <feature>_repository.dart, local/ (Drift DAOs), remote/ (API wrappers)
```

### 2.4 Cross-Cutting Design

| Concern | Design |
|---------|--------|
| Navigation | **go_router** with typed routes; deep links `transtrack://` + App Links / Universal Links `https://app.transtrack.in/...` |
| State | **Riverpod** (`AsyncNotifier`), `freezed` immutable state; providers scoped per feature |
| API client | Generated from the **springdoc OpenAPI** spec (`openapi-generator dart-dio`); one source of truth with HLD-Web §7 |
| Interceptors | Auth (adds JWT, refreshes on 401 once), **Idempotency-Key** for POST actions, `X-Correlation-Id`, retry with backoff for GET/idempotent calls, `Accept-Language` |
| Errors | Map Problem Details `code` → localized message + action (e.g., `ERR-REQ-HOLD_USED` → hide the hold button, show info) |
| Real-time | `core_realtime` STOMP client: subscribe to `/topic/trip/{id}/location`, `/topic/request/{id}`, `/user/queue/requests`; auto-reconnect; falls back to polling every 15 s |
| Time | Countdowns use **server time** (`serverTime` in responses → clock offset) so the 30-min timer matches the server (HNFR-10) |
| i18n | ARB files: `en`, `hi`, + regional (`te`, `ta`, `kn`, `mr`, `bn`…); RTL-ready; numbers/currency/units by locale (NFR-14) |
| Accessibility | Semantics labels, scalable text (up to 200%), 48 dp touch targets (driver: 64 dp), colour contrast AA |
| Theming | `core_ui` Material 3 theme; **Driver theme** with large buttons, high contrast and icons + text |
| Feature flags | Remote Config (Firebase) or the backend `/me` flags → hide Phase 2/3 features |
| Logging | `logger` + Crashlytics breadcrumbs; **never log OTP, tokens or PII** |
| Analytics | Firebase Analytics events (screen views, funnel: search → request → accept → pay) |

---

## 3. Technology Stack & Packages

| Need | Package / Technology | Used in |
|------|----------------------|---------|
| SDK | **Flutter 3.x stable, Dart 3** | All |
| Mono-repo | **melos** | All |
| State / DI | **flutter_riverpod**, riverpod_generator | All |
| Models | **freezed**, json_serializable | All |
| Navigation | **go_router** | All |
| HTTP | **dio** + generated OpenAPI client | All |
| WebSocket | **stomp_dart_client** | Customer, Owner |
| Local DB | **drift** (SQLite) + sqlite3_flutter_libs | All (heavy in Driver) |
| Secure storage | **flutter_secure_storage** (Keychain / Keystore) | All |
| Biometrics | **local_auth** | All |
| Background location | **flutter_background_geolocation** (licensed) **or** custom Kotlin foreground service + Swift CoreLocation via **MethodChannel/EventChannel** | Driver |
| Background tasks | **workmanager** (Android), BGTaskScheduler (iOS) | Driver |
| Connectivity | **connectivity_plus** + real reachability ping | All |
| Maps | **google_maps_flutter**; Places autocomplete via backend proxy | All |
| Navigation hand-off | **url_launcher** (Google Maps / Apple Maps intents) or Google Navigation SDK | Driver |
| Camera / images | **camera**, **image_picker**, **flutter_image_compress** | All |
| QR scan | **mobile_scanner** | Driver |
| Signature | **signature** | Driver |
| Files / PDF | **file_picker**, **open_filex**, **pdfx** (viewer) | All |
| Push | **firebase_messaging** + **flutter_local_notifications** (action buttons, channels) | All |
| Payments | **razorpay_flutter** | Customer, Owner |
| Phone call | **url_launcher** `tel:` (masked number) | All |
| Share | **share_plus** (tracking link) | Customer, Owner |
| Voice prompts | **flutter_tts** | Driver |
| Device info / integrity | **device_info_plus**, Play Integrity / App Attest (via plugin), root/jailbreak check (**flutter_jailbreak_detection**) | All |
| Crash / analytics | **firebase_crashlytics**, **firebase_analytics**, **firebase_performance** | All |
| Remote config | **firebase_remote_config** | All |
| i18n | **flutter_localizations**, **intl** | All |
| Testing | flutter_test, **mocktail**, **integration_test**, **patrol**; Appium/Maestro on device cloud | All |

---

## 4. Device Permissions & Store Compliance

| Permission | Customer | Owner | Driver | When asked | Why (shown to user) | Requirements |
|------------|:--------:|:-----:|:------:|------------|---------------------|--------------|
| Location – while in use | ✅ (optional) | ✅ (listing pin) | ✅ | First map/search use | "Find vehicles near you / set the vehicle location" | FR-19, FR-98 |
| **Location – always / background** | — | — | ✅ | Before the first trip, after an **in-app disclosure screen** (MS-COM-13) | "Share the vehicle location with the customer **only during a trip**" | FR-44, LC-01, LC-02 |
| Physical activity / motion | — | — | ✅ | With background location | Detect moving/stopped to save battery | NFR-06 |
| Camera | ✅ | ✅ | ✅ | First photo | KYC, goods photos, POD, receipts | FR-08, FR-40, FR-58, FR-201 |
| Photos / files | ✅ | ✅ | ✅ | Attach from gallery | Upload documents | FR-24, FR-76 |
| Notifications (Android 13+, iOS) | ✅ | ✅ | ✅ | After login | Request alerts, trip updates | FR-63, FR-132 |
| Phone (dial) | ✅ | ✅ | ✅ | Tap call | Masked call | FR-65 |
| Ignore battery optimisation (Android) | — | — | ✅ | Driver onboarding (guided, by OEM) | Keep tracking alive | NFR-06 |
| Foreground service (location) | — | — | ✅ | Declared in the manifest | Persistent "Trip in progress" notification | LC-02 |

**Store compliance checklist (LC-02, LC-04):**
- Google Play **background-location declaration** + a demo video; prominent disclosure **before** the OS dialog; the foreground service type `location` is declared.
- iOS `NSLocationAlwaysAndWhenInUseUsageDescription`, `NSCameraUsageDescription`, background mode `location`; App Privacy "nutrition label".
- **In-app account deletion** (MS-COM-08 → API-USR-06) is required by both stores.
- Data safety form: location, photos, phone, financial info; encrypted in transit; deletion available.

## 5. Feature Module Designs (F01 – F29)

> 📝 **Easy note:** each feature uses the same layout: **Purpose → Requirements → Apps → Screens → APIs → Local data / Offline → Push → Rules & LLD notes.**
> App codes: **C** = Customer App, **O** = Owner App, **D** = Driver App.

### 5.1 Shared Features (all apps)

#### F01 Onboarding, Login & Session

| Item | Detail |
|------|--------|
| Purpose | Language choice, OTP login/registration, role choice, policy acceptance, biometric unlock, logout |
| Requirements | FR-01, FR-02, FR-05, FR-06, FR-07, LC-03, A20 |
| Apps | C, O, D |
| Screens | MS-COM-01, MS-COM-02, MS-COM-03 |
| APIs | API-AUTH-01, 02, 03, 04, 05, 06, 08, API-USR-07, API-USR-05 |
| Local data | Secure storage: `refresh_token`, `device_id`, `biometric_enabled`; prefs: `language` |
| Offline | Login needs network; an already logged-in user can open the app offline (cached profile) |

**Rules & LLD notes**
1. Phone input with country code (+91 default) → OTP screen with 30 s resend timer and **SMS auto-read** (Android SMS Retriever API, iOS one-time-code autofill).
2. Driver App: registration only through an **owner invite** (the phone must exist as an invited driver), else show "Ask your vehicle owner to add you".
3. After login: register the FCM token (API-USR-05); if the policy version is outdated → show the acceptance screen (LC-03).
4. **Biometric unlock** (A20) after 5 min in background; the refresh token is read from secure storage only after biometric success.
5. **Logout all devices** (FR-05) → API-AUTH-06 → clear local DB + secure storage.

#### F02 Profile, Settings, Legal & Privacy

| Item | Detail |
|------|--------|
| Purpose | Profile, addresses, language, notification preferences, bank account, consents, data request, delete account, grievance officer |
| Requirements | FR-04, FR-07, FR-19, FR-66, NFR-14, LC-01, LC-03, LC-04, LC-05, LC-11, LC-12, C2, C30 |
| Apps | C, O, D |
| Screens | MS-COM-04, MS-COM-08 |
| APIs | API-USR-01, 02, 03, 04, 06, 07, 08, API-PAY-09, API-ADM-08 (read content) |
| Local data | Cached profile (L-profile), addresses (L-addresses) |

**Rules & LLD notes**
1. Address add: map pin (current GPS) or Places autocomplete (via backend proxy) or manual; saved with a label (Home/Warehouse/…).
2. Language change applies immediately (no restart) and is sent to the backend (affects SMS language).
3. Delete account (LC-04): explain the 7-day cooling-off period and what is kept for legal reasons; block if an active trip, escrow or claim exists (server rule).
4. Driver: "Location consent" toggle (LC-01) shows when location is collected; turning it off stops duty.

#### F03 KYC & Document Capture

| Item | Detail |
|------|--------|
| Purpose | Capture driver/owner/vehicle documents with the camera, upload, see status and expiry |
| Requirements | FR-08, FR-09, FR-10, C3, C4 |
| Apps | O, D (C for business GST, optional) |
| Screens | MS-COM-05, MS-OWN-02 (vehicle docs) |
| APIs | API-FILE-01, API-KYC-01, 02, 05 |
| Offline | Captured images are queued in L-upload_queue and uploaded when online |

**Rules & LLD notes**
1. Camera with a **document frame overlay** + auto-crop; compress to ≤ 500 KB; front/back where needed (DL, RC).
2. Upload: API-FILE-01 (pre-signed URL) → PUT to S3 → API-KYC-01 with fileId. Retry/resume on failure.
3. Show status chips (Uploaded / Under review / Approved / Rejected (reason) / Expiring in N days / Expired) and a re-upload button.

#### F04 Notifications Centre & Deep Links

| Item | Detail |
|------|--------|
| Purpose | Receive push, show action buttons, open the right screen, in-app inbox, preferences |
| Requirements | FR-63, FR-64 (link opens app), FR-66, FR-132, FR-133, FR-139, A15, A17, C15, C23 |
| Apps | C, O, D |
| Screens | MS-COM-06 |
| APIs | API-NOT-01, 02, API-USR-04, 05 |
| Push | See §9 (all N-xx types) |

**Rules & LLD notes**: see §9. The inbox is cached in L-notifications for offline reading.

#### F05 Payments (Razorpay)

| Item | Detail |
|------|--------|
| Purpose | Pay advance/balance/subscription/insurance; show escrow; invoices; refunds; wallet; coupons |
| Requirements | FR-30, FR-68, FR-69, FR-70, FR-72, FR-153, FR-156, FR-160, C16 |
| Apps | C (pay), O (subscriptions, see escrow) |
| Screens | MS-COM-10, MS-CUS-09, MS-OWN-12 |
| APIs | API-PAY-01, 02, 04, 07, 10, 11 |

**Rules & LLD notes**
1. API-PAY-01 → open the Razorpay checkout (UPI intent apps listed first) → on success call API-PAY-02 → **poll API-PAY-04** until the webhook confirms `HELD` (max 30 s), then show "Payment secured in escrow".
2. Never show "paid" from the client result alone; the server status is the truth.
3. Show a 30-min payment countdown after acceptance (CFG-11).

#### F06 Communication: Masked Call & Chat

| Item | Detail |
|------|--------|
| Purpose | Call or chat with the other party without revealing phone numbers |
| Requirements | FR-36, FR-65, A19 |
| Apps | C, O, D |
| Screens | MS-COM-11 |
| APIs | API-COM-01, API-COM-02, API-TRK-05 (chat topic) |

**Rules & LLD notes:** tap Call → API-COM-01 returns a virtual number → `tel:` intent. Chat: STOMP `/user/queue/chat` + REST history; text + photo; available only while the trip is active.

#### F07 Help, Ratings & Reporting

| Item | Detail |
|------|--------|
| Purpose | FAQ, support tickets, rate the other party, report a user/listing |
| Requirements | FR-74, FR-75, FR-76, FR-77, FR-78, FR-167, C20, C22, C25 |
| Apps | C, O, D |
| Screens | MS-COM-07, MS-COM-09, MS-COM-12, MS-DRV-18 |
| APIs | API-SUP-01, 02, API-RAT-01, 02, API-TRS-03 |

**Rules & LLD notes:** the rating prompt appears after delivery (N-29), with 1–5 stars + quick tags + comment. Ticket attachments use the camera/gallery via F03's upload manager.

#### F08 Maps Core

| Item | Detail |
|------|--------|
| Purpose | Shared map widget, live marker animation, route polyline, address search, map pin |
| Requirements | FR-19, FR-43, FR-45, FR-106 (map view) |
| Apps | C, O, D |
| APIs | API-TRK-02, 03, API-TRK-05 |

**Rules & LLD notes:** the live marker **animates smoothly** between pings (interpolation over the ping interval); the camera follows the vehicle unless the user pans; polylines: planned (grey), travelled (blue), remaining (dashed).

### 5.2 Customer App Features

#### F09 Search Vehicles & Listing Detail

| Item | Detail |
|------|--------|
| Purpose | Find listed vehicles (including return-load vehicles) near the pickup and see full details |
| Requirements | FR-91, FR-105, FR-106, FR-107, FR-113, FR-120, FR-161, FR-164, C8, C24 |
| Apps | C |
| Screens | MS-CUS-01, MS-CUS-02, MS-CUS-03 |
| APIs | API-LST-06, 07, 10, API-TRS-01, API-RAT-02, API-MST-01 |
| Local data | Recent searches (L-recent_searches), master data cache (L-master) |

**Rules & LLD notes**
1. Filters: pickup (GPS/pin/saved) + radius, destination, date, material, quantity, vehicle type, FTL/PTL, price range. **List ⇄ Map** toggle; sort by price, distance, rating, time.
2. **Return-load badge** "Return Load – Available Now / Arriving Soon" (FR-120).
3. Saved search with alert toggle (FR-113) → N-20.
4. Listing detail: photos, masked vehicle number, owner badges & score band, materials, capacity remaining, price breakdown (inclusions), availability window, reviews.

#### F10 Booking Request & Load Posting

| Item | Detail |
|------|--------|
| Purpose | Send a booking/pickup request in ≤ 5 steps; post load requirements; receive quotes |
| Requirements | FR-18 – FR-25, FR-27, FR-29, FR-31, FR-96 (counter-offer), FR-108, FR-109, FR-112, FR-121, FR-170, FR-172, FR-198, FR-209 (approval note), NFR-08, C9, C27 |
| Apps | C |
| Screens | MS-CUS-04, MS-CUS-05 |
| APIs | API-REQ-09, API-REQ-01, API-REQ-08, API-LOAD-01, 02, 04, API-PRC-02, API-CLM-05, API-FILE-01, API-USR-03 |

**Rules & LLD notes**
1. Wizard steps: **1 Locations** (pickup + one or more drops) → **2 Goods** (material, qty, dims, handling, value, photos, restricted-goods declaration checkbox) → **3 Schedule** (Instant / Scheduled / Recurring) → **4 Consignee** (name, phone, from contacts) → **5 Review** (suggested vehicle type, price + taxes, typical price, insurance toggle, optional counter-offer, "needs approval" banner for business users).
2. Client-side validation mirrors the server's fit check; the server errors (`ERR-REQ-NOT_FIT_*`, `ERR-REQ-OVERLOAD`) are shown inline on the right step.
3. The draft is saved locally (L-drafts) so the user can come back.

#### F11 Request Status & Countdown

| Item | Detail |
|------|--------|
| Purpose | Show request status live; **30-min countdown when the owner chooses Will Be Back Soon**; cancel; alternatives |
| Requirements | FR-127, FR-133, FR-138, FR-140, C11 |
| Apps | C |
| Screens | MS-CUS-06 |
| APIs | API-REQ-02, API-REQ-07, API-LST-06 (alternatives), API-TRK-05 (`/topic/request/{id}`) |
| Push | N-02, N-03, N-04, N-05 |

**Rules & LLD notes**
1. States shown: Requested (waiting for the owner) · **On Hold – "The vehicle owner will respond within 30 minutes" + mm:ss countdown** · Accepted → "Pay advance" button · Rejected / Expired → "See other vehicles".
2. The countdown uses `holdExpiresAt` + the server clock offset; at 00:00 the UI shows "Checking…" and waits for the server event (the server decides, never the client).
3. Cancel is allowed while Requested/On Hold (free, CP-1).

#### F12 My Shipments & Live Tracking

| Item | Detail |
|------|--------|
| Purpose | Shipment list, live map, ETA, timeline, driver card, pickup OTP/QR, share link, alerts, modify, cancel with charge preview |
| Requirements | FR-26, FR-36, FR-39, FR-43 – FR-48, FR-51, FR-52, FR-54, FR-145, FR-146, FR-147, FR-179, FR-182, A18, C12, C13, C14 |
| Apps | C (also O for own trips, see F20) |
| Screens | MS-CUS-07, MS-CUS-08 |
| APIs | API-TRP-01, 02, 14, 15, 16, 24, API-TRK-02, 03, 05, API-CNL-01, 02, API-COM-01, 02 |
| Push | N-07, N-08, N-15, N-16 |

**Rules & LLD notes**
1. Tracking screen: live marker + ETA + remaining km + timeline; it subscribes to `/topic/trip/{id}/location` and falls back to polling API-TRK-02 every 15 s.
2. **Pickup OTP/QR** (A18) is shown in a large font + QR for the driver to scan, with a screen-brightness boost.
3. Share link (C14) → API-TRP-14 → native share sheet (WhatsApp/SMS).
4. Cancel → API-CNL-01 shows the **charge preview** first → reason picker → API-CNL-02.
5. After transshipment, the route shows both vehicle legs (FR-182).

#### F13 Documents & Claims

| Item | Detail |
|------|--------|
| Purpose | View/download LR, e-way bill, invoice, POD, document pack; raise and track claims |
| Requirements | FR-61, FR-70, FR-186, FR-190, FR-194, FR-195, FR-199, C18, C21 |
| Apps | C (also O for claims response, see F22) |
| Screens | MS-CUS-10, MS-CUS-11 |
| APIs | API-DOC-01, 02, API-PAY-07, API-CLM-01, 02 |
| Offline | Downloaded PDFs are cached (L-documents) for offline viewing |

**Rules & LLD notes:** the claim button is visible only inside the claim window (server gives `claimWindowEndsAt`); evidence photos come from the camera/gallery; status timeline.

#### F14 Business Approver & Customer Reports (light)

| Item | Detail |
|------|--------|
| Purpose | Business approvers approve/reject bookings on the go; summary dashboard for customers |
| Requirements | FR-86 (summary), FR-209, FR-215 (summary), C26, C29 |
| Apps | C |
| Screens | MS-CUS-12, MS-CUS-13 |
| APIs | API-BIZ-02, API-RPT-01 |
| Push | N-22 with Approve / Reject actions |

**Rules & LLD notes:** full reports, exports, company setup, bulk booking and API keys are **web only** (W12 – W16, W18).

### 5.3 Vehicle Owner App Features

#### F15 Fleet: Vehicles & Drivers

| Item | Detail |
|------|--------|
| Purpose | Add/edit vehicles with document capture, vehicle status, maintenance log; invite/link drivers |
| Requirements | FR-11, FR-12, FR-13, FR-14, FR-15, FR-16, C5 |
| Apps | O |
| Screens | MS-OWN-02, MS-OWN-03 |
| APIs | API-FLT-01, 02, 03, 04, 05, 07, API-KYC-01, API-MST-01 |

**Rules & LLD notes:** the vehicle form has category and body type from master data; capacity in kg/m³; documents captured with F03. Bulk upload is **web only** (W17). Driver invite = phone number + optional name → SMS invite.

#### F16 Listings (⭐ Purpose 1)

| Item | Detail |
|------|--------|
| Purpose | Create/edit/pause/renew listings with material, quantity, price, location (GPS pin), dates, routes, driver; price suggestion |
| Requirements | FR-90 – FR-101, FR-103, FR-104, FR-171, FR-177, FR-218, C6, C19 |
| Apps | O |
| Screens | MS-OWN-04, MS-OWN-05 |
| APIs | API-LST-01, 02, 03, 04, 08, 09, API-PRC-01, API-MON-02, API-MST-01 |
| Local data | Listing draft (L-drafts) |

**Rules & LLD notes**
1. The quick form defaults the **location to the current GPS position** (editable pin) and the available date to now.
2. Price field with a **suggestion chip** "Suggested ₹X – ₹Y (typical ₹Z)" from API-PRC-01; the owner's value is always kept (FR-177).
3. Material multi-select chips; quantity with a unit toggle; FTL/PTL switch; inclusions checkboxes.
4. Publish errors `ERR-LST-VEHICLE_NOT_VERIFIED` → deep link to the vehicle documents.
5. Bulk listing (FR-102) is **web only**.

#### F17 Requests Inbox & Owner Decision (⭐ Accept / Reject / Will Be Back Soon)

| Item | Detail |
|------|--------|
| Purpose | See every booking/pickup request and decide fast, including **from the notification itself** |
| Requirements | FR-96, FR-110, FR-124, FR-125, FR-126, FR-132, FR-135 – FR-142, A15, A17, C10 |
| Apps | O |
| Screens | MS-OWN-06, MS-OWN-07 |
| APIs | API-REQ-03, 02, 04, 05, 06, 08, API-TRK-05 (`/user/queue/requests`) |
| Push | N-01 (actions), N-09 (reminders), N-30 |
| Offline | Actions need network; if offline, the buttons are disabled with an "You're offline" banner (no queuing, to avoid late accepts) |

**Rules & LLD notes**
1. Inbox tabs: **New** (with "respond within" timer) · **On Hold** (30-min countdown, only Accept/Reject buttons, FR-137) · **Decided**.
2. Request card shows (FR-125): customer name + rating + score band, **pickup distance from the vehicle's current location**, drop, total km, material, qty, offered price, **estimated earnings** (after commission).
3. Buttons: **Accept** (confirm dialog: assign driver now/later) → API-REQ-04; **Reject** → reason sheet (FR-142) → API-REQ-05; **Will Be Back Soon** → API-REQ-06 (hidden once `holdUsed=true`).
4. **Actionable push (A15)**: N-01 shows the three buttons; tapping runs a background isolate that calls the API with an Idempotency-Key and updates the notification ("Accepted ✔"). If the token has expired or biometric lock is needed → the app opens on MS-OWN-07.
5. If several requests arrive for one FTL vehicle: after Accept, the other cards update to "Auto-declined" via WebSocket (FR-126, FR-141).
6. Handle `ERR-REQ-INVALID_STATE` (e.g., already expired) gracefully: refresh the card and show the final status.

#### F18 Return Load (⭐ Purpose 2)

| Item | Detail |
|------|--------|
| Purpose | Answer the post-delivery prompt, edit and publish the return-load listing, pre-announce, auto-list setting |
| Requirements | FR-114 – FR-119, FR-129, FR-130, FR-134, A16, C7 |
| Apps | O (and D if the owner allows the driver to answer) |
| Screens | MS-OWN-08, MS-OWN-18, MS-DRV-16 |
| APIs | API-TRP-13, API-LST-01, 03, API-USR-02 (auto-list), API-PRC-01 |
| Push | N-10 (Yes / No / Later actions), N-11, N-12 |

**Rules & LLD notes**
1. N-10 arrives the moment the POD is saved: "Vehicle {no} is free at {city}. Make it available for the next pickup?" with actions **Yes / No / Later**.
2. **Yes** opens MS-OWN-08 with the **pre-filled** listing (location = delivery point, time = now, materials/qty/price copied) + preferred direction + pickup radius + wait-until → Publish.
3. **Pre-announce** (FR-119): from the active trip (F20), "Find return load" → create a listing with `availableFrom = ETA`.
4. The auto-list toggle (FR-118) is in MS-OWN-18.

#### F19 Load Board, Suggestions & Demand

| Item | Detail |
|------|--------|
| Purpose | Matching loads with match score, return-load suggestions, quotes, demand heatmap, price alerts |
| Requirements | FR-29, FR-112, FR-122, FR-123, FR-173, FR-174, FR-175, C19 |
| Apps | O |
| Screens | MS-OWN-09, MS-OWN-14 |
| APIs | API-LOAD-02, 03, API-PRC-03, 04, 05 |
| Push | N-21 |

#### F20 Owner Trips & Fleet Map

| Item | Detail |
|------|--------|
| Purpose | Live fleet map, trip detail, assign/reassign driver, incidents, transshipment, documents, cancel |
| Requirements | FR-33, FR-34 (owner side), FR-53, FR-100, FR-149, FR-181, FR-185, C13, C18 |
| Apps | O |
| Screens | MS-OWN-10, MS-OWN-11 |
| APIs | API-TRK-04, 02, 03, API-TRP-02, 03, 16, 19, API-DOC-01, API-CNL-01, 02, API-COM-01, 02 |
| Push | N-15, N-16, N-31 (driver declined → reassign) |

#### F21 Earnings, Escrow, Payouts & Expenses

| Item | Detail |
|------|--------|
| Purpose | Escrow per trip, earnings, payouts, platform invoices, bank account, driver advance from escrow, expenses with receipts, advances, tolls |
| Requirements | FR-71, FR-155, FR-159, FR-160, FR-201, FR-202, FR-203, FR-221, A13, C17 |
| Apps | O (D for expense entry) |
| Screens | MS-OWN-12, MS-OWN-13, MS-DRV-13 |
| APIs | API-PAY-04, 05, 08, 09, API-MON-05, API-EXP-01, 02, 05 |
| Offline | Expense entries + receipts are queued (L-sync_queue / L-upload_queue) |

#### F22 Trust, Claims, Plans, Settings & Reports (Owner)

| Item | Detail |
|------|--------|
| Purpose | Reliability score & badges, claims/disputes response, subscription & referral, owner settings, report summary |
| Requirements | FR-87 (summary), FR-118, FR-131, FR-144, FR-152, FR-161, FR-162, FR-195, FR-217, FR-219, C24, C26, C28 |
| Apps | O |
| Screens | MS-OWN-15, MS-OWN-16, MS-OWN-17, MS-OWN-18, MS-OWN-19, MS-OWN-01 |
| APIs | API-TRS-02, API-CLM-02, 03, API-CNL-03, API-MON-01, 03, API-RPT-02, API-USR-02 |

### 5.4 Driver App Features

> 📝 **Easy note:** the Driver App is designed for **one-hand use, poor network, low-cost phones and low reading level**: big buttons (64 dp), icons + short text, voice prompts in the driver's language, and everything works offline except OTP verification (which has a fallback, see F25).

#### F23 Duty & Trip Assignment

| Item | Detail |
|------|--------|
| Purpose | On/off duty switch, receive trip assignment and accept/decline within the time limit, start trip, selfie check |
| Requirements | FR-34, FR-169, LC-01, NFR-05, A11, A22 |
| Apps | D |
| Screens | MS-DRV-01, MS-DRV-02, MS-DRV-03, MS-COM-13 |
| APIs | API-TRK-06, API-TRP-23, API-TRP-04, API-TRP-05, API-TRP-22 |
| Push | N-31 (high priority, full-screen intent on Android) |

**Rules & LLD notes**
1. **Duty ON** starts location only if consent is given (LC-01); **Duty OFF** stops all tracking (NFR-05).
2. N-31 assignment: a full-screen alert with a 60 s ring (CFG-04) → Accept/Decline → API-TRP-04.
3. **Start trip** → selfie (front camera, liveness blink) if enabled (FR-169) → API-TRP-22 → API-TRP-05 → the tracking engine switches to TRIP mode.

#### F24 Location Tracking Engine

| Item | Detail |
|------|--------|
| Purpose | Background GPS during trips, adaptive interval, batching, offline buffer, mock detection, battery saving |
| Requirements | FR-43, FR-44, FR-49, FR-50 (app side), FR-165 (mock), NFR-06, NFR-07, LC-01, LC-02, A1, A2, A14 |
| Apps | D |
| Screens | MS-DRV-07 (indicator), MS-DRV-19 (sync status) |
| APIs | API-TRK-01 |
| Local data | L-location_buffer |

Full design in **§7**.

#### F25 Pickup Flow

| Item | Detail |
|------|--------|
| Purpose | Navigate to pickup, arrive (geofence), waiting timer, report issues, verify OTP/QR, capture photos/count/weighbridge, confirm loading |
| Requirements | FR-37, FR-38, FR-39, FR-40, FR-41, FR-42, FR-188, FR-189, A3, A4, A5, A6 |
| Apps | D |
| Screens | MS-DRV-04, MS-DRV-05, MS-DRV-06 |
| APIs | API-TRP-06, 07, 08, 09, API-FILE-01 |
| Offline | Arrived / photos / confirm are queued; **OTP verify needs network**. Offline fallback: scan the customer's **signed QR**, which the app verifies with the public key cached at trip start, then syncs later |

**Rules & LLD notes**
1. **Navigate** → opens Google Maps / Apple Maps with the destination (A3); returns to the app with a floating "Back to TransTrack" bubble (Android).
2. **Arrived at Pickup** is enabled only when the device is within the geofence (CFG-06) — the client checks first and the server re-checks (`ERR-TRP-NOT_IN_GEOFENCE`).
3. Waiting timer visible after arrival (FR-41).
4. Pickup verification screen: OTP keypad **or** QR scan → ≥ 1 goods photo (camera only, no gallery, with timestamp + GPS watermark) → item count → optional weighbridge slip photo + weight → loading confirmation checkbox → **Confirm Pickup**.
5. An overload warning shows if the weighbridge weight > vehicle capacity (FR-189).
6. Issue buttons: goods not ready, wrong address, goods mismatch, overweight (FR-42).

#### F26 Delivery & POD

| Item | Detail |
|------|--------|
| Purpose | Arrive at drop, resend OTP, verify delivery OTP, capture POD (receiver, signature, photos, remarks), partial/returned goods, cash collection |
| Requirements | FR-56, FR-57, FR-58, FR-59, FR-60, FR-62, FR-193, A4, A7 |
| Apps | D |
| Screens | MS-DRV-11, MS-DRV-12 |
| APIs | API-TRP-10, 11, 12, 20, API-PAY-06, API-FILE-01 |
| Offline | POD (signature + photos + data) is stored in L-sync_queue and uploaded when online; the trip shows "Delivered – syncing" |

**Rules & LLD notes**
1. Delivery OTP from the consignee (N-13); "Resend OTP" → API-TRP-20.
2. POD: receiver name, **signature pad** (full screen, landscape allowed), ≥ 1 photo, remarks (OK / Damaged / Short / Wet / Tampered + photos, FR-193), delivered qty vs picked qty (partial/returned + reason, FR-59).
3. Cash/to-pay collection entry (FR-60) if the balance mode is cash.
4. After the POD is saved → the return-load prompt (F18) may show if the owner allows the driver to answer.

#### F27 Incidents, SOS & Transshipment

| Item | Detail |
|------|--------|
| Purpose | Report incidents, SOS, hand goods over to a replacement vehicle, nearby help points |
| Requirements | FR-67, FR-178, FR-180, FR-181, FR-183, A8, A9, A10 |
| Apps | D |
| Screens | MS-DRV-08, MS-DRV-09, MS-DRV-10, MS-DRV-17 |
| APIs | API-TRP-17, 18, 19, 21 |

**Rules & LLD notes**
1. **SOS button** is always visible on trip screens (red, long-press 2 s to avoid accidental taps) → API-TRP-18 with the latest location; if offline → **sends an SMS** to the platform SOS number with the location (fallback).
2. Incident: type icons → photos → note → send (queued if offline).
3. Transshipment handover: the outgoing driver shows a handover QR/OTP; the incoming driver scans it + takes photos → API-TRP-19.

#### F28 Offline Sync Engine

| Item | Detail |
|------|--------|
| Purpose | Make every driver action safe on a poor network: queue, retry, order, idempotency |
| Requirements | FR-49, NFR-07, A2 |
| Apps | D (also used by O/C for uploads) |
| Screens | MS-DRV-19 |
| Local data | L-sync_queue, L-upload_queue, L-location_buffer |

Full design in **§8**.

#### F29 Driver Wallet, Expenses, History & Voice

| Item | Detail |
|------|--------|
| Purpose | Show documents at checkpoints, log expenses, trip history, rate customer, voice prompts |
| Requirements | FR-75, FR-191, FR-201, FR-203, NFR-08, A12, A13, A21 |
| Apps | D |
| Screens | MS-DRV-14, MS-DRV-13, MS-DRV-15, MS-DRV-18 |
| APIs | API-DOC-04, API-EXP-01, 02, API-TRP-01, API-RAT-01 |
| Offline | Wallet documents are **cached at trip start** (L-documents) so they open with no network |

**Voice prompts (A21, NFR-08):** `flutter_tts` in the driver's language for key moments: "You have a new trip", "You have reached the pickup point", "Enter the customer's OTP", "Delivery completed".

## 6. Mobile Screen Catalogue

> 📝 **Easy note:** the LLD for a screen = widget tree + state (loading / data / empty / error / **offline**) + fields & validations + APIs + navigation in/out + analytics event.

### 6.1 Shared Screens (all apps)

| Screen ID | Name | Apps | Main contents | APIs | Requirements |
|-----------|------|------|---------------|------|--------------|
| MS-COM-01 | Splash & Language | C O D | Language picker (first run), app version check, force-update | — | FR-07, NFR-14 |
| MS-COM-02 | Login / Register | C O D | Phone, OTP (auto-read), name, role, policy acceptance | API-AUTH-01, 02, 03, 08, API-USR-07 | FR-01, FR-02, FR-06, LC-03 |
| MS-COM-03 | Biometric & App Lock | C O D | Enable fingerprint/face; unlock screen | — | A20 |
| MS-COM-04 | Profile & Settings | C O D | Profile, photo, addresses, language, notification prefs, bank account (O), sessions/logout all | API-USR-01 – 05, API-PAY-09, API-AUTH-06 | FR-04, FR-05, FR-19, FR-66 |
| MS-COM-05 | KYC Document Capture | O D (C) | Document list, camera with frame, status, expiry | API-FILE-01, API-KYC-01, 02, 05 | FR-08, FR-09, FR-10 |
| MS-COM-06 | Notification Centre | C O D | Inbox, read/unread, tap → deep link | API-NOT-01, 02 | FR-63 |
| MS-COM-07 | Help & Support | C O D | FAQ, tickets, chat with support, grievance officer | API-SUP-01, 02 | FR-76 – FR-78, LC-11 |
| MS-COM-08 | Legal & Privacy | C O D | Policies, consents, data request, delete account | API-USR-06, 07, 08 | LC-03, LC-04, LC-05, LC-12 |
| MS-COM-09 | Report User / Listing | C O D | Reason, details, photo | API-TRS-03 | FR-167 |
| MS-COM-10 | Payment Checkout | C O | Razorpay SDK, coupon, result → escrow status | API-PAY-01, 02, 04, 11 | FR-30, FR-68 |
| MS-COM-11 | Chat & Call | C O D | In-trip chat, masked call button | API-COM-01, 02 | FR-65 |
| MS-COM-12 | Rate & Review | C O | Stars, tags, comment | API-RAT-01 | FR-74 |
| MS-COM-13 | Permissions Onboarding | D (C O light) | Prominent disclosure, location always, battery optimisation (OEM guide), notifications, camera | API-USR-07 | LC-01, LC-02, NFR-06 |

### 6.2 Customer App Screens

| Screen ID | Name | Main contents | APIs | Requirements |
|-----------|------|---------------|------|--------------|
| MS-CUS-01 | Home | Search box (pickup/drop), "Post a load", active shipments, pending requests | API-TRP-01, API-REQ-03 | FR-18 |
| MS-CUS-02 | Search Results | Filters, list ⇄ map, sort, return-load badge, save search | API-LST-06, 10 | FR-105, FR-106, FR-113, FR-120 |
| MS-CUS-03 | Listing Detail | Vehicle, badges, rating, materials, capacity, price breakdown, availability, reviews, report | API-LST-07, API-TRS-01, API-RAT-02 | FR-91, FR-107, FR-161 |
| MS-CUS-04 | Booking Request Wizard | 5 steps (§5 F10) | API-REQ-09, 01, 08, API-PRC-02, API-CLM-05, API-FILE-01 | FR-18 – FR-25, FR-108, FR-109, FR-170 |
| MS-CUS-05 | Post Load & Quotes | Load form, quotes list, accept quote | API-LOAD-01, 02, 04 | FR-29, FR-112 |
| MS-CUS-06 | Request Status | Status, **30-min countdown**, cancel, alternatives, pay advance button | API-REQ-02, 07, API-TRK-05 | FR-133, FR-138, FR-140 |
| MS-CUS-07 | My Shipments | Tabs: Active / Completed / Cancelled | API-TRP-01 | FR-86 |
| MS-CUS-08 | Live Tracking & Shipment Detail | Map, ETA, timeline, driver card, **pickup OTP/QR**, share link, alerts, modify, cancel (preview), chat/call | API-TRP-02, 14, 15, 16, 24, API-TRK-02, 03, 05, API-CNL-01, 02 | FR-26, FR-36, FR-39, FR-43 – FR-48 |
| MS-CUS-09 | Payments & Wallet | Pay advance/balance, escrow status, invoices, refunds, wallet, loyalty | API-PAY-01, 04, 07, 10, API-MON-04 | FR-68 – FR-72, FR-153, FR-160, FR-220 |
| MS-CUS-10 | Trip Documents | LR, e-way bill, invoice, POD, pack (offline cache) | API-DOC-01, 02 | FR-61, FR-190 |
| MS-CUS-11 | Claims | Raise claim, evidence, status | API-CLM-01, 02 | FR-194, FR-195 |
| MS-CUS-12 | Approvals (business approver) | Pending approvals, approve/reject | API-BIZ-02 | FR-209 |
| MS-CUS-13 | My Summary | Spend, shipments, on-time % (summary only) | API-RPT-01 | FR-86 |

### 6.3 Vehicle Owner App Screens

| Screen ID | Name | Main contents | APIs | Requirements |
|-----------|------|---------------|------|--------------|
| MS-OWN-01 | Owner Dashboard | Pending requests with timers, active trips, earnings today, alerts, score | API-REQ-03, API-TRP-01, API-PAY-08, API-TRS-02 | FR-71, FR-79 |
| MS-OWN-02 | My Vehicles | List, add/edit, document capture, status, maintenance | API-FLT-01, 02, 05, 07, API-KYC-01 | FR-12, FR-13, FR-15, FR-16 |
| MS-OWN-03 | My Drivers | Invite, KYC status, link vehicle | API-FLT-03, 04 | FR-14 |
| MS-OWN-04 | Create / Edit Listing | Quick form, GPS pin, materials, qty, FTL/PTL, price + suggestion, dates, routes, driver | API-LST-01, 03, 08, API-PRC-01 | FR-90 – FR-100, FR-171 |
| MS-OWN-05 | My Listings | Active/paused/expired; pause, activate, renew, delete, boost | API-LST-02, 04, 09, API-MON-02 | FR-101, FR-103, FR-218 |
| MS-OWN-06 | **Requests Inbox** | New / On Hold (countdown) / Decided | API-REQ-03, API-TRK-05 | FR-110, FR-126, FR-135, FR-141 |
| MS-OWN-07 | **Request Detail & Decision** | FR-125 details, **Accept / Reject (reason) / Will Be Back Soon**, counter-offer | API-REQ-02, 04, 05, 06, 08 | FR-124, FR-125, FR-136, FR-137, FR-142 |
| MS-OWN-08 | **Return-Load Prompt & Listing** | Yes/No/Later, pre-filled editable listing, direction, radius, wait-until | API-TRP-13, API-LST-01, 03 | FR-114 – FR-117, FR-129 |
| MS-OWN-09 | Load Board & Suggestions | Matching loads, match score, quote, return-load suggestions | API-LOAD-02, 03, API-PRC-04 | FR-29, FR-122, FR-123, FR-174 |
| MS-OWN-10 | Fleet Map | All vehicles live, status colours | API-TRK-04, API-TRK-05 | FR-53 |
| MS-OWN-11 | Trip Detail | Timeline, map, assign driver, incidents, transshipment, docs, cancel, chat/call | API-TRP-02, 03, 16, 19, API-TRK-02, API-DOC-01, API-CNL-01, 02 | FR-33, FR-48, FR-181 |
| MS-OWN-12 | Earnings & Escrow | Escrow per trip, payouts, invoices, driver advance from escrow | API-PAY-04, 05, 08, API-MON-05 | FR-71, FR-159, FR-160, FR-221 |
| MS-OWN-13 | Expenses & Advances | Add expense (receipt photo), approve driver expenses, advances, tolls | API-EXP-01, 02, 05 | FR-201 – FR-203 |
| MS-OWN-14 | Demand & Price Alerts | Heatmap, alert routes | API-PRC-03, 05 | FR-173, FR-175 |
| MS-OWN-15 | Reliability & Badges | Score breakdown, badges, warnings | API-TRS-02 | FR-161, FR-162 |
| MS-OWN-16 | Claims & Disputes | Respond to claims, dispute charges | API-CLM-02, 03, API-CNL-03 | FR-152, FR-195 |
| MS-OWN-17 | Plans & Referral | Plans, subscribe, referral code | API-MON-01, 03 | FR-217, FR-219 |
| MS-OWN-18 | Owner Settings | Auto-list return load, home base, radius, payout frequency, driver may answer return prompt | API-USR-02, API-PAY-09 | FR-118 |
| MS-OWN-19 | My Summary | Trips, earnings, utilization, return-load %, response metrics (summary) | API-RPT-02, API-EXP-03 | FR-87, FR-131, FR-144, FR-204 |

### 6.4 Driver App Screens

| Screen ID | Name | Main contents | APIs | Requirements |
|-----------|------|---------------|------|--------------|
| MS-DRV-01 | Driver Home | **Duty ON/OFF**, current/next trip card, sync indicator, SOS | API-TRK-06, API-TRP-23 | A22, LC-01 |
| MS-DRV-02 | Assignment Request | Full-screen, 60 s timer, Accept/Decline | API-TRP-04 | FR-34 |
| MS-DRV-03 | Selfie Check | Front camera, blink liveness | API-TRP-22 | FR-169 |
| MS-DRV-04 | Navigate to Pickup | Map, distance, ETA, "Open navigation" | API-TRP-05 | FR-37 |
| MS-DRV-05 | At Pickup | "Arrived" (geofence), waiting timer, report issue, call customer | API-TRP-06, 09, API-COM-01 | FR-38, FR-41, FR-42 |
| MS-DRV-06 | Pickup Verification | OTP keypad / QR scan, goods photos, count, weighbridge slip, loading confirm | API-TRP-07, 08, API-FILE-01 | FR-39, FR-40, FR-188, FR-189 |
| MS-DRV-07 | In Transit | Map, ETA, next stop, GPS/sync status, alerts, SOS | API-TRK-01 | FR-43 – FR-46, FR-52 |
| MS-DRV-08 | Incident Report | Type icons, photos, note | API-TRP-17 | FR-178 |
| MS-DRV-09 | SOS | Long-press confirm, sending status, SMS fallback | API-TRP-18 | FR-67, FR-180 |
| MS-DRV-10 | Transshipment Handover | Show/scan handover QR, photos | API-TRP-19 | FR-181 |
| MS-DRV-11 | At Drop | "Arrived" (geofence), resend OTP, report issue | API-TRP-10, 20, 09 | FR-56, FR-62 |
| MS-DRV-12 | Delivery & POD | OTP, receiver, signature, photos, remarks, partial/returned, cash collection | API-TRP-11, 12, API-PAY-06 | FR-57 – FR-60, FR-193 |
| MS-DRV-13 | Expenses & Advance | Add expense + receipt, advance balance | API-EXP-01, 02 | FR-201, FR-203 |
| MS-DRV-14 | Document Wallet | RC, insurance, permit, DL, LR, e-way bill (offline) | API-DOC-04 | FR-191 |
| MS-DRV-15 | Trip History | Past trips, earnings (if owner allows) | API-TRP-01 | FR-71 |
| MS-DRV-16 | Return-Load Prompt | Yes/No/Later (if owner allows) | API-TRP-13 | FR-114 |
| MS-DRV-17 | Help Points | Nearby mechanics, tyre shops, hospitals, police | API-TRP-21 | FR-183 |
| MS-DRV-18 | Rate Customer | Stars + tags | API-RAT-01 | FR-75 |
| MS-DRV-19 | Sync Status | Pending items, last sync, retry now | — | FR-49, NFR-07 |

---

## 7. Location Tracking Engine (Driver App)

### 7.1 Tracking Modes

```mermaid
stateDiagram-v2
    [*] --> OFF
    OFF --> DUTY_IDLE : Duty ON + consent
    DUTY_IDLE --> OFF : Duty OFF
    DUTY_IDLE --> TRIP_ACTIVE : Start trip (API-TRP-05)
    TRIP_ACTIVE --> TRIP_ACTIVE : ping loop (10-30 s, adaptive)
    TRIP_ACTIVE --> DUTY_IDLE : Trip delivered / cancelled
    TRIP_ACTIVE --> OFF : Duty OFF (blocked while trip active, warn)
```

| Mode | What is tracked | Interval | Sent to server |
|------|-----------------|----------|----------------|
| OFF | Nothing | — | — |
| DUTY_IDLE | Coarse location for "near pickup" matching (optional, Phase 2) | 5 min / 500 m | Only latest (not history) |
| TRIP_ACTIVE | Full GPS | **10 s** when speed > 40 km/h · **20 s** 10–40 km/h · **30 s** < 10 km/h · **paused** when stationary > 2 min (motion sensor) | Batch every 15–30 s |

### 7.2 Ping Payload (API-TRK-01)

```json
{
  "tripId": "0190f3c2-…",
  "deviceId": "drv-android-…",
  "points": [
    { "ts": "2026-12-07T05:31:10.123Z", "lat": 17.4401, "lng": 78.3489, "speed": 11.2,
      "heading": 182, "accuracy": 8.5, "altitude": 540, "isMock": false, "battery": 64, "provider": "fused" }
  ]
}
```

### 7.3 Rules
1. Android: a **foreground service** (`foregroundServiceType="location"`) with the notification "Trip in progress – location shared with customer". iOS: `allowsBackgroundLocationUpdates=true` + significant-change fallback.
2. Filter out points with `accuracy > 100 m`; send `isMock=true` (Android `Location.isMock()`) — the server flags fraud (FR-165).
3. **Batching**: write each point to L-location_buffer immediately; flush when there are ≥ 5 points or 30 s have passed, and the network is up.
4. **Offline** (FR-49): keep up to 48 h of points (~17k rows); upload oldest first in batches of 500; the server accepts late points.
5. **Battery** (NFR-06): adaptive interval + motion pause + no wake locks between pings; target < 5%/h. Show a battery-saver warning if the battery < 15%.
6. **Watchdog**: if the OS kills the service (OEM battery savers), WorkManager restarts it every 15 min and a local notification asks the driver to reopen the app. The server raises GPS_LOST after 5 min (FR-52).
7. **Geofence (client)**: the app computes the distance to the pickup/drop and enables the "Arrived" buttons when it is ≤ CFG-06 (the server re-checks).

---

## 8. Offline Sync Engine

> 📝 **Easy note:** when the driver presses a button with no network, the app **saves the action locally**, shows it as done ("syncing"), and sends it later **in the same order**, with the **same Idempotency-Key**, so it is never applied twice.

### 8.1 Queue Table (L-sync_queue)

| Column | Meaning |
|--------|---------|
| id | Local auto id (order) |
| idempotency_key | UUID created when the action is taken |
| trip_id | Groups actions per trip (strict order per trip) |
| action | `ARRIVED_PICKUP`, `PICKUP_CONFIRM`, `ISSUE`, `ARRIVED_DROP`, `POD`, `INCIDENT`, `EXPENSE`, `CASH_COLLECTION`, `RATING` |
| api_id | e.g., API-TRP-08 |
| payload_json | Request body (file references point to L-upload_queue items) |
| depends_on | Upload ids that must finish first (photos/signature) |
| created_at / device_time | When the driver did it (sent to the server as `clientTime`) |
| status | `PENDING`, `IN_FLIGHT`, `DONE`, `FAILED_RETRYABLE`, `FAILED_FINAL` |
| attempts / next_attempt_at | Retry with exponential backoff (5 s → 15 min max) |
| last_error | Problem Details `code` |

### 8.2 Rules
1. **Order**: per trip, actions are sent strictly in order; a failure blocks the later actions of the same trip only.
2. **Uploads first**: photos/signatures in L-upload_queue are uploaded (pre-signed URL) before the action that uses them.
3. **What can be done offline**: arrived (pickup/drop), photos, item count, loading confirmation, **POD** (signature, photos, remarks), issues, incidents, expenses, cash collection, rating. **Needs network**: pickup OTP (fallback = signed QR), delivery OTP (fallback = consignee QR from the public page, verified offline with the cached key), Accept/Reject/Hold (owner app — never queued).
4. **Final failures** (e.g., `ERR-TRP-INVALID_STATE` because the admin cancelled the trip): mark FAILED_FINAL, show it in MS-DRV-19 and notify the owner/support.
5. **Triggers**: connectivity regained, app foreground, WorkManager every 15 min, manual "Retry now".
6. Uploads use **resumable/multipart** for files > 1 MB; images are compressed first (CFG-29).

---

## 9. Push Notifications & Deep Links

### 9.1 Android Channels / iOS Categories

| Push category | Notification types (HLD-Web §14) | App | Priority / sound | Action buttons | Deep link |
|---------------|----------------------------------|-----|------------------|----------------|-----------|
| PN-01 `requests` | N-01, N-30 | O | High, custom sound | **Accept · Reject · Will Be Back Soon** | `/owner/requests/{id}` (MS-OWN-07) |
| PN-02 `request-reminders` | N-09 | O | High | Accept · Reject | `/owner/requests/{id}` |
| PN-03 `return-load` | N-10, N-11 | O (D) | High | Yes · No · Later | `/owner/return-load/{tripId}` (MS-OWN-08) |
| PN-04 `request-updates` | N-02, N-03, N-04, N-05 | C | High | Pay now (N-02) / See vehicles (N-04, N-05) | `/customer/requests/{id}` (MS-CUS-06) |
| PN-05 `payments` | N-06, N-18, N-19 | C O | High | Pay now | MS-CUS-09 / MS-OWN-12 |
| PN-06 `trip-updates` | N-07, N-08, N-13, N-14, N-17 | C | Default | Track | `/customer/shipments/{id}` (MS-CUS-08) |
| PN-07 `alerts` | N-15, N-16 | C O | High / alarm for SOS | View | MS-CUS-08 / MS-OWN-11 |
| PN-08 `assignment` | N-31 | D | **Full-screen intent**, ringing 60 s | Accept · Decline | `/driver/assignment/{tripId}` (MS-DRV-02) |
| PN-09 `approvals` | N-22 | C (approver) | High | Approve · Reject | MS-CUS-12 |
| PN-10 `marketing-and-info` | N-12, N-20, N-21, N-23 – N-29, N-32, N-33 | C O D | Low/Default | — | Relevant screen |

### 9.2 Rules
1. **Data-only FCM messages** for actionable types so the app controls the display (and can localize).
2. Action taps run in a **background isolate**: read the token from secure storage → call the API with an Idempotency-Key → update or replace the notification with the result. If authentication is needed → open the app.
3. Expired actions: the payload contains `expiresAt`; after it, tapping opens the detail screen, which shows the final status.
4. iOS: notification categories registered at startup; time-sensitive interruption level for PN-01, PN-02, PN-08.
5. Deep links (App Links / Universal Links) also open the app from WhatsApp/SMS links. If the app isn't installed, they fall back to the web (e.g., the public tracking page).

---

## 10. Local Storage Catalogue

| Local store (L-) | Type | Apps | Content | Retention |
|------------------|------|------|---------|-----------|
| L-profile | Drift | C O D | User, roles, flags | Until logout |
| L-addresses | Drift | C O | Saved addresses | Until logout |
| L-master | Drift | C O D | Master data (materials, vehicle types, reasons) + version | Refresh daily |
| L-recent_searches | Drift | C | Recent search criteria | 30 days |
| L-drafts | Drift | C O | Booking/listing drafts | 7 days |
| L-notifications | Drift | C O D | Inbox cache | 30 days |
| L-trips | Drift | C O D | Active trips snapshot (for offline view) | Until completed + 7 days |
| L-location_buffer | Drift | D | GPS points not yet sent | Deleted on server ACK; max 48 h |
| L-sync_queue | Drift | D (O) | Offline actions (§8) | Deleted on DONE after 24 h |
| L-upload_queue | Drift | C O D | Files waiting to upload (path, size, target, progress) | Deleted after upload |
| L-documents | Files + Drift index | C O D | Cached PDFs, wallet docs | Trip + 30 days |
| L-trip_keys | Secure storage | D | Public key / signed codes for offline QR verification | Until trip ends |
| Secure keys | flutter_secure_storage | C O D | `refresh_token`, `device_id`, `biometric_enabled`, DB encryption key | Until logout |

> The Drift database is **encrypted** (SQLCipher) in the Driver App because it holds POD signatures, photos and the customer's name/phone.

---

## 11. Security on the Device

| Area | Design | Requirements |
|------|--------|--------------|
| Tokens | Access token in memory only; refresh token in Keychain/Keystore (`flutter_secure_storage`, `first_unlock_this_device`) | NFR-04 |
| Biometric lock | Optional app lock after 5 min in background | A20 |
| Transport | TLS 1.2+, **certificate pinning** (public key pins with a backup pin) in Dio | NFR-04 |
| Local data | SQLCipher for the Driver DB; files in the app sandbox; cache wiped on logout | NFR-05 |
| Device integrity | Play Integrity / App Attest token sent at login; root/jailbreak → warning + server risk flag | FR-165 |
| Mock location | Flag mock points (server-side fraud rule) | FR-165, A14 |
| Code protection | `--obfuscate --split-debug-info`; no secrets in the app (Maps key restricted by package/SHA) | NFR-04 |
| PII on screen | Masked phone numbers; screenshots blocked on OTP and POD screens (`FLAG_SECURE`) | NFR-05, LC-06 |
| Logs | No PII/OTP/token logging; Crashlytics with PII scrubbing | LC-05 |
| Permissions | Asked only when needed, with a clear reason; location only during duty/trip | LC-01, LC-02 |

---

## 12. Performance, Battery & Low-End Devices

| Target | Value | How |
|--------|-------|-----|
| Cold start | < 2.5 s on a 2 GB RAM Android phone | Deferred loading, lightweight splash, cached profile |
| App size | Customer/Owner < 30 MB, Driver < 25 MB (AAB per ABI) | Tree-shaking, compressed assets, no heavy SDKs |
| Smooth UI | 60 fps on lists/maps | `ListView.builder`, image caching, map marker clustering |
| Battery (Driver) | < 5% per hour on trip | §7 adaptive tracking (NFR-06) |
| Data use | < 5 MB per trip-hour (Driver) | Batched pings, compressed photos, gzip |
| Poor network | Usable on 2G/3G | Timeouts tuned, retries, offline queue, skeleton screens |
| Min OS | Android 8.0 (API 26), iOS 14 | NFR-10 |

---

## 13. Build, Flavors, Environments & Release

| Topic | Design |
|-------|--------|
| Flavors | `dev`, `qa`, `uat`, `prod` per app (`main_<env>.dart` + Android productFlavors + iOS schemes); different app IDs/icons for non-prod |
| Config | `--dart-define-from-file=env/<env>.json` (API base URL, Maps key, Razorpay key ID, pins) |
| CI | Azure DevOps / GitHub Actions: `melos bootstrap` → `flutter analyze` → `flutter test --coverage` → integration tests (emulator) → build AAB/IPA |
| Signing | Android upload keystore + Play App Signing; iOS certificates via **Fastlane match** |
| Distribution | QA: Firebase App Distribution · UAT: Play internal track / TestFlight · Prod: staged rollout 10% → 50% → 100% |
| Versioning | SemVer + build number from CI; **force-update** check at start (minimum supported version from the backend) |
| API compatibility | The backend keeps `/api/v1` backward compatible for at least 2 app versions; the OpenAPI diff check in CI protects the apps |
| Monitoring | Crashlytics crash-free users ≥ 99.5%; ANR rate < 0.5%; Firebase Performance traces for key flows |

---

## 14. Mobile Testing

| Level | Tools | Focus |
|-------|-------|-------|
| Unit | `flutter_test`, `mocktail` | Notifiers, use cases, countdown logic with a fake clock, sync queue ordering |
| Widget | `flutter_test` golden tests | Screens in all states (loading/empty/error/offline), large-font, RTL |
| Integration | `integration_test`, **Patrol** (native dialogs: permissions, notifications) | Journeys J1 – J6 (PRS §16.2) against the QA backend |
| Device cloud | **Appium** or **Maestro** on BrowserStack / Sauce Labs | Low-end Android (2 GB RAM), OEM battery savers (Xiaomi, Oppo, Vivo, Samsung), iOS 14 – latest |
| Location | GPX route playback (emulator), mock routes, offline toggling, kill-app tests | FR-44, FR-49, FR-51, FR-52 |
| Push | FCM test messages per category; action buttons with app killed/background/foreground | FR-132, FR-139 |
| Battery & data | Android Battery Historian, 1-hour trip run | NFR-06 |
| Security | MobSF static scan, certificate-pinning test, root detection test | NFR-04 |
| Accessibility | TalkBack/VoiceOver checks, text scale 200% | NFR-08 |

---

## 15. Acceptance Criteria Mapping

| AC | Title (PRS §14) | Mobile screens | APIs | What the tests must prove |
|----|-----------------|------|------|---------------------------|
| AC-01 | Live Tracking | MS-CUS-08, MS-DRV-07 | API-TRK-01, API-TRK-02, API-TRK-05 | Ping at least every 30 s; map refresh within 2 s. |
| AC-02 | Pickup Confirmation | MS-DRV-05, MS-DRV-06 | API-TRP-06, API-TRP-07, API-TRP-08 | Geofence check; 3 wrong OTPs lock the trip and alert admin. |
| AC-03 | Delivery & POD | MS-DRV-12 | API-TRP-11, API-TRP-12, API-DOC-02 | POD PDF delivered to the goods owner. |
| AC-04 | Tracking Link | MS-CUS-08 | API-TRP-14, API-TRK-07 | Link opens without login and expires after delivery. |
| AC-05 | Offline Driver | MS-DRV-07, MS-DRV-19 | API-TRK-01 | 10 minutes offline leaves no gap in route history. |
| AC-06 | Vehicle Availability Listing (Purpose 1) | MS-OWN-04, MS-CUS-02, MS-CUS-04, MS-OWN-07 | API-LST-01, API-LST-06, API-REQ-01, API-REQ-04, API-REQ-05 | Listing searchable; fit errors blocked; accept creates shipment; reject/expiry notifies. |
| AC-07 | Return Load from Destination (Purpose 2) | MS-OWN-08, MS-CUS-02, MS-OWN-07 | API-TRP-13, API-LST-01, API-REQ-04 | Prompt after delivery; listing at destination; never assigned without Accept. |
| AC-08 | Owner Response: Accept / Reject / Will Be Back Soon | MS-OWN-06, MS-OWN-07, MS-CUS-06 | API-REQ-04, API-REQ-05, API-REQ-06 | Hold once; 30-min expiry never auto-accepts; reminders at 15 and 5 min left. |
| AC-09 | Cancellation Policy | MS-CUS-08, MS-OWN-11 | API-CNL-01, API-CNL-02 | CP-2 free; CP-4 preview and credit; CP-7 penalty + re-offer. |
| AC-10 | Escrow | MS-CUS-09, MS-OWN-12 | API-PAY-01, API-PAY-03, API-PAY-04 | Held after payment; released after claim window; frozen on claim. |
| AC-11 | Breakdown & Transshipment | MS-DRV-08, MS-DRV-10, MS-CUS-08 | API-TRP-17, API-TRP-19, API-TRK-03 | Incident status + ETA notice; both legs visible after transshipment. |
| AC-12 | Digital LR & Overload Check | MS-DRV-06, MS-CUS-04 | API-DOC-01, API-REQ-09, API-TRP-08 | LR generated on pickup; overload blocked. |
| AC-13 | Reliability Score & Fraud | MS-OWN-15 | API-TRS-02, API-TRS-05 | Score drops after expired holds; duplicate vehicle goes to review. |

---

## 16. Full Requirement Traceability (every requirement)

> 📝 **Easy note:** this table lists **every** requirement from the PRS: FR-01 – FR-221, NFR-01 – NFR-14, LC-01 – LC-12, plus the channel features A1 – A22, W1 – W20 and C1 – C30.
> **App coverage**: 📱 App = built in the apps; 🔁 Both = app + web (same API); ➖ = web only or server only (see HLD-Web). App codes: C = Customer, O = Owner, D = Driver.
> It was generated from the PRS and checked: every requirement ID appears exactly once in each section.

**Coverage summary:** 233 functional + legal requirements (FR-01 – FR-221, LC-01 – LC-12) → 📱 App: **25** · 🔁 Both: **162** · ➖ Web/Server: **46**. Plus 14 NFRs, 72 channel features (A/W/C) and 13 acceptance criteria. **Missing: 0.**


#### 16.1 PRS §7.1 · User Registration, Login & Profile

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-01 | M | Users can register with mobile number + OTP. Email/password and Google/Apple sign-in are optional. | 🔁 Both | Customer, Owner, Driver | MS-COM-02 | API-AUTH-01, API-AUTH-02, API-AUTH-08 | OTP 6 digits, 5 min, 3 tries (CFG-23); Google/Apple sign-in optional, linked by verified phone. |
| FR-02 | M | Role-based sign-up: Goods Owner, Transporter, Driver. | 🔁 Both | Customer, Owner, Driver | MS-COM-02 | API-AUTH-03 | Role chosen at sign-up; drivers join only via owner invite (M04); one user can hold many roles (JWT list). |
| FR-03 | S | Business accounts can add company name, GST/Tax ID, billing address and multiple users. | ➖ Web/Server | — | — (see HLD-Web: WS-BIZ-01) | API-BIZ-01 | Company profile with GSTIN and billing address; users invited with BIZ_* roles. |
| FR-04 | M | Users can manage their profile: name, photo, addresses, saved locations and contacts. | 🔁 Both | Customer, Owner, Driver | MS-COM-04 | API-USR-01, API-USR-02, API-USR-03 | Profile + photo (pre-signed upload) + saved addresses and contacts. |
| FR-05 | M | Secure logout, session timeout and "logout from all devices". | 🔁 Both | Customer, Owner, Driver | MS-COM-04 | API-AUTH-05, API-AUTH-06 | Logout revokes the device refresh token; logout-all revokes all; web idle timeout 30 min (CFG-30). |
| FR-06 | M | Forgot password / re-verify via OTP. | 🔁 Both | Customer, Owner, Driver | MS-COM-02 | API-AUTH-01, API-AUTH-02 | OTP re-verification is the reset path; admin password reset via email + MFA. |
| FR-07 | S | Multi-language support (e.g., English, Hindi and regional languages). | 🔁 Both | Customer, Owner, Driver | MS-COM-01, MS-COM-04 | API-USR-02 | i18next (web) / ARB (app); master-data labels per language; SMS templates per language. |

#### 16.2 PRS §7.2 · KYC & Verification

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-08 | M | Drivers upload a driving licence, an ID proof and a photo, and admin verifies them. | 🔁 Both | Driver | MS-COM-05 | API-KYC-01, API-KYC-03, API-KYC-04, API-FILE-01 | Driver DL, ID and photo; auto-verify via SARATHI, else manual review queue. |
| FR-09 | M | Transporters upload business documents and vehicle documents (RC, insurance, permit, fitness, PUC). | 🔁 Both | Owner | MS-COM-05, MS-OWN-02 | API-KYC-01, API-KYC-04, API-KYC-05 | Owner and vehicle documents (RC, insurance, permit, fitness, PUC); VAHAN auto-verify. |
| FR-10 | S | Document expiry tracking, with reminders 30/15/7 days before expiry. | 🔁 Both | Owner, Driver | MS-COM-05 | API-KYC-02 | JOB-08 daily reminders 30/15/7 days (CFG-21); on expiry the vehicle's listings are paused. |
| FR-11 | M | Unverified drivers and vehicles cannot be assigned to trips. | 🔁 Both | Owner | MS-OWN-11 | API-TRP-03 | Gate in M10 assignment and M06 publish: ERR-TRP-DRIVER_NOT_VERIFIED / ERR-LST-VEHICLE_NOT_VERIFIED. |

#### 16.3 PRS §7.3 · Vehicle & Fleet Management

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-12 | M | Transporters can add, edit and deactivate vehicles: number, type, capacity (kg / volume), body type (open, closed, container, refrigerated). | 🔁 Both | Owner | MS-OWN-02 | API-FLT-01, API-FLT-02 | Unique registration number; capacity kg/m³; deactivation blocked while booked (ERR-FLT-VEHICLE_IN_USE). |
| FR-13 | M | Vehicle categories: Two-wheeler, Mini truck, Pickup, LCV, HCV, Trailer, Container. | 🔁 Both | Owner | MS-OWN-02 | API-MST-01, API-ADM-04 | VEHICLE_CATEGORY master list managed by admin. |
| FR-14 | M | Transporters can add drivers and link them to vehicles. | 🔁 Both | Owner | MS-OWN-03 | API-FLT-03, API-FLT-04 | Driver invited by phone (SMS); linked to vehicle in T-vehicle_driver_links. |
| FR-15 | M | Vehicle availability status: Available / Listed / Booked / On Trip / **Available for Return Load** / Under Maintenance / Inactive. See §7.15 and §7.16. | 🔁 Both | Owner | MS-OWN-02, MS-OWN-10 | API-FLT-05 | Vehicle status machine (HLD-Web 9.3) driven by events; manual only for Maintenance/Inactive. |
| FR-16 | C | Maintenance log and service reminders. | 🔁 Both | Owner | MS-OWN-02 | API-FLT-07 | Maintenance log with next-due reminder (Phase 3). |
| FR-17 | S | Integration with third-party GPS/telematics devices installed in vehicles. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-04) | API-TRK-08 | Telematics device pings mapped via T-telematics_devices; same pipeline as app pings. |

#### 16.4 PRS §7.4 · Shipment Booking (Goods Owner)

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-18 | M | Goods Owners can create a shipment with: pickup address, drop address(es), pickup date/time, goods type, weight, dimensions, quantity, and special handling (fragile, perishable, hazardous). | 🔁 Both | Customer | MS-CUS-01, MS-CUS-04 | API-REQ-01 | Booking request on a listing (or a posted load); fields listed in M08. |
| FR-19 | M | Addresses can be picked on a map (pin drop), by search (autocomplete) or from saved addresses. | 🔁 Both | Customer, Owner | MS-COM-04, MS-CUS-04, MS-OWN-04 | API-USR-03 | Map pin, Places autocomplete (backend proxy) or saved address. |
| FR-20 | S | Support for **multiple pickups and multiple drops** in a single trip (multi-stop). | 🔁 Both | Customer | MS-CUS-04 | API-REQ-01 | Multi-stop via T-shipment_stops (Phase 2); one geofence per stop. |
| FR-21 | M | The system suggests a suitable vehicle type based on goods weight and volume. | 🔁 Both | Customer | MS-CUS-04 | API-REQ-09 | Suggest the smallest vehicle category whose capacity covers weight and volume. |
| FR-22 | M | Show an estimated price, distance and travel time before confirmation. | 🔁 Both | Customer | MS-CUS-04 | API-REQ-09 | Price, distance and time from Maps + fare rules, shown before submit. |
| FR-23 | M / S / C | Booking types: Instant (now), Scheduled (future date) and Recurring (daily/weekly). | 🔁 Both | Customer | MS-CUS-04 | API-REQ-01 | INSTANT and SCHEDULED in MVP; RECURRING via JOB-22 (Phase 3). |
| FR-24 | S | Upload goods photos, invoice or e-way bill at booking. | 🔁 Both | Customer | MS-CUS-04 | API-FILE-01, API-DOC-03 | Goods photos, invoice or e-way bill uploaded via pre-signed URL and linked to the request. |
| FR-25 | M | Add consignee (receiver) name and phone for the drop location. | 🔁 Both | Customer | MS-CUS-04 | API-REQ-01 | Consignee name + phone (used for delivery OTP N-13 and tracking link N-14). |
| FR-26 | M | Cancel or modify a booking before pickup, following the cancellation policy and charges. | 🔁 Both | Customer | MS-CUS-08 | API-TRP-24, API-CNL-01, API-CNL-02 | Modify before PICKED_UP (owner re-accepts if price/route changes); cancel through the policy engine. |
| FR-27 | C | Optional goods insurance at booking. | 🔁 Both | Customer | MS-CUS-04 | API-CLM-05 | Insurance quote at booking (see also FR-198). |

#### 16.5 PRS §7.5 · Pricing & Quotes

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-28 | M | Admin-configurable pricing: base fare + per km + per kg + waiting charges + toll + loading/unloading. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-12) | API-PRC-06 | Fare = base + per km + per kg + waiting + toll + loading; per lane and vehicle type. |
| FR-29 | S | Option for transporters to **bid / quote** on a shipment (marketplace mode). | 🔁 Both | Customer, Owner | MS-OWN-09, MS-CUS-05 | API-LOAD-02, API-LOAD-03, API-LOAD-04 | A quote is the owner's acceptance at that price; customer accepts → shipment created. |
| FR-30 | C | Coupons, discounts and corporate contract rates. | 🔁 Both | Customer | MS-COM-10 | API-PAY-11 | Coupon / contract discount applied before tax. |
| FR-31 | M | Show taxes (GST/VAT) separately on the price breakdown. | 🔁 Both | Customer | MS-CUS-04, MS-CUS-09 | API-REQ-09, API-PAY-07 | Taxes shown as separate lines in the quote and invoice. |

#### 16.6 PRS §7.6 · Dispatch & Vehicle Assignment

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-32 | M | **Suggest** the nearest available verified vehicles that match the vehicle type and material. The vehicle is assigned **only after the Vehicle Owner accepts** (see FR-110, FR-124). | 🔁 Both | Customer | MS-CUS-02, MS-CUS-06 | API-LST-06 | Suggest matching verified vehicles; assignment happens only after the owner accepts. |
| FR-33 | M | Transporters can manually accept or reject a booking and assign a driver/vehicle. | 🔁 Both | Owner | MS-OWN-07, MS-OWN-11 | API-REQ-04, API-REQ-05, API-TRP-03 | Owner accepts/rejects and assigns driver and vehicle. |
| FR-34 | M | Drivers receive a trip request and can accept or reject it within a configurable time (e.g., 60 sec). | 📱 App | Driver | MS-DRV-02 | API-TRP-04, API-TRP-23 | Driver acknowledges within CFG-04 (60 s) via N-31; JOB-20 timeout → owner reassigns. |
| FR-35 | M | If no one accepts, re-assign automatically and notify admin. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-07) | API-TRP-26 | No acceptance or driver no-show → alternatives offered to customer + admin alert (JOB-21); never auto-assigned. |
| FR-36 | M | Goods Owners can see the assigned driver's name, photo, phone (masked call), vehicle number and rating. | 🔁 Both | Customer | MS-CUS-08 | API-TRP-02, API-COM-01 | Driver card: name, photo, masked call, vehicle number, rating. |

#### 16.7 PRS §7.7 · Pickup of Goods

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-37 | M | The driver app gives turn-by-turn navigation to the pickup location. | 📱 App | Driver | MS-DRV-04 | API-TRP-05 | Hand-off to Google/Apple Maps turn-by-turn navigation (A3). |
| FR-38 | M | The driver marks **"Arrived at Pickup"**. The system checks this with a geofence (e.g., within 200 m). | 📱 App | Driver | MS-DRV-05 | API-TRP-06 | Client and server geofence check (CFG-06, 200 m); starts the waiting timer. |
| FR-39 | M | The pickup is confirmed with an **OTP/QR code** shared by the Goods Owner. | 🔁 Both | Customer, Driver | MS-CUS-08, MS-DRV-06 | API-TRP-15, API-TRP-07 | Pickup OTP/QR shown to the customer, entered/scanned by the driver; 3 wrong tries → locked + admin alert. |
| FR-40 | M | The driver captures goods photos, item count and a loading confirmation at pickup. | 📱 App | Driver | MS-DRV-06 | API-TRP-08, API-FILE-01 | At least 1 goods photo (camera only, GPS/time watermark), item count, loading confirmation. |
| FR-41 | S | Record waiting time at pickup. Charges apply after the free waiting period. | 📱 App | Driver | MS-DRV-05 | API-TRP-06 | Waiting minutes from arrival to pickup confirmation; charged after free time (CFG-08, CP-5). |
| FR-42 | M | The driver can report pickup issues: goods not ready, wrong address, goods mismatch or overweight. | 📱 App | Driver | MS-DRV-05 | API-TRP-09 | Issue types: goods not ready, wrong address, goods mismatch, overweight. |

#### 16.8 PRS §7.8 · Live Vehicle Tracking (Core Feature)

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-43 | M | Show the vehicle's live location on a map to the Goods Owner, Transporter and Admin. | 🔁 Both | Customer, Owner | MS-CUS-08, MS-OWN-10 | API-TRK-02, API-TRK-05 | Live map over STOMP topic; 15 s polling fallback. |
| FR-44 | M | The location updates every **10–30 seconds** while on trip. The interval is configurable. | 📱 App | Driver | MS-DRV-07 | API-TRK-01, API-TRP-05 | Adaptive 10–30 s interval (CFG-05); batched upload. |
| FR-45 | M | Show the planned route, the route actually travelled (breadcrumb trail) and the remaining distance. | 🔁 Both | Customer | MS-CUS-08 | API-TRK-02, API-TRK-03 | Planned polyline + travelled breadcrumb + remaining distance. |
| FR-46 | M | Show a **live ETA** that is recalculated based on traffic. | 🔁 Both | Customer | MS-CUS-08 | API-TRK-02 | ETA from Directions API with traffic; refreshed every 2 min or on deviation. |
| FR-47 | M | Share a **secure tracking link** with the consignee or others. No login needed, and the link expires after delivery. | 🔁 Both | Customer, Owner | MS-CUS-08 | API-TRP-14, API-TRK-07 | 128-bit token link, no login, expires on delivery (CFG-25). |
| FR-48 | M | Show the trip timeline: Booked → Assigned → Arrived at Pickup → Picked Up → In Transit → Arrived at Drop → Delivered. | 🔁 Both | Customer, Owner | MS-CUS-08, MS-OWN-11 | API-TRP-16 | Timeline built from T-trip_events. |
| FR-49 | M | **Offline handling**: the driver app stores GPS points when there is no network and uploads them when back online. | 📱 App | Driver | MS-DRV-07, MS-DRV-19 | API-TRK-01 | Offline buffer L-location_buffer (48 h); server accepts late points in time order. |
| FR-50 | S | Fallback tracking via a vehicle GPS device or the driver's SIM location if the app is closed. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-02) | API-TRK-08 | Fallback to telematics/SIM location when no app ping for 5 min. |
| FR-51 | M | **Geofence alerts** on entry to and exit from pickup/drop zones. | 🔁 Both | Customer | MS-CUS-08 | API-TRK-05 | Geofence enter/exit (EVT-31) → N-08 / N-15. |
| FR-52 | S | Alerts for **route deviation**, **long stoppage** (e.g., > 30 min), **over-speeding** and **GPS signal lost**. | 🔁 Both | Customer, Owner | MS-CUS-08, MS-OWN-11 | API-TRK-05 | Deviation, long stop, overspeed, GPS lost rules (CFG-07) → N-15. |
| FR-53 | M | The Transporter/Admin sees a **fleet map** of all vehicles with status colours. | 🔁 Both | Owner | MS-OWN-10 | API-TRK-04 | Fleet positions with status colours; STOMP /topic/fleet/{ownerId}. |
| FR-54 | S | Trip history replay (playback of the route) for completed trips. | 🔁 Both | Customer, Owner | MS-CUS-08, MS-OWN-11 | API-TRK-03 | Down-sampled route replay for completed trips. |
| FR-55 | C | Temperature/humidity tracking for refrigerated vehicles using IoT sensors. | ➖ Web/Server | — | — (see HLD-Web: WS-OWN-12) | API-TRK-09 | IoT sensor ingest + threshold alerts (Phase 3). |

#### 16.9 PRS §7.9 · Drop / Delivery of Goods

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-56 | M | The driver marks **"Arrived at Drop"**. This is checked by geofence. | 📱 App | Driver | MS-DRV-11 | API-TRP-10 | Geofence-checked arrival at the drop point. |
| FR-57 | M | Delivery is confirmed with an **OTP given to the consignee**. | 📱 App | Driver | MS-DRV-12 | API-TRP-11, API-TRP-20 | Delivery OTP sent to consignee (N-13) and shown on the public page; 3 wrong tries → locked. |
| FR-58 | M | Capture **Proof of Delivery (POD)**: receiver name, signature, photo of delivered goods, timestamp and GPS location. | 📱 App | Driver | MS-DRV-12 | API-TRP-12, API-FILE-01 | POD: receiver name, signature, photos, timestamp, GPS. |
| FR-59 | S | Support **partial delivery** and **rejected/returned goods** with a reason. | 📱 App | Driver | MS-DRV-12 | API-TRP-12 | delivered_qty / returned_qty + reason; optional return leg. |
| FR-60 | S | Collect Cash on Delivery (COD) or freight-to-pay, if applicable. | 📱 App | Driver | MS-DRV-12 | API-PAY-06 | Cash / to-pay recorded by the driver and reconciled to the owner. |
| FR-61 | M | The POD is automatically shared with the Goods Owner by app, email and download (PDF). | 🔁 Both | Customer | MS-CUS-10 | API-DOC-01, API-DOC-02 | POD PDF generated on EVT-20 and sent via app and email (N-17). |
| FR-62 | M | Report delivery issues: receiver not available, address not found, damaged goods. | 📱 App | Driver | MS-DRV-11 | API-TRP-09 | Delivery issues: receiver not available, address not found, damaged goods. |

#### 16.10 PRS §7.10 · Notifications & Communication

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-63 | M | Push, SMS and email notifications on each status change: booked, driver assigned, arrived, picked up, delayed, arriving soon, delivered. | 🔁 Both | Customer, Owner, Driver | MS-COM-06 | API-NOT-01, API-USR-05 | Event → notification type → channels (HLD-Web 14); in-app inbox. |
| FR-64 | S | WhatsApp notifications with the tracking link. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-23) | — | WhatsApp templates carrying the tracking link (N-08, N-14). |
| FR-65 | S | **Masked calling** and in-app chat between Goods Owner and Driver, so real numbers are not shared. | 🔁 Both | Customer, Owner, Driver | MS-COM-11 | API-COM-01, API-COM-02 | Masked virtual number + in-trip chat. |
| FR-66 | S | Users can set notification preferences. | 🔁 Both | Customer, Owner, Driver | MS-COM-04 | API-USR-04 | Non-critical types can be muted; critical types always sent. |
| FR-67 | S | SOS / emergency button in the Driver App that alerts admin with the location. | 📱 App | Driver | MS-DRV-09 | API-TRP-18 | SOS → control-tower alarm + emergency-contact SMS; SMS fallback when offline. |

#### 16.11 PRS §7.11 · Payments, Invoicing & Settlement

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-68 | M | Payment methods: UPI, card, net banking, wallet, cash, and credit (for business accounts). | 🔁 Both | Customer | MS-COM-10, MS-CUS-09 | API-PAY-01, API-PAY-02, API-PAY-03 | Razorpay order → checkout → verify + webhook (webhook is the source of truth). |
| FR-69 | M / S | Payment timing: pay at booking, at delivery, or monthly billing for corporate accounts. | 🔁 Both | Customer | MS-CUS-09 | API-PAY-01, API-BIZ-04 | Advance at acceptance, balance at delivery, or monthly credit for business accounts. |
| FR-70 | M | Auto-generate a tax-compliant invoice (PDF) after delivery. | 🔁 Both | Customer | MS-CUS-09 | API-PAY-07 | GST invoice PDF after delivery with financial-year numbering. |
| FR-71 | M | Transporter/Driver earnings dashboard and payout settlement (weekly/daily). | 🔁 Both | Owner, Driver | MS-OWN-12, MS-DRV-15 | API-PAY-08, API-PAY-12 | Earnings dashboard; JOB-10 payouts daily/weekly. |
| FR-72 | M | Refunds for cancellations as per policy. | 🔁 Both | Customer | MS-CUS-09 | API-PAY-10, API-CNL-02 | Refund to the original payment method per the cancellation split. |
| FR-73 | M | Platform commission is configurable by admin. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-12) | API-ADM-03 | Commission % configuration (CFG-14). |

#### 16.12 PRS §7.12 · Ratings, Feedback & Support

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-74 | M | Goods Owners rate the driver and service (1–5★ + comments) after delivery. | 🔁 Both | Customer | MS-COM-12 | API-RAT-01 | Rating after DELIVERED, once per party, editable for 24 h. |
| FR-75 | S | Drivers rate the Goods Owner. | 📱 App | Driver | MS-DRV-18 | API-RAT-01 | Driver rates the customer (feeds the customer reliability score). |
| FR-76 | M | Raise a support ticket or dispute (damage, delay, overcharge, missing goods) with photo attachments. | 🔁 Both | Customer, Owner, Driver | MS-COM-07 | API-SUP-01, API-FILE-01 | Tickets and disputes with photo attachments. |
| FR-77 | S | Track ticket status and SLA. Escalate to admin if the SLA is breached. | 🔁 Both | Customer, Owner, Driver | MS-COM-07 | API-SUP-01, API-SUP-03 | SLA per priority (CFG-26); JOB-12 escalation. |
| FR-78 | S | FAQ / help centre inside the app. | 🔁 Both | Customer, Owner, Driver | MS-COM-07 | API-SUP-02 | FAQ per language. |

#### 16.13 PRS §7.13 · Admin Portal

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-79 | M | Dashboard: active trips, vehicles online, deliveries today, delays, revenue. | 🔁 Both | Owner | MS-OWN-01 | API-ADM-01 | Admin KPIs on web; owner dashboard summary in app. |
| FR-80 | M | Manage users, transporters, drivers and vehicles (approve, block, edit). | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-03, WS-ADM-04) | API-ADM-05 | User and vehicle management (approve, block, edit), audited. |
| FR-81 | M | Configure pricing, vehicle types, goods categories, cancellation rules and serviceable cities. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-13, WS-ADM-15) | API-ADM-03, API-ADM-04 | Configuration and master data per scope. |
| FR-82 | M | Live **control tower** map of all trips with alert panel. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-02) | API-ADM-02, API-TRK-05 | Control-tower map + prioritized alert panel. |
| FR-83 | M | Manually assign or re-assign trips. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-07) | API-TRP-26 | Admin manual assign / re-offer (audited). |
| FR-84 | M | Role-based access control (Super Admin, Ops, Finance, Support). | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-21) | API-ADM-06, API-AUTH-07 | Permission-based RBAC; admin MFA. |
| FR-85 | M | Audit log of all admin actions. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-22) | API-ADM-07 | Append-only audit log with before/after JSON. |

#### 16.14 PRS §7.14 · Reports & Analytics

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-86 | M | Goods Owners: shipment history, spend report, on-time delivery %. Exportable to Excel/PDF. | 🔁 Both | Customer | MS-CUS-07, MS-CUS-13 | API-RPT-01, API-RPT-04 | Full reports + export on web; summary in app. |
| FR-87 | S | Transporters: trips, earnings, vehicle utilization, driver performance, fuel/distance reports. | 🔁 Both | Owner | MS-OWN-19 | API-RPT-02 | Owner reports (full on web, summary in app). |
| FR-88 | S | Admin: revenue, commission, cancellations, delays, city-wise demand heatmap. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-18) | API-RPT-03 | Admin analytics including city demand heatmap. |
| FR-89 | C | Scheduled email reports (daily/weekly). | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-18, WS-CUS-13) | API-RPT-05 | JOB-13 scheduled email reports. |

#### 16.15 PRS §7.15 · Core Purpose 1: Vehicle Availability Listing (Vehicle Ready for Transport)

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-90 | M | A Vehicle Owner can create a **Vehicle Availability Listing** for any of their verified vehicles that is ready for transport. | 🔁 Both | Owner | MS-OWN-04 | API-LST-01 | One listing per verified vehicle. |
| FR-91 | M | The listing shows **vehicle details** pulled from the vehicle profile: vehicle type, number (partly masked to the public), capacity, body type and photos. | 🔁 Both | Customer, Owner | MS-OWN-04, MS-CUS-03 | API-LST-07 | Vehicle details copied from profile; number masked in public view. |
| FR-92 | M | The owner selects one or more **types of material** the vehicle can carry from an admin-managed list (e.g., Cement, Steel, Grains, FMCG, Furniture, Electronics, Textiles, Liquids/Tanker, Perishables/Cold chain, Hazardous) and can add notes. | 🔁 Both | Owner | MS-OWN-04 | API-LST-01, API-MST-01 | At least one MATERIAL_TYPE (T-listing_materials). |
| FR-93 | M | The owner enters the **quantity of material** the vehicle can carry: weight (kg/tons), volume (cubic ft/m³), or number of packages/pallets. | 🔁 Both | Owner | MS-OWN-04 | API-LST-01 | Quantity in kg / m³ / packages, not above vehicle capacity. |
| FR-94 | M / S | The owner chooses **Full Truck Load (FTL)** or **Part Truck Load (PTL)**. For PTL, the remaining capacity is tracked and reduced automatically as bookings are accepted. | 🔁 Both | Owner | MS-OWN-04 | API-LST-01 | FTL or PTL; PTL remaining capacity reduced on each accept. |
| FR-95 | M | The owner enters **price details**, using one pricing model: per trip (fixed), per ton, per km or per package. | 🔁 Both | Owner | MS-OWN-04 | API-LST-01 | Price model PER_TRIP / PER_TON / PER_KM / PER_PACKAGE. |
| FR-96 | M / S | The price can be marked **Fixed** or **Negotiable**. For negotiable prices, goods owners can send a counter-offer. | 🔁 Both | Customer, Owner | MS-OWN-04, MS-OWN-07, MS-CUS-04 | API-LST-01, API-REQ-08 | Negotiable flag; counter-offers max 3 rounds, 30 min each (JOB-27). |
| FR-97 | M | The price can include or exclude loading/unloading, tolls and taxes. This is shown clearly to the goods owner. | 🔁 Both | Customer, Owner | MS-OWN-04, MS-CUS-03 | API-LST-01, API-LST-07 | Inclusion flags shown in the price breakdown. |
| FR-98 | M | The owner sets the **available-from location** (current city/area, picked on a map), **available date & time**, and an optional **available-until** time. | 🔁 Both | Owner | MS-OWN-04 | API-LST-01 | available_location (map / GPS), available_from / available_until. |
| FR-99 | M | The owner can set **preferred destination(s)/routes** (e.g., "Hyderabad → Bengaluru / Chennai") or "Any destination". | 🔁 Both | Owner | MS-OWN-04 | API-LST-01 | T-listing_routes or any_destination flag. |
| FR-100 | M | The owner can assign a **driver** to the listing now or later, before pickup. | 🔁 Both | Owner | MS-OWN-04 | API-LST-08, API-TRP-03 | Driver assigned now or later (before pickup). |
| FR-101 | M | The owner can **edit, pause, re-activate or delete** a listing. A listing with an accepted booking cannot be deleted. | 🔁 Both | Owner | MS-OWN-05 | API-LST-03, API-LST-04 | Edit, pause, activate, delete; delete blocked with an accepted booking. |
| FR-102 | S | The owner can list **multiple vehicles at once** (bulk listing) from the fleet page. | ➖ Web/Server | — | — (see HLD-Web: WS-OWN-07) | API-LST-05 | Bulk listing (web only, W17). |
| FR-103 | M | Listings **expire automatically** after the available-until time, and the owner is notified to renew. | 🔁 Both | Owner | MS-OWN-05 | API-LST-09 | JOB-04 expiry + N-12 renew prompt. |
| FR-104 | M | Only **KYC-verified owners and vehicles with valid documents** can publish listings (see FR-11). | 🔁 Both | Owner | MS-OWN-04 | API-LST-01, API-KYC-02 | Publish gate: verified owner + vehicle with valid documents. |
| FR-105 | M | Goods Owners can **search listings** by pickup location (radius), destination, date, material type, quantity required, vehicle type, FTL/PTL and price range. | 🔁 Both | Customer | MS-CUS-02 | API-LST-06 | PostGIS ST_DWithin + filters. |
| FR-106 | M | Results are shown as a **list and a map view**, sortable by price, distance to pickup, rating and available time. | 🔁 Both | Customer | MS-CUS-02 | API-LST-06 | List and map views; sort by price, distance, rating, available time. |
| FR-107 | M | The listing detail page shows the vehicle, owner rating, materials accepted, capacity, price breakdown and availability. | 🔁 Both | Customer | MS-CUS-03 | API-LST-07, API-RAT-02 | Detail page with owner rating, materials, capacity, price breakdown, availability. |
| FR-108 | M | The Goods Owner sends a **Booking Request** with pickup address, drop address, material type, quantity, preferred pickup time and an optional counter-offer price. | 🔁 Both | Customer | MS-CUS-04 | API-REQ-01 | Request fields as listed in M08. |
| FR-109 | M | The system **blocks requests that don't fit the listing**: material type not accepted, quantity above remaining capacity, or date outside the availability window. | 🔁 Both | Customer | MS-CUS-04 | API-REQ-09, API-REQ-01 | Fit check on material, capacity and window (ERR-REQ-NOT_FIT_MATERIAL / _CAPACITY / _DATE). |
| FR-110 | M | The **Vehicle Owner responds** to each booking request with one of three options: **Accept**, **Reject** or **Will Be Back Soon**. "Will Be Back Soon" must be followed by Accept or Reject **within 30 minutes**. The full rules are in §7.16 E (FR-135 – FR-144). Counter-offer is optional, depending on §21 Q4. | 🔁 Both | Owner | MS-OWN-06, MS-OWN-07 | API-REQ-04, API-REQ-05, API-REQ-06 | Three owner options; Will Be Back Soon → decide within 30 min. |
| FR-111 | M | On acceptance, a **Shipment/Trip** is created automatically and continues through the normal pickup → tracking → delivery flow (§7.7–§7.9). | 🔁 Both | Customer, Owner | MS-OWN-11, MS-CUS-08 | API-REQ-04 | Accept creates Shipment + Trip + escrow PENDING in one transaction. |
| FR-112 | S | Goods Owners can also **post a Load Requirement** (material, quantity, from, to, date, budget). Matching vehicle owners are notified and can send a quote. | 🔁 Both | Customer, Owner | MS-CUS-05, MS-OWN-09 | API-LOAD-01, API-LOAD-02 | Load requirement; matching owners notified (N-21). |
| FR-113 | C | Goods Owners can save searches and get alerts when a matching vehicle is listed. | 🔁 Both | Customer | MS-CUS-02 | API-LST-10 | Saved search; JOB-16 alert N-20 (Phase 3). |

#### 16.16 PRS §7.16 · Core Purpose 2: Return Load / Next Pickup from Destination (Backhaul)

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-114 | M | When a trip is marked **Delivered** (POD captured), the system automatically prompts the **Vehicle Owner (and driver)**: *"Your vehicle is free at <Destination>. Make it available for the next pickup?"* | 🔁 Both | Owner, Driver | MS-OWN-08, MS-DRV-16 | API-TRP-13 | On EVT-20 → N-10 prompt with Yes / No / Later. |
| FR-115 | M | The owner chooses **Yes, list for return load**, **No, returning empty / going offline**, or **Decide later**. | 🔁 Both | Owner, Driver | MS-OWN-08, MS-DRV-16 | API-TRP-13 | Answer YES / NO / LATER stored on the trip. |
| FR-116 | M | If **Yes**, a new **Return Load Listing** is created and pre-filled with: the vehicle, **available location = the delivery (destination) location**, available time = now (editable), **material types, capacity and price copied from the previous listing**. | 🔁 Both | Owner | MS-OWN-08 | API-TRP-13, API-LST-01 | RETURN_LOAD listing pre-filled from the source trip. |
| FR-117 | M | Before publishing, the owner can **edit** the material type, quantity, price, preferred direction (e.g., "back towards origin city" or "any"), maximum pickup radius (e.g., 25 km from destination) and how long the vehicle can wait. | 🔁 Both | Owner | MS-OWN-08 | API-LST-03 | Edit material, quantity, price, direction, radius (CFG-16), wait-until before publishing. |
| FR-118 | S | The owner can turn on **"Auto-list for return load"** in settings, so the vehicle is re-listed automatically after every delivery. The owner still approves every pickup request. | 🔁 Both | Owner | MS-OWN-18 | API-USR-02 | Auto-list setting stored in T-owner_settings. |
| FR-119 | S | Owners can **pre-announce** a return load before delivery, e.g., "Arriving at Chennai at 6 PM, available for loads to Hyderabad". The listing becomes visible when the trip's ETA is within a set time (e.g., 6 h). | 🔁 Both | Owner | MS-OWN-08, MS-OWN-11 | API-LST-01 | Pre-announce; JOB-26 makes it visible when ETA ≤ 6 h (CFG-17). |
| FR-120 | M | Customers near the destination see the vehicle in search results as **"Return Load – Available Now / Arriving Soon"** with a distinct badge. | 🔁 Both | Customer | MS-CUS-02 | API-LST-06 | Return Load badge: Available Now / Arriving Soon. |
| FR-121 | M | A customer sends a **Pickup Request**: pickup address (near the destination), the customer's drop location, material, quantity, time and an optional offered price. | 🔁 Both | Customer | MS-CUS-04 | API-REQ-01 | request_type = RETURN_PICKUP on a RETURN_LOAD listing. |
| FR-122 | M | The system **auto-matches** open Load Requirements (FR-112) and new pickup requests to the return-load vehicle, by distance to pickup, direction of travel, material type, capacity and time. It then **suggests the best matches** to the owner. | 🔁 Both | Owner | MS-OWN-09 | API-LOAD-02 | Matching engine score (distance, direction, time, price). |
| FR-123 | S | Matched loads that go towards the owner's preferred direction or home base are shown with a higher "match score". | 🔁 Both | Owner | MS-OWN-09 | API-LOAD-02 | 30% weight for direction towards preferred route / home base. |
| FR-124 | M | The **Vehicle Owner decides** on every return-load pickup request: **Accept**, **Reject** (with an optional reason) or **Will Be Back Soon** (must decide within 30 min, see §7.16 E). **No pickup is ever assigned without the owner's acceptance.** | 🔁 Both | Owner | MS-OWN-07 | API-REQ-04, API-REQ-05, API-REQ-06 | Same decision flow as Purpose 1; never assigned without Accept. |
| FR-125 | M | Each request shows the owner: pickup distance from the vehicle's current location, the customer's drop location, total trip distance, material, quantity, offered price, estimated earnings, and the customer's rating. | 🔁 Both | Owner | MS-OWN-07 | API-REQ-02 | Card shows pickup distance from the vehicle's current location, drop, km, material, qty, price, earnings, rating. |
| FR-126 | M | The owner can receive **multiple requests** for the same vehicle. Accepting one **auto-declines the others** for FTL; for PTL, it reduces the remaining capacity. | 🔁 Both | Owner | MS-OWN-06 | API-REQ-04 | FTL accept auto-declines others (row lock); PTL reduces remaining capacity. |
| FR-127 | M | If the owner doesn't respond within the response window, or doesn't Accept/Reject within 30 min after "Will Be Back Soon", the request **expires**. The customer is notified and shown other vehicles. | 🔁 Both | Customer | MS-CUS-06 | API-REQ-02 | JOB-03 / JOB-02 expiry → N-05 + alternative vehicles. |
| FR-128 | M | On acceptance, a **new Trip** is created: **Pickup at the destination area → the customer's location**. It follows the full pickup OTP → live tracking → delivery OTP + POD flow. | 🔁 Both | Customer, Owner | MS-OWN-11, MS-CUS-08 | API-REQ-04 | New Shipment/Trip from the destination area to the customer's location. |
| FR-129 | M | If there are no accepted requests before the listing's wait-until time, the listing expires. The owner is notified and can extend it or mark the vehicle as returning empty. | 🔁 Both | Owner | MS-OWN-05, MS-OWN-08 | API-LST-09 | Wait-until passed → N-12 with extend / return empty. |
| FR-130 | M | **Chained trips**: after the return trip is delivered, the same prompt (FR-114) appears again, so the vehicle can keep moving with loads. | 🔁 Both | Owner | MS-OWN-08 | API-TRP-13 | Every delivery re-triggers the prompt (chained trips). |
| FR-131 | S | Reports show **return-load utilization**: % of trips with a return load, empty km saved and extra earnings. | 🔁 Both | Owner | MS-OWN-19 | API-RPT-02 | Return-load utilization, empty km saved, extra earnings. |
| FR-132 | M | The Vehicle Owner gets an instant push, SMS or WhatsApp notification for every new booking request or pickup request, with one-tap **Accept / Reject / Will Be Back Soon**. | 🔁 Both | Owner | MS-OWN-06 | API-NOT-03, API-USR-05 | N-01 actionable push + WhatsApp/SMS + browser push. |
| FR-133 | M | The Goods Owner/Customer is notified when a request is accepted, rejected, put on hold ("Will Be Back Soon") or expired. | 🔁 Both | Customer | MS-CUS-06 | API-NOT-01 | N-02 / N-03 / N-04 / N-05 to the customer. |
| FR-134 | S | The Vehicle Owner is reminded to list the vehicle for a return load if they haven't responded to the post-delivery prompt within 30 min. | 🔁 Both | Owner | MS-OWN-08 | — | JOB-05 reminder N-11 after 30 min (CFG-18). |

#### 16.17 PRS §7.16 · E. Owner Response Options: Accept / Reject / Will Be Back Soon (applies to Purposes 1 & 2)

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-135 | M | Every booking request (Purpose 1) and return-load pickup request (Purpose 2) shows the owner three buttons: **Accept**, **Reject** and **Will Be Back Soon**. | 🔁 Both | Owner | MS-OWN-07 | API-REQ-04, API-REQ-05, API-REQ-06 | Accept / Reject / Will Be Back Soon on every request (both purposes). |
| FR-136 | M | When the owner taps **Will Be Back Soon**, the request status changes to **On Hold** and a **30-minute countdown** starts. | 🔁 Both | Owner | MS-OWN-07 | API-REQ-06 | Status ON_HOLD; hold_expires_at = now + CFG-02 (30 min). |
| FR-137 | M | While a request is On Hold, the owner sees only **Accept** and **Reject**. "Will Be Back Soon" can be used **only once per request** and **cannot be extended**. | 🔁 Both | Owner | MS-OWN-07 | API-REQ-06 | hold_used once (ERR-REQ-HOLD_USED); only Accept/Reject while on hold. |
| FR-138 | M | The customer sees *"The vehicle owner will respond within 30 minutes"* with a **live countdown**. During this time, the customer can **cancel the request** or browse other vehicles. | 🔁 Both | Customer | MS-CUS-06 | API-REQ-02, API-REQ-07, API-TRK-05 | Customer countdown from holdExpiresAt + server clock offset; customer may cancel. |
| FR-139 | M | The owner gets **reminders** at **15 minutes** and **5 minutes** before the hold ends (push, plus SMS/WhatsApp). | 🔁 Both | Owner | MS-OWN-06 | — | JOB-01 reminders at +15 / +25 min → N-09 push + SMS/WhatsApp. |
| FR-140 | M | If the owner does **not Accept or Reject within 30 minutes**, the request is **automatically Expired**. It is **never auto-accepted**. The customer is notified and shown other matching vehicles. | 🔁 Both | Customer | MS-CUS-06 | API-REQ-02 | JOB-02 → EXPIRED (never auto-accept) → N-05. |
| FR-141 | M | While a request is On Hold, the vehicle **stays listed** and can receive other requests. If the owner accepts another request that uses the full capacity (FTL), all requests on hold for that vehicle are **auto-declined**, and those customers are notified. | 🔁 Both | Owner | MS-OWN-06 | API-REQ-04 | Listing stays ACTIVE during hold; an FTL accept auto-declines on-hold requests. |
| FR-142 | S | On **Reject**, the owner can pick an optional reason: Price too low, Route not preferred, Material not suitable, Vehicle/driver not available, or Other. | 🔁 Both | Owner | MS-OWN-07 | API-REQ-05 | Reject reason enum (HLD-Web 9.12). |
| FR-143 | S | Admin can configure the hold duration (**default 30 min**) and the reminder times. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-13) | API-ADM-03 | CFG-02 / CFG-03 configurable by admin. |
| FR-144 | S | Reports show each owner's **average response time**, the % of requests put on hold, and the % of holds that expired. Owners who often let holds expire can get a lower ranking in search results. | 🔁 Both | Owner | MS-OWN-19 | API-RPT-02 | Average response time, % on hold, % holds expired; feeds reliability score. |

#### 16.18 PRS §7.17 · Cancellation & No-Show Policy

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-145 | M | The system applies the cancellation rules above **automatically**, using the request/trip status and timestamps. | 🔁 Both | Customer, Owner | MS-CUS-08, MS-OWN-11 | API-CNL-02 | Policy engine applies CP-1 to CP-9 automatically. |
| FR-146 | M | Before confirming a cancellation, the app clearly shows the **charge or penalty that will apply**. | 🔁 Both | Customer, Owner | MS-CUS-08, MS-OWN-11 | API-CNL-01 | The same engine produces the preview and the final charge. |
| FR-147 | M | Users must choose a **cancellation reason** (list + "Other"). | 🔁 Both | Customer, Owner | MS-CUS-08, MS-OWN-11 | API-CNL-02, API-MST-01 | Mandatory CANCEL_REASON from master data. |
| FR-148 | M | Driver arrival at pickup is **verified by geofence** (FR-38) before a customer no-show (CP-5) can be claimed. | ➖ Web/Server | — | — (backend only) | API-CNL-02, API-TRP-06 | CP-5 needs geofence arrival proof (ERR-CNL-NO_GEOFENCE_PROOF). |
| FR-149 | M | If an owner cancels after accepting, the platform **re-offers the load** to other matching vehicles and notifies the customer. | 🔁 Both | Customer | MS-CUS-06 | API-LST-06 | Owner cancels after accepting → alternatives offered to the customer. |
| FR-150 | M | Admin can configure grace periods, waiting time, percentages, minimums and penalties **per city / vehicle type**. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-14) | API-ADM-10 | Versioned policy per city and vehicle type. |
| FR-151 | S | Repeated cancellations (e.g., 3 in 7 days) trigger warnings, then a temporary suspension (see §7.19). | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-17) | API-TRS-06 | CFG-22 repeat-cancellation warning then suspension (N-28). |
| FR-152 | S | Users can **dispute** a cancellation charge with evidence. Admin can waive it. | 🔁 Both | Customer, Owner | MS-OWN-16 | API-CNL-03, API-CNL-04 | Dispute with evidence; admin can waive. |

#### 16.19 PRS §7.18 · Escrow / Advance Payment

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-153 | M | When the owner **accepts** a request, the customer is asked to **pay an advance** (configurable: 0%, 20%, 50% or 100% of the fare) within a time limit (e.g., 30 min). If they don't pay, the booking is released. | 🔁 Both | Customer | MS-CUS-09, MS-CUS-06 | API-PAY-01 | Advance % (CFG-10) within CFG-11, else booking released (JOB-06). |
| FR-154 | M | The payment is held in **escrow** (a nodal/escrow account with the payment gateway). It is **not** paid to the owner straight away. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-08) | API-PAY-03 | Razorpay Route on-hold transfer; double-entry escrow ledger. |
| FR-155 | M | Escrow is **released to the owner** automatically after a successful delivery (delivery OTP + POD), minus the platform commission. | 🔁 Both | Owner | MS-OWN-12 | API-PAY-04 | JOB-07 releases after the claim window, minus commission. |
| FR-156 | M | The remaining balance (if the advance < 100%) is collected at delivery: online, cash or "to-pay" by the consignee. | 🔁 Both | Customer, Driver | MS-CUS-09, MS-DRV-12 | API-PAY-01, API-PAY-06 | Balance paid online, or cash/to-pay recorded at delivery. |
| FR-157 | M | If a cancellation happens, the escrow is **split automatically** according to the cancellation rules (§7.17), and refunds go back to the original payment method. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-08) | API-CNL-02 | Escrow split taken from the policy-engine result; refunds via M14. |
| FR-158 | M | If a **dispute or damage claim** is raised within the claim window (e.g., 48 h), the escrow is **frozen** until the claim is resolved. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-08) | API-CLM-01, API-PAY-13 | Escrow frozen when a claim/dispute is raised inside the window. |
| FR-159 | S | Owners can request a **trip advance for the driver** (fuel/toll) from the escrow, up to a configurable % (e.g., 30%), once the pickup OTP is verified. | 🔁 Both | Owner | MS-OWN-12 | API-PAY-05 | Up to CFG-13 % after PICKED_UP. |
| FR-160 | M | Both parties can see the escrow status: Pending, Held, Partially released, Released, Refunded, Frozen. | 🔁 Both | Customer, Owner | MS-CUS-09, MS-OWN-12 | API-PAY-04 | Escrow status visible to both parties. |

#### 16.20 PRS §7.19 · Trust & Safety

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-161 | M | **Verified badges**: "KYC Verified", "Documents Valid", "Top Rated", "Reliable Owner". These are shown on listings and profiles. | 🔁 Both | Customer, Owner | MS-CUS-03, MS-OWN-15 | API-TRS-01 | Badges computed by JOB-09. |
| FR-162 | M | **Owner Reliability Score (0–100)**, calculated from: request response rate, expired holds, cancellations after acceptance, on-time pickup %, on-time delivery %, damage claims and average rating. | 🔁 Both | Owner | MS-OWN-15 | API-TRS-02 | Owner score formula (M19 rule 2). |
| FR-163 | S | **Customer Reliability Score**, calculated from: cancellations, no-shows, payment delays, disputes and rating. Owners can see it before accepting a request. | 🔁 Both | Owner | MS-OWN-07 | API-TRS-02, API-TRS-01 | Customer score band shown to the owner before accepting. |
| FR-164 | S | Search results rank by match, then reliability score. Low-score users get warnings, then reduced visibility, then suspension. | 🔁 Both | Customer | MS-CUS-02 | API-LST-06 | Ranking: match → featured → score; low scores get warnings / reduced visibility. |
| FR-165 | M | **Fraud checks**: duplicate accounts (same phone/ID/bank), the same vehicle number on multiple owner accounts, unrealistic prices, fake GPS (mock-location detection), and listings for vehicles with expired documents. | 🔁 Both | Driver | MS-DRV-07 | API-TRS-05, API-TRK-01 | Duplicate, price, mock-GPS and expired-document rules; app sends isMock + integrity token. |
| FR-166 | S | **Listing moderation**: new owners' first listings and flagged listings go to an admin review queue. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-06) | API-TRS-04 | First listing and flagged listings → PENDING_REVIEW. |
| FR-167 | M | Users can **report** a user or listing (fake, unsafe, abusive, overcharging). Admin investigates within the SLA. | 🔁 Both | Customer, Owner, Driver | MS-COM-09 | API-TRS-03 | Report creates a ticket with SLA. |
| FR-168 | M | Admin can **warn, suspend or permanently block** users and vehicles, with an audit log and a reason shown to the user. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-03, WS-ADM-17) | API-TRS-06 | WARN / SUSPEND / BLOCK with reason + audit; N-28. |
| FR-169 | C | **Driver identity check**: the driver takes a selfie before starting each trip, which is matched with their KYC photo. | 📱 App | Driver | MS-DRV-03 | API-TRP-22 | Selfie liveness + face match against KYC photo (Phase 3). |
| FR-170 | M | **Restricted goods list** (e.g., illegal items; hazardous goods without a permit). The customer must declare the goods are not restricted when booking. | 🔁 Both | Customer | MS-CUS-04 | API-MST-01, API-REQ-01 | Restricted-goods list + mandatory declaration (ERR-REQ-RESTRICTED_GOODS). |

#### 16.21 PRS §7.20 · Smart Price Suggestion & Demand Heatmap

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-171 | S | When an owner creates a listing or return-load listing, the system shows a **suggested price range** (low / fair / high) based on route distance, vehicle type, material, weight, fuel cost, tolls, season and recent accepted prices on that route. | 🔁 Both | Owner | MS-OWN-04 | API-PRC-01 | P25 / P50 / P75 of lane history; fallback to fare rules. |
| FR-172 | S | When a customer sends a request, the system shows the **typical price** for that route, so customers can tell whether a price is fair. | 🔁 Both | Customer | MS-CUS-04 | API-PRC-02 | Typical (P50) price shown to the customer. |
| FR-173 | S | The system shows a **demand heatmap** to owners: areas/cities with many open loads in the next 24–72 h, so they can plan their return loads. | 🔁 Both | Owner | MS-OWN-14 | API-PRC-03 | JOB-14 H3 heatmap every 15 min. |
| FR-174 | S | **Return-load suggestions**: before delivery (based on ETA), the system suggests "X open loads near <Destination> going towards <Home city>". | 🔁 Both | Owner | MS-OWN-09 | API-PRC-04 | Suggestions for trips with ETA under 6 h. |
| FR-175 | C | **Price alerts**: owners get notified when demand on their preferred routes is high. | 🔁 Both | Owner | MS-OWN-14 | API-PRC-05 | JOB-15 price alerts → N-21 (Phase 3). |
| FR-176 | S | Admin can view and adjust pricing rules, surge factors and minimum/maximum price limits per route. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-12) | API-PRC-06 | Surge and min/max per lane (CFG-28). |
| FR-177 | M | Price suggestions are **advisory only**. Owners always set their own final price. | 🔁 Both | Owner | MS-OWN-04 | API-PRC-01 | Advisory only; the owner's price is never changed automatically. |

#### 16.22 PRS §7.21 · Breakdown / Accident / Emergency Handling During a Trip

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-178 | M | The driver can report an incident from the Driver App: **Breakdown**, **Accident**, **Tyre puncture**, **Police/RTO check**, **Road blocked**, **Theft/Robbery**, **Medical emergency**. The report includes photos and the GPS location. | 📱 App | Driver | MS-DRV-08 | API-TRP-17 | Incident types with photos + GPS; queued when offline. |
| FR-179 | M | On an incident, the trip status changes to **"On Hold – Incident"**, and the customer, owner and admin are notified immediately with the updated ETA. | 🔁 Both | Customer, Owner | MS-CUS-08, MS-OWN-11 | API-TRP-17 | Trip → ON_HOLD_INCIDENT; N-16 with updated ETA. |
| FR-180 | S | **SOS** (FR-67) also shares the live location with emergency contacts and the admin control tower. | 📱 App | Driver | MS-DRV-09 | API-TRP-18 | SOS shares live location with emergency contacts + control tower. |
| FR-181 | S | For long delays (e.g., more than 4 h) or vehicle failure, the owner or admin can arrange a **replacement vehicle (transshipment)**. The goods are handed over with photos + OTP, and **the same shipment continues** with the new vehicle and driver. | 🔁 Both | Owner, Driver | MS-OWN-11, MS-DRV-10 | API-TRP-19 | Replacement vehicle; handover OTP/QR + photos; same shipment continues. |
| FR-182 | S | Tracking continues seamlessly after transshipment. The customer sees both vehicle segments on the route history. | 🔁 Both | Customer | MS-CUS-08 | API-TRK-03 | History query joins all legs of the shipment. |
| FR-183 | C | Show a list of **nearby help points** (mechanics, tyre shops, hospitals, police stations) on the driver's map. | 📱 App | Driver | MS-DRV-17 | API-TRP-21 | Places search for nearby help points (Phase 3). |
| FR-184 | M | Every incident is logged with a time, location, evidence and resolution, and feeds into claims (§7.23) and reports. | ➖ Web/Server | — | — (see HLD-Web: WS-OWN-12, WS-ADM-07) | API-TRP-25 | Incident log with resolution; linked into claim evidence. |
| FR-185 | S | The extra cost of the replacement vehicle is handled by the policy: owner's responsibility for vehicle failure, shared or insured for accidents. | ➖ Web/Server | — | — (see HLD-Web: WS-OWN-12, WS-ADM-07) | API-TRP-25 | cost_bearer per policy (owner pays for vehicle failure). |

#### 16.23 PRS §7.22 · Digital Transport Documents

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-186 | M | Auto-generate a **digital Lorry Receipt (LR / Bilty / Consignment Note)** when pickup is confirmed. It includes consignor, consignee, vehicle, driver, goods, quantity, weight, freight, and terms. | 🔁 Both | Customer, Owner | MS-CUS-10, MS-OWN-11 | API-DOC-01 | LR generated on EVT-19 (pickup confirmed). |
| FR-187 | S | **E-way bill**: auto-generate or attach an e-way bill (via the government API or GSP) when the goods value is above the legal limit, and update the vehicle number on transshipment. | ➖ Web/Server | — | — (see HLD-Web: WS-CUS-10, WS-OWN-12) | API-DOC-03 | GSP e-way bill generate/attach; Part-B update on transshipment. |
| FR-188 | S | **Weighbridge slip upload** at pickup (and optionally drop). The system compares it with the declared weight. | 📱 App | Driver | MS-DRV-06 | API-TRP-08, API-FILE-01 | Weighbridge slip photo + weight compared with declared (±10%). |
| FR-189 | M | **Overload check**: warn or block if the declared or weighbridge weight is above the vehicle's registered capacity. | 🔁 Both | Customer, Driver | MS-CUS-04, MS-DRV-06 | API-REQ-09, API-TRP-08 | Overload warning/block (ERR-REQ-OVERLOAD). |
| FR-190 | M | Store all trip documents in one place: LR, e-way bill, invoice, POD, weighbridge slip and photos. They can be downloaded as a single PDF pack. | 🔁 Both | Customer, Owner | MS-CUS-10, MS-OWN-11 | API-DOC-01, API-DOC-02 | All trip documents + merged PDF pack. |
| FR-191 | S | **Driver document wallet**: the driver can show the RC, insurance, permit, licence, LR and e-way bill digitally at checkpoints. | 📱 App | Driver | MS-DRV-14 | API-DOC-04 | Wallet cached for offline use at trip start. |
| FR-192 | C | Documents carry a **QR code** to check they are genuine (scan → verification page). | ➖ Web/Server | — | — (see HLD-Web: WS-PUB-02) | API-DOC-05 | QR → /verify/{code} validity page. |

#### 16.24 PRS §7.23 · Goods Damage / Loss Claims & Insurance

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-193 | M | The consignee can record **"Delivered with remarks"** (damaged / short / wet / tampered) with photos at the time of POD. | 📱 App | Driver | MS-DRV-12 | API-TRP-12 | Delivered-with-remarks + photos captured at POD. |
| FR-194 | M | The customer can raise a **claim** within the claim window (e.g., 48 h after delivery). Claim types: Damage, Shortage, Loss, Delay penalty. | 🔁 Both | Customer | MS-CUS-11 | API-CLM-01 | Allowed within the claim window CFG-12 (48 h). |
| FR-195 | M | Claim workflow: **Raised → Under Review → Owner Response → Decision (Approved / Partially Approved / Rejected) → Settled / Closed**. | 🔁 Both | Customer, Owner | MS-CUS-11, MS-OWN-16 | API-CLM-02, API-CLM-03, API-CLM-04 | Claim workflow (HLD-Web 9.7). |
| FR-196 | M | The system collects evidence automatically: pickup photos, POD photos, remarks, incident logs, GPS route, stoppages and temperature (if any). | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-11) | API-CLM-02 | Auto-evidence: photos, POD, incidents, route, stoppages, sensors. |
| FR-197 | M | The escrow is frozen while a claim is open (FR-158). The approved amount is paid from the escrow or the owner's payout, or by the insurer. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-11) | API-CLM-04, API-PAY-13 | Escrow frozen; settlement order: escrow → payouts → insurer. |
| FR-198 | S | **Optional goods insurance** at booking through an insurance partner. The premium is shown at booking, and the policy certificate is attached to the trip documents. | 🔁 Both | Customer | MS-CUS-04 | API-CLM-05 | Insurance premium at booking; certificate added to documents. |
| FR-199 | S | Insured claims are sent to the insurer with all the evidence. Status updates are shown to the customer. | 🔁 Both | Customer | MS-CUS-11 | API-CLM-02 | Insurer adapter + status updates (N-26). |
| FR-200 | S | Claim SLA: first response within 24 h, decision within 7 days (configurable). It escalates to a senior admin if breached. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-11) | — | JOB-11 SLA escalation (CFG-20). |

#### 16.25 PRS §7.24 · Owner Expenses & Driver Advances

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-201 | S | Owners and drivers can log **trip expenses**: fuel, toll, loading/unloading labour, parking, repairs, food/allowance, police/RTO fines. Each expense can have a receipt photo. | 🔁 Both | Owner, Driver | MS-OWN-13, MS-DRV-13 | API-EXP-01, API-FILE-01 | Expense with receipt photo; driver entries need owner approval. |
| FR-202 | C | **FASTag integration**: toll charges are fetched automatically for the vehicle and linked to the trip. | 🔁 Both | Owner | MS-OWN-13 | API-EXP-05 | JOB-17 FASTag sync (Phase 3). |
| FR-203 | S | **Driver advance**: the owner gives a cash/UPI advance to the driver per trip, and the driver settles it against expenses at trip end. | 🔁 Both | Owner, Driver | MS-OWN-13, MS-DRV-13 | API-EXP-02 | Advance given → spent → settled. |
| FR-204 | S | **Trip profit report**: freight earned − commission − expenses = **net profit per trip**, also per vehicle and per month. | 🔁 Both | Owner | MS-OWN-19 | API-EXP-03 | Profit per trip, vehicle and month. |
| FR-205 | C | **Fuel efficiency report**: km per litre per vehicle, using fuel entries and GPS distance. | ➖ Web/Server | — | — (see HLD-Web: WS-OWN-15) | API-EXP-03 | km per litre from GPS distance and fuel entries. |
| FR-206 | C | **Driver payments**: salary or per-trip payment, advances and deductions, with a driver statement. | ➖ Web/Server | — | — (see HLD-Web: WS-OWN-14) | API-EXP-06 | Driver salary / per-trip statements. |
| FR-207 | C | Expenses can be exported to Excel or an accounting tool (e.g., Tally). | ➖ Web/Server | — | — (see HLD-Web: WS-OWN-15) | API-EXP-04 | XLSX and Tally XML export. |

#### 16.26 PRS §7.25 · Business (Corporate) Customer Features

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-208 | S | Company account with **multiple users and roles**: Admin, Booker, Approver, Finance and Viewer. | ➖ Web/Server | — | — (see HLD-Web: WS-BIZ-01) | API-BIZ-01 | BIZ_ADMIN / BOOKER / APPROVER / FINANCE / VIEWER roles. |
| FR-209 | S | **Booking approval workflow**: bookings above a set amount need an approver's sign-off before the request is sent to owners. | 🔁 Both | Customer | MS-CUS-12 | API-BIZ-02 | Approval rule → PENDING_APPROVAL → N-22 (Approve/Reject also in app). |
| FR-210 | S | **Contract rates**: preferred owners and fixed rates per lane (route) for a contract period. | ➖ Web/Server | — | — (see HLD-Web: WS-BIZ-03) | API-BIZ-03 | Contract lanes and preferred owners shown first in search. |
| FR-211 | S | **Monthly credit billing** with a credit limit, a consolidated invoice and a payment due date (extends FR-69). | ➖ Web/Server | — | — (see HLD-Web: WS-BIZ-04) | API-BIZ-04 | Credit limit; JOB-24 monthly statements. |
| FR-212 | C | **Bulk booking** via Excel upload. | ➖ Web/Server | — | — (see HLD-Web: WS-BIZ-05) | API-BIZ-05 | Excel bulk booking (async job). |
| FR-213 | C | **API / ERP integration**: REST APIs and webhooks to create bookings, get status and tracking, and download POD and invoices (e.g., SAP, Oracle, Tally). | ➖ Web/Server | — | — (see HLD-Web: WS-BIZ-06) | API-BIZ-06, API-BIZ-09 | Partner API + signed webhooks (HMAC). |
| FR-214 | C | **Cost-centre / branch tagging** on bookings for internal reporting. | ➖ Web/Server | — | — (see HLD-Web: WS-BIZ-07) | API-BIZ-07 | Cost-centre tags on bookings. |
| FR-215 | S | Business dashboard: spend, on-time %, damage rate, top owners and lane-wise costs. | 🔁 Both | Customer | MS-CUS-13 | API-BIZ-08 | Business dashboard (summary in app). |

#### 16.27 PRS §7.26 · Platform Monetization Features (see §15 Revenue Model)

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| FR-216 | M | Admin can configure the **commission %** per vehicle type, route type and listing type. Return-load trips can have a lower commission. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-12) | API-ADM-03 | Commission matrix; lower % for return loads. |
| FR-217 | S | **Owner subscription plans** (e.g., Free / Silver / Gold): more listings, featured placement, lower commission, advanced reports. | 🔁 Both | Owner | MS-OWN-17 | API-MON-01, API-ADM-09 | Plans Free / Silver / Gold; JOB-25 renewal. |
| FR-218 | C | **Featured / boosted listings**: owners pay to show their listing at the top of search for a period. | 🔁 Both | Owner | MS-OWN-05 | API-MON-02 | featured_until boosts ranking (Phase 3). |
| FR-219 | S | **Referral program**: rewards (credit or a commission discount) for referring new owners or customers who complete their first trip. | 🔁 Both | Customer, Owner | MS-OWN-17 | API-MON-03 | Referral reward after the referee's first completed trip. |
| FR-220 | C | **Loyalty points** for customers per completed trip, which can be redeemed as fare discounts. | 🔁 Both | Customer | MS-CUS-09 | API-MON-04 | Loyalty points redeemed via wallet (Phase 3). |
| FR-221 | M | Owners get an invoice from the platform for commission and subscription fees (tax-compliant). | 🔁 Both | Owner | MS-OWN-12 | API-MON-05 | GST invoice for commission and subscription. |

#### 16.28 Legal & Compliance (PRS §17)

| Req | Pri | Requirement (PRS) | App coverage | App(s) | Mobile screens | APIs | Design note |
|-----|-----|-------------------|--------------|--------|----------------|------|-------------|
| LC-01 | M | **Location-tracking consent**: drivers must give explicit consent. Location is tracked **only during active trips** and while "on duty", and a clear indicator shows when tracking is on. | 📱 App | Driver | MS-COM-13, MS-DRV-01 | API-USR-07, API-TRK-06 | Explicit driver consent; tracking only on duty/trip; visible indicator. |
| LC-02 | M | Use background location **only as allowed by the Google Play and Apple App Store policies**, with a clear explanation in the app and the store listing. | 📱 App | Driver | MS-COM-13 | — | Prominent disclosure, foreground service, store declarations (HLD-App 4). |
| LC-03 | M | **Terms & Conditions, Privacy Policy, Cancellation & Refund Policy** and **Restricted Goods Policy** are accepted at sign-up, with versions and timestamps stored. | 🔁 Both | Customer, Owner, Driver | MS-COM-02, MS-COM-08 | API-USR-07, API-ADM-08 | Versioned policy acceptance with timestamp; re-accept on new version (N-33). |
| LC-04 | M | **Account deletion** from inside the app and web (required by app stores). Data is deleted or anonymised, except records that must be kept by law (invoices, tax, trip records). | 🔁 Both | Customer, Owner, Driver | MS-COM-08 | API-USR-06 | Deletion from app and web; 7-day cooling-off; JOB-19 anonymises; legal records kept. |
| LC-05 | M | Comply with data-protection law: **India DPDP Act 2023** (and GDPR if launching in the EU). This covers consent management, data-access/correction requests and breach notification. | 🔁 Both | Customer, Owner, Driver | MS-COM-08 | API-USR-07, API-USR-08 | Consent management, data access/correction (JOB-23 SLA), breach runbook. |
| LC-06 | M | **PII protection**: masked phone numbers, encrypted KYC documents, and role-based access to personal data. Access to KYC documents is logged. | 🔁 Both | Customer, Owner, Driver | MS-COM-11 | API-FILE-02 | Masked phones, KMS-encrypted KYC, audited access; apps hide PII and block screenshots on sensitive screens. |
| LC-07 | M | **Payments compliance**: PCI-DSS via the payment gateway (no card data stored on the platform), and RBI guidelines for escrow/nodal accounts and payouts. | 🔁 Both | Customer, Owner | MS-COM-10 | API-PAY-03 | PCI via Razorpay (no card data stored); RBI escrow/nodal rules. |
| LC-08 | M | **Tax compliance**: GST invoices for freight and commission, TDS where applicable, and e-invoicing if turnover requires it. | 🔁 Both | Customer, Owner | MS-CUS-09, MS-OWN-12 | API-PAY-07, API-MON-05 | GST invoices, TDS, e-invoicing when required. |
| LC-09 | M | **Transport law**: vehicle permits, RC, insurance, PUC and fitness validity are checked (VAHAN). The driver licence class matches the vehicle class (SARATHI). E-way bill rules apply. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-05) | API-KYC-05 | VAHAN / SARATHI checks; DL class must match vehicle class. |
| LC-10 | M | **Data retention policy**: location history for 12 months, financial records for 8 years (or as the law requires), and KYC for as long as the account is active + the legal period. | ➖ Web/Server | — | — (see HLD-Web: WS-ADM-13) | — | JOB-18 retention: location 12 months, financial records 8 years. |
| LC-11 | M | **Grievance officer** contact details published in the app (as required by Indian IT Rules), with a complaint SLA. | 🔁 Both | Customer, Owner, Driver | MS-COM-07 | API-ADM-08 | Grievance officer details from content pages. |
| LC-12 | S | **Accessibility & language**: important legal texts are available in the supported regional languages. | 🔁 Both | Customer, Owner, Driver | MS-COM-08 | API-ADM-08 | Legal texts available in every supported language. |

#### 16.29 Non-Functional Requirements (PRS §9)

| NFR | Category | Requirement (PRS) | App design |
|-----|----------|-------------------|------|
| NFR-01 | Performance | API response ≤ 500 ms (p95); map/location refresh ≤ 2 sec after the update is received. | Live marker over WebSocket, cached-first screens, skeleton loading (HLD-App 12). |
| NFR-02 | Scalability | Support 10,000 concurrent active trips at launch and scale horizontally to 100,000+. | Batched pings reduce server load (HLD-App 7). |
| NFR-03 | Availability | 99.9% uptime for tracking and booking services. | Retry with backoff and offline queue tolerate outages (HLD-App 8). |
| NFR-04 | Security | HTTPS/TLS 1.2+, encryption at rest, OWASP Top 10 compliance, JWT/OAuth2 authentication, rate limiting. | Device security (HLD-App 11): pinning, secure storage, obfuscation. |
| NFR-05 | Privacy | Driver location is shared only during an active trip. Phone numbers are masked. Comply with data-protection law (e.g., DPDP Act / GDPR). | Tracking only on duty/trip; masked numbers; FLAG_SECURE on sensitive screens. |
| NFR-06 | Battery & Data | The Driver App uses optimized background location (adaptive frequency) and stays under 5% battery drain per hour. | Adaptive GPS, motion pause, batching (HLD-App 7) to stay under 5% per hour. |
| NFR-07 | Offline | The Driver App works with poor network: it queues status updates, POD and GPS points, and syncs later. | Offline sync engine (HLD-App 8). |
| NFR-08 | Usability | Simple UI for drivers with large buttons, regional languages and voice prompts. The booking flow is ≤ 5 steps. | Driver theme with 64 dp buttons, voice prompts, regional languages (F29). |
| NFR-09 | Accessibility | Web portal follows WCAG 2.1 AA. | Semantics labels, 200% text scale (best effort for apps). |
| NFR-10 | Compatibility | Android 8+, iOS 14+, latest 2 versions of Chrome/Edge/Safari/Firefox. | Android 8+ (API 26), iOS 14+. |
| NFR-11 | Data Retention | Trip and location history kept for 12 months (configurable). POD and invoices kept as per tax law. | Local buffers purged per HLD-App 10. |
| NFR-12 | Observability | Centralized logging, monitoring, alerting and crash reporting. | Crashlytics, Firebase Performance and Analytics (HLD-App 13). |
| NFR-13 | Backup & DR | Daily backups. RPO ≤ 15 min, RTO ≤ 1 hour. | Server is the source of truth; local queue survives app restarts. |
| NFR-14 | Localization | Multiple currencies, time zones, distance units (km/miles) and languages. | Locale formatting and ARB languages (HLD-App 2.4). |

#### 16.30 Channel Features (PRS §6: A = app only, W = web only, C = common)

| ID | Feature (PRS) | App coverage | Mobile screens | Note |
|----|---------------|--------------|----------------|------|
| A1 | Share live GPS location in the background during a trip (adaptive frequency, battery-optimized) | 📱 App | MS-DRV-07 | Background GPS engine (F24, HLD-App 7); server ingest API-TRK-01. |
| A2 | Offline buffering of GPS points, status updates and POD; auto-sync when back online | 📱 App | MS-DRV-19 | Offline buffering and sync (F28, HLD-App 8). |
| A3 | Turn-by-turn navigation to pickup and drop | 📱 App | MS-DRV-04 | Navigation hand-off to Google/Apple Maps. |
| A4 | Arrived at Pickup / Arrived at Drop with geofence validation | 📱 App | MS-DRV-05, MS-DRV-11 | Client geofence check, server re-check (API-TRP-06 / API-TRP-10). |
| A5 | Enter pickup OTP + capture goods photos, item count, loading confirmation | 📱 App | MS-DRV-06 | Pickup OTP/QR + goods photos, count, loading confirmation. |
| A6 | Capture the weighbridge slip photo | 📱 App | MS-DRV-06 | Weighbridge slip photo. |
| A7 | Delivery OTP + POD: signature on screen, photos, receiver name, remarks (damaged/short) | 📱 App | MS-DRV-12 | Delivery OTP + POD with signature, photos, remarks. |
| A8 | Incident reporting (breakdown, accident, puncture, theft…) with photos + location | 📱 App | MS-DRV-08 | Incident reporting with photos + location. |
| A9 | SOS / emergency button | 📱 App | MS-DRV-09 | SOS with SMS fallback when offline. |
| A10 | Goods handover during transshipment (OTP + photos) | 📱 App | MS-DRV-10 | Handover QR/OTP + photos during transshipment. |
| A11 | Driver selfie check before starting a trip | 📱 App | MS-DRV-03 | Selfie liveness check before trip start. |
| A12 | Driver document wallet: show RC, licence, LR and e-way bill at checkpoints | 📱 App | MS-DRV-14 | Document wallet cached offline. |
| A13 | Expense entry with receipt photo (fuel, toll, labour) and settling driver advances | 📱 App | MS-DRV-13, MS-OWN-13 | Expense entry with receipt photo; settlement of driver advance. |
| A14 | Mock-location / fake-GPS detection | 📱 App | MS-DRV-07 | App flags mock locations; server fraud rule raises alerts in WS-ADM-17. |
| A15 | Actionable push notifications: Accept / Reject / Will Be Back Soon straight from the notification | 📱 App | MS-OWN-06, MS-OWN-07 | Actionable push with Accept / Reject / Will Be Back Soon (web equivalent is the inbox, C10). |
| A16 | Return-Load prompt right after delivery ("Available for next pickup at <Destination>?") | 📱 App | MS-OWN-08, MS-DRV-16 | Return-load prompt right after delivery (web equivalent WS-OWN-10). |
| A17 | Hold-countdown reminders (15 min / 5 min left) as push alerts | 📱 App | MS-OWN-06 | Hold-countdown reminder pushes at 15 and 5 minutes left. |
| A18 | Show pickup OTP / QR to the driver at handover | 📱 App | MS-CUS-08 | Pickup OTP/QR shown big for the driver to scan (web also displays it on WS-CUS-08). |
| A19 | Masked calling (tap to call driver/owner/customer) | 📱 App | MS-COM-11 | Masked calling via phone dialler. |
| A20 | Biometric login (fingerprint / face) and stay-logged-in | 📱 App | MS-COM-03 | Biometric login / app lock. |
| A21 | Voice prompts & large-button driver UI in regional languages | 📱 App | MS-DRV-01, MS-DRV-05, MS-DRV-06, MS-DRV-12 | Voice prompts and large-button driver UI in regional languages. |
| A22 | Driver "On Duty / Off Duty" switch (controls location tracking) | 📱 App | MS-DRV-01 | On Duty / Off Duty switch controls tracking. |
| W1 | Admin dashboard & control tower: live map of all trips + alert panel | ➖ Web/Server | — (see HLD-Web: WS-ADM-02) | Admin control tower. |
| W2 | User, owner, driver and vehicle management: approve, warn, suspend, block | ➖ Web/Server | — (see HLD-Web: WS-ADM-03, WS-ADM-04) | User, owner, driver and vehicle management. |
| W3 | KYC review & listing moderation queue | ➖ Web/Server | — (see HLD-Web: WS-ADM-05, WS-ADM-06) | KYC review and listing moderation queues. |
| W4 | Configuration: pricing rules, commission, cancellation policy, hold duration, reminder times, vehicle types, material list, cities, restricted goods | ➖ Web/Server | — (see HLD-Web: WS-ADM-12, WS-ADM-13, WS-ADM-14, WS-ADM-15) | Configuration of pricing, commission, policy, timers and master data. |
| W5 | Subscription plans & featured-listing setup | ➖ Web/Server | — (see HLD-Web: WS-ADM-16) | Subscription plans and featured-listing setup. |
| W6 | Fraud alerts & investigation | ➖ Web/Server | — (see HLD-Web: WS-ADM-17) | Fraud alerts and investigation. |
| W7 | Claims & disputes decision, escrow freeze/release override, cancellation waiver | ➖ Web/Server | — (see HLD-Web: WS-ADM-08, WS-ADM-10, WS-ADM-11) | Claims/disputes decisions, escrow overrides, cancellation waivers. |
| W8 | Payout processing & payment reconciliation | ➖ Web/Server | — (see HLD-Web: WS-ADM-08, WS-ADM-09) | Payout processing and reconciliation. |
| W9 | Roles & permissions, audit log | ➖ Web/Server | — (see HLD-Web: WS-ADM-21, WS-ADM-22) | Roles, permissions and audit log. |
| W10 | Content management: FAQ, T&C, privacy policy versions, grievance officer details | ➖ Web/Server | — (see HLD-Web: WS-ADM-20) | Content management (FAQ, policies, grievance officer). |
| W11 | Manual assign / re-offer trips, transshipment arranged by admin | ➖ Web/Server | — (see HLD-Web: WS-ADM-07) | Manual assign / re-offer; admin-arranged transshipment. |
| W12 | Company users & roles (Admin, Booker, Approver, Finance, Viewer) | ➖ Web/Server | — (see HLD-Web: WS-BIZ-01) | Company users and roles. |
| W13 | Approval-workflow rules & contract rates per route | ➖ Web/Server | — (see HLD-Web: WS-BIZ-02, WS-BIZ-03) | Approval rules and contract rates (one-tap approve is also in the app, C29). |
| W14 | Bulk booking via Excel upload | ➖ Web/Server | — (see HLD-Web: WS-BIZ-05) | Bulk booking via Excel upload. |
| W15 | API keys, webhooks, ERP integration setup | ➖ Web/Server | — (see HLD-Web: WS-BIZ-06) | API keys, webhooks, ERP integration. |
| W16 | Monthly credit billing, consolidated invoices, cost-centre reports | ➖ Web/Server | — (see HLD-Web: WS-BIZ-04, WS-BIZ-07) | Credit billing, consolidated invoices, cost centres. |
| W17 | Bulk vehicle listing and bulk vehicle/driver upload | ➖ Web/Server | — (see HLD-Web: WS-OWN-03, WS-OWN-07) | Bulk vehicle/driver upload and bulk listing. |
| W18 | Advanced reports & analytics (multi-filter, charts, lane-wise costs, fuel efficiency, profit per vehicle) + Excel/PDF/Tally export + scheduled email reports | ➖ Web/Server | — (see HLD-Web: WS-ADM-18, WS-OWN-15, WS-CUS-13) | Advanced reports, exports and schedules (apps show summaries only). |
| W19 | Public tracking page for the consignee (no login, link expires after delivery) | ➖ Web/Server | — (see HLD-Web: WS-PUB-01) | Public tracking page for the consignee (no app needed). |
| W20 | Trip document pack download (LR + e-way bill + invoice + POD as one PDF) for many trips at once | ➖ Web/Server | — (see HLD-Web: WS-CUS-10) | Bulk trip-document download. |
| C1 | Registration & login (mobile OTP), forgot password, logout from all devices | 🔁 Both | MS-COM-02, MS-COM-03 | Registration and OTP login (+ biometric in app). |
| C2 | Profile, saved addresses, language selection | 🔁 Both | MS-COM-04 | Profile, addresses, language. |
| C3 | KYC & vehicle document upload | 🔁 Both | MS-COM-05 | KYC upload (camera in app, file on web). |
| C4 | Document expiry reminders | 🔁 Both | MS-COM-05, MS-COM-06 | Document expiry reminders. |
| C5 | Add / edit vehicles and drivers | 🔁 Both | MS-OWN-02, MS-OWN-03 | Vehicles and drivers (bulk is web only). |
| C6 | Create / edit / pause a Vehicle Availability Listing (material, quantity, price, location, date, routes) | 🔁 Both | MS-OWN-04, MS-OWN-05 | Vehicle availability listing. |
| C7 | Return-Load listing: edit material, quantity, price, direction before publishing; auto-list setting | 🔁 Both | MS-OWN-08 | Return-load listing edit and auto-list. |
| C8 | Search vehicle listings (list + map), filters, sort | 🔁 Both | MS-CUS-02, MS-CUS-03 | Search listings (list + map). |
| C9 | Send booking / pickup request, post a Load Requirement | 🔁 Both | MS-CUS-04, MS-CUS-05 | Booking/pickup request and load posting. |
| C10 | Requests inbox: Accept / Reject / Will Be Back Soon with the 30-min countdown | 🔁 Both | MS-OWN-06, MS-OWN-07 | Requests inbox with Accept / Reject / Will Be Back Soon and 30-min countdown. |
| C11 | Request status (Requested / On Hold countdown / Accepted / Rejected / Expired), cancel request | 🔁 Both | MS-CUS-06 | Request status with countdown; cancel. |
| C12 | Cancellation with charge preview and reason | 🔁 Both | MS-CUS-08, MS-OWN-11 | Cancellation with charge preview and reason. |
| C13 | Live tracking of the vehicle on a map, ETA, trip timeline, route history | 🔁 Both | MS-CUS-08, MS-OWN-10 | Live tracking (single trip / fleet). |
| C14 | Share tracking link (SMS / WhatsApp / copy link) | 🔁 Both | MS-CUS-08 | Share tracking link. |
| C15 | Alerts: delay, route deviation, long stop, incident | 🔁 Both | MS-COM-06 | Delay, deviation, long-stop and incident alerts. |
| C16 | Payments & escrow: pay the advance, see escrow status, pay the balance, refunds | 🔁 Both | MS-CUS-09, MS-COM-10 | Payments and escrow. |
| C17 | Earnings, escrow release & payouts view | 🔁 Both | MS-OWN-12 | Earnings, escrow release and payouts. |
| C18 | Trip documents: view & download LR, e-way bill, invoice, POD | 🔁 Both | MS-CUS-10, MS-OWN-11 | Trip documents. |
| C19 | Smart price suggestion & demand heatmap | 🔁 Both | MS-OWN-04, MS-OWN-14 | Price suggestion and demand heatmap. |
| C20 | Ratings & reviews | 🔁 Both | MS-COM-12, MS-DRV-18 | Ratings and reviews. |
| C21 | Raise and track a damage claim / dispute with evidence | 🔁 Both | MS-CUS-11, MS-OWN-16 | Claims and disputes. |
| C22 | Support tickets, FAQ / help centre, in-app chat | 🔁 Both | MS-COM-07, MS-COM-11 | Support tickets, FAQ, chat. |
| C23 | Notification centre & preferences | 🔁 Both | MS-COM-06, MS-COM-04 | Notification centre and preferences. |
| C24 | Reliability score & verified badges (own score; badges on listings) | 🔁 Both | MS-OWN-15, MS-CUS-03 | Reliability score and badges. |
| C25 | Report a user / listing | 🔁 Both | MS-COM-09 | Report a user / listing. |
| C26 | Basic dashboard (today's requests, active trips, spend/earnings summary) | 🔁 Both | MS-OWN-01, MS-CUS-13 | Basic dashboard. |
| C27 | Goods insurance purchase at booking | 🔁 Both | MS-CUS-04 | Goods insurance at booking. |
| C28 | Subscription purchase, referral & loyalty | 🔁 Both | MS-OWN-17, MS-CUS-09 | Subscription, referral, loyalty. |
| C29 | Booking approval (approve / reject a booking) | 🔁 Both | MS-CUS-12 | Business booking approval. |
| C30 | Legal: accept T&C/privacy, consent management, delete account | 🔁 Both | MS-COM-08 | Legal: policies, consent, delete account. |

---

## 17. LLD Checklist & Templates

### 17.1 LLD Checklist per Feature

- [ ] Screen list with wireframes (all states: loading, data, empty, error, **offline**, permission denied)
- [ ] Widget tree + reusable widgets from `core_ui`
- [ ] Riverpod providers/notifiers + state classes (freezed) + use cases
- [ ] Repository methods → API IDs (HLD-Web §7) with request/response models and **error-code handling** (HLD-Web §13)
- [ ] Local tables/keys (§10) + migration version
- [ ] Offline behaviour (§8): queue or block? idempotency key? retry?
- [ ] Push types (§9): category, actions, deep link, background handler
- [ ] Permissions (§4) and the user-facing explanation text
- [ ] Analytics events and Crashlytics breadcrumbs
- [ ] i18n keys for every text (ARB) + accessibility labels
- [ ] Tests: unit, widget (golden), integration (Patrol), device-cloud case; linked AC IDs
- [ ] Traceability: every requirement of the feature (§16) is linked to a screen/class/test

### 17.2 Screen Spec Template (copy into the LLD)

```yaml
screen_id: MS-OWN-07
name: Request Detail & Decision
app: owner_app
route: /owner/requests/:requestId
entry_points: [MS-OWN-06 tap card, PN-01 notification tap, PN-02 reminder tap]
state: RequestDetailNotifier (AsyncNotifier<RequestDetailState>)
data: API-REQ-02 GET /requests/{id}  + STOMP /topic/request/{id}
ui:
  - header: customer name, rating, score band, report button (MS-COM-09)
  - info: pickup distance from vehicle, drop, total km, material, qty, offered price, est. earnings
  - countdown: visible when status=ON_HOLD (holdExpiresAt - serverOffset)
  - buttons:
      REQUESTED: [Accept, Reject, Will Be Back Soon (hidden if holdUsed)]
      ON_HOLD:   [Accept, Reject]
      final:     none (show final status chip)
actions:
  accept:  API-REQ-04  → confirm dialog (assign driver now/later) → success: go to MS-OWN-11
  reject:  API-REQ-05  → reason sheet (FR-142)
  hold:    API-REQ-06  → toast "You have 30 minutes to decide"
errors:
  ERR-REQ-INVALID_STATE: refresh + show final status
  ERR-REQ-HOLD_USED: hide hold button
offline: buttons disabled + banner (no queuing for decisions)
analytics: [request_view, request_accept, request_reject, request_hold]
requirements: [FR-124, FR-125, FR-135, FR-136, FR-137, FR-142]
tests: [AC-08]
```

---

*End of HLD-App.*
