# LLD: Owner Portal - Fleet Map Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | FleetMap |
| Portal | Owner Portal |
| Route | `/owner/fleet-map` |
| Requirements | FR-53 |
| APIs | API-TRK-04, WS `/topic/fleet/{ownerId}` |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Fleet Map

```html
<!-- Fleet Map -->
<div class="flex flex-col h-[500px">
  <!-- Map Canvas -->
  <div class="h-[400px] rounded-lg bg-white shadow-sm">
    <!-- Map would be rendered here with Google Maps JS API -->
    <div class="h-full">
      <!-- Fleet markers would be rendered here -->
      <div class="absolute inset-0">
        <!-- Marker example -->
        <div class="absolute -top-2 -right-2 w-6 h-6 rounded-full bg-primary-500 flex items-center justify-center text-xs font-bold text-white">3</div>
      </div>
    </div>
  </div>
  
  <!-- Fleet List -->
  <div class="p-4 border-t border-light-outline-variant">
    <h3 class="font-medium text-gray-900 mb-2">Fleet (3 active)</h3>
    <div class="grid grid-cols-2 gap-2">
      <div class="flex items-center gap-2">
        <span class="px-2 py-1 rounded bg-primary-100 text-primary-600 text-xs font-medium">ACTIVE</span>
        <span>TS09 AB 1234</span>
      </div>
      <div class="flex items-center gap-2">
        <span class="px-2 py-1 rounded bg-warning-100 text-warning-600 text-xs font-medium">PENDING</span>
        <span>TS10 CD 5678</span>
      </div>
    </div>
  </div>
</div>

<!-- Fleet Controls -->
<div class="mt-4 flex items-center justify-between">
  <span class="text-sm text-gray-500">Live fleet map</span>
  <select class="bg-gray-100 rounded-md px-3 py-1 text-sm">
    <option>All Vehicles</option>
    <option>Active</option>
    <option>Pending</option>
  </select>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-53 | API-TRK-04 | TC-Fleet-01 |