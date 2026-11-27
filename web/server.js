/**
 * SG-GUARD | Servidor Web + Puente API REST local (Puerto 3000)
 *
 * - Sirve el Backoffice Web en http://localhost:3000 (requiere iniciar sesión).
 * - Expone endpoints compatibles con PostgREST (/rest/v1/...) para pruebas en la red local.
 *
 * Credenciales del supervisor: archivo `server.config.local.json` (NO se sube a Git):
 *   { "user": "supervisor", "password": "Supervisor123" }
 */

const http = require('http');
const fs = require('fs');
const path = require('path');
const url = require('url');
const crypto = require('crypto');

const PORT = 3000;
const ROOT_DIR = path.join(__dirname, '..');
const DB_FILE = path.join(ROOT_DIR, 'supabase', 'realtime_store.json');
const CONFIG_FILE = path.join(__dirname, 'server.config.local.json');
const SESSION_TTL_MS = 8 * 60 * 60 * 1000;

// ---------------------------------------------------------------------------
// Configuración y credenciales
// ---------------------------------------------------------------------------
function loadConfig() {
  try {
    const cfg = JSON.parse(fs.readFileSync(CONFIG_FILE, 'utf8'));
    if (cfg.user && cfg.password) return cfg;
  } catch (_) {}
  console.error('\n[SG-Guard] Falta el archivo web/server.config.local.json con { "user": "...", "password": "..." }.');
  console.error('[SG-Guard] El servidor no inicia sin credenciales de supervisor.\n');
  process.exit(1);
}

function loadPublishableKey() {
  try {
    const env = fs.readFileSync(path.join(ROOT_DIR, '.env.local'), 'utf8');
    const m = env.match(/NEXT_PUBLIC_SUPABASE_PUBLISHABLE_KEY\s*=\s*(.+)/);
    return m ? m[1].trim() : '';
  } catch (_) {
    return '';
  }
}

const config = loadConfig();
const PUBLISHABLE_KEY = loadPublishableKey();

function sha(value) {
  return crypto.createHash('sha256').update(String(value)).digest();
}
function safeEqual(a, b) {
  return crypto.timingSafeEqual(sha(a), sha(b));
}

// ---------------------------------------------------------------------------
// Sesiones y límite de intentos
// ---------------------------------------------------------------------------
const sessions = new Map(); // token -> expira
const failedAttempts = new Map(); // ip -> { count, until }

function parseCookies(req) {
  const out = {};
  (req.headers.cookie || '').split(';').forEach(part => {
    const i = part.indexOf('=');
    if (i > 0) out[part.slice(0, i).trim()] = decodeURIComponent(part.slice(i + 1).trim());
  });
  return out;
}

function isAuthenticated(req) {
  const token = parseCookies(req).sg_session;
  if (!token) return false;
  const exp = sessions.get(token);
  if (!exp) return false;
  if (exp < Date.now()) {
    sessions.delete(token);
    return false;
  }
  return true;
}

function clientIp(req) {
  return req.socket.remoteAddress || 'unknown';
}

function readBody(req, cb) {
  let body = '';
  req.on('data', chunk => {
    body += chunk;
    if (body.length > 5 * 1024 * 1024) req.destroy();
  });
  req.on('end', () => cb(body));
}

function sendJson(res, status, obj, extraHeaders = {}) {
  res.writeHead(status, { 'Content-Type': 'application/json; charset=utf-8', ...extraHeaders });
  res.end(JSON.stringify(obj));
}

// ---------------------------------------------------------------------------
// Base de datos local de pruebas
// ---------------------------------------------------------------------------
function loadDb() {
  try {
    if (fs.existsSync(DB_FILE)) {
      return JSON.parse(fs.readFileSync(DB_FILE, 'utf8'));
    }
  } catch (_) {}
  const initial = { checkins: [], patrol_scans: [], guards: [] };
  fs.mkdirSync(path.dirname(DB_FILE), { recursive: true });
  fs.writeFileSync(DB_FILE, JSON.stringify(initial, null, 2));
  return initial;
}

function saveDb(db) {
  fs.writeFileSync(DB_FILE, JSON.stringify(db, null, 2));
}

const MIME_TYPES = {
  '.html': 'text/html; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.js': 'application/javascript; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.apk': 'application/vnd.android.package-archive',
  '.pdf': 'application/pdf'
};

function serveFile(res, fullPath) {
  const ext = path.extname(fullPath).toLowerCase();
  res.writeHead(200, {
    'Content-Type': MIME_TYPES[ext] || 'application/octet-stream',
    'Cache-Control': 'no-store'
  });
  fs.createReadStream(fullPath).pipe(res);
}

