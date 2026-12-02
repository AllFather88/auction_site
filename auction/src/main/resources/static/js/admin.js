import {
  apiFetch,
  renderNavbar,
  getCurrentUser,
  formatMoney,
  formatDateTime,
  statusLabel,
  lotTypeLabel,
  formatDropInterval,
  getEffectiveLotPrice,
  escapeHtml,
  showToast
} from './api.js';

renderNavbar('admin');

const user = getCurrentUser();
if (!user || !user.isAdmin) {
  showToast('Доступ только для администраторов', 'error');
}

const createForm = document.getElementById('createLotForm');
const lotTypeSelect = document.getElementById('lotType');
const dutchFields = document.getElementById('dutchFields');
const lotMinPriceInput = document.getElementById('lotMinPrice');
const lotPriceDropStepInput = document.getElementById('lotPriceDropStep');
const lotDropIntervalInput = document.getElementById('lotDropInterval');

const lotsTableBody = document.getElementById('adminLotsBody');
const editModal = document.getElementById('editModal');
const editForm = document.getElementById('editLotForm');
const cancelEditBtn = document.getElementById('cancelEditBtn');

function toLocalInputString(date) {
  const pad = n => String(n).padStart(2, '0');
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

function setDefaultDates() {
  const now = new Date();
  const startDefault = new Date(now.getTime() + 5 * 60 * 1000);
  const endDefault = new Date(now.getTime() + 24 * 60 * 60 * 1000);
  if (document.getElementById('lotStartsAt')) {
    document.getElementById('lotStartsAt').value = toLocalInputString(startDefault);
  }
  if (document.getElementById('lotEndsAt')) {
    document.getElementById('lotEndsAt').value = toLocalInputString(endDefault);
  }
}

function syncDutchFieldsVisibility() {
  const isDutch = lotTypeSelect?.value === 'DUTCH';
  if (dutchFields) {
    dutchFields.style.display = isDutch ? 'block' : 'none';
  }
  if (lotMinPriceInput) lotMinPriceInput.required = isDutch;
  if (lotPriceDropStepInput) lotPriceDropStepInput.required = isDutch;
  if (lotDropIntervalInput) lotDropIntervalInput.required = isDutch;
}

lotTypeSelect?.addEventListener('change', syncDutchFieldsVisibility);
setDefaultDates();
syncDutchFieldsVisibility();

let adminLots = [];
async function getMaxBid(lotId) {
    try {

        const bids = await apiFetch(`/api/lots/${encodeURIComponent(lotId)}/bids`)
            .catch(() => []);


        if (!Array.isArray(bids) || bids.length === 0) {
            return null;
        }


        const maxBid = bids.reduce((max, current) => {
            return current.amount > max.amount ? current : max;
        });
        return maxBid;


    } catch (e) {
        console.error('Ошибка при получении ставок:', e);
        return null;
    }
}

async function loadAdminLots() {
  try {
    lotsTableBody.innerHTML = `<tr><td colspan="6" style="text-align:center; color: var(--muted);">Загрузка...</td></tr>`;
    adminLots = (await apiFetch('/api/admin/lots')) || [];
    renderAdminTable();
  } catch (err) {
    lotsTableBody.innerHTML = `<tr><td colspan="6" style="text-align:center; color: #fca5a5;">${escapeHtml(err.message)}</td></tr>`;
  }
}

function renderAdminTable() {
  if (!adminLots.length) {
    lotsTableBody.innerHTML = `<tr><td colspan="6" style="text-align:center; color: var(--muted);">Лотов пока нет</td></tr>`;
    return;
  }

  lotsTableBody.innerHTML = adminLots
    .map( lot => {
      const thumb = lot.imageUrls && lot.imageUrls[0];
      const isDutch = lot.type === 'DUTCH';
      const canEdit = lot.status === 'PLANNED';
      const canCancel = lot.status === 'PLANNED' || lot.status === 'ACTIVE';
      const canMarkSold = lot.status === 'ENDED' && Boolean(lot.currentWinnerId);
      const canDelete = lot.status === 'PLANNED' || lot.status === 'CANCELLED';
      const isFinished = lot.status === 'SOLD' || lot.status === 'ENDED';
      const winnerLabel = lot.winnerDisplayName || (lot.currentWinnerId ? 'Участник' : '');
      const winnerEmail = lot.userDisplayName || '';
      const displayPrice = getEffectiveLotPrice(lot);

      const dutchMeta = isDutch
        ? `<div style="font-size:0.74rem; color:var(--dim); margin-top:2px;">Мин: ${formatMoney(lot.minPrice)} · −${formatMoney(lot.priceDropStep)} / ${formatDropInterval(lot.dropIntervalSeconds)}</div>`
        : '';

      return `
        <tr>
          <td>
            <div style="display:flex; align-items:center; gap:10px;">
              ${
                thumb
                  ? `<img src="${escapeHtml(thumb)}" style="width:44px; height:44px; object-fit:cover; border-radius:8px;">`
                  : `<div style="width:44px; height:44px; border-radius:8px; background:var(--panel-2); display:grid; place-items:center; font-size:0.7rem; color:var(--dim);">Фото</div>`
              }
              <div>
                <a href="/lot.html?id=${encodeURIComponent(lot.id)}" style="font-weight:600; color:var(--text);">${escapeHtml(lot.title)}</a>
                <div style="display:flex; align-items:center; gap:8px; margin-top:4px; flex-wrap:wrap;">
                  <span class="type-badge inline type-badge-${escapeHtml(lot.type || 'ENGLISH')}">${lotTypeLabel(lot.type)}</span>
                  <span style="font-size:0.76rem; color:var(--dim);">Ставок: ${lot.bidCount ?? 0}</span>
                </div>
                
              </div>
            </div>
          </td>
          <td><span class="status-badge status-${escapeHtml(lot.status)}" style="position:static;">${statusLabel(lot.status)}</span></td>
          <td>
            <div style="font-weight:700; color:var(--gold-light);">${formatMoney(displayPrice)}</div>
            <div style="font-size:0.75rem; color:var(--dim);">Старт: ${formatMoney(lot.startPrice)}</div>
            ${dutchMeta}
          </td>
          <td style="font-size:0.8rem; color:var(--muted);">
            <div>С: ${formatDateTime(lot.startsAt)}</div>
            <div>По: ${formatDateTime(lot.endsAt)}</div>
          </td>
          <td>
            <label class="btn btn-secondary btn-sm" style="cursor:pointer;">
              + Фото
              <input type="file" accept="image/*" multiple data-upload-id="${escapeHtml(lot.id)}" style="display:none;">
            </label>
          </td>
          <td>
            <div style="display:flex; gap:6px; flex-wrap:wrap;">
              ${canEdit ? `<button class="btn btn-secondary btn-sm" data-edit-id="${escapeHtml(lot.id)}">Изменить</button>` : ''}
              ${canMarkSold ? `<button class="btn btn-primary btn-sm" data-sold-id="${escapeHtml(lot.id)}">Продан</button>` : ''}
              ${canCancel ? `<button class="btn btn-secondary btn-sm" data-cancel-id="${escapeHtml(lot.id)}">Отменить</button>` : ''}
              ${canDelete ? `<button class="btn btn-danger btn-sm" data-delete-id="${escapeHtml(lot.id)}">Удалить</button>` : ''}
            </div>
          </td>
        </tr>
      `;
    })
    .join('');

  document.querySelectorAll('[data-upload-id]').forEach(input => {
    input.addEventListener('change', async () => {
      if (!input.files || !input.files.length) return;
      const id = input.dataset.uploadId;
      const fd = new FormData();
      for (const file of input.files) {
        fd.append('files', file);
      }
      try {
        showToast('Загрузка изображений...');
        await apiFetch(`/api/admin/lots/${encodeURIComponent(id)}/images`, {
          method: 'POST',
          body: fd
        });
        showToast('Изображения загружены!');
        await loadAdminLots();
      } catch (err) {
        showToast(err.message, 'error');
      } finally {
        input.value = '';
      }
    });
  });

  document.querySelectorAll('[data-edit-id]').forEach(btn => {
    btn.addEventListener('click', () => {
      const lot = adminLots.find(l => l.id === btn.dataset.editId);
      if (!lot) return;
      document.getElementById('editLotId').value = lot.id;
      document.getElementById('editTitle').value = lot.title || '';
      document.getElementById('editDescription').value = lot.description || '';
      document.getElementById('editStartPrice').value = lot.startPrice;
      document.getElementById('editStartsAt').value = toLocalInputString(new Date(lot.startsAt));
      document.getElementById('editEndsAt').value = toLocalInputString(new Date(lot.endsAt));
      editModal.style.display = 'grid';
    });
  });

  document.querySelectorAll('[data-sold-id]').forEach(btn => {
    btn.addEventListener('click', async () => {
      if (!confirm('Подтвердить продажу лота победителю?')) return;
      try {
        await apiFetch(`/api/admin/lots/${encodeURIComponent(btn.dataset.soldId)}/sold`, {
          method: 'POST'
        });
        showToast('Лот отмечен как проданный');
        await loadAdminLots();
      } catch (err) {
        showToast(err.message, 'error');
      }
    });
  });

  document.querySelectorAll('[data-cancel-id]').forEach(btn => {
    btn.addEventListener('click', async () => {
      if (!confirm('Отменить этот лот?')) return;
      try {
        await apiFetch(`/api/admin/lots/${encodeURIComponent(btn.dataset.cancelId)}/cancel`, {
          method: 'POST'
        });
        showToast('Лот отменён');
        await loadAdminLots();
      } catch (err) {
        showToast(err.message, 'error');
      }
    });
  });

  document.querySelectorAll('[data-delete-id]').forEach(btn => {
    btn.addEventListener('click', async () => {
      if (!confirm('Удалить лот безвозвратно?')) return;
      try {
        await apiFetch(`/api/admin/lots/${encodeURIComponent(btn.dataset.deleteId)}`, {
          method: 'DELETE'
        });
        showToast('Лот удалён');
        await loadAdminLots();
      } catch (err) {
        showToast(err.message, 'error');
      }
    });
  });
}

createForm?.addEventListener('submit', async e => {
  e.preventDefault();
  const btn = createForm.querySelector('button[type="submit"]');
  btn.disabled = true;

  try {
    const type = lotTypeSelect?.value || 'ENGLISH';
    const startPrice = Number(document.getElementById('lotStartPrice').value);

    const payload = {
      type,
      title: document.getElementById('lotTitle').value.trim(),
      description: document.getElementById('lotDescription').value.trim(),
      imageUrls: [],
      startPrice,
      startsAt: new Date(document.getElementById('lotStartsAt').value).toISOString(),
      endsAt: new Date(document.getElementById('lotEndsAt').value).toISOString()
    };

    if (type === 'DUTCH') {
      const minPrice = Number(lotMinPriceInput.value);
      const priceDropStep = Number(lotPriceDropStepInput.value);
      const dropIntervalSeconds = Number(lotDropIntervalInput.value);

      if (!minPrice || minPrice >= startPrice) {
        throw new Error('Минимальная цена должна быть меньше стартовой цены');
      }
      if (!priceDropStep || priceDropStep <= 0) {
        throw new Error('Шаг снижения цены должен быть больше 0');
      }
      if (!Number.isInteger(dropIntervalSeconds) || dropIntervalSeconds <= 0) {
        throw new Error('Интервал снижения должен быть целым числом секунд больше 0');
      }

      payload.minPrice = minPrice;
      payload.priceDropStep = priceDropStep;
      payload.dropIntervalSeconds = dropIntervalSeconds;
    }

    const created = await apiFetch('/api/admin/lots', {
      method: 'POST',
      body: JSON.stringify(payload)
    });

    const filesInput = document.getElementById('lotImages');
    if (filesInput && filesInput.files && filesInput.files.length > 0) {
      const fd = new FormData();
      for (const file of filesInput.files) {
        fd.append('files', file);
      }
      await apiFetch(`/api/admin/lots/${encodeURIComponent(created.id)}/images`, {
        method: 'POST',
        body: fd
      });
    }

    createForm.reset();
    if (lotTypeSelect) lotTypeSelect.value = 'ENGLISH';
    syncDutchFieldsVisibility();
    setDefaultDates();
    showToast('Лот успешно создан!');
    await loadAdminLots();
  } catch (err) {
    showToast(err.message, 'error');
  } finally {
    btn.disabled = false;
  }
});

cancelEditBtn?.addEventListener('click', () => {
  editModal.style.display = 'none';
});

editForm?.addEventListener('submit', async e => {
  e.preventDefault();
  const id = document.getElementById('editLotId').value;
  const lot = adminLots.find(l => l.id === id);

  try {
    const rawKeys = (lot?.imageUrls || []).map(url => {
      const idx = url.indexOf('lots/');
      return idx >= 0 ? url.slice(idx) : url;
    });

    const payload = {
      title: document.getElementById('editTitle').value.trim(),
      description: document.getElementById('editDescription').value.trim(),
      imageUrls: rawKeys,
      startPrice: Number(document.getElementById('editStartPrice').value),
      startsAt: new Date(document.getElementById('editStartsAt').value).toISOString(),
      endsAt: new Date(document.getElementById('editEndsAt').value).toISOString()
    };

    await apiFetch(`/api/admin/lots/${encodeURIComponent(id)}`, {
      method: 'PUT',
      body: JSON.stringify(payload)
    });

    editModal.style.display = 'none';
    showToast('Изменения сохранены');
    await loadAdminLots();
  } catch (err) {
    showToast(err.message, 'error');
  }
});

loadAdminLots();
