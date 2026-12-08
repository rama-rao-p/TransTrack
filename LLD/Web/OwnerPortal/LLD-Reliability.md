# LLD: Owner Portal - Reliability & Badges Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M19-Trust |
| Module Name | Trust & Safety |
| Portal | Owner Portal |
| Route | `/owner/trust` |
| Requirements | FR-151, FR-161 – FR-164, FR-168 |
| APIs | API-TRS-01, API-TRS-02 |
| Tables | T-reliability_scores, T-badges, T-sanctions |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 WS-OWN-15: Reliability & Badges

#### Layout
- **Header**: `flex items-center justify-between py-4`
- **Reliability Score**: `text-center mb-8`
- **Badge Grid**: `grid grid-cols-3 gap-2 md:grid-cols-5`
- **Table**: `responsive table`

#### Reliability Score Display
```html
<!-- Reliability Score -->
<div class="text-center mb-8">
  <div class="text-5xl font-bold text-primary-600">96</div>
  <div class="text-gray-500 text-sm mt-2">/ 100</div>
  <p class="text-sm text-gray-500 mt-2">Your reliability score based on request responses, on-time performance, and claims history</p>
</div>

<!-- Badge Grid -->
<div class="grid grid-cols-3 gap-2 md:grid-cols-5">
  <!-- Badge -->
  <div class="inline-flex items-center justify-center rounded-full bg-primary-100 text-primary-600 text-sm font-medium">
    <span class="material-symbols-outlined text-[12px]">verified_user</span>
    KYC Verified
  </div>
  <div class="inline-flex items-center justify-center rounded-full bg-primary-100 text-primary-600 text-sm font-medium">
    <span class="material-symbols-outlined text-[12px]">visibility</span>
    Docs Valid
  </div>
  <div class="inline-flex items-center justify-center rounded-full bg-primary-100 text-primary-600 text-sm font-medium">
    <span class="material-symbols-outlined text-[12px]">star</span>
    Top Rated
  </div>
</div>

<!-- Table: Performance Metrics -->
<div class="mt-8">
  <h2 class="text-lg font-medium text-gray-900 mb-4">Performance Metrics</h2>
  <div class="overflow-x-auto rounded-lg bg-white shadow-sm">
    <table class="w-full rounded-lg border border-gray-200">
      <thead class="bg-light-gray">
        <tr>
          <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Metric</th>
          <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Value</th>
          <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Status</th>
        </tr>
      </thead>
      <tbody class="bg-white divide-y divide-gray-200">
        <tr>
          <td class="px-4 py-3 text-sm font-medium text-gray-900">Request Response Rate</td>
          <td class="text-gray-500">92%</td>
          <td class="text-green-600">Good</td>
        </tr>
        <tr>
          <td class="px-4 py-3 text-sm font-medium text-gray-900">Expired Hold Rate</td>
          <td class="text-gray-500">8%</td>
          <td class="text-green-600">Good</td>
        </tr>
        <tr>
          <td class="px-4 py-3 text-sm font-medium text-gray-900">Cancel After Accept Rate</td>
          <td class="text-gray-500">5%</td>
          <td class="text-green-600">Good</td>
        </tr>
        <tr>
          <td class="px-4 py-3 text-sm font-medium text-gray-900">On-time Pickup</td>
          <td class="text-gray-500">95%</td>
          <td class="text-green-600">Good</td>
        </tr>
        <tr>
          <td class="px-4 py-3 text-sm font-medium text-gray-900">On-time Delivery</td>
          <td class="text-gray-500">93%</td>
          <td class="text-green-600">Good</td>
        </tr>
        <tr>
          <td class="px-4 py-3 text-sm font-medium text-gray-900">Claim Rate</td>
          <td class="text-gray-500">2%</td>
          <td class="text-green-600">Good</td>
        </tr>
        <tr>
          <td class="px-4 py-3 text-sm font-medium text-gray-900">Average Rating</td>
          <td class="text-gray-500">4.3 / 5</td>
          <td class="text-green-600">Good</td>
        </tr>
      </tbody>
    </table>
  </div>
</div>

<!-- Warning Banner (if score < 50) -->
<div class="mt-8 p-4 rounded-lg bg-warning-100 border-l-4 border-warning-500">
  <div class="flex items-start">
    <div class="flex-shrink-0 rounded-lg bg-warning-100 p-2.5">
      <svg class="h-5 w-5 text-warning-500" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M12 2l3.09 6.26L4.99 19.07l-5 4.89 8.33-5.01L12 2 2.99 19.01l-5 4.89 1.56-7.72L12 2z"></path></svg>
    </div>
    <div class="ml-3">
      <h3 class="font-medium text-warning-700">Your reliability score is below 50</h3>
      <p class="text-warning-600 mt-1">This may affect your visibility in search results. Improve your score by responding to requests promptly and avoiding cancellations.</p>
    </div>
  </div>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-151 | API-TRS-06 | TC-M19-07 to 09 |
| FR-161 | API-TRS-01 | TC-M19-01 |
| FR-162 | API-TRS-02 | TC-M19-02, 10 |
| FR-163 | API-TRS-02 | TC-M19-02 |
| FR-164 | - | TC-M19-11 to 13 |
| FR-168 | API-TRS-06 | TC-M19-07 to 09 |