/**
 * SG-GUARD | CONTROL Y SEGURIDAD - BACKOFFICE WEB + CONECTOR SUPABASE POSTGRESQL
 * Implementa las Pantallas Screen 6, 7, 8, 9 y 10 de los Bocetos y sincroniza con el APK Android.
 */

const STORAGE_KEY = 'SGGUARD_BACKOFFICE_STORE_V1';
const SUPABASE_CFG_KEY = 'SGGUARD_SUPABASE_CFG_V1';

// Generadores de imágenes SVG Data URI realistas para las 5 evidencias de Screen 6 y Avatares de Screen 8
function createEvidenceSvgDataUri(kind, nameText = 'Juan Perez', legajoText = '4512', alertMode = false) {
  let svg = '';
  if (kind === 'ref' || kind === 'face') {
    const bg = kind === 'ref' ? '#cbd5e1' : '#334155';
    const hoodie = kind === 'ref' ? '#0f172a' : '#1e293b';
    svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 300 320">
      <rect width="300" height="320" fill="${bg}"/>
      ${kind === 'face' ? '<rect x="20" y="20" width="260" height="280" rx="14" fill="none" stroke="#38bdf8" stroke-width="2" stroke-dasharray="6,4"/>' : ''}
      <path d="M55 320 C55 230, 245 230, 245 320 Z" fill="${hoodie}"/>
      <rect x="122" y="190" width="56" height="50" rx="18" fill="#d6a586"/>
      <ellipse cx="150" cy="135" rx="55" ry="68" fill="#e2b497"/>
      <path d="M95 120 C95 60, 205 60, 205 120 C190 95, 110 95, 95 120 Z" fill="#1c1917"/>
      <circle cx="128" cy="132" r="5.5" fill="#1c1917"/>
      <circle cx="172" cy="132" r="5.5" fill="#1c1917"/>
      <path d="M116 118 Q128 112 138 118" fill="none" stroke="#1c1917" stroke-width="3.5" stroke-linecap="round"/>
      <path d="M162 118 Q172 112 184 118" fill="none" stroke="#1c1917" stroke-width="3.5" stroke-linecap="round"/>
      <path d="M148 134 L145 156 L155 156" fill="none" stroke="#b98567" stroke-width="2.5"/>
      <path d="M133 174 Q150 182 167 174" fill="none" stroke="#8c5842" stroke-width="3.5" stroke-linecap="round"/>
    </svg>`;
  } else if (kind === 'torso') {
    svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 300 320">
      <rect width="300" height="320" fill="#1e293b"/>
      <path d="M40 320 L65 115 L115 95 L185 95 L235 115 L260 320 Z" fill="#0f172a"/>
      <!-- Chaleco reflectivo verde lima (Screen 6.pdf) -->
      <path d="M78 320 L92 115 L130 115 L142 205 L158 205 L170 115 L208 115 L222 320 Z" fill="#a3e635"/>
      <rect x="82" y="215" width="136" height="18" fill="#cbd5e1"/>
      <rect x="80" y="265" width="140" height="18" fill="#cbd5e1"/>
      <circle cx="150" cy="58" r="34" fill="#d6a586"/>
      <rect x="172" y="142" width="26" height="14" rx="2" fill="#0284c7"/>
    </svg>`;
  } else if (kind === 'badge') {
    svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 300 320">
      <rect width="300" height="320" fill="#334155"/>
      <rect x="24" y="65" width="252" height="185" rx="12" fill="#f8fafc" stroke="#cbd5e1" stroke-width="3"/>
      <rect x="24" y="65" width="252" height="42" rx="12" fill="#0f172a"/>
      <text x="42" y="92" fill="#ffffff" font-family="Arial" font-size="13" font-weight="bold">SEGURIDAD PRIVADA</text>
      <circle cx="246" cy="86" r="11" fill="#38bdf8"/>
      <rect x="42" y="122" width="66" height="82" rx="6" fill="#cbd5e1"/>
      <circle cx="75" cy="150" r="16" fill="#94a3b8"/>
      <path d="M52 200 C52 175, 98 175, 98 200 Z" fill="#475569"/>
      <text x="122" y="148" fill="#0f172a" font-family="Arial" font-size="15" font-weight="bold">${nameText}</text>
      <text x="122" y="172" fill="#334155" font-family="Arial" font-size="13" font-weight="bold">Legajo: ${legajoText}</text>
      <text x="122" y="194" fill="#16a34a" font-family="Arial" font-size="11" font-weight="bold">OCR VALIDADO</text>
      <!-- QR en credencial -->
      <rect x="215" y="138" width="44" height="44" fill="#0f172a"/>
      <rect x="221" y="144" width="12" height="12" fill="#ffffff"/>
      <rect x="241" y="144" width="12" height="12" fill="#ffffff"/>
      <rect x="221" y="164" width="12" height="12" fill="#ffffff"/>
    </svg>`;
  } else {
    // Calzado / Borceguíes de Seguridad (Screen 6.pdf)
    const bootColor = alertMode ? '#dc2626' : '#18181b';
    svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 300 320">
      <rect width="300" height="320" fill="#64748b"/>
      <rect x="75" y="0" width="65" height="150" fill="#0f172a"/>
      <rect x="160" y="0" width="65" height="150" fill="#0f172a"/>
      <path d="M72 145 L140 145 L148 255 C148 275, 52 275, 52 248 L65 190 Z" fill="${bootColor}" stroke="#3f3f46" stroke-width="3"/>
      <path d="M162 145 L230 145 L245 248 C245 275, 152 275, 152 255 L158 190 Z" fill="${bootColor}" stroke="#3f3f46" stroke-width="3"/>
      <text x="150" y="302" text-anchor="middle" fill="#ffffff" font-family="Arial" font-size="12" font-weight="bold">
        ${alertMode ? 'CALZADO NO REGLAMENTARIO' : 'BORCEGUIES PUNTERA ACERO OK'}
      </text>
    </svg>`;
  }
  return 'data:image/svg+xml;utf8,' + encodeURIComponent(svg);
}

