# LLD: Admin Portal - Dashboard Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Dashboard |
| Portal | Admin Portal |
| Route | `/admin` |
| Requirements | FR-79, FR-82 |
| APIs | API-ADM-01, API-ADM-02 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Dashboard KPI Section

```html
<!-- KPI Section -->
<section aria-labelledby="kpi-heading" class="flex flex-col gap-gutter-md">
  <div class="flex flex-wrap items-center justify-between gap-3">
    <div>
      <h2 id="kpi-heading" class="font-headline text-headline-md text-light-on-surface" data-design-text-token="headline-md">Platform Overview</h2>
      <p class="font-body text-body-sm text-light-on-surface-variant" data-design-text-token="body-sm">Updated 12s ago</p>
    </div>
  </div>

  <!-- KPI Grid -->
  <div class="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-5 gap-gutter-md">
    
    <!-- KPI 1: Active Trips -->
    <article data-component-id="card-elevated" data-component-type="card" data-component-variant="elevated" class="rounded-lg bg-light-surface-container-lowest border border-light-outline-variant p-gutter-md flex flex-col justify-between gap-3 h-full">
      <header class="flex items-center justify-between gap-2">
        <span class="font-label text-label-md text-light-on-surface-variant" data-design-text-token="label-md">Active Trips</span>
        <span class="w-8 h-8 rounded-full bg-light-secondary-container text-light-on-secondary-container flex items-center justify-center">
          <span class="material-symbols-outlined text-[18px]" aria-hidden="true">route</span>
        </span>
      </header>
      <div class="flex flex-col gap-1">
        <p class="font-headline text-headline-lg text-light-on-surface tabular-nums" data-design-text-token="headline-lg">1,284</p>
        <p class="font-body text-body-sm text-light-on-surface-variant tabular-nums" data-design-text-token="body-sm">+6.4% vs yesterday</p>
      </div>
    </article>

    <!-- KPI 2: Vehicles Online -->
    <article data-component-id="card-elevated" data-component-type="card" data-component-variant="elevated" class="rounded-lg bg-light-surface-container-lowest border border-light-outline-variant p-gutter-md flex flex-col justify-between gap-3 h-full">
      <header class="flex items-center justify-between gap-2">
        <span class="font-label text-label-md text-light-on-surface-variant" data-design-text-token="label-md">Vehicles Online</span>
        <span class="w-8 h-8 rounded-full bg-light-secondary-container text-light-primary flex items-center justify-center">
          <span class="material-symbols-outlined text-[18px]" aria-hidden="true">local_shipping</span>
        </span>
      </header>
      <div class="flex flex-col gap-1">
        <p class="font-headline text-headline-lg text-light-on-surface tabular-nums" data-design-text-token="headline-lg">3,940</p>
        <p class="font-body text-body-sm text-light-on-surface-variant tabular-nums" data-design-text-token="body-sm">82% GPS telemetry live</p>
      </div>
    </article>

    <!-- KPI 3: Deliveries -->
    <article data-component-id="card-elevated" data-component-type="card" data-component-variant="elevated" class="rounded-lg bg-light-surface-container-lowest border border-light-outline-variant p-gutter-md flex flex-col justify-between gap-3 h-full">
      <header class="flex items-center justify-between gap-2">
        <span class="font-label text-label-md text-light-on-surface-variant" data-design-text-token="label-md">Deliveries Today</span>
        <span class="w-8 h-8 rounded-full bg-success-container text-on-success-container flex items-center justify-center">
          <span class="material-symbols-outlined text-[18px]" aria-hidden="true">task_alt</span>
        </span>
      </header>
      <div class="flex flex-col gap-1">
        <p class="font-headline text-headline-lg text-light-on-surface tabular-nums" data-design-text-token="headline-lg">612</p>
        <p class="font-body text-body-sm text-light-on-surface-variant tabular-nums" data-design-text-token="body-sm">94.8% on-time POD</p>
      </div>
    </article>

    <!-- KPI 4: Delays -->
    <article data-component-id="card-elevated" data-component-type="card" data-component-variant="elevated" class="rounded-lg bg-light-surface-container-lowest border border-light-outline-variant p-gutter-md flex flex-col justify-between gap-3 h-full">
      <header class="flex items-center justify-between gap-2">
        <span class="font-label text-label-md text-light-on-surface-variant" data-design-text-token="label-md">Delays &amp; Alerts</span>
        <span class="w-8 h-8 rounded-full bg-warning-container text-on-warning-container flex items-center justify-center">
          <span class="material-symbols-outlined text-[18px]" aria-hidden="true">warning</span>
        </span>
      </header>
      <div class="flex flex-col gap-1">
        <p class="font-headline text-headline-lg text-light-on-surface tabular-nums" data-design-text-token="headline-lg">19</p>
        <p class="font-body text-body-sm text-light-error tabular-nums" data-design-text-token="body-sm">4 SOS / critical priority</p>
      </div>
    </article>

    <!-- KPI 5: Revenue -->
    <article data-component-id="card-elevated" data-component-type="card" data-component-variant="elevated" class="rounded-lg bg-light-surface-container-lowest border border-light-outline-variant p-gutter-md flex flex-col justify-between gap-3 h-full">
      <header class="flex items-center justify-between gap-2">
        <span class="font-label text-label-md text-light-on-surface-variant" data-design-text-token="label-md">Gross Revenue</span>
        <span class="w-8 h-8 rounded-full bg-light-surface-container-low text-light-primary flex items-center justify-center">
          <span class="material-symbols-outlined text-[18px]" aria-hidden="true">currency_rupee</span>
        </span>
      </header>
      <div class="flex flex-col gap-1">
        <p class="font-headline text-headline-lg text-light-on-surface tabular-nums" data-design-text-token="headline-lg">₹18,42,500</p>
        <p class="font-body text-body-sm text-light-on-surface-variant tabular-nums" data-design-text-token="body-sm">Net margin ₹1,65,800</p>
      </div>
    </article>
  </div>
</section>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-79 | API-ADM-01 | TC-ADM-01 |
| FR-82 | API-ADM-02 | TC-ADM-02 |