# LLD: Admin Portal - Users Module

## 1. Module Overview

| Item | Detail |
|------|--------|
| Module ID | Users |
| Portal | Admin Portal |
| Route | `/admin/users` |
| Requirements | FR-80 |
| APIs | API-ADM-05 |

---

## 1. Screen Design (Tailwind CSS)

### 1.1 Users List

```html
<!-- Users List -->
<div class="overflow-x-auto rounded-lg bg-white shadow-sm">
  <table class="w-full text-sm text-left text-gray-400">
    <thead class="bg-light-gray">
      <tr>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500 uppercase tracking-wider">Name</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Email</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Role</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Status</th>
        <th scope="col" class="px-4 py-3 text-left text-xs font-medium text-gray-500">Actions</th>
      </tr>
    </thead>
    <tbody class="bg-white divide-y divide-gray-200">
      <tr class="hover:bg-gray-50">
        <td class="px-4 py-3">
          <div class="flex items-center">
            <div class="w-6 h-6 rounded-md bg-primary-100 flex items-center justify-center text-xs font-medium mr-2">RK</span>
            <span class="font-medium text-gray-900">Rikesh Kulkarni</span>
          </div>
        </td>
        <td class="px-4 py-3">rikesh@transport.com</td>
        <td class="px-4 py-3">
          <span class="px-2 py-1 rounded bg-primary-100 text-primary-600 text-xs font-medium">Super Admin</span>
        </td>
        <td class="px-4 py-3">
          <span class="px-2 py-1 rounded bg-success-100 text-success-400 text-xs font-medium">Active</span>
        </td>
        <div class="flex items-center gap-2">
          <button class="text-primary-500 hover:text-primary-600 text-sm mr-2">Edit</button>
          <button class="text-error-500 hover:text-error-400 text-sm">Suspend</button>
        </div>
      </td>
    </tr>
    <!-- More rows -->
  </tbody>
</table>
```

#### User Filter and Search

```html
<div class="mb-4">
  <div class="flex items-center gap-2">
    <select class="bg-gray-100 rounded-md px-3 py-1.5 text-sm">
      <option>All Users</option>
      <option>Active</option>
      <option>Suspended</option>
    </select>
    <input class="bg-gray-100 rounded-md px-3 py-1.5 text-sm" type="placeholder" placeholder="Search users...">
  </div>
</div>
```

#### User Status Toggle

```html
<!-- User Status Toggle -->
<div class="flex items-center gap-2">
  <span class="text-sm text-gray-500">Status:</span>
  <div class="toggle-switch">
    <input type="checkbox" id="user-status-1" checked>
    <span class="slider"></span>
  </div>
</div>
```

---

## 2. Traceability

| Requirement | API | Test |
|-------------|-----|------|
| FR-80 | API-ADM-05 | TC-ADM-03 to 05 |