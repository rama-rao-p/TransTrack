# LLD: Notification Service (Separate Spring Boot Service)

## 1. Service Overview

| Item | Detail |
|------|--------|
| Service Name | Notification Service |
| Port | 8082 (internal), 8443 (HTTPS) |
| Purpose | Send every notification on the right channel; user preferences; actionable push; masked calls; chat; browser push |
| Requirements | FR-63, FR-64, FR-65, FR-66, FR-132, FR-133, FR-134, FR-139, FR-175 (delivery) |
| APIs | API-NOT-01 … API-NOT-03, API-USR-04, API-USR-05, API-COM-01, API-COM-02 |
| Tables | T-notifications, T-notification_templates, T-notification_prefs, T-devices, T-chat_messages, T-masked_calls |
| Events | Consumes all business events; EVT-40 NotificationRequested |

---

## 2. Architecture

### 2.1 Deployment
- **Separate Spring Boot JAR** deployed as independent Kubernetes deployment
- **HPA**: Scales on `kafka_consumer_lag` (notification-commands topic)
- **Event-Driven**: Consumes from Kafka, sends via multiple channels
- **Stateless**: No session affinity

### 2.2 Data Flow
```
Business Modules → Kafka (notification-commands) → Notification Service
    → Channel Router → Push (FCM) → WhatsApp → SMS → Email
    → Store in T-notifications (inbox)
    → WebSocket (STOMP) for in-app real-time
```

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
├── consumers/
│   └── NotificationCommandConsumer.java (Kafka listener)
└── package-info.java (@ApplicationModule)
```

---

## 4. Key Components

### 4.1 Kafka Consumer
```java
@Component
@RequiredArgsConstructor
public class NotificationCommandConsumer {
    private final NotificationProcessor processor;
    
    @KafkaListener(
        topics = "notification-commands",
        groupId = "notification-service",
        containerFactory = "kafkaListenerContainerFactory"
    )
    public void consume(ConsumerRecord<String, NotificationCommand> record) {
        NotificationCommand command = record.value();
        // Idempotency: check if already processed (command.eventId)
        processor.process(command);
    }
}
```

### 4.2 Notification Processor
```java
@Service
@RequiredArgsConstructor
public class NotificationProcessor {
    private final ChannelRouter channelRouter;
    private final NotificationRepository notificationRepository;
    private final TemplateEngine templateEngine;
    
    public void process(NotificationCommand command) {
        // 1. Resolve recipients (from command or query user preferences)
        // 2. For each recipient:
        //    a. Get template for type + language
        //    b. Render template with command.templateData
        //    c. Determine channels (preferences + priority)
        //    d. Route via ChannelRouter
        //    e. Store in T-notifications
    }
}
```

### 4.3 Channel Router (Critical Logic)
```java
@Service
@RequiredArgsConstructor
public class ChannelRouter {
    private final FcmAdapter fcmAdapter;
    private final WhatsAppAdapter whatsAppAdapter;
    private final SmsAdapter smsAdapter;
    private final EmailAdapter emailAdapter;
    private final WebPushAdapter webPushAdapter;
    private final NotificationPreferenceRepository prefRepository;
    
    public void route(NotificationCommand command, UserRecipient recipient) {
        List<Channel> channels = getChannelsForType(command.getType());
        List<Channel> userChannels = filterByPreferences(recipient, channels);
        
        if (command.getPriority() == CRITICAL) {
            // Critical: Push → (wait 60s) → WhatsApp → (wait 30s) → SMS
            sendWithFallback(recipient, command, userChannels);
        } else {
            // Normal: Fire and forget async
            sendAsync(recipient, command, userChannels);
        }
        
        // Email for documents/reports
        if (command.isEmailRequired()) {
            emailAdapter.send(recipient, command);
        }
    }
    
    private void sendWithFallback(UserRecipient recipient, NotificationCommand command, List<Channel> channels) {
        // 1. Push (FCM)
        boolean pushDelivered = fcmAdapter.send(recipient, command);
        
        if (!pushDelivered) {
            // Wait for delivery receipt (60s timeout via CompletableFuture)
            pushDelivered = waitForPushDelivery(recipient.getDeviceId(), command.getEventId(), 60);
        }
        
        if (!pushDelivered && userChannels.contains(WHATSAPP)) {
            boolean whatsappDelivered = whatsAppAdapter.send(recipient, command);
            if (!whatsappDelivered) {
                // Wait 30s
                whatsappDelivered = waitForWhatsAppDelivery(recipient.getPhone(), command.getEventId(), 30);
            }
            if (!whatsappDelivered && userChannels.contains(SMS)) {
                smsAdapter.send(recipient, command);
            }
        } else if (!pushDelivered && userChannels.contains(SMS)) {
            smsAdapter.send(recipient, command);
        }
    }
}
```

### 4.4 Actionable Push (FCM Data Message)
```java
@Component
public class FcmAdapter {
    private final FirebaseMessaging firebaseMessaging;
    
