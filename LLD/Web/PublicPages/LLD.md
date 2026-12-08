# LLD: Public Pages (Thymeleaf)

## 1. Module Overview

| Item | Detail |
|------|--------|
| Pages | Public Tracking Page, Document Verification |
| Users | Consignee, checkpoint officers, anyone with link |
| Tech | Thymeleaf + small JS (WebSocket) |
| No Login Required | Both pages use opaque tokens |

---

## 2. Screen Catalogue

### 2.1 WS-PUB-01: Public Tracking Page
- **Route**: `/track/{token}` (also `/api/v1/track/{token}` for API)
- **Main Contents**: Live map, ETA, timeline, masked driver info, delivery OTP display, delivered remarks
- **APIs**: API-TRK-07 (Thymeleaf renders initial data, JS connects to STOMP for live updates)
- **Requirements**: FR-47, FR-57, FR-193
- **Template**: `tracking.html`
- **Components**: 
  - Server-rendered: Initial trip data, masked driver/vehicle, timeline
  - Client-side: STOMP connection to `/topic/trip/{tripId}/location`, live marker animation, ETA updates, delivery OTP display

### 2.2 WS-PUB-02: Document Verification
- **Route**: `/verify/{code}`
- **Main Contents**: Document type, number, issued date, valid/invalid, hash
- **APIs**: API-DOC-05
- **Requirements**: FR-192
- **Template**: `verify.html`
- **Components**: Server-rendered document details, validity badge, SHA-256 hash display

---

## 3. Thymeleaf Template Structure

```
src/main/resources/templates/
├── tracking.html          # WS-PUB-01
├── verify.html            # WS-PUB-02
├── fragments/
│   ├── head.html          # Common head (CSS, meta)
│   ├── tracking-map.html  # Map container + init script
│   └── footer.html        # Footer
└── error/
    ├── 404.html
    └── 500.html
```

### 3.1 tracking.html Key Sections
```html
<!-- Server-rendered initial data -->
<div id="trip-data" data-trip-id="${tripId}" 
     data-token="${token}" 
     data-initial-lat="${initialLat}" 
     data-initial-lng="${initialLng}"
     data-eta="${eta}"
     data-status="${status}"
     data-driver-name="${driverFirstName}"
     data-vehicle-type="${vehicleType}"
     data-masked-reg="${maskedRegNumber}">
</div>

<!-- Map container -->
<div id="map" class="map-container"></div>

<!-- Timeline (server-rendered) -->
<timeline th:each="event : ${timeline}">
  <event th:text="${event.status}">...</event>
  <time th:text="${#temporals.format(event.at, 'dd MMM HH:mm')}">...</time>
</timeline>

<!-- Delivery OTP (shown when status=ARRIVED_AT_DROP) -->
<div id="delivery-otp" th:if="${status == 'ARRIVED_AT_DROP'}" class="otp-display">
  <span th:text="${deliveryOtp}">123456</span>
</div>
```

### 3.2 Client-side JavaScript (tracking.js)
```javascript
// Initialize map with Google Maps JS API
// Connect to STOMP: /topic/trip/{tripId}/location
// On message: animate marker, update ETA, update timeline
// Handle connection loss: show "reconnecting..." banner
// Token expiry: redirect to expired page when trip DELIVERED
```

---

## 4. Security

- **Token**: 128-bit random, stored in T-share_links
- **Expiry**: On DELIVERED + 2h grace (CFG-25)
- **Data Minimization**: Only masked driver/vehicle info shown
- **Rate Limiting**: Applied at Gateway
- **No Authentication**: Public access

---

## 5. Accessibility

- **WCAG 2.1 AA**: Semantic HTML, color contrast, keyboard navigation
- **Live Regions**: For ETA updates, status changes
- **Reduced Motion**: Respects `prefers-reduced-motion`

---

## 6. Traceability

| Screen | Requirements | APIs |
|--------|--------------|------|
| WS-PUB-01 | FR-47, FR-57, FR-193 | API-TRK-07 |
| WS-PUB-02 | FR-192 | API-DOC-05 |