# LLD: Admin Portal - Moderation Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Moderation |
| Portal | Admin Portal |
| Route | `/admin/moderation` |
| Requirements | FR-166, W3 |
| APIs | API-TRS-04 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Moderation Queue

```html
<!-- Moderation Queue -->
<div class="p-6 rounded-lg bg-white shadow-sm mb-4">
  <h2 class="text-lg font-medium text-gray-500 mb-4">Moderation Queue</h2>
  <table class="w-full text-sm text-left text-gray-400">
    <thead class="bg-light-gray">
      <tr>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Listing</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Status</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Action</th>
      </thead>
    </thead>
    <tbody class="divide-y divide-gray-200">
      <tr class="bg-white border-b">
        <td class="px-4 py-3">
          <div class="flex items-start">
            <div class="w-6 h-6 rounded-md bg-primary-100 flex items-center justify-center text-xs font-medium mr-3">L</span>
            <div>
              <p class="font-medium text-gray-900">New Listing</p>
              <p class="text-xs text-gray-400">12 hrs ago</p>
            </div>
          </div>
        </td>
        <td class="px-4 py-3">
          <span class="px-2 py-1 rounded bg-primary-100 text-primary-400 text-xs font-medium">PENDING_REVIEW</span>
        </td>
        <div class="flex items-end">
          <button class="text-primary-500 hover:text-primary-600 text-sm mr-2">Approve</button>
          <button class="text-error-500 hover:text-error-400 text-sm">Reject</button>
        </div>
      </tr>
    </tbody>
  </table>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-166 | API-TRS-04 | TC-Moderation-01 |
| W3 | - | TC-Moderation-01 |