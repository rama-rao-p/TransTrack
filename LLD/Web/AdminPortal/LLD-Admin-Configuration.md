# LLD: Admin Portal - Configuration Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Configuration |
| Portal | Admin Portal |
| Route | `/admin/config` |
| Requirements | FR-143, FR-81, W4 |
| APIs | API-ADM-03 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 System Configuration

```html
<!-- System Configuration -->
<div class="grid grid-cols-2 gap-6 mb-6">
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-1">Hold Duration</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="text" placeholder="30 min">
  </div>
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-1">Hold Reminders</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="text" placeholder="+15 min, +25 min">
  </div>
</div>

<!-- Pricing Rules -->
<div class="grid grid-cols-2 gap-6 mb-6">
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-1">Surge Limit</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="number" placeholder="1.5">
  </div>
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-1">Min Price</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="number" placeholder="50">
  </div>
</div>

<!-- Hold Configuration -->
<div class="grid grid-cols-2 gap-6 mb-6">
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-1">Hold Duration</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="text" placeholder="30 min">
  </div>
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-1">Hold Reminders</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="text" placeholder="+15 min, +25 min">
  </div>
</div>

<!-- Hold Expiry -->
<div class="grid grid-cols-2 gap-6 mb-6">
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-1">Hold Expiry</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="text" placeholder="30 min">
  </div>
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-1">Hold Reminders</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="text" placeholder="+15 min, +25 min">
  </div>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-143 | API-ADM-03 | TC-Config-01 |
| FR-81 | API-ADM-03 | TC-Config-01 to 03 |
| W4 | - | TC-Config-01 to 03 |