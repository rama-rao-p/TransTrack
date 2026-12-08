# LLD: Owner Portal - Listings Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Listings |
| Portal | Owner Portal |
| Route | `/owner/listings` |
| Requirements | FR-90 – FR-107, FR-113, FR-120, FR-164, FR-218 |
| APIs | API-LST-01 … API-LST-10 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 My Listings

```html
<!-- Listings Section -->
<div class="grid grid-cols-1 gap-6 md:grid-cols-3">
  <!-- Listing Card -->
  <div class="group rounded-lg bg-white p-6 shadow-sm border border-gray-200 hover:border-primary-500 transition-all">
    <div class="flex items-start gap-4">
      <div class="w-12 h-12 rounded-md bg-primary-100 flex items-center justify-center shrink-0">
        <span class="text-primary-600 text-lg font-bold">TC</span>
      </div>
      <div>
        <p class="font-medium text-gray-900">Vehicle with trailer</p>
        <p class="text-sm text-gray-500">LCV</p>
      </div>
    </div>
    <div class="mt-3">
      <p class="text-sm text-gray-500">5,000 kg capacity</p>
      <p class="text-xs text-gray-400">STATUS: ACTIVE</p>
    </div>
  </div>
  <div class="mt-4 flex justify-end">
    <button class="text-sm text-primary-600 hover:text-primary-700">Manage</button>
  </div>
</div>
```

### 2. Add/Edit Listing Form

```html
<!-- Add/Edit Listing Form -->
<div class="max-w-2xl p-6 rounded-lg bg-white shadow-sm border border-gray-200">
  <h2 class="text-lg font-medium text-gray-900 mb-4">Create Listing</h2>
  <form class="grid grid-cols-2 gap-4">
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Vehicle</label>
      <select class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500">
        <option>Select vehicle</option>
        <option>TS09 AB 1234</option>
      </select>
    </div>
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Load Type</label>
      <select class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500">
        <option>FTL</option>
        <option>PTL</option>
      </select>
    </div>
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Capacity (kg)</label>
      <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="number" placeholder="e.g., 5000">
    </div>
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Price (₹)</label>
      <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="number" placeholder="e.g., 45000">
    </div>
    <div class="flex items-end">
      <button class="w-full bg-primary-600 hover:bg-primary-700 text-white font-medium py-2 px-4 rounded-md">Create Listing</button>
    </button>
  </form>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-90 | API-LST-01 | TC-Lst-01 |
| FR-91 | API-LST-07 | TC-Lst-02 |
| FR-92 | API-LST-01 | TC-Lst-01 |
| FR-93 | API-LST-01 | TC-Lst-01 |
| FR-94 | API-LST-01 | TC-Lst-01 |
| FR-95 | API-LST-01 | TC-Lst-01 |
| FR-96 | API-LST-01 | TC-Lst-01 |
| FR-97 | API-LST-01 | TC-Lst-01 |
| FR-101 | API-LST-03, API-LST-04 | TC-Lst-03 to 05 |
| FR-103 | API-LST-09 | TC-Lst-06 |
| FR-113 | API-LST-10 | TC-Lst-07 |
| FR-120 | API-LST-06 | TC-Lst-08 |
| FR-164 | API-LST-06 | TC-Lst-08 |
| FR-218 | API-LST-03, API-MON-02 | TC-Lst-09 |