# LLD: Admin Portal - Notification Templates Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Notification Templates |
| Portal | Admin Portal |
| Route | `/admin/notification-templates` |
| Requirements | FR-63, FR-64 |
| APIs | API-ADM-08 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Notification Templates

```html
<!-- Notification Templates -->
<div class="grid grid-cols-2 gap-3 mb-3">
  <div class="p-3 rounded bg-light-gray text-xs">
    <p class="font-medium text-primary-500">N-01</p>
    <p class="text-xs text-gray-500">New request</p>
  </div>
  <div class="p-3 rounded bg-light-gray text-xs">
    <p class="font-medium text-primary-500">N-02</p>
    <p class="text-xs text-gray-500">Request accepted</p>
  </div>
</div>
<div class="p-3 rounded bg-light-gray text-xs">
  <p class="font-medium text-primary-500">N-03</p>
  <p class="text-xs text-gray-500">Request on hold</p>
</div>
<div class="p-3 rounded bg-light-gray text-xs">
  <p class="font-medium text-primary-500">N-03</p>
  <p class="text-xs text-gray-500">Request on hold</p>
</div>
```

### 2. Notification Template Details

```html
<!-- Notification Template Details -->
<div class="mt-4 p-4 rounded-lg bg-light-gray">
  <div class="grid grid-cols-2 gap-2">
    <div>
      <p class="font-medium text-primary-500">N-01</p>
      <p class="text-xs text-gray-400">New request</p>
    </div>
    <div>
      <p class="text-xs text-gray-400">Trigger: EVT-09</p>
    </div>
  </div>
  <div>
    <p class="font-medium text-primary-500">N-02</p>
    <p class="text-xs text-gray-500">Trigger: EVT-11</p>
  </div>
  <div>
    <p class="font-medium text-primary-500">N-03</p>
    <p class="text-xs text-gray-500">Trigger: EVT-10</p>
  </div>
</div>
```

### 3. Template Variables

```html
<!-- Template Variables -->
<div class="mt-4 p-3 rounded bg-primary-100">
  <p class="font-medium text-primary-500">Template Variables:</p>
  <div class="grid grid-cols-2 gap-2">
    <div>
      <p class="text-xs text-gray-500">{{customerName}}</p>
      <p class="text-xs text-gray-400">Customer name</p>
    </div>
    <div>
      <p class="text-xs text-gray-500">{{pickupCity}}</p>
      <p class="text-xs text-gray-400">Pickup city</p>
    </div>
    <div>
      <p class="text-xs text-gray-500">{{holdExpiresAt}}</p>
      <p class="text-xs text-gray-400">Hold expires at</p>
    </div>
  </div>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-63 | API-ADM-08 | TC-Notifications-01 |
| FR-64 | - | TC-Notifications-01 |