/* TransTrack shared portal shell: session guard, sign out, tab navigation, and Change Password modal. */
(function () {
  const KEYS = {
    token: 'transtrack_portal_token',
    user: 'transtrack_portal_user',
    adminToken: 'transtrack_admin_token',
    adminUser: 'transtrack_admin_user'
  };

  function readSession() {
    const token = sessionStorage.getItem(KEYS.token) || sessionStorage.getItem(KEYS.adminToken);
    const raw = sessionStorage.getItem(KEYS.user) || sessionStorage.getItem(KEYS.adminUser);
    let user = null;
    try { user = raw ? JSON.parse(raw) : null; } catch (_) { user = null; }
    return { token, user: user || { fullName: 'User', roles: [] } };
  }

  function writeUser(user) {
    const json = JSON.stringify(user);
    if (sessionStorage.getItem(KEYS.user)) sessionStorage.setItem(KEYS.user, json);
    if (sessionStorage.getItem(KEYS.adminUser)) sessionStorage.setItem(KEYS.adminUser, json);
  }

  function signOut() {
    Object.values(KEYS).forEach((k) => sessionStorage.removeItem(k));
    window.location.replace('/');
  }

  function injectStyles() {
    if (document.getElementById('tt-portal-style')) return;
    const style = document.createElement('style');
    style.id = 'tt-portal-style';
    style.textContent = `
      .tt-modal { position: fixed; inset: 0; background: rgba(0,15,26,.65); display: none;
        align-items: center; justify-content: center; z-index: 80; }
      .tt-modal.open { display: flex; }
      .tt-box { background: #fff; border-radius: 14px; padding: 20px; width: 100%; max-width: 380px;
        font-family: system-ui, -apple-system, "Segoe UI", Roboto, sans-serif; }
      .tt-box h3 { font-size: 15px; color: #001f34; margin: 0 0 4px; }
      .tt-box p.tt-sub { font-size: 12px; color: #5c6670; margin: 0 0 12px; }
      .tt-field { margin-bottom: 10px; }
      .tt-field label { display: block; font-size: 11px; font-weight: 600; color: #5c6670; margin-bottom: 4px; }
      .tt-field input { width: 100%; box-sizing: border-box; padding: 8px 10px; border: 1px solid #dfe4ea;
        border-radius: 8px; font-size: 13px; }
      .tt-err { color: #ba1a1a; font-size: 11px; margin-top: 3px; min-height: 14px; }
      .tt-hint { font-size: 11px; color: #5c6670; margin: -2px 0 10px; }
      .tt-actions { display: flex; gap: 8px; justify-content: flex-end; margin-top: 6px; }
      .tt-btn { border: none; border-radius: 8px; padding: 8px 14px; font-size: 12px; font-weight: 600; cursor: pointer; }
      .tt-btn-primary { background: #001f34; color: #fff; }
      .tt-btn-ghost { background: #fff; color: #001f34; border: 1px solid #dfe4ea; }
      .tt-ok { background: #d3f3d9; color: #146c2e; font-size: 12px; font-weight: 600; padding: 8px 10px;
        border-radius: 8px; margin-bottom: 10px; display: none; }
    `;
    document.head.appendChild(style);
  }

  function buildModal() {
    if (document.getElementById('tt-pw-modal')) return document.getElementById('tt-pw-modal');
    const modal = document.createElement('div');
    modal.id = 'tt-pw-modal';
    modal.className = 'tt-modal';
    modal.innerHTML = `
      <div class="tt-box" role="dialog" aria-modal="true" aria-labelledby="tt-pw-title">
        <h3 id="tt-pw-title">Change Password</h3>
        <p class="tt-sub" id="tt-pw-sub">Replace the password created by your administrator.</p>
        <div class="tt-ok" id="tt-pw-ok">Password changed successfully</div>
        <div class="tt-field">
          <label for="tt-pw-current">Current Password</label>
          <input id="tt-pw-current" type="password" autocomplete="current-password">
          <div class="tt-err" id="tt-err-current"></div>
        </div>
        <div class="tt-field">
          <label for="tt-pw-new">New Password</label>
          <input id="tt-pw-new" type="password" autocomplete="new-password">
          <div class="tt-err" id="tt-err-new"></div>
        </div>
        <div class="tt-hint">Min 8 characters with uppercase, lowercase, number and special character.</div>
        <div class="tt-field">
          <label for="tt-pw-confirm">Confirm New Password</label>
          <input id="tt-pw-confirm" type="password" autocomplete="new-password">
          <div class="tt-err" id="tt-err-confirm"></div>
        </div>
        <div class="tt-actions">
          <button type="button" class="tt-btn tt-btn-ghost" id="tt-pw-cancel">Later</button>
          <button type="button" class="tt-btn tt-btn-primary" id="tt-pw-save">Update Password</button>
        </div>
      </div>`;
    document.body.appendChild(modal);
    return modal;
  }

  function strong(pw) {
    return pw.length >= 8 && /[A-Z]/.test(pw) && /[a-z]/.test(pw) && /\d/.test(pw) && /[^A-Za-z0-9]/.test(pw);
  }

  function setupChangePassword(session) {
    injectStyles();
    const modal = buildModal();
    const cur = modal.querySelector('#tt-pw-current');
    const nw = modal.querySelector('#tt-pw-new');
    const cf = modal.querySelector('#tt-pw-confirm');
    const errCur = modal.querySelector('#tt-err-current');
    const errNew = modal.querySelector('#tt-err-new');
    const errCf = modal.querySelector('#tt-err-confirm');
    const ok = modal.querySelector('#tt-pw-ok');
    const saveBtn = modal.querySelector('#tt-pw-save');

    function open(firstLogin) {
      [cur, nw, cf].forEach((i) => { i.value = ''; });
      [errCur, errNew, errCf].forEach((e) => { e.textContent = ''; });
      ok.style.display = 'none';
      modal.querySelector('#tt-pw-sub').textContent = firstLogin
        ? 'Your password was created by your administrator. Please set your own password.'
        : 'Update your account password.';
      modal.classList.add('open');
      cur.focus();
    }

    modal.querySelector('#tt-pw-cancel').addEventListener('click', () => modal.classList.remove('open'));

    saveBtn.addEventListener('click', async () => {
      [errCur, errNew, errCf].forEach((e) => { e.textContent = ''; });
      let valid = true;
      if (!cur.value) { errCur.textContent = 'Missing Current Password'; valid = false; }
      if (!nw.value) { errNew.textContent = 'Missing New Password'; valid = false; }
      else if (!strong(nw.value)) { errNew.textContent = 'Weak Password'; valid = false; }
      else if (nw.value === cur.value) { errNew.textContent = 'New password must differ from current password'; valid = false; }
      if (!cf.value) { errCf.textContent = 'Missing Confirm Password'; valid = false; }
      else if (cf.value !== nw.value) { errCf.textContent = 'Passwords do not match'; valid = false; }
      if (!valid) return;

      saveBtn.disabled = true;
      try {
        const res = await fetch('/api/v1/auth/password/change', {
          method: 'POST',
          headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${session.token}` },
          body: JSON.stringify({ currentPassword: cur.value, newPassword: nw.value })
        });
        const data = await res.json().catch(() => ({}));
        if (res.status === 401 && data.code !== 'ERR-AUTH-INVALID_CREDENTIALS') { signOut(); return; }
        if (!res.ok) {
          if (data.code === 'ERR-AUTH-INVALID_CREDENTIALS') errCur.textContent = 'Incorrect Current Password';
          else errNew.textContent = data.message || 'Unable to change password';
          return;
        }
        session.user.mustChangePassword = false;
        writeUser(session.user);
        ok.style.display = 'block';
        setTimeout(() => modal.classList.remove('open'), 1200);
      } catch (_) {
        errNew.textContent = 'Unable to reach server';
      } finally {
        saveBtn.disabled = false;
      }
    });

    document.querySelectorAll('[data-change-password]').forEach((btn) => {
      btn.addEventListener('click', () => open(false));
    });

    if (session.user.mustChangePassword) open(true);
  }

  function setupTabs() {
    const buttons = document.querySelectorAll('.nav-btn[data-tab]');
    const heading = document.getElementById('section-heading');
    function activate(btn) {
      buttons.forEach((b) => b.classList.toggle('active', b === btn));
      document.querySelectorAll('.tab-panel').forEach((p) => {
        p.classList.toggle('active', p.id === `tab-${btn.dataset.tab}`);
      });
      if (heading) heading.textContent = btn.textContent.trim();
    }
    buttons.forEach((b) => b.addEventListener('click', () => activate(b)));
    if (buttons.length) activate(buttons[0]);
  }

  function init(opts) {
    const options = Object.assign({ allowedRoles: null, tabs: true }, opts || {});
    const session = readSession();
    if (!session.token) {
      window.location.replace('/');
      return null;
    }
    const roles = session.user.roles || [];
    if (options.allowedRoles && !roles.some((r) => options.allowedRoles.includes(r))) {
      window.location.replace('/');
      return null;
    }

    document.querySelectorAll('[data-user-name]').forEach((el) => { el.textContent = session.user.fullName || 'User'; });
    document.querySelectorAll('[data-user-roles]').forEach((el) => { el.textContent = roles.join(', '); });
    document.querySelectorAll('[data-signout]').forEach((el) => el.addEventListener('click', signOut));

    if (options.tabs) setupTabs();
    setupChangePassword(session);

    async function api(path, fetchOpts = {}) {
      const headers = Object.assign({ Authorization: `Bearer ${session.token}` }, fetchOpts.headers || {});
      if (fetchOpts.body && !headers['Content-Type']) headers['Content-Type'] = 'application/json';
      const res = await fetch(path, Object.assign({}, fetchOpts, { headers }));
      if (res.status === 401) { signOut(); throw new Error('Session expired'); }
      const data = await res.json().catch(() => ({}));
      if (!res.ok) throw new Error(data.message || `Request failed (${res.status})`);
      return data;
    }

    return { user: session.user, token: session.token, api, signOut };
  }

  window.TTPortal = { init, signOut };
})();
