# LLD: Admin Portal - Requests Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Requests |
| Portal | Admin Portal |
| Route | `/admin/requests` |
| Requirements | FR-35, FR-83 |
| APIs | API-REQ-03, API-REQ-04, API-REQ-05, API-REQ-06, API-REQ-08, API-ADM-10 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Requests List

```html
<!-- Requests List -->
<div class="overflow-x-auto rounded-lg bg-white shadow-sm">
  <table class="w-full text-left text-sm text-gray-400">
    <thead class="bg-light-gray">
      <tr>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Request ID</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Customer</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Status</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Amount</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Actions</th>
      </thead>
    <tbody class="divide-y divide-gray-200">
      <tr class="hover:bg-gray-50">
        <td class="px-4 py-3">REQ-001</td>
        <td class="px-4 py-3">Rajesh Transport</td>
        <td><span class="px-2 py-1 rounded bg-primary-100 text-primary-400 text-xs font-medium">PENDING</span></td>
        <td class="px-4 py-3">₹50,000</td>
        <td class="px-4 py-3">
          <div class="flex items-center gap-1.5">
            <button class="text-primary-500 hover:text-primary-600 text-sm mr-2">Review</button>
            <button class="text-warning-500 hover:text-warning-400 text-sm">Reschedule</button>
          </div>
        </td>
      </tr>
    </tbody>
  </table>
</div>
```

### 2. Request Detail

```html
<!-- Request Detail -->
<div class="p-6 rounded-lg bg-white shadow-sm mb-6">
  <div class="flex items-start gap-4">
    <div class="flex-1">
      <h3 class="text-lg font-medium text-gray-900">Request #REQ-001</h3>
      <p class="text-sm text-gray-500">Customer: Rajesh Transport</p>
      <p class="text-sm text-gray-500">Amount: ₹50,000</p>
      <p class="text-sm text-gray-500">Status: PENDING</p>
    </div>
    <div class="ml-4">
      <button class="bg-primary-500 hover:bg-primary-600 text-white font-medium py-2 px-4 rounded-md">Review Request</button>
    </div>
  </div>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-35 | API-REQ-04 | TC-Admin-01 |
| FR-83 | API-ADM-10 | TC-Admin-02 |