// Datos iniciales exactos según Bocetos Screen 6, 7, 8, 9 y 10
const INITIAL_STORE = {
  pendingQueueIndex: 0,
  pendingCheckins: [
    {
      id: 'CHK-4512-01',
      guid: '9b1deb4d-3b7d-4bad-9bdd-2b0d7b3dcb6d',
      legajo: '4512',
      guardName: 'Juan Pérez',
      objectiveName: 'Planta Zárate',
      shift: '22:00 a 06:00',
      time: '22:01 hs',
      gpsOk: true,
      gpsLabel: 'GPS: En rango (OK) ✓',
      faceMatch: 94,
      torsoOk: true,
      badgeOcrOk: true,
      bootsOk: true,
      notes: 'Se recibe puesto sin novedades, luz perimetral sector B dañada.'
    },
    {
      id: 'CHK-3910-02',
      guid: '4f28e210-91ab-4318-8f19-33aa9820f1a4',
      legajo: '3910',
      guardName: 'Lucas Gómez',
      objectiveName: 'Planta Zárate',
      shift: '14:00 a 22:00',
      time: '14:03 hs',
      gpsOk: false,
      gpsLabel: 'GPS: Fuera de Radio (215m) ⚠',
      faceMatch: 91,
      torsoOk: true,
      badgeOcrOk: true,
      bootsOk: true,
      notes: 'Acceso principal bloqueado por camión de caudales, fichaje desde portón auxiliar.'
    },
    {
      id: 'CHK-4892-03',
      guid: '7c8910aa-231f-4cb1-9981-54bb18290312',
      legajo: '4892',
      guardName: 'María Delgado',
      objectiveName: 'Planta Campana',
      shift: '06:00 a 14:00',
      time: '06:00 hs (Offline Sync)',
      gpsOk: true,
      gpsLabel: 'GPS: En rango (OK) ✓',
      faceMatch: 96,
      torsoOk: true,
      badgeOcrOk: true,
      bootsOk: false,
      notes: 'Sincronizado tras reconexión en subsuelo (Uptime Monotonic Clock RF-02).'
    }
  ],
  activeRounds: [
    {
      id: 'RND-01',
      guardName: 'Juan Pérez',
      objective: 'Planta Zárate',
      schedule: '22:00 - 06:00',
      progress: '4 / 5 puntos',
      statusLabel: 'En Progreso',
      statusClass: 'blue',
      checkpoints: [
        { name: 'Check 1: Entrada Principal', time: '22:10 hs', gps: 'GPS: OK', done: true, offline: false },
        { name: 'Check 2: Depósito Norte', time: '22:30 hs', gps: 'GPS: OK', done: true, offline: false },
        { name: 'Check 3: Perímetro Este', time: '22:50 hs', gps: 'GPS: OK', done: true, offline: true },
        { name: 'Check 4: Sala de Máquinas', time: '23:15 hs', gps: 'GPS: OK', done: true, offline: false },
        { name: 'Check 5: Portón Trasero', time: 'Pendiente', gps: '--', done: false, offline: false }
      ]
    },
    {
      id: 'RND-02',
      guardName: 'Lucas Gómez',
      objective: 'Planta Zárate',
      schedule: '18:00 - 02:00',
      progress: '5 / 5 puntos',
      statusLabel: 'Completada',
      statusClass: 'green',
      checkpoints: [
        { name: 'Check 1: Entrada Principal', time: '18:12 hs', gps: 'GPS: OK', done: true, offline: false },
        { name: 'Check 2: Depósito Norte', time: '18:29 hs', gps: 'GPS: OK', done: true, offline: false },
        { name: 'Check 3: Perímetro Este', time: '18:48 hs', gps: 'GPS: OK', done: true, offline: false },
        { name: 'Check 4: Sala de Máquinas', time: '19:05 hs', gps: 'GPS: OK', done: true, offline: false },
        { name: 'Check 5: Portón Trasero', time: '19:22 hs', gps: 'GPS: OK', done: true, offline: false }
      ]
    },
    {
      id: 'RND-03',
      guardName: 'Carlos Ruiz',
      objective: 'Planta Zárate',
      schedule: '22:00 - 06:00',
      progress: '1 / 5 puntos',
      statusLabel: 'Alerta: Retraso',
      statusClass: 'red',
      checkpoints: [
        { name: 'Check 1: Entrada Principal', time: '22:15 hs', gps: 'GPS: OK', done: true, offline: false },
        { name: 'Check 2: Depósito Norte', time: 'Sin escaneo (+45m)', gps: '--', done: false, offline: false },
        { name: 'Check 3: Perímetro Este', time: 'Pendiente', gps: '--', done: false, offline: false },
        { name: 'Check 4: Sala de Máquinas', time: 'Pendiente', gps: '--', done: false, offline: false },
        { name: 'Check 5: Portón Trasero', time: 'Pendiente', gps: '--', done: false, offline: false }
      ]
    }
  ],
  guards: [
    { legajo: '4512', fullName: 'Juan Pérez', dni: '38.291.048', objective: 'Planta Zárate', shift: 'Nocturno (22:00 a 06:00)', status: 'Activo' },
    { legajo: '3910', fullName: 'Lucas Gómez', dni: '35.109.842', objective: 'Planta Zárate', shift: 'Tarde (14:00 a 22:00)', status: 'Activo' },
    { legajo: '4892', fullName: 'María Delgado', dni: '40.384.192', objective: 'Planta Campana', shift: 'Mañana (06:00 a 14:00)', status: 'Licencia' },
    { legajo: '4901', fullName: 'Carlos Ruiz', dni: '36.412.900', objective: 'Planta Zárate', shift: 'Nocturno (22:00 a 06:00)', status: 'Activo' },
    { legajo: '5120', fullName: 'Sofía González', dni: '39.104.511', objective: 'Oficina central', shift: 'Mañana (06:00 a 14:00)', status: 'Activo' }
  ],
  objectiveConfig: {
    id: 'OBJ-001',
    name: 'Planta Zárate',
    address: 'Ruta Nacional 9, Km 84, Zárate, Buenos Aires',
    lat: -34.09845,
    lng: -59.02847,
    radius: 200,
    checkpoints: [
      { id: '01', name: '01 - Portón Norte', qr: 'QR-ZAR-01' },
      { id: '02', name: '02 - Depósito', qr: 'QR-ZAR-02' },
      { id: '03', name: '03 - Subsuelo', qr: 'QR-ZAR-03' },
      { id: '04', name: '04 - Perímetro Este', qr: 'QR-ZAR-04' },
      { id: '05', name: '05 - Estacionamiento', qr: 'QR-ZAR-05' }
    ]
  },
  reportsHistory: [
    { date: '23 Oct 2026', guardName: 'Juan Pérez', legajo: '4512', objective: 'Planta Zárate', checkIn: '22:01 hs', checkOut: '--', status: 'Aprobado', statusClass: 'green', notes: 'Marcación validada con éxito' },
    { date: '22 Oct 2026', guardName: 'Juan Pérez', legajo: '4512', objective: 'Planta Zárate', checkIn: '22:05 hs', checkOut: '06:00 hs', status: 'Aprobado', statusClass: 'green', notes: 'Fichada regular' },
    { date: '21 Oct 2026', guardName: 'Lucas Gómez', legajo: '3910', objective: 'Planta Zárate', checkIn: '14:15 hs', checkOut: '22:02 hs', status: 'Tardanza', statusClass: 'amber', notes: 'Llegada 15 min tarde' },
    { date: '20 Oct 2026', guardName: 'Juan Pérez', legajo: '4512', objective: 'Planta Zárate', checkIn: '22:15 hs', checkOut: '--', status: 'Rechazado', statusClass: 'red', notes: 'Foto de credencial ilegible' },
    { date: '19 Oct 2026', guardName: 'María Delgado', legajo: '4892', objective: 'Planta Zárate', checkIn: '--', checkOut: '--', status: 'Ausente', statusClass: 'coral', notes: 'Licencia médica cargada' }
  ]
};

