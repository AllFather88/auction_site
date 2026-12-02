import { apiFetch, setTokens, renderNavbar, showToast } from './api.js';

renderNavbar('login');

const loginTab = document.getElementById('loginTab');
const registerTab = document.getElementById('registerTab');
const loginForm = document.getElementById('loginForm');
const registerForm = document.getElementById('registerForm');

function switchTab(mode) {
  const isLogin = mode === 'login';
  loginTab.classList.toggle('active', isLogin);
  registerTab.classList.toggle('active', !isLogin);
  loginForm.style.display = isLogin ? 'block' : 'none';
  registerForm.style.display = isLogin ? 'none' : 'block';
}

loginTab?.addEventListener('click', () => switchTab('login'));
registerTab?.addEventListener('click', () => switchTab('register'));

loginForm?.addEventListener('submit', async e => {
  e.preventDefault();
  const btn = loginForm.querySelector('button[type="submit"]');
  btn.disabled = true;

  try {
    const email = document.getElementById('loginEmail').value.trim();
    const password = document.getElementById('loginPassword').value;

    const data = await apiFetch('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password })
    });

    setTokens(data.accessToken, data.refreshToken);
    showToast('Добро пожаловать!');
    setTimeout(() => {
      window.location.href = '/index.html';
    }, 400);
  } catch (err) {
    showToast(err.message, 'error');
  } finally {
    btn.disabled = false;
  }
});

registerForm?.addEventListener('submit', async e => {
  e.preventDefault();
  const btn = registerForm.querySelector('button[type="submit"]');
  btn.disabled = true;

  try {
    const displayName = document.getElementById('regName').value.trim();
    const email = document.getElementById('regEmail').value.trim();
    const password = document.getElementById('regPassword').value;

    const data = await apiFetch('/api/auth/register', {
      method: 'POST',
      body: JSON.stringify({ email, password, displayName })
    });

    setTokens(data.accessToken, data.refreshToken);
    showToast('Регистрация выполнена!');
    setTimeout(() => {
      window.location.href = '/index.html';
    }, 400);
  } catch (err) {
    showToast(err.message, 'error');
  } finally {
    btn.disabled = false;
  }
});
