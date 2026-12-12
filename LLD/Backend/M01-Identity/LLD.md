# LLD: M01 Identity & Access Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M01 |
| Module Name | Identity & Access |
| Purpose | Sign up and log in with mobile OTP, issue tokens, manage roles and sessions |
| Requirements | FR-01, FR-02, FR-05, FR-06, FR-84 (admin roles), NFR-04 |
| Web Screens | WS-COM-01, WS-COM-02, WS-ADM-21 |
| APIs | API-AUTH-01 … API-AUTH-09 |
| Tables | T-users, T-user_roles, T-otp_challenges, T-refresh_tokens, T-devices |
| Events | EVT-01 UserRegistered |
| Config | CFG-23 (OTP), CFG-30 (token/session) |
| Errors | ERR-AUTH-OTP_INVALID, ERR-AUTH-OTP_EXPIRED, ERR-AUTH-OTP_LOCKED, ERR-AUTH-ROLE_NOT_ALLOWED |

---

## 2. Business Rules

### 2.1 OTP Rules
1. OTP = 6 digits, valid for **5 min**, max **3 wrong attempts**, then locked for 15 min.
2. Max 5 OTPs per phone per hour.
3. The first OTP verify for a new phone returns `registrationRequired=true`.

### 2.2 Registration & Role Governance
1. **`users.phone` UNIQUE:** Never create duplicate user accounts for the same mobile number across any role.
2. **Customer Self-Service (`API-AUTH-03`):** Public registration assigns `CUSTOMER` only (individual goods owners).
3. **Role-Separated Onboarding:**
   - **`ADMIN_SUPER`** provisions **`ADMIN_OPS`** (plus `ADMIN_FINANCE`, `ADMIN_SUPPORT`, and `BIZ_ADMIN`) accounts with unique **`username`** (and/or `email`), an Admin-assigned initial **BCrypt `password_hash`**, `must_change_password = TRUE`, and TOTP MFA (for `ADMIN_*`). `ADMIN_SUPER` does not onboard Owners or Vehicles.
   - **`ADMIN_OPS`** onboards **Vehicle Owners (`OWNER`)** into the platform (with optional `username` + initial `password_hash` and `must_change_password = TRUE`, while preserving `users.phone UNIQUE`).
   - **`OWNER`** creates or invites **Drivers (`DRIVER`)** in `M04`:
     - **New phone:** creates `User` + `DRIVER` role + 1:1 `Driver Profile` + `owner_driver_relationships`.
     - **Existing phone:** reuses existing `User` and sends an OTP / Driver App invitation requiring explicit Driver consent before linking.
     - **Owner-Driver ("I drive this vehicle myself"):** reuses the Owner's same `User` account by adding `DRIVER` to `user_roles`.
4. One user can hold multiple roles (JWT carries the full list of granted roles).

### 2.3 Token Management
1. Access token (JWT, RS256) **15 min**.
2. Refresh token **30 days**, rotating, stored **hashed**, and linked to a device.
3. **Logout all devices** (FR-05) revokes all refresh tokens of the user.
4. Web session times out after **30 min idle**.

### 2.4 Unified Customer-Login Credential Identification, Instant HTML Routing & Password Change
1. **Single Login Entry Point (`/` / `/index.html`):**
   - Self-service individual **Customers (`CUSTOMER`)** authenticate via **Mobile + 6-Digit OTP** (`API-AUTH-01`, `API-AUTH-02`).
   - All **Admin-enrolled users** (`ADMIN_SUPER`, `ADMIN_OPS`, `ADMIN_FINANCE`, `ADMIN_SUPPORT`, `BIZ_ADMIN`, `BIZ_*`, and credential-provisioned `OWNER` accounts) can log in directly on the **Customer Login page (`/`)** using their **Username (or Email) & Password** (`API-AUTH-07`: `POST /api/v1/auth/login/credentials`). If `users.mfa_enabled = TRUE` (Admin accounts), the 6-digit TOTP code is verified in the same flow (or `/admin/login` direct entry).
