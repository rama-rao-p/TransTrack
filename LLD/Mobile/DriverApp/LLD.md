# LLD: Driver Mobile App (Flutter)

## 1. Module Overview

| Item | Detail |
|------|--------|
| App | Driver App |
| Package ID | `in.transtrack.driver` |
| Users | Drivers |
| Main Jobs | Duty on/off, trip assignment, navigation, **pickup OTP + photos**, **background GPS**, **delivery OTP + POD**, incidents, SOS, offline |
| Tech | Flutter, Riverpod, go_router, Dio, google_maps_flutter, stomp_dart_client, firebase_messaging, flutter_local_notifications (full-screen), flutter_background_geolocation (or custom Kotlin/Swift), drift (SQLite), workmanager, flutter_tts, signature, camera, image_picker, flutter_image_compress |

**Special**: Needs "Always" location permission, foreground service, separate native modules for background location.

---

## 2. Screen Catalogue

### 2.1 Shared Screens (same as other apps)
- MS-COM-01: Splash & Language
- MS-COM-02: Login / Register (driver only via owner invite)
- MS-COM-03: Biometric & App Lock
- MS-COM-04: Profile & Settings
- MS-COM-05: KYC Document Capture
- MS-COM-06: Notification Centre
- MS-COM-07: Help & Support
- MS-COM-08: Legal & Privacy
- MS-COM-09: Report User / Listing
- MS-COM-11: Chat & Call
- MS-COM-13: Permissions Onboarding

---

### 2.2 MS-DRV-01: Driver Home
- **Route**: `/driver/home`
- **Main Contents**: **Duty ON/OFF**, current/next trip card, sync indicator, SOS
- **APIs**: API-TRK-06, API-TRP-23
- **Requirements**: A22, LC-01
- **State**: `DriverHomeNotifier` → duty state, trip summary
- **Features**: Large toggle, sync status badge, SOS always visible

### 2.3 MS-DRV-02: Assignment Request
- **Route**: `/driver/assignment/:tripId`
- **Main Contents**: Full-screen, 60s timer, Accept/Decline
- **APIs**: API-TRP-04
- **Requirements**: FR-34
- **State**: `AssignmentNotifier` → countdown timer
- **Push**: PN-08 (full-screen intent, ringing 60s)
- **Features**: Wake lock, high priority notification, vibration

### 2.4 MS-DRV-03: Selfie Check
- **Route**: `/driver/selfie/:tripId`
- **Main Contents**: Front camera, blink liveness
- **APIs**: API-TRP-22
- **Requirements**: FR-169
- **State**: `SelfieNotifier` → face match adapter
- **Features**: Liveness detection (blink), guide overlay

### 2.5 MS-DRV-04: Navigate to Pickup
- **Route**: `/driver/navigate/:tripId`
- **Main Contents**: Map, distance, ETA, "Open navigation"
- **APIs**: API-TRP-05
- **Requirements**: FR-37
- **State**: `NavigationNotifier`
- **Features**: Hand-off to Google Maps/Apple Maps, floating "Back to TransTrack" bubble

### 2.6 MS-DRV-05: At Pickup
- **Route**: `/driver/pickup/:tripId`
- **Main Contents**: "Arrived" (geofence), waiting timer, report issue, call customer
- **APIs**: API-TRP-06, 09, API-COM-01
- **Requirements**: FR-38, FR-41, FR-42
- **State**: `PickupNotifier` → client geofence check, waiting timer
- **Features**: Geofence enables "Arrived" button, issue buttons

### 2.7 MS-DRV-06: Pickup Verification
- **Route**: `/driver/pickup/verify/:tripId`
- **Main Contents**: OTP keypad / QR scan, goods photos, count, weighbridge slip, loading confirm
- **APIs**: API-TRP-07, 08, API-FILE-01
- **Requirements**: FR-39, FR-40, FR-188, FR-189
- **State**: `PickupVerifyNotifier`
- **Features**: 
  - OTP keypad + QR scanner
  - Camera only (no gallery), GPS/time watermark
  - Weighbridge: photo + weight input
  - Overload warning if weight > capacity

