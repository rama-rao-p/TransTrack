# LLD: Admin Portal - Claims Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Claims |
| Portal | Admin Portal |
| Route | `/admin/claims` |
| Requirements | FR-195 – FR-200 |
| APIs | API-CLM-04 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Claims Queue

```html
<!-- Claims Queue -->
<div class="overflow-x-auto rounded-lg bg-white shadow-sm">
  <table class="w-full text-left text-sm text-gray-400">
    <thead class="bg-light-gray">
      <tr>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Claim</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Shipment</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Decision</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">SLA</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Actions</th>
      </tr>
    </thead>
    <tbody class="divide-y divide-gray-200">
      <tr class="bg-white border-b">
        <td class="px-4 py-3">
          <div class="flex items-start">
            <div class="w-5 h-5 rounded-lg bg-primary-100 flex items-center justify-center shrink-0">
              <svg class="h-3 w-5 text-primary-400" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M12 2l3.09 6.26L4.99 19.07l-5 4.89 8.33-5.01L12 2 2.99 19.01l-5 4.89 1.56-7.72L12 2z"></path></svg>
            </div>
            <div class="ml-3">
              <p class="font-medium text-gray-900 truncate">Damage claim - wrong delivery</p>
              <p class="text-xs text-gray-400 truncate">2026-12-07</p>
            </div>
          </div>
        </td>
        <td class="px-4 py-3 font-medium text-gray-900">Shipment #101</td>
        <td class="px-4 py-3">
          <span class="px-2 py-1 rounded bg-primary-100 text-primary-400 text-xs font-medium">OPEN</span>
        </td>
        <td class="px-4 py-3 font-medium text-gray-900">2026-12-09</span>
      </td>
      <td class="px-4 py-3">
        <div class="flex items-center gap-1.5">
          <button class="text-primary-500 hover:text-primary-600 text-sm mr-2">Review</button>
          <button class="text-warning-500 hover:text-warning-400 text-sm">Resolve</button>
        </div>
      </td>
    </tr>
  </tbody>
</table>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-195 | API-CLM-04 | TC-Admin-01 to 03 |
| FR-196 | - | TC-Admin-02 |
| FR-197 | - | TC-Admin-03 |
| FR-198 | - | TC-Admin-03 |
| FR-199 | - | TC-Admin-03 |
| FR-200 | - | TC-Admin-03 |