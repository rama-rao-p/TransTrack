# LLD: Owner Portal - Demand Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Demand |
| Portal | Owner Portal |
| Route | `/owner/demand` |
| Requirements | FR-173, FR-175 |
| APIs | API-PRC-03, API-PRC-05 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Demand & Price Alerts

```html
<!-- Demand Heatmap -->
<div class="grid grid-cols-2 gap-4 mb-4">
  <div class="p-4 rounded-lg bg-white shadow-sm">
    <h3 class="font-medium text-gray-500 mb-2">24h Heatmap</div>
    <!-- Heatmap visual would go here -->
    <div class="grid grid-cols-3 gap-2">
      <div class="p-2 rounded bg-primary-100 text-center">
        <span class="text-xs font-bold text-primary-600">42</span>
        <span class="text-xs text-gray-500">loads</span>
      </div>
      <div class="p-2 rounded bg-primary-100 text-center">
        <span class="text-xs font-bold text-primary-600">38</span>
        <span class="text-xs text-gray-500">loads</span>
      </div>
      <div class="p-2 rounded bg-primary-100 text-center">
        <span class="text-xs font-bold text-primary-600">24</span>
        <span class="text-xs text-gray-500">loads</span>
      </div>
    </div>
  </div>
  <div>
    <div class="text-sm text-gray-500 mb-2">Price Alerts</div>
    <div class="space-y-2">
      <div class="p-2 rounded bg-primary-100">
        <p class="font-medium text-gray-900">Mumbai → Pune route</p>
        <p class="text-xs text-gray-500">Trigger at ₹45,000</p>
      </div>
      <div class="p-2 rounded bg-primary-100">
        <p class="font-medium text-gray-900">Chennai → Bangalore route</p>
        <p class="text-xs text-gray-500">Trigger at ₹38,000</p>
      </div>
    </div>
  </div>
</div>

<!-- Price Alert Management -->
<div class="mt-6">
  <h3 class="text-lg font-medium text-gray-900 mb-3">Manage Price Alerts</div>
  <div class="grid grid-cols-2 gap-3">
    <div class="p-3 rounded bg-primary-100">
      <p class="text-xs text-gray-500">Mumbai → Pune</p>
      <p class="font-medium text-primary-600">₹45,000</p>
    </div>
    <div class="p-3 rounded bg-gray-100">
      <p class="text-xs text-gray-500">Chennai → Bangalore</p>
      <p class="text-xs text-gray-500">₹38,000</p>
    </div>
  </div>
  <button class="mt-3 w-full bg-primary-500 hover:bg-primary-700 text-white font-medium py-2 px-4 rounded-md">Add Alert</button>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-173 | API-PRC-03 | TC-Demand-01 |
| FR-175 | API-PRC-05 | TC-Demand-02 |