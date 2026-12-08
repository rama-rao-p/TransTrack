# LLD: M18 Pricing, Price Suggestion & Demand Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M18 |
| Module Name | Pricing, Price Suggestion & Demand |
| Purpose | Fare calculation rules, commission, suggested price, typical price, demand heatmap, price alerts |
| Requirements | FR-21, FR-22, FR-28, FR-31, FR-73, FR-171 – FR-177, FR-216 (commission rules) |
| Web Screens | WS-OWN-05 (suggestion panel), WS-OWN-16, WS-CUS-04, WS-ADM-12 |
| APIs | API-PRC-01 … API-PRC-06, API-REQ-09 |
| Tables | T-pricing_rules, T-price_history, T-demand_snapshots, T-price_alerts |
| Jobs | JOB-14 DemandHeatmapJob, JOB-15 PriceAlertJob |
| Config | CFG-14, CFG-28 |

---

## 2. Business Rules

### 2.1 Fare Calculation (FR-28)
Fare = base + per_km × distance + per_kg × weight + waiting + toll + loading/unloading; taxes separate lines (FR-31).

### 2.2 Suggested Range (FR-171)
P25 / P50 / P75 of accepted prices for same lane (city-pair), vehicle type, material over last 90 days (T-price_history), adjusted by fuel index and season. Falls back to rule-based fare if little data.

### 2.3 Typical Price (FR-172)
P50 shown to customer.

### 2.4 Heatmap (FR-173)
JOB-14 every 15 min aggregates OPEN loads and requests by H3 hex cell (res 6) for next 24–72h.

### 2.5 Return-Load Suggestions (FR-174)
For trips with ETA < 6h → open loads near destination going towards owner's home base.

### 2.6 Price Alerts (FR-175)
JOB-15 notifies owners when demand on preferred routes above threshold.

### 2.7 Admin Control (FR-176)
Surge factor and min/max per lane. **Suggestions advisory only** (FR-177): owner's price never changed automatically.

---

## 3. Class Diagram

```
com.transtrack.core.pricing/
├── api/
│   ├── PricingController.java
│   ├── AdminPricingController.java
│   ├── dto/
│   │   ├── PriceSuggestionResponse.java
│   │   ├── TypicalPriceResponse.java
│   │   ├── HeatmapResponse.java
│   │   ├── ReturnLoadSuggestionsResponse.java
│   │   ├── PriceAlertRequest.java
│   │   ├── PriceAlertResponse.java
│   │   ├── PricingRuleRequest.java
│   │   └── PricingRuleResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── GetPriceSuggestionUseCase.java
│   ├── GetTypicalPriceUseCase.java
│   ├── GetHeatmapUseCase.java
│   ├── GetReturnLoadSuggestionsUseCase.java
│   ├── ManagePriceAlertsUseCase.java
│   ├── ManagePricingRulesUseCase.java
│   └── RecordAcceptedPriceUseCase.java
├── domain/
│   ├── PricingRule.java (Entity)
│   ├── PriceHistory.java (Entity)
│   ├── DemandSnapshot.java (Entity)
│   ├── PriceAlert.java (Entity)
│   ├── FareCalculator.java (Domain service)
│   ├── PriceSuggestionEngine.java (Domain service)
│   ├── HeatmapGenerator.java (Domain service)
│   └── PricingPolicy.java
├── infrastructure/
│   ├── PricingRuleRepository.java (JPA)
│   ├── PriceHistoryRepository.java (JPA)
│   ├── DemandSnapshotRepository.java (JPA)
│   ├── PriceAlertRepository.java (JPA)
│   └── MapsAdapter.java (Resilience4j)
├── events/
│   └── (none - consumes EVT-11 for price history)
├── jobs/
│   ├── DemandHeatmapJob.java
│   └── PriceAlertJob.java
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-PRC-01: Get Price Suggestion
```yaml
api_id: API-PRC-01
name: Get Suggested Price Range
method: POST
path: /api/v1/pricing/suggest
roles: [OWNER]
headers: { Authorization: Bearer <jwt> }
request_body:
  vehicleType: string (required)
  material: string (required)
  fromCity: string (required)
  toCity: string (required)
  distanceKm: number (required)
  weightKg: number (required)
  loadType: enum [FTL, PTL]
validations:
  - all params valid
effects:
  - query T-price_history for lane + vehicle + material (90 days)
  - calculate P25, P50, P75
  - if insufficient data: use fare rules (base + per_km + per_kg + ...)
  - adjust by fuel index, season
response_200: { low, fair, high, typical, source: "HISTORY" | "RULES", serverTime }
errors: [ERR-VALIDATION]
requirements: [FR-171]
```

### 4.2 API-PRC-02: Get Typical Price
```yaml
api_id: API-PRC-02
name: Get Typical Route Price
method: GET
path: /api/v1/pricing/typical
roles: [CUSTOMER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt> }
query_params:
  vehicleType: string
  material: string
  fromCity: string
  toCity: string
  distanceKm: number
  weightKg: number