### 2.8 MS-DRV-07: In Transit
- **Route**: `/driver/transit/:tripId`
- **Main Contents**: Map, ETA, next stop, GPS/sync status, alerts, SOS
- **APIs**: API-TRK-01 (background)
- **Requirements**: FR-43 – FR-46, FR-52
- **State**: `TransitNotifier` → background location engine
- **Features**: Live marker, ETA, alerts banner, SOS always accessible

### 2.9 MS-DRV-08: Incident Report
- **Route**: `/driver/incident/:tripId`
- **Main Contents**: Type icons, photos, note
- **APIs**: API-TRP-17
- **Requirements**: FR-178
- **State**: `IncidentNotifier` → offline queue
- **Features**: Type icons (breakdown, accident, puncture, etc.), camera + note

### 2.10 MS-DRV-09: SOS
- **Route**: `/driver/sos/:tripId`
- **Main Contents**: Long-press confirm, sending status, SMS fallback
- **APIs**: API-TRP-18
- **Requirements**: FR-67, FR-180
- **State**: `SosNotifier`
- **Features**: 2s long-press, offline SMS to platform SOS number

### 2.11 MS-DRV-10: Transshipment Handover
- **Route**: `/driver/handover/:tripId`
- **Main Contents**: Show/scan handover QR, photos
- **APIs**: API-TRP-19
- **Requirements**: FR-181
- **State**: `HandoverNotifier`
- **Features**: Outgoing driver shows QR, incoming scans + photos

### 2.12 MS-DRV-11: At Drop
- **Route**: `/driver/drop/:tripId`
- **Main Contents**: "Arrived" (geofence), resend OTP, report issue
- **APIs**: API-TRP-10, 20, 09
- **Requirements**: FR-56, FR-62
- **State**: `DropNotifier`

### 2.13 MS-DRV-12: Delivery & POD
- **Route**: `/driver/pod/:tripId`
- **Main Contents**: OTP, receiver, signature, photos, remarks, partial/returned, cash collection
- **APIs**: API-TRP-11, 12, API-PAY-06
- **Requirements**: FR-57 – FR-60, FR-193
- **State**: `PodNotifier`
- **Features**: 
  - Signature pad (full screen, landscape)
  - Remarks: OK / Damaged / Short / Wet / Tampered + photos
  - Partial/returned qty + reason
  - Cash/to-pay entry

### 2.14 MS-DRV-13: Expenses & Advance
- **Route**: `/driver/expenses`
- **Main Contents**: Add expense + receipt, advance balance
- **APIs**: API-EXP-01, 02
- **Requirements**: FR-201, FR-203
- **State**: `DriverExpensesNotifier` → offline queue

### 2.15 MS-DRV-14: Document Wallet
- **Route**: `/driver/wallet`
- **Main Contents**: RC, insurance, permit, DL, LR, e-way bill (offline)
- **APIs**: API-DOC-04
- **Requirements**: FR-191
- **State**: `WalletNotifier` → cached at trip start (L-documents)

### 2.16 MS-DRV-15: Trip History
- **Route**: `/driver/history`
- **Main Contents**: Past trips, earnings (if owner allows)
- **APIs**: API-TRP-01
- **Requirements**: FR-71
- **State**: `HistoryNotifier`

### 2.17 MS-DRV-16: Return-Load Prompt
- **Route**: `/driver/return-load/:tripId`
- **Main Contents**: Yes/No/Later (if owner allows)
- **APIs**: API-TRP-13
- **Requirements**: FR-114
- **State**: `ReturnLoadNotifier`
- **Push**: N-10 (if owner allows driver to answer)

### 2.18 MS-DRV-17: Help Points
- **Route**: `/driver/help-points`
- **Main Contents**: Nearby mechanics, tyre shops, hospitals, police
- **APIs**: API-TRP-21
- **Requirements**: FR-183
- **State**: `HelpPointsNotifier`
- **Features**: Map with place markers, call button

