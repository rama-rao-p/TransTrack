# TransTrack User Stories: Core Onboarding & Fleet (`M01`–`M05`)

> **Scope:** `M01-Identity`, `M02-Profile`, `M03-KYC`, `M04-Fleet`, `M05-MasterData`  
> **Architecture Alignment:** `docs/HLD.md` & `docs/LLD.md` (100% Open-Source Stack: Java 21 + Spring Boot 3.x Modulith, PostgreSQL 16 + PostGIS, Redis 7, Apache Kafka, MinIO)  
> **Total Stories:** 20 (4 stories per module)

---

## Summary Index

| Story ID | Module | Title | Priority | Points | Target Portal / App |
| :--- | :--- | :--- | :--- | :---: | :--- |
| `US-M01-01` | M01-Identity | Phone-First OTP Generation & Rate Limiting | `P0 - MVP` | 3 | Customer, Owner, Driver |
| `US-M01-02` | M01-Identity | Phone-First User Registration & Role Assignment | `P0 - MVP` | 5 | Customer, Owner, Driver |
| `US-M01-03` | M01-Identity | Multi-Role Context Switching (Owner-Driver & Business) | `P0 - MVP` | 5 | Owner, Driver, Customer |
| `US-M01-04` | M01-Identity | Account Deactivation & Partner API Key Access | `P1` | 3 | Admin, Customer |
| `US-M02-01` | M02-Profile | View & Update Personal Profile | `P0 - MVP` | 2 | Customer, Owner, Driver |
| `US-M02-02` | M02-Profile | Owner-Driver Self-Enrollment Profile | `P0 - MVP` | 3 | Owner, Driver |
| `US-M02-03` | M02-Profile | Corporate Business Profile & B2B Role Setup | `P1` | 5 | Customer, Admin |
| `US-M02-04` | M02-Profile | Driver Profile & Rating Summary View | `P2` | 2 | Driver, Owner |
| `US-M03-01` | M03-KYC | Upload Owner & Driver KYC Documents to MinIO | `P0 - MVP` | 5 | Owner, Driver |
| `US-M03-02` | M03-KYC | Upload Vehicle Registration & Compliance Documents | `P0 - MVP` | 3 | Owner |
| `US-M03-03` | M03-KYC | Admin KYC Review, Approval & Rejection | `P0 - MVP` | 5 | Admin |
| `US-M03-04` | M03-KYC | KYC Gate Enforcement on Listings & Driver Dispatch | `P0 - MVP` | 3 | Owner, Driver |
| `US-M04-01` | M04-Fleet | Register Vehicle with PostGIS Home Base | `P0 - MVP` | 5 | Owner |
| `US-M04-02` | M04-Fleet | Invite Hired Driver by Phone & Link User Account | `P0 - MVP` | 5 | Owner, Driver |
| `US-M04-03` | M04-Fleet | Assign Driver to Vehicle via `vehicle_driver_links` | `P0 - MVP` | 5 | Owner |
| `US-M04-04` | M04-Fleet | Manage Vehicle Lifecycle Status (Maintenance & Inactive) | `P1` | 3 | Owner |
| `US-M05-01` | M05-MasterData | Manage Vehicle Categories & Body Types | `P0 - MVP` | 3 | Admin |
| `US-M05-02` | M05-MasterData | Manage Cargo Material Types & POD Remark Codes | `P1` | 2 | Admin |
| `US-M05-03` | M05-MasterData | Configure Platform Operational Timeouts & Geofence Defaults | `P1` | 3 | Admin |
| `US-M05-04` | M05-MasterData | Cached Master Data Lookup for Portals & Mobile Apps | `P0 - MVP` | 2 | Customer, Owner, Driver |

---

## Module M01: Identity & Authentication (`M01-Identity`)