validations:
  - params valid
effects:
  - return P50 from history or rule-based fare
response_200: { typicalPrice, breakdown: {base, perKm, perKg, waiting, toll, loading, tax}, serverTime }
errors: [ERR-VALIDATION]
requirements: [FR-172]
```

### 4.3 API-PRC-03: Get Demand Heatmap
```yaml
api_id: API-PRC-03
name: Get Demand Heatmap
method: GET
path: /api/v1/demand/heatmap
roles: [OWNER]
headers: { Authorization: Bearer <jwt> }
query_params:
  hoursAhead: integer (24, 48, 72)
  resolution: integer (default 6, H3 resolution)
validations:
  - hoursAhead in [24, 48, 72]
effects:
  - return H3 cells with open_loads, open_requests, demandScore
response_200: { cells: [{ h3Index, openLoads, openRequests, demandScore, centerLat, centerLng }], serverTime }
errors: [ERR-VALIDATION]
requirements: [FR-173]
```

### 4.4 API-PRC-04: Return-Load Suggestions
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
  - trip belongs to caller
  - trip ETA < 6h
effects:
  - find OPEN loads near trip's drop point going towards owner's home base
  - return with match score
response_200: { suggestions: [{ loadId, material, qty, from, to, matchScore, distanceFromDrop, directionMatch }] }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-174]
```

### 4.5 API-PRC-05: Price Alerts
```yaml
api_id: API-PRC-05
name: Manage Price Alerts
method: GET/POST/PUT
path: /api/v1/me/price-alerts
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST/PUT) }
request_body (POST):
  route: {fromCity, toCity, vehicleType}
  threshold: number (demand score threshold)
validations:
  - route valid
effects:
  - CRUD on T-price_alerts
  - JOB-15 checks and sends N-21
response_200: GET: { alerts: [...] } / POST: { alertId, serverTime }
errors: [ERR-VALIDATION]
requirements: [FR-175]
```

### 4.6 API-PRC-06: Admin Pricing Rules
```yaml
api_id: API-PRC-06
name: Admin Fare Rules & Limits
method: GET/POST/PUT
path: /api/v1/admin/pricing-rules
roles: [ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST/PUT) }
request_body (POST/PUT):
  lane: {fromCity, toCity} (or city for city-wide)
  vehicleType: string
  base: number
  perKm: number
  perKg: number
  waitingRate: number
  surge: number (default 1.0, max CFG-28)
  minPrice: number
  maxPrice: number
  validFrom: date
validations:
  - surge within CFG-28 limits
  - minPrice ≤ maxPrice
effects:
  - upsert T-pricing_rules
  - evict cache
response_200: GET: { rules: [...] } / POST: { ruleId, serverTime }
errors: [ERR-VALIDATION, ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-28, FR-176]
```

---

## 5. Database Schema (DDL)

```sql
-- V73__pricing_pricing_rules.sql
CREATE TABLE pricing_rules (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    from_city               varchar(50),
    to_city                 varchar(50),
    vehicle_type            varchar(30) NOT NULL,
    base                    numeric(14,2) NOT NULL,
    per_km                  numeric(14,2) NOT NULL,
    per_kg                  numeric(14,2) NOT NULL,
    waiting_rate            numeric(14,2) NOT NULL,
    surge                   numeric(3,2) NOT NULL DEFAULT 1.00,
    min_price               numeric(14,2),
    max_price               numeric(14,2),
    valid_from              date NOT NULL,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_pricing_rules_lookup ON pricing_rules(from_city, to_city, vehicle_type, valid_from);

-- V74__pricing_price_history.sql
CREATE TABLE price_history (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    from_city               varchar(50) NOT NULL,
    to_city                 varchar(50) NOT NULL,
    vehicle_type            varchar(30) NOT NULL,
    material                varchar(50),
    price_per_km            numeric(14,2) NOT NULL,
    accepted_at             timestamptz NOT NULL,
    version                 integer NOT NULL DEFAULT 0
);
CREATE INDEX ix_price_history_lane ON price_history(from_city, to_city, vehicle_type, accepted_at DESC);

-- V75__pricing_demand_snapshots.sql
CREATE TABLE demand_snapshots (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    h3_cell                 varchar(20) NOT NULL,
    window                  varchar(20) NOT NULL,  -- 24h, 48h, 72h
    open_loads              integer NOT NULL DEFAULT 0,
    open_requests           integer NOT NULL DEFAULT 0,
    computed_at             timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_demand_snapshots_window ON demand_snapshots(window, computed_at);

-- V76__pricing_price_alerts.sql
CREATE TABLE price_alerts (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id                uuid NOT NULL REFERENCES users(id),
    from_city               varchar(50) NOT NULL,
    to_city                 varchar(50) NOT NULL,
    vehicle_type            varchar(30),
    threshold               numeric(5,2) NOT NULL,
    active                  boolean NOT NULL DEFAULT true,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_price_alerts_owner ON price_alerts(owner_id);
```

