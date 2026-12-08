# LLD: M13 Notification & Communication Module (Separate Service)

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M13 |
| Module Name | Notification & Communication Service |
| Purpose | Send every notification on the right channel; user preferences; actionable push; masked calls; chat; browser push |
| Requirements | FR-63, FR-64, FR-65, FR-66, FR-132, FR-133, FR-134, FR-139, FR-175 (delivery) |
| Web Screens | WS-COM-04, WS-COM-02 (preferences), WS-ADM-23 |
| APIs | API-NOT-01 … API-NOT-03, API-USR-04, API-USR-05, API-COM-01, API-COM-02 |
| Tables | T-notifications, T-notification_templates, T-notification_prefs, T-devices, T-chat_messages, T-masked_calls |
| Events | Consumes all business events; EVT-40 NotificationRequested |

---

## 2. Business Rules

### 2.1 Channel Routing
- Each event maps to notification type N-xx with recipients, channels, template per language
- **Channel order**: Push → WhatsApp → SMS (fallback if push not delivered in 60s for **critical** types: N-01, N-03, N-06, N-07, N-08)
- Email for documents and reports

### 2.2 User Preferences (FR-66)
- Can switch off **non-critical** types only
- Request, OTP, SOS, payment messages always sent

### 2.3 Actionable Push (FR-132)
- FCM data message with `requestId, actions[ACCEPT, REJECT, HOLD], expiresAt`
- App calls API-REQ-04/05/06 in background

### 2.4 Browser Push
- Web Push VAPID for web users (API-NOT-03)

### 2.5 Masked Calling (FR-65)
- API-COM-01 returns virtual number (Exotel) valid while trip active

### 2.6 Chat
- API-COM-02 + STOMP `/user/queue/chat`

### 2.7 Storage
- All notifications stored in T-notifications (in-app inbox, read/unread)

---

## 3. Class Diagram

```
com.transtrack.notification/
├── api/
│   ├── NotificationController.java
│   ├── CommunicationController.java
│   ├── dto/
│   │   ├── NotificationResponse.java
│   │   ├── MarkReadRequest.java
│   │   ├── WebPushSubscriptionRequest.java
│   │   ├── MaskedCallResponse.java
│   │   ├── ChatMessageRequest.java
│   │   └── ChatMessageResponse.java
│   └── OpenAPI annotations
├── application/
│   ├── GetNotificationsUseCase.java
│   ├── MarkNotificationReadUseCase.java
│   ├── SubscribeWebPushUseCase.java
│   ├── GetMaskedCallUseCase.java
│   ├── SendChatMessageUseCase.java
│   ├── GetChatMessagesUseCase.java
│   └── ProcessNotificationCommandUseCase.java
├── domain/
│   ├── Notification.java (Entity)
│   ├── NotificationTemplate.java (Entity)
│   ├── NotificationPreference.java (Entity)
│   ├── Device.java (Entity)
│   ├── ChatMessage.java (Entity)
│   ├── MaskedCall.java (Entity)
│   ├── NotificationType.java (Enum: N-01 through N-33)
│   ├── Channel.java (Enum: PUSH, SMS, WHATSAPP, EMAIL, WEB_PUSH)
│   ├── Priority.java (Enum: CRITICAL, HIGH, NORMAL, LOW)
│   ├── NotificationPolicy.java (Domain service)
│   ├── TemplateEngine.java
│   └── ChannelRouter.java
├── infrastructure/
│   ├── NotificationRepository.java (JPA)
│   ├── NotificationTemplateRepository.java (JPA)
│   ├── NotificationPreferenceRepository.java (JPA)
│   ├── DeviceRepository.java (JPA)
│   ├── ChatMessageRepository.java (JPA)
│   ├── MaskedCallRepository.java (JPA)
│   ├── FcmAdapter.java (Resilience4j)
│   ├── WhatsAppAdapter.java (Resilience4j)
│   ├── SmsAdapter.java (Resilience4j)
│   ├── EmailAdapter.java (Resilience4j)
│   ├── WebPushAdapter.java
│   ├── MaskedCallAdapter.java (Exotel/Twilio)
│   └── StompChatBroadcaster.java
├── events/
│   └── NotificationRequestedEvent.java
├── jobs/
│   └── (none - event-driven)
└── package-info.java (@ApplicationModule)
```