    public boolean send(UserRecipient recipient, NotificationCommand command) {
        if (recipient.getFcmToken() == null) return false;
        
        Map<String, String> data = new HashMap<>();
        data.put("eventId", command.getEventId());
        data.put("type", command.getType());
        data.put("title", command.getRenderedTitle());
        data.put("body", command.getRenderedBody());
        data.put("actions", command.getActionsJson()); // ["ACCEPT","REJECT","HOLD"]
        data.put("deepLink", command.getDeepLink());
        data.put("expiresAt", command.getExpiresAt().toString());
        data.put("priority", command.getPriority().name());
        
        Message message = Message.builder()
            .setToken(recipient.getFcmToken())
            .putAllData(data)
            .setAndroidConfig(AndroidConfig.builder()
                .setPriority(AndroidConfig.Priority.HIGH)
                .setNotification(AndroidNotification.builder()
                    .setChannelId(getChannelId(command.getType()))
                    .build())
                .build())
            .setApnsConfig(ApnsConfig.builder()
                .setAps(Aps.builder()
                    .setCategory(getCategoryId(command.getType()))
                    .setMutableContent(true)
                    .build())
                .build())
            .build();
        
        try {
            firebaseMessaging.sendAsync(message).get(10, TimeUnit.SECONDS);
            return true;
        } catch (Exception e) {
            log.warn("FCM send failed", e);
            return false;
        }
    }
}
```

### 4.5 Web Push (VAPID)
```java
@Component
public class WebPushAdapter {
    private final WebPushService webPushService; // nl.martijndwars:web-push
    
    public void send(UserRecipient recipient, NotificationCommand command) {
        List<PushSubscription> subscriptions = subscriptionRepository.findByUserId(recipient.getUserId());
        
        for (PushSubscription sub : subscriptions) {
            Notification notification = new Notification(
                command.getRenderedTitle(),
                command.getRenderedBody(),
                command.getDeepLink()
            );
            
            webPushService.sendNotification(
                new PushSubscription(sub.getEndpoint(), sub.getP256dh(), sub.getAuth()),
                notification,
                vapidDetails
            );
        }
    }
}
```

### 4.6 Chat & Masked Call
```java
@Service
public class CommunicationService {
    private final MaskedCallAdapter maskedCallAdapter; // Exotel/Twilio
    private final StompChatBroadcaster stompBroadcaster;
    
    public MaskedCallResponse getMaskedNumber(UUID tripId, UUID callerId, UUID calleeId) {
        // Check existing active masked call
        // If none: call Exotel/Twilio API to create virtual number
        // Store in T-masked_calls with expires_at = trip delivered + 2h
        // Return virtual number
    }
    
    public void sendChatMessage(UUID tripId, UUID senderId, String text, UUID fileId) {
        ChatMessage msg = ChatMessage.builder()
            .tripId(tripId)
            .senderId(senderId)
            .text(text)
            .fileId(fileId)
            .at(Instant.now())
            .build();
        
        chatRepository.save(msg);
        stompBroadcaster.broadcast("/user/queue/chat", msg);
    }
}
```

---

## 5. Database Schema

```sql
-- V50__notification_notifications.sql
CREATE TABLE notifications (
    id                      uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id                 uuid NOT NULL REFERENCES users(id),
    type                    varchar(20) NOT NULL,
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

## 8. Configuration Parameters

| CFG Key | Default | Scope | Description |
|---------|---------|-------|-------------|
| (templates stored in DB) | - | - | Templates per type/channel/language |

---

## 9. Scaling & Performance

### 9.1 Horizontal Scaling
- **HPA Metric**: `kafka_consumer_lag` on `notification-commands` topic
- **Target**: Lag < 1000 messages
- **Partitions**: 50 partitions for `notification-commands` topic

### 9.2 Channel Adapters (Resilience4j)
```java
// All adapters wrapped with:
@CircuitBreaker(name = "fcm", fallbackMethod = "fcmFallback")
@Retry(name = "fcm")
@RateLimiter(name = "fcm")
```

### 9.3 Delivery Tracking
- **FCM**: Uses Firebase delivery receipts (data message ack)
- **WhatsApp**: Webhook delivery status
- **SMS**: Provider delivery reports (MSG91/Twilio)
- **Email**: SES bounce/complaint notifications

---

## 10. Test Cases

| Test ID | Scenario | Expected |
|---------|----------|----------|
| TC-NOT-01 | Get notifications inbox | 200 + paginated notifications |
| TC-NOT-02 | Mark notification read | 200 + readAt updated |
| TC-NOT-03 | Web push subscription | 200 + subscription stored |
| TC-NOT-04 | Get masked call number | 200 + virtualNumber |
| TC-NOT-05 | Send chat message | 200 + message broadcast via STOMP |
| TC-NOT-06 | Critical notification routing | Push → (60s) → WhatsApp → SMS |
| TC-NOT-07 | Non-critical notification | Push only (if enabled) |
| TC-NOT-08 | User preference mute non-critical | Non-critical not sent |
| TC-NOT-09 | Actionable push (N-01) | FCM data with actions, background handler |
| TC-NOT-10 | Notification template rendering | Variables replaced correctly |
| TC-NOT-11 | FCM delivery receipt | Tracks delivery, falls back correctly |
| TC-NOT-12 | WhatsApp template send | Template variables rendered |
| TC-NOT-13 | SMS fallback on FCM failure | SMS sent after 60s |
| TC-NOT-14 | Chat message broadcast | STOMP delivers to both parties |
| TC-NOT-15 | Masked call expiry | Number expires after trip + 2h |

---

## 11. Traceability

| Requirement | API | Table | Event | Test |
|-------------|-----|-------|-------|------|
| FR-63 | API-NOT-01, 02 | T-notifications | EVT-40 (consume) | TC-NOT-01, 02 |
| FR-64 | - | - | EVT-40 | - |
| FR-65 | API-COM-01, 02 | T-masked_calls, T-chat_messages | - | TC-NOT-04, 05 |
| FR-66 | API-USR-04 | T-notification_prefs | - | TC-NOT-08 |
| FR-132 | API-NOT-03 | - | EVT-40 | TC-NOT-09 |
| FR-133 | - | - | EVT-40 | - |
| FR-134 | - | - | EVT-40 | - |
| FR-139 | - | - | EVT-40 | - |
| FR-175 | - | - | EVT-40 | - |