# TransTrack — End-to-End Platform Workflow & Architecture Guide

> **100% Open-Source Goods Transport, Vehicle Marketplace, Return-Load & Live GPS Tracking Platform**  
> **Stack:** Java 21 + Spring Boot 3.x (Spring Modulith + Quartz) · PostgreSQL 16 + PostGIS + TimescaleDB · Redis 7 · Apache Kafka · MinIO · OpenStreetMap + OSRM + Nominatim · React 18 / Flutter 3.x

---

## 1. Core Access & Role-Separated Governance Model

TransTrack enforces strict role separation across **Customer**, **Super Admin**, **Admin Operations**, **Vehicle Owner**, and **Driver**:

1. **Individual Customer (`CUSTOMER`) & Unified Login Entry (`/`):**
   - Self-service individual Customers register and sign in via phone-first OTP (`/` / `/customer`), keeping `users.phone` strictly `UNIQUE`, and complete their profile with **First Name**, **Last Name**, **PIN Code**, and **Street Address** (auto-detected via GPS + OpenStreetMap Nominatim reverse geocoding or PIN lookup, or entered manually).
   - **Unified Enrolled-User Credential Sign-In on Customer Login (`/`):** Users enrolled by `ADMIN_SUPER` (or `ADMIN_OPS`) have their **Username & Admin-created Password** (`must_change_password = TRUE`) stored in `users`. When they log in on the Customer Login page (`/`) via `POST /api/v1/auth/login/credentials`, the platform verifies their database credentials (+ TOTP MFA if enabled), identifies their role from `user_roles`, **navigates directly without delay to their respective HTML page** (`/admin/dashboard.html`, `/business/dashboard.html`, `/owner/dashboard.html`, or `/customer/dashboard.html`), and provides a **Change Password** option (`POST /api/v1/auth/password/change`) so they can replace the Admin-assigned password.
   - Customers search **only vehicles marked `Available` by Vehicle Owners**, send Booking Requests, fund Escrow, and track shipments live.

2. **Super Admin (`ADMIN_SUPER`) — Platform & Admin Governance:**
   - Authenticates with **Username/Email + BCrypt Password + RFC 6238 TOTP MFA** and routes directly to `/admin/dashboard.html`.
   - Creates and manages **`ADMIN_OPS`** (plus `ADMIN_FINANCE`, `ADMIN_SUPPORT`, and `BIZ_ADMIN`) with unique `username` + temporary BCrypt password (`must_change_password = TRUE`), activates/deactivates or permanently terminates accounts (`DELETE /api/v1/admin/users/{userId}`), and manages Master Data & operational timeouts (`M05`), Partner ERP keys (`PARTNER_API`), and audit logs.
   - **Does NOT** onboard Vehicle Owners or add/approve Vehicles directly.

3. **Admin Operations (`ADMIN_OPS`) — Owner & Vehicle Onboarding + Driver KYC:**
   - Provisioned by `ADMIN_SUPER` (logs in at `/admin/login` with Email + Password + TOTP MFA).
   - **Onboards Vehicle Owners (`OWNER`)** and uploads Owner KYC documents to private **MinIO** storage.
   - **Adds Vehicles** under each Owner with PostGIS `home_base_point` and uploads all required compliance documents (**RC, Insurance, Permit, Fitness, PUC**) to MinIO. Vehicles start as **`UNAVAILABLE`** (`is_verified = TRUE`) and remain hidden from Customers until enabled by the Owner.
   - Reviews and verifies **Driver KYC** (`drivers.kyc_status = 'VERIFIED'`).

4. **Vehicle Owner (`OWNER`) — Driver Onboarding, Assignment & Availability Toggle:**
   - Onboarded by `ADMIN_OPS`; logs into `/owner` via Phone OTP.
   - **Creates or Invites Drivers (`DRIVER`)** under their fleet (or selects **"I drive this vehicle myself"** for Owner-Driver mode).
   - Links eligible, KYC-verified Drivers to Vehicles via `vehicle_driver_links`.
   - **Toggles Vehicles `Available` / `Unavailable`**: **only once the Owner enables `Available` does the vehicle display to Customers**.

---

## 2. The 12 Driver & Database Architecture Invariants

