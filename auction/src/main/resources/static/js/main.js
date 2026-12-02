import {
  apiFetch,
  renderNavbar,
  formatMoney,
  formatCountdown,
  statusLabel,
  lotTypeLabel,
  formatDropInterval,
  getEffectiveLotPrice,
  escapeHtml,
  showToast
} from './api.js';

renderNavbar('home');
const grid = document.getElementById('lotsGrid');
const searchInput = document.getElementById('searchInput');
const sortSelect = document.getElementById('sortSelect');
const typeSelect = document.getElementById('typeSelect');
const refreshBtn = document.getElementById('refreshLotsBtn');
const resultsLabel = document.getElementById('resultsLabel');
let allLots = [];
let activeStatus = 'ALL';

async function loadLots() {
  refreshBtn?.classList.add('is-loading');
  try {
    allLots = (await apiFetch('/api/lots')) || [];
    renderStats();
    renderLots();
  } catch (err) {
    grid.innerHTML = `<div class="empty-state"><h3>Не удалось загрузить каталог</h3><p>${escapeHtml(err.message)}</p></div>`;
    showToast(err.message, 'error');
  } finally {
    refreshBtn?.classList.remove('is-loading');
  }
}

function renderStats() {
  const put = (id, value) => {
    const el = document.getElementById(id);
    if (el) el.textContent = value;
  };
  put('statTotal', allLots.length);
  put('statActive', allLots.filter(x => x.status === 'ACTIVE').length);
  put('statPlanned', allLots.filter(x => x.status === 'PLANNED').length);
}

function renderLots() {
  const query = (searchInput?.value || '').trim().toLowerCase();
  const sortBy = sortSelect?.value || 'ending';
  const selectedType = typeSelect?.value || 'ALL';

  let filtered = allLots.filter(lot => {
    const lotType = lot.type || 'ENGLISH';
    const matchesStatus = activeStatus === 'ALL' || lot.status === activeStatus;
    const matchesType = selectedType === 'ALL' || lotType === selectedType;
    const matchesQuery = `${lot.title || ''} ${lot.description || ''}`.toLowerCase().includes(query);
    return matchesStatus && matchesType && matchesQuery;
  });

  filtered.sort((a, b) => {
    if (sortBy === 'price_asc') return getEffectiveLotPrice(a) - getEffectiveLotPrice(b);
    if (sortBy === 'price_desc') return getEffectiveLotPrice(b) - getEffectiveLotPrice(a);
    if (sortBy === 'bids') return (b.bidCount || 0) - (a.bidCount || 0);
    const dateA = new Date(a.status === 'PLANNED' ? a.startsAt : a.endsAt).getTime();
    const dateB = new Date(b.status === 'PLANNED' ? b.startsAt : b.endsAt).getTime();
    return dateA - dateB;
  });

  if (resultsLabel) resultsLabel.textContent = `ПОКАЗАНО ${filtered.length} ИЗ ${allLots.length} ЛОТОВ`;
  if (!filtered.length) {
    grid.innerHTML = `<div class="empty-state"><h3>Ничего не найдено</h3><p>Попробуйте изменить фильтр или поисковый запрос.</p></div>`;
    return;
  }

  grid.innerHTML = filtered
    .map(lot => {
      const cover = lot.imageUrls?.[0];
      const isDutch = lot.type === 'DUTCH';
      const target = lot.status === 'PLANNED' ? lot.startsAt : lot.endsAt;
      const caption = lot.status === 'PLANNED' ? 'СТАРТ ЧЕРЕЗ' : lot.status === 'ACTIVE' ? 'ДО ЗАВЕРШЕНИЯ' : 'СТАТУС ТОРГОВ';
      const timer = ['PLANNED', 'ACTIVE'].includes(lot.status) ? formatCountdown(target) : statusLabel(lot.status);
      const effectivePrice = getEffectiveLotPrice(lot);
      const priceLabel = isDutch && lot.status === 'ACTIVE' ? 'ТЕКУЩАЯ ЦЕНА ВЫКУПА' : 'ТЕКУЩАЯ ЦЕНА';
      const dutchHint = isDutch
        ? `<div class="dutch-subhint">−${formatMoney(lot.priceDropStep)} / ${formatDropInterval(lot.dropIntervalSeconds)} · мин. ${formatMoney(lot.minPrice)}</div>`
        : '';

      return `<a href="/lot.html?id=${encodeURIComponent(lot.id)}" class="lot-card">
        <div class="lot-thumb">${cover ? `<img src="${escapeHtml(cover)}" alt="${escapeHtml(lot.title)}" loading="lazy">` : `<div class="lot-thumb-placeholder">AURELIA</div>`}
          <span class="status-badge status-${escapeHtml(lot.status)}">${statusLabel(lot.status)}</span>
          <span class="type-badge type-badge-${escapeHtml(lot.type || 'ENGLISH')}">${lotTypeLabel(lot.type)}</span>
        </div>
        <div class="lot-body">
          <div class="lot-overline"><span>ЛОТ / ${escapeHtml(String(lot.id).slice(0, 8).toUpperCase())}</span><span>${isDutch ? 'МГНОВЕННЫЙ ВЫКУП' : `${Number(lot.bidCount || 0)} СТАВОК`}</span></div>
          <h3 class="lot-title">${escapeHtml(lot.title)}</h3>
          <p class="lot-desc">${escapeHtml(lot.description || 'Описание этого предмета скоро появится.')}</p>
          <div class="lot-meta">
            <div>
              <div class="price-label">${priceLabel}</div>
              <div class="price-value" data-live-price="${escapeHtml(lot.id)}">${formatMoney(effectivePrice)}</div>
              ${dutchHint}
            </div>
            <div class="timer-box"><div class="price-label">${caption}</div><div class="timer-value" data-countdown="${escapeHtml(target || '')}" data-status="${escapeHtml(lot.status)}">${timer}</div></div>
          </div>
        </div>
      </a>`;
    })
    .join('');
}

document.querySelectorAll('[data-status]').forEach(button =>
  button.addEventListener('click', () => {
    activeStatus = button.dataset.status;
    document.querySelectorAll('[data-status]').forEach(x => x.classList.toggle('active', x === button));
    renderLots();
  })
);
searchInput?.addEventListener('input', renderLots);
sortSelect?.addEventListener('change', renderLots);
typeSelect?.addEventListener('change', renderLots);
refreshBtn?.addEventListener('click', loadLots);

setInterval(() => {
  const nowMs = Date.now();
  document.querySelectorAll('[data-countdown]').forEach(el => {
    el.textContent = ['PLANNED', 'ACTIVE'].includes(el.dataset.status) ? formatCountdown(el.dataset.countdown) : statusLabel(el.dataset.status);
  });
  document.querySelectorAll('[data-live-price]').forEach(el => {
    const lot = allLots.find(x => x.id === el.dataset.livePrice);
    if (lot && lot.type === 'DUTCH' && lot.status === 'ACTIVE') {
      el.textContent = formatMoney(getEffectiveLotPrice(lot, nowMs));
    }
  });
}, 1000);

loadLots();
