# LLD: Owner Portal - Loads Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Loads |
| Portal | Owner Portal |
| Route | `/owner/loads` |
| Requirements | FR-29, FR-112, FR-122, FR-123 |
| APIs | API-LOAD-01 … API-LOAD-04 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Load Board

```html
<!-- Load Board Section -->
<div class="grid grid-cols-1 gap-6 md:grid-cols-2">
  <!-- Load Item -->
  <div class="p-6 rounded-lg bg-white shadow-sm hover:bg-primary-50 transition">
    <div class="flex items-start gap-4">
      <div class="w-10 h-10 rounded bg-primary-100 flex items-center justify-center">
        <span class="text-primary-600 text-sm font-medium">LOAD</span>
      </div>
      <div>
        <p class="font-medium text-gray-900">Cement Load</p>
        <p class="text-sm text-gray-500">Mumbai to Pune</p>
      </div>
    </div>
    <div class="mt-2">
      <p class="text-sm text-gray-500">₹68,500</p>
      <p class="text-xs text-gray-400">12.5 km • 5,000 kg</p>
    </div>
    <div class="mt-3 flex items-end">
      <button class="text-sm text-primary-600 hover:text-primary-700">Quote</button>
    </div>
  </div>
</div>
```

### 2. My Loads

```html
<!-- My Loads -->
<div class="overflow-x-auto rounded-lg bg-white shadow-sm">
  <table class="w-full min-w-[540px] text-left border-collapse">
    <thead class="bg-light-gray">
      <tr>
        <th scope="col" class="px-4 py-3 font-label text-label-md text-light-on-surface-variant whitespace-nowrap">Load</th>
        <th scope="col" class="px-4 py-3 font-label text-label-md text-light-on-surface-variant whitespace-nowrap">Status</th>
        <th scope="col" class="px-4 py-3 font-label text-label-md text-light-on-surface-variant whitespace-nowrap">Quote</th>
        <th scope="col" class="px-4 py-3 font-label text-label-md text-light-on-surface-variant whitespace-nowrap">Actions</th>
      </thead>
      <tbody class="divide-y divide-light-outline-variant">
        <tr class="hover:bg-light-surface-container-low transition-colors duration-state-change">
          <td class="px-4 py-3">
            <div class="flex items-start">
              <div class="w-6 h-6 rounded-md bg-primary-100 flex items-center justify-center shrink-0">
                <span class="text-primary-600 text-sm font-medium">LOAD</span>
              </div>
              <div class="ml-3">
                <p class="font-medium text-gray-900">Cement Load - Mumbai to Pune</p>
                <p class="text-sm text-gray-500">12.5 km • 5,000 kg</p>
              </div>
            </div>
          </td>
          <td class="px-4 py-3">
            <span class="px-2 py-1 rounded-full text-xs font-medium bg-primary-100 text-primary-600">QUOTED</span>
          </td>
          <td class="px-4 py-3">₹6,850</td>
          <td class="px-4 py-3">
            <div class="flex items-center gap-1.5">
              <button class="text-primary-600 hover:text-primary-900 text-sm mr-2">View</button>
              <button class="text-primary-500 hover:text-primary-400 text-sm">Quote</button>
            </div>
          </td>
        </tr>
      </tbody>
    </table>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-29 | API-LOAD-01, API-LOAD-02 | TC-Load-01 to 03 |
| FR-112 | API-LOAD-01 | TC-Load-01 |
| FR-122 | API-LOAD-02 | TC-Load-02 |
| FR-123 | API-LOAD-02 | TC-Load-03 |