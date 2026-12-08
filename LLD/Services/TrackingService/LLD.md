# LLD: Tracking Service (Separate Spring Boot Service)

## 1. Service Overview

| Item | Detail |
|------|--------|
| Service Name | Tracking Service |
| Port | 8081 (internal), 8443 (HTTPS) |
| Purpose | High-volume GPS ingest, latest location cache, history, live broadcast, ETA, geofence, alerts, fleet map, replay, public link, telematics/IoT |
| Requirements | FR-17, FR-43 – FR-55, FR-182, FR-50, NFR-01, NFR-02, NFR-05, NFR-11 |
| APIs | API-TRK-01 … API-TRK-09 |
| Tables | T-location_pings (Timescale), T-geofences, T-tracking_alerts, T-sensor_readings, T-duty_sessions, T-telematics_devices |
| Events | EVT-30 LocationUpdated, EVT-31 GeofenceEntered/Exited, EVT-32 TrackingAlertRaised, EVT-33 EtaUpdated |
| Config | CFG-05, CFG-06, CFG-07, CFG-24, CFG-25 |

---

## 2. Architecture

### 2.1 Deployment
- **Separate Spring Boot JAR** deployed as independent Kubernetes deployment
- **HPA**: Scales on `pings_per_second` custom metric
- **Stateless**: No session affinity, Redis for latest location
- **Kafka**: Produces high-volume `tracking-location` topic (partitioned by tripId)

### 2.2 Data Flow
```
Driver App → API-TRK-01 (batch) → Validation → Redis (latest) + Kafka (EVT-30) → STOMP broadcast
                                                              → TimescaleDB (async consumer)
                                                              → Geofence/Alert checks → EVT-31/32
                                                              → ETA calculation (Maps API) → EVT-33
```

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
├── config/
│   ├── WebSocketConfig.java (STOMP + Redis relay)
│   ├── KafkaConfig.java
│   └── TimescaleConfig.java
└── package-info.java (@ApplicationModule)
```

---

## 4. Key Components

### 4.1 Ping Ingestion (API-TRK-01)
```java
@RestController
@RequestMapping("/api/v1/tracking/trips/{tripId}/pings")
public class TrackingController {
    
    @PostMapping
    public ResponseEntity<PingBatchResponse> ingestPings(
        @PathVariable UUID tripId,
        @RequestBody PingBatchRequest request,
        @RequestHeader("Idempotency-Key") String idempotencyKey
    ) {
        // 1. Validate trip exists and status allows tracking
        // 2. Check driver consent (LC-01)
        // 3. Filter points: accuracy <= 100m, sort by timestamp
        // 4. For each point: geofence check, deviation, stoppage, speed
        // 5. Update Redis: veh:{vehicleId}:loc (latest only)
        // 6. Broadcast via STOMP: /topic/trip/{tripId}/location
        // 7. Publish EVT-30 to Kafka (async, high volume)
        // 8. Store in TimescaleDB (async batch consumer)
        // 9. Return accepted/rejected counts
    }
}
```

### 4.2 Redis Location Cache
```java
@Component
public class RedisLocationCache {
    private static final String KEY_PREFIX = "veh:";
    private static final String LOC_SUFFIX = ":loc";
    private static final Duration TTL = Duration.ofMinutes(5);
    
    public void updateLatestLocation(UUID vehicleId, LocationPing ping) {
        String key = KEY_PREFIX + vehicleId + LOC_SUFFIX;
        LocationCacheValue value = LocationCacheValue.from(ping);
        redisTemplate.opsForValue().set(key, value, TTL);
    }
    
    public Optional<LocationCacheValue> getLatestLocation(UUID vehicleId) {
        String key = KEY_PREFIX + vehicleId + LOC_SUFFIX;
        return Optional.ofNullable(redisTemplate.opsForValue().get(key));
    }
}
```

### 4.3 STOMP Broadcaster
```java
@Component
public class StompBroadcaster {
    private final SimpMessagingTemplate messagingTemplate;
    
    public void broadcastLocation(UUID tripId, LocationPing ping) {
        String topic = "/topic/trip/" + tripId + "/location";
        LocationBroadcast broadcast = LocationBroadcast.from(ping);
        messagingTemplate.convertAndSend(topic, broadcast);
    }
    
    public void broadcastFleet(UUID ownerId, List<VehicleLocation> vehicles) {
        String topic = "/topic/fleet/" + ownerId;
        messagingTemplate.convertAndSend(topic, vehicles);
    }
    