---

## 4. API Specifications

### 4.1 API-NOT-01: Get Notifications (Inbox)
```yaml
api_id: API-NOT-01
name: Get In-App Notifications
method: GET
path: /api/v1/notifications
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER, ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE, ADMIN_SUPPORT]
headers: { Authorization: Bearer <jwt> }
query_params:
  unreadOnly: boolean (default false)
  type: string (optional)
  page: int
  size: int
validations:
  - user authenticated
effects:
  - return paginated notifications from T-notifications
response_200: { notifications: [{ id, type, title, body, data, channelsSent, readAt, createdAt }], page, size, total }
errors: []
requirements: [FR-63]
```

### 4.2 API-NOT-02: Mark Notification Read
```yaml
api_id: API-NOT-02
name: Mark Notification Read
method: POST
path: /api/v1/notifications/{notificationId}/read
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER, ADMIN_SUPER, ADMIN_OPS, ADMIN_FINANCE, ADMIN_SUPPORT]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
validations:
  - notification belongs to caller
effects:
  - update read_at = now
response_200: { notificationId, readAt, serverTime }
errors: [ERR-ACCESS-NOT_OWNER]
requirements: [FR-63]
```

### 4.3 API-NOT-03: Web Push Subscription
```yaml
api_id: API-NOT-03
name: Subscribe to Browser Push
method: POST
path: /api/v1/webpush/subscriptions
roles: [CUSTOMER, OWNER, DRIVER, BIZ_ADMIN, BIZ_BOOKER, BIZ_APPROVER, BIZ_FINANCE, BIZ_VIEWER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
request_body:
  endpoint: string (required)
  keys: { p256dh, auth } (required)
validations:
  - valid VAPID subscription
effects:
  - store/update push subscription for user
response_200: { subscribed: true, serverTime }
errors: [ERR-VALIDATION]
requirements: [FR-132]
```

### 4.4 API-COM-01: Get Masked Call Number
```yaml
api_id: API-COM-01
name: Get Masked Call Number
method: POST
path: /api/v1/trips/{tripId}/masked-call
roles: [CUSTOMER, OWNER, DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> }
validations:
  - caller has access to trip
  - trip status active (not COMPLETED/CANCELLED)
effects:
  - call Exotel/Twilio to get/create virtual number for this trip+caller+callee
  - store in T-masked_calls with expires_at = trip delivered + 2h
response_200: { virtualNumber, expiresAt, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-TRP-INVALID_STATE, ERR-UPSTREAM-UNAVAILABLE]
requirements: [FR-65, FR-36]
```

### 4.5 API-COM-02: In-Trip Chat
```yaml
api_id: API-COM-02
name: Trip Chat Messages
method: GET/POST
path: /api/v1/trips/{tripId}/chat/messages
roles: [CUSTOMER, OWNER, DRIVER]
headers: { Authorization: Bearer <jwt>, Idempotency-Key: <uuid> (POST) }
query_params (GET):
  since: timestamptz (optional)
  limit: int (default 50)
request_body (POST):
  text: string (optional)
  fileId: uuid (optional)
validations:
  - caller has access to trip
  - trip status allows chat (active trip)
  - text or fileId required
effects:
  - GET: return messages since timestamp
  - POST: create ChatMessage, broadcast via STOMP /user/queue/chat
response_200: GET: { messages: [...] } / POST: { messageId, serverTime }
errors: [ERR-ACCESS-NOT_OWNER, ERR-TRP-INVALID_STATE]
requirements: [FR-65]
```

---

## 5. Database Schema (DDL)