2. **Zero-Friction Role Identification & Direct HTML Navigation (`redirectUrl`):**
   - Upon matching `username`/`email` + `BCrypt(password)` against `users` in PostgreSQL, the backend immediately queries `user_roles` and computes a deterministic `redirectUrl` so the browser navigates straight to the user's respective HTML workspace with **zero intermediate screens or time waste**:
     - `ADMIN_SUPER`, `ADMIN_OPS`, `ADMIN_FINANCE`, `ADMIN_SUPPORT` → `/admin/dashboard.html`
     - `BIZ_ADMIN`, `BIZ_BOOKER`, `BIZ_APPROVER`, `BIZ_FINANCE`, `BIZ_VIEWER` → `/business/dashboard.html`
     - `OWNER` → `/owner/dashboard.html`
     - `CUSTOMER` → `/customer/dashboard.html`
3. **Mandatory / Self-Service Change Password for Admin-Created Passwords (`API-AUTH-09`):**
   - Whenever an Admin creates or resets a user's password, `users.must_change_password` is set to `TRUE`.
   - Login returns `mustChangePassword: true` so the target HTML page immediately surfaces a **Change Password** modal/option (and keeps **Change Password** permanently accessible in the portal header).
   - `POST /api/v1/auth/password/change` verifies `currentPassword`, validates strong `newPassword` rules (min 8 chars, upper, lower, digit, special character, `newPassword != currentPassword`), updates `users.password_hash` (BCrypt), sets `must_change_password = FALSE` and `password_changed_at = NOW()`, revokes other refresh tokens, and logs an audit event.
4. Social sign-in (`API-AUTH-08`) remains optional (FR-01) and links to the same `users` account by verified phone.

---

## 3. Class Diagram

```
com.transtrack.core.identity/
├── api/
│   ├── AuthController.java
│   ├── dto/
│   │   ├── SendOtpRequest.java
│   │   ├── VerifyOtpRequest.java
│   │   ├── RegisterRequest.java
│   │   ├── RefreshTokenRequest.java
│   │   ├── LogoutRequest.java
│   │   ├── CredentialLoginRequest.java
│   │   ├── ChangePasswordRequest.java
│   │   ├── SocialLoginRequest.java
│   │   ├── AuthResponse.java
│   │   └── UserResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── SendOtpUseCase.java
│   ├── VerifyOtpUseCase.java
│   ├── RegisterUseCase.java
│   ├── RefreshTokenUseCase.java
│   ├── LogoutUseCase.java
│   ├── CredentialLoginUseCase.java
│   ├── ChangePasswordUseCase.java
│   ├── SocialLoginUseCase.java
│   └── LogoutAllDevicesUseCase.java
├── domain/
│   ├── User.java (Entity)
│   ├── UserRole.java (Entity)
│   ├── OtpChallenge.java (Entity)
│   ├── RefreshToken.java (Entity)
│   ├── Device.java (Entity)
│   ├── Role.java (Enum: CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER, ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE, ADMIN_SUPPORT, PARTNER_API)
│   ├── UserStatus.java (Enum: ACTIVE, SUSPENDED, BLOCKED, DELETED)
│   ├── OtpPurpose.java (Enum: LOGIN, REGISTER, FORGOT)
│   └── AuthPolicy.java (Domain service for OTP/token rules)
├── infrastructure/
│   ├── UserRepository.java (JPA)
│   ├── UserRoleRepository.java (JPA)
│   ├── OtpChallengeRepository.java (JPA)
│   ├── RefreshTokenRepository.java (JPA)
│   ├── DeviceRepository.java (JPA)
│   ├── JwtTokenService.java (RS256 sign/verify)
│   ├── OtpService.java (generate, HMAC hash, verify)
│   ├── RedisOtpRateLimiter.java
│   └── AdminMfaService.java (TOTP)
├── events/
│   └── UserRegisteredEvent.java
├── jobs/
│   └── (none - OTP cleanup via TTL)
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-AUTH-01: Send OTP
```yaml
api_id: API-AUTH-01
name: Send OTP
method: POST
path: /api/v1/auth/otp/send
roles: [PUBLIC]
headers: { Idempotency-Key: <uuid> }
request_body:
  phone: string (E.164 format, required)
  purpose: enum [LOGIN, REGISTER, FORGOT]
