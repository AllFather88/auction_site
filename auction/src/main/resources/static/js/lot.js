import {
  apiFetch,
  renderNavbar,
  getCurrentUser,
  formatMoney,
  formatCountdown,
  formatDateTime,
  statusLabel,
  lotTypeLabel,
  formatDropInterval,
  getEffectiveLotPrice,
  getNextDutchDropCountdown,
  escapeHtml,
  showToast
} from './api.js';

renderNavbar('home');

const params = new URLSearchParams(location.search);
const lotId = params.get('id');
const container = document.getElementById('lotContainer');

let currentLot = null;
let currentBids = [];
let selectedImageIndex = 0;
let eventSource = null;
let lastRenderedDutchPrice = null;

if (!lotId) {
  container.innerHTML = `
    <div class="empty-state">
      <h3>Лот не найден</h3>
      <p><a href="/index.html">Вернуться в каталог</a></p>
    </div>
  `;
} else {
  init();
}

async function init() {
  await refreshAll();
  connectSse();

  setInterval(() => {
    if (!currentLot) return;

    const timer = document.getElementById('detailTimer');
    if (timer) {
      timer.textContent = formatCountdown(
        currentLot.status === 'PLANNED'
          ? currentLot.startsAt
          : currentLot.endsAt
      );
    }

    if (currentLot.type === 'DUTCH' && currentLot.status === 'ACTIVE') {
      const livePrice = getEffectiveLotPrice(currentLot);
      const priceEl = document.getElementById('detailPrice');
      if (priceEl) {
        priceEl.textContent = formatMoney(livePrice);
      }

      const nextDropEl = document.getElementById('dutchNextDrop');
      if (nextDropEl) {
        nextDropEl.textContent = getNextDutchDropCountdown(currentLot) || '—';
      }

      const buyoutBtn = document.getElementById('dutchBuyoutBtn');
      if (buyoutBtn) {
        buyoutBtn.textContent = `Выкупить за ${formatMoney(livePrice)} ↗`;
      }

      const bidInput = document.getElementById('bidAmountInput');
      const minLabel = document.getElementById('dutchMinLabel');
      const formattedMin = livePrice.toFixed(2);
      if (minLabel) {
        minLabel.textContent = `Сумма предложения · минимум ${formatMoney(livePrice)}`;
      }
      if (bidInput) {
        bidInput.min = formattedMin;
        bidInput.placeholder = formattedMin;
        if (!bidInput.value || Number(bidInput.value) === lastRenderedDutchPrice) {
          bidInput.value = formattedMin;
        }
      }
      lastRenderedDutchPrice = livePrice;
    }
  }, 1000);

  window.addEventListener(
    'beforeunload',
    () => eventSource?.close(),
    { once: true }
  );
}

async function refreshAll(silent = false) {
  try {
    const [lot, bids] = await Promise.all([
      apiFetch(`/api/lots/${encodeURIComponent(lotId)}`),
      apiFetch(`/api/lots/${encodeURIComponent(lotId)}/bids`)
        .catch(() => [])
    ]);

    currentLot = lot;
    currentBids = bids || [];

    renderPage();
  } catch (err) {
    if (!silent) {
      container.innerHTML = `
        <div class="empty-state">
          <h3>Не удалось открыть лот</h3>
          <p>${escapeHtml(err.message)}</p>
          <a href="/index.html" class="btn btn-secondary">
            Вернуться в каталог
          </a>
        </div>
      `;
    }
  }
}

function connectSse() {
  if (!window.EventSource) return;

  eventSource?.close();

  eventSource = new EventSource(
    `/api/lots/${encodeURIComponent(lotId)}/stream`
  );

  eventSource.addEventListener('lot', event => {
    try {
      currentLot = JSON.parse(event.data);
      renderPage();
    } catch {
      refreshAll(true);
    }
  });

  eventSource.addEventListener('bid', event => {
    try {
      const payload = JSON.parse(event.data);

      if (payload.lot) {
        currentLot = payload.lot;
      }

      refreshBids().finally(renderPage);
    } catch {
      refreshAll(true);
    }
  });

  eventSource.onerror = () => {
    refreshAll(true);
  };
}

async function refreshBids() {
  try {
    currentBids = (
      await apiFetch(`/api/lots/${encodeURIComponent(lotId)}/bids`)
    ) || [];
  } catch {
    // История ставок останется в последнем известном состоянии.
  }
}

function resolveBidDisplayName(bid) {
  return bid?.userDisplayName || 'Участник';
}