    public void broadcastControlTower(ControlTowerUpdate update) {
        messagingTemplate.convertAndSend("/topic/admin/control-tower", update);
    }
}
```

### 4.4 ETA Calculator
```java
@Service
public class EtaCalculator {
    private final MapsAdapter mapsAdapter;
    private final RedisTemplate<String, EtaCache> etaCache;
    
    @Scheduled(fixedDelay = 120000) // Every 2 minutes
    public void recalculateAllActiveTrips() {
        // Get active trips from Redis/DB
        // For each: call Maps Directions API with traffic
        // Cache ETA in Redis (key: eta:{tripId})
        // Publish EVT-33 if ETA changed significantly
    }
    
    public EtaResult calculateEta(UUID tripId, LatLng current, LatLng destination) {
        // Check cache first
        // Call Maps API with traffic model
        // Return ETA + remaining distance + polyline
    }
}
```

### 4.5 Alert Engine
```java
@Service
public class AlertEngine {
    private final AlertConfig config; // CFG-07
    
    public void checkAlerts(UUID tripId, LocationPing current, List<LocationPing> recent) {
        // 1. Deviation: distance from planned polyline > 1km for 5min
        // 2. Long stop: speed < 1km/h for 30min outside geofence
        // 3. Overspeed: speed > limit (80km/h default)
        // 4. GPS lost: no ping for 5min (CFG-07)
        // 5. Geofence: enter/exit pickup/drop circles (CFG-06)
        
        // Publish EVT-32 for each alert raised
    }
}
```

---

## 5. Database Schema

### 5.1 TimescaleDB Hypertable (location_pings)
```sql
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
    source              varchar(10) NOT NULL DEFAULT 'APP',
    battery             integer,
    created_at          timestamptz NOT NULL DEFAULT now()
);

SELECT create_hypertable('location_pings', 'ts', 
    chunk_time_interval => INTERVAL '1 day',
    if_not_exists => true
);

CREATE INDEX ix_location_pings_trip_ts ON location_pings(trip_id, ts DESC);
CREATE INDEX ix_location_pings_vehicle_ts ON location_pings(vehicle_id, ts DESC);

-- Compression after 7 days
ALTER TABLE location_pings SET (
    timescaledb.compress,
    timescaledb.compress_segmentby = 'trip_id, vehicle_id'
);
SELECT add_compression_policy('location_pings', INTERVAL '7 days');

-- Retention: 12 months
SELECT add_retention_policy('location_pings', INTERVAL '12 months');
```

### 5.2 Other Tables
```sql
-- Geofences (per trip)
CREATE TABLE geofences (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id         uuid NOT NULL,
    type            varchar(20) NOT NULL,  -- PICKUP, DROP
    center          geography(Point, 4326) NOT NULL,
    radius_m        integer NOT NULL DEFAULT 200,
    version         integer NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now()
);

-- Tracking Alerts
CREATE TABLE tracking_alerts (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id         uuid NOT NULL,
    type            varchar(30) NOT NULL,
    at              timestamptz NOT NULL,
    point           geography(Point, 4326),
    resolved        boolean NOT NULL DEFAULT false,
    resolved_at     timestamptz,
    version         integer NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now()
);

-- Sensor Readings (Timescale)
CREATE TABLE sensor_readings (
    id              uuid NOT NULL DEFAULT gen_random_uuid(),
    trip_id         uuid NOT NULL,
    ts              timestamptz NOT NULL,
    temperature     double precision,
    humidity        double precision,
    created_at      timestamptz NOT NULL DEFAULT now()
);
SELECT create_hypertable('sensor_readings', 'ts', chunk_time_interval => INTERVAL '1 day');
CREATE INDEX ix_sensor_readings_trip_ts ON sensor_readings(trip_id, ts DESC);

