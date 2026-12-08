# LLD: Owner Portal - Trips Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Trips |
| Portal | Owner Portal |
| Route | `/owner/trips/:tripId` |
| Requirements | FR-33, FR-33, FR-34, FR-35, FR-48, FR-111, FR-128, FR-148, FR-181, FR-185 |
| APIs | API-TRP-01 … API-TRP-26 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Trip Detail

```html
<!-- Trip Detail -->
<div class="p-6 rounded-lg bg-white shadow-sm mb-6">
  <div class="flex items-start gap-4">
    <!-- Trip Info -->
    <div class="flex-1">
      <h2 class="text-lg font-medium text-gray-900">Trip #102</h2>
      <p class="text-sm text-gray-500">Shipment: #SHIP-001</p>
      <p class="text-sm text-gray-500">Customer: Rajesh Transport</p>
      <p class="text-sm text-gray-500">Vehicle: TS09 AB 1234</p>
      <p class="text-sm text-gray-500">Driver: John Doe</p>
    </div>
    
    <!-- Status -->
    <div class="ml-6 flex items-baseline">
      <span class="px-2 py-1 rounded-full text-xs font-medium bg-primary-100 text-primary-600">IN PROGRESS</span>
    </div>
  </div>
  
  <!-- Timeline -->
  <div class="mt-6">
    <h3 class="text-sm font-medium text-gray-500 mb-4">Timeline</h3>
    <div class="space-y-2">
      <div class="flex items-baseline">
        <div class="w-2 h-6 rounded-full bg-primary-500"></div>
        <div>
          <p class="font-medium text-gray-900">Booked</p>
          <p class="text-xs text-gray-500">2026-12-07</p>
        </div>
      </div>
      <div class="flex items-baseline">
        <div class="w-2 h-6 rounded-full bg-primary-500"></div>
        <div>
          <p class="font-medium text-gray-900">Driver Assigned</p>
          <p class="text-xs text-gray-500">2026-12-07</p>
        </div>
      </div>
      <div class="flex items-baseline">
        <div class="w-2 h-6 rounded-full bg-success-500"></div>
        <div>
          <p class="font-medium text-gray-900">In Progress</p>
          <p class="text-xs text-gray-500">2026-12-07</p>
        </div>
      </div>
      <div class="flex items-baseline">
        <div class="w-2 h-6 rounded-full bg-success-500"></div>
        <div>
          <p class="font-medium text-gray-900">Delivered</p>
          <p class="text-xs text-gray-500">2026-12-08</p>
        </div>
      </div>
    </div>
  </div>
  
  <!-- Actions -->
  <div class="mt-6">
    <div class="flex gap-2">
      <button class="bg-primary-500 hover:bg-primary-600 text-white font-medium py-2 px-4 rounded-md">Assign Driver</button>
      <button class="bg-yellow-500 hover:bg-yellow-600 text-white font-medium py-2 px-4 rounded-md">Transshipment</button>
      <button class="bg-red-500 hover:bg-red-600 text-white font-medium py-2 px-4 rounded-md">Cancel Trip</button>
    </div>
  </div>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-33 | API-TRP-03 | TC-Trips-01 |
| FR-34 | API-TRP-04 | TC-Trips-02 |
| FR-35 | API-TRP-26 | TC-Trips-03 |
| FR-48 | Timeline display | TC-Trips-04 |
| FR-111 | - | TC-Trips-05 |
| FR-128 | API-REQ-04 | TC-Trips-05 |
| FR-148 | - | TC-Trips-05 |
| FR-181 | - | TC-Trips-05 |
| FR-185 | - | TC-Trips-05 |