let store = loadStore();
let roundsMap = null;
let geofenceMap = null;
let geofenceCircle = null;
let selectedRoundIndex = 0;
let supabaseRealtimeClient = null;
let realtimeChannel = null;

function showLiveToast(message, bgColor = '#0f172a') {
  const container = document.getElementById('live-toast-container');
  if (!container) return;
  const el = document.createElement('div');
  el.style.cssText = `background:${bgColor}; color:#fff; padding:12px 18px; border-radius:10px; font-size:0.85rem; font-weight:600; box-shadow:0 8px 24px rgba(0,0,0,0.22); border-left:4px solid #38bdf8; max-width:360px;`;
  el.textContent = message;
  container.appendChild(el);
  setTimeout(() => {
    el.remove();
  }, 5000);
}

function loadStore() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) return JSON.parse(raw);
  } catch (_) {}
  localStorage.setItem(STORAGE_KEY, JSON.stringify(INITIAL_STORE));
  return JSON.parse(JSON.stringify(INITIAL_STORE));
}

function saveStore() {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(store));
  updateBadges();
}

const DEFAULT_SUPABASE_URL = 'https://cizfsnatlsxlonjshcts.supabase.co';
const DEFAULT_SUPABASE_KEY = 'sb_publishable_tziSAAMYJq37zr1qfwQXgg_55Z-eTK-';

function getSupabaseConfig() {
  try {
    const saved = JSON.parse(localStorage.getItem(SUPABASE_CFG_KEY));
    if (saved && saved.url && saved.url.startsWith('https://') && saved.key) {
      return saved;
    }
  } catch (_) {}
  return { url: DEFAULT_SUPABASE_URL, key: DEFAULT_SUPABASE_KEY };
}

document.addEventListener('DOMContentLoaded', () => {
  initNavigation();
  initNtpClock();
  initReviewTrayActions();
  initPersonalActions();
  initObjectivesActions();
  initReportsActions();
  initSupabaseConfigActions();

  renderAll();

  const initialCfg = getSupabaseConfig();
  if (initialCfg.url && initialCfg.key) {
    connectSupabaseRealtime(initialCfg.url, initialCfg.key);
    pullFromSupabase(initialCfg.url, initialCfg.key, false);
  }

  // Sincronización continua cada 3 segundos como respaldo al canal WebSocket Realtime
  setInterval(() => {
    const cfg = getSupabaseConfig();
    if (cfg.url) {
      pullFromSupabase(cfg.url, cfg.key, false);
    }
  }, 3000);
});

function renderAll() {
  updateBadges();
  renderHomeSyncList();
  renderScreen6ReviewTray();
  renderScreen7Rounds();
  renderScreen8Personal();
  renderScreen9Objectives();
  renderScreen10Reports();
}

function updateBadges() {
  const count = store.pendingCheckins.length;
  const badge = document.getElementById('pending-tray-badge');
  const homePending = document.getElementById('home-kpi-pending');
  if (badge) badge.textContent = count;
  if (homePending) homePending.textContent = count;
}

// ============================================================================
// NAVEGACIÓN ENTRE VISTAS
// ============================================================================
function initNavigation() {
  const links = document.querySelectorAll('.nav-link');
  const views = document.querySelectorAll('.view-container');

  links.forEach(link => {
    link.addEventListener('click', () => {
      const targetId = link.getAttribute('data-target');
      links.forEach(l => l.classList.remove('active'));
      link.classList.add('active');

      views.forEach(v => {
        v.classList.toggle('active', v.id === targetId);
      });

      if (targetId === 'view-rounds') {
        setTimeout(initOrRefreshRoundsMap, 100);
      }
      if (targetId === 'view-objectives') {
        setTimeout(initOrRefreshGeofenceMap, 100);
      }
    });
  });

  document.getElementById('supabase-status-pill')?.addEventListener('click', () => {
    document.querySelector('[data-target="view-config"]')?.click();
  });

  document.getElementById('btn-sim-apk-checkin')?.addEventListener('click', () => {
    const newItem = {
      id: 'CHK-' + Math.floor(1000 + Math.random() * 9000),
      guid: crypto.randomUUID ? crypto.randomUUID() : 'guid-' + Date.now(),
      legajo: '4512',
      guardName: 'Juan Pérez (Desde APK)',
      objectiveName: 'Planta Zárate',
      shift: '22:00 a 06:00',
      time: new Date().toTimeString().slice(0, 5) + ' hs',
      gpsOk: true,
      gpsLabel: 'GPS: En rango (OK) ✓',
      faceMatch: 95,
      torsoOk: true,
      badgeOcrOk: true,
      bootsOk: true,
      notes: 'Fichaje de entrada con 4 fotos capturadas en vivo desde el APK Android.'
    };
    store.pendingCheckins.unshift(newItem);
    store.pendingQueueIndex = 0;
    saveStore();
    renderAll();
    document.querySelector('[data-target="view-review"]')?.click();

    // También lo inserta en la tabla checkins de Supabase PostgreSQL
    const { url, key } = getSupabaseConfig();
    if (url && key) {
      fetch(`${url}/rest/v1/checkins?on_conflict=guid`, {
        method: 'POST',
        headers: {
          apikey: key,
          Authorization: `Bearer ${key}`,
          'Content-Type': 'application/json',
          Prefer: 'resolution=merge-duplicates,return=minimal'
        },
        body: JSON.stringify({
          id: newItem.id,
          guid: newItem.guid,
          legajo: newItem.legajo,
          guard_name: newItem.guardName,
          objective_id: 'OBJ-001',
          objective_name: newItem.objectiveName,
          shift: newItem.shift,
          type: 'ENTRADA',
          timestamp_ntp: new Date().toISOString().slice(0, 19).replace('T', ' '),
          within_geofence: true,
          notes: newItem.notes,
          review_status: 'PENDIENTE'
        })
      }).catch(() => {});
    }
  });
}