-- Duty Sessions
CREATE TABLE duty_sessions (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    driver_id       uuid NOT NULL REFERENCES drivers(id),
    on_at           timestamptz NOT NULL,
    off_at          timestamptz,
    version         integer NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now()
);
```

---

## 6. Events

### EVT-30: LocationUpdated (High Volume)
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
- Topic: `tracking-location` (partitioned by tripId)
- Producer: Tracking Service
- Consumers: Timescale consumer, M18 (price history)

### EVT-31: GeofenceEvent
```json
{
  "eventId": "uuid",
  "type": "GeofenceEvent",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "tripId": "uuid",
    "type": "ENTER",
    "geofenceType": "PICKUP"
  }
}
```
- Topic: `tracking-alerts`
- Producer: Tracking Service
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
- Producer: Tracking Service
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
- Producer: Tracking Service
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

## 8. Scaling & Performance

### 8.1 Horizontal Scaling
- **HPA Metric**: `pings_per_second` (custom Prometheus metric)
- **Target**: 1000 pings/sec per pod
- **Kafka Partitions**: 100 partitions for `tracking-location` topic (by tripId)

### 8.2 Redis Optimization
- **Pipeline**: Batch SET operations for multiple vehicles
- **Lua Script**: Atomic get-and-set for location updates
- **TTL**: 5 minutes (auto-expires stale locations)

### 8.3 TimescaleDB Optimization
- **Chunking**: Daily chunks
- **Compression**: After 7 days (90% compression ratio)
- **Retention**: 12 months automatic
- **Indexing**: `(trip_id, ts DESC)` and `(vehicle_id, ts DESC)`

### 8.4 STOMP/WebSocket
- **Redis Relay**: Spring WebSocket + Redis for multi-pod broadcasting
- **Heartbeat**: 30s client heartbeat, 60s server heartbeat
- **Fallback**: 15s REST polling if WebSocket fails

---

## 9. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-TRK-01 | Ingest ping batch (valid) | 200 + accepted, Redis updated, STOMP broadcast |
| TC-TRK-02 | Ingest ping (no consent) | 403 ERR-TRK-NO_CONSENT |
| TC-TRK-03 | Ingest ping (trip not active) | 409 ERR-TRK-TRIP_NOT_ACTIVE |
| TC-TRK-04 | Ingest ping (accuracy > 100m) | Dropped, not stored |
| TC-TRK-05 | Ingest ping (isMock=true) | Stored with flag, fraud alert |
| TC-TRK-06 | Get live location | 200 + latest ping, ETA, routes |
| TC-TRK-07 | Get trip history (replay) | 200 + downsampled points |
| TC-TRK-08 | Get fleet locations | 200 + all vehicles with latest ping |
| TC-TRK-09 | WebSocket subscription | Receives live pings |
| TC-TRK-10 | Geofence enter/exit | EVT-31 published |
| TC-TRK-11 | Deviation alert | EVT-32 published, N-15 sent |
| TC-TRK-12 | Long stop alert | EVT-32 published, N-15 sent |
| TC-TRK-13 | GPS lost alert | EVT-32 published, N-15 sent |
| TC-TRK-14 | Public tracking link | 200 + masked data, expires on DELIVERED |
| TC-TRK-15 | Telematics ingest | Same as app pings |
| TC-TRK-16 | IoT sensor readings | Stored, threshold alerts |
| TC-TRK-17 | Retention policy | Data >12 months purged |
| TC-TRK-18 | HPA scaling | Pods scale on ping rate |

---

## 10. Traceability

| Requirement | API | Table | Event | Test |
|-------------|-----|-------|-------|------|
| FR-17 | API-TRK-08 | T-telematics_devices | - | TC-TRK-15 |
| FR-43 | API-TRK-02, 05 | T-location_pings | EVT-30 | TC-TRK-06, 09 |
| FR-44 | API-TRK-01 | T-location_pings | - | TC-TRK-01 |
| FR-45 | API-TRK-02, 03 | T-location_pings | - | TC-TRK-06, 07 |
| FR-46 | API-TRK-02 | - | EVT-33 | TC-TRK-06 |
| FR-47 | API-TRK-07 | T-share_links | - | TC-TRK-14 |
| FR-49 | API-TRK-01 | T-location_pings | - | TC-TRK-01 |
| FR-50 | API-TRK-08 | T-telematics_devices | - | TC-TRK-15 |
| FR-51 | - | T-geofences | EVT-31 | TC-TRK-10 |
| FR-52 | - | T-tracking_alerts | EVT-32 | TC-TRK-11 to 13 |
| FR-53 | API-TRK-04 | - | - | TC-TRK-08 |
| FR-54 | API-TRK-03 | T-location_pings | - | TC-TRK-07 |
| FR-55 | API-TRK-09 | T-sensor_readings | - | TC-TRK-16 |
| FR-182 | API-TRK-03 | T-location_pings | - | TC-TRK-07 |
| NFR-01 | - | - | - | TC-TRK-01, 06 |
| NFR-02 | - | Timescale partitioning | - | TC-TRK-18 |
| NFR-05 | API-TRK-01, 06 | T-duty_sessions | - | TC-TRK-02, 03 |
| NFR-11 | - | Timescale retention | - | TC-TRK-17 |