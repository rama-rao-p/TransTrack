# LLD: M23 Ratings, Support & Help Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M23 |
| Module Name | Ratings, Support & Help |
| Purpose | Ratings both ways, support tickets/disputes with SLA, FAQ/help centre |
| Requirements | FR-74 – FR-78 |
| Web Screens | WS-CUS-11, WS-COM-05, WS-ADM-19 |
| APIs | API-RAT-01, API-RAT-02, API-SUP-01 … API-SUP-03 |
| Tables | T-ratings, T-tickets, T-ticket_messages, T-faqs |
| Jobs | JOB-12 TicketSlaEscalationJob |

---

## 2. Business Rules

### 2.1 Ratings (FR-74, FR-75)
- 1–5 stars + comment after DELIVERED, once per party per trip
- Editable for 24h

### 2.2 Tickets (FR-76)
- Category, linked trip, attachments
- Status: `OPEN → IN_PROGRESS → WAITING_USER → RESOLVED → CLOSED`
- SLA by priority; JOB-12 escalates (FR-77)

### 2.3 FAQ (FR-78)
- Per language, managed in WS-ADM-20

---

## 3. Class Diagram

```
com.transtrack.core.ratings/
├── api/
│   ├── RatingController.java
│   ├── SupportController.java
│   ├── AdminSupportController.java
│   ├── dto/
│   │   ├── RatingRequest.java
│   │   ├── RatingResponse.java
│   │   ├── TicketRequest.java
│   │   ├── TicketResponse.java
│   │   ├── TicketMessageRequest.java
│   │   ├── FaqResponse.java
│   │   └── FaqRequest.java
│   └── OpenAPI annotations
├── application/
│   ├── SubmitRatingUseCase.java
│   ├── GetRatingsUseCase.java
│   ├── CreateTicketUseCase.java
│   ├── GetTicketsUseCase.java
│   ├── AddTicketMessageUseCase.java
│   ├── GetFaqsUseCase.java
│   └── ManageFaqsUseCase.java
├── domain/
///   ├── Rating.java (Entity)
///   ├── Ticket.java (Entity)
///   ├── TicketStatus.java (Enum: OPEN, IN_PROGRESS, WAITING_USER, RESOLVED, CLOSED)
///   ├── TicketPriority.java (Enum: P1, P2, P3)
///   ├── TicketMessage.java (Entity)
///   ├── Faq.java (Entity)
///   ├── RatingPolicy.java (Domain service)
///   └── TicketSlaPolicy.java (Domain service)
├── infrastructure/
///   ├── RatingRepository.java (JPA)
///   ├── TicketRepository.java (JPA)
///   ├── TicketMessageRepository.java (JPA)
///   └── FaqRepository.java (JPA)
├── events/
///   └── (none)
├── jobs/
///   └── TicketSlaEscalationJob.java
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-RAT-01: Submit Rating
```yaml
api_id: API-RAT-01
name: Rate Trip
method: POST
path: /api/v1/trips/{tripId}/ratings
roles: [CUSTOMER, OWNER, DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  stars: integer (required, 1-5)
  comment: string (optional)
  tags: array of string (optional)
validations:
  - trip status = DELIVERED
  - caller participated in trip
  - not already rated by caller for this trip
  - if update: within 24h of original
effects:
  - create/update Rating
  - update reliability scores (M19)
response_200: { ratingId, stars, comment, serverTime }
errors: [ERR-VALIDATION, ERR-ACCESS-NOT_OWNER]
requirements: [FR-74, FR-75]
```

### 4.2 API-RAT-02: Get Ratings
```yaml
api_id: API-RAT-02
name: Get User Ratings
method: GET
path: /api/v1/users/{userId}/ratings
roles: [CUSTOMER, OWNER, DRIVER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt> }
query_params:
  page: int
  size: int
validations:
  - user exists
effects:
  - return ratings received by user
response_200: { ratings: [{ tripId, fromUser, stars, comment, tags, at }], page, size, total, average }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-107]
```

### 4.3 API-SUP-01: Support Tickets
```yaml
api_id: API-SUP-01
name: Support Tickets
method: GET/POST /tickets  ·  GET/POST /tickets/{ticketId}/messages
roles: [CUSTOMER, OWNER, DRIVER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
query_params (GET):
  status: string (optional)
  category: string (optional)
  page: int
  size: int
request_body (POST ticket):
  category: string (required, from master data)
  tripId: uuid (optional)
  subject: string (required)
  description: string (required)
  attachments: array of fileId
  priority: enum [P1, P2, P3] (default P2)
request_body (POST message):
  text: string (optional)
  fileId: uuid (optional)
validations:
  - ticket belongs to caller (or admin)
  - message: ticket not CLOSED
effects:
  - POST ticket: create Ticket, set SLA due date (CFG-26)
  - POST message: add message, update status if needed
response_200: GET: { tickets: [...] } / POST: { ticketId/messageId, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-VALIDATION]
requirements: [FR-76, FR-77]
```

### 4.4 API-SUP-02: FAQ
```yaml
api_id: API-SUP-02
name: FAQ
method: GET
path: /api/v1/faq
roles: [CUSTOMER, OWNER, DRIVER, BIZ_BOOKER, BIZ_ADMIN]
headers: { Authorization: Bearer <jwt> }
query_params:
  lang: string (default en)
  category: string (optional)
validations:
  - lang supported
effects:
  - return FAQs for language
response_200: { faqs: [{ question, answer, category, sort }] }
errors: []
requirements: [FR-78]
```

### 4.5 API-SUP-03: Admin Ticket Queue
```yaml
api_id: API-SUP-03
name: Admin Ticket Queue
method: GET/PUT
path: /api/v1/admin/tickets
roles: [ADMIN_SUPPORT, ADMIN_OPS, ADMIN_SUPER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (PUT) }
query_params (GET):
  status: string (optional)
  priority: string (optional)
  assignee: uuid (optional)
  page: int
  size: int
request_body (PUT):
  action: enum [ASSIGN, UPDATE_STATUS, ADD_MESSAGE]
  assigneeId: uuid (for ASSIGN)
  status: enum [OPEN, IN_PROGRESS, WAITING_USER, RESOLVED, CLOSED] (for UPDATE_STATUS)
  message: string (for ADD_MESSAGE)
validations:
  - admin role
effects:
  - GET: return ticket queue with SLA info
  - PUT: update ticket
response_200: GET: { tickets: [...] } / PUT: { ticketId, status, serverTime }
errors: [ERR-AUTH-ROLE_NOT_ALLOWED]
requirements: [FR-77]
```

---

## 5. Database Schema (DDL)

```sql
-- V105__ratings_ratings.sql
CREATE TABLE ratings (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id                 uuid NOT NULL REFERENCES trips(id),
    from_user               uuid NOT NULL REFERENCES users(id),
    to_user                 uuid NOT NULL REFERENCES users(id),
    stars                   integer NOT NULL CHECK (stars BETWEEN 1 AND 5),
    comment                 text,
    tags                    varchar(50)[],
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_ratings_trip_from ON ratings(trip_id, from_user);
CREATE INDEX ix_ratings_to_user ON ratings(to_user);

-- V106__support_tickets.sql
CREATE TABLE tickets (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 uuid NOT NULL REFERENCES users(id),
    company_id              uuid REFERENCES companies(id),
    category                varchar(50) NOT NULL,
    trip_id                 uuid REFERENCES trips(id),
    priority                varchar(10) NOT NULL DEFAULT 'P2',  -- P1, P2, P3
    status                  varchar(20) NOT NULL DEFAULT 'OPEN',
    subject                 varchar(200) NOT NULL,
    description             text NOT NULL,
    sla_due_at              timestamptz NOT NULL,
    assigned_to             uuid REFERENCES users(id),
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_tickets_user ON tickets(user_id);
CREATE INDEX ix_tickets_status ON tickets(status);
CREATE INDEX ix_tickets_sla ON tickets(sla_due_at) WHERE status NOT IN ('RESOLVED', 'CLOSED');

-- V107__support_ticket_messages.sql
CREATE TABLE ticket_messages (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    ticket_id               uuid NOT NULL REFERENCES tickets(id),
    sender_id               uuid NOT NULL REFERENCES users(id),
    text                    text,
    file_id                 uuid REFERENCES files(id),
    at                      timestamptz NOT NULL DEFAULT now(),
    version                 integer NOT NULL DEFAULT 0
);
CREATE INDEX ix_ticket_messages_ticket ON ticket_messages(ticket_id, at);

-- V108__support_faqs.sql
CREATE TABLE faqs (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    language                varchar(10) NOT NULL,
    question                text NOT NULL,
    answer                  text NOT NULL,
    category                varchar(50),
    sort_order              integer NOT NULL DEFAULT 0,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_faqs_lang ON faqs(language);
```

---

## 6. Jobs

### JOB-12: TicketSlaEscalationJob
- **Schedule**: Every 15 min
- **Action**: 
  - Find tickets where `sla_due_at < now` and status NOT IN (RESOLVED, CLOSED)
  - Escalate per priority (P1: 4h, P2: 24h, P3: 72h)
  - Notify assignee, manager, admin

---

## 7. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| CFG-26 | ticket.sla | P1:4h, P2:24h, P3:72h | Global | Ticket SLA |

---

## 8. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M23-01 | Submit rating (valid) | 200 + ratingId |
| TC-M23-02 | Submit duplicate rating | 400 ERR-VALIDATION |
| TC-M23-03 | Update rating (within 24h) | 200 + updated |
| TC-M23-04 | Update rating (after 24h) | 400 ERR-VALIDATION |
| TC-M23-05 | Get user ratings | 200 + ratings with average |
| TC-M23-06 | Create ticket (with attachments) | 200 + ticketId, sla_due_at |
| TC-M23-07 | Add message to ticket | 200 + messageId |
| TC-M23-08 | Get FAQs (language) | 200 + FAQs |
| TC-M23-09 | Admin ticket queue | 200 + tickets with SLA |
| TC-M23-10 | Admin assign ticket | 200 + assigned |
| TC-M23-11 | JOB-12 SLA escalation | Escalation notifications sent |

---

## 9. Traceability

| Requirement | API | Table | Job | Test |
|-------------|-----|-------|-----|------|
| FR-74 | API-RAT-01 | T-ratings | - | TC-M23-01 to 04 |
| FR-75 | API-RAT-01 | T-ratings | - | TC-M23-01 to 04 |
| FR-76 | API-SUP-01 | T-tickets | - | TC-M23-06, 07 |
| FR-77 | API-SUP-01, 03 | T-tickets | JOB-12 | TC-M23-06, 09, 11 |
| FR-78 | API-SUP-02 | T-faqs | - | TC-M23-08 |