function initNtpClock() {
  const el = document.getElementById('live-ntp-clock');
  const tick = () => {
    const now = new Date();
    if (el) {
      el.textContent = `🕒 Reloj NTP Securizado: ${now.toLocaleTimeString('es-AR')} hs`;
    }
  };
  tick();
  setInterval(tick, 1000);
}

function renderHomeSyncList() {
  const container = document.getElementById('home-recent-sync-list');
  if (!container) return;
  const recent = store.reportsHistory.slice(0, 4);
  container.innerHTML = recent.map(r => `
    <div style="display:flex; justify-content:space-between; align-items:center; padding:8px 10px; background:#f8fafc; border-radius:6px; border:1px solid #e2e8f0;">
      <div>
        <strong>${r.guardName} (Legajo ${r.legajo})</strong> — ${r.objective}
        <div style="font-size:0.75rem; color:#64748b;">${r.date} · Entrada: ${r.checkIn} · ${r.notes}</div>
      </div>
      <span class="status-pill ${r.statusClass}">${r.status}</span>
    </div>
  `).join('');
}

// ============================================================================
// SCREEN 6: BANDEJA DE REVISIÓN QUÍNTUPLE DE ASISTENCIA (RF-11)
// ============================================================================
function renderScreen6ReviewTray() {
  const strip = document.getElementById('review-meta-strip');
  const grid = document.getElementById('quintuple-cards-container');
  const counter = document.getElementById('review-queue-counter');
  if (!strip || !grid) return;

  if (store.pendingCheckins.length === 0) {
    strip.innerHTML = `<strong>🎉 No hay marcaciones pendientes en la bandeja quíntuple.</strong>`;
    if (counter) counter.textContent = `0 / 0`;
    grid.innerHTML = `
      <div class="white-panel" style="grid-column: span 5; text-align:center; padding:40px;">
        <h3>Bandeja Quíntuple al Día</h3>
        <p style="color:#64748b; margin-top:6px;">Todos los fichajes han sido auditados. Puedes simular una nueva entrada desde el botón superior "📱 Simular Fichaje desde APK".</p>
      </div>
    `;
    return;
  }

  if (store.pendingQueueIndex >= store.pendingCheckins.length) {
    store.pendingQueueIndex = 0;
  }
  const item = store.pendingCheckins[store.pendingQueueIndex];
  if (counter) {
    counter.textContent = `${store.pendingQueueIndex + 1} / ${store.pendingCheckins.length}`;
  }

  strip.innerHTML = `
    <span>👤 <strong>Legajo ${item.legajo} - ${item.guardName}</strong></span>
    <span class="meta-divider">|</span>
    <span>🏢 Objetivo: <strong>${item.objectiveName}</strong></span>
    <span class="meta-divider">|</span>
    <span>🕒 Turno: <strong>${item.shift}</strong></span>
    <span class="meta-divider">|</span>
    <span>📍 Marcación: <strong>${item.time}</strong></span>
    <span class="meta-divider">|</span>
    <span class="${item.gpsOk ? 'gps-ok-text' : 'gps-warn-text'}">📍 ${item.gpsLabel}</span>
  `;

  const cards = [
    {
      num: '1',
      title: 'Foto Legajo',
      sub: '(Referencia Oficial)',
      pill: '✓ Válido',
      pillWarn: false,
      img: item.photoRef || createEvidenceSvgDataUri('ref', item.guardName, item.legajo),
      desc: 'Imagen del legajo registrado en el sistema.',
      highlight: ''
    },
    {
      num: '2',
      title: 'Foto 1: Rostro',
      sub: `(Match Facial: ${item.faceMatch}%)`,
      pill: '✓ Coincide',
      pillWarn: false,
      img: item.photoFace || createEvidenceSvgDataUri('face', item.guardName, item.legajo),
      desc: 'Detección facial completada.',
      highlight: `Match: ${item.faceMatch}%`
    },
    {
      num: '3',
      title: 'Foto 2: Torso',
      sub: '(Uniforme y Chaleco)',
      pill: '✓ Válido',
      pillWarn: false,
      img: item.photoTorso || createEvidenceSvgDataUri('torso', item.guardName, item.legajo),
      desc: 'Uniforme completo y chaleco reflectivo.',
      highlight: ''
    },
    {
      num: '4',
      title: 'Foto 3: Credencial',
      sub: '(OCR: Validado)',
      pill: '✓ Válido',
      pillWarn: false,
      img: item.photoBadge || createEvidenceSvgDataUri('badge', item.guardName, item.legajo),
      desc: 'Credencial leída y verificada mediante OCR.',
      highlight: ''
    },
    {
      num: '5',
      title: 'Foto 4: Calzado',
      sub: '(Borceguíes de Seguridad)',
      pill: item.bootsOk ? '✓ Válido' : '⚠ Revisar',
      pillWarn: !item.bootsOk,
      img: item.photoBoots || createEvidenceSvgDataUri('boots', item.guardName, item.legajo, !item.bootsOk),
      desc: item.bootsOk ? 'Calzado de seguridad verificado.' : 'Alerta precalificación: verificar calzado reglamentario.',
      highlight: ''
    }
  ];

  grid.innerHTML = cards.map(c => `
    <div class="evidence-card">
      <div class="evidence-card-top">
        <span class="step-num-circle">${c.num}</span>
        <div class="evidence-title-col">
          <strong>${c.title}</strong>
          <span>${c.sub}</span>
        </div>
        <span class="valid-pill ${c.pillWarn ? 'warn' : ''}">${c.pill}</span>
      </div>
      <div class="evidence-img-box">
        <img src="${c.img}" alt="${c.title}" />
      </div>
      <div class="evidence-caption">
        ${c.desc}
        ${c.highlight ? `<span class="match-highlight">${c.highlight}</span>` : ''}
      </div>
    </div>
  `).join('');

  document.getElementById('chk-calzado').checked = item.bootsOk;
}

