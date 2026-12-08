# LLD: Owner Portal - Earnings Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Earnings |
| Portal | Owner Portal |
| Route | `/owner/earnings` |
| Requirements | FR-71, FR-159, FR-160, FR-221 |
| APIs | API-PAY-04, API-PAY-05, API-PAY-08, API-MON-05 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Earnings Section

```html
<!-- Earnings Card -->
<div class="p-6 rounded-lg bg-white shadow-sm mb-4">
  <h3 class="text-lg font-medium text-gray-900 mb-4">Today's Earnings</h3>
  <div class="grid grid-cols-3 gap-4">
    <div class="p-3 rounded-lg bg-primary-100">
      <p class="font-medium text-primary-600">Freight</p>
      <p class="text-2xl font-bold">₹35,000</p>
    </div>
    <div class="p-3 bg-primary-50">
      <p class="font-medium text-primary-600">Commission</p>
      <p class="text-xl font-bold">₹7,000</p>
    </div>
    <div class="p-3 bg-gray-50">
      <p class="font-medium text-gray-700">Expenses</p>
      <p class="text-gray-500">₹5,000</p>
    </div>
  </div>
  <p class="font-medium text-lg text-gray-900 mt-2">Net Profit: ₹23,000</p>
</div>

<!-- Escrow Table -->
<table class="w-full rounded-lg bg-white shadow-sm">
  <thead class="bg-light-gray">
    <tr>
      <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Shipment</th>
      <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Total</th>
      <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Held</th>
      <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Released</th>
      <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Status</th>
    </thead>
    <tbody>
      <tr class="border-b">
        <td class="px-4 py-3">Shipment #101</td>
        <td>₹50,000</td>
        <td>₹10,000</td>
        <td>₹40,000</td>
        <td><span class="px-2 py-1 rounded bg-primary-100 text-primary-600 text-xs font-medium">HELD</span></td>
      </tr>
      <tr class="border-b">
        <td class="px-4 py-3">Shipment #102</td>
        <td>₹45,000</td>
        <td>₹0</td>
        <td>₹45,000</td>
        <td><span class="px-2 py-1 rounded bg-success-100 text-success-600 text-xs font-medium">RELEASED</span></td>
      </tr>
    </tbody>
  </table>
</div>

<!-- Payouts -->
<div class="mt-6">
  <h3 class="text-lg font-medium text-gray-900 mb-3">Payout History</h3>
  <div class="grid grid-cols-2 gap-4">
    <div>
      <p class="text-sm text-gray-500">This month</p>
      <p class="font-medium">₹1,20,000</p>
    </div>
    <div>
      <p class="text-sm text-gray-500">Last month</p>
      <p class="font-medium">₹1,15,000</p>
    </div>
  </div>
</div>

<!-- Bank Account -->
<div class="mt-6 p-4 rounded-lg bg-white shadow-sm">
  <h3 class="text-sm font-medium text-gray-500 mb-3">Payout Bank Account</h3>
  <div class="grid grid-cols-2 gap-4">
    <div>
      <label class="block text-sm font-medium text-gray-500 mb-1">Account Number</label>
      <input class="w-full p-2 rounded-md border-gray-300 focus:border-primary-500 focus:ring-primary-500" type="text" placeholder="**** **** **** 1234">
    </div>
    <div>
      <label class="block text-sm font-medium text-gray-500 mb-1">IFSC Code</label>
      <input class="w-full p-2 rounded-md border-gray-300 focus:border-primary-500 focus:ring-primary-500" type="text" placeholder="SBIN0001234">
    </div>
  </div>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-71 | API-PAY-04, API-PAY-08 | TC-Earn-01 to 03 |
| FR-159 | API-PAY-05 | TC-Earn-04 |
| FR-160 | API-PAY-04 | TC-Earn-05 |
| FR-221 | API-MON-05 | TC-Earn-05 |