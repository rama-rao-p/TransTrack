# TransTrack User Stories: Core Onboarding & Fleet (`M01`–`M05`)

> **Scope:** `M01-Identity`, `M02-Profile`, `M03-KYC`, `M04-Fleet`, `M05-MasterData`  
> **Architecture Alignment:** `docs/HLD.md` & `docs/LLD.md` (100% Open-Source Stack: Java 21 + Spring Boot 3.x Modulith, PostgreSQL 16 + PostGIS, Redis 7, Apache Kafka, MinIO, OpenStreetMap Nominatim)  
> **Total Stories:** 20 (4 stories per module)

---

## Summary Index

| Story ID | Module | Title | Priority | Points | Target Portal / App |
| :--- | :--- | :--- | :--- | :---: | :--- |
| `US-M01-01` | M01-Identity | Phone-First OTP Generation & Rate Limiting | `P0 - MVP` | 3 | Customer, Owner, Driver |
| `US-M01-02` | M01-Identity | Customer Self-Service Registration & Address Onboarding | `P0 - MVP` | 5 | Customer |
| `US-M01-03` | M01-Identity | Unified Username/Password Login on Customer Page, Instant HTML Routing & Multi-Role Context | `P0 - MVP` | 5 | All Portals & Apps |
| `US-M01-04` | M01-Identity | Super Admin User Provisioning, Termination & Enrolled-User Change Password | `P0 - MVP` | 5 | Super Admin, Enrolled Users |
| `US-M02-01` | M02-Profile | View & Update Personal Profile | `P0 - MVP` | 2 | Customer, Owner, Driver |
| `US-M02-02` | M02-Profile | Owner-Driver Self-Mode ("I drive this vehicle myself") | `P0 - MVP` | 3 | Owner, Driver |
| `US-M02-03` | M02-Profile | Corporate Business Profile & B2B Role Setup | `P1` | 5 | Customer, Admin |
| `US-M02-04` | M02-Profile | Driver Profile & Rating Summary View (Owner-Isolated) | `P2` | 2 | Driver, Owner |
| `US-M03-01` | M03-KYC | Driver DL Upload to MinIO, SARATHI Auto-Verify & `ADMIN_OPS` Fallback | `P0 - MVP` | 5 | Owner, Driver |
| `US-M03-02` | M03-KYC | `ADMIN_OPS` Onboards Vehicle Owner & Uploads 5 Vehicle Compliance Docs to MinIO | `P0 - MVP` | 5 | Admin Ops |
| `US-M03-03` | M03-KYC | `ADMIN_OPS` Manual Driver Verification & Compliance Suspension | `P0 - MVP` | 5 | Admin Ops |
| `US-M03-04` | M03-KYC | `JOB-08` Document Expiry Reminders (30/15/7d), Auto-Pause & Renewal Gate | `P0 - MVP` | 5 | System, Owner, Admin Ops |
| `US-M04-01` | M04-Fleet | `ADMIN_OPS` Registers Vehicle with PostGIS Home Base (`UNAVAILABLE`) | `P0 - MVP` | 5 | Admin Ops |
| `US-M04-02` | M04-Fleet | Owner Creates/Invites Driver (Consent, Multi-Owner & `ON_TRIP` Guard) | `P0 - MVP` | 5 | Owner, Driver |
| `US-M04-03` | M04-Fleet | Assign Driver to Vehicle via `vehicle_driver_links` (Concurrency Locked) | `P0 - MVP` | 5 | Owner |
| `US-M04-04` | M04-Fleet | Owner `Make Available` (6-Point Check) & `FTL`/`PTL` Race-Condition Guards | `P0 - MVP` | 5 | Owner |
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
  - **Given** a user is on the transport-themed login/registration screen (`/`, `/index.html`, or portal login) and enters a valid 10-digit phone number with purpose `REGISTER` or `LOGIN`,
  - **When** the client calls `POST /api/v1/auth/otp/send`,
  - **Then** the system enforces cooldown/rate limits, generates a 6-digit OTP, stores its HMAC-SHA256 hash with a 5-minute TTL in Redis 7, dispatches the notification (SMS/ntfy in dev), returns `200 OK`, and the UI displays only `"OTP sent successfully"` with 6 individual OTP digit boxes and a **Resend OTP** button enabled after 30 seconds (no expiry timer shown).
  - **Given** a user or IP exceeds the allowed OTP request threshold (`30s` cooldown or `5/hour` per phone, `20/hour` per IP),
  - **When** `POST /api/v1/auth/otp/send` is called again,
  - **Then** Redis rate-limiting rejects the request with `429 Too Many Requests` and the standardized error envelope `{ "code": "ERR-AUTH-OTP_LOCKED", "message": "...", "traceId": "..." }`.
- **Step-by-Step User & System Flow:**
  1. User opens `/` (`index.html`), selects **Sign In (`LOGIN`)** or **Register (`REGISTER`)** tab.
  2. User types a 10-digit phone number into `#phone` (non-digits are blocked on `keydown`/paste).
  3. User clicks **Send 6-Digit OTP**; client validates 10-digit length and disables button (`Sending...`).
  4. `AuthController` (`POST /api/v1/auth/otp/send`) extracts client IP (`X-Forwarded-For` or `remoteAddr`) and invokes `SendOtpUseCase`.
  5. `OtpRateLimiter` checks `30s` cooldown + per-phone (`5/60m`) + per-IP (`20/60m`) counters in Redis 7.
  6. If `purpose == LOGIN`, `UserRepository.findByPhone(phone)` verifies user exists (`404 ERR-AUTH-USER_NOT_FOUND` if missing) and `is_active == TRUE` (`403 ERR-AUTH-ACCOUNT_INACTIVE` if deactivated).
  7. `OtpService` generates a 6-digit OTP (`SecureRandom`), hashes `challengeId:phone:purpose:otp` with HMAC-SHA256, and stores it in Redis 7 (`5m` TTL).
  8. `OtpNotificationSender` dispatches the OTP (ntfy push in `local` profile; SMS gateway in production) without logging raw OTPs.
  9. Backend returns `200 OK` `{ challengeId, expiresAt, serverTime }`.
  10. UI displays `"OTP sent successfully"`, reveals 6 individual OTP boxes, and starts the 30-second **Resend OTP** cooldown (`Resend OTP (30s)` → `Resend OTP`).
- **UI/UX & Client Validation Rules:**
  - **Theme:** Deep navy transport-themed gradient backdrop with route grid, freight corridors, GPS waypoints, truck silhouette, and frosted-white card.
  - **Customer Default:** Customer login page does not display an Account Role dropdown (`CUSTOMER` is default).
  - **Phone Input (`#phone`):** `type="tel"`, `inputmode="numeric"`, `maxlength="10"`; blocks letters and special characters on `keydown` and strips non-digits on paste. Inline box-level error `"Invalid Phone Number"` appears if length != 10.
  - **Success Message:** Display `"OTP sent successfully"` only—hide `challengeId`, `expiresAt`, and internal metadata.
  - **OTP Controls:** 6 separate single-digit boxes (`inputmode="numeric"`, `maxlength="1"`), no expiry timer, and **Resend OTP** disabled for 30 seconds.
- **API Contract & Error Handling:**
  - **Endpoint:** `POST /api/v1/auth/otp/send` (`PUBLIC` in `SecurityConfig`)
  - **Request:** `{ "phone": "9876543210", "purpose": "REGISTER" | "LOGIN" }` (Regex `^\+?\d{10,15}$`, max 20 chars).
  - **Response (`200 OK`):** `{ "challengeId": "uuid", "expiresAt": "ISO-8601", "serverTime": "ISO-8601" }`
  - **Errors:** `400 ERR-VALIDATION`, `403 ERR-AUTH-ACCOUNT_INACTIVE`, `404 ERR-AUTH-USER_NOT_FOUND`, `429 ERR-AUTH-OTP_LOCKED` in `{ "code", "message", "traceId" }`.
- **Database, Cache & Storage Specifications:**
  - **PostgreSQL (`users`):** `id`, `phone` (`VARCHAR(20) UNIQUE NOT NULL`), `email`, `full_name`, `is_active` (`BOOLEAN DEFAULT TRUE`), `created_at`.
  - **Redis 7 Keys:** `otp:cooldown:{purpose}:{phone}` (TTL `30s`), `otp:rate:phone:{phone}` (max `5`, TTL `60m`), `otp:rate:ip:{ip}` (max `20`, TTL `60m`), `otp:challenge:{purpose}:{phone}` (Hash `{ challengeId, otpHash, attempts }`, TTL `5m`).

---

