# LLD: Admin Portal - Roles Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Roles |
| Portal | Admin Portal |
| Route | `/admin/roles` |
| Requirements | FR-84 |
| APIs | API-ADM-06 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Roles List

```html
<!-- Roles List -->
<div class="overflow-x-auto rounded-lg bg-white shadow-sm">
  <table class="w-full text-left text-sm text-gray-400">
    <thead class="bg-light-gray">
      <tr>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Role</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Permissions</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Actions</th>
      </thead>
    <tbody class="divide-y divide-gray-200">
      <tr class="hover:bg-gray-50">
        <td class="px-4 py-3">Super Admin</td>
        <td class="px-4 py-3">All permissions</td>
        <div class="flex items-center gap-1.5">
          <button class="text-primary-500 hover:text-primary-600 text-sm mr-2">Edit</button>
          <button class="text-error-500 hover:text-error-400 text-sm">Delete</button>
        </div>
      </tr>
      <tr class="hover:bg-gray-50">
        <td class="px-4 py-3">Admin Ops</td>
        <td class="px-4 py-3">Operations permissions</td>
        <div class="flex items-center gap-1.5">
          <button class="text-primary-500 hover:text-primary-600 text-sm mr-2">Edit</button>
          <button class="text-error-500 hover:text-error-400 text-sm">Delete</button>
        </div>
      </tr>
    </tbody>
  </table>
```

#### Add New Role

```html
<div class="mt-4">
  <label class="block text-sm font-medium text-gray-700 mb-2">Role Code</label>
  <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="text" placeholder="ADMIN_NEW">
  <p class="text-xs text-gray-500 mt-1">Maximum 50 characters</p>
</div>
<div class="mt-3">
  <label class="block text-sm font-medium text-gray-700 mb-2">Role Name</label>
  <input class="mt-1 block w-full rounded-md border-gray-300 shadow-sm focus:border-primary-500 focus:ring-primary-500" type="text" placeholder="Super Warehouse Manager">
</div>
<div class="mt-3">
  <label class="block text-sm font-medium text-gray-700 mb-2">Permissions</label>
  <div class="grid grid-cols-3 gap-2">
    <div>
      <label class="block text-xs text-gray-500 uppercase tracking-wider">Rides</label>
      <input type="checkbox" class="w-4 h-4 rounded bg-gray-200 border border-gray-400 peer">
    </div>
    <div>
      <label class="block text-xs text-gray-500">Vehicles</label>
      <input type="checkbox" class="w-4 h-4 rounded bg-gray-200 border border-gray-400 peer">
    </div>
    <div>
      <label class="block text-xs text-gray-500">Trips</label>
      <input type="checkbox" class="w-4 h-4 rounded bg-gray-200 border border-gray-400 peer">
    </div>
  </div>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-84 | API-ADM-06 | TC-ADM-01 to 03 |