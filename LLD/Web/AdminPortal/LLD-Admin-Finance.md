# LLD: Admin Portal - Finance Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Finance |
| Portal | Admin Portal |
| Route | `/admin/finance` |
| Requirements | FR-69, FR-211 |
| APIs | API-BIZ-04, API-PAY-01 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Credit Billing

```html
<!-- Credit Billing -->
<div class="p-6 rounded-lg bg-white shadow-sm mb-4">
  <h3 class="text-lg font-medium text-gray-900 mb-4">Credit Billing</h3>
  <div class="grid grid-cols-2 gap-4 mb-4">
    <div>
      <p class="text-sm text-gray-500">Credit Limit</p>
      <p class="font-medium text-primary-600">₹5,00,000</p>
    </div>
    <div>
      <p class="text-sm text-gray-500">Used</p>
      <p class="font-medium">₹3,20,000</p>
    </div>
    <div>
      <p class="text-sm text-gray-500">Available</p>
      <p class="font-medium text-primary-600">₹1,80,000</p>
    </div>
  </div>
  <div class="grid grid-cols-2 gap-2">
    <div class="p-2 rounded bg-light-gray">
      <p class="text-xs text-gray-500">This month</p>
      <p class="font-medium">₹85,000</p>
    </div>
    <div class="p-2 rounded bg-light-gray">
      <p class="text-xs text-gray-500">Last month</p>
      <p class="font-medium">₹78,000</p>
    </div>
  </div>
</div>

<!-- Monthly Statements -->
<div class="mt-6">
  <h3 class="text-lg font-medium text-gray-900 mb-3">Monthly Statements</h3>
  <div class="grid grid-cols-2 gap-3">
    <div class="p-3 rounded bg-light-gray">
      <p class="text-sm text-gray-500">Jan 2024</p>
      <p class="font-medium">₹1,20,000</p>
      <p class="text-xs text-gray-400">Due: Jan 15</p>
    </div>
    <div class="p-3 rounded bg-light-gray">
      <p class="text-sm text-gray-500">Feb 2024</p>
      <p class="font-medium">₹1,15,000</p>
      <p class="text-xs text-gray-400">Due: Feb 15</p>
    </div>
  </div>
</div>
```

### 2. Payouts Section

```html
<!-- Payouts -->
<div class="mt-6">
  <h3 class="text-lg font-medium text-gray-900 mb-3">Payouts</h3>
  <div class="grid grid-cols-2 gap-3">
    <div class="p-3 rounded bg-light-gray">
      <p class="text-sm text-gray-500">This month</p>
      <p class="font-medium">₹1,20,000</p>
    </div>
    <div class="p-3 rounded bg-light-gray">
      <p class="text-sm text-gray-500">Last month</p>
      <p class="font-medium">₹1,15,000</p>
    </div>
  </div>
  <button class="mt-3 w-full bg-primary-500 hover:bg-primary-700 text-white font-medium py-2 px-4 rounded-md">Process Payouts</button>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-69 | API-BIZ-04 | TC-Fin-01 to 03 |
| FR-211 | - | TC-Fin-02 |