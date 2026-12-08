# LLD: M25 Reports & Analytics Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M25 |
| Module Name | Reports & Analytics |
| Purpose | Customer, owner, admin and business reports; exports; scheduled emails |
| Requirements | FR-86 – FR-89, FR-131, FR-144, FR-204, FR-205, FR-215 |
| Web Screens | WS-CUS-13, WS-OWN-15, WS-ADM-18, WS-BIZ-08 |
| APIs | API-RPT-01 … API-RPT-05 |
| Tables | T-report_schedules + materialized views on read replica |
| Jobs | JOB-13 ScheduledReportsJob |

---

## 2. Business Rules

### 2.1 Customer Reports (FR-86)
Shipment history, spend report, on-time delivery %. Exportable to Excel/PDF.

### 2.2 Owner Reports (FR-87)
Trips, earnings, vehicle utilization, driver performance, fuel/distance reports.

### 2.3 Admin Reports (FR-88)
Revenue, commission, cancellations, delays, city-wise demand heatmap.

### 2.4 Scheduled Reports (FR-89)
Daily/weekly email reports.

### 2.5 Additional Reports
- Return-load utilization (FR-131)
- Response metrics (FR-144)
- Profit & fuel efficiency (FR-204, FR-205)
- Business dashboard (FR-215)

---

## 3. Class Diagram

```
com.transtrack.core.reporting/
├── api/
│   ├── ReportController.java
│   ├── dto/
│   │   ├── CustomerReportResponse.java
│   │   ├── OwnerReportResponse.java
│   │   ├── AdminReportResponse.java
│   │   ├── ReportExportRequest.java
│   │   ├── ReportScheduleRequest.java
│   │   └── ReportScheduleResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── GetCustomerReportUseCase.java
│   ├── GetOwnerReportUseCase.java
│   ├── GetAdminReportUseCase.java
│   ├── ExportReportUseCase.java
│   ├── ManageReportSchedulesUseCase.java
│   └── GetBusinessDashboardUseCase.java
├── domain/
///   ├── ReportSchedule.java (Entity)
///   ├── ReportType.java (Enum)
///   ├── ReportFormat.java (Enum: XLSX, PDF)
///   ├── ReportingPolicy.java (Domain service)
///   └── ReportGenerator.java (Domain service)
├── infrastructure/
///   ├── ReportScheduleRepository.java (JPA)
///   ├── ReportRepository.java (Custom queries on read replica)
///   ├── MaterializedViewRefresher.java
///   ├── ExcelExportService.java (Apache POI)
///   ├── PdfExportService.java (Thymeleaf + Flying Saucer)
///   └── EmailService.java
├── events/
///   └── (none)
├── jobs/
///   └── ScheduledReportsJob.java
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-RPT-01: Customer Reports
```yaml
api_id: API-RPT-01
name: Customer Reports
method: GET
path: /api/v1/reports/customer/{type}
roles: [CUSTOMER, BIZ_BOOKER, BIZ_ADMIN, BIZ_VIEWER]
headers: { Authorization: Bearer <jwt> }
query_params:
  type: enum [SHIPMENT_HISTORY, SPEND, ON_TIME] (required)
  fromDate: date (optional)
  toDate: date (optional)
  page: int
  size: int
validations:
  - caller owns the data (or company)
effects:
  - query read replica / materialized views
response_200: { report: { type, data: [...], summary: {...} }, page, size, total }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-86]
```

### 4.2 API-RPT-02: Owner Reports
```yaml
api_id: API-RPT-02
name: Owner Reports
method: GET
path: /api/v1/reports/owner/{type}
roles: [OWNER]
headers: { Authorization: Bearer <jwt> }
query_params:
  type: enum [TRIPS, EARNINGS, UTILIZATION, DRIVER_PERFORMANCE, FUEL, RETURN_LOAD, RESPONSE_METRICS] (required)
  fromDate: date (optional)
  toDate: date (optional)
  groupBy: enum [TRIP, VEHICLE, MONTH, DRIVER] (optional)
  page: int
  size: int