### 2.19 MS-DRV-18: Rate Customer
- **Route**: `/driver/rate/:tripId`
- **Main Contents**: Stars + tags
- **APIs**: API-RAT-01
- **Requirements**: FR-75
- **State**: `DriverRatingNotifier`

### 2.20 MS-DRV-19: Sync Status
- **Route**: `/driver/sync`
- **Main Contents**: Pending items, last sync, retry now
- **APIs**: —
- **Requirements**: FR-49, NFR-07
- **State**: `SyncStatusNotifier` → reads L-sync_queue, L-upload_queue, L-location_buffer

---

## 3. Feature Modules (from HLD-App §5)

### F23: Duty & Trip Assignment
### F24: Location Tracking Engine
### F25: Pickup Flow
### F26: Delivery & POD
### F27: Incidents, SOS & Transshipment
### F28: Offline Sync Engine
### F29: Driver Wallet, Expenses, History & Voice

---

## 4. Background Location Engine (Critical)

### 4.1 Tracking Modes
```
OFF → DUTY_IDLE → TRIP_ACTIVE
```

| Mode | Interval | Sent to Server |
|------|----------|----------------|
| OFF | Nothing | — |
| DUTY_IDLE | 5 min / 500m | Latest only (Phase 2) |
| TRIP_ACTIVE | 10s (>40km/h), 20s (10-40), 30s (<10), paused (stationary >2min) | Batch every 15-30s |

### 4.2 Implementation
- **Android**: Foreground service (`foregroundServiceType="location"`) with persistent notification "Trip in progress – location shared with customer"
- **iOS**: `allowsBackgroundLocationUpdates=true` + significant-change fallback
- **Filtering**: Drop accuracy > 100m; flag `isMock` (FR-165)
- **Batching**: Write to L-location_buffer; flush ≥5 points or 30s + network
- **Offline**: Up to 48h (~17k rows); upload oldest first in batches of 500
- **Battery**: Adaptive interval + motion pause + no wake locks → target <5%/h
- **Watchdog**: WorkManager restarts every 15min if OS kills service

### 4.3 Ping Payload (API-TRK-01)
```json
{
  "tripId": "uuid",
  "deviceId": "drv-android-xxx",
  "points": [{
    "ts": "2026-12-07T10:30:00.123Z",
    "lat": 17.4401,
    "lng": 78.3489,
    "speed": 11.2,
    "heading": 182,
    "accuracy": 8.5,
    "altitude": 540,
    "isMock": false,
    "battery": 64,
    "provider": "fused"
  }]
}
```

---

## 5. Offline Sync Engine (Critical)

### 5.1 Queue Table (L-sync_queue)
| Column | Meaning |
|--------|---------|
| id | Local auto id (order) |
| idempotency_key | UUID created when action taken |
| trip_id | Groups actions per trip (strict order) |
| action | ARRIVED_PICKUP, PICKUP_CONFIRM, ISSUE, ARRIVED_DROP, POD, INCIDENT, EXPENSE, CASH_COLLECTION, RATING |
| api_id | e.g., API-TRP-08 |
| payload_json | Request body (file refs → L-upload_queue) |
| depends_on | Upload ids that must finish first |
| created_at / device_time | When driver did it (sent as clientTime) |
| status | PENDING, IN_FLIGHT, DONE, FAILED_RETRYABLE, FAILED_FINAL |
| attempts / next_attempt_at | Exponential backoff (5s → 15min max) |
| last_error | Problem Details code |

### 5.2 Rules
1. **Order**: Per trip, actions sent strictly in order; failure blocks later actions of same trip
2. **Uploads First**: Photos/signatures uploaded before action that uses them
3. **Offline Actions**: Arrived, photos, count, loading confirm, **POD**, issues, incidents, expenses, cash collection, rating
4. **Needs Network**: Pickup OTP (fallback = signed QR), delivery OTP (fallback = consignee QR), Accept/Reject/Hold (never queued)
5. **Final Failures**: Mark FAILED_FINAL, show in MS-DRV-19, notify owner/support
6. **Triggers**: Connectivity regained, app foreground, WorkManager every 15min, manual "Retry now"