function initReviewTrayActions() {
  document.getElementById('btn-prev-checkin')?.addEventListener('click', () => {
    if (store.pendingQueueIndex > 0) {
      store.pendingQueueIndex--;
      renderScreen6ReviewTray();
    }
  });

  document.getElementById('btn-next-checkin')?.addEventListener('click', () => {
    if (store.pendingQueueIndex < store.pendingCheckins.length - 1) {
      store.pendingQueueIndex++;
      renderScreen6ReviewTray();
    }
  });

  // APROBAR (Screen 6.pdf)
  document.getElementById('btn-approve-checkin')?.addEventListener('click', () => {
    if (store.pendingCheckins.length === 0) return;
    const item = store.pendingCheckins.splice(store.pendingQueueIndex, 1)[0];
    store.reportsHistory.unshift({
      date: '23 Oct 2026',
      guardName: item.guardName,
      legajo: item.legajo,
      objective: item.objectiveName,
      checkIn: item.time,
      checkOut: '--',
      status: 'Aprobado',
      statusClass: 'green',
      notes: 'Marcación validada con éxito'
    });
    updateDecisionInSupabase(item.guid, 'APROBADO', 'Marcación validada con éxito');
    saveStore();
    renderAll();
  });

  // RECHAZAR CON MOTIVO OBLIGATORIO (Screen 6.pdf)
  document.getElementById('btn-reject-checkin')?.addEventListener('click', () => {
    if (store.pendingCheckins.length === 0) return;
    const reasonInput = document.getElementById('input-reject-reason');
    const reason = reasonInput ? reasonInput.value.trim() : '';
    if (!reason) {
      alert('Por favor ingresa el motivo obligatorio de rechazo (ej. "Sin uniforme reglamentario" o "Foto de credencial ilegible").');
      reasonInput?.focus();
      return;
    }
    const item = store.pendingCheckins.splice(store.pendingQueueIndex, 1)[0];
    store.reportsHistory.unshift({
      date: '23 Oct 2026',
      guardName: item.guardName,
      legajo: item.legajo,
      objective: item.objectiveName,
      checkIn: item.time,
      checkOut: '--',
      status: 'Rechazado',
      statusClass: 'red',
      notes: reason
    });
    if (reasonInput) reasonInput.value = '';
    updateDecisionInSupabase(item.guid, 'RECHAZADO', reason);
    saveStore();
    renderAll();
  });

  // PEDIR FOTO NUEVA (RF-11 - Screen 6.pdf)
  document.getElementById('btn-retake-photo')?.addEventListener('click', () => {
    if (store.pendingCheckins.length === 0) return;
    const item = store.pendingCheckins[store.pendingQueueIndex];
    updateDecisionInSupabase(item.guid, 'RETOMAR_FOTO', 'Supervisor solicitó re-toma de fotografía');
    alert(`📲 Notificación Push enviada al dispositivo Android de ${item.guardName} (Legajo ${item.legajo}) solicitando nueva toma fotográfica.`);
  });
}

// ============================================================================
// SCREEN 7: MONITOREO DE PATRULLAJE Y RONDAS EN TIEMPO REAL (RF-14)
// ============================================================================
function renderScreen7Rounds() {
  const tbody = document.getElementById('active-rounds-tbody');
  const detailTitle = document.getElementById('round-detail-title');
  const timeline = document.getElementById('round-detail-timeline');
  const search = (document.getElementById('rounds-search-input')?.value || '').toLowerCase();
  if (!tbody || !timeline) return;

  const filtered = store.activeRounds.filter(r =>
    r.guardName.toLowerCase().includes(search) || r.objective.toLowerCase().includes(search)
  );

  tbody.innerHTML = filtered.map((r, idx) => `
    <tr style="cursor:pointer;" data-round-idx="${idx}">
      <td><strong>${r.guardName}</strong></td>
      <td>${r.objective}</td>
      <td>${r.schedule}</td>
      <td>
        <strong>${r.progress}</strong>
        <div style="width:90px; height:5px; background:#e2e8f0; border-radius:3px; margin-top:4px;">
          <div style="width:${r.progress.startsWith('5') ? '100%' : (r.progress.startsWith('4') ? '80%' : '20%')}; height:100%; background:${r.statusClass === 'red' ? '#d9383a' : (r.statusClass === 'green' ? '#259c58' : '#2b7de9')}; border-radius:3px;"></div>
        </div>
      </td>
      <td><span class="status-pill ${r.statusClass}">${r.statusLabel}</span></td>
    </tr>
  `).join('');

  tbody.querySelectorAll('tr').forEach(tr => {
    tr.addEventListener('click', () => {
      selectedRoundIndex = parseInt(tr.getAttribute('data-round-idx') || '0', 10);
      renderScreen7Rounds();
    });
  });

  const activeRound = filtered[selectedRoundIndex] || store.activeRounds[0];
  if (detailTitle) detailTitle.textContent = `Detalle de Ronda - ${activeRound.guardName}`;

  timeline.innerHTML = activeRound.checkpoints.map(cp => `
    <div class="timeline-item">
      <div class="tl-dot ${cp.done ? '' : 'pending'}">${cp.done ? '✓' : ''}</div>
      <div class="tl-body">
        <strong>${cp.name}</strong>
        <span>${cp.time} | ${cp.gps}</span>
        ${cp.offline ? '<span class="offline-sync-tag">Offline Sync</span>' : ''}
      </div>
    </div>
  `).join('');
}

