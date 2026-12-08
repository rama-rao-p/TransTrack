# LLD: Admin Portal - Drivers Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Drivers |
| Portal | Admin Portal |
| Route | `/admin/vehicles` (also used for driver management) |
| Requirements | FR-14 |
| APIs | API-FLT-03, API-FLT-04 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Drivers Listing

```html
<!-- Drivers Listing -->
<div class="overflow-x-auto rounded-lg bg-white shadow-sm">
  <table class="w-full text-left text-sm text-gray-400">
    <thead class="bg-light-gray">
      <tr>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Driver</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Status</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Vehicles</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Actions</th>
      </thead>
    <tbody class="divide-y divide-gray-200">
      <tr class="hover:bg-gray-50">
        <td class="px-4 py-3">
          <div class="flex items-center">
            <div class="w-5 h-5 rounded-md bg-primary-100 flex items-center justify-center text-xs font-medium">DRV</span>
            <span class="font-medium text-gray-900">John Doe</span>
          </div>
        </td>
        <td class="px-4 py-3">
          <span class="px-2 py-1 rounded bg-primary-100 text-primary-400 text-xs font-medium">Active</span>
        </td>
        <td class="px-4 py-3">3 vehicles</td>
        <td class="px-4 py-3">
          <div class="flex items-center gap-1.5">
            <button class="text-primary-500 hover:text-primary-600 text-sm mr-2">Edit</button>
            <button class="text-error-500 hover:text-error-400 text-sm">Suspend</button>
          </div>
        </div>
      </tr>
    </tbody>
  </table>
</div>
```

### 2. Add Driver

```html
<!-- Add Driver -->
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