---

## 6. Jobs

### JOB-14: DemandHeatmapJob
- **Schedule**: Every 15 min
- **Action**: 
  - For each H3 cell (res 6): count OPEN loads (M07) and OPEN requests (M08) for next 24/48/72h
  - Store in T-demand_snapshots
  - Used by API-PRC-03

### JOB-15: PriceAlertJob
- **Schedule**: Every 30 min
- **Action**:
  - For each active T-price_alerts: compute current demand score for route
  - If score ≥ threshold → send N-21 to owner

---

## 7. Price Suggestion Algorithm

```java
// PriceSuggestionEngine.suggest(request)
public PriceSuggestion suggest(PriceSuggestionRequest req) {
    // 1. Query price_history for lane + vehicle + material (90 days)
    List<PriceHistory> history = priceHistoryRepository.findByLaneAndVehicleAndMaterial(
        req.getFromCity(), req.getToCity(), req.getVehicleType(), req.getMaterial(),
        LocalDateTime.now().minusDays(90)
    );
    
    if (history.size() >= 30) {
        // Sufficient data: use percentiles
        double p25 = percentile(history, 25);
        double p50 = percentile(history, 50);
        double p75 = percentile(history, 75);
        
        // Adjust by fuel index and season
        double fuelFactor = getFuelIndexFactor();
        double seasonFactor = getSeasonFactor(req.getMaterial());
        
        return PriceSuggestion.builder()
            .low(p25 * fuelFactor * seasonFactor)
            .fair(p50 * fuelFactor * seasonFactor)
            .high(p75 * fuelFactor * seasonFactor)
            .typical(p50 * fuelFactor * seasonFactor)
            .source("HISTORY")
            .build();
    } else {
        // Insufficient data: fall back to rule-based fare
        FareCalculator.FareResult fare = fareCalculator.calculate(req);
        return PriceSuggestion.builder()
            .low(fare.getTotal() * 0.9)
            .fair(fare.getTotal())
            .high(fare.getTotal() * 1.1)
            .typical(fare.getTotal())
            .source("RULES")
            .build();
    }
}
```

---

## 8. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| CFG-14 | commission.percent | 5-8% | Vehicle×Listing | Commission matrix |
| CFG-28 | pricing.limits | surge 1.0-1.5, min/max per lane | Lane | Price limits |

---

## 9. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M18-01 | Price suggestion (sufficient history) | 200 + low/fair/high from percentiles |
| TC-M18-02 | Price suggestion (insufficient history) | 200 + fallback to rule-based fare |
| TC-M18-03 | Typical price for customer | 200 + P50 price |
| TC-M18-04 | Heatmap (24h) | 200 + H3 cells with demand scores |
| TC-M18-05 | Return-load suggestions | 200 + loads near destination towards home |
| TC-M18-06 | Price alert creation | 200 + alertId |
| TC-M18-07 | Price alert trigger (JOB-15) | N-21 sent when demand ≥ threshold |
| TC-M18-08 | Admin pricing rules | 200 + rule stored, surge within limits |
| TC-M18-09 | Fare calculation | Correct base + per_km + per_kg + waiting + toll + loading |

---

## 10. Traceability

| Requirement | API | Table | Job | Test |
|-------------|-----|-------|-----|------|
| FR-21 | API-PRC-02 | - | - | TC-M18-03 |
| FR-22 | API-PRC-02 | - | - | TC-M18-03 |
| FR-28 | API-PRC-06 | T-pricing_rules | - | TC-M18-08 |
| FR-31 | API-PRC-02 | - | - | TC-M18-03 |
| FR-73 | - | T-system_config | - | - |
| FR-171 | API-PRC-01 | T-price_history | - | TC-M18-01, 02 |
| FR-172 | API-PRC-02 | T-price_history | - | TC-M18-03 |
| FR-173 | API-PRC-03 | T-demand_snapshots | JOB-14 | TC-M18-04 |
| FR-174 | API-PRC-04 | - | - | TC-M18-05 |
| FR-175 | API-PRC-05 | T-price_alerts | JOB-15 | TC-M18-06, 07 |
| FR-176 | API-PRC-06 | T-pricing_rules | - | TC-M18-08 |
| FR-177 | API-PRC-01 | - | - | TC-M18-01, 02 |
| FR-216 | - | T-system_config | - | - |