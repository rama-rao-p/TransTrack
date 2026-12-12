# Role-Separated Admin, Owner & Driver Onboarding Guide

> **Scope:** Exact boundaries between **Super Admin (`ADMIN_SUPER`)**, **Admin Operations (`ADMIN_OPS`)**, **Vehicle Owner (`OWNER`)**, **Driver (`DRIVER`)**, and **Individual Customer (`CUSTOMER`)**.

---

## 1. Role Onboarding & Responsibility Matrix

| Actor / Role | Who Creates / Onboards | Primary Responsibilities | Auth Method |
| :--- | :--- | :--- | :--- |
| **`ADMIN_SUPER`** | Seeded root admin (or existing `ADMIN_SUPER`) | Creates **`ADMIN_OPS`**, `ADMIN_FINANCE`, `ADMIN_SUPPORT`, `BIZ_ADMIN` with `username` + initial password (`must_change_password = TRUE`); activates/deactivates or permanently terminates users; manages Master Data & platform configs (`M05`), Partner ERP keys (`PARTNER_API`), and audit logs. **Does NOT onboard Owners or add/approve Vehicles.** | Unified Username/Email + BCrypt Password + **TOTP MFA** (`/` or `/admin/login` -> `/admin/dashboard.html`) |
| **`ADMIN_OPS`** | Created exclusively by **`ADMIN_SUPER`** | **Onboards Vehicle Owners (`OWNER`)** + Owner KYC; **adds Vehicles** & uploads all 5 compliance documents (RC, Insurance, Permit, Fitness, PUC) to MinIO (`status = 'UNAVAILABLE'`); **verifies Driver KYC** (`APPROVED`); monitors Control Tower. | Username/Email + BCrypt Password (+ TOTP MFA) on `/` -> instant redirect to `/admin/dashboard.html` + **Change Password** |
| **`ADMIN_FINANCE`** | Created exclusively by **`ADMIN_SUPER`** | Escrow holds, Owner payouts, refunds, and financial settlements (`M14`). | Username/Email + BCrypt Password (+ TOTP MFA) on `/` -> `/admin/dashboard.html` + **Change Password** |
| **`ADMIN_SUPPORT`** | Created exclusively by **`ADMIN_SUPER`** | User status (`is_active` suspension), support tickets, and claims assistance. | Username/Email + BCrypt Password (+ TOTP MFA) on `/` -> `/admin/dashboard.html` + **Change Password** |
| **`OWNER`** (Vehicle Owner) | Onboarded exclusively by **`ADMIN_OPS`** | Creates/invites **`DRIVER`** users (or selects **"I drive this vehicle myself"**), links `ACTIVE` + `APPROVED` drivers via `vehicle_driver_links`, and toggles vehicles **`Available` / `Unavailable`** (controlling Customer visibility). | Username + Password on `/` -> `/owner/dashboard.html` (+ **Change Password**) or Phone OTP |
| **`DRIVER`** (Driver) | Created or invited by **`OWNER`** (with explicit Driver consent & `ADMIN_OPS`/SARATHI KYC gate) | Accepts Owner invitations (can work with multiple Owners; blocked if `ON_TRIP`), completes Driver KYC, executes trips via mobile Driver App. | Phone-First OTP (Mobile Driver App) |
| **`BIZ_ADMIN`** | Onboarded by **`ADMIN_SUPER`** with `company_id` | Manages corporate team (`BIZ_BOOKER`, `BIZ_APPROVER`, `BIZ_FINANCE`, `BIZ_VIEWER`) under same `company_id`. | Username + Password on `/` -> instant redirect to `/business/dashboard.html` + **Change Password** |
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

### 3.1 `ADMIN_SUPER` Enrolling Users, Unified Login Redirect & Self-Service Change Password
- Only `ADMIN_SUPER` can provision `ADMIN_OPS`, `ADMIN_FINANCE`, `ADMIN_SUPPORT`, another `ADMIN_SUPER`, `BIZ_ADMIN`, or `PARTNER_API` (and permanently terminate accounts via `DELETE /api/v1/admin/users/{userId}`).
- Stores a unique `username` (and/or `email`), BCrypt `password_hash`, and **`must_change_password = TRUE`** (plus 160-bit Base32 `totp_secret` + Authenticator QR for `ADMIN_*`).
- **Unified Sign-In & Zero-Waste HTML Navigation:** When any enrolled user signs in on the Customer Login page (`/`) using their **Username & Password** (`POST /api/v1/auth/login/credentials`), the backend verifies their database credentials, resolves `user_roles`, and navigates **immediately without delay** to their role's HTML page (`/admin/dashboard.html`, `/business/dashboard.html`, `/owner/dashboard.html`, or `/customer/dashboard.html`).
- **Change Password Option:** Because the initial password was created by the Admin (`must_change_password = TRUE`), the user is immediately offered a **Change Password** option (`POST /api/v1/auth/password/change`) on their portal to set their own private BCrypt password (`must_change_password = FALSE`, `password_changed_at = NOW()`).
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
