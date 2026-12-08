# LLD: Owner Portal - Return Load Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Return Load |
| Portal | Owner Portal |
| Route | `/owner/return-load/:tripId` |
| Requirements | FR-114 – FR-119, FR-128 – FR-131, FR-134, FR-174 |
| APIs | API-TRP-13, API-LST-01 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Return-Load Prompt

```html
<!-- Return-Load Prompt -->
<div class="p-6 rounded-lg bg-white shadow-sm text-center">
  <div class="icon text-4xl text-primary-500 mb-4">⚙️</div>
  <h2 class="text-2xl font-bold mb-2">Vehicle <span class="text-primary-600">Pune</span> is free</h2>
  <p class="text-gray-500 text-sm mb-6">Your vehicle is free at <span class="font-medium">Pune</span>. Make it available for the next pickup?</p>
  <div class="flex justify-end space-x-3 mt-6">
    <button class="px-4 py-2 bg-green-100 text-green-700 rounded-md">Yes</button>
    <button class="px-4 py-2 bg-red-100 text-red-700 rounded-md">No</button>
    <button class="px-4 py-2 bg-yellow-100 text-yellow-800 rounded-md">Later</button>
  </div>
</div>
```

### 2. Return-Load Listing

```html
<!-- Return-Load Listing -->
<div class="grid grid-cols-1 gap-6 md:grid-cols-2">
  <!-- Listing Card -->
  <div class="group rounded-lg bg-white p-6 shadow-sm border border-gray-200 hover:border-primary-500 transition-all">
    <div class="flex items-start gap-4">
      <div class="w-10 h-12 rounded-md bg-primary-100 flex items-center justify-center shrink-0">
        <span class="text-primary-600 text-lg font-bold">TC</span>
      </div>
      <div>
        <p class="font-medium text-gray-900">Return Load</p>
        <p class="text-sm text-gray-500">LCV</p>
      </div>
    </div>
    <div class="mt-3">
      <p class="text-sm text-gray-500">₹45,000 / trip</p>
      <p class="text-xs text-gray-400">ACTIVE • ACTIVE</p>
    </div>
  </div>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-114 | API-TRP-13 | TC-RL-01 |
| FR-115 | API-TRP-13 | TC-RL-02 |
| FR-116 | API-TRP-13, API-LST-01 | TC-RL-03 |
| FR-117 | API-TRP-13 | TC-RL-04 |
| FR-119 | API-LST-01 | TC-RL-05 |
| FR-128 | API-REQ-04 | TC-RL-04 |
| FR-128 | API-REQ-04 | TC-RL-04 |
| FR-129 | API-LST-09 | TC-RL-05 |
| FR-131 | API-RPT-02 | TC-RL-06 |
| FR-134 | - | TC-RL-06 |
| FR-174 | API-PRC-04 | TC-RL-07 |