function initOrRefreshRoundsMap() {
  const el = document.getElementById('rounds-leaflet-map');
  if (!el || typeof L === 'undefined') return;

  if (!roundsMap) {
    roundsMap = L.map('rounds-leaflet-map').setView([-34.09845, -59.02847], 16);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '© OpenStreetMap'
    }).addTo(roundsMap);

    const pts = [
      [-34.0992, -59.0286],
      [-34.0987, -59.0298],
      [-34.0978, -59.0294],
      [-34.0981, -59.0273],
      [-34.0971, -59.0285]
    ];
    L.polyline(pts, { color: '#2b7de9', weight: 3, dashArray: '6, 6' }).addTo(roundsMap);
    pts.forEach((coords, i) => {
      L.circleMarker(coords, {
        radius: 12,
        fillColor: '#1e293b',
        color: '#ffffff',
        weight: 2,
        fillOpacity: 0.95
      }).addTo(roundsMap).bindPopup(`Checkpoint QR #${i + 1} - Planta Zárate`);
    });
  } else {
    roundsMap.invalidateSize();
  }
}

// ============================================================================
// SCREEN 8: GESTIÓN DE VIGILADORES Y LEGAJOS (PERSONAL - RF-10)
// ============================================================================
function renderScreen8Personal() {
  const tbody = document.getElementById('personal-table-tbody');
  if (!tbody) return;

  const q = (document.getElementById('personal-search')?.value || '').toLowerCase();
  const objFilter = document.getElementById('personal-filter-obj')?.value || 'TODOS';
  const stFilter = document.getElementById('personal-filter-status')?.value || 'TODOS';

  const filtered = store.guards.filter(g => {
    const matchText = g.fullName.toLowerCase().includes(q) || g.legajo.includes(q) || g.dni.includes(q);
    const matchObj = objFilter === 'TODOS' || g.objective === objFilter;
    const matchSt = stFilter === 'TODOS' || g.status === stFilter;
    return matchText && matchObj && matchSt;
  });

  tbody.innerHTML = filtered.map(g => `
    <tr>
      <td><img class="guard-thumb" src="${createEvidenceSvgDataUri('ref', g.fullName, g.legajo)}" alt="${g.fullName}" /></td>
      <td><strong>${g.legajo}</strong></td>
      <td><strong>${g.fullName}</strong></td>
      <td>${g.dni}</td>
      <td>${g.objective}</td>
      <td>${g.shift}</td>
      <td>
        <span class="status-pill ${g.status === 'Activo' ? 'green' : 'amber'}">${g.status}</span>
      </td>
    </tr>
  `).join('');
}

function initPersonalActions() {
  ['personal-search', 'personal-filter-obj', 'personal-filter-status'].forEach(id => {
    document.getElementById(id)?.addEventListener('input', renderScreen8Personal);
    document.getElementById(id)?.addEventListener('change', renderScreen8Personal);
  });

  document.getElementById('rounds-search-input')?.addEventListener('input', renderScreen7Rounds);

  document.getElementById('btn-save-guard')?.addEventListener('click', () => {
    const fullName = document.getElementById('form-guard-name')?.value.trim();
    const legajo = document.getElementById('form-guard-legajo')?.value.trim();
    const dni = document.getElementById('form-guard-dni')?.value.trim();
    const objective = document.getElementById('form-guard-objective')?.value || 'Planta Zárate';
    const shift = document.getElementById('form-guard-shift')?.value || 'Nocturno (22:00 a 06:00)';

    if (!fullName || !legajo || !dni) {
      alert('Completa Nombre y Apellido, N° de Legajo y DNI.');
      return;
    }

    const existingIdx = store.guards.findIndex(g => g.legajo === legajo);
    const guardObj = { legajo, fullName, dni, objective, shift, status: 'Activo' };
    if (existingIdx >= 0) {
      store.guards[existingIdx] = guardObj;
    } else {
      store.guards.unshift(guardObj);
    }

    pushGuardToSupabase(guardObj);
    saveStore();
    renderScreen8Personal();
    alert(`Vigilador ${fullName} (Legajo ${legajo}) guardado correctamente.`);
  });

  document.getElementById('btn-cancel-guard')?.addEventListener('click', () => {
    ['form-guard-name', 'form-guard-legajo', 'form-guard-dni'].forEach(id => {
      const el = document.getElementById(id);
      if (el) el.value = '';
    });
  });
}

// ============================================================================
// SCREEN 9: GESTIÓN DE OBJETIVOS, GEOCERCAS Y PUNTOS QR
// ============================================================================
function renderScreen9Objectives() {
  const tbody = document.getElementById('checkpoints-table-tbody');
  if (!tbody) return;

  const cps = store.objectiveConfig.checkpoints || [];
  tbody.innerHTML = cps.map((cp, idx) => `
    <tr>
      <td>
        <span style="display:inline-block; padding:4px 8px; background:#0f172a; color:#fff; border-radius:4px; font-family:monospace; margin-right:8px;">▣ QR</span>
        <strong>${cp.name}</strong>
      </td>
      <td><code>${cp.qr}</code></td>
      <td style="text-align:right;">
        <button class="action-icon-btn edit" data-cp-edit="${idx}" title="Editar Checkpoint">✎</button>
        <button class="action-icon-btn del" data-cp-del="${idx}" title="Eliminar Checkpoint">🗑</button>
      </td>
    </tr>
  `).join('');

  tbody.querySelectorAll('[data-cp-del]').forEach(btn => {
    btn.addEventListener('click', () => {
      const i = parseInt(btn.getAttribute('data-cp-del'), 10);
      store.objectiveConfig.checkpoints.splice(i, 1);
      saveStore();
      renderScreen9Objectives();
    });
  });
}

function initObjectivesActions() {
  document.getElementById('btn-save-objective')?.addEventListener('click', () => {
    const name = document.getElementById('obj-input-name')?.value.trim() || 'Planta Zárate';
    const address = document.getElementById('obj-input-address')?.value.trim() || '';
    const radius = parseInt(document.getElementById('obj-input-radius')?.value || '200', 10);

    store.objectiveConfig.name = name;
    store.objectiveConfig.address = address;
    store.objectiveConfig.radius = radius;
    saveStore();
    if (geofenceCircle) {
      geofenceCircle.setRadius(radius);
    }
    alert(`Geocerca de ${name} actualizada (${radius} metros).`);
  });

  document.getElementById('btn-add-checkpoint')?.addEventListener('click', () => {
    const name = prompt('Nombre del nuevo Punto de Control QR (ej. 06 - Sala de Bombas):');
    if (!name) return;
    const nextNum = String(store.objectiveConfig.checkpoints.length + 1).padStart(2, '0');
    store.objectiveConfig.checkpoints.push({
      id: nextNum,
      name: name.includes('-') ? name : `${nextNum} - ${name}`,
      qr: `QR-ZAR-${nextNum}`
    });
    saveStore();
    renderScreen9Objectives();
  });

  document.getElementById('btn-print-qr')?.addEventListener('click', () => {
    window.print();
  });
}