```sql
-- V50__notification_notifications.sql
CREATE TABLE notifications (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 uuid NOT NULL REFERENCES users(id),
    type                    varchar(20) NOT NULL,  -- N-01 through N-33
    title                   varchar(200),
    body                    text NOT NULL,
    data_json               jsonb,
    channels_sent           varchar(20)[],
    read_at                 timestamptz,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_notifications_user_created ON notifications(user_id, created_at DESC);

-- V51__notification_templates.sql
CREATE TABLE notification_templates (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    type                    varchar(20) NOT NULL,
    channel                 varchar(20) NOT NULL,
    language                varchar(10) NOT NULL,
    subject                 varchar(200),
    body                    text NOT NULL,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_notification_template ON notification_templates(type, channel, language, version);

-- V52__notification_preferences.sql
CREATE TABLE notification_prefs (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 uuid NOT NULL REFERENCES users(id),
    type                    varchar(20) NOT NULL,
    channel                 varchar(20) NOT NULL,
    enabled                 boolean NOT NULL DEFAULT true,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now(),
    updated_at              timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_notif_prefs_unique ON notification_prefs(user_id, type, channel);

-- V53__notification_chat_messages.sql
CREATE TABLE chat_messages (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id                 uuid NOT NULL REFERENCES trips(id),
    sender_id               uuid NOT NULL REFERENCES users(id),
    text                    text,
    file_id                 uuid REFERENCES files(id),
    at                      timestamptz NOT NULL DEFAULT now(),
    version                 integer NOT NULL DEFAULT 0
);
CREATE INDEX ix_chat_messages_trip ON chat_messages(trip_id, at);

-- V54__notification_masked_calls.sql
CREATE TABLE masked_calls (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    trip_id                 uuid NOT NULL REFERENCES trips(id),
    caller_id               uuid NOT NULL REFERENCES users(id),
    callee_id               uuid NOT NULL REFERENCES users(id),
    virtual_number          varchar(20) NOT NULL,
    expires_at              timestamptz NOT NULL,
    version                 integer NOT NULL DEFAULT 0,
    created_at              timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX ix_masked_calls_trip ON masked_calls(trip_id);
CREATE INDEX ix_masked_calls_expires ON masked_calls(expires_at);
```

---

## 6. Events

### EVT-40: NotificationRequested
```json
{
  "eventId": "uuid",
  "type": "NotificationRequested",
  "occurredAt": "2026-12-07T10:30:00Z",
  "version": 1,
  "data": {
    "type": "N-01",
    "recipients": [{"userId": "uuid", "channels": ["PUSH", "SMS", "WHATSAPP"]}],
    "templateData": {"customerName": "Rajesh", "pickupCity": "Hyderabad", "holdExpiresAt": "2026-12-07T11:00:00Z"},
    "priority": "CRITICAL"
  }
}
```
- Topic: `notification-commands`
- Producer: Any module
- Consumers: Notification Service

---

## 7. Notification Catalogue (from HLD-Web §14)