### US-M01-01: Phone-First OTP Generation & Rate Limiting
- **Story ID:** `US-M01-01`
- **Title & Priority:** Phone-First OTP Generation & Rate Limiting (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Customer, Owner, Driver
- **User Story:** As a prospective or returning user (Customer, Vehicle Owner, or Driver), I want to request a one-time password (OTP) using my phone number, so that I can securely register or log in without remembering a password.
- **Acceptance Criteria:**
  - **Given** a user is on the login or registration screen of any portal/app and enters a valid phone number with purpose `REGISTER` or `LOGIN`,
  - **When** the client calls `POST /api/v1/auth/otp/send`,
  - **Then** the system generates a 6-digit OTP, stores its hashed value with a short TTL in Redis 7, dispatches the SMS/notification via the Notification Service, and returns `200 OK`.
  - **Given** a user or IP exceeds the allowed OTP request threshold within the cooldown window,
  - **When** `POST /api/v1/auth/otp/send` is called again,
  - **Then** Redis rate-limiting rejects the request with `429 Too Many Requests` and a standardized error envelope `{ "code": "...", "message": "...", "traceId": "..." }`.
- **Technical Notes:**
  - **API Endpoint:** `POST /api/v1/auth/otp/send` (Public, `REGISTER` / `LOGIN`)
  - **DB / Cache:** Redis 7 (OTP hash + TTL + rate-limit counter); `users` table checked for existence on `LOGIN`.
  - **Validation Rules:** `phone` must be non-empty (`VARCHAR(20)`), E.164 or normalized format; purpose must be `REGISTER` or `LOGIN`; Traefik + Redis enforce rate limits.

---

### US-M01-02: Phone-First User Registration & Role Assignment
- **Story ID:** `US-M01-02`
- **Title & Priority:** Phone-First User Registration & Role Assignment (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Customer, Owner, Driver
- **User Story:** As a new user, I want to complete phone-first registration with my full name and selected role, so that my account is created and I receive a JWT to access my portal or app.
- **Acceptance Criteria:**
  - **Given** a user has a valid, unconsumed OTP for `REGISTER`,
  - **When** the client submits `POST /api/v1/auth/register` with `phone`, `otp`, `full_name`, optional `email`, and initial `role` (`CUSTOMER`, `OWNER`, or `DRIVER`),
  - **Then** the system inserts a row into `users` (`is_active = TRUE`), inserts a row into `user_roles` (`user_id`, `role`, `company_id = NULL`), and returns `201 Created` with a signed JWT containing the user's roles.
  - **Given** the submitted `phone` already exists in `users`,
  - **When** `POST /api/v1/auth/register` is called,
  - **Then** the system rejects the request with `409 Conflict` due to the `users.phone` `UNIQUE` constraint.
- **Technical Notes:**
  - **API Endpoint:** `POST /api/v1/auth/register` (Public)
  - **DB Tables:** `users` (`id`, `phone` UNIQUE, `email`, `full_name`, `is_active`, `created_at`), `user_roles` (`id`, `user_id`, `role`, `company_id`, `granted_at`, `UNIQUE (user_id, role, company_id)`).
  - **Validation Rules:** Verify OTP against Redis before DB write; `full_name` (`VARCHAR(120)`) and `phone` (`VARCHAR(20)`) are `NOT NULL`; transactional write to `users` and `user_roles`.

---

### US-M01-03: Multi-Role Context Switching (Owner-Driver & Business)
- **Story ID:** `US-M01-03`
- **Title & Priority:** Multi-Role Context Switching (Owner-Driver & Business) (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Owner, Driver, Customer
- **User Story:** As a user with multiple roles in `user_roles` (such as an Owner-Driver holding both `OWNER` and `DRIVER`, or a corporate user holding `BIZ_BOOKER` and `BIZ_APPROVER`), I want my JWT to carry all my assigned roles so that I can switch contexts seamlessly across portals and apps.
- **Acceptance Criteria:**
  - **Given** a user has multiple rows in `user_roles` (e.g., `OWNER` and `DRIVER` for an Owner-Driver, or `BIZ_*` with a `company_id`),
  - **When** the user authenticates via OTP login,
  - **Then** `JwtTokenProvider` embeds the complete list of granted roles (and `company_id` where applicable) in the JWT claims.
  - **Given** an Owner-Driver is logged into the Owner App (`OWNER` context) and switches to the Driver App (`DRIVER` context),
  - **When** the Driver App calls driver-only endpoints (such as `POST /api/v1/trips/{tripId}/pickup/confirm` or `POST /api/v1/tracking/trips/{tripId}/pings`),
  - **Then** Spring Security authorizes the request using the `DRIVER` role claim without requiring a second phone number or separate account.
- **Technical Notes:**
  - **API Endpoint:** `POST /api/v1/auth/otp/verify` / `GET /api/v1/auth/me` (Authenticated)
  - **DB Tables:** `users`, `user_roles` (`UNIQUE (user_id, role, company_id)`).
  - **Validation Rules:** `role` must be one of `CUSTOMER`, `OWNER`, `DRIVER`, `BIZ_*`, `ADMIN_*`, `PARTNER_API`; Driver App endpoints enforce `DRIVER` role and resource ownership (`trips.driver_id`).

---

### US-M01-04: Account Deactivation & Partner API Key Access
- **Story ID:** `US-M01-04`
- **Title & Priority:** Account Deactivation & Partner API Key Access (`P1`) | **Story Points:** `3` | **Target Portal/App:** Admin, Customer
- **User Story:** As a Platform Admin, I want to deactivate compromised or suspended user accounts and issue scoped `PARTNER_API` credentials for Business ERPs, so that platform security and B2B integrations are strictly controlled.
- **Acceptance Criteria:**
  - **Given** an `ADMIN_SUPER` or `ADMIN_SUPPORT` sets `users.is_active = FALSE` for a user,
  - **When** that user attempts to request an OTP for `LOGIN` or use an existing session,
  - **Then** the system denies authentication and invalidates active Redis session state.
  - **Given** a corporate account is approved for ERP integration,
  - **When** an admin grants `PARTNER_API` in `user_roles` with the corporate `company_id`,
  - **Then** the Partner ERP can authenticate programmatic booking and tracking calls using scoped HMAC/API keys.
- **Technical Notes:**
  - **API Endpoint:** `PATCH /api/v1/admin/users/{userId}/status` (`ADMIN_SUPER`, `ADMIN_SUPPORT`), `POST /api/v1/admin/partners/keys` (`ADMIN_SUPER`)
  - **DB Tables:** `users` (`is_active`), `user_roles` (`role = 'PARTNER_API'`, `company_id`).
  - **Validation Rules:** `is_active` defaults to `TRUE`; `PARTNER_API` requests must carry valid HMAC signature/API key mapped to `company_id`.

---

## Module M02: User & Business Profile (`M02-Profile`)

### US-M02-01: View & Update Personal Profile
- **Story ID:** `US-M02-01`
- **Title & Priority:** View & Update Personal Profile (`P0 - MVP`) | **Story Points:** `2` | **Target Portal/App:** Customer, Owner, Driver
- **User Story:** As an authenticated user, I want to view and update my full name and email address, so that my contact details on booking requests, invoices, and trip records stay accurate.
- **Acceptance Criteria:**
  - **Given** an authenticated user accesses their profile in the Customer, Owner, or Driver portal/app,
  - **When** they submit updated `full_name` and `email` via the profile update endpoint,
  - **Then** the system updates `users.full_name` and `users.email` and returns `200 OK` with the updated profile.
  - **Given** a user attempts to overwrite `users.phone` directly in the profile update payload,
  - **When** the request is processed,
  - **Then** the system ignores or rejects direct `phone` mutation because `users.phone` is the primary identity key (`UNIQUE`) requiring OTP re-verification.
- **Technical Notes:**
  - **API Endpoint:** `GET /api/v1/profile`, `PATCH /api/v1/profile` (Authenticated)
  - **DB Tables:** `users` (`full_name`, `email`, `phone`).
  - **Validation Rules:** `full_name` max 120 chars, non-blank; `email` nullable, valid email format if provided (max 255 chars).

---

### US-M02-02: Owner-Driver Self-Enrollment Profile
- **Story ID:** `US-M02-02`
- **Title & Priority:** Owner-Driver Self-Enrollment Profile (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Owner, Driver
- **User Story:** As a Vehicle Owner who drives my own truck, I want to enroll myself as an Owner-Driver, so that I can manage my vehicles as an `OWNER` and execute trips in the mobile Driver App as a `DRIVER`.
- **Acceptance Criteria:**
  - **Given** an authenticated user with the `OWNER` role in `user_roles` submits their driving `license_number` to enroll as an Owner-Driver,
  - **When** the enrollment request is processed,
  - **Then** the system creates a row in `drivers` with `user_id = currentUser.id`, `owner_id = currentUser.id`, `full_name = users.full_name`, `phone = users.phone`, and `kyc_status = 'PENDING'`, and inserts `(currentUser.id, 'DRIVER', NULL)` into `user_roles`.
  - **Given** the submitted `license_number` already exists in `drivers`,
  - **When** enrollment is attempted,
  - **Then** the system returns `409 Conflict` enforcing `drivers.license_number` `UNIQUE`.
- **Technical Notes:**
  - **API Endpoint:** `POST /api/v1/profile/owner-driver` (`OWNER`)
  - **DB Tables:** `drivers` (`user_id`, `owner_id`, `full_name`, `phone`, `license_number`, `kyc_status`), `user_roles`.
  - **Validation Rules:** `license_number` (`VARCHAR(50)`) must be unique; `user_roles` unique constraint prevents duplicate `DRIVER` role rows.

---

### US-M02-03: Corporate Business Profile & B2B Role Setup
- **Story ID:** `US-M02-03`
- **Title & Priority:** Corporate Business Profile & B2B Role Setup (`P1`) | **Story Points:** `5` | **Target Portal/App:** Customer, Admin
- **User Story:** As a Business Admin (`BIZ_ADMIN`), I want to set up my corporate profile and assign B2B roles (`BIZ_BOOKER`, `BIZ_APPROVER`, `BIZ_FINANCE`, `BIZ_VIEWER`) under our `company_id`, so that our organization can enforce approval workflows on booking requests.
- **Acceptance Criteria:**
  - **Given** a corporate account is onboarded with a `company_id`,
  - **When** a `BIZ_ADMIN` invites or assigns an employee by `phone` to a role (`BIZ_BOOKER`, `BIZ_APPROVER`, `BIZ_FINANCE`, or `BIZ_VIEWER`),
  - **Then** the system inserts a row in `user_roles` with `(user_id, role, company_id)` so the user can access `/business` with scoped permissions.
  - **Given** a user already holds that exact `(user_id, role, company_id)` combination,
  - **When** the assignment is repeated,
  - **Then** the system handles the `UNIQUE (user_id, role, company_id)` constraint gracefully (`409 Conflict` or idempotent no-op).
- **Technical Notes:**
  - **API Endpoint:** `POST /api/v1/business/members` (`BIZ_ADMIN`, `ADMIN_SUPER`)
  - **DB Tables:** `users`, `user_roles` (`user_id`, `role`, `company_id`).
  - **Validation Rules:** Only `BIZ_ADMIN` of the same `company_id` (or `ADMIN_*`) may grant `BIZ_*` roles; `company_id` is mandatory for `BIZ_*` roles.

---

### US-M02-04: Driver Profile & Rating Summary View
- **Story ID:** `US-M02-04`
- **Title & Priority:** Driver Profile & Rating Summary View (`P2`) | **Story Points:** `2` | **Target Portal/App:** Driver, Owner
- **User Story:** As a Driver or Vehicle Owner, I want to view the driver's profile including KYC status, license number, and cumulative rating, so that fleet readiness and driver performance are transparent.
- **Acceptance Criteria:**
  - **Given** a `drivers` record exists with `kyc_status` (`PENDING`, `VERIFIED`, or `REJECTED`) and `rating` (default `5.00`),
  - **When** the Driver views their profile in the Driver App or the Owner views the driver in `/owner`,
  - **Then** the system returns the driver's `full_name`, `phone`, `license_number`, `kyc_status`, `rating`, and currently active `vehicle_driver_links`.
- **Technical Notes:**
  - **API Endpoint:** `GET /api/v1/drivers/{driverId}` (`OWNER` owning the driver, or `DRIVER` matching `drivers.user_id`)
  - **DB Tables:** `drivers`, `vehicle_driver_links`, `vehicles`.
  - **Validation Rules:** Resource ownership check: `drivers.owner_id == currentUser.id` OR `drivers.user_id == currentUser.id`.

---

## Module M03: KYC & Verification Gates (`M03-KYC`)

### US-M03-01: Upload Owner & Driver KYC Documents to MinIO
- **Story ID:** `US-M03-01`
- **Title & Priority:** Upload Owner & Driver KYC Documents to MinIO (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Owner, Driver
- **User Story:** As a Vehicle Owner or Driver, I want to securely upload my identity and driving license documents to private object storage, so that Platform Admins can verify my eligibility.
- **Acceptance Criteria:**
  - **Given** an authenticated `OWNER` or `DRIVER` requests to upload a KYC document (e.g., Driver License, ID Proof),
  - **When** the client requests an upload slot,
  - **Then** the Core Service generates a short-lived pre-signed URL for a private **MinIO** bucket and records the document reference.
  - **Given** the Driver uploads their license document,
  - **When** the upload completes,
  - **Then** the corresponding `drivers.kyc_status` remains `PENDING` until reviewed by an Admin.
- **Technical Notes:**
  - **API Endpoint:** `POST /api/v1/kyc/upload-url`, `POST /api/v1/kyc/submit` (`OWNER`, `DRIVER`)
  - **DB / Storage:** MinIO (private bucket, short-lived pre-signed URLs); `drivers` (`kyc_status`).
  - **Validation Rules:** Restrict MIME types (PDF, JPEG, PNG) and max file size; never expose MinIO objects via public URLs.

---

### US-M03-02: Upload Vehicle Registration & Compliance Documents
- **Story ID:** `US-M03-02`
- **Title & Priority:** Upload Vehicle Registration & Compliance Documents (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Owner
- **User Story:** As a Vehicle Owner, I want to upload registration certificate (RC), insurance, and permit documents for my registered vehicle, so that my vehicle can pass verification and be listed on the marketplace.
- **Acceptance Criteria:**
  - **Given** a vehicle exists in `vehicles` owned by the authenticated `OWNER` with `is_verified = FALSE`,
  - **When** the owner uploads the required vehicle compliance documents to MinIO and submits them for review,
  - **Then** the documents are linked to `vehicles.id` and queued for Admin KYC verification while `vehicles.is_verified` remains `FALSE`.
- **Technical Notes:**
  - **API Endpoint:** `POST /api/v1/vehicles/{vehicleId}/kyc` (`OWNER`)
  - **DB / Storage:** `vehicles` (`id`, `owner_id`, `is_verified`), MinIO private bucket.
  - **Validation Rules:** Only `vehicles.owner_id == currentUser.id` may upload documents for that vehicle.

---

### US-M03-03: Admin KYC Review, Approval & Rejection
- **Story ID:** `US-M03-03`
- **Title & Priority:** Admin KYC Review, Approval & Rejection (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Admin
- **User Story:** As a Platform Admin (`ADMIN_OPS` or `ADMIN_SUPER`), I want to inspect submitted driver and vehicle KYC documents and approve or reject them, so that only verified vehicles and drivers operate on TransTrack.
- **Acceptance Criteria:**
  - **Given** a driver has `drivers.kyc_status = 'PENDING'` or a vehicle has `vehicles.is_verified = FALSE`,
  - **When** an `ADMIN_OPS` or `ADMIN_SUPER` views the documents via short-lived MinIO pre-signed URLs and submits an approval decision,
  - **Then** the system updates `drivers.kyc_status` to `'VERIFIED'` (or `vehicles.is_verified` to `TRUE`), emits a domain event to Apache Kafka for Notification Service dispatch, and returns `200 OK`.
  - **Given** the Admin rejects a driver's KYC with a reason,
  - **When** the rejection is submitted,
  - **Then** `drivers.kyc_status` transitions to `'REJECTED'` and the Owner/Driver is notified to re-upload valid documents.
- **Technical Notes:**
  - **API Endpoint:** `POST /api/v1/admin/kyc/drivers/{driverId}/decision`, `POST /api/v1/admin/kyc/vehicles/{vehicleId}/decision` (`ADMIN_OPS`, `ADMIN_SUPER`)
  - **DB / Messaging:** `drivers` (`kyc_status` in `PENDING | VERIFIED | REJECTED`), `vehicles` (`is_verified`), Apache Kafka -> `M13-Notifications`.
  - **Validation Rules:** Rejection requires a non-empty reason; only `ADMIN_OPS` or `ADMIN_SUPER` roles authorized.

---

### US-M03-04: KYC Gate Enforcement on Listings & Driver Dispatch
- **Story ID:** `US-M03-04`
- **Title & Priority:** KYC Gate Enforcement on Listings & Driver Dispatch (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Owner, Driver
- **User Story:** As a platform operator, I want the system to block unverified vehicles from being listed and unverified drivers from being assigned to trips, so that compliance gates are strictly enforced.
- **Acceptance Criteria:**
  - **Given** a vehicle has `vehicles.is_verified = FALSE`,
  - **When** the Owner attempts to publish a listing (`POST /api/v1/listings`) for that vehicle,
  - **Then** the system rejects the request with `422 Unprocessable Entity` and error code `ERR-LST-VEHICLE_NOT_VERIFIED`.
  - **Given** a driver has `drivers.kyc_status` equal to `'PENDING'` or `'REJECTED'`,
  - **When** the Owner attempts to assign that driver when accepting a booking (`POST /api/v1/requests/{id}/accept`) or publishing a listing with `driver_id`,
  - **Then** the system rejects the assignment until `drivers.kyc_status = 'VERIFIED'`.
- **Technical Notes:**
  - **API Endpoint:** Enforced in `POST /api/v1/listings` (`M06`) and `POST /api/v1/requests/{id}/accept` (`M08`).
  - **DB Tables:** `vehicles` (`is_verified`), `drivers` (`kyc_status`).
  - **Validation Rules:** Standardized error envelope `{ "code": "ERR-LST-VEHICLE_NOT_VERIFIED", "message": "...", "traceId": "..." }`.

---

## Module M04: Fleet & Driver Management (`M04-Fleet`)

### US-M04-01: Register Vehicle with PostGIS Home Base
- **Story ID:** `US-M04-01`
- **Title & Priority:** Register Vehicle with PostGIS Home Base (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Owner
- **User Story:** As a Vehicle Owner, I want to register my vehicle with its registration number, category, body type, weight/volume capacity, and home base coordinates, so that it becomes part of my fleet ready for verification and listing.
- **Acceptance Criteria:**
  - **Given** an authenticated `OWNER` provides `registration_no`, valid `category_code`, valid `body_type_code`, `capacity_kg > 0`, `capacity_m3 > 0`, and `home_base_point` (lat/lng),
  - **When** the client calls `POST /api/v1/vehicles`,
  - **Then** the system inserts a row into `vehicles` with `owner_id = currentUser.id`, `home_base_point` stored as `GEOGRAPHY(Point, 4326)`, `status = 'AVAILABLE'`, `is_verified = FALSE`, `version = 0`, and returns `201 Created`.
  - **Given** a vehicle with the same `registration_no` already exists in `vehicles`,
  - **When** `POST /api/v1/vehicles` is called,
  - **Then** the system returns `409 Conflict` enforcing `vehicles.registration_no` `UNIQUE`.
- **Technical Notes:**
  - **API Endpoint:** `POST /api/v1/vehicles` (`OWNER`)
  - **DB Tables:** `vehicles` (PostGIS `GEOGRAPHY(Point, 4326)`, `CHECK (capacity_kg > 0)`, `CHECK (capacity_m3 > 0)`).
  - **Validation Rules:** No `current_driver_id` or live location columns in `vehicles` (live location is stored in Redis `veh:{vehicleId}:loc`); `category_code` and `body_type_code` validated against `M05-MasterData`.

---

### US-M04-02: Invite Hired Driver by Phone & Link User Account
- **Story ID:** `US-M04-02`
- **Title & Priority:** Invite Hired Driver by Phone & Link User Account (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Owner, Driver
- **User Story:** As a Vehicle Owner, I want to invite a hired driver by phone number and license number, so that they can accept the invite in the mobile Driver App and be linked to my fleet.
- **Acceptance Criteria:**
  - **Given** an authenticated `OWNER` calls `POST /api/v1/drivers` with `full_name`, `phone`, and `license_number`,
  - **When** no existing user with that `phone` has accepted yet,
  - **Then** the system inserts a row into `drivers` with `owner_id = currentUser.id`, `user_id = NULL`, `kyc_status = 'PENDING'`, `rating = 5.00`, sends an invite notification, and returns `201 Created`.
  - **Given** the invited driver later registers or logs in via OTP (`M01`) using that `phone`,
  - **When** they accept the fleet invite,
  - **Then** the system updates `drivers.user_id = currentUser.id` and grants the `DRIVER` role in `user_roles`.
  - **Given** `license_number` already exists in `drivers`,
  - **When** `POST /api/v1/drivers` is called,
  - **Then** the system returns `409 Conflict`.
- **Technical Notes:**
  - **API Endpoint:** `POST /api/v1/drivers` (`OWNER`), `POST /api/v1/drivers/invites/accept` (`DRIVER` / authenticated user matching `phone`)
  - **DB Tables:** `drivers` (`user_id` NULLABLE, `owner_id`, `license_number` UNIQUE), `user_roles`.
  - **Validation Rules:** `drivers.user_id` remains `NULL` until driver accepts invite; `drivers.owner_id` references `users(id)`.

---

### US-M04-03: Assign Driver to Vehicle via `vehicle_driver_links`
- **Story ID:** `US-M04-03`
- **Title & Priority:** Assign Driver to Vehicle via `vehicle_driver_links` (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Owner
- **User Story:** As a Vehicle Owner, I want to assign a hired driver or myself (as an Owner-Driver) to a specific vehicle for a date range using `vehicle_driver_links`, so that the platform knows which driver is authorized to operate that vehicle.
- **Acceptance Criteria:**
  - **Given** an `OWNER` owns both the `vehicle_id` (`vehicles.owner_id == currentUser.id`) and the `driver_id` (`drivers.owner_id == currentUser.id`),
  - **When** the owner assigns the driver with `from_date` and optional `to_date`,
  - **Then** the system inserts a record into `vehicle_driver_links` (`vehicle_id`, `driver_id`, `from_date`, `to_date`) and returns `201 Created`.
  - **Given** the vehicle already has an active overlapping `vehicle_driver_links` record (where `to_date IS NULL` or overlaps `[from_date, to_date]`),
  - **When** a new link is submitted without closing the prior link,
  - **Then** the system rejects the request with `409 Conflict` to prevent ambiguous driver assignment.
- **Technical Notes:**
  - **API Endpoint:** `POST /api/v1/vehicles/{vehicleId}/driver-links` (`OWNER`)
  - **DB Tables:** `vehicle_driver_links` (`id`, `vehicle_id`, `driver_id`, `from_date`, `to_date`).
  - **Validation Rules:** `from_date` is `NOT NULL`; if `to_date` is provided, `to_date >= from_date`; supports both hired drivers and Owner-Drivers uniformly.

---

### US-M04-04: Manage Vehicle Lifecycle Status (Maintenance & Inactive)
- **Story ID:** `US-M04-04`
- **Title & Priority:** Manage Vehicle Lifecycle Status (Maintenance & Inactive) (`P1`) | **Story Points:** `3` | **Target Portal/App:** Owner
- **User Story:** As a Vehicle Owner, I want to mark an available vehicle as `UNDER_MAINTENANCE` or `INACTIVE` and return it to `AVAILABLE` when ready, so that unavailable trucks are not accidentally listed or booked.
- **Acceptance Criteria:**
  - **Given** a vehicle owned by the `OWNER` has `vehicles.status = 'AVAILABLE'`,
  - **When** the owner requests a status change to `'UNDER_MAINTENANCE'` or `'INACTIVE'`,
  - **Then** the system updates `vehicles.status` using JPA `@Version` optimistic locking, updates `updated_at`, and returns `200 OK`.
  - **Given** a vehicle is currently `'BOOKED'`, `'ON_TRIP'`, or `'LISTED'`,
  - **When** the owner attempts to mark it `'UNDER_MAINTENANCE'` or `'INACTIVE'`,
  - **Then** the system rejects the transition with `409 Conflict` (or `422`) until active listings/trips are resolved.
- **Technical Notes:**
  - **API Endpoint:** `PATCH /api/v1/vehicles/{vehicleId}/status` (`OWNER`)
  - **DB Tables:** `vehicles` (`status` in `AVAILABLE | LISTED | BOOKED | ON_TRIP | AVAILABLE_FOR_RETURN_LOAD | UNDER_MAINTENANCE | INACTIVE`, `version`, `updated_at`).
  - **Validation Rules:** State machine transitions must follow `lld_state_workflow.mmd` (`1. Vehicle Lifecycle (M04)`); concurrent updates return `409 Conflict` on `@Version` mismatch.

---

## Module M05: Master Data Management (`M05-MasterData`)

### US-M05-01: Manage Vehicle Categories & Body Types
- **Story ID:** `US-M05-01`
- **Title & Priority:** Manage Vehicle Categories & Body Types (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Admin
- **User Story:** As a Platform Admin, I want to create and maintain standardized vehicle `category_code` and `body_type_code` values, so that Owners register vehicles consistently and Customers can filter searches accurately.
- **Acceptance Criteria:**
  - **Given** an authenticated `ADMIN_SUPER` or `ADMIN_OPS` submits a new vehicle category (e.g., `HCV_14_WHEEL`) or body type (e.g., `CLOSED_CONTAINER`) with display labels and active flag,
  - **When** the master data endpoint is called,
  - **Then** the system persists the entry, invalidates the Redis master-data cache, and returns `201 Created`.
  - **Given** a `category_code` or `body_type_code` already exists,
  - **When** a duplicate code is submitted,
  - **Then** the system returns `409 Conflict`.
- **Technical Notes:**
  - **API Endpoint:** `POST /api/v1/admin/master-data/vehicle-categories`, `POST /api/v1/admin/master-data/body-types` (`ADMIN_SUPER`, `ADMIN_OPS`)
  - **DB / Cache:** Master data catalog tables referenced by `vehicles.category_code` (`VARCHAR(40)`) and `vehicles.body_type_code` (`VARCHAR(40)`); Redis 7 cache.
  - **Validation Rules:** Codes must be uppercase alphanumeric/underscore (`<= 40` chars), unique.

---

### US-M05-02: Manage Cargo Material Types & POD Remark Codes
- **Story ID:** `US-M05-02`
- **Title & Priority:** Manage Cargo Material Types & POD Remark Codes (`P1`) | **Story Points:** `2` | **Target Portal/App:** Admin
- **User Story:** As a Platform Admin, I want to manage supported cargo material types and inspect standardized POD remark codes, so that FTL/PTL listings and delivery exception reporting use uniform terminology.
- **Acceptance Criteria:**
  - **Given** an authenticated `ADMIN_SUPER` or `ADMIN_OPS` adds or updates a cargo material type (e.g., `FMCG`, `STEEL_COILS`, `PERISHABLE`),
  - **When** saved,
  - **Then** the material type becomes selectable during `M06` listing creation and search, and the Redis cache is refreshed.
  - **Given** the platform standardizes POD remarks in `pods.remarks` (`OK`, `DAMAGED`, `SHORT`, `WET`, `TAMPERED`),
  - **When** master data is queried for POD options,
  - **Then** the system returns the canonical set of POD remark codes matching the database `CHECK` constraint.
- **Technical Notes:**
  - **API Endpoint:** `POST /api/v1/admin/master-data/materials` (`ADMIN_SUPER`, `ADMIN_OPS`)
  - **DB / Cache:** Master data catalog + `pods.remarks` (`OK | DAMAGED | SHORT | WET | TAMPERED`); Redis 7 cache.
  - **Validation Rules:** Material codes must be unique; POD remarks must stay aligned with `pods` table `CHECK` constraint.

---

### US-M05-03: Configure Platform Operational Timeouts & Geofence Defaults
- **Story ID:** `US-M05-03`
- **Title & Priority:** Configure Platform Operational Timeouts & Geofence Defaults (`P1`) | **Story Points:** `3` | **Target Portal/App:** Admin
- **User Story:** As a Platform Admin, I want to configure operational thresholds such as booking `response_deadline` (`CFG01`), the 30-minute Hold duration, and default geofence radius (`200m`), so that marketplace timers and tracking triggers can be tuned without code deploys.
- **Acceptance Criteria:**
  - **Given** an authenticated `ADMIN_SUPER` updates a configuration key (e.g., `CFG01` response window, `HOLD_DURATION_MIN = 30`, `DEFAULT_GEOFENCE_RADIUS_M = 200`),
  - **When** the update is committed,
  - **Then** new `booking_requests` (`response_deadline`), Quartz Hold jobs (`JOB-01`/`JOB-02`), and `geofences` (`radius_m`) use the updated values.
  - **Given** an invalid or non-positive numeric value is submitted (e.g., `radius_m <= 0`),
  - **When** validation runs,
  - **Then** the system rejects the update with `400 Bad Request`.
- **Technical Notes:**
  - **API Endpoint:** `PUT /api/v1/admin/master-data/configs/{key}` (`ADMIN_SUPER`)
  - **DB / Cache:** Platform config table + Redis 7 cache; consumed by `M08` (`booking_requests.response_deadline`, `hold_expires_at`) and `M11` (`geofences.radius_m`).
  - **Validation Rules:** Positive integer bounds enforced per config key; audit log recorded for every change.

---

### US-M05-04: Cached Master Data Lookup for Portals & Mobile Apps
- **Story ID:** `US-M05-04`
- **Title & Priority:** Cached Master Data Lookup for Portals & Mobile Apps (`P0 - MVP`) | **Story Points:** `2` | **Target Portal/App:** Customer, Owner, Driver
- **User Story:** As a React Portal or Flutter Mobile App user, I want fast, read-only access to active vehicle categories, body types, and material types, so that onboarding and search dropdowns load instantaneously.
- **Acceptance Criteria:**
  - **Given** master data is cached in Redis 7,
  - **When** the Customer, Owner, or Driver client calls the master data lookup endpoint,
  - **Then** the system serves active `category_code`, `body_type_code`, and material types from Redis with `200 OK` and minimal DB load.
  - **Given** the Redis cache is cold or invalidated after an Admin update,
  - **When** a client requests the lookup,
  - **Then** the Core Service loads active entries from PostgreSQL, repopulates Redis, and returns `200 OK`.
- **Technical Notes:**
  - **API Endpoint:** `GET /api/v1/master-data/vehicles` / `GET /api/v1/master-data/materials` (Authenticated / Public)
  - **DB / Cache:** PostgreSQL master data tables + Redis 7 read-through cache.
  - **Validation Rules:** Only `is_active = TRUE` master data entries are returned to client portals and apps.