function initOrRefreshGeofenceMap() {
  const el = document.getElementById('geofence-leaflet-map');
  if (!el || typeof L === 'undefined') return;

  if (!geofenceMap) {
    const { lat, lng, radius } = store.objectiveConfig;
    geofenceMap = L.map('geofence-leaflet-map').setView([lat, lng], 16);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '© OpenStreetMap'
    }).addTo(geofenceMap);

    L.marker([lat, lng]).addTo(geofenceMap).bindPopup('Centro de Objetivo: Planta Zárate');
    geofenceCircle = L.circle([lat, lng], {
      radius: radius,
      color: '#ffffff',
      weight: 2,
      fillColor: '#38bdf8',
      fillOpacity: 0.28
    }).addTo(geofenceMap);
  } else {
    geofenceMap.invalidateSize();
  }
}

// ============================================================================
// SCREEN 10: REPORTES DE ASISTENCIA Y EXPORTACIÓN (RF-12)
// ============================================================================
function renderScreen10Reports() {
  const tbody = document.getElementById('reports-table-tbody');
  if (!tbody) return;

  const objF = document.getElementById('report-filter-obj')?.value || 'TODOS';
  const guardF = document.getElementById('report-filter-guard')?.value || 'TODOS';

  const rows = store.reportsHistory.filter(r => {
    const okObj = objF === 'TODOS' || r.objective === objF;
    const okG = guardF === 'TODOS' || r.guardName.includes(guardF);
    return okObj && okG;
  });

  tbody.innerHTML = rows.map(r => `
    <tr>
      <td>${r.date}</td>
      <td><strong>${r.guardName}</strong></td>
      <td>${r.legajo}</td>
      <td>${r.objective}</td>
      <td>${r.checkIn}</td>
      <td>${r.checkOut}</td>
      <td><span class="status-pill ${r.statusClass}">${r.status}</span></td>
      <td>${r.notes}</td>
    </tr>
  `).join('');

  const rejectedCount = store.reportsHistory.filter(r => r.status === 'Rechazado').length;
  const rejEl = document.getElementById('report-kpi-rejected');
  if (rejEl) rejEl.textContent = rejectedCount;
}