function renderPage() {
  if (!currentLot) return;

  const lot = currentLot;
  const bids = [...currentBids].sort((a, b) => b.amount - a.amount);
  const user = getCurrentUser();
  const images = lot.imageUrls || [];
  const isDutch = lot.type === 'DUTCH';

  if (selectedImageIndex >= images.length) {
    selectedImageIndex = 0;
  }

  const effectivePrice = getEffectiveLotPrice(lot);
  lastRenderedDutchPrice = effectivePrice;

  const minNextBid = isDutch
    ? effectivePrice.toFixed(2)
    : (effectivePrice + 1).toFixed(2);

  const targetDate = lot.status === 'PLANNED'
    ? lot.startsAt
    : lot.endsAt;

  const isActive = lot.status === 'ACTIVE';
  const isFinished = lot.status === 'SOLD' || lot.status === 'ENDED';

  const topBid = bids[0];

  const hasWinner = Boolean(
    lot.currentWinnerId ||
    lot.winnerDisplayName ||
    topBid
  );

  const leaderName =
    lot.winnerDisplayName ||
    (topBid ? resolveBidDisplayName(topBid) : null) ||
    (lot.currentWinnerId ? 'Участник' : null);

  const preservedInput =
    document.getElementById('bidAmountInput')?.value || (isDutch ? minNextBid : '');

  container.innerHTML = `
    <a href="/index.html" class="back-link">
      ← &nbsp; Назад к каталогу
    </a>

    <div class="detail-grid">
      <div>
        <div class="gallery-main">
          ${
            images.length
              ? `
                <img
                  id="mainLotImage"
                  src="${escapeHtml(images[selectedImageIndex])}"
                  alt="${escapeHtml(lot.title)}"
                >
              `
              : `
                <div class="lot-thumb-placeholder">
                  AURELIA COLLECTION
                </div>
              `
          }
        </div>

        ${
          images.length > 1
            ? `
              <div class="gallery-thumbs">
                ${images.map((url, i) => `
                  <img
                    src="${escapeHtml(url)}"
                    class="${i === selectedImageIndex ? 'active' : ''}"
                    data-img-idx="${i}"
                    alt="Фото ${i + 1}"
                  >
                `).join('')}
              </div>
            `
            : ''
        }

        <section class="panel detail-description">
          <h3>Об этом предмете</h3>

          <p>
            ${escapeHtml(
              lot.description ||
              'Описание этого предмета пока не добавлено.'
            )}
          </p>

          <div class="detail-dates">
            <div>
              <span>Тип аукциона</span>
              <strong>${lotTypeLabel(lot.type)}</strong>
            </div>

            <div>
              <span>Стартовая цена</span>
              <strong>${formatMoney(lot.startPrice)}</strong>
            </div>

            ${
              isDutch
                ? `
                  <div>
                    <span>Минимальная цена</span>
                    <strong>${formatMoney(lot.minPrice)}</strong>
                  </div>

                  <div>
                    <span>Снижение цены</span>
                    <strong>−${formatMoney(lot.priceDropStep)} каждые ${formatDropInterval(lot.dropIntervalSeconds)}</strong>
                  </div>
                `
                : ''
            }

            <div>
              <span>Начало торгов</span>
              <strong>${formatDateTime(lot.startsAt)}</strong>
            </div>

            <div>
              <span>Завершение торгов</span>
              <strong>${formatDateTime(lot.endsAt)}</strong>
            </div>

            <div>
              <span>Количество ставок</span>
              <strong>${lot.bidCount ?? bids.length}</strong>
            </div>
          </div>
        </section>
      </div>

      <div>
        <section class="panel detail-panel">
          <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;flex-wrap:wrap">
            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap">
              <span
                class="status-badge status-${escapeHtml(lot.status)}"
                style="position:static"
              >
                ${statusLabel(lot.status)}
              </span>

              <span class="type-badge inline type-badge-${escapeHtml(lot.type || 'ENGLISH')}">
                ${lotTypeLabel(lot.type)}
              </span>
            </div>

            <span class="detail-id">
              LOT / ${escapeHtml(String(lot.id).slice(0, 10).toUpperCase())}
            </span>
          </div>

          <h1 class="detail-title">
            ${escapeHtml(lot.title)}
          </h1>

          <div class="live-indicator">
            <span class="live-dot"></span>
            LIVE AUCTION UPDATES
          </div>

          <div class="detail-prices">
            <div>
              <div class="price-label">${isDutch && isActive ? 'ТЕКУЩАЯ ЦЕНА ВЫКУПА' : 'ТЕКУЩАЯ СТАВКА'}</div>
              <div id="detailPrice" class="detail-price">
                ${formatMoney(effectivePrice)}
              </div>
            </div>

            <div>
              <div class="price-label">
                ${lot.status === 'PLANNED'
                  ? 'ДО НАЧАЛА'
                  : 'ДО ЗАВЕРШЕНИЯ'}
              </div>

              <div id="detailTimer" class="detail-timer">
                ${formatCountdown(targetDate)}
              </div>
            </div>
          </div>

          ${
            isDutch
              ? `
                <div class="dutch-box">
                  <div class="dutch-box-row">
                    <span>Механика торгов</span>
                    <strong>Цена снижается на ${formatMoney(lot.priceDropStep)} / ${formatDropInterval(lot.dropIntervalSeconds)}</strong>
                  </div>
                  <div class="dutch-box-row">
                    <span>Порог снижения</span>
                    <strong>${formatMoney(lot.minPrice)}</strong>
                  </div>
                  ${
                    isActive
                      ? `
                        <div class="dutch-box-row">
                          <span>Следующее снижение через</span>
                          <strong id="dutchNextDrop">${getNextDutchDropCountdown(lot) || '—'}</strong>
                        </div>
                      `
                      : ''
                  }
                </div>
              `
              : ''
          }

          <div class="detail-stats">
            <span>${lot.bidCount ?? bids.length} ставок</span>

            <span>
              ${
                hasWinner
                  ? (
                      user && user.id === lot.currentWinnerId
                        ? (isDutch ? `Вы выкупили лот (${escapeHtml(leaderName || 'Вы')})` : `Вы лидируете (${escapeHtml(leaderName || 'Вы')})`)
                        : `${isDutch ? 'Покупатель' : 'Лидер'}: ${escapeHtml(leaderName || 'Участник')}`
                    )
                  : (isDutch ? 'Лот ещё не выкуплен' : 'Ставок пока нет')
              }
            </span>
          </div>

          ${
            isFinished
              ? hasWinner
                ? `
                  <div class="bid-notice" style="margin-bottom:14px">
                    <div>
                      Победитель лота:
                      <strong>
                        ${escapeHtml(leaderName || 'Участник')}
                      </strong>
                    </div>
                  </div>
                `
                : `
                  <div class="bid-notice" style="margin-bottom:14px">
                    Торги завершены без ставок.
                  </div>
                `
              : ''
          }

          ${
            !user
              ? `
                <div class="bid-notice">
                  Войдите в аккаунт, чтобы участвовать в торгах.

                  <a
                    href="/login.html"
                    class="btn btn-primary btn-block"
                    style="margin-top:13px"
                  >
                    Войти для участия ↗
                  </a>
                </div>
              `
              : !isActive
                ? `
                  <div class="bid-notice">
                    Приём ставок сейчас недоступен.
                    Статус лота:
                    <strong>${statusLabel(lot.status)}</strong>.
                  </div>
                `
                : isDutch
                  ? `
                    <div>
                      <button
                        id="dutchBuyoutBtn"
                        type="button"
                        class="btn btn-primary btn-block"
                      >
                        Выкупить за ${formatMoney(effectivePrice)} ↗
                      </button>

                      <form id="placeBidForm" style="margin-top:14px">
                        <label
                          id="dutchMinLabel"
                          class="form-label"
                          for="bidAmountInput"
                        >
                          Сумма предложения · минимум ${formatMoney(minNextBid)}
                        </label>

                        <div class="bid-form">
                          <input
                            id="bidAmountInput"
                            type="number"
                            step="0.01"
                            min="${minNextBid}"
                            class="input"
                            placeholder="${minNextBid}"
                            value="${escapeHtml(preservedInput)}"
                            required
                          >

                          <button
                            type="submit"
                            class="btn btn-secondary"
                          >
                            Подтвердить ↗
                          </button>
                        </div>

                        <span class="field-hint">
                          В голландском аукционе первая ставка не ниже текущей цены мгновенно завершает торги.
                        </span>
                      </form>
                    </div>
                  `
                  : `
                    <form id="placeBidForm">
                      <label
                        class="form-label"
                        for="bidAmountInput"
                      >
                        Ваша ставка · минимум
                        ${formatMoney(minNextBid)}
                      </label>

                      <div class="bid-form">
                        <input
                          id="bidAmountInput"
                          type="number"
                          step="0.01"
                          min="${minNextBid}"
                          class="input"
                          placeholder="${minNextBid}"
                          value="${escapeHtml(preservedInput)}"
                          required
                        >

                        <button
                          type="submit"
                          class="btn btn-primary"
                        >
                          Сделать ставку ↗
                        </button>
                      </div>

                      <div class="quick-bids">
                        <button
                          type="button"
                          class="btn btn-secondary"
                          data-add="5"
                        >
                          +5 $
                        </button>

                        <button
                          type="button"
                          class="btn btn-secondary"
                          data-add="20"
                        >
                          +20 $
                        </button>

                        <button
                          type="button"
                          class="btn btn-secondary"
                          data-add="50"
                        >
                          +50 $
                        </button>

                        <button
                          type="button"
                          class="btn btn-secondary"
                          data-add="100"
                        >
                          +100 $
                        </button>
                      </div>
                    </form>
                  `
          }
        </section>

        <section class="panel history-panel">
          <div style="display:flex;justify-content:space-between;align-items:center">
            <h3>История ставок</h3>

            <span class="detail-id">
              ${bids.length} ЗАПИСЕЙ
            </span>
          </div>

          <div class="history-list">
            ${
              bids.length
                ? bids.map((b, i) => {
                  const bidderName = resolveBidDisplayName(b);

                  const isMe = Boolean(
                    user &&
                    b.userId &&
                    user.id === b.userId
                  );

                  return `
                    <div class="history-item">
                      <div>
                        <div class="history-user">
                          ${escapeHtml(bidderName)}
                          ${
                            isMe
                              ? `
                                <span
                                  class="field-hint"
                                  style="display:inline"
                                >
                                  (Вы)
                                </span>
                              `
                              : ''
                          }

                          ${
                            i === 0
                              ? `<span class="role-tag">${isDutch ? 'ПОКУПАТЕЛЬ' : 'ЛИДЕР'}</span>`
                              : ''
                          }
                        </div>

                        <div class="history-date">
                          ${formatDateTime(b.placedAt)}
                        </div>
                      </div>

                      <div class="history-amount">
                        ${formatMoney(b.amount)}
                      </div>
                    </div>
                  `;
                }).join('')
                : `
                  <div
                    class="history-item"
                    style="color:var(--muted)"
                  >
                    Ставок пока нет. Станьте первым участником.
                  </div>
                `
            }
          </div>
        </section>
      </div>
    </div>
  `;

  document.querySelectorAll('[data-img-idx]').forEach(img => {
    img.addEventListener('click', () => {
      selectedImageIndex = Number(img.dataset.imgIdx);
      renderPage();
    });
  });

  document.querySelectorAll('[data-add]').forEach(btn => {
    btn.addEventListener('click', () => {
      const input = document.getElementById('bidAmountInput');

      if (!input) return;

      const base = Number(input.value) > effectivePrice
        ? Number(input.value)
        : effectivePrice;

      input.value = (base + Number(btn.dataset.add)).toFixed(2);
    });
  });

  const buyoutBtn = document.getElementById('dutchBuyoutBtn');
  buyoutBtn?.addEventListener('click', async () => {
    const livePrice = getEffectiveLotPrice(currentLot);
    buyoutBtn.disabled = true;

    try {
      await apiFetch(
        `/api/lots/${encodeURIComponent(lotId)}/bids`,
        {
          method: 'POST',
          body: JSON.stringify({ amount: livePrice })
        }
      );

      showToast('Лот успешно выкуплен!');
      await refreshAll(true);
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      buyoutBtn.disabled = false;
    }
  });

  const form = document.getElementById('placeBidForm');

  form?.addEventListener('submit', async e => {
    e.preventDefault();

    const input = document.getElementById('bidAmountInput');
    const amount = Number(input.value);
    const livePrice = getEffectiveLotPrice(currentLot);

    if (isDutch) {
      if (!amount || amount < livePrice) {
        showToast(
          `Ставка не может быть ниже текущей цены (${formatMoney(livePrice)})`,
          'error'
        );
        return;
      }
    } else if (!amount || amount <= livePrice) {
      showToast(
        'Ставка должна быть выше текущей цены',
        'error'
      );
      return;
    }

    const submit = form.querySelector('button[type="submit"]');
    submit.disabled = true;

    try {
      await apiFetch(
        `/api/lots/${encodeURIComponent(lotId)}/bids`,
        {
          method: 'POST',
          body: JSON.stringify({ amount })
        }
      );

      input.value = '';

      showToast(isDutch ? 'Лот успешно выкуплен!' : 'Ставка принята');

      await refreshAll(true);
    } catch (err) {
      showToast(err.message, 'error');
    } finally {
      submit.disabled = false;
    }
  });
}
