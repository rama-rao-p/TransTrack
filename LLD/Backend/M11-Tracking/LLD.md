# LLD: M11 Tracking Service Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M11 |
| Module Name | Tracking Service (Separate Spring Boot Service) |
| Purpose | Receive GPS pings, keep latest location, store history, push live updates, calculate ETA, geofence and alerts, fleet map, replay, public link, telematics/IoT |
| Requirements | FR-17, FR-43 – FR-55, FR-182, FR-50, NFR-01, NFR-02, NFR-05, NFR-11 |
| Web Screens | WS-CUS-08, WS-OWN-11, WS-OWN-12, WS-ADM-02, WS-PUB-01 |
| APIs | API-TRK-01 … API-TRK-09 |
| Tables | T-location_pings (Timescale), T-geofences, T-tracking_alerts, T-sensor_readings, T-duty_sessions, T-telematics_devices |
| Events | EVT-30 LocationUpdated (high volume), EVT-31 GeofenceEntered/Exited, EVT-32 TrackingAlertRaised, EVT-33 EtaUpdated |
| Config | CFG-05, CFG-06, CFG-07, CFG-24, CFG-25 |
| Errors | ERR-TRK-NO_CONSENT, ERR-TRK-TRIP_NOT_ACTIVE |

---

## 2. Business Rules

### 2.1 Ingest (API-TRK-01)
- Batch of 1–500 points `{ts, lat, lng, speed, heading, accuracy, isMock, battery}`
- Reject if no consent (LC-01) or trip not active (NFR-05: tracking only on active trip / on duty)
- Drop points with accuracy > 100 m; flag `isMock` (FR-165)
- Old (offline) points accepted in time order (FR-49)
- Only newest updates Redis `veh:{vehicleId}:loc`

### 2.2 Broadcast
- STOMP `/topic/trip/{tripId}/location` (customer, owner, public page)
- `/topic/fleet/{ownerId}` (FR-53)
- `/topic/admin/control-tower` (FR-82)
- Latency target ≤ 2 s (NFR-01)

### 2.3 ETA (FR-46)
- Google Directions with traffic, recalculated every 2 min or on deviation
- Cached per trip

### 2.4 Route (FR-45)
- Planned polyline stored at trip start
- Travelled breadcrumb from pings
- Remaining distance = route from current point

### 2.5 Geofence (FR-51)
- Circles around pickup/drop points (CFG-06) → EVT-31

### 2.6 Alerts (FR-52)
- Route deviation > 1 km from polyline for 5 min
- Stoppage > 30 min outside geofence
- Speed > limit
- No ping for 5 min = GPS lost (CFG-07) → EVT-32 → N-15

### 2.7 Replay (FR-54)
- API-TRK-03 returns down-sampled points (Douglas-Peucker) for completed trip

### 2.8 Public Link (FR-47)
- Opaque random token (128-bit) in T-share_links
- Expires when trip DELIVERED (CFG-25)
- Shows masked driver/vehicle info only

### 2.9 Fallback (FR-50)
- Telematics device pings (API-TRK-08) or SIM-based location adapter when no app ping for 5 min

### 2.10 Transshipment (FR-182)
- History query joins all trips of shipment

### 2.11 IoT (FR-55, Phase 3)
- Temperature/humidity via API-TRK-09 → T-sensor_readings → threshold alerts

### 2.12 Retention (NFR-11, LC-10)
- Timescale retention policy 12 months (CFG-24), compression after 7 days

---

## 3. Class Diagram