validations:
  - phone format valid
  - rate limit: max 5 OTP/phone/hour (Redis)
effects:
  - generate 6-digit OTP
  - hash with HMAC-SHA256 (key from Secrets Manager)
  - store in T-otp_challenges with expires_at = now + 5 min
  - send via SMS adapter (MSG91/Twilio)
response_200: { challengeId, expiresAt, serverTime }
errors: [ERR-VALIDATION, ERR-AUTH-OTP_LOCKED]
requirements: [FR-01, FR-06]
```

### 4.2 API-AUTH-02: Verify OTP
```yaml
api_id: API-AUTH-02
name: Verify OTP
method: POST
path: /api/v1/auth/otp/verify
roles: [PUBLIC]
headers: { Idempotency-Key: <uuid> }
request_body:
  challengeId: uuid
  otp: string (6 digits)
validations:
  - challenge exists and not expired
  - attempts < 3 (else ERR-AUTH-OTP_LOCKED)
  - HMAC verify matches
effects:
  - if new phone: return { registrationRequired: true, tempToken }
  - if existing user: issue access + refresh tokens
  - increment attempts on failure
response_200: 
  - registered: { accessToken, refreshToken, user, roles, serverTime }
  - new: { registrationRequired: true, tempToken, serverTime }
errors: [ERR-AUTH-OTP_INVALID, ERR-AUTH-OTP_EXPIRED, ERR-AUTH-OTP_LOCKED]
requirements: [FR-01]
```

### 4.3 API-AUTH-03: Complete Registration
```yaml
api_id: API-AUTH-03
name: Complete Registration
method: POST
path: /api/v1/auth/register
roles: [PUBLIC]
headers: { Authorization: Bearer <tempToken>, Idempotency-Key: <uuid> }
request_body:
  name: string (required, max 100)
  roles: array of Role (required, at least one)
  companyId: uuid (optional, for BIZ_* roles)
validations:
  - tempToken valid and not used
  - roles allowed for channel (driver only via invite)
  - company exists if BIZ_* role
effects:
  - create User + UserRole entries
  - mark tempToken used
  - issue access + refresh tokens
  - publish EVT-01 UserRegistered
response_200: { accessToken, refreshToken, user, roles, serverTime }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED, ERR-VALIDATION]
requirements: [FR-02]
```

### 4.4 API-AUTH-04: Refresh Token
```yaml
api_id: API-AUTH-04
name: Refresh Access Token
method: POST
path: /api/v1/auth/token/refresh
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER, ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE, ADMIN_SUPPORT, PARTNER_API]
headers: { Authorization: Bearer <accessToken>, Idempotency-Key: <uuid> }
request_body:
  refreshToken: string (required)
validations:
  - refresh token hash matches stored
  - not revoked, not expired
  - device matches
effects:
  - rotate: invalidate old, issue new access + refresh
  - update T-refresh_tokens
response_200: { accessToken, refreshToken, serverTime }
errors: [ERR-AUTH-OTP_INVALID, ERR-ACCESS-NOT_OWNER]
requirements: [NFR-04]
```

### 4.5 API-AUTH-05: Logout Device
```yaml
api_id: API-AUTH-05
name: Logout This Device
method: POST
path: /api/v1/auth/logout
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER, ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE, ADMIN_SUPPORT]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body: {}
validations:
  - refresh token belongs to caller
effects:
  - revoke the device's refresh token
response_200: { success: true }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-05]
```

### 4.6 API-AUTH-06: Logout All Devices
```yaml
api_id: API-AUTH-06
name: Logout All Devices
method: POST
path: /api/v1/auth/logout-all
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER, ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE, ADMIN_SUPPORT]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body: {}
validations:
  - caller authenticated
effects:
  - revoke ALL refresh tokens for the user
