# LLD: M22 Monetization Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M22 |
| Module Name | Monetization |
| Purpose | Commission, subscriptions, featured listings, referrals, loyalty, platform invoices |
| Requirements | FR-73, FR-216 – FR-221 |
| Web Screens | WS-OWN-19, WS-CUS-09 (loyalty), WS-ADM-16 |
| APIs | API-MON-01 … API-MON-05, API-ADM-09 |
| Tables | T-plans, T-subscriptions, T-featured_listings, T-referrals, T-loyalty_points, T-platform_invoices |
| Jobs | JOB-25 SubscriptionRenewalJob |

---

## 2. Business Rules

### 2.1 Commission (FR-216)
- % by vehicle type × route type × listing type
- RETURN_LOAD lower commission

### 2.2 Plans (FR-217)
- Free / Silver / Gold → listing limits, featured credits, commission discount, advanced reports

### 2.3 Featured Listings (FR-218)
- `featured_until` boosts ranking (Phase 3)

### 2.4 Referral (FR-219)
- Unique code → reward after referee's first completed trip

### 2.5 Loyalty (FR-220)
- Points per completed trip → redeem as discount via wallet (Phase 3)

### 2.6 Platform Invoice (FR-221)
- Commission and subscription invoice with GST

---

## 3. Class Diagram

```
com.transtrack.core.monetization/
├── api/
│   ├── MonetizationController.java
│   ├── AdminMonetizationController.java
│   ├── dto/
│   │   ├── PlanResponse.java
│   │   ├── SubscriptionRequest.java
│   │   ├── SubscriptionResponse.java
│   │   ├── FeaturedListingRequest.java
│   │   ├── ReferralResponse.java
│   │   ├── LoyaltyResponse.java
│   │   ├── PlatformInvoiceResponse.java
│   │   └── CommissionRuleResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── GetPlansUseCase.java
│   ├── SubscribeUseCase.java
│   ├── BoostListingUseCase.java
│   ├── GetReferralUseCase.java
│   ├── ApplyReferralUseCase.java
│   ├── GetLoyaltyUseCase.java
│   ├── RedeemLoyaltyUseCase.java
│   ├── GetPlatformInvoicesUseCase.java
│   └── ManageCommissionRulesUseCase.java
├── domain/
///   ├── Plan.java (Entity)
///   ├── Subscription.java (Entity)
///   ├── FeaturedListing.java (Entity)
///   ├── Referral.java (Entity)
///   ├── LoyaltyPoints.java (Entity)
///   ├── PlatformInvoice.java (Entity)
///   ├── MonetizationPolicy.java (Domain service)
///   ├── CommissionCalculator.java (Domain service)
///   └── ReferralProcessor.java
├── infrastructure/
///   ├── PlanRepository.java (JPA)
///   ├── SubscriptionRepository.java (JPA)
///   ├── FeaturedListingRepository.java (JPA)
///   ├── ReferralRepository.java (JPA)
///   ├── LoyaltyPointsRepository.java (JPA)
///   ├── PlatformInvoiceRepository.java (JPA)
///   └── InvoiceGenerator.java (PDF)
├── events/
///   └── (none)
├── jobs/
///   └── SubscriptionRenewalJob.java
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-MON-01: Plans & Subscriptions
```yaml
api_id: API-MON-01
name: Get Plans / Subscribe
method: GET /plans  ·  POST /subscriptions
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
request_body (POST):
  planId: uuid (required)
  paymentOrderId: uuid (from API-PAY-01)
validations:
  - plan exists, active
  - payment verified
effects:
  - GET: return all plans with benefits
  - POST: create Subscription, apply benefits