```
com.transtrack.tracking/
├── api/
│   ├── TrackingController.java
│   ├── dto/
│   │   ├── PingBatchRequest.java
│   │   ├── PingBatchResponse.java
│   │   ├── LiveLocationResponse.java
│   │   ├── TripHistoryResponse.java
│   │   ├── FleetLocationResponse.java
│   │   ├── DutyRequest.java
│   │   ├── DevicePingRequest.java
│   │   ├── SensorReadingRequest.java
│   │   └── PublicTrackingResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── IngestPingsUseCase.java
│   ├── GetLiveLocationUseCase.java
│   ├── GetTripHistoryUseCase.java
│   ├── GetFleetLocationsUseCase.java
│   ├── StartStopDutyUseCase.java
│   ├── IngestDevicePingsUseCase.java
│   ├── IngestSensorReadingsUseCase.java
│   └── GetPublicTrackingUseCase.java
├── domain/
│   ├── LocationPing.java (Entity - Timescale)
│   ├── Geofence.java (Entity)
│   ├── TrackingAlert.java (Entity)
│   ├── AlertType.java (Enum: DEVIATION, LONG_STOP, OVERSPEED, GPS_LOST, GEOFENCE_ENTER, GEOFENCE_EXIT)
│   ├── SensorReading.java (Entity)
│   ├── DutySession.java (Entity)
│   ├── TelematicsDevice.java (Entity)
│   ├── TrackingPolicy.java (Domain service)
│   ├── EtaCalculator.java (Domain service)
│   ├── GeofenceService.java
│   ├── AlertEngine.java
│   └── RouteMatcher.java
├── infrastructure/
│   ├── LocationPingRepository.java (Timescale/JPA)
│   ├── GeofenceRepository.java (JPA)
│   ├── TrackingAlertRepository.java (JPA)
│   ├── SensorReadingRepository.java (Timescale/JPA)
│   ├── DutySessionRepository.java (JPA)
│   ├── TelematicsDeviceRepository.java (JPA)
│   ├── RedisLocationCache.java
│   ├── StompBroadcaster.java
│   ├── MapsAdapter.java (Resilience4j)
│   └── SimLocationAdapter.java
├── events/
│   ├── LocationUpdatedEvent.java
│   ├── GeofenceEvent.java
│   ├── TrackingAlertRaisedEvent.java
│   └── EtaUpdatedEvent.java
├── jobs/
│   └── (none - alert checks in stream processing)
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-TRK-01: Batch GPS Pings
```yaml
api_id: API-TRK-01
name: Batch GPS Pings
method: POST
path: /api/v1/tracking/trips/{tripId}/pings
roles: [DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  deviceId: string (required)
  points: array of {ts, lat, lng, speed, heading, accuracy, isMock, battery, provider} (required, 1-500)
validations:
  - trip exists and status allows tracking (EN_ROUTE_TO_PICKUP through DELIVERED)
  - driver assigned to trip
  - location consent given (LC-01)
  - each point: accuracy ≤ 100m, ts not future
effects:
  - filter: drop accuracy > 100m, sort by ts
  - for each point: check geofence, deviation, stoppage, speed
  - update Redis veh:{vehicleId}:loc with latest
  - publish to STOMP /topic/trip/{tripId}/location
  - publish EVT-30 to Kafka (high volume)
  - store in TimescaleDB (async batch)
response_200: { accepted: int, rejected: int, serverTime }
errors: [ERR-TRK-NO_CONSENT, ERR-TRK-TRIP_NOT_ACTIVE, ERR-VALIDATION]
requirements: [FR-44, FR-49]
```

### 4.2 API-TRK-02: Get Live Location
```yaml
api_id: API-TRK-02
name: Get Live Location
method: GET
path: /api/v1/tracking/trips/{tripId}/live
roles: [CUSTOMER, OWNER, DRIVER, BIZ_BOOKER, BIZ_ADMIN, ADMIN_OPS]
headers: { Authorization: Bearer <jwt> }
validations:
  - caller has access to trip
effects:
  - read from Redis veh:{vehicleId}:loc
  - calculate ETA (cached or fresh)
  - return planned route, travelled breadcrumb, remaining km
response_200: { tripId, vehicleId, latestPing: {ts, lat, lng, speed, heading}, eta, plannedRoute, travelledRoute, remainingKm, serverTime }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-43, FR-45, FR-46]
```

### 4.3 API-TRK-03: Get Trip History (Replay)
```yaml
api_id: API-TRK-03
name: Get Trip History / Replay
method: GET
path: /api/v1/tracking/trips/{tripId}/history
roles: [CUSTOMER, OWNER, DRIVER, BIZ_BOOKER, BIZ_ADMIN, ADMIN_OPS]
headers: { Authorization: Bearer <jwt> }
query_params:
  downsample: boolean (default true)
  maxPoints: integer (default 500)
