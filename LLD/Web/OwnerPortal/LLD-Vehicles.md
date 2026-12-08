# LLD: Owner Portal - Vehicles Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Vehicles |
| Portal | Owner Portal |
| Route | `/owner/vehicles` |
| Requirements | FR-12, FR-13, FR-15, FR-16 |
| APIs | API-FLT-01 … API-FLT-07 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Vehicles Listing

```html
<!-- Vehicles Section -->
<div class="grid grid-cols-1 gap-6 md:grid-cols-3">
  <!-- Vehicle Card -->
  <div class="group rounded-lg bg-white p-6 shadow-sm border border-gray-200 hover:border-primary-500 transition-all">
    <div class="flex items-start gap-4">
      <div class="w-12 h-12 rounded-md bg-primary-100 flex items-center justify-center shrink-0">
        <span class="text-primary-600 text-lg font-bold">TC</span>
      </div>
      <div>
        <p class="font-medium text-gray-900">TS09 AB 1234</p>
        <p class="text-sm text-gray-500">LCV</p>
      </div>
    </div>
    <div class="mt-3">
      <p class="text-sm text-gray-500">5,000 kg capacity</p>
      <p class="text-xs text-gray-400">LISTED status</p>
    </div>
  </div>
  <div class="mt-4 flex justify-end">
    <button class="text-sm text-primary-600 hover:text-primary-700">Manage</button>
  </div>
</div>
```

### 2. Add Vehicle Form

```html
<!-- Add Vehicle Form -->
<div class="max-w-md p-6 rounded-lg bg-white shadow-sm border border-gray-200">
  <h2 class="text-lg font-medium text-gray-900 mb-4">Add Vehicle</h2>
  <form class="grid grid-cols-1 gap-4">
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Registration Number</label>
      <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="text" placeholder="TS09 AB 1234">
    </div>
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Category</label>
      <select class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500">
        <option>TWO_WHEELER</option>
        <option>MINI_TRUCK</option>
        <option>PICKUP</option>
        <option>LCV</option>
        <option>HCV</option>
        <option>TRAILER</option>
        <option>CONTAINER</option>
      </select>
    </div>
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Body Type</label>
      <select class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500">
        <option>OPEN</option>
        <option>CLOSED</option>
        <option>CONTAINER</option>
        <option>REFRIGERATED</option>
      </select>
    </div>
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Capacity (kg)</label>
      <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="number" placeholder="e.g., 5000">
    </div>
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Status</label>
      <select class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500">
        <option selected>AVAILABLE</option>
        <option>LISTED</option>
        <option>BOOKED</option>
      </select>
    </div>
    <button class="w-full bg-primary-600 hover:bg-primary-700 text-white font-medium py-2 px-4 rounded-md">Add Vehicle</button>
  </form>
</div>
```

### 3. Vehicle Table

```html
<!-- Vehicles Table -->
<div class="overflow-x-auto rounded-lg bg-white shadow-sm">
  <table class="w-full min-w-[540px] text-left border-collapse">
    <thead class="bg-light-gray">
      <tr>
        <th scope="col" class="px-4 py-3 font-label text-label-md text-light-on-surface-variant whitespace-nowrap">Vehicle</th>
        <th scope="col" class="px-4 py-3 font-label text-label-md text-light-on-surface-variant whitespace-nowrap">Category</th>
        <th scope="col" class="px-4 py-3 font-label text-label-md text-light-on-surface-variant whitespace-nowrap">Capacity</th>
        <th scope="col" class="px-4 py-3 font-label text-label-md text-light-on-surface-variant whitespace-nowrap">Status</th>
        <th scope="col" class="px-4 py-3 font-label text-label-md text-light-on-surface-variant whitespace-nowrap">Actions</th>
      </tr>
    </thead>
    <tbody class="divide-y divide-light-outline-variant">
      <tr class="hover:bg-light-surface-container-low transition-colors duration-state-change">
        <td class="px-4 py-3">
          <div class="flex flex-col">
            <span class="font-mono text-mono-md text-light-on-surface whitespace-nowrap">MH-04-DK-8821</span>
            <span class="font-body text-body-sm text-light-on-surface-variant body-sm">Ramesh Shinde</span>
          </div>
        </td>
        <td class="px-4 py-3 font-body text-body-md text-light-on-surface whitespace-nowrap">LCV</td>
        <td class="px-4 py-3 font-body text-body-md text-light-on-surface whitespace-nowrap">5,000 kg</td>
        <td class="px-4 py-3">
          <span class="inline-flex items-center h-6 px-2.5 rounded-full bg-light-secondary-container text-light-on-secondary-container font-label text-label-sm whitespace-nowrap">AVAILABLE</span>
        </td>
        <td class="px-4 py-3">
          <div class="flex items-center gap-1.5">
            <button class="text-primary-600 hover:text-primary-900 text-sm mr-2">Edit</button>
            <button class="text-error-600 hover:text-error-900 text-sm">Delete</button>
          </div>
        </td>
      </tr>
      <!-- More vehicle rows -->
    </tbody>
  </table>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-12 | API-FLT-01 | TC-Veh-01 to 05 |
| FR-13 | API-MST-01 | TC-Veh-01 |
| FR-15 | API-FLT-05 | TC-Veh-03 to 04 |
| FR-16 | API-FLT-07 | TC-Veh-05 |