response_200: { success: true, revokedCount: int }
errors: []
requirements: [FR-05]
```

### 4.7 API-AUTH-07: Unified Credential Login (Customer Login Page -> Instant Role Redirect)
```yaml
api_id: API-AUTH-07
name: Unified Username & Password Login (Customer Login Entry + Instant Portal Redirect)
method: POST
path: /api/v1/auth/login/credentials  (alias: /api/v1/auth/admin/login)
roles: [PUBLIC]
headers: { Idempotency-Key: <uuid> }
request_body:
  username: string (matches users.username case-insensitively, users.email, or users.phone)
  password: string (BCrypt-verified against users.password_hash)
  totp: string (6 digits, required when users.mfa_enabled == true)
validations:
  - user exists in T-users, status/is_active == ACTIVE, and password_hash is present
  - BCrypt password matches
  - if user.mfa_enabled == true: TOTP valid (RFC 6238 window ±1, replay-protected)
effects:
  - load all granted roles from T-user_roles
  - resolve deterministic target HTML page (redirectUrl):
      ADMIN_* -> /admin/dashboard.html
      BIZ_*   -> /business/dashboard.html
      OWNER   -> /owner/dashboard.html
      CUSTOMER -> /customer/dashboard.html
  - issue access + refresh tokens
response_200: { accessToken, refreshToken, user, roles, redirectUrl, mustChangePassword, serverTime }
errors: [ERR-AUTH-INVALID_CREDENTIALS, ERR-AUTH-MFA_REQUIRED, ERR-AUTH-OTP_INVALID, ERR-AUTH-ACCOUNT_INACTIVE]
requirements: [FR-01, FR-84]
```

### 4.8 API-AUTH-08: Social Login
```yaml
api_id: API-AUTH-08
name: Social Login (Google/Apple)
method: POST
path: /api/v1/auth/social
roles: [PUBLIC]
headers: { Idempotency-Key: <uuid> }
request_body:
  provider: enum [GOOGLE, APPLE]
  idToken: string
validations:
  - verify idToken with provider
  - email verified by provider
  - link to existing user by verified phone or create new
effects:
  - if linked: issue tokens for existing user
  - if new: return registrationRequired