validations:
  - caller has access to trip
effects:
  - query TimescaleDB for all pings of trip (all legs if transshipped)
  - if downsample: Douglas-Peucker algorithm to maxPoints
response_200: { tripId, points: [{ts, lat, lng, speed, heading, isMock, source}], serverTime }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-45, FR-54, FR-182]
```

### 4.4 API-TRK-04: Fleet Locations
```yaml
api_id: API-TRK-04
name: Get Fleet Locations
method: GET
path: /api/v1/tracking/fleet
roles: [OWNER, ADMIN_OPS, ADMIN_SUPER]
headers: { Authorization: Bearer <jwt> }
query_params:
  status: string (optional, filter vehicle status)
validations:
  - caller is owner or admin
effects:
  - get all vehicles for owner (or all for admin)
  - read latest location from Redis for each
  - return with vehicle status, tripId if ON_TRIP
response_200: { vehicles: [{ vehicleId, regNumber, status, latestPing: {ts, lat, lng}, tripId? }] }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-53]
```

### 4.5 API-TRK-05: WebSocket STOMP
```yaml
api_id: API-TRK-05
name: WebSocket STOMP Endpoint
method: WS
path: /ws
roles: [CUSTOMER, OWNER, DRIVER, BIZ_BOOKER, BIZ_ADMIN, ADMIN_OPS]
headers: { Authorization: Bearer <jwt> (in handshake) }
topics:
  - /topic/trip/{tripId}/location → live pings
  - /topic/fleet/{ownerId} → fleet positions
  - /topic/request/{requestId} → request countdown
  - /topic/admin/control-tower → all trips + alerts
  - /user/queue/requests → owner inbox
  - /user/queue/chat → in-trip chat
validations:
  - JWT valid
  - subscription authorized for topic
effects:
  - Redis relay broadcasts ping events
  - auto-reconnect on disconnect
