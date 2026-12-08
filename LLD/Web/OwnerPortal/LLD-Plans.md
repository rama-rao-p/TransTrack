# LLD: Owner Portal - Plans & Referral Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | M22-Monetization |
| Module Name | Monetization |
| Portal | Owner Portal |
| Route | `/owner/plans` |
| Requirements | FR-217 – FR-221 |
| APIs | API-MON-01, API-MON-03 |
| Tables | T-plans, T-subscriptions, T-referrals, T-loyalty_points, T-platform_invoices |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 WS-OWN-19: Plans & Referral

#### Layout
- **Header**: `flex items-center justify-between py-4`
- **Plans Grid**: `grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6`
- **Referral Section**: `mt-8 p-6 rounded-lg border-l-4 border-primary-500`

#### Plans Grid
```html
<!-- Plans Grid -->
<div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-6">
  <!-- Plan Card -->
  <div class="group rounded-lg bg-white p-6 shadow-sm border border-gray-200 transition-all hover:border-primary-500">
    <div class="flex items-start gap-3">
      <div class="w-10 h-10 rounded-lg bg-primary-100 flex items-center justify-center group-hover:bg-primary-200 transition-colors">
        <svg class="h-5 w-5 text-primary-600" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M12 2l3.09 6.26L4.99 19.07l-5 4.89 8.33-5.01L12 2 2.99 19.01l-5 4.89 1.56-7.72L12 2z"></path></svg>
      </div>
      <div>
        <p class="font-medium text-gray-900 group-hover:text-primary-600">Free Plan</p>
        <p class="text-sm text-gray-500">Limited listings</p>
      </div>
    </div>
    <div class="space-y-3">
      <p class="text-xs text-gray-500">Price: Free</p>
      <p class="text-xs text-gray-500">Listing limit: 5</p>
      <p class="text-xs text-gray-500">Commission: 8%</p>
      <p class="text-xs text-gray-500">Featured: No</p>
    </div>
    <footer class="pt-3 border-t border-gray-200">
      <button class="w-full text-sm font-medium text-primary-600 group-hover:text-primary-700">Subscribe</button>
    </footer>
  </div>

  <!-- Second Plan Card -->
  <div class="group rounded-lg bg-white p-6 shadow-sm border border-gray-200 transition-all hover:border-primary-500">
    <div class="flex items-start gap-3">
      <div class="w-10 h-10 rounded-lg bg-primary-100 flex items-center justify-center group-hover:bg-primary-200 transition-colors">
        <svg class="h-5 w-5 text-primary-600" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M12 2l3.09 6.26L4.99 19.07l-5 4.89 8.33-5.01L12 2 2.99 19.01l-5 4.89 1.56-7.72L12 2z"></path></svg>
      </div>
      <div>
        <p class="font-medium text-gray-900 group-hover:text-primary-600">Silver Plan</p>
        <p class="text-sm text-gray-500">Essential features</p>
      </div>
    </div>
    <div class="space-y-3">
      <p class="text-xs text-gray-500">Price: ₹500/month</p>
      <p class="text-xs text-gray-500">Listing limit: 20</p>
      <p class="text-xs text-gray-500">Commission: 5%</p>
      <p class="text-xs text-gray-500">Featured: 5 listings/month</p>
    </div>
    <footer class="pt-3 border-t border-gray-200">
      <button class="w-full text-sm font-medium text-primary-600 group-hover:text-primary-700">Subscribe</button>
    </footer>
  </div>

  <!-- Third Plan Card -->
  <div class="group rounded-lg bg-white p-6 shadow-sm border border-gray-200 transition-all hover:border-primary-500">
    <div class="flex items-start gap-3">
      <div class="w-10 h-10 rounded-lg bg-primary-100 flex items-center justify-center group-hover:bg-primary-200 transition-colors">
        <svg class="h-5 w-5 text-primary-600" fill="none" stroke="currentColor" stroke-width="2" aria-hidden="true"><path d="M12 2l3.09 6.26L4.99 19.07l-5 4.89 8.33-5.01L12 2 2.99 19.01l-5 4.89 1.56-7.72L12 2z"></path></svg>
      </div>
      <div>
        <p class="font-medium text-gray-900 group-hover:text-primary-600">Gold Plan</p>
        <p class="text-sm text-gray-500">Complete suite</p>
      </div>
    </div>
    <div class="space-y-3">
      <p class="text-xs text-gray-500">Price: ₹1500/month</p>
      <p class="text-xs text-gray-500">Listing limit: 100</p>
      <p class="text-xs text-gray-500">Commission: 3%</p>
      <p class="text-xs text-gray-500">Featured: Unlimited</p>
      <p class="text-xs text-gray-500">Includes: Priority support, analytics</p>
    </div>
    <footer class="pt-3 border-t border-gray-200">
      <button class="w-full text-sm font-medium text-primary-600 group-hover:text-primary-700">Subscribe</button>
    </footer>
  </div>
</div>
```

#### Referral Section
```html
<!-- Referral Section -->
<div class="mt-8 p-6 rounded-lg border-l-4 border-primary-500">
  <h2 class="font-medium text-gray-900 mb-3">Referral Program</h2>
  
  <div class="grid grid-cols-2 gap-4 mb-4">
    <div>
      <p class="text-sm text-gray-500">Your Referral Code</p>
      <p class="font-medium text-primary-600">RK123456</p>
    </div>
    <div>
      <p class="text-sm text-gray-500">Share Code</p>
      <div class="relative">
        <input class="w-full rounded-md border-gray-300 p-2.5 focus:border-primary-500 focus:ring-primary-500" type="text" readonly>
        <button class="absolute right-1.5 top-1/2 -translate-y-1/2 rounded-md bg-primary-100 p-1.5 text-sm text-primary-600 hover:bg-primary-200 cursor-pointer">Copy</button>
      </div>
    </div>
  </div>

  <div class="text-sm text-gray-500">
    <p>Earn ₹500 per referral</p>
    <p>Reward paid after referred owner's first completed trip</p>
  </div>
</div>
```

#### Referral Stats
```html
<div class="mt-6 p-4 rounded-lg bg-gray-50">
  <div class="grid grid-cols-2 gap-4">
    <div>
      <p class="text-xs text-gray-500">Total Referrals</p>
      <p class="font-medium">8</p>
    </div>
    <div>
      <p class="text-xs text-gray-500">Successful Referrals</p>
      <p class="font-medium">3</p>
    </div>
  </div>
  <div>
    <p class="text-xs text-gray-500">Total Earnings</p>
    <p class="font-medium">₹1,500</p>
  </div>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-217 | API-MON-01, API-ADM-09 | TC-M22-01 to 02, 09, 10, 11 |
| FR-218 | API-MON-02 | TC-M22-03 |
| FR-219 | API-MON-03 | TC-M22-04 to 05 |
| FR-220 | API-MON-04 | TC-M22-06 to 07 |
| FR-221 | API-MON-05 | TC-M22-08 |