1. **`users.phone` UNIQUE:** Never create duplicate user accounts across any role.
2. **New Phone Number:** Creating a Driver with a new phone atomically creates `users` + `DRIVER` in `user_roles` + 1:1 `drivers` (Driver Profile) + `owner_driver_relationships`.
3. **Existing Phone Number:** Sends an OTP / Driver App invitation (`status = 'INVITED'`) to the existing `users` record instead of duplicating accounts.
4. **Explicit Driver Consent:** Links a Driver to a new Owner (`status = 'ACTIVE'`) **only after explicit Driver acceptance**.
5. **Owner-Driver ("I drive this vehicle myself"):** Reuses the Owner's same `users` account (`OWNER` + `DRIVER` roles), ensures 1:1 `drivers` profile, and creates an `ACTIVE` self-relationship (`is_self_driver = TRUE`).
6. **Multiple Owners Supported:** One Driver Profile can work with **multiple Owners** through separate accepted rows in `owner_driver_relationships` (`UNIQUE (owner_id, driver_id)`).
7. **Active Trip Check:** Blocks new relationship activation (and blocks vehicle assignment) if the Driver is currently `ON_TRIP` for another Owner.
8. **Vehicle Assignment Eligibility:** Assignment (`vehicle_driver_links`) is permitted **only** when `owner_driver_relationships.status = 'ACTIVE'` for that Owner and the Driver is eligible.
9. **Mandatory KYC Verification:** Driver must complete KYC (`drivers.kyc_status = 'VERIFIED'`) before trip/active listing assignment.
10. **4-Table Normalized Schema (`V001` + `V002`):** Separate records for **`users`** (User Account), **`drivers`** (1:1 Driver Profile), **`owner_driver_relationships`** (M:N Owner-Driver Relationship), and **`vehicle_driver_links`** (Vehicle-Driver Assignment).
11. **Strict Security Isolation:** Prevents Owners from viewing, modifying, or transferring another Owner's driver relationships or vehicle assignments (`owner_id == currentUser.id`).
12. **Concurrency & Locking:** Uses `@Transactional`, `SELECT ... FOR UPDATE`, JPA `@Version`, and PostgreSQL partial unique indexes (`WHERE status = 'ACTIVE'`) on `vehicle_driver_links(vehicle_id)` and `vehicle_driver_links(driver_id)` to prevent simultaneous or duplicate assignments.

---

## 2B. Compliance, Availability, Race-Condition & Expiry Guarantees

### A. Driver License Verification (`M03`, `M04`)
- Owner enters Driver details and sends an invitation -> Driver uploads **DL photo**, **unique `license_number`**, and **valid `license_expiry`** to private **MinIO**.
- Verified automatically through **SARATHI API** where available (`AUTO_VERIFIED` -> `APPROVED`); otherwise routed to **`ADMIN_OPS` for manual verification**.
- Only **`APPROVED` and non-expired** Drivers can receive trips. Admin can mark a Driver **`SUSPENDED`** for compliance violations, blocking trip dispatch immediately.

### B. 6-Point Vehicle Availability Validation (`M04`, `M06`)
- Newly registered vehicles start as **`UNAVAILABLE`**. When the Owner clicks **Make Available**, the backend checks:
  1. **RC, Insurance, Permit, Fitness, and PUC** are `APPROVED` and valid (`expires_at >= CURRENT_DATE`),
  2. **Active Driver** is linked (`vehicle_driver_links.status = 'ACTIVE'`),
  3. **Driver KYC is `APPROVED`** and non-expired,
  4. **Current vehicle location** is provided,
  5. **`FTL` / `PTL` selection** is provided,
  6. **Freight rate and capacity** are configured.
- Publishes/activates the listing if all 6 pass, or returns `422` with **`missingRequirements[]`** showing every exact missing item.

### C. Booking & Availability Race-Condition Guards (`M04`, `M06`, `M08`)
- `@Transactional` + `SELECT ... FOR UPDATE` + JPA `@Version`, **rechecking status before every critical operation**.
- **`FTL`:** Blocks `UNAVAILABLE` during `BOOKED` or `ON_TRIP`, and automatically hides the listing once `BOOKED`.
- **`PTL`:** Toggling `Unavailable` pauses new bookings (`PAUSED`) while allowing existing accepted shipments to finish.

