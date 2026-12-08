# LLD: Admin Portal - Pricing & Configuration Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Pricing |
| Portal | Admin Portal |
| Route | `/admin/pricing` |
| Requirements | FR-28, FR-73, FR-176, FR-216, W4 |
| APIs | API-PRC-06, API-ADM-03 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Pricing Rules

```html
<!-- Pricing Rules Table -->
<div class="overflow-x-auto rounded-lg bg-white shadow-sm">
  <table class="w-full text-left text-sm text-gray-400">
    <thead class="bg-light-gray">
      <tr>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Route</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Vehicle Type</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Base</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Per Km</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Per Kg</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Surge</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Min/Max</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Actions</th>
      </tr>
    </thead>
    <tbody class="divide-y divide-gray-200">
      <tr class="bg-white border-b">
        <td class="px-4 py-3">Bhiwandi → Pune</th>
        <td>LCV</td>
        <td>₹80</td>
        <td>₹12</td>
        <td>₹3</td>
        <td>1.2</td>
        <td>₹50 - ₹100</td>
        <div class="flex items-end">
          <button class="text-primary-500 hover:text-primary-600 text-xs mr-2">Edit</button>
          <button class="text-error-500 hover:text-error-400 text-sm">Delete</button>
        </div>
      </tr>
      <tr class="bg-white border-b">
        <td class="px-4 py-3">Mumbai → Bangalore</td>
        <td>HCV</td>
        <td>₹120</td>
        <td>₹15</td>
        <td>₹5</td>
        <td>1.5</td>
        <td>₹80 - ₹150</td>
        <div class="flex items-end">
          <button class="text-primary-500 hover:text-primary-600 text-xs mr-2">Edit</button>
          <button class="text-error-500 hover:text-error-400 text-sm">Delete</button>
        </div>
      </tr>
    </tbody>
  </table>
</div>

<!-- Pricing Rule Form -->
<div class="mt-6 space-y-4">
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-2">Route</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="text" placeholder="Bhiwandi → Pune">
  </div>
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-2">Base</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="number" placeholder="80">
  </div>
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-2">Per Km</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="number" placeholder="12">
  </div>
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-2">Per Kg</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="number" placeholder="3">
  </div>
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-2">Surge</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="number" placeholder="1.2">
  </div>
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-2">Min Price</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="number" placeholder="50">
  </div>
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-2">Max Price</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="number" placeholder="100">
  </div>
  <button class="w-full bg-primary-600 hover:bg-primary-700 text-white font-medium py-2 px-4 rounded-md">Save Pricing Rule</button>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-28 | API-PRC-06 | TC-PRC-01 to 03 |
| FR-73 | - | TC-PRC-03 |
| FR-176 | API-ADM-03 | TC-PRC-02 |
| FR-216 | - | TC-PRC-03 |