// ---------------------------------------------------------------------------
// Servidor
// ---------------------------------------------------------------------------
const server = http.createServer((req, res) => {
  const parsed = url.parse(req.url, true);
  const pathname = parsed.pathname;

  // ----- Inicio / cierre de sesión -----
  if (pathname === '/login' && req.method === 'GET') {
    serveFile(res, path.join(__dirname, 'login.html'));
    return;
  }

  if (pathname === '/api/login' && req.method === 'POST') {
    const ip = clientIp(req);
    const rec = failedAttempts.get(ip);
    if (rec && rec.until > Date.now()) {
      const mins = Math.ceil((rec.until - Date.now()) / 60000);
      sendJson(res, 429, { error: `Demasiados intentos. Probá de nuevo en ${mins} min.` });
      return;
    }
    readBody(req, body => {
      let data = {};
      try { data = JSON.parse(body || '{}'); } catch (_) {}
      const okUser = safeEqual(data.user || '', config.user);
      const okPass = safeEqual(data.password || '', config.password);
      if (okUser && okPass) {
        failedAttempts.delete(ip);
        const token = crypto.randomBytes(32).toString('hex');
        sessions.set(token, Date.now() + SESSION_TTL_MS);
        sendJson(res, 200, { ok: true }, {
          'Set-Cookie': `sg_session=${token}; HttpOnly; SameSite=Strict; Path=/; Max-Age=${SESSION_TTL_MS / 1000}`
        });
      } else {
        const count = (rec && rec.until <= Date.now() ? 0 : (rec ? rec.count : 0)) + 1;
        failedAttempts.set(ip, { count, until: count >= 5 ? Date.now() + 5 * 60 * 1000 : 0 });
        sendJson(res, 401, { error: 'Usuario o contraseña incorrectos.' });
      }
    });
    return;
  }

  if (pathname === '/api/logout' && req.method === 'POST') {
    const token = parseCookies(req).sg_session;
    if (token) sessions.delete(token);
    sendJson(res, 200, { ok: true }, {
      'Set-Cookie': 'sg_session=; HttpOnly; SameSite=Strict; Path=/; Max-Age=0'
    });
    return;
  }

  // ----- API REST local (compatible con PostgREST) -----
  if (pathname.startsWith('/rest/v1/')) {
    res.setHeader('Access-Control-Allow-Origin', '*');
    res.setHeader('Access-Control-Allow-Methods', 'GET, POST, PATCH, OPTIONS');
    res.setHeader('Access-Control-Allow-Headers', 'Content-Type, apikey, Authorization, Prefer');

    if (req.method === 'OPTIONS') {
      res.writeHead(204);
      res.end();
      return;
    }

    // Acceso: sesión del supervisor, o la app móvil con la clave publicable del proyecto
    const apiKey = req.headers['apikey'] || '';
    const keyOk = PUBLISHABLE_KEY && apiKey && safeEqual(apiKey, PUBLISHABLE_KEY);
    if (!isAuthenticated(req) && !keyOk) {
      sendJson(res, 401, { error: 'No autorizado' });
      return;
    }

    const table = pathname.replace('/rest/v1/', '').split('/')[0];
    if (!['checkins', 'patrol_scans', 'guards'].includes(table)) {
      sendJson(res, 404, { error: 'Tabla no encontrada' });
      return;
    }
    const db = loadDb();
    if (!db[table]) db[table] = [];

    if (req.method === 'GET') {
      sendJson(res, 200, db[table]);
      return;
    }

    if (req.method === 'POST') {
      readBody(req, body => {
        try {
          const item = JSON.parse(body || '{}');
          item.created_at = new Date().toISOString();
          const keyField = table === 'guards' ? 'legajo' : 'guid';
          const existingIdx = db[table].findIndex(r => r[keyField] && r[keyField] === item[keyField]);
          if (existingIdx >= 0) {
            db[table][existingIdx] = { ...db[table][existingIdx], ...item };
          } else {
            db[table].unshift(item);
          }
          saveDb(db);
          sendJson(res, 201, item);
        } catch (err) {
          sendJson(res, 400, { error: err.message });
        }
      });
      return;
    }

    if (req.method === 'PATCH') {
      readBody(req, body => {
        try {
          const updates = JSON.parse(body || '{}');
          const guidEq = (parsed.query.guid || '').replace('eq.', '');
          db[table] = db[table].map(r => (r.guid === guidEq ? { ...r, ...updates } : r));
          saveDb(db);
          sendJson(res, 200, { updated: true });
        } catch (err) {
          sendJson(res, 400, { error: err.message });
        }
      });
      return;
    }

    res.writeHead(405);
    res.end();
    return;
  }

  // ----- Archivos del Backoffice (requieren sesión) -----
  let safePath;
  try {
    safePath = decodeURIComponent(pathname === '/' ? '/index.html' : pathname);
  } catch (_) {
    res.writeHead(400);
    res.end('Bad request');
    return;
  }
  let fullPath;
  let isIndex = false;
  if (safePath.startsWith('/apk/')) {
    const apkDir = path.join(ROOT_DIR, 'apk');
    fullPath = path.resolve(apkDir, safePath.slice('/apk/'.length));
    const relApk = path.relative(apkDir, fullPath).split(path.sep).join('/');
    if (relApk.startsWith('..') || !relApk.endsWith('.apk')) {
      res.writeHead(404);
      res.end('Not found');
      return;
    }
  } else {
    fullPath = path.resolve(__dirname, '.' + safePath);
    const relPath = path.relative(__dirname, fullPath).split(path.sep).join('/');
    isIndex = relPath === 'index.html';
    const isPublicPath = isIndex || /^(css|js)\//.test(relPath);
    if (!isPublicPath) {
      res.writeHead(404);
      res.end('Not found');
      return;
    }
  }

  if (!isAuthenticated(req)) {
    if (isIndex) {
      res.writeHead(302, { Location: '/login' });
      res.end();
    } else {
      res.writeHead(401);
      res.end('No autorizado');
    }
    return;
  }

  if (fs.existsSync(fullPath) && fs.statSync(fullPath).isFile()) {
    serveFile(res, fullPath);
  } else {
    res.writeHead(404);
    res.end('Not found');
  }
});

server.listen(PORT, '0.0.0.0', () => {
  console.log(`SG-Guard Backoffice escuchando en http://localhost:${PORT} (requiere login)`);
});
