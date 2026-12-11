# Role-Separated Admin, Owner & Driver Onboarding Guide

> **Scope:** Exact boundaries between **Super Admin (`ADMIN_SUPER`)**, **Admin Operations (`ADMIN_OPS`)**, **Vehicle Owner (`OWNER`)**, **Driver (`DRIVER`)**, and **Individual Customer (`CUSTOMER`)**.

---

## 1. Role Onboarding & Responsibility Matrix

| Actor / Role | Who Creates / Onboards | Primary Responsibilities | Auth Method |
| :--- | :--- | :--- | :--- |
| **`ADMIN_SUPER`** | Seeded root admin (or existing `ADMIN_SUPER`) | Creates **`ADMIN_OPS`**, `ADMIN_FINANCE`, `ADMIN_SUPPORT`; manages Master Data & platform configs (`M05`), Partner ERP keys (`PARTNER_API`), and audit logs. **Does NOT onboard Owners or add/approve Vehicles.** | Email + BCrypt Password + **TOTP MFA** (`/admin/login`) |
| **`ADMIN_OPS`** | Created exclusively by **`ADMIN_SUPER`** | **Onboards Vehicle Owners (`OWNER`)** + Owner KYC; **adds Vehicles** & uploads all compliance documents (RC, Insurance, Permit, Fitness, PUC) to MinIO (`status = 'UNAVAILABLE'`); **verifies Driver KYC** (`VERIFIED`); monitors Control Tower. | Email + BCrypt Password + **TOTP MFA** (`/admin/login`) |
| **`ADMIN_FINANCE`** | Created exclusively by **`ADMIN_SUPER`** | Escrow holds, Owner payouts, refunds, and financial settlements (`M14`). | Email + BCrypt Password + **TOTP MFA** (`/admin/login`) |
| **`ADMIN_SUPPORT`** | Created exclusively by **`ADMIN_SUPER`** | User status (`is_active` suspension), support tickets, and claims assistance. | Email + BCrypt Password + **TOTP MFA** (`/admin/login`) |
| **`OWNER`** (Vehicle Owner) | Onboarded exclusively by **`ADMIN_OPS`** | Creates/invites **`DRIVER`** users (or selects **"I drive this vehicle myself"**), links `ACTIVE` + `VERIFIED` drivers via `vehicle_driver_links`, and toggles vehicles **`Available` / `Unavailable`** (controlling Customer visibility). | Phone-First OTP (`/owner`) |
| **`DRIVER`** (Driver) | Created or invited by **`OWNER`** (with explicit Driver consent & `ADMIN_OPS` KYC gate) | Accepts Owner invitations (can work with multiple Owners; blocked if `ON_TRIP`), completes Driver KYC, executes trips via mobile Driver App. | Phone-First OTP (Mobile Driver App) |
| **`BIZ_ADMIN`** | Onboarded by **`ADMIN_SUPER` / `ADMIN_OPS`** with `company_id` | Manages corporate team (`BIZ_BOOKER`, `BIZ_APPROVER`, `BIZ_FINANCE`, `BIZ_VIEWER`) under same `company_id`. | Phone-First OTP (`/business`) |
| **`CUSTOMER`** (Individual) | **Self-service registration** (`/` or `/customer`) | Searches **Available** vehicles, sends Booking Requests, funds Escrow, tracks live shipments. | Phone-First OTP (`CUSTOMER` default) |

---

## 2. End-to-End Governance & Onboarding Hierarchy

```mermaid
flowchart TD
    SA["ADMIN_SUPER (/admin/login + TOTP MFA)"] -->|"Creates Admin Staff"| AO["ADMIN_OPS (/admin/login + TOTP MFA)"]
    AO -->|"1. Onboards Owner Account + KYC"| OW["Vehicle Owner (OWNER)"]
    AO -->|"2. Adds Vehicle + Uploads RC/Insurance/Permit to MinIO"| VEH["Vehicle (status = UNAVAILABLE, is_verified = TRUE)"]
    OW -->|"3a. New/Existing Phone Invite OR 'I drive myself'"| REL["owner_driver_relationships (INVITED -> Explicit Consent -> ACTIVE)"]
    REL -->|"3b. Driver Completes DL KYC"| DKYC["ADMIN_OPS Verifies Driver (kyc_status = VERIFIED)"]
    DKYC -->|"4. Assigns Driver to Vehicle"| LINK["vehicle_driver_links (ACTIVE, Partial UNIQUE Lock)"]
    VEH --> LINK
    LINK -->|"5. Owner Toggles Available"| AVAIL["Vehicle AVAILABLE / LISTED -> Visible to Customers"]
```