validations:
  - owner authenticated
effects:
  - query read replica
response_200: { report: { type, data: [...], summary: {...} }, page, size, total }
errors: []
requirements: [FR-87, FR-131, FR-144, FR-204, FR-205]
```

### 4.3 API-RPT-03: Admin Reports
```yaml
api_id: API-RPT-03
name: Admin Reports
method: GET
path: /api/v1/reports/admin/{type}
roles: [ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE]
headers: { Authorization: Bearer <jwt> }
query_params:
  type: enum [REVENUE, COMMISSION, CANCELLATIONS, DELAYS, DEMAND_HEATMAP] (required)
  fromDate: date (optional)
  toDate: date (optional)
  city: string (optional)
  page: int
  size: int
validations:
  - admin role
effects:
  - query read replica
response_200: { report: { type, data: [...], summary: {...} }, page, size, total }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-88]
```

### 4.4 API-RPT-04: Export Report
```yaml
api_id: API-RPT-04
name: Export Report
method: GET
path: /api/v1/reports/{type}/export
roles: [CUSTOMER, OWNER, BIZ_BOOKER, BIZ_ADMIN, ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE]
headers: { Authorization: Bearer <jwt> }
query_params:
  type: string (required)
  format: enum [XLSX, PDF] (required)
  fromDate: date (optional)
  toDate: date (optional)
  filters: object (optional)
validations:
  - caller has access to report type
effects:
  - generate export file (async for large)
  - return download URL
response_200: { downloadUrl, expiresAt, serverTime }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-86, FR-89]
```

### 4.5 API-RPT-05: Scheduled Reports
```yaml
api_id: API-RPT-05
name: Scheduled Reports
method: GET/POST/DELETE
path: /api/v1/report-schedules
roles: [CUSTOMER, OWNER, BIZ_BOOKER, BIZ_ADMIN, ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST/DELETE) }
request_body (POST):
  reportType: string (required)
  paramsJson: object (required)
  cron: string (required, e.g., "0 8 * * 1" for weekly Monday 8am)
  format: enum [XLSX, PDF] (required)
  recipients: array of string (emails)
validations:
  - cron valid
  - caller has access to reportType
effects:
  - CRUD T-report_schedules
  - JOB-13 picks up and emails
