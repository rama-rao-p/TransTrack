# LLD: Admin Portal - Support Tickets Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Tickets |
| Portal | Admin Portal |
| Route | `/admin/tickets` |
| Requirements | FR-76, FR-77, FR-167 |
| APIs | API-SUP-03 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Tickets List

```html
<!-- Tickets List -->
<div class="overflow-x-auto rounded-lg bg-white shadow-sm">
  <table class="w-full text-left text-sm text-gray-400">
    <thead class="bg-light-gray">
      <tr>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Ticket</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Priority</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Status</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">SLA</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Actions</th>
      </thead>
    <tbody class="divide-y divide-gray-200">
      <tr class="hover:bg-gray-50">
        <td class="px-4 py-3">
          <div class="flex items-start">
            <div class="w-4 h-4 rounded-md bg-primary-100 flex items-center justify-center text-xs font-medium mr-2">#</span>
            <div>
              <p class="font-medium text-gray-900">Ticket #T-001</p>
              <p class="text-xs text-gray-400">2026-12-07</p>
            </div>
          </div>
        </td>
        <td class="px-4 py-3">Customer Complaint</td>
        <td><span class="px-2 py-1 rounded bg-primary-100 text-primary-400 text-xs font-medium">Open</span></td>
        <td class="px-4 py-3">2026-12-15</span>
      </td>
      <td class="px-4 py-3">
        <div class="flex items-center gap-1.5">
          <button class="text-primary-500 hover:text-primary-600 text-sm mr-2">Assign</button>
          <button class="text-warning-500 hover:text-warning-400 text-sm">Update</button>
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
| FR-76 | API-SUP-03 | TC-Tickets-01 |
| FR-77 | API-SUP-03 | TC-Tickets-02 |