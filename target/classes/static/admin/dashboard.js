(() => {
  const token = sessionStorage.getItem('transtrack_admin_token');
  const rawAdmin = sessionStorage.getItem('transtrack_admin_user');
  if (!token) {
    window.location.replace('/admin/login');
    return;
  }

  const adminUser = rawAdmin ? JSON.parse(rawAdmin) : { fullName: 'Platform Admin', roles: ['ADMIN_SUPER'] };
  const roles = adminUser.roles || ['ADMIN_SUPER'];
  const isSuper = roles.includes('ADMIN_SUPER');
  const isOps = roles.includes('ADMIN_OPS');

  document.getElementById('admin-identity').textContent = adminUser.fullName || 'Platform Admin';
  document.getElementById('active-role-pill').textContent = roles.join(', ');

  document.getElementById('signout-btn').addEventListener('click', () => {
    ['transtrack_admin_token', 'transtrack_admin_user', 'transtrack_portal_token', 'transtrack_portal_user']
      .forEach((k) => sessionStorage.removeItem(k));
    window.location.replace('/');
  });

  // Role-based UI adaptation
  document.getElementById('super-provision-card').style.display = isSuper ? 'block' : 'none';
  document.getElementById('nav-owners').style.display = isOps ? 'block' : 'none';
  document.getElementById('ops-vehicle-form-card').style.display = isOps ? 'block' : 'none';
  if (!isSuper) {
    document.getElementById('nav-users').textContent = 'Account Directory';
  }

  const headings = {
    users: isSuper ? 'Admin Staff & Access Provisioning' : 'Platform Account Directory',
    owners: 'Onboard Vehicle Owners (ADMIN_OPS)',
    vehicles: isOps ? 'Register Vehicles & 5 Compliance Documents' : 'Fleet Compliance Registry (Read-Only)',
    drivers: 'Driver DL Verification & Compliance Suspension',
    master: 'Master Data & Operational Thresholds',
    audit: 'Governance Audit Trail'
  };

  function activateTab(tab) {
    document.querySelectorAll('.nav-btn').forEach((b) => b.classList.toggle('active', b.dataset.tab === tab));
    document.querySelectorAll('.tab-panel').forEach((p) => p.classList.toggle('active', p.id === `tab-${tab}`));
    document.getElementById('section-heading').textContent = headings[tab] || 'Control Tower';
  }

  document.querySelectorAll('.nav-btn').forEach((btn) => {
    btn.addEventListener('click', () => activateTab(btn.dataset.tab));
  });
  activateTab(isOps && !isSuper ? 'owners' : 'users');

  const banner = document.getElementById('global-banner');
  function flash(kind, text) {
    banner.className = `banner show ${kind}`;
    banner.textContent = text;
    setTimeout(() => banner.classList.remove('show'), 4500);
  }

  async function api(path, options = {}) {
    const headers = Object.assign({ Authorization: `Bearer ${token}` }, options.headers || {});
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

  const roleSelect = document.getElementById('u-role');
  const pwWrap = document.getElementById('pw-field-wrap');
  const emailWrap = document.getElementById('email-field-wrap');
  roleSelect.addEventListener('change', () => {
    const adminRole = roleSelect.value.startsWith('ADMIN_');
    emailWrap.style.display = adminRole ? 'block' : 'none';
    pwWrap.style.display = 'block';
  });

  ['u-phone', 'o-phone'].forEach((id) => {
    const el = document.getElementById(id);
    if (el) {
      el.addEventListener('input', () => {
        el.value = el.value.replace(/\D/g, '').slice(0, 10);
      });
    }
  });

  // Pre-fill default future expiry date (1 year from today) on vehicle doc date inputs
  const nextYear = new Date(Date.now() + 365 * 86400000).toISOString().slice(0, 10);
  ['doc-rc-exp', 'doc-ins-exp', 'doc-prm-exp', 'doc-fit-exp', 'doc-puc-exp', 'renew-doc-exp'].forEach((id) => {
    const el = document.getElementById(id);
    if (el) el.value = nextYear;
  });

  let state = { users: [], owners: [], vehicles: [], drivers: [], master: null, audits: [] };

  function statusPill(val) {
    if (val === 'APPROVED' || val === 'VERIFIED' || val === 'ACTIVE' || val === true) {
      return `<span class="pill pill-green">${val === true ? 'VERIFIED' : val}</span>`;
    }
    if (val === 'REJECTED' || val === 'SUSPENDED' || val === 'EXPIRED' || val === false) {
      return `<span class="pill pill-red">${val === false ? 'NON-VERIFIED' : val}</span>`;
    }
    return `<span class="pill pill-amber">${val}</span>`;
  }

  function updateKpis() {
    document.getElementById('kpi-users').textContent = state.users.length;
    document.getElementById('kpi-owners').textContent = state.users.filter(
      (u) => u.isActive && (u.roles || []).includes('OWNER')
    ).length;
    document.getElementById('kpi-veh-verified').textContent = state.vehicles.filter((v) => v.isVerified).length;
    document.getElementById('kpi-veh-expired').textContent = state.vehicles.filter((v) => !v.isVerified).length;
    document.getElementById('kpi-drv-pending').textContent = state.drivers.filter((d) => d.kycStatus === 'PENDING').length;
  }

  let pendingTerminate = null;
  const terminateModal = document.getElementById('terminate-modal');
  document.getElementById('cancel-terminate-btn').addEventListener('click', () => {
    pendingTerminate = null;
    terminateModal.classList.remove('open');
  });
  document.getElementById('confirm-terminate-btn').addEventListener('click', async () => {
    if (!pendingTerminate) return;
    try {
      await api(`/api/v1/admin/users/${pendingTerminate.userId}`, { method: 'DELETE' });
      const deletedName = pendingTerminate.fullName;
      pendingTerminate = null;
      terminateModal.classList.remove('open');
      flash('ok', `Account "${deletedName}" permanently deleted from the database`);
      await refreshAll();
    } catch (err) {
      terminateModal.classList.remove('open');
      flash('err', err.message);
    }
  });

  function renderUsers() {
    const tbody = document.getElementById('users-tbody');
    tbody.innerHTML = state.users.map((u) => {
      const roleBadges = (u.roles || []).map((r) => `<span class="pill pill-green">${r}</span>`).join(' ');
      const activePill = u.isActive
        ? '<span class="pill pill-green">Active</span>'
        : '<span class="pill pill-red">Inactive</span>';
      const isSelf = adminUser.userId && u.userId === adminUser.userId;
      let actionHtml = '<span style="font-size:11px;color:var(--muted);">Read-Only</span>';
      if (isSelf) {
        actionHtml = '<span style="font-size:11px;color:var(--muted);">Current Session</span>';
      } else {
        const actions = [];
        if (isSuper || roles.includes('ADMIN_SUPPORT')) {
          actions.push(`<button type="button" class="btn ${u.isActive ? 'btn-red' : 'btn-green'}" data-toggle-user="${u.userId}" data-next="${!u.isActive}">${u.isActive ? 'Deactivate' : 'Activate'}</button>`);
        }
        if (isSuper) {
          actions.push(`<button type="button" class="btn btn-terminate" data-terminate-user="${u.userId}" data-user-name="${u.fullName}" data-user-phone="${u.phone}">Terminate</button>`);
        }
        if (actions.length) {
          actionHtml = `<div style="display:flex;gap:8px;align-items:center;">${actions.join('')}</div>`;
        }
      }
      return `<tr>
        <td><strong>${u.fullName}</strong></td>
        <td>${u.username || '-'}</td>
        <td>${u.phone}</td>
        <td>${roleBadges}</td>
        <td>${u.mfaEnabled ? 'Password + TOTP MFA' : 'Phone OTP'}</td>
        <td>${activePill}</td>
        <td>${actionHtml}</td>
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

    tbody.querySelectorAll('[data-terminate-user]').forEach((btn) => {
      btn.addEventListener('click', () => {
        pendingTerminate = {
          userId: btn.dataset.terminateUser,
          fullName: btn.dataset.userName
        };
        terminateModal.classList.add('open');
      });
    });
  }

  function renderOwnersAndSelects() {
    const ownersFromUsers = state.owners.length
      ? state.owners
      : state.users
          .filter((u) => u.isActive && (u.roles || []).includes('OWNER'))
          .map((u) => ({ ownerId: u.userId, fullName: u.fullName, phone: u.phone, city: '-', state: '-' }));

    const tbody = document.getElementById('owners-tbody');
    if (tbody) {
      tbody.innerHTML = ownersFromUsers.length
        ? ownersFromUsers.map((o) => `<tr>
            <td><strong>${o.fullName}</strong></td>
            <td>${o.phone}</td>
            <td>${o.city || '-'}</td>
            <td>${o.state || '-'}</td>
          </tr>`).join('')
        : '<tr><td colspan="4" style="color:var(--muted);">No Vehicle Owners onboarded yet. Use the form above to onboard one.</td></tr>';
    }

    const ownerSel = document.getElementById('v-owner');
    if (ownerSel) {
      ownerSel.innerHTML = ownersFromUsers.length
        ? ownersFromUsers.map((o) => `<option value="${o.ownerId}" data-name="${o.fullName}" data-phone="${o.phone}">${o.fullName} (${o.phone})</option>`).join('')
        : '<option value="">-- Onboard an Owner first --</option>';
    }

    if (state.master) {
      const catSel = document.getElementById('v-cat');
      const bodySel = document.getElementById('v-body');
      if (catSel) {
        catSel.innerHTML = (state.master.vehicleCategories || [])
          .map((c) => `<option value="${c.code}">${c.label} (${c.code})</option>`).join('');
      }
      if (bodySel) {
        bodySel.innerHTML = (state.master.bodyTypes || [])
          .map((b) => `<option value="${b.code}">${b.label} (${b.code})</option>`).join('');
      }
    }
  }

  // Renew compliance doc modal
  let renewVehicleId = null;
  const renewModal = document.getElementById('renew-modal');
  document.getElementById('cancel-renew-btn').addEventListener('click', () => renewModal.classList.remove('open'));
  document.getElementById('confirm-renew-btn').addEventListener('click', async () => {
    const docType = document.getElementById('renew-doc-type').value;
    const docNumber = document.getElementById('renew-doc-no').value.trim();
    const expiresAt = document.getElementById('renew-doc-exp').value;
    const errEl = document.getElementById('err-renew');
    errEl.textContent = '';
    if (!docNumber || !expiresAt) {
      errEl.textContent = 'Document number and future expiry date are required';
      return;
    }
    try {
      await api(`/api/v1/admin/ops/vehicles/${renewVehicleId}/renew-doc`, {
        method: 'POST',
        body: JSON.stringify({ docType, docNumber, expiresAt })
      });
      renewModal.classList.remove('open');
      flash('ok', `${docType} renewed and compliance status updated`);
      await refreshAll();
    } catch (err) {
      errEl.textContent = err.message;
    }
  });

  function renderVehicles() {
    const tbody = document.getElementById('vehicles-tbody');
    tbody.innerHTML = state.vehicles.map((v) => {
      const docs = (v.documents || []).map((d) => {
        const cls = d.status === 'APPROVED' ? 'pill-green' : 'pill-red';
        return `<span class="pill ${cls}" title="No: ${d.docNumber} | Exp: ${d.expiresAt}">${d.docType} (${d.expiresAt})</span>`;
      }).join(' ');
      const opsBtn = isOps
        ? `<button type="button" class="btn btn-outline" data-renew-veh="${v.vehicleId}">Renew Doc</button>`
        : '<span style="font-size:11px;color:var(--muted);">Ops Managed</span>';
      return `<tr>
        <td><strong>${v.registrationNo}</strong></td>
        <td>${v.ownerName} (${v.ownerPhone})</td>
        <td>${v.categoryCode} · ${v.bodyTypeCode}<br><span style="font-size:11px;color:var(--muted);">${v.capacityKg} kg · ${v.capacityM3} m3</span></td>
        <td style="max-width:340px;line-height:1.8;">${docs}</td>
        <td>${statusPill(v.status)}</td>
        <td>${statusPill(v.isVerified)}</td>
        <td>${opsBtn}</td>
      </tr>`;
    }).join('');

    tbody.querySelectorAll('[data-renew-veh]').forEach((btn) => {
      btn.addEventListener('click', () => {
        renewVehicleId = btn.dataset.renewVeh;
        document.getElementById('renew-doc-no').value = '';
        document.getElementById('err-renew').textContent = '';
        renewModal.classList.add('open');
      });
    });
  }

  // Reason modal for Driver DL rejection (ADMIN_OPS) or compliance suspension (ADMIN_OPS / ADMIN_SUPER)
  let pendingReasonAction = null;
  const reasonModal = document.getElementById('reason-modal');
  const reasonInput = document.getElementById('reason-input');
  const reasonErr = document.getElementById('err-reason-input');

  function openReasonModal(mode, driverId) {
    pendingReasonAction = { mode, driverId };
    document.getElementById('reason-modal-title').textContent =
      mode === 'reject' ? 'Reject Driver DL KYC' : 'Suspend Driver for Compliance Issue';
    document.getElementById('reason-modal-label').textContent =
      mode === 'reject' ? 'Provide DL rejection reason for Owner & Driver' : 'Provide compliance suspension reason';
    reasonInput.value = '';
    reasonErr.textContent = '';
    reasonModal.classList.add('open');
    reasonInput.focus();
  }

  document.getElementById('cancel-reason-btn').addEventListener('click', () => reasonModal.classList.remove('open'));
  document.getElementById('confirm-reason-btn').addEventListener('click', async () => {
    const reason = reasonInput.value.trim();
    if (!reason) {
      reasonErr.textContent = 'Reason is required';
      return;
    }
    try {
      if (pendingReasonAction.mode === 'reject') {
        await api(`/api/v1/admin/ops/kyc/drivers/${pendingReasonAction.driverId}/decision`, {
          method: 'POST',
          body: JSON.stringify({ approved: false, reason })
        });
        flash('ok', 'Driver DL rejected');
      } else {
        await api(`/api/v1/admin/drivers/${pendingReasonAction.driverId}/suspend`, {
          method: 'POST',
          body: JSON.stringify({ reason })
        });
        flash('ok', 'Driver suspended from trip assignments');
      }
      reasonModal.classList.remove('open');
      await refreshAll();
    } catch (err) {
      flash('err', err.message);
    }
  });

  function renderDrivers() {
    const tbody = document.getElementById('drivers-tbody');
    tbody.innerHTML = state.drivers.map((d) => {
      const buttons = [];
      if (isOps && d.kycStatus === 'PENDING') {
        buttons.push(`<button type="button" class="btn btn-green" data-drv-ok="${d.driverId}">Approve DL</button>`);
        buttons.push(`<button type="button" class="btn btn-red" data-drv-no="${d.driverId}">Reject</button>`);
      }
      if ((isSuper || isOps) && d.kycStatus !== 'SUSPENDED') {
        buttons.push(`<button type="button" class="btn btn-outline" data-drv-susp="${d.driverId}">Suspend</button>`);
      }
      const note = d.statusReason ? `<div style="font-size:11px;color:var(--red);margin-top:3px;">${d.statusReason}</div>` : '';
      return `<tr>
        <td><strong>${d.fullName}</strong></td>
        <td>${d.phone}</td>
        <td>${d.licenseNumber}<br><span style="font-size:11px;color:var(--muted);">Exp: ${d.licenseExpiry}</span></td>
        <td>${d.ownerName}</td>
        <td><span class="pill pill-amber">${d.verificationSource}</span></td>
        <td>${statusPill(d.kycStatus)}${note}</td>
        <td style="display:flex;gap:6px;flex-wrap:wrap;">${buttons.join('') || '<span style="font-size:11px;color:var(--muted);">-</span>'}</td>
      </tr>`;
    }).join('');

    tbody.querySelectorAll('[data-drv-ok]').forEach((b) => {
      b.addEventListener('click', async () => {
        try {
          await api(`/api/v1/admin/ops/kyc/drivers/${b.dataset.drvOk}/decision`, {
            method: 'POST',
            body: JSON.stringify({ approved: true })
          });
          flash('ok', 'Driver DL approved for trip assignments');
          await refreshAll();
        } catch (err) {
          flash('err', err.message);
        }
      });
    });
    tbody.querySelectorAll('[data-drv-no]').forEach((b) => {
      b.addEventListener('click', () => openReasonModal('reject', b.dataset.drvNo));
    });
    tbody.querySelectorAll('[data-drv-susp]').forEach((b) => {
      b.addEventListener('click', () => openReasonModal('suspend', b.dataset.drvSusp));
    });
  }

  function renderMaster() {
    if (!state.master) return;
    const cfgBody = document.getElementById('configs-tbody');
    cfgBody.innerHTML = (state.master.configs || []).map((c) => {
      const valCell = isSuper
        ? `<input type="number" min="1" value="${c.value}" data-cfg-input="${c.key}" style="width:90px;padding:5px 8px;border:1px solid var(--border);border-radius:6px;">`
        : `<strong>${c.value}</strong>`;
      const actionCell = isSuper
        ? `<button type="button" class="btn" data-cfg-save="${c.key}">Update</button>`
        : '<span style="font-size:11px;color:var(--muted);">ADMIN_SUPER Only</span>';
      return `<tr>
        <td><strong>${c.key}</strong></td>
        <td>${c.description}</td>
        <td>${valCell}</td>
        <td>${actionCell}</td>
      </tr>`;
    }).join('');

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
        } catch (err) {
          flash('err', err.message);
        }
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

  // ADMIN_SUPER: Create Admin Staff / B2B / Partner
  const credModal = document.getElementById('cred-modal');
  document.getElementById('close-cred-btn').addEventListener('click', () => credModal.classList.remove('open'));

  document.getElementById('create-user-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const nameEl = document.getElementById('u-name');
    const phoneEl = document.getElementById('u-phone');
    const emailEl = document.getElementById('u-email');
    const pwEl = document.getElementById('u-password');
    const role = roleSelect.value;

    ['err-u-name', 'err-u-phone', 'err-u-email', 'err-u-password'].forEach((id) => {
      document.getElementById(id).textContent = '';
    });

    let ok = true;
    if (!nameEl.value.trim()) { document.getElementById('err-u-name').textContent = 'Missing Full Name'; ok = false; }
    if (phoneEl.value.length !== 10) { document.getElementById('err-u-phone').textContent = 'Invalid Phone Number'; ok = false; }
    if (!pwEl.value) { document.getElementById('err-u-password').textContent = 'Missing Password'; ok = false; }
    if (role.startsWith('ADMIN_') && !emailEl.value.trim()) {
      document.getElementById('err-u-email').textContent = 'Missing Work Email'; ok = false;
    }
    if (!ok) return;

    try {
      const created = await api('/api/v1/admin/users', {
        method: 'POST',
        body: JSON.stringify({
          fullName: nameEl.value.trim(),
          phone: phoneEl.value.trim(),
          username: null,
          email: role.startsWith('ADMIN_') ? (emailEl.value.trim() || null) : null,
          password: pwEl.value,
          role
        })
      });
      nameEl.value = '';
      phoneEl.value = '';
      emailEl.value = '';
      pwEl.value = '';
      flash('ok', `Provisioned ${created.fullName} with role ${role}`);

      const qrImg = document.getElementById('cred-qr');
      const apiKeyBox = document.getElementById('cred-apikey');
      const loginInfo = document.getElementById('cred-login-info');
      qrImg.style.display = 'none';
      apiKeyBox.style.display = 'none';
      loginInfo.innerHTML = `<div><strong>Username:</strong> ${created.username}</div>`
        + `<div><strong>Sign in at:</strong> Customer Login (/) &rarr; Username &amp; Password</div>`
        + `<div><strong>Opens page:</strong> ${created.targetPortalUrl}</div>`
        + `<div><strong>First login:</strong> Prompted to change password</div>`;
      loginInfo.style.display = 'block';
      document.getElementById('cred-title').textContent = `${role} Account Created`;
      document.getElementById('cred-desc').textContent = 'Share these sign-in details with the user.';

      if (created.totpQrDataUrl) {
        document.getElementById('cred-desc').textContent = 'Have the user scan this QR in Google or Microsoft Authenticator:';
        qrImg.src = created.totpQrDataUrl;
        qrImg.style.display = 'block';
      } else if (created.partnerApiKey) {
        apiKeyBox.textContent = `API Key (shown once): ${created.partnerApiKey}`;
        apiKeyBox.style.display = 'block';
      }
      credModal.classList.add('open');
      await refreshAll();
    } catch (err) {
      flash('err', err.message);
    }
  });

  // ADMIN_OPS: Onboard Vehicle Owner
  document.getElementById('onboard-owner-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const nameEl = document.getElementById('o-name');
    const phoneEl = document.getElementById('o-phone');
    const kycType = document.getElementById('o-kyc-type').value;
    const kycNumEl = document.getElementById('o-kyc-num');
    const cityEl = document.getElementById('o-city');
    const stateEl = document.getElementById('o-state');
    const oUserEl = document.getElementById('o-username');
    const oPwEl = document.getElementById('o-password');

    ['err-o-name', 'err-o-phone', 'err-o-kyc'].forEach((id) => {
      document.getElementById(id).textContent = '';
    });

    let ok = true;
    if (!nameEl.value.trim()) { document.getElementById('err-o-name').textContent = 'Missing Owner Name'; ok = false; }
    if (phoneEl.value.length !== 10) { document.getElementById('err-o-phone').textContent = 'Invalid Phone Number'; ok = false; }
    if (!kycNumEl.value.trim()) { document.getElementById('err-o-kyc').textContent = 'Missing KYC Document No'; ok = false; }
    if (!ok) return;

    try {
      const owner = await api('/api/v1/admin/ops/owners', {
        method: 'POST',
        body: JSON.stringify({
          fullName: nameEl.value.trim(),
          phone: phoneEl.value.trim(),
          kycDocType: kycType,
          kycDocNumber: kycNumEl.value.trim(),
          city: cityEl.value.trim() || null,
          state: stateEl.value.trim() || null,
          username: oUserEl.value.trim() || null,
          password: oPwEl.value || null
        })
      });
      nameEl.value = '';
      phoneEl.value = '';
      kycNumEl.value = '';
      cityEl.value = '';
      stateEl.value = '';
      oUserEl.value = '';
      oPwEl.value = '';
      flash('ok', `Vehicle Owner ${owner.fullName} onboarded`);
      await refreshAll();
    } catch (err) {
      flash('err', err.message);
    }
  });

  // ADMIN_OPS: Register Vehicle + 5 Compliance Documents
  document.getElementById('register-vehicle-form').addEventListener('submit', async (e) => {
    e.preventDefault();
    const ownerSel = document.getElementById('v-owner');
    const selectedOpt = ownerSel.options[ownerSel.selectedIndex];
    if (!ownerSel.value || !selectedOpt) {
      flash('err', 'Please onboard and select a Vehicle Owner first');
      return;
    }
    const regEl = document.getElementById('v-reg');
    const docs = [
      { docType: 'RC_BOOK', docNumber: document.getElementById('doc-rc-no').value.trim(), expiresAt: document.getElementById('doc-rc-exp').value },
      { docType: 'INSURANCE', docNumber: document.getElementById('doc-ins-no').value.trim(), expiresAt: document.getElementById('doc-ins-exp').value },
      { docType: 'PERMIT', docNumber: document.getElementById('doc-prm-no').value.trim(), expiresAt: document.getElementById('doc-prm-exp').value },
      { docType: 'FITNESS', docNumber: document.getElementById('doc-fit-no').value.trim(), expiresAt: document.getElementById('doc-fit-exp').value },
      { docType: 'PUC', docNumber: document.getElementById('doc-puc-no').value.trim(), expiresAt: document.getElementById('doc-puc-exp').value }
    ];

    try {
      const created = await api('/api/v1/admin/ops/vehicles', {
        method: 'POST',
        body: JSON.stringify({
          ownerId: ownerSel.value,
          ownerName: selectedOpt.dataset.name,
          ownerPhone: selectedOpt.dataset.phone,
          registrationNo: regEl.value.trim(),
          categoryCode: document.getElementById('v-cat').value,
          bodyTypeCode: document.getElementById('v-body').value,
          capacityKg: Number(document.getElementById('v-kg').value),
          capacityM3: Number(document.getElementById('v-m3').value),
          homeBaseLat: 17.3850,
          homeBaseLng: 78.4867,
          documents: docs
        })
      });
      regEl.value = '';
      ['doc-rc-no', 'doc-ins-no', 'doc-prm-no', 'doc-fit-no', 'doc-puc-no'].forEach((id) => {
        document.getElementById(id).value = '';
      });
      flash('ok', `Vehicle ${created.registrationNo} registered as UNAVAILABLE with 5 verified docs`);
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
      const requests = [
        api('/api/v1/admin/users'),
        api('/api/v1/admin/vehicles'),
        api('/api/v1/admin/drivers'),
        api('/api/v1/admin/master-data'),
        api('/api/v1/admin/audit-logs'),
        isOps ? api('/api/v1/admin/ops/owners') : Promise.resolve([])
      ];
      const [users, vehicles, drivers, master, audits, owners] = await Promise.all(requests);
      state = { users, owners, vehicles, drivers, master, audits };
      updateKpis();
      renderUsers();
      renderOwnersAndSelects();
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
