# LLD: Admin Portal - Loads Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Loads |
| Portal | Admin Portal |
| Route | `/admin/loads` |
| Requirements | FR-29, FR-112 |
| APIs | API-LOAD-01, API-LOAD-02 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Loads List

```html
<!-- Loads List -->
<div class="overflow-x-auto rounded-lg bg-white shadow-sm">
  <table class="w-full text-left text-sm text-gray-400">
    <thead class="bg-light-gray">
      <tr>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Load ID</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Customer</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Status</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Quote</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Actions</th>
      </thead>
    <tbody class="divide-y divide-gray-200">
      <tr class="hover:bg-gray-50">
        <td class="px-4 py-3">LOAD-001</td>
        <td class="px-4 py-3">Rajesh Transport</td>
        <td><span class="px-2 py-1 rounded bg-primary-100 text-primary-400 text-xs font-medium">QUOTED</span></td>
        <td class="px-4 py-3">₹68,500</td>
        <td class="px-4 py-3">
          <div class="flex items-center gap-1.5">
            <button class="text-primary-500 hover:text-primary-600 text-sm mr-2">View</button>
            <button class="text-primary-400 hover:text-primary-300 text-sm">View Details</button>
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
| FR-29 | API-LOAD-01 | TC-Load-01 |
| FR-112 | API-LOAD-01 | TC-Load-02 |