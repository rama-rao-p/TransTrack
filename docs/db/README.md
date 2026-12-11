# TransTrack Database Migrations & Rollback Guide

This directory contains versioned **PostgreSQL 16 + PostGIS + TimescaleDB** Up migrations (`migrations/V00x__*.sql`) and matching Down/Rollback scripts (`rollback/R00x__*.sql`), aligned 100% with [LLD.md](../LLD.md) and [lld_erd.mmd](../diagrams/lld_erd.mmd).

All tools used in this guide are **100% open-source**.

---

## 1. Directory Structure

| Up Migration (`migrations/`) | Matching Rollback (`rollback/`) | Tables / Objects Created |
| :--- | :--- | :--- |
| [V001__init_extensions_and_identity.sql](migrations/V001__init_extensions_and_identity.sql) | [R001__rollback_identity.sql](rollback/R001__rollback_identity.sql) | Extensions (`pgcrypto`, `postgis`, `timescaledb`), `users`, `user_roles`, `kyc_documents` |
| [V002__fleet_drivers_vehicles.sql](migrations/V002__fleet_drivers_vehicles.sql) | [R002__rollback_fleet.sql](rollback/R002__rollback_fleet.sql) | `drivers`, `vehicles`, `vehicle_driver_links`, `owner_settings` |
| [V003__marketplace_listings_requests_trips.sql](migrations/V003__marketplace_listings_requests_trips.sql) | [R003__rollback_marketplace.sql](rollback/R003__rollback_marketplace.sql) | `listings`, `listing_materials`, `listing_routes`, `booking_requests`, `shipments`, `trips`, `trip_events`, `pods` |
| [V004__tracking_timescaledb_and_alerts.sql](migrations/V004__tracking_timescaledb_and_alerts.sql) | [R004__rollback_tracking.sql](rollback/R004__rollback_tracking.sql) | `location_pings` (TimescaleDB hypertable), `geofences`, `tracking_alerts` |

---

## 2. Step 1: Start PostgreSQL 16 + PostGIS + TimescaleDB (Open-Source Docker)

Use the official open-source `timescale/timescaledb-ha:pg16` Docker image, which bundles **PostgreSQL 16**, **PostGIS**, and **TimescaleDB**:

```bash
docker run -d \
  --name transtrack-db \
  -e POSTGRES_USER=transtrack \
  -e POSTGRES_PASSWORD=transtrack_dev \
  -e POSTGRES_DB=transtrack \
  -p 5432:5432 \
  timescale/timescaledb-ha:pg16
```

**Verify the container is ready:**

```bash
docker exec -it transtrack-db pg_isready -U transtrack -d transtrack
```

Expected output: `localhost:5432 - accepting connections`.

---

## 3. Step 2: Run Migrations

### Option A: Using `psql` (Recommended for Beginners)

Run each migration in strict version order (`V001` -> `V004`). Using `-v ON_ERROR_STOP=1` ensures `psql` stops immediately if any statement fails (and because every script is wrapped in `BEGIN; ... COMMIT;`, a failed migration leaves zero partial tables behind).

**From PowerShell (Windows):**

```powershell
$env:PGPASSWORD = "transtrack_dev"
psql -h localhost -U transtrack -d transtrack -v ON_ERROR_STOP=1 -f docs/db/migrations/V001__init_extensions_and_identity.sql
psql -h localhost -U transtrack -d transtrack -v ON_ERROR_STOP=1 -f docs/db/migrations/V002__fleet_drivers_vehicles.sql
psql -h localhost -U transtrack -d transtrack -v ON_ERROR_STOP=1 -f docs/db/migrations/V003__marketplace_listings_requests_trips.sql
psql -h localhost -U transtrack -d transtrack -v ON_ERROR_STOP=1 -f docs/db/migrations/V004__tracking_timescaledb_and_alerts.sql
```

