# LLD: Admin Portal - Vehicles Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Vehicles |
| Portal | Admin Portal |
| Route | `/admin/vehicles` |
| Requirements | FR-80 |
| APIs | API-ADM-05 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Vehicles Listing

```html
<!-- Vehicles Listing -->
<div class="overflow-x-auto rounded-lg bg-white shadow-sm">
  <table class="w-full text-left text-sm text-gray-400">
    <thead class="bg-light-gray">
      <tr>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Vehicle</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Category</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Status</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Actions</th>
      </thead>
    <tbody class="bg-white divide-y divide-gray-200">
      <tr class="hover:bg-gray-50">
        <td class="px-4 py-3">
          <div class="flex items-center">
            <div class="w-6 h-6 rounded-md bg-primary-100 flex items-center justify-center text-xs font-medium mr-2">TS</span>
            <span class="font-medium text-gray-900">TS09 AB 1234</span>
          </div>
        </td>
        <td class="px-4 py-3">LCV</td>
        <td class="px-4 py-3">
          <span class="px-2 py-1 rounded bg-primary-100 text-primary-400 text-xs font-medium">AVAILABLE</span>
        </td>
        <td class="px-4 py-3">
          <button class="text-primary-500 hover:text-primary-600 text-sm mr-2">Edit</button>
          <button class="text-error-500 hover:text-error-400 text-sm">Delete</button>
        </div>
      </td>
    </tr>
    <!-- More rows -->
  </tbody>
</table>
```

### 2. Add/Edit Vehicle

```html
<!-- Add Vehicle -->
<div class="max-w-md p-6 rounded-lg bg-white shadow-sm border border-gray-200">
  <h2 class="text-lg font-medium text-gray-900 mb-4">Add Vehicle</h2>
  <form class="grid grid-cols-2 gap-4">
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Registration Number</label>
      <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="text" placeholder="TS09 AB 1234">
    </div>
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Category</label>
      <select class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500">
        <option>LCV</option>
        <option>HCV</option>
        <option>CONTAINER</option>
      </select>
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

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-80 | API-ADM-05 | TC-ADM-03 to 05 |