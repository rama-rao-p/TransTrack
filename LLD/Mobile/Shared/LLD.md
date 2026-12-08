# LLD: Mobile Shared Packages (Flutter)

## 1. Package Overview

The Flutter mono-repo uses **Melos** with shared packages used by all three apps (Customer, Owner, Driver).

```
transtrack-mobile/
├── packages/
│   ├── core_api/            ← OpenAPI-generated Dart client (Dio), auth interceptor, idempotency keys
│   ├── core_auth/           ← OTP login, token storage, refresh, biometrics
│   ├── core_ui/             ← Design system, widgets, themes, localization (ARB)
│   ├── core_maps/           ← Map widgets, live marker animation, route drawing
│   ├── core_notifications/  ← FCM, local notifications with action buttons, deep links
│   ├── core_offline/        ← Drift DB, sync queue, WorkManager jobs
│   ├── core_media/          ← Camera, image compression, signature pad, file picker, upload manager
│   ├── core_payments/       ← Razorpay SDK wrapper
│   ├── core_realtime/       ← STOMP over WebSocket client with reconnect
│   ├── feature_shared/      ← Profile, KYC, notifications centre, help, legal, chat, ratings, report
│   ├── feature_customer/    ← Search, booking, request status, shipments, tracking, payments, documents, claims
│   ├── feature_owner/       ← Fleet, listings, requests inbox, return load, load board, earnings, expenses
│   └── feature_driver/      ← Duty, assignment, pickup, transit, delivery/POD, incidents, wallet
```

---

## 2. core_api Package

### 2.1 Generated Client
- **Source**: OpenAPI 3.1 spec from Spring Boot (springdoc)
- **Generator**: `openapi-generator-cli` with `dart-dio` template
- **Output**: `lib/src/generated/` (API classes, DTOs, enums)

### 2.2 Dio Interceptors
```dart
// AuthInterceptor
- Adds Authorization: Bearer <accessToken>
- On 401: calls refresh token endpoint (once), retries original request
- Adds X-Correlation-Id (UUID per request)
- Adds Accept-Language header

// IdempotencyInterceptor
- For POST/PUT/PATCH: adds Idempotency-Key header (UUID)
- Key stored in secure storage per request for retry

// RetryInterceptor
- Exponential backoff for GET and idempotent requests
- Max 3 retries, base delay 500ms

// LoggingInterceptor
- Logs request/response (no PII, tokens, OTP)
- Crashlytics breadcrumbs
```

### 2.3 API Client Usage
```dart
final api = ApiClient(baseUrl: 'https://api.transtrack.in/api/v1');
final response = await api.requestsApi.acceptRequest(requestId: id);
```

---

## 3. core_auth Package

### 3.1 State Management
```dart
// AuthNotifier (Riverpod AsyncNotifier<AuthState>)
AuthState:
  - Initial
  - Unauthenticated
  - Authenticated(User user, List<Role> roles, String accessToken)
  - BiometricLocked
```

### 3.2 Token Storage
- **Access Token**: In memory only (Riverpod state)
- **Refresh Token**: `flutter_secure_storage` (Keychain/Keystore, `first_unlock_this_device`)
- **Device ID**: Generated on first install, stored in secure storage
- **Biometric Flag**: Stored in secure storage

### 3.3 Key Methods
```dart
Future<void> sendOtp(String phone, OtpPurpose purpose);
Future<AuthResult> verifyOtp(String challengeId, String otp);
Future<void> register(String name, List<Role> roles);
Future<void> refreshToken();
Future<void> logout({bool allDevices = false});
Future<void> enableBiometric();
Future<bool> authenticateBiometric();
```

---

## 4. core_ui Package

### 4.1 Design System
- **Colors**: Primary, Secondary, Surface, Error, Success, Warning, Info + dark variants
- **Typography**: Material 3 type scale (Display, Headline, Title, Body, Label)
- **Spacing**: 4dp base unit
- **Border Radius**: 4, 8, 12, 16, 24, 28
- **Shadows**: 3 elevation levels

