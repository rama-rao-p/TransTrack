# LLD: Owner Portal - Settings Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Owner Settings |
| Module Name | Owner Settings |
| Portal | Owner Portal |
| Route | `/owner/settings` |
| Requirements | FR-118 |
| APIs | API-USR-02, API-PAY-09 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 WS-OWN-20: Owner Settings

#### Layout
- **Form Layout**: Two-column on desktop, single column on mobile
- **Toggle Switches**: Custom-styled switches
- **Form Groups**: Consistent spacing and validation

#### Auto-List Toggle
```html
<!-- Auto-List Toggle -->
<div class="grid grid-cols-2 gap-6 mb-6">
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-1">Auto-list return load</label>
    <div class="relative">
      <span class="absolute right-0 inset-y-0 flex items-center pointer-events-none">
        <svg class="w-5 h-5 text-gray-400" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M2 5l5 8 5-8"></path></svg>
      </span>
      <label for="auto-list-toggle" class="relative rounded-full bg-gray-200 p-2 cursor-pointer">
        <span class="absolute left-0 top-1/2 -translate-y-1/2 rounded-full bg-primary-500 w-5 h-5"></span>
        <input type="checkbox" id="auto-list-toggle" class="peer hidden">
      </label>
      <span class="text-sm text-gray-600">Enable auto-listing after delivery</span>
    </div>
  </div>
</div>
```

#### Home Base
```html
<!-- Home Base -->
<div class="grid grid-cols-2 gap-6 mb-6">
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-1">Home Base</label>
    <div class="relative">
      <button type="button" class="w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500 py-2.5 pr-9 pl-4" style="background-image: url('https://via.placeholder.com/150'); background-size: cover; background-position: center;">
      </button>
      <p class="text-xs text-gray-500 mt-1">Set home base location</p>
    </div>
  </div>
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-1">Default Pickup Radius</label>
    <select class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500">
      <option>10 km</option>
      <option selected>25 km</option>
      <option>50 km</option>
      <option>100 km</option>
    </select>
  </div>
</div>
```

#### Payout Frequency
```html
<!-- Payout Frequency -->
<div class="grid grid-cols-2 gap-6 mb-6">
  <div>
    <label class="block text-sm font-medium text-gray-700 mb-1">Payout Frequency</label>
    <select class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500">
      <option>Daily</option>
      <option>Weekly</option>
      <option selected>Monthly</option>
    </select>
  </div>
</div>
```

#### Resend Verification
```html
<!-- Resend Verification -->
<div class="mt-8 text-center">
  <p class="text-sm text-gray-500">Change your verification phone number?</p>
  <button class="text-primary-600 hover:text-primary-700 underline">Change phone number</button>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-118 | API-USR-02, API-PAY-09 | TC-Owner-20-01 to 03 |