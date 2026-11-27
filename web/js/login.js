// Envio del formulario de login
const form = document.getElementById('login-form');
const errorEl = document.getElementById('error');
const btn = document.getElementById('submit-btn');

form.addEventListener('submit', async e => {
  e.preventDefault();
  errorEl.textContent = '';
  btn.disabled = true;
  try {
    const res = await fetch('/api/login', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        user: document.getElementById('user').value.trim(),
        password: document.getElementById('password').value
      })
    });
    const data = await res.json().catch(() => ({}));
    if (res.ok) {
      location.href = '/';
    } else {
      errorEl.textContent = data.error || 'No se pudo iniciar sesión.';
    }
  } catch (_) {
    errorEl.textContent = 'No se pudo conectar con el servidor.';
  } finally {
    btn.disabled = false;
  }
});