### 4.2 Themes
```dart
// Light Theme (default)
ThemeData lightTheme = ThemeData(
  useMaterial3: true,
  colorScheme: ColorScheme.fromSeed(seedColor: primaryColor),
  // ... MUI-like component themes
);

// Driver Theme (high contrast, large targets)
ThemeData driverTheme = lightTheme.copyWith(
  colorScheme: lightTheme.colorScheme.copyWith(
    primary: driverPrimary,
    onPrimary: Colors.white,
  ),
  elevatedButtonTheme: ElevatedButtonThemeData(
    style: ElevatedButton.styleFrom(
      minimumSize: Size(double.infinity, 64), // 64dp touch targets
      padding: EdgeInsets.symmetric(vertical: 16, horizontal: 24),
      textStyle: TextStyle(fontSize: 18, fontWeight: FontWeight.w600),
    ),
  ),
  inputDecorationTheme: InputDecorationTheme(
    contentPadding: EdgeInsets.symmetric(vertical: 20, horizontal: 16),
  ),
);
```

### 4.3 Reusable Widgets
| Widget | Description |
|--------|-------------|
| `PrimaryButton` | Filled, loading state, full-width option |
| `SecondaryButton` | Outlined, ghost variant |
| `InputField` | Label, hint, error, prefix/suffix icons, validators |
| `OTPInput` | 6-digit boxes, auto-focus, paste handling |
| `CountdownTimer` | mm:ss format, serverTime offset, live region |
| `StatusChip` | Colored by status, optional icon |
| `Avatar` | Photo, fallback initials, size variants |
| `MapWidget` | Google Maps wrapper with custom markers |
| `SignaturePad` | Full-screen, landscape, clear/undo |
| `ImagePickerSheet` | Camera/Gallery, compression preview |
| `BottomSheet` | Standard, draggable, with handle |
| `EmptyState` | Illustration, title, action button |
| `ErrorState` | Retry button, error code display |
| `LoadingOverlay` | Full-screen or inline |

### 4.4 Internationalization (ARB)
- **Files**: `lib/l10n/intl_en.arb`, `intl_hi.arb`, `intl_te.arb`, `intl_ta.arb`, `intl_kn.arb`, `intl_mr.arb`, `intl_bn.arb`
- **Generation**: `flutter gen-l10n` → `AppLocalizations`
- **Usage**: `context.l10n.keyName`

---

## 5. core_maps Package

### 5.1 MapWidget
```dart
class MapWidget extends StatefulWidget {
  final LatLng? initialCenter;
  final double initialZoom;
  final List<MarkerData> markers;
  final List<PolylineData> polylines;
  final bool showCurrentLocation;
  final Function(LatLng)? onTap;
  final bool liteMode; // for lists
}
```

### 5.2 Live Marker Animation
- **Interpolation**: Smooth movement between pings using `Tween<LatLng>`
- **Duration**: Matches ping interval (10-30s)
- **Bearing**: Rotates marker to heading

