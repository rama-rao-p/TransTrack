# LLD: Admin Portal - Content Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Content |
| Portal | Admin Portal |
| Route | `/admin/content` |
| Requirements | FR-78, LC-03, LC-11, LC-12, W10 |
| APIs | API-ADM-08 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Content Management

```html
<!-- Content Management -->
<div class="grid grid-cols-2 gap-6 mb-6">
  <!-- Policies -->
  <div>
    <h3 class="text-sm font-medium text-gray-500 mb-2">Policies</h3>
    <div class="grid grid-cols-2 gap-2">
      <div class="p-2 rounded bg-light-gray text-sm">
        <p class="text-xs text-gray-500">Terms & Conditions</p>
      </div>
      <div class="p-2 rounded bg-light-gray text-sm">
        <p class="text-xs text-gray-500">Privacy Policy</p>
      </div>
    </div>
    <div class="grid grid-cols-2 gap-2">
      <div class="p-2 rounded bg-light-gray text-sm">
        <p class="text-xs text-gray-500">Refund Policy</p>
      </div>
      <div class="p-2 rounded bg-light-gray text-sm">
        <p class="text-xs text-gray-500">Restricted Goods Policy</p>
      </div>
    </div>
  </div>

  <!-- Notifications -->
  <div>
    <h3 class="text-sm font-medium text-gray-500 mb-2">Notifications</h3>
    <div class="grid grid-cols-2 gap-2">
      <div class="p-2 rounded bg-light-gray text-sm">
        <p class="text-xs text-gray-500">N-01: New request</p>
      </div>
      <div class="p-2 rounded bg-light-gray text-sm">
        <p class="text-xs text-gray-500">N-02: Request accepted</p>
      </div>
    </div>
  </div>
</div>

<!-- Grievance Officer -->
<div class="mt-6 p-4 rounded-lg bg-light-gray">
  <h3 class="text-sm font-medium text-gray-500 mb-2">Grievance Officer</h3>
  <p class="text-sm text-gray-500">Contact: grievance@transport.gov.in</p>
  <p class="text-sm text-gray-400">Response SLA: 48 hours</p>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-78 | API-ADM-08 | TC-Content-01 |
| LC-03 | - | TC-Content-01 |
| LC-11 | - | TC-Content-01 |
| LC-12 | - | TC-Content-01 |