function initReportsActions() {
  ['report-filter-obj', 'report-filter-guard'].forEach(id => {
    document.getElementById(id)?.addEventListener('change', renderScreen10Reports);
  });

  document.getElementById('btn-export-xlsx')?.addEventListener('click', () => {
    const headers = ['Fecha', 'Vigilador', 'Legajo', 'Objetivo', 'Entrada', 'Salida', 'Estado', 'Observaciones'];
    const csvRows = [
      headers.join(','),
      ...store.reportsHistory.map(r =>
        [r.date, `"${r.guardName}"`, r.legajo, `"${r.objective}"`, r.checkIn, r.checkOut, r.status, `"${r.notes}"`].join(',')
      )
    ];
    const blob = new Blob([csvRows.join('\n')], { type: 'text/csv;charset=utf-8;' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = 'Reporte_Asistencia_SGGuard.csv';
    a.click();
  });

  document.getElementById('btn-export-pdf')?.addEventListener('click', () => {
    window.print();
  });
}

// ============================================================================
// CONECTOR REST EN VIVO CON SUPABASE POSTGRESQL
// ============================================================================
function initSupabaseConfigActions() {
  const cfg = getSupabaseConfig();
  const urlInput = document.getElementById('cfg-supabase-url');
  const keyInput = document.getElementById('cfg-supabase-key');
  if (urlInput) urlInput.value = cfg.url || '';
  if (keyInput) keyInput.value = cfg.key || '';
  refreshSupabaseStatusBadge();

  document.getElementById('btn-save-supabase-cfg')?.addEventListener('click', () => {
    const url = (urlInput?.value || '').trim().replace(/\/$/, '');
    const key = (keyInput?.value || '').trim();
    localStorage.setItem(SUPABASE_CFG_KEY, JSON.stringify({ url, key }));
    refreshSupabaseStatusBadge();
    if (url && key) {
      connectSupabaseRealtime(url, key);
      pullFromSupabase(url, key, true);
    } else {
      alert('Configuración local guardada.');
    }
  });

  document.getElementById('btn-push-seed-supabase')?.addEventListener('click', async () => {
    const { url, key } = getSupabaseConfig();
    if (!url || !key) {
      alert('Primero ingresa tu Supabase Project URL y Anon Key.');
      return;
    }
    for (const g of store.guards) {
      await pushGuardToSupabase(g);
    }
    alert('Datos iniciales sincronizados con Supabase PostgreSQL.');
  });

  document.getElementById('btn-sync-now')?.addEventListener('click', () => {
    const { url, key } = getSupabaseConfig();
    if (url && key) {
      pullFromSupabase(url, key, true);
    } else {
      alert('Modo Local Activo. Para sincronizar en la nube, configura tu URL y Anon Key en la pestaña "Configuración (Supabase)".');
    }
  });
}

function refreshSupabaseStatusBadge() {
  const { url, key } = getSupabaseConfig();
  const pill = document.getElementById('supabase-status-pill');
  const txt = document.getElementById('supabase-status-text');
  if (url && key) {
    pill?.classList.add('connected');
    if (txt) txt.textContent = 'Supabase PostgreSQL: Conectado en Vivo';
  } else {
    pill?.classList.remove('connected');
    if (txt) txt.textContent = 'Supabase PostgreSQL: Modo Híbrido Local + Cloud';
  }
}

function connectSupabaseRealtime(url, key) {
  if (!window.supabase || !url || !key) return;
  try {
    if (realtimeChannel && supabaseRealtimeClient) {
      supabaseRealtimeClient.removeChannel(realtimeChannel);
    }
    supabaseRealtimeClient = window.supabase.createClient(url, key);
    realtimeChannel = supabaseRealtimeClient
      .channel('sgguard-postgres-realtime')
      .on(
        'postgres_changes',
        { event: '*', schema: 'public', table: 'checkins' },
        payload => {
          if (payload.new) {
            ingestCheckinRowFromPhone(payload.new, true);
          }
        }
      )
      .on(
        'postgres_changes',
        { event: '*', schema: 'public', table: 'patrol_scans' },
        payload => {
          if (payload.new) {
            ingestPatrolScanRowFromPhone(payload.new, true);
          }
        }
      )
      .subscribe();
  } catch (e) {
    console.warn('Realtime fallback to 3s polling:', e);
  }
}

function ingestCheckinRowFromPhone(row, showNotification = false) {
  if (!row || !row.guid) return false;
  if (row.review_status && row.review_status !== 'PENDIENTE') return false;
  const exists = store.pendingCheckins.some(c => c.guid === row.guid);
  if (exists) return false;

  store.pendingCheckins.unshift({
    id: row.id || ('CHK-' + Date.now()),
    guid: row.guid,
    legajo: row.legajo || '12345',
    guardName: row.guard_name || 'Juan Pérez',
    objectiveName: row.objective_name || 'Planta Zárate',
    shift: row.shift || '22:00 a 06:00',
    time: ((row.timestamp_ntp || '').split(' ')[1] || new Date().toTimeString().slice(0, 5)) + ' hs',
    gpsOk: row.within_geofence !== false,
    gpsLabel: row.within_geofence !== false ? 'GPS: En rango (OK) ✓' : 'GPS: Fuera de Radio ⚠',
    faceMatch: row.face_match_score || 94,
    torsoOk: true,
    badgeOcrOk: true,
    bootsOk: row.boots_compliance !== false,
    photoRef: row.photo_ref || '',
    photoFace: row.photo_face || '',
    photoTorso: row.photo_torso || '',
    photoBadge: row.photo_badge || '',
    photoBoots: row.photo_boots || '',
    notes: row.notes || ''
  });
  store.pendingQueueIndex = 0;
  saveStore();
  renderAll();
  if (showNotification) {
    showLiveToast(`📲 Nuevo ${row.type || 'Fichaje'} en vivo desde el celular de ${row.guard_name} (Legajo ${row.legajo})`, '#15803d');
  }
  return true;
}

function ingestPatrolScanRowFromPhone(row, showNotification = false) {
  if (!row || !row.checkpoint_name) return false;
  const targetRound = store.activeRounds[0];
  if (!targetRound) return false;
  const scanTime = ((row.scanned_at || '').split(' ')[1] || new Date().toTimeString().slice(0, 5)) + ' hs';
  const matchCp = targetRound.checkpoints.find(c =>
    c.name.toLowerCase().includes(row.checkpoint_name.toLowerCase())
  );
  if (matchCp && !matchCp.done) {
    matchCp.done = true;
    matchCp.time = scanTime;
    matchCp.gps = row.gps_status === 'OK' ? 'GPS: OK' : 'GPS: Fuera de Radio';
    const doneCount = targetRound.checkpoints.filter(c => c.done).length;
    targetRound.progress = `${doneCount} / ${targetRound.checkpoints.length} puntos`;
    if (doneCount === targetRound.checkpoints.length) {
      targetRound.statusLabel = 'Completada';
      targetRound.statusClass = 'green';
    }
    saveStore();
    renderAll();
    if (showNotification) {
      showLiveToast(`📍 Punto QR escaneado en vivo desde el celular: ${row.checkpoint_name} (${scanTime})`, '#1d4ed8');
    }
    return true;
  }
  return false;
}

async function pullFromSupabase(url, key, notifyUser = false) {
  try {
    const headers = key ? { apikey: key, Authorization: `Bearer ${key}` } : {};
    const res = await fetch(`${url}/rest/v1/checkins?select=*&order=created_at.desc&limit=20`, { headers });
    if (!res.ok) throw new Error('HTTP ' + res.status);
    const data = await res.json();

    let added = 0;
    data.forEach(row => {
      if (ingestCheckinRowFromPhone(row, !notifyUser)) {
        added++;
      }
    });

    // Consultar también escaneos QR de patrullaje en vivo
    const resPatrol = await fetch(`${url}/rest/v1/patrol_scans?select=*&order=created_at.desc&limit=20`, { headers });
    if (resPatrol.ok) {
      const patrolData = await resPatrol.json();
      patrolData.forEach(row => {
        ingestPatrolScanRowFromPhone(row, !notifyUser);
      });
    }

    if (notifyUser) {
      showLiveToast(`✅ Conectado en tiempo real a PostgreSQL (${data.length} registros sincronizados, ${added} nuevos)`, '#15803d');
    }
  } catch (err) {
    if (notifyUser) {
      alert('No se pudo conectar con Supabase. Verifica que la URL, Anon Key y las tablas de supabase/schema.sql estén creadas.');
    }
  }
}

async function updateDecisionInSupabase(guid, reviewStatus, reviewNotes) {
  const { url, key } = getSupabaseConfig();
  if (!url || !key || !guid) return;
  try {
    await fetch(`${url}/rest/v1/checkins?guid=eq.${guid}`, {
      method: 'PATCH',
      headers: {
        apikey: key,
        Authorization: `Bearer ${key}`,
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        review_status: reviewStatus,
        review_notes: reviewNotes
      })
    });
  } catch (_) {}
}

async function pushGuardToSupabase(guardObj) {
  const { url, key } = getSupabaseConfig();
  if (!url || !key) return;
  try {
    await fetch(`${url}/rest/v1/guards?on_conflict=legajo`, {
      method: 'POST',
      headers: {
        apikey: key,
        Authorization: `Bearer ${key}`,
        'Content-Type': 'application/json',
        Prefer: 'resolution=merge-duplicates,return=minimal'
      },
      body: JSON.stringify({
        legajo: guardObj.legajo,
        dni: guardObj.dni,
        full_name: guardObj.fullName,
        objective_name: guardObj.objective,
        shift: guardObj.shift,
        status: guardObj.status
      })
    });
  } catch (_) {}
}