response_200: { accessToken?, refreshToken?, registrationRequired?, tempToken?, serverTime }
errors: [ERR-VALIDATION]
requirements: [FR-01]
```

### 4.9 API-AUTH-09: Change Password (Self-Service for Admin-Enrolled Users)
```yaml
api_id: API-AUTH-09
name: Change Password
method: POST
path: /api/v1/auth/password/change
roles: [ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE, ADMIN_SUPPORT, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER, OWNER, CUSTOMER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  currentPassword: string (required)
  newPassword: string (required, min 8 chars, upper + lower + digit + special, != currentPassword)
validations:
  - caller authenticated and active
  - BCrypt(currentPassword) matches users.password_hash
  - newPassword meets complexity policy and differs from currentPassword
effects:
  - update users.password_hash = BCrypt(newPassword)
  - set users.must_change_password = false, users.password_changed_at = now()
  - revoke refresh tokens on other devices
  - write audit log entry PASSWORD_CHANGED
response_200: { changed: true, mustChangePassword: false, passwordChangedAt, serverTime }
errors: [ERR-AUTH-INVALID_CREDENTIALS, ERR-VALIDATION]
requirements: [FR-01, FR-84, NFR-04]
```

---

## 5. Database Schema (DDL)

```sql
-- V01__identity_users.sql
CREATE TABLE users (
    id                   uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    phone                varchar(20) NOT NULL UNIQUE,
    username             varchar(80) UNIQUE,
    name                 varchar(100),
    email                varchar(255) UNIQUE,
    password_hash        varchar(255),
    must_change_password boolean NOT NULL DEFAULT false,
    password_changed_at  timestamptz,
    totp_secret          varchar(128),
    mfa_enabled          boolean NOT NULL DEFAULT false,
    photo_file_id        uuid,
    language             varchar(10) NOT NULL DEFAULT 'en',
    status               varchar(20) NOT NULL DEFAULT 'ACTIVE',
    deleted_at           timestamptz,
    version              integer NOT NULL DEFAULT 0,
    created_at           timestamptz NOT NULL DEFAULT now(),
    updated_at           timestamptz NOT NULL DEFAULT now(),
    created_by           uuid,
    updated_by           uuid
);
CREATE INDEX ix_users_phone ON users(phone);
CREATE UNIQUE INDEX ix_users_username_lower ON users(LOWER(username)) WHERE username IS NOT NULL;
CREATE INDEX ix_users_status ON users(status);

-- V02__identity_user_roles.sql
CREATE TABLE user_roles (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role            varchar(30) NOT NULL,
    company_id      uuid,
    version         integer NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_user_roles_unique ON user_roles(user_id, role, company_id);

-- V03__identity_otp_challenges.sql
CREATE TABLE otp_challenges (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    phone           varchar(20) NOT NULL,
    purpose         varchar(20) NOT NULL,
    otp_hash        varchar(64) NOT NULL,
    expires_at      timestamptz NOT NULL,
    attempts        integer NOT NULL DEFAULT 0,
    version         integer NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_otp_phone_purpose ON otp_challenges(phone, purpose);
-- TTL cleanup job removes expired rows

-- V04__identity_refresh_tokens.sql
CREATE TABLE refresh_tokens (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    device_id       uuid NOT NULL,
    token_hash      varchar(64) NOT NULL,
    expires_at      timestamptz NOT NULL,
    revoked_at      timestamptz,
    version         integer NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_refresh_user ON refresh_tokens(user_id);
CREATE INDEX ix_refresh_device ON refresh_tokens(device_id);

-- V05__identity_devices.sql
CREATE TABLE devices (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id         uuid NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    platform        varchar(20) NOT NULL,
    app             varchar(30) NOT NULL,
    fcm_token       text,
    app_version     varchar(20),
    last_seen_at    timestamptz,
    version         integer NOT NULL DEFAULT 0,
    created_at      timestamptz NOT NULL DEFAULT now(),
    updated_at      timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_devices_user ON devices(user_id);
```

---

## 6. Events

### EVT-01: UserRegistered
```json
{
  "eventId": "uuid",
  "type": "UserRegistered",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "userId": "uuid",
    "roles": ["CUSTOMER"],
    "phone": "+919876543210"
  }
}
```
- Topic: `user-events`
- Producer: M01
- Consumers: M19 (referral check), M22 (welcome bonus)

---

## 7. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| CFG-23.otp.length | 6 | Global | OTP digit count |
| CFG-23.otp.validityMinutes | 5 | Global | OTP expiry |
| CFG-23.otp.maxAttempts | 3 | Global | Wrong attempts before lock |
| CFG-23.otp.lockoutMinutes | 15 | Global | Lockout duration |
| CFG-23.otp.maxPerHour | 5 | Global | Rate limit per phone |
| CFG-30.auth.accessTokenMinutes | 15 | Global | JWT access token TTL |
| CFG-30.auth.refreshTokenDays | 30 | Global | Refresh token TTL |
| CFG-30.auth.webIdleMinutes | 30 | Global | Web session idle timeout |
| CFG-30.auth.totpWindow | 1 | Global | TOTP verification window |

---

## 8. Error Codes

| Code | HTTP | When |
|------|------|------|
| ERR-AUTH-OTP_INVALID | 400 | Wrong OTP |
| ERR-AUTH-OTP_EXPIRED | 410 | OTP expired |
| ERR-AUTH-OTP_LOCKED | 429 | Too many attempts (3) |
| ERR-AUTH-ROLE_NOT_ALLOWED | 403 | Role cannot use this API / driver not invited |

---

## 9. Sequence Diagrams

### 9.1 OTP Login Flow (New User)
```mermaid
sequenceDiagram
    actor U as User
    participant FE as Frontend (Web/App)
    participant API as AuthController
    participant OS as OtpService
    participant SMS as SMS Adapter
    participant DB as Database
    
    U->>FE: Enter phone
    FE->>API: POST /auth/otp/send {phone, purpose: REGISTER}
    API->>OS: generate OTP
    OS->>DB: Store otp_challenge (HMAC hash)
    API->>SMS: Send OTP
    SMS-->>U: SMS with 6-digit code
    U->>FE: Enter OTP
    FE->>API: POST /auth/otp/verify {challengeId, otp}
    API->>OS: Verify HMAC
    OS-->>API: Valid + registrationRequired=true
    API-->>FE: {registrationRequired: true, tempToken}
    FE->>U: Show registration form
    U->>FE: Enter name, select role
    FE->>API: POST /auth/register {name, roles} + tempToken
    API->>DB: Create User + UserRoles
    API->>Kafka: Publish UserRegistered
    API-->>FE: {accessToken, refreshToken, user, roles}
```

### 9.2 Token Refresh Flow
```mermaid
sequenceDiagram
    actor FE as Frontend
    participant API as AuthController
    participant TS as TokenService
    participant RT as RefreshTokenRepository
    
    FE->>API: POST /auth/token/refresh {refreshToken}
    API->>TS: Validate JWT signature
    API->>RT: Find by deviceId, check hash, not revoked
    RT-->>API: Valid
    API->>RT: Invalidate old, save new hash
    API->>TS: Generate new access + refresh tokens
    API-->>FE: {accessToken, refreshToken, serverTime}
```

---

## 10. Security Considerations

1. **OTP Hashing**: OTP stored as HMAC-SHA256 with key from AWS Secrets Manager (not plaintext).
2. **Refresh Token Rotation**: Each refresh invalidates the old token; replay detection revokes all tokens.
3. **Device Binding**: Refresh tokens tied to device ID; logout-all revokes all.
4. **Admin MFA**: TOTP required for admin roles; backup codes stored encrypted.
5. **Rate Limiting**: Redis counters for OTP send/verify per phone/IP.
6. **No PII in Logs**: OTP, tokens, phone numbers masked in logs.

---

## 11. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M01-01 | Valid OTP login | 200 + tokens |
| TC-M01-02 | Wrong OTP (1st attempt) | 400 ERR-AUTH-OTP_INVALID, attempts=1 |
| TC-M01-03 | Wrong OTP (3rd attempt) | 429 ERR-AUTH-OTP_LOCKED, locked 15 min |
| TC-M01-04 | Expired OTP | 410 ERR-AUTH-OTP_EXPIRED |
| TC-M01-05 | New user registration | User + roles created, EVT-01 published |
| TC-M01-06 | Driver registration without invite | 403 ERR-AUTH-ROLE_NOT_ALLOWED |
| TC-M01-07 | Token refresh (valid) | 200 + new tokens, old revoked |
| TC-M01-08 | Token refresh (replay) | All tokens revoked, 401 |
| TC-M01-09 | Logout all devices | All refresh tokens revoked |
| TC-M01-10 | Admin login with valid TOTP | 200 + tokens |
| TC-M01-11 | Admin login with invalid TOTP | 400 ERR-AUTH-OTP_INVALID |
| TC-M01-12 | OTP rate limit (6th in hour) | 429 ERR-AUTH-OTP_LOCKED |

---

## 12. Traceability

| Requirement | API | Table | Event | Test |
|-------------|-----|-------|-------|------|
| FR-01 | API-AUTH-01, 02, 08 | T-users, T-otp_challenges | EVT-01 | TC-M01-01 to 04 |
| FR-02 | API-AUTH-03 | T-users, T-user_roles | EVT-01 | TC-M01-05, 06 |
| FR-05 | API-AUTH-05, 06 | T-refresh_tokens | - | TC-M01-07, 09 |
| FR-06 | API-AUTH-01, 02 | T-otp_challenges | - | TC-M01-01, 02 |
| FR-84 | API-AUTH-07 | T-users, T-user_roles | - | TC-M01-10, 11 |
| NFR-04 | All | All | - | TC-M01-07, 08 (token security) |