response_200: GET: { plans: [...] } / POST: { subscriptionId, status: ACTIVE, validUntil, serverTime }
errors: [ERR-VALIDATION, ERR-ACCESS-NOT_OWNER]
requirements: [FR-217]
```

### 4.2 API-MON-02: Boost Listing (Featured)
```yaml
api_id: API-MON-02
name: Boost Listing
method: POST
path: /api/v1/listings/{listingId}/feature
roles: [OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  days: integer (required)
  paymentOrderId: uuid (from API-PAY-01)
validations:
  - listing belongs to caller, status=ACTIVE
  - payment verified
  - plan allows featured (or pay per use)
effects:
  - set listing.featured_until = now + days
  - create FeaturedListing record
response_200: { listingId, featuredUntil, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-218]
```

### 4.3 API-MON-03: Referral
```yaml
api_id: API-MON-03
name: Referral Program
method: GET /me/referral  ·  POST /referrals/apply
roles: [CUSTOMER, OWNER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
request_body (POST):
  referralCode: string (required)
validations:
  - code valid, not used by caller
  - referee not same as referrer
effects:
  - GET: return referrer's code, stats
  - POST: link referee to referrer, reward on first completed trip
response_200: GET: { code, referralsCount, rewardsEarned } / POST: { applied: true, referrerId, serverTime }
errors: [ERR-VALIDATION]
requirements: [FR-219]
```

### 4.4 API-MON-04: Loyalty Points
```yaml
api_id: API-MON-04
name: Loyalty Points
method: GET /me/loyalty  ·  POST /me/loyalty/redeem
roles: [CUSTOMER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
request_body (POST):
  points: integer (required)
  purpose: enum [FARE_DISCOUNT]
validations:
  - points ≤ balance
  - purpose valid
effects:
  - GET: return balance, history
  - POST: deduct points, credit wallet (M14)
response_200: GET: { balance, history: [...] } / POST: { redeemed: true, points, walletCredit, serverTime }
errors: [ERR-VALIDATION]
requirements: [FR-220]
```

### 4.5 API-MON-05: Platform Invoices
```yaml
api_id: API-MON-05
name: Platform Invoices (Commission/Subscription)
method: GET
path: /api/v1/me/platform-invoices
roles: [OWNER]
headers: { Authorization: Bearer <jwt> }
query_params:
  type: enum [COMMISSION, SUBSCRIPTION]
  page: int
  size: int
validations:
  - owner authenticated
effects:
  - return invoices with GST
response_200: { invoices: [{ invoiceId, number, type, amount, gst, pdfUrl, status }] }
errors: []
requirements: [FR-221]
```

### 4.6 API-ADM-09: Admin Monetization Config
```yaml
api_id: API-ADM-09
name: Admin Plans, Featured, Referral, Loyalty Config
method: GET/POST/PUT
path: /api/v1/admin/plans
roles: [ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (write) }
request_body (POST):
  name: string
  price: number
  benefitsJson: object (listingLimit, featuredCredits, commissionDiscount, advancedReports)
  durationDays: integer
validations:
  - admin role
effects:
  - CRUD plans, featured config, referral rules, loyalty rules
response_200: { plans: [...] }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-217 – FR-220]
```

---

## 5. Database Schema (DDL)

```sql
-- V99__monetization_plans.sql
CREATE TABLE plans (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name                    varchar(50) NOT NULL,
    price                   numeric(14,2) NOT NULL,
    benefits_json           jsonb NOT NULL,
    duration_days           integer NOT NULL,
    active                  boolean NOT NULL DEFAULT true,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);

-- V100__monetization_subscriptions.sql
CREATE TABLE subscriptions (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id                uuid NOT NULL REFERENCES users(id),
    plan_id                 uuid NOT NULL REFERENCES plans(id),
    start_date              date NOT NULL,
    end_date                date NOT NULL,
    status                  varchar(20) NOT NULL DEFAULT 'ACTIVE',  -- ACTIVE, EXPIRED, CANCELLED
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_subscriptions_owner ON subscriptions(owner_id, status);

-- V101__monetization_featured_listings.sql
CREATE TABLE featured_listings (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    listing_id              uuid NOT NULL REFERENCES listings(id),
    from_date               timestamptz NOT NULL,
    until_date              timestamptz NOT NULL,
    payment_id              uuid REFERENCES payments(id),
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_featured_listings_listing ON featured_listings(listing_id);
CREATE INDEX ix_featured_listings_dates ON featured_listings(from_date, until_date);

-- V102__monetization_referrals.sql
CREATE TABLE referrals (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    code                    varchar(20) NOT NULL UNIQUE,
    referrer_id             uuid NOT NULL REFERENCES users(id),
    referee_id              uuid REFERENCES users(id),
    rewarded                boolean NOT NULL DEFAULT false,
    rewarded_at             timestamptz,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_referrals_referrer ON referrals(referrer_id);
CREATE INDEX ix_referrals_referee ON referrals(referee_id);

-- V103__monetization_loyalty_points.sql
CREATE TABLE loyalty_points (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 uuid NOT NULL REFERENCES users(id),
    points                  integer NOT NULL DEFAULT 0,
    source                  varchar(30) NOT NULL,  -- TRIP_COMPLETED, REFERRAL, PROMO
    ref_id                  uuid,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_loyalty_user ON loyalty_points(user_id);

-- V104__monetization_platform_invoices.sql
CREATE TABLE platform_invoices (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id                uuid NOT NULL REFERENCES users(id),
    invoice_id              uuid NOT NULL REFERENCES invoices(id),
    type                    varchar(30) NOT NULL,  -- COMMISSION, SUBSCRIPTION
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_platform_invoices_owner ON platform_invoices(owner_id);
```

---

## 6. Jobs

### JOB-25: SubscriptionRenewalJob
- **Schedule**: Daily
- **Action**: 
  - Find subscriptions expiring in 7 days → send renewal reminder
  - Find expired subscriptions → set status=EXPIRED, remove benefits
  - Auto-renew if enabled and payment method valid

---

## 7. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M22-01 | Get plans | 200 + Free/Silver/Gold |
| TC-M22-02 | Subscribe to plan | 200 + subscription ACTIVE |
| TC-M22-03 | Boost listing (featured) | 200 + featuredUntil set |
| TC-M22-04 | Get referral code | 200 + code, stats |
| TC-M22-05 | Apply referral code | 200 + linked, reward on first trip |
| TC-M22-06 | Get loyalty balance | 200 + balance, history |
| TC-M22-07 | Redeem loyalty for discount | 200 + points deducted, wallet credited |
| TC-M22-08 | Get platform invoices | 200 + commission/subscription invoices |
| TC-M22-09 | Admin create plan | 200 + plan created |
| TC-M22-10 | JOB-25 renewal reminder | Notification sent |
| TC-M22-11 | JOB-25 expired subscription | Status=EXPIRED, benefits removed |

---

## 8. Traceability

| Requirement | API | Table | Job | Test |
|-------------|-----|-------|-----|------|
| FR-73 | - | T-system_config | - | - |
| FR-216 | - | T-system_config | - | - |
| FR-217 | API-MON-01, API-ADM-09 | T-plans, T-subscriptions | JOB-25 | TC-M22-01, 02, 09, 10, 11 |
| FR-218 | API-MON-02 | T-featured_listings | - | TC-M22-03 |
| FR-219 | API-MON-03 | T-referrals | - | TC-M22-04, 05 |
| FR-220 | API-MON-04 | T-loyalty_points | - | TC-M22-06, 07 |
| FR-221 | API-MON-05 | T-platform_invoices | - | TC-M22-08 |