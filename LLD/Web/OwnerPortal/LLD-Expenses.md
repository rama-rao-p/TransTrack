# LLD: Owner Portal - Expenses Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Expenses |
| Portal | Owner Portal |
| Route | `/owner/expenses` |
| Requirements | FR-201 – FR-207 |
| APIs | API-EXP-01 … API-EXP-06 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Expenses Form

```html
<!-- Expense Form -->
<div class="grid grid-cols-2 gap-6 mb-6">
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-2">Category</label>
    <select class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500">
      <option>Fuel</option>
      <option>Toll</option>
      <option>Loading/Unloading</option>
      <option>Loading/Unloading</option>
      <option>Parking</option>
      <option>Repairs</option>
      <option>Food/Allowance</option>
      <option>Police/RTO Fines</option>
    </select>
  </div>
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-2">Amount (₹)</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="number" placeholder="Enter amount">
  </div>
</div>

<div>
  <label class="block text-sm font-medium text-gray-700 mb-2">Receipt</label>
  <div class="mt-1 flex">
    <input class="flex-1 rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="text" placeholder="Receipt number">
    <button class="ml-2 rounded-md bg-primary-600 px-3 py-2 text-sm font-medium text-white">Upload Receipt</button>
  </div>
</div>

<div>
  <label class="block text-sm font-medium text-gray-700 mb-2">Vehicle</label>
  <select class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500">
    <option>Select vehicle</option>
    <option>TS09 AB 1234</option>
  </select>
</div>
```

#### Submit Button
```html
<button class="w-full bg-primary-600 hover:bg-primary-700 text-white font-medium py-2 px-4 rounded-md">
  Submit Expense
</button>
```

### 2. Driver Advances

```html
<!-- Advance Form -->
<div class="grid grid-cols-2 gap-6 mb-6">
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-2">Advance Amount (₹)</label>
    <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="number" placeholder="Enter amount">
  </div>
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-2">Mode</label>
    <select class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500">
      <option>Cash</option>
      <option>UPI</option>
    </select>
  </div>
</div>

<div>
  <label class="block text-sm font-medium text-gray-700 mb-2">Advance Details</label>
  <div class="mt-1 flex">
    <div class="flex-1">
      <input class="rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500 p-2" type="text" placeholder="Advance details">
    </div>
  </div>
</div>

<div class="flex items-end">
  <button class="w-full bg-primary-600 hover:bg-primary-700 text-white font-medium py-2 px-4 rounded-md">Submit Advance</button>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-201 | API-EXP-01 | TC-Exp-01 to 03 |
| FR-202 | API-EXP-05 | JOB-17 |
| FR-203 | API-EXP-02 | TC-Exp-04 to 05 |
| FR-204 | API-EXP-03 | TC-Exp-06 to 07 |
| FR-205 | API-EXP-03 | TC-Exp-08 |
| FR-206 | API-EXP-06 | TC-Exp-09 to 10 |
| FR-207 | API-EXP-04 | TC-Exp-09 to 10 |