---

## 3. Detailed Rules by Workflow

### 3.1 `ADMIN_SUPER` Creating `ADMIN_OPS` (and Other Admin Staff)
- Only `ADMIN_SUPER` can provision `ADMIN_OPS`, `ADMIN_FINANCE`, `ADMIN_SUPPORT`, or another `ADMIN_SUPER`.
- Generates a BCrypt password hash + 160-bit Base32 `totp_secret` (`mfa_enabled = TRUE`) and renders a QR code for Google/Microsoft Authenticator.
- `ADMIN_SUPER` has no vehicle onboarding or vehicle approval controls.

### 3.2 `ADMIN_OPS` Onboarding Vehicle Owners & Vehicles
1. **Owner Registration:** `ADMIN_OPS` registers the Vehicle Owner (`users.phone UNIQUE`, `user_roles.role = 'OWNER'`) and uploads Owner KYC docs to MinIO.
2. **Vehicle & Document Onboarding:** `ADMIN_OPS` adds the Owner's vehicles (`registration_no UNIQUE`, `category_code`, `body_type_code`, `capacity_kg`, `capacity_m3`, PostGIS `home_base_point`) and uploads RC, Insurance, Permit, Fitness, and PUC documents to MinIO.
3. **Default Hidden State:** Every newly added vehicle is saved with `status = 'UNAVAILABLE'` and `is_verified = TRUE`. It does **not** display to Customers until the Owner marks it `Available`.

### 3.3 `OWNER` Creating / Inviting Drivers (12 Core Rules)
1. **Unique Phone (`users.phone UNIQUE`):** Duplicate user accounts are never created.
2. **New Phone:** Atomically creates `users` + `DRIVER` in `user_roles` + 1:1 `drivers` profile + `owner_driver_relationships`.
3. **Existing Phone:** Sends an OTP / Driver App invitation (`status = 'INVITED'`) to the existing user.
4. **Driver Consent:** Relationship becomes `ACTIVE` **only after explicit Driver acceptance**.
5. **Owner-Driver ("I drive this vehicle myself"):** Reuses the Owner's account (`OWNER` + `DRIVER` roles), ensures 1:1 `drivers` profile, and creates an `ACTIVE` self-relationship (`is_self_driver = TRUE`).
6. **Multiple Owners:** One Driver can hold `ACTIVE` relationships with multiple Owners (`UNIQUE (owner_id, driver_id)`).
7. **Active Trip Guard:** Relationship activation and vehicle assignment are blocked (`409 ERR-FLT-DRIVER_ON_TRIP`) if the Driver is currently `ON_TRIP` for another Owner.
8. **Assignment Gate:** `vehicle_driver_links` requires an `ACTIVE` relationship for that Owner and an eligible Driver.
9. **KYC Gate:** Driver must have `drivers.kyc_status = 'VERIFIED'` before trip/listing assignment.
10. **4-Table Schema:** `users`, `drivers` (1:1 Profile), `owner_driver_relationships` (M:N Relationship), `vehicle_driver_links` (Assignment).
11. **Owner Isolation:** Owners cannot read, modify, or transfer another Owner's relationships or assignments.
12. **Concurrency:** `@Transactional` + `SELECT ... FOR UPDATE` + `@Version` + partial unique indexes (`WHERE status = 'ACTIVE'`) prevent simultaneous assignments.

### 3.4 `OWNER` Toggling Vehicle `Available` / `Unavailable`
- In the Owner Portal (`/owner`), the Owner toggles an onboarded vehicle **`Available`** (confirming location, `FTL`/`PTL`, and rate) once a `VERIFIED` Driver is assigned.
- **Only `Available` (`AVAILABLE`/`LISTED`) vehicles appear in Customer search.**
- Toggling **`Unavailable`** immediately hides/pauses the vehicle from Customer search (blocked while `BOOKED` or `ON_TRIP`).
