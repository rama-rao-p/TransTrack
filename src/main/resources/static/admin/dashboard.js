(() => {
  const token = sessionStorage.getItem('transtrack_admin_token');
  const rawAdmin = sessionStorage.getItem('transtrack_admin_user');
  if (!token) {
    window.location.replace('/admin/login');
    return;
  }

  const adminUser = rawAdmin ? JSON.parse(rawAdmin) : { fullName: 'Platform Admin', roles: ['ADMIN_SUPER'] };
  document.getElementById('admin-identity').textContent = adminUser.fullName || 'Platform Admin';
  document.getElementById('active-role-pill').textContent = (adminUser.roles || ['ADMIN_SUPER']).join(', ');

  document.getElementById('signout-btn').addEventListener('click', () => {
    sessionStorage.removeItem('transtrack_admin_token');
    sessionStorage.removeItem('transtrack_admin_user');
    window.location.replace('/admin/login');
  });

  const banner = document.getElementById('global-banner');
  function flash(kind, text) {
    banner.className = `banner show ${kind}`;
    banner.textContent = text;
    setTimeout(() => banner.classList.remove('show'), 4000);
  }

  async function api(path, options = {}) {
    const headers = Object.assign({ 'Authorization': `Bearer ${token}` }, options.headers || {});
    if (options.body && !headers['Content-Type']) {
      headers['Content-Type'] = 'application/json';
    }
    const res = await fetch(path, Object.assign({}, options, { headers }));
    if (res.status === 401) {
      sessionStorage.removeItem('transtrack_admin_token');
      window.location.replace('/admin/login');
      throw new Error('Session expired');
    }
    const data = await res.json().catch(() => ({}));
    if (!res.ok) {
      throw new Error(data.message || `Request failed (${res.status})`);
    }
    return data;
  }

  // Tab navigation
  const headings = {
    users: 'Users & Role Access',
    vehicles: 'Vehicle Approvals',
    drivers: 'Driver KYC',
    master: 'Master Data & Config',
    audit: 'Audit Trail'
  };
  document.querySelectorAll('.nav-btn').forEach((btn) => {
    btn.addEventListener('click', () => {
      document.querySelectorAll('.nav-btn').forEach((b) => b.classList.remove('active'));
      document.querySelectorAll('.tab-panel').forEach((p) => p.classList.remove('active'));
      btn.classList.add('active');
      const tab = btn.dataset.tab;
      document.getElementById(`tab-${tab}`).classList.add('active');
      document.getElementById('section-heading').textContent = headings[tab] || 'Control Tower';
    });
  });

  const roleSelect = document.getElementById('u-role');
  const pwWrap = document.getElementById('pw-field-wrap');
  roleSelect.addEventListener('change', () => {
    pwWrap.style.display = roleSelect.value.startsWith('ADMIN_') ? 'block' : 'none';
  });

  const phoneInput = document.getElementById('u-phone');
  phoneInput.addEventListener('input', () => {
    phoneInput.value = phoneInput.value.replace(/\D/g, '').slice(0, 10);
  });

  let state = { users: [], vehicles: [], drivers: [], master: null, audits: [] };

  function updateKpis() {
    document.getElementById('kpi-users').textContent = state.users.length;
    document.getElementById('kpi-owners').textContent = state.users.filter(
      (u) => u.isActive && (u.roles || []).includes('OWNER')
    ).length;
    document.getElementById('kpi-veh-pending').textContent = state.vehicles.filter((v) => v.status === 'PENDING').length;
    document.getElementById('kpi-drv-pending').textContent = state.drivers.filter((d) => d.kycStatus === 'PENDING').length;
    const verifiedCount = state.vehicles.filter((v) => v.isVerified).length
      + state.drivers.filter((d) => d.kycStatus === 'VERIFIED').length;
    document.getElementById('kpi-verified').textContent = verifiedCount;
  }

  function statusPill(val) {
    if (val === 'VERIFIED' || val === true) return '<span class="pill pill-green">VERIFIED</span>';
    if (val === 'REJECTED' || val === false) return '<span class="pill pill-red">REJECTED</span>';
    return `<span class="pill pill-amber">${val}</span>`;
  }

  function renderUsers() {
    const tbody = document.getElementById('users-tbody');
    tbody.innerHTML = state.users.map((u) => {
      const roles = (u.roles || []).map((r) => `<span class="pill pill-green">${r}</span>`).join(' ');
      const activePill = u.isActive
        ? '<span class="pill pill-green">Active</span>'
        : '<span class="pill pill-red">Inactive</span>';
      const isSelf = adminUser.userId && u.userId === adminUser.userId;
      const toggleBtn = isSelf
        ? '<span style="font-size:11px;color:var(--muted);">Current Session</span>'
        : `<button type="button" class="btn ${u.isActive ? 'btn-red' : 'btn-green'}" data-toggle-user="${u.userId}" data-next="${!u.isActive}">${u.isActive ? 'Deactivate' : 'Activate'}</button>`;
      return `<tr>
        <td><strong>${u.fullName}</strong></td>
        <td>${u.phone}</td>
        <td>${roles}</td>
        <td>${u.mfaEnabled ? 'TOTP Enabled' : 'Phone OTP'}</td>
        <td>${activePill}</td>
        <td>${toggleBtn}</td>
      </tr>`;
    }).join('');

    tbody.querySelectorAll('[data-toggle-user]').forEach((btn) => {
      btn.addEventListener('click', async () => {
        try {
          await api(`/api/v1/admin/users/${btn.dataset.toggleUser}/status`, {
            method: 'PATCH',
            body: JSON.stringify({ isActive: btn.dataset.next === 'true' })
          });
          flash('ok', 'Account status updated');
          await refreshAll();
        } catch (err) {
          flash('err', err.message);
        }
      });
    });
  }

  let pendingReject = null;
  const rejectModal = document.getElementById('reject-modal');
  const rejectInput = document.getElementById('reject-reason');
  const rejectErr = document.getElementById('err-reject-reason');

  function openRejectModal(kind, id) {
    pendingReject = { kind, id };
    rejectInput.value = '';
    rejectErr.textContent = '';
    rejectModal.classList.add('open');
    rejectInput.focus();
  }

  document.getElementById('cancel-reject-btn').addEventListener('click', () => rejectModal.classList.remove('open'));
  document.getElementById('confirm-reject-btn').addEventListener('click', async () => {
    const reason = rejectInput.value.trim();
    if (!reason) {
      rejectErr.textContent = 'Missing rejection reason';
      return;
    }
    try {
      const endpoint = pendingReject.kind === 'vehicle'
        ? `/api/v1/admin/kyc/vehicles/${pendingReject.id}/decision`
        : `/api/v1/admin/kyc/drivers/${pendingReject.id}/decision`;
      await api(endpoint, { method: 'POST', body: JSON.stringify({ approved: false, reason }) });
      rejectModal.classList.remove('open');
      flash('ok', 'Rejection recorded and notification queued');
      await refreshAll();
    } catch (err) {
      flash('err', err.message);
    }
  });

  function renderVehicles() {
    const tbody = document.getElementById('vehicles-tbody');
    tbody.innerHTML = state.vehicles.map((v) => {
      const docs = (v.documents || []).map((d) => `<span class="pill pill-amber">${d}</span>`).join(' ');
      const actions = v.status === 'PENDING'
        ? `<button type="button" class="btn btn-green" data-veh-ok="${v.vehicleId}">Approve</button>
           <button type="button" class="btn btn-red" data-veh-no="${v.vehicleId}">Reject</button>`
        : `<span style="font-size:11px;color:var(--muted);">${v.rejectionReason ? 'Reason: ' + v.rejectionReason : 'Verified'}</span>`;
      return `<tr>
        <td><strong>${v.registrationNo}</strong></td>
        <td>${v.ownerName} (${v.ownerPhone})</td>
        <td>${v.categoryCode} · ${v.bodyTypeCode}</td>
        <td>${v.capacityKg} kg</td>
        <td>${docs}</td>
        <td>${statusPill(v.status)}</td>
        <td style="display:flex;gap:6px;">${actions}</td>
      </tr>`;
    }).join('');

    tbody.querySelectorAll('[data-veh-ok]').forEach((b) => {
      b.addEventListener('click', async () => {
        try {
          await api(`/api/v1/admin/kyc/vehicles/${b.dataset.vehOk}/decision`, {
            method: 'POST',
            body: JSON.stringify({ approved: true })
          });
          flash('ok', 'Vehicle verified for marketplace listings');
          await refreshAll();
        } catch (err) { flash('err', err.message); }
      });
    });
    tbody.querySelectorAll('[data-veh-no]').forEach((b) => {
      b.addEventListener('click', () => openRejectModal('vehicle', b.dataset.vehNo));
    });
  }

  function renderDrivers() {
    const tbody = document.getElementById('drivers-tbody');
    tbody.innerHTML = state.drivers.map((d) => {
      const docs = (d.documents || []).map((doc) => `<span class="pill pill-amber">${doc}</span>`).join(' ');
      const actions = d.kycStatus === 'PENDING'
        ? `<button type="button" class="btn btn-green" data-drv-ok="${d.driverId}">Approve</button>
           <button type="button" class="btn btn-red" data-drv-no="${d.driverId}">Reject</button>`
        : `<span style="font-size:11px;color:var(--muted);">${d.rejectionReason ? 'Reason: ' + d.rejectionReason : 'Dispatch Ready'}</span>`;
      return `<tr>
        <td><strong>${d.fullName}</strong></td>
        <td>${d.phone}</td>
        <td>${d.licenseNumber}</td>
        <td>${d.ownerName}</td>
        <td>${docs}</td>
        <td>${statusPill(d.kycStatus)}</td>
        <td style="display:flex;gap:6px;">${actions}</td>
      </tr>`;
    }).join('');

    tbody.querySelectorAll('[data-drv-ok]').forEach((b) => {
      b.addEventListener('click', async () => {
        try {
          await api(`/api/v1/admin/kyc/drivers/${b.dataset.drvOk}/decision`, {
            method: 'POST',
            body: JSON.stringify({ approved: true })
          });
          flash('ok', 'Driver KYC verified');
          await refreshAll();
        } catch (err) { flash('err', err.message); }
      });
    });
    tbody.querySelectorAll('[data-drv-no]').forEach((b) => {
      b.addEventListener('click', () => openRejectModal('driver', b.dataset.drvNo));
    });
  }

  function renderMaster() {
    if (!state.master) return;
    const cfgBody = document.getElementById('configs-tbody');
    cfgBody.innerHTML = (state.master.configs || []).map((c) => `<tr>
      <td><strong>${c.key}</strong></td>
      <td>${c.description}</td>
      <td><input type="number" min="1" value="${c.value}" data-cfg-input="${c.key}" style="width:90px;padding:5px 8px;border:1px solid var(--border);border-radius:6px;"></td>
      <td><button type="button" class="btn" data-cfg-save="${c.key}">Update</button></td>
    </tr>`).join('');

    cfgBody.querySelectorAll('[data-cfg-save]').forEach((btn) => {
      btn.addEventListener('click', async () => {
        const key = btn.dataset.cfgSave;
        const input = cfgBody.querySelector(`[data-cfg-input="${key}"]`);
        try {
          await api(`/api/v1/admin/master-data/configs/${key}`, {
            method: 'PUT',
            body: JSON.stringify({ value: Number(input.value) })
          });
          flash('ok', `Updated ${key}`);
          await refreshAll();
        } catch (err) { flash('err', err.message); }
      });
    });

    const cats = (state.master.vehicleCategories || []).map((x) => x.code).join(', ');
    const bodies = (state.master.bodyTypes || []).map((x) => x.code).join(', ');
    const mats = (state.master.cargoMaterials || []).map((x) => x.code).join(', ');
    const pods = (state.master.podRemarkCodes || []).join(', ');
    document.getElementById('master-lists').innerHTML =
      `<div><strong>Categories:</strong> ${cats}</div>` +
      `<div><strong>Body Types:</strong> ${bodies}</div>` +
      `<div><strong>Materials:</strong> ${mats}</div>` +
      `<div><strong>Canonical POD Remarks:</strong> ${pods}</div>`;
  }

  function renderAudits() {
    const tbody = document.getElementById('audit-tbody');
    if (!state.audits.length) {
      tbody.innerHTML = '<tr><td colspan="4" style="color:var(--muted);">No governance actions recorded in this session yet.</td></tr>';
      return;
    }
    tbody.innerHTML = state.audits.map((a) => `<tr>
      <td>${new Date(a.timestamp).toLocaleTimeString()}</td>
      <td><span class="pill pill-green">${a.action}</span></td>
      <td>${a.target}</td>
      <td style="font-family:monospace;font-size:11px;">${a.actor}</td>
    </tr>`).join('');
  }

  // Create User form with inline box-level errors
  const credModal = document.getElementById('cred-modal');
  document.getElementById('close-cred-btn').addEventListener('click', () => credModal.classList.remove('open'));

  document.getElementById('create-user-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const nameEl = document.getElementById('u-name');
    const emailEl = document.getElementById('u-email');
    const pwEl = document.getElementById('u-password');
    const role = roleSelect.value;

    document.getElementById('err-u-name').textContent = '';
    document.getElementById('err-u-phone').textContent = '';
    document.getElementById('err-u-email').textContent = '';
    document.getElementById('err-u-password').textContent = '';

    let ok = true;
    if (!nameEl.value.trim()) { document.getElementById('err-u-name').textContent = 'Missing Full Name'; ok = false; }
    if (phoneInput.value.length !== 10) { document.getElementById('err-u-phone').textContent = 'Invalid Phone Number'; ok = false; }
    if (role.startsWith('ADMIN_')) {
      if (!emailEl.value.trim()) { document.getElementById('err-u-email').textContent = 'Missing Email'; ok = false; }
      if (!pwEl.value) { document.getElementById('err-u-password').textContent = 'Missing Password'; ok = false; }
    }
    if (!ok) return;

    try {
      const created = await api('/api/v1/admin/users', {
        method: 'POST',
        body: JSON.stringify({
          fullName: nameEl.value.trim(),
          phone: phoneInput.value.trim(),
          email: emailEl.value.trim() || null,
          password: pwEl.value || null,
          role
        })
      });
      nameEl.value = '';
      phoneInput.value = '';
      emailEl.value = '';
      pwEl.value = '';
      flash('ok', `Provisioned ${created.fullName} with role ${role}`);

      const qrImg = document.getElementById('cred-qr');
      const apiKeyBox = document.getElementById('cred-apikey');
      qrImg.style.display = 'none';
      apiKeyBox.style.display = 'none';

      if (created.totpQrDataUrl) {
        document.getElementById('cred-title').textContent = 'New Admin TOTP QR Setup';
        document.getElementById('cred-desc').textContent = 'Have the new Admin scan this QR in Google or Microsoft Authenticator:';
        qrImg.src = created.totpQrDataUrl;
        qrImg.style.display = 'block';
        credModal.classList.add('open');
      } else if (created.partnerApiKey) {
        document.getElementById('cred-title').textContent = 'Partner ERP API Key Issued';
        document.getElementById('cred-desc').textContent = 'Copy this scoped API key now (shown once):';
        apiKeyBox.textContent = created.partnerApiKey;
        apiKeyBox.style.display = 'block';
        credModal.classList.add('open');
      }
      await refreshAll();
    } catch (err) {
      flash('err', err.message);
    }
  });

  document.getElementById('add-master-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const kind = document.getElementById('m-kind').value;
    const codeEl = document.getElementById('m-code');
    const labelEl = document.getElementById('m-label');
    if (!codeEl.value.trim() || !labelEl.value.trim()) {
      flash('err', 'Both Code and Label are required');
      return;
    }
    try {
      await api(`/api/v1/admin/master-data/${kind}`, {
        method: 'POST',
        body: JSON.stringify({ code: codeEl.value.trim(), label: labelEl.value.trim() })
      });
      codeEl.value = '';
      labelEl.value = '';
      flash('ok', 'Master data catalog updated');
      await refreshAll();
    } catch (err) {
      flash('err', err.message);
    }
  });

  async function refreshAll() {
    try {
      const [users, vehicles, drivers, master, audits] = await Promise.all([
        api('/api/v1/admin/users'),
        api('/api/v1/admin/vehicles'),
        api('/api/v1/admin/drivers'),
        api('/api/v1/admin/master-data'),
        api('/api/v1/admin/audit-logs')
      ]);
      state = { users, vehicles, drivers, master, audits };
      updateKpis();
      renderUsers();
      renderVehicles();
      renderDrivers();
      renderMaster();
      renderAudits();
    } catch (err) {
      flash('err', err.message);
    }
  }

  refreshAll();
})();
