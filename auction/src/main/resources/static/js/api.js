const TOKEN_KEYS = {
  access: 'auction_access_token',
  refresh: 'auction_refresh_token'
};

export function getAccessToken() {
  return sessionStorage.getItem(TOKEN_KEYS.access);
}

export function getRefreshToken() {
  return sessionStorage.getItem(TOKEN_KEYS.refresh);
}

export function setTokens(accessToken, refreshToken) {
  if (accessToken) sessionStorage.setItem(TOKEN_KEYS.access, accessToken);
  if (refreshToken) sessionStorage.setItem(TOKEN_KEYS.refresh, refreshToken);
}

export function clearTokens() {
  sessionStorage.removeItem(TOKEN_KEYS.access);
  sessionStorage.removeItem(TOKEN_KEYS.refresh);
}

export function parseJwtPayload(token) {
  try {
    if (!token) return null;
    const base64Url = token.split('.')[1];
    const base64 = base64Url.replace(/-/g, '+').replace(/_/g, '/');
    const json = decodeURIComponent(
      atob(base64)
        .split('')
        .map(c => '%' + ('00' + c.charCodeAt(0).toString(16)).slice(-2))
        .join('')
    );
    return JSON.parse(json);
  } catch {
    return null;
  }
}

export function getCurrentUser() {
  const token = getAccessToken();
  const payload = parseJwtPayload(token);
  if (!payload) return null;
  if (payload.exp && payload.exp * 1000 < Date.now()) {
    return null;
  }
  const roles = payload.roles || payload.authorities || (payload.role ? [payload.role] : []);
  const isAdmin = Array.isArray(roles)
    ? roles.some(r => String(r).includes('ADMIN'))
    : String(roles).includes('ADMIN');

  const id = payload.sub || payload.userId || '';
  const displayName = payload.displayName || payload.name || payload.email || 'Пользователь';

  return {
    id,
    displayName,
    email: payload.email || '',
    role: isAdmin ? 'ADMIN' : 'USER',
    isAdmin
  };
}

let refreshPromise = null;

async function tryRefreshToken() {
  const refreshToken = getRefreshToken();
  if (!refreshToken) return false;

  if (!refreshPromise) {
    refreshPromise = fetch('/api/auth/refresh', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ refreshToken })
    })
      .then(async res => {
        if (!res.ok) throw new Error('Refresh failed');
        const data = await res.json();
        setTokens(data.accessToken, data.refreshToken);
        return true;
      })
      .catch(() => {
        clearTokens();
        return false;
      })
      .finally(() => {
        refreshPromise = null;
      });
  }

  return refreshPromise;
}

export async function apiFetch(url, options = {}, retry = true) {
  const headers = new Headers(options.headers || {});
  const token = getAccessToken();

  if (token) {
    headers.set('Authorization', `Bearer ${token}`);
  }

  if (options.body && !(options.body instanceof FormData) && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }

  const response = await fetch(url, { ...options, headers });

  if (response.status === 401 && retry && getRefreshToken()) {
    const refreshed = await tryRefreshToken();
    if (refreshed) {
      return apiFetch(url, options, false);
    }
  }

  if (response.status === 204) {
    return null;
  }

  const contentType = response.headers.get('content-type') || '';
  const data = contentType.includes('application/json')
    ? await response.json().catch(() => null)
    : await response.text().catch(() => null);

  if (!response.ok) {
    const message =
      (data && (data.error || data.message)) ||
      (typeof data === 'string' && data) ||
      `Ошибка запроса (${response.status})`;
    const err = new Error(message);
    err.status = response.status;
    throw err;
  }

  return data;
}

export function showToast(message, type = 'success') {
  let container = document.querySelector('.toast-container');
  if (!container) {
    container = document.createElement('div');
    container.className = 'toast-container';
    document.body.appendChild(container);
  }
  const toast = document.createElement('div');
  toast.className = `toast ${type}`;
  toast.textContent = message;
  container.appendChild(toast);
  setTimeout(() => {
    toast.style.opacity = '0';
    toast.style.transform = 'translateY(8px)';
    toast.style.transition = 'all 0.2s';
    setTimeout(() => toast.remove(), 220);
  }, 3500);
}

export function renderNavbar(activePage = '') {
  const header = document.getElementById('navbar');
  if (!header) return;

  const user = getCurrentUser();
  header.innerHTML = `
    <div class="container navbar-inner">
      <a href="/index.html" class="brand">
        <span class="brand-mark">A</span>
        <span>AURELIA <i>AUCTION</i></span>
      </a>
      <nav class="nav-links">
        <a href="/index.html" class="nav-link ${activePage === 'home' ? 'active' : ''}">Лоты</a>
        ${user?.isAdmin ? `<a href="/admin.html" class="nav-link ${activePage === 'admin' ? 'active' : ''}">Админ-панель</a>` : ''}
        ${
          user
            ? `
              <span class="user-pill">
                <span>${escapeHtml(user.displayName)}</span>
                <span class="role-tag">${user.role}</span>
              </span>
              <button id="logoutBtn" class="btn btn-secondary btn-sm">Выйти</button>
            `
            : `<a href="/login.html" class="btn btn-primary btn-sm">Войти / Регистрация</a>`
        }
      </nav>
    </div>
  `;

  const logoutBtn = document.getElementById('logoutBtn');
  if (logoutBtn) {
    logoutBtn.addEventListener('click', () => {
        const refreshToken = getRefreshToken();
        fetch('/api/auth/out', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ refreshToken })
        }).then(()=>{
            clearTokens();
            window.location.href = '/index.html';
        })

    });
  }
}