response_200: GET: { schedules: [...] } / POST: { scheduleId, serverTime } / DELETE: { success: true }
errors: [ERR-VALIDATION, ERR-ACCESS-NOT_OWNER]
requirements: [FR-89]
```

---

## 5. Database Schema (DDL)

```sql
-- V112__reporting_report_schedules.sql
CREATE TABLE report_schedules (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 uuid NOT NULL REFERENCES users(id),
    report_type             varchar(50) NOT NULL,
    params_json             jsonb NOT NULL,
    cron                    varchar(100) NOT NULL,
    format                  varchar(10) NOT NULL,  -- XLSX, PDF
    recipients              varchar(255)[],
    active                  boolean NOT NULL DEFAULT true,
    last_run_at             timestamptz,
    next_run_at             timestamptz,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_report_schedules_user ON report_schedules(user_id);
CREATE INDEX ix_report_schedules_next_run ON report_schedules(next_run_at) WHERE active = true;
```

---

## 6. Materialized Views (on Read Replica)

```sql
-- Customer Shipment History
CREATE MATERIALIZED VIEW mv_customer_shipments AS
SELECT 
    s.customer_id,
    s.id as shipment_id,
    s.created_at,
    t.status,
    t.picked_at,
    t.delivered_at,
    s.fare_breakdown_json->>'total' as total_fare,
    EXTRACT(EPOCH FROM (t.delivered_at - t.picked_at))/3600 as transit_hours
FROM shipments s
JOIN trips t ON t.shipment_id = s.id
WHERE t.leg_no = 1;

-- Owner Earnings
CREATE MATERIALIZED VIEW mv_owner_earnings AS
SELECT 
    s.owner_id,
    DATE_TRUNC('month', t.delivered_at) as month,
    COUNT(*) as trips,
    SUM(s.fare_breakdown_json->>'freight')::numeric as total_freight,
    SUM(s.fare_breakdown_json->>'commission')::numeric as total_commission,
    SUM(s.fare_breakdown_json->>'net')::numeric as net_earnings
FROM shipments s
JOIN trips t ON t.shipment_id = s.id
WHERE t.status = 'DELIVERED' AND t.leg_no = 1
GROUP BY s.owner_id, DATE_TRUNC('month', t.delivered_at);

-- Admin Revenue
CREATE MATERIALIZED VIEW mv_admin_revenue AS
SELECT 
    DATE_TRUNC('day', t.delivered_at) as day,
    SUM(s.fare_breakdown_json->>'commission')::numeric as commission,
    SUM(s.fare_breakdown_json->>'platform_fee')::numeric as platform_fee
FROM shipments s
JOIN trips t ON t.shipment_id = s.id
WHERE t.status = 'DELIVERED' AND t.leg_no = 1
GROUP BY DATE_TRUNC('day', t.delivered_at);

-- Refresh job runs hourly
```

---

## 7. Jobs

### JOB-13: ScheduledReportsJob
- **Schedule**: Per cron in T-report_schedules
- **Action**: 
  - Find schedules where `next_run_at <= now`
  - Generate report, export to format, email to recipients
  - Update `last_run_at`, calculate `next_run_at`

---

## 8. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M25-01 | Customer shipment history | 200 + paginated shipments |
| TC-M25-02 | Customer spend report | 200 + total spend, breakdown |
| TC-M25-03 | Customer on-time % | 200 + percentage |
| TC-M25-04 | Owner trips report | 200 + trips with details |
| TC-M25-05 | Owner earnings report | 200 + freight, commission, net |
| TC-M25-06 | Owner utilization report | 200 + vehicle utilization % |
| TC-M25-07 | Owner driver performance | 200 + driver metrics |
| TC-M25-08 | Owner fuel/distance | 200 + km, litres, km/l |
| TC-M25-09 | Owner return-load utilization | 200 + % with return load |
| TC-M25-10 | Owner response metrics | 200 + avg response, hold expiry % |
| TC-M25-11 | Admin revenue report | 200 + daily commission |
| TC-M25-12 | Admin cancellations report | 200 + by rule, city |
| TC-M25-13 | Admin delays report | 200 + avg delay, by city |
| TC-M25-14 | Admin demand heatmap | 200 + city-wise |
| TC-M25-15 | Export XLSX | 200 + downloadUrl |
| TC-M25-16 | Export PDF | 200 + downloadUrl |
| TC-M25-17 | Schedule report (weekly) | 200 + scheduleId |
| TC-M25-18 | JOB-13 executes schedule | Email sent with attachment |

---

## 9. Traceability

| Requirement | API | Table | Job | Test |
|-------------|-----|-------|-----|------|
| FR-86 | API-RPT-01, 04 | mv_customer_shipments | - | TC-M25-01 to 03, 15, 16 |
| FR-87 | API-RPT-02, 04 | mv_owner_earnings | - | TC-M25-04 to 10, 15, 16 |
| FR-88 | API-RPT-03, 04 | mv_admin_revenue | - | TC-M25-11 to 14, 15, 16 |
| FR-89 | API-RPT-05 | T-report_schedules | JOB-13 | TC-M25-17, 18 |
| FR-131 | API-RPT-02 | - | - | TC-M25-09 |
| FR-144 | API-RPT-02 | - | - | TC-M25-10 |
| FR-204 | API-RPT-02 | - | - | TC-M25-08 |
| FR-205 | API-RPT-02 | - | - | TC-M25-08 |
| FR-215 | API-BIZ-08 | - | - | - |