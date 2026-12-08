# LLD: Admin Portal - Trust & Moderation Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Trust & Moderation |
| Portal | Admin Portal |
| Route | `/admin/fraud` |
| Requirements | FR-165, FR-168, W6 |
| APIs | API-TRS-05, API-TRS-06 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Fraud Alerts

```html
<!-- Fraud Alerts -->
<div class="p-6 rounded-lg bg-white shadow-sm mb-4">
  <h2 class="text-lg font-medium text-gray-900 mb-2">Fraud Alerts</h2>
  <div class="overflow-x-auto">
    <table class="w-full text-left text-sm text-gray-400">
      <thead class="bg-light-gray">
        <tr>
          <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Alert</th>
          <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Rule</th>
          <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Status</th>
          <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Actions</th>
        </tr>
      </thead>
    <tbody class="divide-y divide-gray-200">
      <tr class="bg-white border-b">
        <td class="px-4 py-3">
          <div class="flex items-start">
            <div class="w-4 h-4 rounded-md bg-error-100 flex items-center justify-center text-xs font-medium mr-2">!</span>
            <div>
              <p class="font-medium text-gray-900">Duplicate account detected</p>
              <p class="text-xs text-gray-400">Same phone number on 3 accounts</p>
            </div>
          </div>
        </td>
        <td class="px-4 py-3">Rule CP-5</td>
        <td><span class="px-2 py-1 rounded bg-error-100 text-error-300 text-xs font-medium">OPEN</span></td>
        <td class="px-4 py-3">
          <div class="flex items-center gap-1.5">
            <button class="text-primary-500 hover:text-primary-600 text-sm mr-2">Investigate</button>
            <button class="text-warning-500 hover:text-warning-400 text-sm">Mark False Positive</button>
          </div>
        </td>
      </tr>
    </tbody>
  </table>
</div>
```

### 2. Sanctions

```html
<!-- Sanctions -->
<div class="mt-6">
  <h3 class="text-lg font-medium text-gray-900 mb-2">Sanctions</h3>
  <div class="grid grid-cols-2 gap-3 mb-4">
    <div class="p-3 rounded bg-light-gray">
      <p class="text-sm text-gray-500">Warning</p>
      <p class="font-medium">Rikesh Transport</p>
    </div>
    <div class="p-3 rounded bg-light-gray">
      <p class="text-sm text-gray-500">Suspended</p>
      <p class="font-medium">Rajesh Transport</p>
    </div>
  </div>
  <div class="mt-3">
    <button class="w-full bg-primary-500 hover:bg-primary-700 text-white font-medium py-2 px-4 rounded-md">Issue Sanction</button>
  </div>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-165 | API-TRS-05 | TC-Trust-01 to 03 |
| FR-168 | API-TRS-06 | TC-Trust-02 to 03 |