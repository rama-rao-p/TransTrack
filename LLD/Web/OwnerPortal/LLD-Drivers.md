# LLD: Owner Portal - Drivers Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Drivers |
| Portal | Owner Portal |
| Route | `/owner/drivers` |
| Requirements | FR-14 |
| APIs | API-FLT-03, API-FLT-04 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Drivers Listing

```html
<!-- Drivers Listing -->
<div class="grid grid-cols-1 gap-6 md:grid-cols-3">
  <!-- Driver Card -->
  <div class="group rounded-lg bg-white p-6 shadow-sm border border-gray-200 hover:border-primary-500 transition-all">
    <div class="flex items-start gap-4">
      <div class="w-10 h-10 rounded-md bg-primary-100 flex items-center justify-center shrink-0">
        <span class="text-primary-600 text-lg font-bold">DRV</span>
      </div>
      <div>
        <p class="font-medium text-gray-900">John Doe</p>
        <p class="text-sm text-gray-500">Driver ID: DRV-045</p>
      </div>
    </div>
    <div class="mt-3">
      <p class="text-sm text-gray-500">Linked to: TS09 AB 1234</p>
      <p class="text-xs text-gray-400">Verified: Yes</p>
    </div>
  </div>
  <div class="mt-4 flex justify-end">
    <button class="text-sm text-primary-600 hover:text-primary-700">Manage</button>
  </div>
</div>
```

### 2. Add Driver Form

```html
<!-- Add Driver Form -->
<div class="max-w-md p-6 rounded-lg bg-white shadow-sm border border-gray-200">
  <h2 class="text-lg font-medium text-gray-900 mb-4">Add Driver</h2>
  <form class="grid grid-cols-2 gap-4">
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Phone Number</label>
      <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="tel" placeholder="+91 98765 43210">
    </div>
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Name</label>
      <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="text" placeholder="John Doe">
    </div>
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">License Class</label>
      <select class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500">
        <option>DL - Light Motor</option>
        <option>DL - Medium Motor</option>
        <option>DL - Heavy Motor</option>
      </select>
    </div>
    <button class="w-full bg-primary-600 hover:bg-primary-700 text-white font-medium py-2 px-4 rounded-md">Add Driver</button>
  </form>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-14 | API-FLT-03, API-FLT-04 | TC-Drivers-01 to 03 |