export function formatMoney(value) {
  if (value === null || value === undefined) return '0.00 $';
  return new Intl.NumberFormat('ru-RU', {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2
  }).format(Number(value)) + ' $';
}

export function formatCountdown(targetIso) {
  if (!targetIso) return '—';
  const diff = new Date(targetIso).getTime() - Date.now();
  if (diff <= 0) return 'Завершён';

  const totalSec = Math.floor(diff / 1000);
  const days = Math.floor(totalSec / 86400);
  const hours = Math.floor((totalSec % 86400) / 3600);
  const minutes = Math.floor((totalSec % 3600) / 60);
  const seconds = totalSec % 60;

  const pad = n => String(n).padStart(2, '0');
  return days > 0
    ? `${days}д ${pad(hours)}:${pad(minutes)}:${pad(seconds)}`
    : `${pad(hours)}:${pad(minutes)}:${pad(seconds)}`;
}

export function formatDateTime(iso) {
  if (!iso) return '—';
  return new Date(iso).toLocaleString('ru-RU', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit'
  });
}

export function statusLabel(status) {
  const map = {
    PLANNED: 'Запланирован',
    ACTIVE: 'Идут торги',
    ENDED: 'Завершён',
    SOLD: 'Продан',
    CANCELLED: 'Отменён'
  };
  return map[status] || status;
}

export function lotTypeLabel(type) {
  if (type === 'DUTCH') return 'Голландский';
  return 'Английский';
}

export function formatDropInterval(seconds) {
  const sec = Number(seconds || 0);
  if (!sec) return '—';
  if (sec < 60) return `${sec} сек`;
  if (sec % 3600 === 0) return `${sec / 3600} ч`;
  if (sec % 60 === 0) return `${sec / 60} мин`;
  const min = Math.floor(sec / 60);
  const rem = sec % 60;
  return `${min} мин ${rem} сек`;
}

export function getEffectiveLotPrice(lot, nowMs = Date.now()) {
  if (!lot) return 0;
  const fallback = Number(lot.currentPrice ?? lot.startPrice ?? 0);
  if (lot.type !== 'DUTCH' || lot.status !== 'ACTIVE') {
    return fallback;
  }

  const startPrice = Number(lot.startPrice ?? 0);
  const startsAtMs = lot.startsAt ? new Date(lot.startsAt).getTime() : 0;
  const step = Number(lot.priceDropStep ?? 0);
  const intervalSec = Number(lot.dropIntervalSeconds ?? 0);

  if (!startsAtMs || nowMs <= startsAtMs || step <= 0 || intervalSec <= 0) {
    return startPrice;
  }

  const elapsedSec = Math.floor((nowMs - startsAtMs) / 1000);
  const intervalsPassed = Math.floor(elapsedSec / intervalSec);
  if (intervalsPassed <= 0) {
    return startPrice;
  }

  let price = startPrice - step * intervalsPassed;
  if (lot.minPrice !== null && lot.minPrice !== undefined) {
    price = Math.max(price, Number(lot.minPrice));
  }
  return Math.max(0, Number(price.toFixed(2)));
}

export function getNextDutchDropCountdown(lot, nowMs = Date.now()) {
  if (!lot || lot.type !== 'DUTCH' || lot.status !== 'ACTIVE') return null;

  const current = getEffectiveLotPrice(lot, nowMs);
  const minPrice = lot.minPrice !== null && lot.minPrice !== undefined ? Number(lot.minPrice) : null;
  if (minPrice !== null && current <= minPrice) {
    return 'Достигнута мин. цена';
  }

  const startsAtMs = lot.startsAt ? new Date(lot.startsAt).getTime() : 0;
  const intervalMs = Number(lot.dropIntervalSeconds ?? 0) * 1000;
  if (!startsAtMs || intervalMs <= 0) return null;

  if (nowMs < startsAtMs) {
    return formatCountdown(lot.startsAt);
  }

  const elapsedMs = nowMs - startsAtMs;
  const remMs = intervalMs - (elapsedMs % intervalMs);
  const remSec = Math.ceil(remMs / 1000);
  if (remSec < 60) return `${remSec} сек`;
  const min = Math.floor(remSec / 60);
  const sec = remSec % 60;
  return `${min}:${String(sec).padStart(2, '0')}`;
}

export function escapeHtml(str) {
  if (str === null || str === undefined) return '';
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#039;');
}