**Or directly inside the Docker container (works on Windows, macOS, and Linux without local `psql`):**

```bash
docker exec -i transtrack-db psql -U transtrack -d transtrack -v ON_ERROR_STOP=1 < docs/db/migrations/V001__init_extensions_and_identity.sql
docker exec -i transtrack-db psql -U transtrack -d transtrack -v ON_ERROR_STOP=1 < docs/db/migrations/V002__fleet_drivers_vehicles.sql
docker exec -i transtrack-db psql -U transtrack -d transtrack -v ON_ERROR_STOP=1 < docs/db/migrations/V003__marketplace_listings_requests_trips.sql
docker exec -i transtrack-db psql -U transtrack -d transtrack -v ON_ERROR_STOP=1 < docs/db/migrations/V004__tracking_timescaledb_and_alerts.sql
```

### Option B: Using Flyway Community Edition (Apache-2.0 Open-Source)

```bash
docker run --rm --network host \
  -v "$(pwd)/docs/db/migrations:/flyway/sql" \
  flyway/flyway:10 \
  -url=jdbc:postgresql://localhost:5432/transtrack \
  -user=transtrack \
  -password=transtrack_dev \
  migrate
```

*(On Windows PowerShell, replace `$(pwd)` with `${PWD}`.)*

---

## 4. Step 3: Verify the Schema

Connect to `psql`:

```bash
docker exec -it transtrack-db psql -U transtrack -d transtrack
```

Run these verification commands inside `psql`:

1. **Verify extensions (`pgcrypto`, `postgis`, `timescaledb`):**
   ```sql
   \dx
   ```

2. **Verify all 18 tables were created:**
   ```sql
   \dt
   ```
   Expected tables:
   - `booking_requests`, `drivers`, `geofences`, `kyc_documents`, `listing_materials`, `listing_routes`, `listings`, `location_pings`, `owner_settings`, `pods`, `shipments`, `tracking_alerts`, `trip_events`, `trips`, `user_roles`, `users`, `vehicle_driver_links`, `vehicles`.

3. **Verify PostGIS `GEOGRAPHY(Point, 4326)` and GIST indexes on `listings`:**
   ```sql
   \d+ listings
   ```

4. **Verify TimescaleDB hypertable for `location_pings`:**
   ```sql
   SELECT hypertable_name, num_dimensions
   FROM timescaledb_information.hypertables;
   ```

Type `\q` to exit `psql`.

---

## 5. Step 4: Rollback Instructions (If a Migration Fails or Needs Reset)

Always run rollback scripts in **reverse version order** (`R004` -> `R003` -> `R002` -> `R001`) so foreign-key dependencies are dropped safely.

### Rollback Only the Latest Migration (`V004`)

```bash
docker exec -i transtrack-db psql -U transtrack -d transtrack -v ON_ERROR_STOP=1 < docs/db/rollback/R004__rollback_tracking.sql
```

### Full Schema Rollback (`V004` down to `V001`)

```bash
docker exec -i transtrack-db psql -U transtrack -d transtrack -v ON_ERROR_STOP=1 < docs/db/rollback/R004__rollback_tracking.sql
docker exec -i transtrack-db psql -U transtrack -d transtrack -v ON_ERROR_STOP=1 < docs/db/rollback/R003__rollback_marketplace.sql
docker exec -i transtrack-db psql -U transtrack -d transtrack -v ON_ERROR_STOP=1 < docs/db/rollback/R002__rollback_fleet.sql
docker exec -i transtrack-db psql -U transtrack -d transtrack -v ON_ERROR_STOP=1 < docs/db/rollback/R001__rollback_identity.sql
```

**Verify rollback succeeded:**

```bash
docker exec -it transtrack-db psql -U transtrack -d transtrack -c "\dt"
```

Expected output after full rollback: `Did not find any relations.` (If you used Flyway, also run `flyway clean` or remove `flyway_schema_history` when resetting in local dev.)