---

## 6. Push Notifications

| Category | Types | Priority | Actions | Deep Link |
|----------|-------|----------|---------|-----------|
| PN-08 `assignment` | N-31 | Full-screen intent, ringing 60s | Accept · Decline | `/driver/assignment/{tripId}` |
| PN-07 `alerts` | N-15, N-16 | High / alarm for SOS | View | `/driver/transit/{tripId}` |
| PN-03 `return-load` | N-10, N-11 | High | Yes · No · Later | `/driver/return-load/{tripId}` |

---

## 7. Voice Prompts (A21, NFR-08)
- `flutter_tts` in driver's language
- Key moments: "You have a new trip", "You have reached the pickup point", "Enter the customer's OTP", "Delivery completed"

---

## 8. Local Storage (Drift + Secure)

| Store | Type | Content | Retention |
|-------|------|---------|-----------|
| L-profile | Drift | User, roles, flags | Until logout |
| L-master | Drift | Master data + version | Refresh daily |
| L-trips | Drift | Active trips snapshot | Until completed + 7 days |
| L-location_buffer | Drift | GPS points not yet sent | Deleted on ACK; max 48h |
| L-sync_queue | Drift | Offline actions | Deleted on DONE after 24h |
| L-upload_queue | Drift | Files waiting to upload | Deleted after upload |
| L-documents | Files + Drift | Cached PDFs, wallet docs | Trip + 30 days |
| L-trip_keys | Secure | Public key / signed codes for offline QR | Until trip ends |
| Secure keys | flutter_secure_storage | refresh_token, device_id, biometric_enabled, DB encryption key | Until logout |

**Note**: Drift database encrypted (SQLCipher) - holds POD signatures, photos, customer name/phone.

---

## 9. Security on Device

| Area | Design |
|------|--------|
| Tokens | Access in memory; refresh in Keychain/Keystore (`first_unlock_this_device`) |
| Biometric Lock | Optional app lock after 5min background |
| Transport | TLS 1.2+, certificate pinning (public key pins + backup) |
| Local Data | SQLCipher for Driver DB; files in app sandbox; cache wiped on logout |
| Device Integrity | Play Integrity / App Attest at login; root/jailbreak → warning + server risk flag |
| Mock Location | Flag mock points (server fraud rule) |
| Code Protection | `--obfuscate --split-debug-info`; no secrets in app |
| PII on Screen | Masked phones; `FLAG_SECURE` on OTP/POD screens |
| Logs | No PII/OTP/token; Crashlytics with PII scrubbing |
| Permissions | Asked only when needed; location only during duty/trip |

---

## 10. Traceability

| Screen | Requirements | Feature |
|--------|--------------|---------|
| MS-DRV-01 | A22, LC-01 | F23 |
| MS-DRV-02 | FR-34 | F23 |
| MS-DRV-03 | FR-169 | F23 |
| MS-DRV-04 | FR-37 | F25 |
| MS-DRV-05 | FR-38, FR-41, FR-42 | F25 |
| MS-DRV-06 | FR-39, FR-40, FR-188, FR-189 | F25 |
| MS-DRV-07 | FR-43 – FR-46, FR-52 | F24 |
| MS-DRV-08 | FR-178 | F27 |
| MS-DRV-09 | FR-67, FR-180 | F27 |
| MS-DRV-10 | FR-181 | F27 |
| MS-DRV-11 | FR-56, FR-62 | F26 |
| MS-DRV-12 | FR-57 – FR-60, FR-193 | F26 |
| MS-DRV-13 | FR-201, FR-203 | F29 |
| MS-DRV-14 | FR-191 | F29 |
| MS-DRV-15 | FR-71 | F29 |
| MS-DRV-16 | FR-114 | F18 |
| MS-DRV-17 | FR-183 | F27 |
| MS-DRV-18 | FR-75 | F29 |
| MS-DRV-19 | FR-49, NFR-07 | F28 |