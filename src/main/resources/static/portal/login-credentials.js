/* Customer Login page: Username & Password sign-in for administrator-enrolled users with instant role redirect. */
(function () {
  const toggleBtn = document.getElementById('toggle-cred-mode');
  const credForm = document.getElementById('cred-login-form');
  const otpSections = ['purpose-tabs', 'otp-send-form', 'status-banner', 'otp-verify-section', 'profile-form', 'auth-complete-card']
    .map((id) => document.getElementById(id))
    .filter(Boolean);
  const userInput = document.getElementById('cred-username');
  const pwInput = document.getElementById('cred-password');
  const totpWrap = document.getElementById('cred-totp-wrap');
  const totpInput = document.getElementById('cred-totp');
  const userErr = document.getElementById('cred-username-error');
  const pwErr = document.getElementById('cred-password-error');
  const totpErr = document.getElementById('cred-totp-error');
  const loginBtn = document.getElementById('cred-login-btn');
  const statusEl = document.getElementById('cred-status');

  let credMode = false;
  const hiddenBefore = new Map();

  function setMode(next) {
    credMode = next;
    if (credMode) {
      otpSections.forEach((el) => {
        hiddenBefore.set(el, el.classList.contains('hidden'));
        el.classList.add('hidden');
      });
      credForm.classList.remove('hidden');
      toggleBtn.textContent = 'Customer? Sign in with Mobile OTP';
      userInput.focus();
    } else {
      credForm.classList.add('hidden');
      otpSections.forEach((el) => {
        if (hiddenBefore.get(el) === false) el.classList.remove('hidden');
      });
      toggleBtn.innerHTML = 'Have a username? Sign in with Username &amp; Password';
    }
  }

  toggleBtn.addEventListener('click', () => setMode(!credMode));

  function showError(el, msg) {
    el.textContent = msg;
    el.classList.remove('hidden');
  }

  function clearErrors() {
    [userErr, pwErr, totpErr, statusEl].forEach((el) => el.classList.add('hidden'));
  }

  function showStatus(kind, msg) {
    statusEl.textContent = msg;
    statusEl.classList.remove('hidden', 'bg-success-container', 'text-success', 'bg-error-container', 'text-error');
    statusEl.classList.add(kind === 'ok' ? 'bg-success-container' : 'bg-error-container',
      kind === 'ok' ? 'text-success' : 'text-error');
  }

  userInput.addEventListener('input', () => userErr.classList.add('hidden'));
  pwInput.addEventListener('input', () => pwErr.classList.add('hidden'));
  totpInput.addEventListener('input', () => {
    totpInput.value = totpInput.value.replace(/\D/g, '').slice(0, 6);
    totpErr.classList.add('hidden');
  });

  credForm.addEventListener('submit', async (e) => {
    e.preventDefault();
    clearErrors();
    let valid = true;
    if (!userInput.value.trim()) { showError(userErr, 'Missing Username'); valid = false; }
    if (!pwInput.value) { showError(pwErr, 'Missing Password'); valid = false; }
    const needsTotp = !totpWrap.classList.contains('hidden');
    if (needsTotp && totpInput.value.length !== 6) { showError(totpErr, 'Invalid TOTP'); valid = false; }
    if (!valid) return;

    loginBtn.disabled = true;
    loginBtn.textContent = 'Signing in...';
    try {
      const res = await fetch('/api/v1/auth/login/credentials', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          username: userInput.value.trim(),
          password: pwInput.value,
          totp: needsTotp ? totpInput.value : null
        })
      });
      const data = await res.json().catch(() => ({}));

      if (!res.ok) {
        if (data.code === 'ERR-AUTH-MFA_REQUIRED') {
          totpWrap.classList.remove('hidden');
          totpInput.focus();
          showStatus('err', 'Enter the 6-digit code from your Authenticator app');
        } else if (data.code === 'ERR-AUTH-OTP_INVALID') {
          totpInput.value = '';
          totpInput.focus();
          showError(totpErr, 'Invalid TOTP');
        } else if (data.code === 'ERR-AUTH-ACCOUNT_INACTIVE') {
          showStatus('err', 'Account is deactivated');
        } else {
          showStatus('err', 'Invalid username or password');
        }
        return;
      }

      const sessionUser = {
        userId: data.userId,
        username: data.username,
        fullName: data.fullName,
        roles: data.roles || [],
        mustChangePassword: !!data.mustChangePassword,
        partnerApiKey: data.partnerApiKey || null
      };
      sessionStorage.setItem('transtrack_portal_token', data.accessToken);
      sessionStorage.setItem('transtrack_portal_user', JSON.stringify(sessionUser));
      if (sessionUser.roles.some((r) => r.startsWith('ADMIN_'))) {
        sessionStorage.setItem('transtrack_admin_token', data.accessToken);
        sessionStorage.setItem('transtrack_admin_user', JSON.stringify(sessionUser));
      }

      if (!data.redirectUrl || data.redirectUrl === '/') {
        showStatus('ok', 'Signed in successfully');
        return;
      }
      window.location.replace(data.redirectUrl);
    } catch (_) {
      showStatus('err', 'Unable to reach server');
    } finally {
      loginBtn.disabled = false;
      loginBtn.textContent = 'Sign In';
    }
  });
})();
