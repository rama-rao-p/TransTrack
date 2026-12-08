# LLD: Owner Portal - Requests Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Requests |
| Portal | Owner Portal |
| Route | `/owner/requests` |
| Requirements | FR-110, FR-124 – FR-127, FR-135 – FR-142 |
| APIs | API-REQ-03, API-REQ-04, API-REQ-05, API-REQ-06, API-REQ-08 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Requests Inbox

```html
<!-- Requests Inbox -->
<div class="grid grid-cols-2 gap-6 md:grid-cols-3">
  <!-- Request Card -->
  <div class="group rounded-lg bg-white p-6 shadow-sm border border-gray-200 hover:border-primary-500 transition-all">
    <div class="flex items-start gap-4">
      <div class="w-10 h-10 rounded-md bg-primary-100 flex items-center justify-center shrink-0">
        <span class="text-primary-600 text-lg font-bold">R</span>
      </div>
      <div>
        <p class="font-medium text-gray-900">Rajesh Transport</p>
        <p class="text-sm text-gray-500">FTL • 32 ft MXL</p>
      </div>
    </div>
    <div class="mt-3">
      <p class="text-sm text-gray-500">5,000 kg • 12.5 km • 12:38 left</p>
    </div>
    <div class="mt-3 flex items-end">
      <div class="flex items-end gap-2">
        <button class="text-sm text-primary-600 hover:text-primary-700">Accept</button>
        <button class="text-error-600 hover:text-error-700">Reject</button>
        <button class="text-warning-600 hover:text-warning-700">Hold</button>
      </div>
    </div>
  </div>
</div>
```

### 2. Request Detail

```html
<!-- Request Detail -->
<div class="p-6 rounded-lg bg-white shadow-sm mb-6">
  <div class="flex items-start gap-4">
    <!-- Request Info -->
    <div class="flex-1">
      <h3 class="text-lg font-medium text-gray-900">Request #REQ-001</h3>
      <p class="text-sm text-gray-500">Customer: Rajesh Transport</p>
      <p class="text-sm text-gray-500">Material: CEMENT</p>
      <p class="text-sm text-gray-500">Qty: 5,000 kg</p>
      <p class="text-sm text-gray-500">Offered Price: ₹45,000</p>
    </div>
    <!-- Status -->
    <div class="ml-6">
      <span class="px-2 py-1 rounded-full text-xs font-medium bg-primary-100 text-primary-600">REQUESTED</span>
      <span class="text-sm text-gray-500">Expires: 2h 15m</span>
    </div>
  </div>
  <!-- Actions -->
  <div class="mt-6 flex gap-2">
    <button class="bg-primary-500 hover:bg-primary-600 text-white font-medium py-2 px-4 rounded-md">Accept</button>
    <button class="bg-error-500 hover:bg-error-600 text-white font-medium py-2 px-4 rounded-md">Reject</button>
    <button class="bg-warning-500 hover:bg-warning-600 text-white font-medium py-2 px-4 rounded-md">Hold (30 min)</button>
  </div>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-110 | API-REQ-03 | TC-Req-01 to 03 |
| FR-110 | API-REQ-03 | TC-Req-04 to 06 |
| FR-110 | API-REQ-03 | TC-Req-07 to 09 |
| FR-124 | API-REQ-04 | TC-Req-10 |
| FR-124 | API-REQ-04 | TC-Req-11 |
| FR-125 | API-REQ-04 | TC-Req-12 |
| FR-125 | API-REQ-05 | TC-Req-13 |
| FR-125 | API-REQ-05 | TC-Req-14 |
| FR-126 | API-REQ-04 | TC-Req-15 |
| FR-126 | API-REQ-04 | TC-Req-16 |
| FR-135 | API-REQ-04 | TC-Req-17 |
| FR-135 | API-REQ-05 | TC-Req-18 |
| FR-136 | API-REQ-06 | TC-Req-19 |
| FR-136 | API-REQ-06 | TC-Req-20 |
| FR-137 | API-REQ-06 | TC-Req-21 |
| FR-137 | API-REQ-06 | TC-Req-22 |
| FR-138 | API-REQ-06 | TC-Req-22 |
| FR-138 | API-REQ-02 | TC-Req-23 |
| FR-138 | API-REQ-07 | TC-Req-24 |
| FR-138 | API-REQ-02 | TC-Req-24 |