# LLD: Owner Portal - Claims & Disputes Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M16-Claims |
| Module Name | Claims & Disputes |
| Portal | Owner Portal |
| Route | `/owner/claims` |
| Requirements | FR-152, FR-195 |
| APIs | API-CLM-02, API-CNL-03 |
| Tables | T-claims, T-claim_evidence |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 WS-OWN-18: Claims & Disputes

#### Layout
- **Header**: `flex items-center justify-between py-4`
- **Claims Table**: `responsive table with status badges`
- **Claim Form**: `form with evidence upload`
- **Dispute Section**: `dispute form with reason selection`

#### Claims Table
```html
<!-- Claims Table -->
<div class="overflow-x-auto rounded-lg bg-white shadow-sm">
  <table class="w-full rounded-lg border border-gray-200">
    <thead class="bg-light-gray">
      <tr>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Claim</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Shipment</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Status</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Amount</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Actions</th>
      </tr>
    </thead>
    <tbody class="divide-y divide-gray-200">
      <tr class="bg-white border-b">
        <td class="px-4 py-3">
          <div class="flex items-start">
            <div class="w-10 h-10 rounded-lg bg-primary-100 flex items-center justify-center shrink-0">
              <svg class="h-5 w-5 text-primary-600" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M12 2l3.09 6.26L4.99 19.07l-5 4.89 8.33-5.01L12 2 2.99 19.01l-5 4.89 1.56-7.72L12 2z"></path></svg>
            </div>
            <div class="ml-3">
              <p class="font-medium text-gray-900 truncate">Partial delivery - short delivery 500kg</p>
              <p class="font-small text-gray-500 truncate">2026-12-07</p>
            </div>
          </div>
        </td>
        <td class="px-4 py-3 font-medium text-gray-900">Shipment #102</td>
        <td class="px-4 py-3">
          <span class="px-2 py-1 rounded-full text-xs font-medium bg-primary-100 text-primary-600">OPEN</span>
        </td>
        <td class="px-4 py-3 font-medium text-gray-900">₹25,000</td>
        <td class="px-4 py-3">
          <div class="flex items-center gap-1.5">
            <button class="text-primary-600 hover:text-primary-900 text-sm mr-2">View</button>
            <button class="text-warning-600 hover:text-warning-900 text-sm">Raise Dispute</button>
          </div>
        </td>
      </tr>
    </tbody>
  </table>
</div>
```

#### Claim Form
```html
<!-- Claim Form -->
<div class="mt-8">
  <h2 class="text-2xl font-bold text-gray-900 mb-4">Raise Claim</h2>
  
  <form class="grid grid-cols-1 sm:grid-cols-2 gap-6">
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Claim Type</label>
      <select class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500">
        <option>Damaged</option>
        <option>Short</option>
        <option>Missing</option>
        <option>Delayed</option>
      </select>
    </div>
    
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Claim Amount (₹)</label>
      <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="number" placeholder="Enter claim amount">
    </div>
    
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Description</label>
      <textarea class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500 resize-hg" rows="3" placeholder="Describe the issue..."></textarea>
    </div>
    
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Evidence</label>
      <div class="grid grid-cols-2 gap-3">
        <div>
          <label class="block text-sm font-medium text-gray-700 mb-2">Photos</label>
          <div class="mt-1 flex flex-col items-start">
            <button class="file-input-select bg-gray-100 rounded-md p-3 text-sm text-gray-500 hover:bg-gray-200">Add Photos</button>
          </div>
        </div>
        <div>
          <label class="block text-sm font-medium text-gray-700 mb-2">Documents</label>
          <div class="mt-1 flex flex-col items-start">
            <button class="file-input-select bg-gray-100 rounded-md p-3 text-sm text-gray-500 hover:bg-gray-200">Add Documents</button>
          </div>
        </div>
      </div>
    </div>
    
    <div class="mt-6">
      <button class="bg-primary-600 hover:bg-primary-700 text-white font-medium py-2 px-4 rounded-md">Submit Claim</button>
      <button class="ml-4 bg-gray-200 hover:bg-gray-300 text-gray-700 font-medium py-2 px-4 rounded-md">Cancel</button>
    </div>
  </form>
</div>
```

#### Dispute Section
```html
<div class="mt-8">
  <h2 class="text-2xl font-bold text-gray-900 mb-4">Dispute Claim</h2>
  
  <form class="grid grid-cols-1 sm:grid-cols-2 gap-6">
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Dispute Reason</label>
      <select class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500">
        <option>Insufficient evidence</option>
        <option>Acceptable quality</option>
        <option>Partial delivery was intentional</option>
        <option>Other</option>
      </select>
    </div>
    
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Supporting Documentation</label>
      <div class="mt-1">
        <button class="file-input-select bg-gray-100 rounded-md p-3 text-sm text-gray-500 hover:bg-gray-200">Add Evidence</button>
      </div>
    </div>
    
    <div>
      <label class="block text-sm font-medium text-gray-700 mb-2">Dispute Description</label>
      <textarea class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500 resize-hg" rows="3" placeholder="Explain why you're disputing this claim..."></textarea>
    </div>
  </form>
  
  <div class="mt-6">
    <button class="bg-primary-600 hover:bg-primary-700 text-white font-medium py-2 px-4 rounded-md">Submit Dispute</button>
    <button class="ml-4 bg-gray-200 hover:bg-gray-300 text-gray-700 font-medium py-2 px-4 rounded-md">Cancel</button>
  </div>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-152 | API-CNL-03 | TC-M19-07 |
| FR-195 | API-CLM-02, API-CLM-03 | TC-M19-08 to 10 |