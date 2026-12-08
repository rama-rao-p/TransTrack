# LLD: Admin Portal - Control Tower Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Control Tower |
| Portal | Admin Portal |
| Route | `/admin/control-tower` |
| Requirements | FR-82, FR-180 |
| APIs | API-ADM-02, API-TRK-04, WS `/topic/admin/control-tower` |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Control Tower Snapshot

```html
<!-- Control Tower Snapshot -->
<div class="p-6 rounded-lg bg-white shadow-sm mb-4">
  <h2 class="text-lg font-medium text-gray-900 mb-4">Live Trip Overview</h2>
  <div class="flex flex-col lg:flex-row gap-4">
    <!-- Left Panel: Active Trips -->
    <div class="lg:col-span-2 space-y-4">
      <h3 class="text-lg font-medium text-gray-500 mb-2">Active Trips</h3>
      <div class="space-y-2">
        <div class="flex items-center gap-2">
          <div class="w-6 h-6 rounded-full bg-primary-100 flex items-center justify-center text-xs font-medium">ACT</span>
          <span class="text-sm text-gray-500">TRP-9402</span>
        </div>
        <div class="flex-1 flex items-center gap-2">
          <span class="text-sm text-gray-400">In Transit</span>
          <span class="text-sm text-primary-500">245 km</span>
        </div>
      </div>
      <!-- More trips -->
    </div>
    
    <!-- Right Panel: Alerts -->
    <div class="lg:col-span-2 space-y-4">
      <h3 class="text-lg font-medium text-gray-500 mb-2">Alert Panel</h3>
      <div class="space-y-2">
        <div class="flex items-center gap-2 px-2 px-2 rounded-lg bg-warning-100 text-warning-500">
          <span class="w-3 h-3 rounded-full bg-warning-400"></span>
          <span class="text-xs font-medium text-warning-500">SOS Alert</span>
        </div>
        <div class="flex items-center gap-2">
          <span class="w-2 h-2 rounded-full bg-green-400"></span>
          <span class="text-xs text-green-500">In Transit</span>
        </div>
        <div class="flex items-center gap-2">
          <span class="w-2 h-2 rounded-full bg-red-400"></span>
          <span class="text-xs text-red-400">SOS</span>
        </div>
      </div>
    </div>
  </div>
</div>

<!-- Alert Priorities -->
<div class="grid grid-cols-2 gap-3 mb-4">
  <div class="p-3 rounded bg-warning-100 text-warning-400 text-xs font-medium">SOS</div>
  <div class="p-3 rounded bg-warning-100 text-warning-400 text-xs font-medium">Delay</div>
  <div class="p-3 rounded bg-warning-100 text-warning-400 text-xs font-medium">Delay</div>
  <div class="p-3 rounded bg-light-blue-100 text-blue-400 text-xs font-medium">Delay</div>
  <div class="p-3 rounded bg-light-blue-100 text-blue-400 text-xs font-medium">GPS Lost</div>
</div>

<!-- Control Tower Priority Table -->
<div class="overflow-x-auto rounded-lg bg-white shadow-sm">
  <table class="w-full text-sm text-left text-gray-400">
    <thead class="bg-light-gray">
      <tr>
        <th class="px-4 py-3 text-left text-xs font-medium text-gray-500">Priority</th>
        <th class="px-4 py-3 text-left text-xs font-medium text-gray-400">Trip</th>
        <th class="px-4 py-3 text-center text-xs font-medium text-gray-400">Action</th>
      </thead>
      <tbody>
        <tr class="hover:bg-gray-50">
          <td class="px-4 py-2">
            <span class="flex items-center gap-2">
              <span class="w-3 h-3 rounded-full bg-red-400"></span>
              SOS
            </span>
          </td>
          <td class="px-4 py-3">TRP-9418</td>
          <td class="text-right">
            <button class="text-blue-500 hover:text-blue-600 text-xs font-medium">Intervene</button>
          </td>
        </tr>
        <tr class="hover:bg-gray-50">
          <td class="px-4 py-2">
            <span class="flex items-center gap-2">
              <span class="w-3 h-3 rounded-full bg-yellow-300"></span>
              Delay
            </span>
          </td>
          <td class="px-4 py-3">TRP-9384</td>
          <td class="text-right">
            <button class="text-blue-500 hover:text-blue-600 text-xs font-medium">Inspect</button>
          </td>
        </tr>
      </tbody>
    </table>
  </div>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-82 | API-ADM-02, API-TRK-04 | TC-ADM-03 |
| FR-180 | - | TC-ADM-03 |