### 5.3 Polyline Layers
| Layer | Color | Style | Description |
|-------|-------|-------|-------------|
| Planned | Grey (#9E9E9E) | Solid, 4dp | Full route from start |
| Travelled | Primary Blue (#1976D2) | Solid, 5dp | Breadcrumbs from pings |
| Remaining | Primary Blue | Dashed, 4dp | Current → destination |

### 5.4 Address Search
- **Backend Proxy**: Calls `/api/v1/master/CITY` + Places API via backend
- **Debounce**: 300ms
- **Result**: List of `PlaceSuggestion` with name, address, lat/lng

---

## 6. core_notifications Package

### 6.1 FCM Setup
```dart
// FirebaseMessaging.onBackgroundMessage(backgroundHandler)
// Foreground: Local notifications via flutter_local_notifications
// Action buttons: Defined per category (PN-01 to PN-10)
```

### 6.2 Notification Categories (Android Channels / iOS Categories)
| Category ID | Types | Priority | Actions | Sound |
|-------------|-------|----------|---------|-------|
| `requests` | N-01, N-30 | High | Accept, Reject, Hold | Custom |
| `request-reminders` | N-09 | High | Accept, Reject | Custom |
| `return-load` | N-10, N-11 | High | Yes, No, Later | Custom |
| `assignment` | N-31 | Max (full-screen) | Accept, Decline | Ringing 60s |
| `trip-updates` | N-07, N-08, N-13, N-14, N-17 | Default | Track | Default |
| `alerts` | N-15, N-16 | High | View | Alarm (SOS) |
| `payments` | N-06, N-18, N-19 | High | Pay now | Default |
| `approvals` | N-22 | High | Approve, Reject | Default |
| `marketing` | N-12, N-20, N-21, N-23–N-33 | Low | — | Default |

### 6.3 Background Action Handler
```dart
// Runs in background isolate
Future<void> handleAction(String actionId, Map<String, dynamic> payload) async {
  final token = await SecureStorage.read('refresh_token');
  final api = ApiClient(token: token);
  
  switch (actionId) {
    case 'ACCEPT':
      await api.requestsApi.acceptRequest(requestId: payload['requestId']);
      break;
    case 'REJECT':
      await api.requestsApi.rejectRequest(requestId: payload['requestId'], reason: payload['reason']);
      break;
    case 'HOLD':
      await api.requestsApi.holdRequest(requestId: payload['requestId']);
      break;
    // ... other actions
  }
  
  // Update notification with result
  await FlutterLocalNotificationsPlugin().show(
    payload['notificationId'],
    'Accepted ✓',
    'Request accepted successfully',
    NotificationDetails(...),
  );
}
```

### 6.4 Deep Link Router
```dart
// go_router with routes:
// transtrack://owner/requests/:requestId
// transtrack://customer/shipments/:shipmentId
// transtrack://driver/assignment/:tripId
// https://app.transtrack.in/... (App Links / Universal Links)
```

---

## 7. core_offline Package

### 7.1 Drift Database (Encrypted for Driver)
```dart
@DriftDatabase(tables: [
  // Shared
  UserProfile,
  Addresses,
  MasterData,
  RecentSearches,
  Drafts,
  Notifications,
  TripsCache,
  DocumentsIndex,
  // Driver-specific
  LocationBuffer,
  SyncQueue,
  UploadQueue,
  TripKeys,
])
class AppDatabase extends _$AppDatabase {
  // Encryption: SQLCipher for Driver App
  @override
  QueryExecutor get executor => NativeDatabase(
    File('db.sqlite'),
    setup: (db) => db.execute('PRAGMA cipher = "aes-256-cbc"'),
  );
}
```

### 7.2 Sync Queue Processor
```dart
class SyncProcessor {
  final SyncQueueDao dao;
  final ApiClient api;
  final UploadQueueDao uploadDao;
  
  Future<void> process() async {
    final pending = await dao.getPendingOrdered();
    for (final item in pending) {
      // 1. Upload dependent files first
      if (item.dependsOn.isNotEmpty) {
        await uploadDao.uploadAll(item.dependsOn);
      }
      // 2. Execute action with idempotency key
      await api.call(item.apiId, item.payloadJson, idempotencyKey: item.idempotencyKey);
      // 3. Mark DONE
      await dao.markDone(item.id);
    }
  }
}
```

### 7.3 WorkManager / BGTaskScheduler
- **Android**: `WorkManager` periodic (15min) + connectivity trigger
- **iOS**: `BGTaskScheduler` + background fetch
- **Triggers**: App foreground, connectivity restored, manual retry

---

## 8. core_media Package

### 8.1 Camera Capture
```dart
class CameraCapture {
  // Document mode: frame overlay, auto-crop, enhance
  // Goods photo: GPS/time watermark, camera only
  // POD: signature pad (separate)
  // Selfie: liveness (blink detection)
}
```

### 8.2 Image Compression
```dart
Future<File> compressImage(File file, {int maxKb = 300}) async {
  // flutter_image_compress
  // Maintain aspect ratio
  // JPEG quality auto-adjusted to hit target size
}
```

### 8.3 File Upload Manager
```dart
class UploadManager {
  // Pre-signed URL from API-FILE-01
  // Resumable multipart for >1MB
  // Progress stream
  // Retry with exponential backoff
}
```

---

## 9. core_payments Package

### 9.1 Razorpay Wrapper
```dart
class RazorpayService {
  final Razorpay _razorpay = Razorpay();
  
  Future<PaymentResult> checkout({
    required String orderId,
    required String keyId,
    required double amount,
    String? couponCode,
  }) async {
    // Open Razorpay checkout
    // Return result (success/error)
  }
}
```

### 9.2 Payment Flow
1. App calls API-PAY-01 → gets `orderId`, `keyId`
2. `RazorpayService.checkout()` → UPI/Card/NetBanking/Wallet
3. On success → API-PAY-02 verify
4. Poll API-PAY-04 until escrow=HELD (max 30s)
5. Show "Payment secured in escrow"

---

## 10. core_realtime Package

### 10.1 STOMP Client
```dart
class StompClient {
  final StompClientConfig config;
  StompClient? _client;
  StreamController<StompFrame> _controller = StreamController.broadcast();
  
  Future<void> connect(String accessToken) async {
    _client = StompClient(
      config: StompConfig(
        url: 'wss://api.transtrack.in/ws',
        onConnect: (frame) => _subscribeTopics(),
        onWebSocketError: (error) => _reconnect(),
      ),
    );
    await _client!.activate();
  }
  
  void subscribe(String topic, void Function(dynamic) onMessage) {
    _client?.subscribe(topic: topic, callback: (frame) => onMessage(jsonDecode(frame.body)));
  }
}
```

### 10.2 Subscriptions per App
| App | Topics |
|-----|--------|
| Customer | `/topic/trip/{id}/location`, `/topic/request/{id}`, `/user/queue/chat` |
| Owner | `/user/queue/requests`, `/topic/fleet/{ownerId}`, `/topic/trip/{id}/location`, `/user/queue/chat` |
| Driver | `/topic/trip/{id}/location` (for own trip tracking) |

### 10.3 Reconnection
- Exponential backoff: 1s, 2s, 4s, 8s, 16s, 30s (max)
- Fallback: 15s polling via REST if WebSocket fails

---

## 11. feature_shared Package

### 11.1 Screens (Shared)
- Profile & Settings (MS-COM-04)
- KYC Document Capture (MS-COM-05)
- Notification Centre (MS-COM-06)
- Help & Support (MS-COM-07)
- Legal & Privacy (MS-COM-08)
- Report User/Listing (MS-COM-09)
- Payment Checkout (MS-COM-10)
- Chat & Call (MS-COM-11)
- Rate & Review (MS-COM-12)
- Permissions Onboarding (MS-COM-13)

### 11.2 State Notifiers
Each screen has its own `AsyncNotifier` with:
- Loading/Data/Empty/Error/Offline states
- API calls via `core_api`
- Local caching via `core_offline`
- Analytics events

---

## 12. Build Configuration

### 12.1 Flavors
```yaml
# melos.yaml
scripts:
  build:customer:dev: flutter build apk --flavor dev -t lib/main_dev.dart
  build:owner:prod: flutter build appbundle --flavor prod -t lib/main_prod.dart
  build:driver:prod: flutter build appbundle --flavor prod -t lib/main_prod.dart
```

### 12.2 Environment Config
```json
// env/dev.json
{
  "apiBaseUrl": "https://dev-api.transtrack.in/api/v1",
  "mapsApiKey": "DEV_MAPS_KEY",
  "razorpayKeyId": "rzp_test_...",
  "certificatePins": ["sha256/..."]
}
```

### 12.3 CI Pipeline
```yaml
# Azure DevOps / GitHub Actions
- melos bootstrap
- flutter analyze
- flutter test --coverage
- integration_test (emulator)
- build AAB/IPA per flavor
- Firebase App Distribution (QA)
- Fastlane → Play Console / TestFlight
```

---

## 13. Testing

| Level | Tools | Focus |
|-------|-------|-------|
| Unit | `flutter_test`, `mocktail` | Notifiers, use cases, countdown logic, sync queue |
| Widget | `flutter_test` golden tests | All states (loading/empty/error/offline), large-font, RTL |
| Integration | `integration_test`, `Patrol` | Journeys J1-J6 (PRS §16.2) |
| Device Cloud | `Appium` / `Maestro` | Low-end Android, OEM battery savers, iOS 14+ |
| Location | GPX playback, mock routes, offline toggling | FR-44, FR-49, FR-51, FR-52 |
| Push | FCM test messages per category | FR-132, FR-139 |
| Battery | Battery Historian, 1-hour trip | NFR-06 |
| Security | MobSF, cert pinning test | NFR-04 |
| Accessibility | TalkBack/VoiceOver, 200% text scale | NFR-08 |

---

## 14. Traceability

| Package | Used By | Key Requirements |
|---------|---------|------------------|
| core_api | All apps | API contract, error handling |
| core_auth | All apps | FR-01, FR-02, FR-05, FR-06, A20 |
| core_ui | All apps | NFR-08, NFR-09, NFR-14 |
| core_maps | All apps | FR-19, FR-43, FR-45, FR-106 |
| core_notifications | All apps | FR-63, FR-64, FR-66, FR-132, A15, A17 |
| core_offline | Driver App | FR-49, NFR-07, A2 |
| core_media | All apps | FR-08, FR-40, FR-58, FR-201 |
| core_payments | Customer, Owner | FR-30, FR-68 |
| core_realtime | Customer, Owner | FR-43, FR-138 |
| feature_shared | All apps | C1-C30 (common features) |