### US-M01-02: Customer Self-Service Registration & Address Onboarding
- **Story ID:** `US-M01-02`
- **Title & Priority:** Customer Self-Service Registration & Address Onboarding (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Customer
- **User Story:** As a new individual Customer, I want to verify my 6-digit OTP and complete registration with my First Name, Last Name, PIN Code, and Street Address (auto-detected via GPS/PIN or entered manually), so that my `CUSTOMER` account is created without duplicating phone accounts and I receive a JWT.
- **Acceptance Criteria:**
  - **Given** a user receives a 6-digit OTP for `REGISTER`, enters it in the 6 OTP boxes, and clicks **Verify**,
  - **When** `POST /api/v1/auth/otp/verify` validates the HMAC-SHA256 hash (max 3 attempts),
  - **Then** the system consumes the OTP challenge, issues a single-use `tempToken` (15m TTL), and the UI transitions to the **Complete Your Profile** form.
  - **Given** the user clicks **Detect Current Location** or enters a 6-digit PIN code,
  - **When** the client calls `/api/v1/auth/location/reverse` or `/api/v1/auth/location/pincode/{pinCode}`,
  - **Then** **Address 1**, **Address 2**, **City**, **State (Dropdown)**, **Country (Dropdown)**, and **PIN Code** are auto-filled (never displaying raw latitude/longitude) and remain editable.
  - **Given** the user submits valid profile fields to `POST /api/v1/auth/register`,
  - **When** `tempToken` is valid and `phone` is unique (`users.phone UNIQUE` enforced across all roles),
  - **Then** the system persists `users` (`full_name = firstName + " " + lastName`, address columns) and `user_roles` (`CUSTOMER` only; `OWNER` is onboarded by `ADMIN_OPS` and `DRIVER` by `OWNER`), returns `201 Created` with JWT, and shows a clean sans-serif summary card (**Phone**, **Address**, **Role** badge).
  - **Given** the submitted `phone` already exists in `users`,
  - **When** registration is attempted,
  - **Then** the system returns `409 Conflict` (`ERR-AUTH-PHONE_EXISTS`), never creating duplicate user accounts.
- **Step-by-Step User & System Flow:**
  1. User enters 6 digits across the 6 OTP boxes (auto-advance on input, Backspace to previous box, paste supported; non-digits blocked). **Verify** enables at 6 digits.
  2. Client calls `POST /api/v1/auth/otp/verify` `{ phone, purpose: "REGISTER", otp }`.
  3. `OtpService.verifyChallenge` performs constant-time `MessageDigest.isEqual` check; wrong OTP increments `attempts` (`400 ERR-AUTH-OTP_INVALID`; `>= 3` throws `429 ERR-AUTH-OTP_LOCKED`; missing/expired throws `410 ERR-AUTH-OTP_EXPIRED`).
  4. On `400 ERR-AUTH-OTP_INVALID`, UI shows only `"Invalid OTP"`, auto-clears all 6 OTP boxes, and focuses box 1.
  5. On valid OTP, `VerifyOtpUseCase` issues a 15-minute single-use `tempToken` via `VerificationTokenStore` and returns `{ verified: true, registrationRequired: true, tempToken }`.
  6. UI shows **Complete Your Profile** form (First Name, Last Name, PIN Code, Address 1, Address 2, City, State dropdown, Country dropdown, **Detect Current Location** button).
  7. Optional: Clicking **Detect Current Location** reads browser geolocation and calls `GET /api/v1/auth/location/reverse?lat=...&lon=...` (OpenStreetMap Nominatim); blurring a 6-digit PIN calls `GET /api/v1/auth/location/pincode/{pinCode}`.
  8. On submit, client validates all required fields inline; if valid, calls `POST /api/v1/auth/register` (defaulting `role: "CUSTOMER"` on Customer portal).
  9. `RegisterUseCase` consumes `tempToken`, inserts `users` + `user_roles` transactionally, generates HS256/RS256 JWT, and returns `201 Created`.
  10. UI displays clean sans-serif summary card: `Welcome to TransTrack, {fullName}!` with **Phone**, **Address**, and **Role** pill badge.
- **UI/UX & Client Validation Rules:**
  - **OTP Boxes:** 6 single-digit inputs; block letters/special characters on `keydown`; clear all boxes and show only `"Invalid OTP"` on mismatch.
  - **No Role Dropdown on Customer Page:** Customer login/registration defaults silently to `CUSTOMER`.
  - **Box-Level Validation Messages:**
    - Empty First Name → `"Missing First Name"`
    - Empty Last Name → `"Missing Last Name"`
    - Empty PIN Code → `"Missing PIN Code"` (invalid format → `"Invalid PIN Code"`)
    - Empty Address 1 → `"Missing Address 1"`
    - Empty City → `"Missing City"`
    - Unselected State → `"Missing State"`
    - Unselected Country → `"Missing Country"`
  - **Geo Location Display:** Never show raw `latitude, longitude` text; show human-readable address fields only.
- **API Contract & Error Handling:**
  - `POST /api/v1/auth/otp/verify` (`PUBLIC`): `{ phone, purpose, otp }` → `200 OK` `{ verified, registrationRequired, tempToken, accessToken, userId, fullName, roles, serverTime }`.
  - `GET /api/v1/auth/location/reverse?lat=&lon=` (`PUBLIC`) & `GET /api/v1/auth/location/pincode/{pinCode}` (`PUBLIC`) → `200 OK` `{ resolved, addressLine1, addressLine2, city, state, country, pinCode }`.
  - `POST /api/v1/auth/register` (`PUBLIC`): `{ tempToken, firstName, lastName, pinCode, addressLine1, addressLine2, city, state, country, latitude, longitude, email, role }` → `201 Created` `{ userId, phone, fullName, pinCode, addressLine1, addressLine2, city, state, country, roles, accessToken, serverTime }`.
  - **Errors:** `400 ERR-AUTH-OTP_INVALID`, `401 ERR-AUTH-TOKEN_INVALID`, `409 ERR-AUTH-PHONE_EXISTS`, `410 ERR-AUTH-OTP_EXPIRED`, `429 ERR-AUTH-OTP_LOCKED`.
- **Database, Cache & Migration Specifications:**
  - **Migrations:** `V001__init_extensions_and_identity.sql` (`users`, `user_roles`) + `V005__add_user_location_fields.sql` (`pin_code`, `address_line1`, `address_line2`, `city`, `state`, `country`, `latitude`, `longitude`).
  - **Redis 7:** `otp:verified:{tempToken}` → `phone` (TTL `15m`, consumed via `GETDEL`).

---

### US-M01-03: Unified Username/Password Login on Customer Page, Instant HTML Routing & Multi-Role Context
- **Story ID:** `US-M01-03`
- **Title & Priority:** Unified Username/Password Login on Customer Page, Instant HTML Routing & Multi-Role Context (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Customer Login (`/`), Admin, Business, Owner, Driver
- **User Story:** As an Admin-enrolled user (`ADMIN_OPS`, `ADMIN_FINANCE`, `ADMIN_SUPPORT`, `ADMIN_SUPER`, `BIZ_ADMIN`, or credential-provisioned `OWNER`) or multi-role user, I want to log in directly from the Customer Login page (`/`) using my database Username & Password and be navigated immediately without any time waste to my respective role's HTML page with all my granted roles in my JWT.
- **Acceptance Criteria:**
  - **Given** a user enrolled by `ADMIN_SUPER` (or `ADMIN_OPS`) enters their `username` (or `email`) and `password` on the Customer Login page (`/`) (plus 6-digit TOTP if `mfa_enabled = TRUE`),
  - **When** `POST /api/v1/auth/login/credentials` verifies the BCrypt `password_hash` in `users` and queries `user_roles`,
  - **Then** the backend immediately issues the JWT carrying all granted `roles[]`, sets `mustChangePassword` from `users.must_change_password`, computes the deterministic `redirectUrl` (`/admin/dashboard.html` for `ADMIN_*`, `/business/dashboard.html` for `BIZ_*`, `/owner/dashboard.html` for `OWNER`, `/customer/dashboard.html` for `CUSTOMER`), and the browser navigates directly to that HTML page with zero intermediate steps.
  - **Given** a user has multiple rows in `user_roles` (e.g., `OWNER` and `DRIVER`, or `BIZ_*` with a `company_id`),
  - **When** the user authenticates via credential login or OTP login,
  - **Then** `JwtTokenService` embeds the complete list of granted roles in the JWT claims so Owner-Drivers and B2B users switch contexts seamlessly without duplicate phone accounts.
- **Step-by-Step User & System Flow:**
  1. Enrolled user opens the main Customer Login page (`/`) and switches to (or enters) **Username & Password** sign-in.
  2. Client calls `POST /api/v1/auth/login/credentials` `{ username, password, totp? }`.
  3. `CredentialLoginUseCase` looks up `users` by `LOWER(username)` (or `LOWER(email)` / `phone`), verifies `is_active == TRUE` and `BCrypt.matches(password, user.passwordHash)`, and verifies TOTP when `user.mfaEnabled == TRUE`.
  4. Loads all roles from `UserRoleRepository.findByUserId(user.id)` and resolves `redirectUrl` (`ADMIN_*` -> `/admin/dashboard.html`, `BIZ_*` -> `/business/dashboard.html`, `OWNER` -> `/owner/dashboard.html`, `CUSTOMER` -> `/customer/dashboard.html`).
  5. Issues JWT (`sub`, `phone`, `roles[]`, `companyId`) and returns `{ accessToken, refreshToken, user, roles, redirectUrl, mustChangePassword, serverTime }`.
  6. Browser stores session token and executes immediate `window.location.replace(redirectUrl)` without extra clicks; if `mustChangePassword == true`, the target HTML page opens the **Change Password** modal immediately.
- **UI/UX & Client Validation Rules:**
  - Customer Login (`/`) supports both **Mobile OTP** (for self-service `CUSTOMER` users) and **Username & Password** (for Admin-enrolled users) in one clean card.
  - Box-level inline validation (`Missing Username`, `Missing Password`); instant redirect on `200 OK` with no splash delay; role switcher pill in portal header when `roles.length > 1`.
- **API Contract & Error Handling:**
  - `POST /api/v1/auth/login/credentials`, `POST /api/v1/auth/otp/verify` (`PUBLIC`), `GET /api/v1/auth/me` (`AUTHENTICATED`).
  - **Errors:** `401 ERR-AUTH-INVALID_CREDENTIALS`, `401 ERR-AUTH-MFA_REQUIRED`, `403 ERR-AUTH-ACCOUNT_INACTIVE`, `403 ERR-AUTH-ROLE_NOT_ALLOWED`.
- **Database, Cache & Storage Specifications:**
  - `users` (`id`, `phone UNIQUE`, `username UNIQUE`, `email UNIQUE`, `password_hash`, `must_change_password`, `password_changed_at`, `totp_secret`, `mfa_enabled`, `is_active`), `user_roles` (`UNIQUE (user_id, role, company_id)`).

---

### US-M01-04: Super Admin User Provisioning, Termination & Enrolled-User Change Password
- **Story ID:** `US-M01-04`
- **Title & Priority:** Super Admin User Provisioning, Termination & Enrolled-User Change Password (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Super Admin (`/admin/dashboard.html`) & All Enrolled Portals
- **User Story:** As a Super Admin (`ADMIN_SUPER`), I want to enroll `ADMIN_OPS`, `ADMIN_FINANCE`, `ADMIN_SUPPORT`, and `BIZ_ADMIN` users with a database Username and initial Password (`must_change_password = TRUE`), activate/deactivate or permanently terminate user accounts from the database, and allow every enrolled user to change their Admin-created password after logging into their respective HTML page.
- **Acceptance Criteria:**
  - **Given** an authenticated `ADMIN_SUPER` submits `POST /api/v1/admin/users` with `role` (`ADMIN_OPS`, `ADMIN_FINANCE`, `ADMIN_SUPPORT`, `ADMIN_SUPER`, or `BIZ_ADMIN`), `fullName`, `phone` (`users.phone UNIQUE`), `username` (`UNIQUE`), `email`, and initial `password`,
  - **When** the request is processed,
  - **Then** the system creates `users` (`username`, BCrypt `password_hash`, `must_change_password = TRUE`, plus Base32 `totp_secret` & `mfa_enabled = TRUE` for `ADMIN_*`) and `user_roles`, returning `201 Created` (with TOTP QR modal for `ADMIN_*`).
  - **Given** an enrolled user logs in with their Admin-created password and lands on their respective HTML page (`mustChangePassword == true`) or clicks **Change Password** anytime in their portal header,
  - **When** they submit `currentPassword` and `newPassword` to `POST /api/v1/auth/password/change`,
  - **Then** the system verifies `currentPassword` against `users.password_hash`, validates password strength (`>= 8` chars, upper, lower, digit, special, `!= currentPassword`), updates `password_hash` with BCrypt, sets `must_change_password = FALSE` and `password_changed_at = NOW()`, revokes stale refresh tokens, and logs `PASSWORD_CHANGED`.
  - **Given** `ADMIN_SUPER` clicks **Terminate** next to **Activate/Deactivate** on another user row and confirms **"Are you sure you want to permanently delete this user from the database?"** -> **Yes, Terminate**,
  - **When** `DELETE /api/v1/admin/users/{userId}` is invoked,
  - **Then** the backend permanently deletes the user's `user_roles` and `users` records from the database (blocking self-termination on the current session).
- **Step-by-Step User & System Flow:**
  1. `ADMIN_SUPER` opens **Admin Staff & Access** in `/admin/dashboard.html`, enters Full Name, 10-digit Phone, Username/Email, Initial Password, and Role, and submits `POST /api/v1/admin/users`.
  2. Backend enforces `phone UNIQUE`, `LOWER(username) UNIQUE`, and `email UNIQUE`, hashes the initial password with BCrypt, sets `must_change_password = TRUE`, saves `users` + `user_roles`, and returns `201 Created`.
  3. Enrolled user logs in on `/` (`US-M01-03`), lands directly on their role's HTML page, opens **Change Password**, and submits `POST /api/v1/auth/password/change` `{ currentPassword, newPassword }` -> `must_change_password` becomes `FALSE`.
  4. To suspend access temporarily, `PATCH /api/v1/admin/users/{userId}/status` toggles `users.is_active`.
  5. To permanently remove an account, `ADMIN_SUPER` clicks **Terminate** -> confirms modal -> `DELETE /api/v1/admin/users/{userId}` deletes `user_roles` + `users` transactionally.
- **UI/UX & Client Validation Rules:**
  - Inline box-level validation (`Missing Full Name`, `Invalid Phone Number`, `Missing Username/Email`, `Missing Password`); side-by-side **Activate/Deactivate** and **Terminate** buttons; clean confirmation modal (*"Are you sure you want to permanently delete this user from the database?"* with **No, Cancel** and **Yes, Terminate**); **Change Password** modal with inline checks for current password, complexity, and confirm-password match; zero admin email watermarks anywhere.
- **API Contract & Error Handling:**
  - `POST /api/v1/admin/users` (`ADMIN_SUPER`), `PATCH /api/v1/admin/users/{userId}/status` (`ADMIN_SUPER`, `ADMIN_SUPPORT`), `DELETE /api/v1/admin/users/{userId}` (`ADMIN_SUPER`), `POST /api/v1/auth/password/change` (`AUTHENTICATED`).
  - **Errors:** `400 ERR-VALIDATION`, `401 ERR-AUTH-INVALID_CREDENTIALS`, `403 ERR-FORBIDDEN`, `409 ERR-AUTH-PHONE_EXISTS` / `ERR-AUTH-USERNAME_EXISTS` / `ERR-AUTH-EMAIL_EXISTS`.
- **Database, Cache & Storage Specifications:**
  - `users` (`phone UNIQUE`, `username UNIQUE`, `email UNIQUE`, `password_hash`, `must_change_password BOOLEAN DEFAULT FALSE`, `password_changed_at TIMESTAMPTZ`, `totp_secret`, `mfa_enabled`, `is_active`), `user_roles`.

---

## Module M02: User & Business Profile (`M02-Profile`)

### US-M02-01: View & Update Personal Profile
- **Story ID:** `US-M02-01`
- **Title & Priority:** View & Update Personal Profile (`P0 - MVP`) | **Story Points:** `2` | **Target Portal/App:** Customer, Owner, Driver
- **User Story:** As an authenticated user, I want to view and update my full name, email address, and address details, so that my contact details on booking requests, invoices, and trip records stay accurate.
- **Acceptance Criteria:**
  - **Given** an authenticated user accesses their profile in the Customer, Owner, or Driver portal/app,
  - **When** they submit updated `full_name`, `email`, or address fields via `PATCH /api/v1/profile`,
  - **Then** the system updates `users` and returns `200 OK` with the updated profile.
  - **Given** a user attempts to overwrite `users.phone` directly in the profile update payload,
  - **When** the request is processed,
  - **Then** the system ignores or rejects direct `phone` mutation because `users.phone` is the primary identity key (`UNIQUE`).
- **Step-by-Step User & System Flow:**
  1. User opens Profile settings; client calls `GET /api/v1/profile`.
  2. Form pre-fills `fullName`, `email`, `phone` (read-only), and address fields.
  3. User edits allowed fields and clicks **Save**; client validates non-blank name and email format inline.
  4. `PATCH /api/v1/profile` updates `users` for `currentUser.id` and returns `200 OK`.
- **UI/UX & Client Validation Rules:**
  - Phone field is disabled/read-only with helper text `"Phone cannot be changed directly"`.
  - Inline field validation: empty `fullName` (`"Missing Full Name"`), invalid `email` (`"Invalid Email Address"`).
- **API Contract & Error Handling:**
  - `GET /api/v1/profile`, `PATCH /api/v1/profile` (`AUTHENTICATED`).
  - **Errors:** `400 ERR-VALIDATION`, `401 ERR-AUTH-UNAUTHORIZED`.
- **Database, Cache & Storage Specifications:**
  - `users` (`full_name VARCHAR(120) NOT NULL`, `email VARCHAR(255)`, `phone VARCHAR(20) UNIQUE`, `pin_code`, `address_line1`, `address_line2`, `city`, `state`, `country`).

---

### US-M02-02: Owner-Driver Self-Mode ("I drive this vehicle myself")
- **Story ID:** `US-M02-02`
- **Title & Priority:** Owner-Driver Self-Mode ("I drive this vehicle myself") (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Owner, Driver
- **User Story:** As a Vehicle Owner who drives my own truck, I want an **"I drive this vehicle myself"** option that reuses my existing account with both `OWNER` and `DRIVER` roles, so that I never create duplicate phone accounts and can operate trips in the mobile Driver App after Driver KYC.
- **Acceptance Criteria:**
  - **Given** an authenticated `OWNER` selects **"I drive this vehicle myself"** and submits their driving `license_number` and `license_expiry`,
  - **When** `POST /api/v1/profile/owner-driver` is processed,
  - **Then** the system reuses the existing `users` row (`users.phone` remains `UNIQUE`), grants `DRIVER` in `user_roles` alongside `OWNER`, creates a 1:1 `drivers` profile (`user_id = currentUser.id`, `kyc_status = 'PENDING'`), and inserts an `ACTIVE` self-relationship (`owner_id = currentUser.id`, `driver_id`, `is_self_driver = TRUE`, `status = 'ACTIVE'`) into `owner_driver_relationships`.
  - **Given** the submitted `license_number` already belongs to another user in `drivers`,
  - **When** self-enrollment is attempted,
  - **Then** the system returns `409 Conflict` (`ERR-FLT-LICENSE_EXISTS`).
- **Step-by-Step User & System Flow:**
  1. Owner opens `/owner` fleet drivers/settings and toggles **"I drive this vehicle myself"**.
  2. Enters `license_number`, `license_expiry`, and uploads Driving License for KYC (`US-M03-01`).
  3. Inside `@Transactional`, backend checks `drivers.user_id == currentUser.id` (idempotent if already created), inserts `drivers`, adds `(currentUser.id, 'DRIVER', NULL)` to `user_roles`, and creates `owner_driver_relationships` (`status = 'ACTIVE'`, `is_self_driver = TRUE`).
  4. Once `ADMIN_OPS` verifies Driver KYC (`kyc_status = 'VERIFIED'`), the Owner-Driver can assign themselves to a vehicle (`US-M04-03`).
- **UI/UX & Client Validation Rules:**
  - Dedicated **"I drive this vehicle myself"** checkbox/card; inline validation on `license_number` (non-blank, max 50 chars) and future `license_expiry`.
- **API Contract & Error Handling:**
  - `POST /api/v1/profile/owner-driver` (`OWNER`): `{ "licenseNumber": "KA0120200012345", "licenseExpiry": "2030-05-15" }` → `201 Created`.
  - **Errors:** `400 ERR-VALIDATION`, `403 ERR-AUTH-ROLE_NOT_ALLOWED`, `409 ERR-FLT-LICENSE_EXISTS`.
- **Database, Cache & Storage Specifications:**
  - 4-Table Schema: `users` (`phone UNIQUE`), `user_roles` (`OWNER` + `DRIVER`), `drivers` (`user_id UNIQUE NOT NULL`, `license_number UNIQUE`, `kyc_status`), `owner_driver_relationships` (`owner_id`, `driver_id`, `is_self_driver = TRUE`, `status = 'ACTIVE'`, `UNIQUE (owner_id, driver_id)`).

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
- **Step-by-Step User & System Flow:**
  1. `BIZ_ADMIN` opens `/business` team management screen and enters employee's 10-digit `phone` and selected `BIZ_*` role.
  2. Client calls `POST /api/v1/business/members` `{ phone, role }`.
  3. Backend verifies caller's `company_id`, looks up `users` by `phone` (or pre-creates/invites), and inserts `(user_id, role, company_id)` into `user_roles`.
  4. Returns `201 Created` (or `409 Conflict` if duplicate) and updates the team table.
- **UI/UX & Client Validation Rules:**
  - Phone field enforces 10-digit numeric validation; Role dropdown restricts selection to `BIZ_BOOKER`, `BIZ_APPROVER`, `BIZ_FINANCE`, `BIZ_VIEWER`.
- **API Contract & Error Handling:**
  - `POST /api/v1/business/members` (`BIZ_ADMIN`, `ADMIN_SUPER`): `{ "phone": "9876543210", "role": "BIZ_BOOKER" }` → `201 Created`.
  - **Errors:** `400 ERR-VALIDATION`, `403 ERR-AUTH-ROLE_NOT_ALLOWED`, `409 ERR-BIZ-ROLE_EXISTS`.
- **Database, Cache & Storage Specifications:**
  - `users`, `user_roles` (`user_id`, `role`, `company_id NOT NULL` for `BIZ_*`, `UNIQUE (user_id, role, company_id)`).

---

### US-M02-04: Driver Profile & Rating Summary View (Owner-Isolated)
- **Story ID:** `US-M02-04`
- **Title & Priority:** Driver Profile & Rating Summary View (Owner-Isolated) (`P2`) | **Story Points:** `2` | **Target Portal/App:** Driver, Owner
- **User Story:** As a Driver or Vehicle Owner, I want to view the driver's profile including KYC status, license expiry, relationship status, and cumulative rating—strictly isolated to my own fleet relationships—so that fleet readiness is transparent without leaking other Owners' data.
- **Acceptance Criteria:**
  - **Given** a `drivers` profile exists and an `OWNER` holds an `owner_driver_relationships` row for `(currentUser.id, driverId)` (or the caller is the Driver themselves),
  - **When** `GET /api/v1/drivers/{driverId}` is called,
  - **Then** the system returns the driver's `full_name`, `phone`, `license_number`, `license_expiry`, `kyc_status`, `rating`, `relationshipStatus`, and only the caller Owner's `vehicle_driver_links`.
  - **Given** an `OWNER` requests a `driverId` for whom they have no `owner_driver_relationships` row,
  - **When** `GET /api/v1/drivers/{driverId}` is called,
  - **Then** the system denies access with `403 Forbidden` (`ERR-ACCESS-NOT_OWNER`), never exposing other Owners' relationships or assignments.
- **Step-by-Step User & System Flow:**
  1. Owner clicks a driver in `/owner/drivers` or Driver opens Profile in Driver App.
  2. Client calls `GET /api/v1/drivers/{driverId}`.
  3. Backend verifies `drivers.user_id == currentUser.id` OR `EXISTS (SELECT 1 FROM owner_driver_relationships WHERE owner_id = currentUser.id AND driver_id = :driverId)` and filters `vehicle_driver_links` by `owner_id = currentUser.id`.
  4. Returns `200 OK` with isolated driver profile and assignment state.
- **UI/UX & Client Validation Rules:**
  - Status badges: `VERIFIED` (green), `PENDING` (amber), `REJECTED` (red), plus relationship chip (`INVITED` / `ACTIVE`).
- **API Contract & Error Handling:**
  - `GET /api/v1/drivers/{driverId}` (`OWNER`, `DRIVER`) → `200 OK`.
  - **Errors:** `403 ERR-ACCESS-NOT_OWNER`, `404 ERR-FLT-DRIVER_NOT_FOUND`.
- **Database, Cache & Storage Specifications:**
  - `users`, `drivers`, `owner_driver_relationships`, `vehicle_driver_links`, `vehicles`.

---

## Module M03: KYC & Verification Gates (`M03-KYC`)

### US-M03-01: Driver DL Upload to MinIO, SARATHI Auto-Verify & `ADMIN_OPS` Fallback
- **Story ID:** `US-M03-01`
- **Title & Priority:** Driver DL Upload to MinIO, SARATHI Auto-Verify & `ADMIN_OPS` Fallback (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Owner, Driver
- **User Story:** As an invited Driver, I want to upload my Driving License photo, unique license number, and valid expiry date to private MinIO storage so that the system verifies it automatically via SARATHI API where available—or routes it to `ADMIN_OPS` for manual verification—ensuring no unverified Driver can be assigned to a trip.
- **Acceptance Criteria:**
  - **Given** an `OWNER` enters Driver details and sends an invitation (`US-M04-02`),
  - **When** the Driver uploads their DL photo (`POST /api/v1/kyc/upload-url`), unique `license_number`, and future `license_expiry` (`> CURRENT_DATE`) via `POST /api/v1/kyc/submit`,
  - **Then** the file is stored securely in a private **MinIO** bucket, `drivers.license_number UNIQUE` and `license_expiry > CURRENT_DATE` are enforced, and the system invokes the **SARATHI API** adapter.
  - **Given** SARATHI API responds with a valid, matching, non-expired Driving License,
  - **When** auto-verification succeeds,
  - **Then** `kyc_documents.status` transitions `AUTO_VERIFIED` -> `'APPROVED'` and `drivers.kyc_status` transitions to `'APPROVED'`.
  - **Given** SARATHI API is unavailable, inconclusive, or disabled,
  - **When** auto-verification does not complete,
  - **Then** `kyc_documents.status` and `drivers.kyc_status` remain `'PENDING'` and are routed to the **`ADMIN_OPS` manual verification queue** (`US-M03-03`).
- **Step-by-Step User & System Flow:**
  1. Owner invites Driver (`M04`); Driver signs into Flutter Driver App and opens **Complete Driver KYC**.
  2. Driver enters `license_number`, `license_expiry`, and uploads DL photo (`<= 5 MB` PDF/JPEG/PNG) via 5-minute pre-signed MinIO PUT URL.
  3. `POST /api/v1/kyc/submit` validates unique `license_number` (`409 ERR-FLT-LICENSE_EXISTS` if duplicate) and `license_expiry > CURRENT_DATE` (`400 ERR-VALIDATION` if expired).
  4. `SarathiAdapter` (with Resilience4j timeout/circuit-breaker) attempts real-time DL verification: on match, sets `drivers.kyc_status = 'APPROVED'`; on fallback, queues for `ADMIN_OPS`.
- **UI/UX & Client Validation Rules:**
  - Box-level errors for duplicate/blank `license_number`, past `license_expiry` (`"License expiry date must be in the future"`), and file size/type (`PDF/JPEG/PNG <= 5 MB`).
- **API Contract & Error Handling:**
  - `POST /api/v1/kyc/upload-url` (`DRIVER`, `OWNER`), `POST /api/v1/kyc/submit` (`DRIVER`, `OWNER`).
  - **Errors:** `400 ERR-VALIDATION`, `403 ERR-ACCESS-NOT_OWNER`, `409 ERR-FLT-LICENSE_EXISTS`, `415 ERR-KYC-UNSUPPORTED_FILE`.
- **Database, Cache & Storage Specifications:**
  - `drivers` (`license_number UNIQUE NOT NULL`, `license_expiry DATE NOT NULL`, `kyc_status IN ('PENDING','APPROVED','VERIFIED','REJECTED','SUSPENDED','EXPIRED')`), `kyc_documents` (`doc_type = 'DRIVING_LICENSE'`, `status IN ('PENDING','AUTO_VERIFIED','APPROVED','REJECTED','EXPIRED')`), private MinIO bucket.

---

### US-M03-02: `ADMIN_OPS` Onboards Vehicle Owner & Uploads 5 Vehicle Compliance Docs to MinIO
- **Story ID:** `US-M03-02`
- **Title & Priority:** `ADMIN_OPS` Onboards Vehicle Owner & Uploads 5 Vehicle Compliance Docs to MinIO (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Admin Portal (`ADMIN_OPS` only)
- **User Story:** As an Admin Operations user (`ADMIN_OPS`, created by `ADMIN_SUPER`), I want to onboard Vehicle Owners (`OWNER`) and upload all 5 mandatory Vehicle compliance documents (**RC, Insurance, Permit, Fitness, and PUC**) into private MinIO storage, so that only curated, fully compliant Owners and Vehicles enter TransTrack.
- **Acceptance Criteria:**
  - **Given** an authenticated `ADMIN_OPS` user submits Owner registration details (`fullName`, `phone`, optional `email`, address) and Owner KYC documents (`AADHAAR`/`PAN`/`GST`) to MinIO,
  - **When** `POST /api/v1/admin/ops/owners` is called,
  - **Then** the system creates `users` (`users.phone UNIQUE`; or adds `OWNER` role if phone already exists as `CUSTOMER`), inserts `(userId, 'OWNER', NULL)` into `user_roles`, and records `kyc_documents` (`status = 'APPROVED'`, `verified_by = currentOpsId`).
  - **Given** `ADMIN_OPS` uploads **`RC_BOOK`, `INSURANCE`, `PERMIT`, `FITNESS`, and `PUC`** files with valid future `expires_at` dates to MinIO when registering or renewing a Vehicle (`US-M04-01`),
  - **When** saved,
  - **Then** all 5 `kyc_documents` (`entity_type = 'VEHICLE'`, `status = 'APPROVED'`) are linked to `vehicles.id` with `expires_at` tracked for Quartz `JOB-08` expiry alerts.
  - **Given** an `ADMIN_SUPER` or `OWNER` attempts to call `ADMIN_OPS` onboarding endpoints directly,
  - **When** authorization runs,
  - **Then** Spring Security rejects with `403 Forbidden` (`ERR-AUTH-ROLE_NOT_ALLOWED`).
- **Step-by-Step User & System Flow:**
  1. `ADMIN_OPS` signs into `/admin` and opens **Onboard Vehicle Owner**.
  2. Enters Owner's Name, 10-digit Phone, Address, uploads Owner ID/PAN/GST to MinIO via pre-signed PUT URLs, and submits `POST /api/v1/admin/ops/owners`.
  3. When adding or renewing a Vehicle (`US-M04-01`), `ADMIN_OPS` uploads all 5 compliance documents (`RC_BOOK`, `INSURANCE`, `PERMIT`, `FITNESS`, `PUC`) with document numbers and expiry dates to MinIO.
- **UI/UX & Client Validation Rules:**
  - Visible only to `ADMIN_OPS` role in `/admin`; checklist UI enforcing all 5 vehicle compliance uploads (`RC`, `Insurance`, `Permit`, `Fitness`, `PUC`) with future expiry dates.
- **API Contract & Error Handling:**
  - `POST /api/v1/admin/ops/owners` (`ADMIN_OPS`), `POST /api/v1/admin/ops/kyc/upload-url` (`ADMIN_OPS`).
  - **Errors:** `400 ERR-VALIDATION`, `403 ERR-AUTH-ROLE_NOT_ALLOWED`, `409 ERR-AUTH-EMAIL_EXISTS`.
- **Database, Cache & Storage Specifications:**
  - `users` (`phone UNIQUE`), `user_roles` (`role = 'OWNER'`), `kyc_documents` (`doc_type IN ('AADHAAR','PAN','GST','RC_BOOK','INSURANCE','PERMIT','FITNESS','PUC')`, `status = 'APPROVED'`, `verified_by`, `verified_at`, `expires_at`), MinIO private bucket.

---

### US-M03-03: `ADMIN_OPS` Manual Driver Verification & Compliance Suspension
- **Story ID:** `US-M03-03`
- **Title & Priority:** `ADMIN_OPS` Manual Driver Verification & Compliance Suspension (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Admin Portal (`ADMIN_OPS` / Admin)
- **User Story:** As an Admin Operations user (`ADMIN_OPS`), I want to manually review Driver licenses when SARATHI auto-verification is unavailable and suspend any Driver for compliance violations, so that only `APPROVED` and non-expired Drivers can ever receive trips.
- **Acceptance Criteria:**
  - **Given** a Driver profile is queued in `drivers.kyc_status = 'PENDING'` (SARATHI fallback),
  - **When** `ADMIN_OPS` inspects the DL photo, `license_number`, and `license_expiry` via 5-minute MinIO pre-signed GET URLs and approves via `POST /api/v1/admin/ops/kyc/drivers/{driverId}/decision`,
  - **Then** `kyc_documents.status` and `drivers.kyc_status` transition to `'APPROVED'`, a Kafka event notifies the Driver and linked Owners, and the Driver becomes eligible for trip assignment.
  - **Given** `ADMIN_OPS` rejects a Driver's DL with a non-empty `reason`,
  - **When** submitted,
  - **Then** `drivers.kyc_status` transitions to `'REJECTED'` and trip assignment remains blocked.
  - **Given** an `APPROVED` Driver violates safety or compliance rules,
  - **When** an Admin (`ADMIN_OPS` or `ADMIN_SUPER`) calls `POST /api/v1/admin/drivers/{driverId}/suspend` with a mandatory `reason`,
  - **Then** `drivers.kyc_status` transitions to `'SUSPENDED'`, active idle vehicle listings relying on that Driver are paused, and the Driver is blocked from receiving new trips.
- **Step-by-Step User & System Flow:**
  1. `ADMIN_OPS` opens **Driver KYC Queue** in `/admin`, views pre-signed MinIO DL/ID files, verifies unique `license_number` and `license_expiry > CURRENT_DATE`, and clicks **Approve** (`APPROVED`) or **Reject** (`REJECTED` + reason).
  2. For compliance action on an existing Driver, Admin clicks **Suspend Driver**, provides mandatory reason, and backend updates `drivers.kyc_status = 'SUSPENDED'`, pauses affected active idle listings, writes audit log, and emits Kafka notification.
- **UI/UX & Client Validation Rules:**
  - Both Reject and Suspend modals require a non-empty reason before enabling confirmation.
- **API Contract & Error Handling:**
  - `POST /api/v1/admin/ops/kyc/drivers/{driverId}/decision` (`ADMIN_OPS`), `POST /api/v1/admin/drivers/{driverId}/suspend` (`ADMIN_OPS`, `ADMIN_SUPER`).
  - **Errors:** `400 ERR-VALIDATION`, `403 ERR-AUTH-ROLE_NOT_ALLOWED`, `404 ERR-FLT-DRIVER_NOT_FOUND`.
- **Database, Cache & Storage Specifications:**
  - `drivers` (`kyc_status IN ('PENDING','APPROVED','REJECTED','SUSPENDED','EXPIRED')`, `license_expiry`), `kyc_documents`, Kafka `kyc-events`.

---

### US-M03-04: `JOB-08` Document Expiry Reminders (30/15/7d), Auto-Pause & Renewal Gate
- **Story ID:** `US-M03-04`
- **Title & Priority:** `JOB-08` Document Expiry Reminders (30/15/7d), Auto-Pause & Renewal Gate (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** System (Quartz), Owner, Admin Ops
- **User Story:** As a platform operator, I want `JOB-08 DocumentExpiryReminderJob` to alert both the Vehicle Owner and `ADMIN_OPS` 30, 15, and 7 days before any compliance document expires—and automatically mark expired documents `EXPIRED`, mark the vehicle non-verified, and pause active Customer listings until renewed documents are uploaded and approved—so that expired vehicles and drivers never receive new bookings.
- **Acceptance Criteria:**
  - **Given** a vehicle compliance document (`RC_BOOK`, `INSURANCE`, `PERMIT`, `FITNESS`, `PUC`) or Driver `DRIVING_LICENSE` is approaching `expires_at`,
  - **When** Quartz runs `JOB-08 DocumentExpiryReminderJob` daily and `expires_at - CURRENT_DATE` equals **30, 15, or 7 days**,
  - **Then** the system emits `DocumentExpiringEvent` (`EVT-03`) to Kafka so `M13-Notifications` notifies **both the `OWNER` and `ADMIN_OPS`** (and the `DRIVER` for DL expiry).
  - **Given** a vehicle compliance document reaches `expires_at < CURRENT_DATE`,
  - **When** `JOB-08` executes (or real-time pre-check runs),
  - **Then** the system marks `kyc_documents.status = 'EXPIRED'`, marks `vehicles.is_verified = FALSE` (and `status = 'UNAVAILABLE'` when idle), **automatically pauses all active Customer listings (`listings.status = 'PAUSED'`)** for that vehicle, invalidates Redis search cache, and notifies `OWNER` + `ADMIN_OPS`.
  - **Given** a vehicle has an `EXPIRED` document (`vehicles.is_verified = FALSE`),
  - **When** the `OWNER` attempts to click **Make Available** or publish a listing before `ADMIN_OPS` uploads and approves renewed documents,
  - **Then** the system rejects with `422 Unprocessable Entity` and returns the exact expired document codes in `missingRequirements[]` (e.g., `["INSURANCE_EXPIRED", "PUC_EXPIRED"]`).
- **Step-by-Step User & System Flow:**
  1. Quartz triggers `DocumentExpiryReminderJob` (`JOB-08`) daily at 01:00 UTC.
  2. Queries `kyc_documents` expiring in exactly `30`, `15`, or `7` days -> publishes `EVT-03` notifications to both `OWNER` and `ADMIN_OPS`.
  3. Queries `kyc_documents` where `status IN ('APPROVED','VERIFIED') AND expires_at < CURRENT_DATE`: transactionally sets `kyc_documents.status = 'EXPIRED'`, sets `vehicles.is_verified = FALSE` (or `drivers.kyc_status = 'EXPIRED'` for DL), updates `listings.status = 'PAUSED'` (`WHERE vehicle_id = ... AND status = 'ACTIVE'`), evicts Redis search cache, and notifies `OWNER` + `ADMIN_OPS`.
  4. `ADMIN_OPS` uploads renewed document to MinIO (`status = 'APPROVED'`); once all 5 docs are `APPROVED` and valid, `vehicles.is_verified` returns to `TRUE` so the Owner can **Make Available** again.
- **UI/UX & Client Validation Rules:**
  - Expiring-soon banner (`30/15/7 days`) and `"Compliance Expired — Renewal Required"` badge in both Owner Portal (`/owner/vehicles`) and Admin Ops Portal (`/admin`).
- **API Contract & Error Handling:**
  - Quartz `JOB-08` + real-time gate on `PATCH /api/v1/vehicles/{id}/availability`, `POST /api/v1/listings`, and `POST /api/v1/requests/{id}/accept`.
  - **Errors:** `422 ERR-FLT-AVAILABILITY_REQUIREMENTS_MISSING` / `ERR-KYC-DOC_EXPIRED`.
- **Database, Cache & Storage Specifications:**
  - `kyc_documents` (`status = 'EXPIRED'`, `expires_at`), `vehicles` (`is_verified = FALSE`), `drivers` (`kyc_status = 'EXPIRED'`), `listings` (`status = 'PAUSED'`), Quartz `JOB-08`, Kafka `EVT-02` / `EVT-03`.

---

## Module M04: Fleet & Driver Management (`M04-Fleet`)

### US-M04-01: `ADMIN_OPS` Registers Vehicle with PostGIS Home Base (`UNAVAILABLE`)
- **Story ID:** `US-M04-01`
- **Title & Priority:** `ADMIN_OPS` Registers Vehicle with PostGIS Home Base (`UNAVAILABLE`) (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Admin Portal (`ADMIN_OPS` only)
- **User Story:** As an Admin Operations user (`ADMIN_OPS`), I want to register a Vehicle under an onboarded `OWNER` with its registration number, category, body type, capacities, PostGIS home base, and all 5 uploaded compliance documents (**RC, Insurance, Permit, Fitness, PUC**), so that the verified truck appears in the Owner's fleet as `UNAVAILABLE` until the Owner enables it for Customers.
- **Acceptance Criteria:**
  - **Given** an authenticated `ADMIN_OPS` selects an onboarded `ownerId` and provides unique `registration_no`, valid `category_code` and `body_type_code` (`M05`), `capacity_kg > 0`, `capacity_m3 > 0`, `home_base_point` (lat/lng), and all 5 MinIO compliance doc references (`RC_BOOK`, `INSURANCE`, `PERMIT`, `FITNESS`, `PUC`) with valid future expiry dates,
  - **When** `POST /api/v1/admin/ops/vehicles` is called,
  - **Then** the system inserts `vehicles` with `owner_id = ownerId`, `created_by_ops_id = currentUser.id`, `home_base_point` as `GEOGRAPHY(Point, 4326)`, `status = 'UNAVAILABLE'`, `is_verified = TRUE`, `version = 0`, links all 5 `APPROVED` `kyc_documents`, and returns `201 Created`.
  - **Given** `registration_no` already exists in `vehicles`,
  - **When** `POST /api/v1/admin/ops/vehicles` is called,
  - **Then** the system returns `409 Conflict` (`ERR-FLT-DUPLICATE_VEHICLE`).
  - **Given** `vehicles.status = 'UNAVAILABLE'`,
  - **When** Customers search available vehicles (`M06`),
  - **Then** the vehicle does **not** display to Customers until the Owner passes the 6-point **Make Available** check (`US-M04-04`).
- **Step-by-Step User & System Flow:**
  1. `ADMIN_OPS` opens **Onboard Vehicle** in `/admin`, selects an `OWNER`, enters `registration_no`, capacities, `M05` category/body type, pins `home_base_point` on OSM map, and uploads RC, Insurance, Permit, Fitness, and PUC to MinIO.
  2. `POST /api/v1/admin/ops/vehicles` validates `ADMIN_OPS` role, uniqueness of `registration_no`, master data codes, and all 5 non-expired compliance documents, then inserts `vehicles` (`status = 'UNAVAILABLE'`, `is_verified = TRUE`) + `kyc_documents` transactionally.
- **UI/UX & Client Validation Rules:**
  - Restricted strictly to `ADMIN_OPS` (`ADMIN_SUPER` and `OWNER` cannot create vehicles); inline box-level errors for registration number, capacities (`> 0`), and all 5 compliance uploads.
- **API Contract & Error Handling:**
  - `POST /api/v1/admin/ops/vehicles` (`ADMIN_OPS`) → `201 Created`; `GET /api/v1/vehicles` (`OWNER` lists own fleet).
  - **Errors:** `400 ERR-VALIDATION`, `403 ERR-AUTH-ROLE_NOT_ALLOWED`, `409 ERR-FLT-DUPLICATE_VEHICLE`, `422 ERR-MD-INVALID_CODE`.
- **Database, Cache & Storage Specifications:**
  - `vehicles` (`id`, `owner_id`, `created_by_ops_id`, `registration_no UNIQUE`, `category_code`, `body_type_code`, `capacity_kg > 0`, `capacity_m3 > 0`, `home_base_point GEOGRAPHY(Point,4326)`, `status DEFAULT 'UNAVAILABLE'`, `is_verified DEFAULT TRUE`, `version`), `kyc_documents` (5 docs).

---

### US-M04-02: Owner Creates/Invites Driver (Consent, Multi-Owner & `ON_TRIP` Guard)
- **Story ID:** `US-M04-02`
- **Title & Priority:** Owner Creates/Invites Driver (Consent, Multi-Owner & `ON_TRIP` Guard) (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Owner Portal/App, Mobile Driver App
- **User Story:** As a Vehicle Owner (`OWNER`), I want to create or invite Drivers under my fleet while preserving `users.phone` uniqueness, requiring explicit Driver consent on existing accounts, supporting multi-Owner relationships, and blocking activation if the Driver is `ON_TRIP` for another Owner, so that Driver onboarding is secure and conflict-free.
- **Acceptance Criteria:**
  - **Given** `users.phone` is strictly `UNIQUE` across the platform,
  - **When** an `OWNER` submits `POST /api/v1/drivers` with a **new phone number**, `fullName`, and `licenseNumber`,
  - **Then** the system transactionally creates `users` + `DRIVER` in `user_roles` + 1:1 `drivers` profile (`kyc_status = 'PENDING'`) + `owner_driver_relationships` (`status = 'INVITED'`), and dispatches an OTP/Driver App invite so the Driver consents to activate.
  - **Given** the submitted `phone` **already exists** in `users` (e.g., an existing `CUSTOMER` or a `DRIVER` working with another Owner),
  - **When** `POST /api/v1/drivers` is called,
  - **Then** the system **never creates a duplicate `users` row**, creates (or reuses) the 1:1 `drivers` profile, inserts `owner_driver_relationships` (`owner_id = currentUser.id`, `driver_id`, `status = 'INVITED'`), and sends an OTP / Driver App invitation.
  - **Given** the Driver explicitly accepts the invitation (`POST /api/v1/drivers/relationships/{relationshipId}/accept`),
  - **When** the Driver is **not** currently `ON_TRIP` for another Owner,
  - **Then** the system locks the `drivers` row (`SELECT ... FOR UPDATE`), grants `DRIVER` in `user_roles` (if not already held), and transitions `owner_driver_relationships.status` to `'ACTIVE'` (allowing one Driver to hold `ACTIVE` relationships with multiple Owners).
  - **Given** the Driver is currently `ON_TRIP` for another Owner (`trips` active),
  - **When** relationship activation is attempted,
  - **Then** the system blocks activation with `409 Conflict` (`ERR-FLT-DRIVER_ON_TRIP`).
  - **Given** Owner A attempts to view, modify, or transfer Owner B's `owner_driver_relationships`,
  - **When** authorization runs,
  - **Then** the system rejects with `403 Forbidden` (`ERR-ACCESS-NOT_OWNER`).
- **Step-by-Step User & System Flow:**
  1. Owner opens `/owner/drivers` and enters 10-digit `phone` (plus `fullName` and `licenseNumber` if new) or chooses **"I drive this vehicle myself"** (`US-M02-02`).
  2. `POST /api/v1/drivers` locks/checks `users.findByPhone(phone)`: creates `users` + `DRIVER` + `drivers` if new, or reuses existing `users`, then inserts `owner_driver_relationships` (`status = 'INVITED'`, `UNIQUE (owner_id, driver_id)`).
  3. Driver logs into Flutter Driver App via Phone OTP, views pending Owner invitation, and taps **Accept**.
  4. `POST /api/v1/drivers/relationships/{id}/accept` acquires `SELECT ... FOR UPDATE` on `drivers`, verifies no active `ON_TRIP` record exists for another Owner, updates `status = 'ACTIVE'`, `accepted_at = NOW()`, and prompts Driver KYC if `kyc_status != 'VERIFIED'`.
- **UI/UX & Client Validation Rules:**
  - 10-digit numeric phone input; shows `"Invitation Sent — Awaiting Driver Consent"` badge while `INVITED` and `"Active"` once accepted; hides other Owners' relationships completely.
- **API Contract & Error Handling:**
  - `POST /api/v1/drivers` (`OWNER`), `GET /api/v1/drivers` (`OWNER`, isolated to caller's `owner_driver_relationships`), `POST /api/v1/drivers/relationships/{id}/accept` (`AUTHENTICATED` matching driver user).
  - **Errors:** `400 ERR-VALIDATION`, `403 ERR-ACCESS-NOT_OWNER`, `409 ERR-FLT-LICENSE_EXISTS` / `ERR-FLT-RELATIONSHIP_EXISTS` / `ERR-FLT-DRIVER_ON_TRIP`.
- **Database, Cache & Storage Specifications:**
  - `users` (`phone UNIQUE`), `user_roles`, `drivers` (`user_id UNIQUE NOT NULL`, `license_number UNIQUE`, `kyc_status`, `version`), `owner_driver_relationships` (`owner_id`, `driver_id`, `is_self_driver`, `status IN ('INVITED','ACTIVE','SUSPENDED','ENDED')`, `version`, `UNIQUE (owner_id, driver_id)`).

---

### US-M04-03: Assign Driver to Vehicle via `vehicle_driver_links` (Concurrency Locked)
- **Story ID:** `US-M04-03`
- **Title & Priority:** Assign Driver to Vehicle via `vehicle_driver_links` (Concurrency Locked) (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Owner
- **User Story:** As a Vehicle Owner (`OWNER`), I want to assign an eligible, KYC-verified Driver with an `ACTIVE` relationship to my vehicle via `vehicle_driver_links` using transactional locking and unique constraints, so that duplicate or simultaneous assignments across Owners or vehicles are impossible.
- **Acceptance Criteria:**
  - **Given** `vehicles.owner_id == currentUser.id`, an `owner_driver_relationships` row for `(currentUser.id, driver_id)` has `status = 'ACTIVE'`, and `drivers.kyc_status = 'VERIFIED'` (with non-expired DL and not `ON_TRIP`),
  - **When** the Owner calls `POST /api/v1/vehicles/{vehicleId}/driver-links` with `driverId`, `fromDate`, and optional `toDate`,
  - **Then** the system acquires `SELECT ... FOR UPDATE` locks on both `vehicles` and `drivers`, inserts an `ACTIVE` row into `vehicle_driver_links` (`owner_id = currentUser.id`, `relationship_id`), and returns `201 Created`.
  - **Given** either the vehicle already has an `ACTIVE` driver link OR the driver already has an `ACTIVE` link on another vehicle (including for another Owner),
  - **When** concurrent or duplicate assignment is attempted,
  - **Then** row locking + PostgreSQL partial unique indexes (`ux_vehicle_driver_links_active_vehicle`, `ux_vehicle_driver_links_active_driver`) reject the request with `409 Conflict`.
  - **Given** an Owner attempts to view or end another Owner's `vehicle_driver_links`,
  - **When** authorization runs,
  - **Then** the system rejects with `403 Forbidden` (`ERR-ACCESS-NOT_OWNER`).
- **Step-by-Step User & System Flow:**
  1. Owner selects an onboarded vehicle in `/owner/vehicles` and picks a driver from their `ACTIVE` + `VERIFIED` drivers dropdown.
  2. `POST /api/v1/vehicles/{vehicleId}/driver-links` begins `@Transactional`, locks `vehicles` and `drivers` (`SELECT ... FOR UPDATE` in deterministic UUID order to prevent deadlocks), verifies `owner_driver_relationships.status == 'ACTIVE'` and `drivers.kyc_status == 'VERIFIED'`, checks no `ON_TRIP` state, inserts `vehicle_driver_links` (`status = 'ACTIVE'`), and commits.
- **UI/UX & Client Validation Rules:**
  - Dropdown lists only drivers with `relationshipStatus == 'ACTIVE'` and `kycStatus == 'VERIFIED'` (ineligible drivers appear disabled with reason `"Awaiting Consent"`, `"KYC Pending"`, or `"Assigned to Another Vehicle"`).
- **API Contract & Error Handling:**
  - `POST /api/v1/vehicles/{vehicleId}/driver-links` (`OWNER`), `DELETE /api/v1/vehicles/{vehicleId}/driver-links/{linkId}` (`OWNER` ends link when not `BOOKED`/`ON_TRIP`).
  - **Errors:** `400 ERR-VALIDATION`, `403 ERR-ACCESS-NOT_OWNER`, `409 ERR-FLT-DRIVER_IN_USE` / `ERR-FLT-VEHICLE_IN_USE`, `422 ERR-FLT-DRIVER_NOT_VERIFIED` / `ERR-FLT-RELATIONSHIP_NOT_ACTIVE`.
- **Database, Cache & Storage Specifications:**
  - `vehicle_driver_links` (`id`, `vehicle_id`, `driver_id`, `owner_id`, `relationship_id`, `status IN ('ACTIVE','ENDED')`, `from_date`, `to_date`, `version`), partial unique indexes `ux_vehicle_driver_links_active_vehicle` (`(vehicle_id) WHERE status = 'ACTIVE'`) and `ux_vehicle_driver_links_active_driver` (`(driver_id) WHERE status = 'ACTIVE'`).

---

### US-M04-04: Owner `Make Available` (6-Point Check) & `FTL`/`PTL` Race-Condition Guards
- **Story ID:** `US-M04-04`
- **Title & Priority:** Owner `Make Available` (6-Point Check) & `FTL`/`PTL` Race-Condition Guards (`P0 - MVP`) | **Story Points:** `5` | **Target Portal/App:** Owner
- **User Story:** As a Vehicle Owner (`OWNER`), I want **Make Available** to validate all 6 readiness requirements (showing exact missing items if any fail) and **Unavailable** to coordinate safely with active `FTL` and `PTL` bookings under transactional locking, so that Customers see only eligible vehicles and zero conflicting state updates occur.
- **Acceptance Criteria:**
  - **Given** a newly registered vehicle starts as `vehicles.status = 'UNAVAILABLE'`,
  - **When** the `OWNER` clicks **Make Available** (`PATCH /api/v1/vehicles/{vehicleId}/availability` with `available = true`),
  - **Then** inside `@Transactional` with `SELECT ... FOR UPDATE` and JPA `@Version`, the backend rechecks vehicle status and evaluates all **6 readiness checks**:
    1. **RC, Insurance, Permit, Fitness, and PUC** are `APPROVED` and non-expired (`expires_at >= CURRENT_DATE`),
    2. An **`ACTIVE` Driver** is linked to the vehicle (`vehicle_driver_links.status = 'ACTIVE'`),
    3. **Driver KYC is `APPROVED`** (not `SUSPENDED` / `EXPIRED`) with valid `license_expiry >= CURRENT_DATE`,
    4. **Current vehicle location** (`availableLocation`) is provided,
    5. **`FTL` / `PTL` selection** (`loadType`) is provided,
    6. **Freight rate and capacity** (`priceModel`, `priceAmount`, `capacityKg`, `capacityM3`) are configured.
  - **Given** all 6 checks pass,
  - **When** committed,
  - **Then** the backend publishes or activates the `M06` listing (`status = 'ACTIVE'`), updates `vehicles.status = 'LISTED'`, invalidates Redis search cache, and displays the vehicle to Customers.
  - **Given** one or more of the 6 checks fail,
  - **When** validation completes,
  - **Then** the backend rejects with `422 Unprocessable Entity` and returns `missingRequirements[]` listing **every exact unmet requirement** so the Owner UI displays them inline.
  - **Given** the Owner clicks **Unavailable** (`available = false`),
  - **When** the vehicle is on an **`FTL`** booking (`BOOKED` or `ON_TRIP`),
  - **Then** the backend **blocks** the `UNAVAILABLE` transition with `409 Conflict` (`ERR-FLT-VEHICLE_IN_USE`), while `FTL` listings are automatically hidden from Customer search once `BOOKED`.
  - **Given** the Owner clicks **Unavailable** (`available = false`),
  - **When** the vehicle has an active **`PTL`** listing with accepted partial shipments in progress,
  - **Then** the backend **pauses new bookings** (`listings.status = 'PAUSED'`) and hides the listing from Customer search while allowing existing accepted shipments/trips to finish cleanly.
- **Step-by-Step User & System Flow:**
  1. Owner opens `/owner/vehicles` (`my_vehicles.html`), clicks **Make Available**, confirms current location, `FTL`/`PTL`, rate, and capacity, and submits `PATCH /api/v1/vehicles/{vehicleId}/availability`.
  2. Backend locks `vehicles` (`SELECT ... FOR UPDATE` + `@Version`), rechecks current status, runs all 6 checks, and either activates `listings` (`ACTIVE`) or returns `422` with `missingRequirements[]`.
  3. When toggling **Unavailable**, backend locks `vehicles` + `listings`, rechecks status, blocks if `FTL` is `BOOKED`/`ON_TRIP`, or pauses `PTL` new bookings while preserving active shipments.
- **UI/UX & Client Validation Rules:**
  - If `422` returns `missingRequirements[]`, render a clear checklist modal/banner showing each missing item in plain language (e.g., `"Fitness certificate expired"`, `"No active approved driver linked"`, `"Freight rate not configured"`).
- **API Contract & Error Handling:**
  - `PATCH /api/v1/vehicles/{vehicleId}/availability` (`OWNER`), `PATCH /api/v1/vehicles/{vehicleId}/status` (`OWNER`).
  - **Errors:** `403 ERR-ACCESS-NOT_OWNER`, `409 ERR-FLT-VEHICLE_IN_USE` / `@Version` conflict, `422 ERR-FLT-AVAILABILITY_REQUIREMENTS_MISSING` (`{ code, message, missingRequirements: [...], traceId }`).
- **Database, Cache & Storage Specifications:**
  - `vehicles` (`status`, `is_verified`, `version`), `kyc_documents` (5 docs `APPROVED` & valid), `vehicle_driver_links` (`ACTIVE`), `drivers` (`APPROVED` & non-expired), `listings` (`ACTIVE` / `PAUSED` / `BOOKED`, `version`), Redis search cache invalidation.

---

## Module M05: Master Data Management (`M05-MasterData`)

### US-M05-01: Manage Vehicle Categories & Body Types
- **Story ID:** `US-M05-01`
- **Title & Priority:** Manage Vehicle Categories & Body Types (`P0 - MVP`) | **Story Points:** `3` | **Target Portal/App:** Admin
- **User Story:** As a Platform Admin, I want to create and maintain standardized vehicle `category_code` and `body_type_code` values, so that Owners register vehicles consistently and Customers can filter searches accurately.
- **Acceptance Criteria:**
  - **Given** an authenticated `ADMIN_SUPER` or `ADMIN_OPS` submits a new vehicle category (`HCV_14_WHEEL`) or body type (`CLOSED_CONTAINER`) with display labels and active flag,
  - **When** the master data endpoint is called,
  - **Then** the system persists the entry, invalidates the Redis master-data cache, and returns `201 Created`.
  - **Given** a `category_code` or `body_type_code` already exists,
  - **When** a duplicate code is submitted,
  - **Then** the system returns `409 Conflict`.
- **Step-by-Step User & System Flow:**
  1. Admin opens `/admin/config` (`system_configuration.html`) → Vehicle Categories / Body Types tab.
  2. Enters `code`, `label`, `isActive` and submits.
  3. Backend validates uppercase alphanumeric/underscore (`<= 40` chars), inserts into PostgreSQL, evicts Redis key `md:vehicles`, and returns `201 Created`.
- **UI/UX & Client Validation Rules:**
  - Auto-uppercase `code` input; inline error for spaces/special characters or duplicate code.
- **API Contract & Error Handling:**
  - `POST /api/v1/admin/master-data/vehicle-categories`, `POST /api/v1/admin/master-data/body-types` (`ADMIN_SUPER`, `ADMIN_OPS`).
  - **Errors:** `400 ERR-VALIDATION`, `403 ERR-AUTH-ROLE_NOT_ALLOWED`, `409 ERR-MD-DUPLICATE_CODE`.
- **Database, Cache & Storage Specifications:**
  - `vehicle_categories`, `vehicle_body_types` (`code VARCHAR(40) PRIMARY KEY`, `label VARCHAR(100)`, `is_active BOOLEAN`), Redis cache `md:vehicles`.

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
- **Step-by-Step User & System Flow:**
  1. Admin opens Cargo Materials in `/admin/config`.
  2. Submits `POST /api/v1/admin/master-data/materials` `{ code, label, isActive }`.
  3. Backend persists material, refreshes Redis key `md:materials`, and returns `201 Created`.
- **UI/UX & Client Validation Rules:**
  - Inline validation on material code (`<= 40` chars, uppercase/underscore). POD remark codes displayed as read-only canonical tags.
- **API Contract & Error Handling:**
  - `POST /api/v1/admin/master-data/materials` (`ADMIN_SUPER`, `ADMIN_OPS`), `GET /api/v1/master-data/pod-remarks`.
  - **Errors:** `400 ERR-VALIDATION`, `409 ERR-MD-DUPLICATE_CODE`.
- **Database, Cache & Storage Specifications:**
  - `cargo_materials` table, `pods.remarks` (`CHECK (remarks IN ('OK','DAMAGED','SHORT','WET','TAMPERED'))`), Redis cache `md:materials`.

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
- **Step-by-Step User & System Flow:**
  1. `ADMIN_SUPER` edits a config key in `/admin/config` (`system_configuration.html`) and clicks **Save**.
  2. `PUT /api/v1/admin/master-data/configs/{key}` validates positive integer bounds, updates `platform_configs`, writes an audit log, refreshes Redis key `md:configs`, and returns `200 OK`.
- **UI/UX & Client Validation Rules:**
  - Numeric input with min-value validation (`> 0`); displays confirmation toast `"Configuration updated"`.
- **API Contract & Error Handling:**
  - `PUT /api/v1/admin/master-data/configs/{key}` (`ADMIN_SUPER`): `{ "value": "30" }` → `200 OK`.
  - **Errors:** `400 ERR-VALIDATION`, `403 ERR-AUTH-ROLE_NOT_ALLOWED`, `404 ERR-MD-CONFIG_NOT_FOUND`.
- **Database, Cache & Storage Specifications:**
  - `platform_configs` (`key`, `value`, `updated_by`, `updated_at`), `config_audit_logs`, Redis cache `md:configs`.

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
  - **Then** the Core Service loads active entries (`is_active = TRUE`) from PostgreSQL, repopulates Redis, and returns `200 OK`.
- **Step-by-Step User & System Flow:**
  1. Portal or Flutter app mounts onboarding/search screen and calls `GET /api/v1/master-data/vehicles` and `GET /api/v1/master-data/materials`.
  2. Service checks Redis (`md:vehicles`, `md:materials`); on cache hit returns immediately; on cache miss queries PostgreSQL (`WHERE is_active = TRUE`), populates Redis with TTL, and returns `200 OK`.
- **UI/UX & Client Validation Rules:**
  - Dropdowns show loading skeleton while fetching; only active entries are selectable.
- **API Contract & Error Handling:**
  - `GET /api/v1/master-data/vehicles`, `GET /api/v1/master-data/materials` (`PUBLIC` / `AUTHENTICATED`) → `200 OK`.
- **Database, Cache & Storage Specifications:**
  - PostgreSQL master data tables + Redis 7 read-through cache (`md:vehicles`, `md:materials`).