| N | Trigger | To | Channels | Critical |
|---|---------|----|----------|:--------:|
| N-01 | New request (EVT-09) | Owner | Push(actions) + WhatsApp/SMS + Web Push | ✅ |
| N-02 | Request accepted (EVT-11) | Customer | Push, SMS, Email | ✅ |
| N-03 | Request on hold (EVT-10) | Customer | Push + in-app countdown | ✅ |
| N-04 | Request rejected/auto-declined | Customer | Push, SMS | ✅ |
| N-05 | Request expired (EVT-13) | Customer | Push, SMS | ✅ |
| N-06 | Pay advance | Customer | Push, SMS, WhatsApp | ✅ |
| N-07 | Driver assigned | Customer, Driver | Push, SMS | ✅ |
| N-08 | Trip status change | Customer, Consignee | Push, SMS, WhatsApp | ✅ |
| N-09 | Hold reminder (15/5 min) | Owner | Push + SMS/WhatsApp | ✅ |
| N-10 | Return-load prompt | Owner | Push(actions) | ✅ |
| N-11 | Return-load reminder | Owner | Push | — |
| N-12 | Listing expired/renew | Owner | Push, Email | — |
| N-13 | Delivery OTP | Consignee | SMS + WhatsApp | ✅ |
| N-14 | Tracking link shared | Consignee | SMS + WhatsApp | — |
| N-15 | Tracking alert | Customer, Owner, Admin | Push, Web | — |
| N-16 | Incident/SOS | Customer, Owner, Admin, contacts | Push, SMS, alarm | ✅ |
| N-17 | POD + invoice ready | Customer | Push, Email | — |
| N-18 | Escrow released/payout | Owner | Push, Email | — |
| N-19 | Refund processed | Customer | Push, SMS | — |
| N-20 | Saved search match | Customer | Push | — |
| N-21 | Matching load/price alert | Owner | Push | — |
| N-22 | Booking approval required | Approver | Push(actions), Email | — |
| N-23 | Document expiring | Owner, Driver | Push, Email | — |
| N-24 | KYC approved/rejected | User | Push, SMS | — |
| N-25 | Cancellation & charge | Both | Push, SMS | — |
| N-26 | Claim updates | Customer, Owner | Push, Email | — |
| N-27 | Ticket updates | User | Push, Email | — |
| N-28 | Warning/suspension | User | Push, SMS, Email | — |
| N-29 | Rating request | Customer, Driver | Push | — |
| N-30 | Counter-offer received | Owner/Customer | Push | — |
| N-31 | Driver assignment request | Driver | Push(actions), full-screen | ✅ |
| N-32 | Quote received | Customer | Push | — |
| N-33 | Policy update re-accept | User | Push, Email | — |

---

## 8. Channel Routing Logic

```java
// ChannelRouter.route(notificationCommand)
public void route(NotificationCommand cmd) {
    List<Channel> channels = getChannelsForType(cmd.getType());
    for (UserRecipient recipient : cmd.getRecipients()) {
        List<Channel> userChannels = filterByPreferences(recipient, channels);
        
        if (cmd.getPriority() == CRITICAL) {
            // Push first
            sendPush(recipient, cmd);
            // Wait 60s for delivery receipt
            if (!pushDeliveredWithin(60s)) {
                sendWhatsApp(recipient, cmd);
                if (!whatsappDeliveredWithin(30s)) {
                    sendSms(recipient, cmd);
                }
            }
        } else {
            // Normal: Push → WhatsApp → SMS (async)
            sendAsync(recipient, userChannels, cmd);
        }
        // Email for documents/reports
        if (cmd.isEmailRequired()) sendEmail(recipient, cmd);
    }
}
```

---

## 9. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| (notification config in templates) | - | - | Templates per type/channel/language |

---

## 10. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-M13-01 | Get notifications inbox | 200 + paginated notifications |
| TC-M13-02 | Mark notification read | 200 + readAt updated |
| TC-M13-03 | Web push subscription | 200 + subscription stored |
| TC-M13-04 | Get masked call number | 200 + virtualNumber |
| TC-M13-05 | Send chat message | 200 + message broadcast via STOMP |
| TC-M13-06 | Critical notification routing | Push → (60s) → WhatsApp → SMS |
| TC-M13-07 | Non-critical notification | Push only (if enabled) |
| TC-M13-08 | User preference mute non-critical | Non-critical not sent |
| TC-M13-09 | Actionable push (N-01) | FCM data with actions, background handler |
| TC-M13-10 | Notification template rendering | Variables replaced correctly |

---

## 11. Traceability

| Requirement | API | Table | Event | Test |
|-------------|-----|-------|-------|------|
| FR-63 | API-NOT-01, 02 | T-notifications | EVT-40 (consume) | TC-M13-01, 02 |
| FR-64 | - | - | EVT-40 | - |
| FR-65 | API-COM-01, 02 | T-masked_calls, T-chat_messages | - | TC-M13-04, 05 |
| FR-66 | API-USR-04 | T-notification_prefs | - | TC-M13-08 |
| FR-132 | API-NOT-03 | - | EVT-40 | TC-M13-09 |
| FR-133 | - | - | EVT-40 | - |
| FR-134 | - | - | EVT-40 | - |
| FR-139 | - | - | EVT-40 | - |
| FR-175 | - | - | EVT-40 | - |