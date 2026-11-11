/**
 * SG-GUARD | Servidor Web + Puente API REST en Tiempo Real (Puerto 3000)
 * Sirve el Backoffice Web en http://localhost:3000 y expone los endpoints
 * compatibles con PostgREST (/rest/v1/checkins, /rest/v1/patrol_scans, /rest/v1/guards)
 * para pruebas en red local Wi-Fi (192.168.0.116:3000) además de Supabase Cloud.
 */

const http = require('http');
const fs = require('fs');
const path = require('path');
const url = require('url');

const PORT = 3000;
const DB_FILE = path.join(__dirname, 'supabase', 'realtime_store.json');

function loadDb() {
  try {
    if (fs.existsSync(DB_FILE)) {
      return JSON.parse(fs.readFileSync(DB_FILE, 'utf8'));
    }
  } catch (_) {}
  const initial = { checkins: [], patrol_scans: [], guards: [] };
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
  '.pdf': 'application/pdf',
  '.sql': 'text/plain; charset=utf-8'
};

const server = http.createServer((req, res) => {
  res.setHeader('Access-Control-Allow-Origin', '*');
  res.setHeader('Access-Control-Allow-Methods', 'GET, POST, PATCH, OPTIONS');
  res.setHeader('Access-Control-Allow-Headers', 'Content-Type, apikey, Authorization, Prefer');

  if (req.method === 'OPTIONS') {
    res.writeHead(204);
    res.end();
    return;
  }

  const parsed = url.parse(req.url, true);
  const pathname = parsed.pathname;

  // Endpoints compatibles con Supabase PostgREST (/rest/v1/...)
  if (pathname.startsWith('/rest/v1/')) {
    const table = pathname.replace('/rest/v1/', '').split('/')[0];
    const db = loadDb();
    if (!db[table]) db[table] = [];

    if (req.method === 'GET') {
      res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
      res.end(JSON.stringify(db[table]));
      return;
    }

    if (req.method === 'POST') {
      let body = '';
      req.on('data', chunk => { body += chunk; });
      req.on('end', () => {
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
          res.writeHead(201, { 'Content-Type': 'application/json; charset=utf-8' });
          res.end(JSON.stringify(item));
        } catch (err) {
          res.writeHead(400);
          res.end(JSON.stringify({ error: err.message }));
        }
      });
      return;
    }

    if (req.method === 'PATCH') {
      let body = '';
      req.on('data', chunk => { body += chunk; });
      req.on('end', () => {
        try {
          const updates = JSON.parse(body || '{}');
          const guidEq = (parsed.query.guid || '').replace('eq.', '');
          db[table] = db[table].map(r => (r.guid === guidEq ? { ...r, ...updates } : r));
          saveDb(db);
          res.writeHead(200, { 'Content-Type': 'application/json; charset=utf-8' });
          res.end(JSON.stringify({ updated: true }));
        } catch (err) {
          res.writeHead(400);
          res.end(JSON.stringify({ error: err.message }));
        }
      });
      return;
    }
  }

  // Archivos estáticos del Backoffice Web y descarga del APK
  let safePath = decodeURIComponent(pathname === '/' ? '/index.html' : pathname);
  const fullPath = path.join(__dirname, safePath);

  if (fs.existsSync(fullPath) && fs.statSync(fullPath).isFile()) {
    const ext = path.extname(fullPath).toLowerCase();
    res.writeHead(200, { 'Content-Type': MIME_TYPES[ext] || 'application/octet-stream' });
    fs.createReadStream(fullPath).pipe(res);
  } else {
    res.writeHead(404);
    res.end('Not found');
  }
});

server.listen(PORT, '0.0.0.0', () => {
  console.log(`SG-Guard Backoffice Web & Realtime API escuchando en http://localhost:${PORT} y http://192.168.0.116:${PORT}`);
});