### D. Document Expiry Automation (`JOB-08 DocumentExpiryReminderJob`)
- Daily Quartz job sends **30, 15, and 7-day** reminders to **both `OWNER` and `ADMIN_OPS`**.
- On expiry: marks document **`EXPIRED`**, sets `vehicles.is_verified = FALSE`, **automatically pauses active Customer listings (`PAUSED`)**, and requires renewed documents + `ADMIN_OPS` approval before republishing.

---

## 3. End-to-End Workflow Diagram

```mermaid
flowchart TD
    subgraph SuperAdmin["1. Super Admin (ADMIN_SUPER)"]
        SA1["Login (/admin/login: Email + Password + TOTP MFA)"] --> SA2["Create ADMIN_OPS + Manage Master Data & Configs"]
    end

    subgraph AdminOps["2. Admin Operations (ADMIN_OPS)"]
        SA2 --> AO1["Onboard Vehicle Owner (OWNER) + Owner KYC"]
        AO1 --> AO2["Register Vehicle + Upload RC/Insurance/Permit to MinIO"]
        AO2 --> AO3["Vehicle Saved as UNAVAILABLE (Hidden from Customers)"]
        AO4["Verify Driver KYC (DL + ID -> VERIFIED)"]
    end

    subgraph OwnerFlow["3. Vehicle Owner (OWNER) & Driver Consent"]
        AO1 --> OW1["Add Driver: New Phone / Existing Phone Invite / 'I drive myself'"]
        OW1 --> DR1["Driver Accepts Consent (Blocked if ON_TRIP) + Completes KYC"]
        DR1 --> AO4
        AO4 --> OW2["Assign ACTIVE + VERIFIED Driver via vehicle_driver_links"]
        AO3 --> OW2
        OW2 --> OW3["Toggle Vehicle AVAILABLE (Location, FTL/PTL, Rate)"]
    end

    subgraph MarketplaceAndTrip["4. Customer Booking, Live GPS & Return-Load"]
        OW3 --> CU1["Customer Self-Registers (OTP) & Searches Available Vehicles"]
        CU1 --> CU2["Send Booking Request -> Owner Decides (Accept / 30m Hold / Counter / Reject)"]
        CU2 --> TR1["Atomic Accept (SELECT FOR UPDATE + @Version) -> Escrow Funded"]
        TR1 --> TR2["Driver App: Pickup OTP -> Batch GPS (/pings -> Redis/Kafka/TimescaleDB/STOMP)"]
        TR2 --> TR3["Delivery OTP + POD (MinIO) -> Escrow Released -> AVAILABLE_FOR_RETURN_LOAD"]
    end
```

---

## 4. Repository & Documentation Map

- **Architecture:** [docs/HLD.md](docs/HLD.md) · [docs/LLD.md](docs/LLD.md) · [docs/diagrams/](docs/diagrams)
- **Admin & Role Governance:** [docs/SUPER_ADMIN_USER_CREATION_GUIDE.md](docs/SUPER_ADMIN_USER_CREATION_GUIDE.md)
- **Database Migrations & Rollbacks:** [docs/db/migrations/](docs/db/migrations) (`V001`–`V004`) · [src/main/resources/db/migration/](src/main/resources/db/migration) (`V001`, `V005`, `V006`)
- **User Stories (All 77 Stories, `M01`–`M25`):**
  - [01_Core_Onboarding_and_Fleet_Stories.md](docs/user-stories/01_Core_Onboarding_and_Fleet_Stories.md) (`M01`–`M05`)
  - [02_Marketplace_Trips_and_Tracking_Stories.md](docs/user-stories/02_Marketplace_Trips_and_Tracking_Stories.md) (`M06`–`M13`)
  - [03_Financials_B2B_Admin_and_Reports_Stories.md](docs/user-stories/03_Financials_B2B_Admin_and_Reports_Stories.md) (`M14`–`M25`)
- **Module LLDs & Prototypes:** [LLD/Backend/](LLD/Backend) · [LLD/Web/](LLD/Web) · [LLD/Mobile/](LLD/Mobile) · [LLD/Services/](LLD/Services)

---

## 5. Running Locally (`local` Profile)

```powershell
mvn clean test
mvn clean package
java -jar target\transtrack-core-0.1.0-SNAPSHOT.jar --spring.profiles.active=local
```

- **Customer Auth & Onboarding UI:** `http://localhost:8080/`
- **Admin Login (MFA):** `http://localhost:8080/admin/login`
- **Health Check:** `http://localhost:8080/actuator/health`
