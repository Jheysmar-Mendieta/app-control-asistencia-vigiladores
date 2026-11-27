// Pruebas de integración del servidor web y endpoints de Supabase
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const BASE_URL = process.env.TEST_BASE_URL || 'http://localhost:3000';
const ROOT_DIR = path.join(__dirname, '..', '..');

function loadLocalConfig() {
  const cfgPath = path.join(__dirname, '..', 'server.config.local.json');
  return JSON.parse(fs.readFileSync(cfgPath, 'utf8'));
}

function loadSupabaseEnv() {
  const envPath = path.join(ROOT_DIR, '.env.local');
  const lines = fs.readFileSync(envPath, 'utf8').split(/\r?\n/);
  const out = {};
  for (const l of lines) {
    const idx = l.indexOf('=');
    if (idx > 0) out[l.slice(0, idx).trim()] = l.slice(idx + 1).trim();
  }
  return {
    url: out.NEXT_PUBLIC_SUPABASE_URL,
    key: out.NEXT_PUBLIC_SUPABASE_PUBLISHABLE_KEY
  };
}

test('GET / sin sesión redirige a /login', async () => {
  const res = await fetch(`${BASE_URL}/`, { redirect: 'manual' });
  assert.equal(res.status, 302);
  assert.equal(res.headers.get('location'), '/login');
});

test('GET /login y sus recursos públicos responden 200', async () => {
  for (const p of ['/login', '/css/login.css', '/js/login.js']) {
    const res = await fetch(`${BASE_URL}${p}`);
    assert.equal(res.status, 200, `Falló ${p}`);
  }
});

test('API local y archivos privados están protegidos sin sesión', async () => {
  const apiRes = await fetch(`${BASE_URL}/rest/v1/guards`);
  assert.equal(apiRes.status, 401);

  for (const priv of ['/.env.local', '/server.js', '/server.config.local.json', '/supabase/realtime_store.json']) {
    const res = await fetch(`${BASE_URL}${priv}`);
    assert.equal(res.status, 404, `Archivo privado expuesto: ${priv}`);
  }
});

test('Flujo completo de login, acceso autenticado y logout', async () => {
  const cfg = loadLocalConfig();

  // Contraseña incorrecta -> 401
  const bad = await fetch(`${BASE_URL}/api/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ user: cfg.user, password: 'wrong-password-test' })
  });
  assert.equal(bad.status, 401);

  // Credenciales válidas -> 200 + cookie HttpOnly
  const ok = await fetch(`${BASE_URL}/api/login`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ user: cfg.user, password: cfg.password })
  });
  assert.equal(ok.status, 200);
  const setCookie = ok.headers.get('set-cookie') || '';
  assert.ok(setCookie.includes('sg_session='), 'Falta cookie sg_session');
  assert.ok(setCookie.toLowerCase().includes('httponly'), 'Cookie debe ser HttpOnly');
  const cookieHeader = setCookie.split(';')[0];

  // Recursos protegidos accesibles con sesión
  for (const p of ['/', '/css/styles.css', '/js/app.js']) {
    const res = await fetch(`${BASE_URL}${p}`, { headers: { Cookie: cookieHeader } });
    assert.equal(res.status, 200, `Falló ${p} autenticado`);
  }
  const apkRes = await fetch(`${BASE_URL}/apk/SG-Guard-App-debug.apk`, {
    method: 'HEAD',
    headers: { Cookie: cookieHeader }
  });
  assert.equal(apkRes.status, 200);

  // Logout invalida la sesión
  const outRes = await fetch(`${BASE_URL}/api/logout`, {
    method: 'POST',
    headers: { Cookie: cookieHeader }
  });
  assert.equal(outRes.status, 200);

  const afterLogout = await fetch(`${BASE_URL}/`, {
    headers: { Cookie: cookieHeader },
    redirect: 'manual'
  });
  assert.equal(afterLogout.status, 302);
});

test('Endpoints de Supabase responden correctamente', async () => {
  const { url, key } = loadSupabaseEnv();
  const headers = { apikey: key, Authorization: `Bearer ${key}` };

  for (const table of ['objectives', 'checkins', 'patrol_scans']) {
    const res = await fetch(`${url}/rest/v1/${table}?select=*&limit=1`, { headers });
    assert.equal(res.status, 200, `Supabase tabla ${table} falló`);
  }

  // Consulta de columnas no sensibles de guards
  const gRes = await fetch(`${url}/rest/v1/guards?select=legajo,dni,full_name,objective_name&limit=1`, { headers });
  assert.equal(gRes.status, 200);

  // Función RPC de hora del servidor
  const ntpRes = await fetch(`${url}/rest/v1/rpc/get_server_ntp_time`, {
    method: 'POST',
    headers: { ...headers, 'Content-Type': 'application/json' },
    body: '{}'
  });
  assert.equal(ntpRes.status, 200);
});