response: STOMP frames with JSON payload
errors: []
requirements: [FR-43, FR-138]
```

### 4.6 API-TRK-06: Driver Duty On/Off
```yaml
api_id: API-TRK-06
name: Driver Duty On/Off
method: POST
path: /api/v1/tracking/duty
roles: [DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  action: enum [ON, OFF]
validations:
  - driver has location consent (LC-01)
  - ON: not already on duty
  - OFF: not on active trip
effects:
  - ON: create DutySession, start DUTY_IDLE tracking (optional, Phase 2)
  - OFF: close DutySession, stop tracking
response_200: { dutyStatus, sessionId, serverTime }
errors: [ERR-TRK-NO_CONSENT, ERR-TRK-TRIP_NOT_ACTIVE]
requirements: [LC-01, NFR-05]
```

### 4.7 API-TRK-07: Public Tracking
```yaml
api_id: API-TRK-07
name: Public Tracking Data
method: GET
path: /api/v1/public/track/{token}  ·  /api/v1/track/{token} (Thymeleaf)
roles: [PUBLIC]
headers: {}
query_params: {}
validations:
  - token exists in T-share_links, not revoked, not expired
effects:
  - return masked trip data: vehicle type, masked number, driver name (first only), live location, ETA, timeline
response_200: { tripId, vehicleType, maskedRegNumber, driverFirstName, latestPing, eta, timeline, delivered: boolean }
errors: []
requirements: [FR-47]
```

### 4.8 API-TRK-08: Telematics Device Ingest
```yaml
api_id: API-TRK-08
name: Telematics Device Pings
method: POST
path: /api/v1/tracking/devices/{provider}/pings
roles: [SYSTEM]
headers: { Authorization: Bearer <service-token> }
request_body:
  deviceId: string
  points: array of {ts, lat, lng, speed, heading}
validations:
  - device registered in T-telematics_devices, active
effects:
  - map to vehicleId
  - process same as API-TRK-01 (geofence, alerts, broadcast)
response_200: { accepted: int, serverTime }
errors: [ERR-VALIDATION]
requirements: [FR-17, FR-50]
```

### 4.9 API-TRK-09: IoT Sensor Readings
```yaml
api_id: API-TRK-09
name: IoT Sensor Readings (Temperature/Humidity)
method: POST
path: /api/v1/tracking/trips/{tripId}/sensors
roles: [DRIVER, SYSTEM]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  readings: array of {ts, temperature, humidity}
validations:
  - trip exists, status allows tracking
effects:
  - store in T-sensor_readings (Timescale)
  - check thresholds → alert if exceeded
response_200: { stored: int, alerts: [], serverTime }
errors: [ERR-VALIDATION]
requirements: [FR-55]
```

---

## 5. Database Schema (DDL)

```sql
-- V41__tracking_location_pings.sql (Timescale Hypertable)
CREATE TABLE location_pings (
    id                  uuid NOT NULL DEFAULT gen_random_uuid(),
    trip_id             uuid NOT NULL,
    vehicle_id          uuid NOT NULL,
    ts                  timestamptz NOT NULL,
    lat                 double precision NOT NULL,
    lng                 double precision NOT NULL,
    speed               double precision,
    heading             double precision,
    accuracy            double precision,
    is_mock             boolean NOT NULL DEFAULT false,
    source              varchar(10) NOT NULL DEFAULT 'APP',  -- APP, DEVICE, SIM
    battery             integer,
    created_at          timestamptz NOT NULL DEFAULT now()
);
SELECT create_hypertable('location_pings', 'ts', chunk_time_interval => INTERVAL '1 day');
CREATE INDEX ix_location_pings_trip_ts ON location_pings(trip_id, ts DESC);
CREATE INDEX ix_location_pings_vehicle_ts ON location_pings(vehicle_id, ts DESC);
-- Retention: 12 months, compression after 7 days
ALTER TABLE location_pings SET (timescaledb.compress, timescaledb.compress_segmentby = 'trip_id, vehicle_id');
SELECT add_compression_policy('location_pings', INTERVAL '7 days');
SELECT add_retention_policy('location_pings', INTERVAL '12 months');

-- V42__tracking_geofences.sql
CREATE TABLE geofences (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id             uuid NOT NULL,
    type                varchar(20) NOT NULL,  -- PICKUP, DROP
    center              geography(Point, 4326) NOT NULL,
    radius_m            integer NOT NULL DEFAULT 200,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_geofences_trip ON geofences(trip_id);

-- V43__tracking_alerts.sql
CREATE TABLE tracking_alerts (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id             uuid NOT NULL,
    type                varchar(30) NOT NULL,  -- DEVIATION, LONG_STOP, OVERSPEED, GPS_LOST, GEOFENCE
    at                  timestamptz NOT NULL,
    point               geography(Point, 4326),
    resolved            boolean NOT NULL DEFAULT false,
    resolved_at         timestamptz,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_tracking_alerts_trip ON tracking_alerts(trip_id, at DESC);

-- V44__tracking_sensor_readings.sql (Timescale Hypertable)
CREATE TABLE sensor_readings (
    id                  uuid NOT NULL DEFAULT gen_random_uuid(),
    trip_id             uuid NOT NULL,
    ts                  timestamptz NOT NULL,
    temperature         double precision,
    humidity            double precision,
    created_at          timestamptz NOT NULL DEFAULT now()
);
SELECT create_hypertable('sensor_readings', 'ts', chunk_time_interval => INTERVAL '1 day');
CREATE INDEX ix_sensor_readings_trip_ts ON sensor_readings(trip_id, ts DESC);

-- V45__tracking_duty_sessions.sql
CREATE TABLE duty_sessions (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    driver_id           uuid NOT NULL REFERENCES drivers(id),
    on_at               timestamptz NOT NULL,
    off_at              timestamptz,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_duty_sessions_driver ON duty_sessions(driver_id, on_at);

-- V46__tracking_telematics_devices.sql (also in M04)
CREATE TABLE telematics_devices (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id          uuid NOT NULL REFERENCES vehicles(id),
    provider            varchar(50) NOT NULL,
    device_id           varchar(100) NOT NULL,
    active              boolean NOT NULL DEFAULT true,
    version             integer NOT NULL DEFAULT 0,
    created_at          timestamptz NOT NULL DEFAULT now(),
    updated_at          timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_telematics_provider_device ON telematics_devices(provider, device_id);
```

---

## 6. Events

### EVT-30: LocationUpdated
```json
{
  "eventId": "uuid",
  "type": "LocationUpdated",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "tripId": "uuid",
    "vehicleId": "uuid",
    "point": {"lat": 17.44, "lng": 78.35},
    "ts": "2026-12-07T10:30:00Z",
    "speed": 45.2
  }
}
```
- Topic: `tracking-location` (high volume, partitioned by tripId)
- Producer: M11
- Consumers: Timescale writer, M18 (price history)

### EVT-31: GeofenceEvent
```json
{
  "eventId": "uuid",
  "type": "GeofenceEvent",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "tripId": "uuid",
    "type": "ENTER",  -- ENTER, EXIT
    "geofenceType": "PICKUP"  -- PICKUP, DROP
  }
}
```
- Topic: `tracking-alerts`
- Producer: M11
- Consumers: M10 (trip status), M13 (N-08/N-15)

### EVT-32: TrackingAlertRaised
```json
{
  "eventId": "uuid",
  "type": "TrackingAlertRaised",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "tripId": "uuid",
    "alertType": "DEVIATION",
    "point": {"lat": 17.44, "lng": 78.35}
  }
}
```
- Topic: `tracking-alerts`
- Producer: M11
- Consumers: M13 (N-15), M24 (control tower)

### EVT-33: EtaUpdated
```json
{
  "eventId": "uuid",
  "type": "EtaUpdated",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "tripId": "uuid",
    "eta": "2026-12-07T11:30:00Z",
    "remainingKm": 45.2
  }
}
```
- Topic: `tracking-alerts`
- Producer: M11
- Consumers: M13 (arriving soon), M09 (pre-announce)

---

## 7. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| CFG-05 | tracking.ping-interval | min 10s, max 30s | Global | Adaptive ping interval |
| CFG-06 | geofence.radius | 200 m | City | Geofence radius |
| CFG-07 | tracking.alerts | deviation 1km/5min, stop 30min, overspeed 80km/h, GPS lost 5min | Vehicle type | Alert thresholds |
| CFG-24 | retention.locationMonths | 12 | Global | Location history retention |
| CFG-25 | share-link.expiry | on DELIVERED + 2h | Global | Public link expiry |

---

## 8. Error Codes

| Code | HTTP | When |
|------|------|------|
| ERR-TRK-NO_CONSENT | 403 | Pings without consent |
| ERR-TRK-TRIP_NOT_ACTIVE | 409 | Pings for inactive trip |

---

## 9. Sequence Diagrams

### 9.1 Ping Ingest & Broadcast Flow
```mermaid
sequenceDiagram
    participant D as Driver App
    participant TRK as Tracking Service
    participant RD as Redis
    participant KF as Kafka
    participant TS as TimescaleDB
    participant W as WebSocket Clients
    
    loop every 10-30s (batched)
        D->>TRK: POST /trips/{id}/pings [points]
        TRK->>TRK: Validate, filter, geofence check
        TRK->>RD: SET veh:{vehicleId}:loc (latest)
        TRK->>KF: EVT-30 LocationUpdated (async)
        TRK->>W: STOMP /topic/trip/{id}/location
        KF->>TS: Batch insert (async consumer)
        TRK->>TRK: Check deviation, stoppage, overspeed, GPS lost
    end
    TRK->>KF: EVT-31 GeofenceEvent / EVT-32 TrackingAlert
```

### 9.2 ETA Calculation & Update
```mermaid
sequenceDiagram
    participant TRK as Tracking Service
    participant MAP as Maps Adapter
    participant RD as Redis
    participant KF as Kafka
    
    loop every 2 min or on deviation
        TRK->>MAP: Directions API (current → destination, traffic)
        MAP-->>TRK: Route + ETA
        TRK->>RD: Cache ETA per trip
        TRK->>KF: EVT-33 EtaUpdated
    end
```

---

## 10. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M11-01 | Ingest ping batch (valid) | 200 + accepted count, Redis updated, STOMP broadcast |
| TC-M11-02 | Ingest ping (no consent) | 403 ERR-TRK-NO_CONSENT |
| TC-M11-03 | Ingest ping (trip not active) | 409 ERR-TRK-TRIP_NOT_ACTIVE |
| TC-M11-04 | Ingest ping (accuracy > 100m) | Dropped, not stored |
| TC-M11-05 | Ingest ping (isMock=true) | Stored with isMock flag, fraud alert |
| TC-M11-06 | Get live location | 200 + latest ping, ETA, routes |
| TC-M11-07 | Get trip history (replay) | 200 + downsampled points |
| TC-M11-08 | Get fleet locations | 200 + all vehicles with latest ping |
| TC-M11-09 | WebSocket subscription | Receives live pings |
| TC-M11-10 | Geofence enter/exit | EVT-31 published |
| TC-M11-11 | Deviation alert (>1km/5min) | EVT-32 published, N-15 sent |
| TC-M11-12 | Long stop alert (>30min) | EVT-32 published, N-15 sent |
| TC-M11-13 | GPS lost alert (5min no ping) | EVT-32 published, N-15 sent |
| TC-M11-14 | Public tracking link | 200 + masked data, expires on DELIVERED |
| TC-M11-15 | Telematics ingest | Same as app pings |
| TC-M11-16 | IoT sensor readings | Stored, threshold alerts |
| TC-M11-17 | Retention policy | Data older than 12 months purged |

---

## 11. Traceability

| Requirement | API | Table | Event | Test |
|-------------|-----|-------|-------|------|
| FR-17 | API-TRK-08 | T-telematics_devices | - | TC-M11-15 |
| FR-43 | API-TRK-02, 05 | T-location_pings | EVT-30 | TC-M11-06, 09 |
| FR-44 | API-TRK-01 | T-location_pings | - | TC-M11-01 |
| FR-45 | API-TRK-02, 03 | T-location_pings | - | TC-M11-06, 07 |
| FR-46 | API-TRK-02 | - | EVT-33 | TC-M11-06 |
| FR-47 | API-TRK-07 | T-share_links | - | TC-M11-14 |
| FR-49 | API-TRK-01 | T-location_pings | - | TC-M11-01 |
| FR-50 | API-TRK-08 | T-telematics_devices | - | TC-M11-15 |
| FR-51 | - | T-geofences | EVT-31 | TC-M11-10 |
| FR-52 | - | T-tracking_alerts | EVT-32 | TC-M11-11 to 13 |
| FR-53 | API-TRK-04 | - | - | TC-M11-08 |
| FR-54 | API-TRK-03 | T-location_pings | - | TC-M11-07 |
| FR-55 | API-TRK-09 | T-sensor_readings | - | TC-M11-16 |
| FR-182 | API-TRK-03 | T-location_pings | - | TC-M11-07 |
| NFR-01 | - | - | - | TC-M11-01, 06 (latency) |
| NFR-02 | - | Timescale partitioning | - | - |
| NFR-05 | API-TRK-01, 06 | T-duty_sessions | - | TC-M11-02, 03 |
| NFR-11 | - | Timescale retention | - | TC-M11-17 |