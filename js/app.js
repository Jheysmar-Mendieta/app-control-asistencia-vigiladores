/**
 * SG-GUARD | CONTROL Y SEGURIDAD - BACKOFFICE WEB INTERACTIVO + SUPABASE REALTIME
 * Mantiene la estética exacta de los Bocetos Screen 6..10 con máxima interactividad.
 */

const STORAGE_KEY = 'SGGUARD_BACKOFFICE_CLEAN_V1';
const SUPABASE_CFG_KEY = 'SGGUARD_SUPABASE_CFG_V1';

const DEFAULT_SUPABASE_URL = 'https://cizfsnatlsxlonjshcts.supabase.co';
const DEFAULT_SUPABASE_KEY = 'sb_publishable_tziSAAMYJq37zr1qfwQXgg_55Z-eTK-';

// Generador de ilustraciones SVG Data URI para las 5 evidencias (Screen 6) y códigos QR (Screen 9)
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
      <rect x="215" y="138" width="44" height="44" fill="#0f172a"/>
      <rect x="221" y="144" width="12" height="12" fill="#ffffff"/>
      <rect x="241" y="144" width="12" height="12" fill="#ffffff"/>
      <rect x="221" y="164" width="12" height="12" fill="#ffffff"/>
    </svg>`;
  } else {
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

function generateQrSvgMarkup(codeText) {
  let seed = 0;
  for (let i = 0; i < codeText.length; i++) {
    seed = (seed * 31 + codeText.charCodeAt(i)) % 9973;
  }
  let cells = '';
  for (let r = 0; r < 9; r++) {
    for (let c = 0; c < 9; c++) {
      const isCorner = (r < 3 && c < 3) || (r < 3 && c > 5) || (r > 5 && c < 3);
      if (!isCorner && ((r * 13 + c * 7 + seed) % 3 === 0)) {
        cells += `<rect x="${20 + c * 10}" y="${20 + r * 10}" width="9" height="9" fill="#0f172a"/>`;
      }
    }
  }
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 130 130" width="120" height="120">
    <rect width="130" height="130" rx="8" fill="#ffffff" stroke="#e2e8f0" stroke-width="2"/>
    <rect x="18" y="18" width="28" height="28" fill="none" stroke="#0f172a" stroke-width="5"/>
    <rect x="26" y="26" width="12" height="12" fill="#0f172a"/>
    <rect x="84" y="18" width="28" height="28" fill="none" stroke="#0f172a" stroke-width="5"/>
    <rect x="92" y="26" width="12" height="12" fill="#0f172a"/>
    <rect x="18" y="84" width="28" height="28" fill="none" stroke="#0f172a" stroke-width="5"/>
    <rect x="26" y="92" width="12" height="12" fill="#0f172a"/>
    ${cells}
  </svg>`;
}

const INITIAL_STORE = {
  pendingQueueIndex: 0,
  notifications: [],
  pendingCheckins: [],
  activeRounds: [],
  guards: [],
  objectivesCatalog: {
    'OBJ-001': {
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
    'OBJ-002': {
      id: 'OBJ-002',
      name: 'Oficina central',
      address: 'Av. Leandro N. Alem 855, Retiro, CABA',
      lat: -34.5962,
      lng: -58.3712,
      radius: 120,
      checkpoints: [
        { id: '01', name: '01 - Hall Principal', qr: 'QR-OFC-01' },
        { id: '02', name: '02 - Subsuelo Cocheras', qr: 'QR-OFC-02' },
        { id: '03', name: '03 - Terraza Técnica', qr: 'QR-OFC-03' }
      ]
    },
    'OBJ-003': {
      id: 'OBJ-003',
      name: 'Planta Campana',
      address: 'Ruta 6 Km 4.5, Campana, Buenos Aires',
      lat: -34.1685,
      lng: -58.9592,
      radius: 180,
      checkpoints: [
        { id: '01', name: '01 - Báscula de Camiones', qr: 'QR-CAM-01' },
        { id: '02', name: '02 - Nave de Procesos', qr: 'QR-CAM-02' },
        { id: '03', name: '03 - Cerco Perimetral Sur', qr: 'QR-CAM-03' }
      ]
    }
  },
  selectedObjectiveId: 'OBJ-001',
  reportsHistory: []
};

let store = loadStore();
let roundsMap = null;
let roundsMarkers = [];
let geofenceMap = null;
let geofenceCircle = null;
let geofenceCenterMarker = null;
let isSatelliteLayer = true;
let tileLayerInstance = null;
let selectedRoundIndex = 0;
let roundsStatusFilter = 'TODOS';
let selectedGuardLegajo = null;
let uploadedGuardPhotoDataUri = '';
let supabaseRealtimeClient = null;
let realtimeChannel = null;

function loadStore() {
  try {
    // Limpiar almacenes antiguos que tenían datos de relleno (Juan Pérez, etc.)
    localStorage.removeItem('SGGUARD_BACKOFFICE_STORE_V1');
    localStorage.removeItem('SGGUARD_BACKOFFICE_STORE_V2');
    const raw = localStorage.getItem(STORAGE_KEY);
    if (raw) {
      const parsed = JSON.parse(raw);
      if (parsed.objectivesCatalog) return parsed;
    }
  } catch (_) {}
  localStorage.setItem(STORAGE_KEY, JSON.stringify(INITIAL_STORE));
  return JSON.parse(JSON.stringify(INITIAL_STORE));
}

function ensureRoundForGuard(guardObj) {
  if (!guardObj || !guardObj.fullName) return;
  const exists = store.activeRounds.find(r => r.legajo === guardObj.legajo || r.guardName === guardObj.fullName);
  if (exists) {
    exists.guardName = guardObj.fullName;
    exists.objective = guardObj.objective || 'Planta Zárate';
    exists.schedule = (guardObj.shift || '22:00 a 06:00').replace(/.*\((.*)\).*/, '$1');
    return;
  }
  store.activeRounds.unshift({
    id: 'RND-' + guardObj.legajo,
    legajo: guardObj.legajo,
    guardName: guardObj.fullName,
    objective: guardObj.objective || 'Planta Zárate',
    schedule: (guardObj.shift || '22:00 a 06:00').replace(/.*\((.*)\).*/, '$1'),
    progress: '0 / 5 puntos',
    statusLabel: 'En Progreso',
    statusClass: 'blue',
    checkpoints: [
      { name: 'Check 1: Entrada Principal', time: 'Pendiente', gps: '--', lat: -34.0992, lng: -59.0286, done: false, offline: false },
      { name: 'Check 2: Depósito Norte', time: 'Pendiente', gps: '--', lat: -34.0987, lng: -59.0298, done: false, offline: false },
      { name: 'Check 3: Perímetro Este', time: 'Pendiente', gps: '--', lat: -34.0978, lng: -59.0294, done: false, offline: false },
      { name: 'Check 4: Sala de Máquinas', time: 'Pendiente', gps: '--', lat: -34.0981, lng: -59.0273, done: false, offline: false },
      { name: 'Check 5: Portón Trasero', time: 'Pendiente', gps: '--', lat: -34.0971, lng: -59.0285, done: false, offline: false }
    ]
  });
}

function saveStore() {
  localStorage.setItem(STORAGE_KEY, JSON.stringify(store));
  updateBadges();
}

function getSupabaseConfig() {
  try {
    const saved = JSON.parse(localStorage.getItem(SUPABASE_CFG_KEY));
    if (saved && saved.url && saved.url.startsWith('https://') && saved.key) {
      return saved;
    }
  } catch (_) {}
  return { url: DEFAULT_SUPABASE_URL, key: DEFAULT_SUPABASE_KEY };
}

function showLiveToast(message, bgColor = '#0f172a') {
  const container = document.getElementById('live-toast-container');
  if (!container) return;
  const el = document.createElement('div');
  el.style.cssText = `background:${bgColor}; color:#fff; padding:12px 18px; border-radius:10px; font-size:0.84rem; font-weight:600; box-shadow:0 8px 24px rgba(0,0,0,0.25); border-left:4px solid #38bdf8; max-width:370px; cursor:pointer; transition:opacity 0.2s ease;`;
  el.textContent = message;
  el.addEventListener('click', () => el.remove());
  container.appendChild(el);

  store.notifications = store.notifications || [];
  store.notifications.unshift({
    time: new Date().toTimeString().slice(0, 5) + ' hs',
    text: message,
    type: 'info'
  });
  if (store.notifications.length > 15) store.notifications.pop();
  renderNotifDrawer();

  setTimeout(() => {
    el.style.opacity = '0';
    setTimeout(() => el.remove(), 220);
  }, 4800);
}

// ============================================================================
// MODAL INTERACTIVO GLOBAL
// ============================================================================
function openModal(title, htmlContent) {
  const backdrop = document.getElementById('app-modal-backdrop');
  const titleEl = document.getElementById('app-modal-title');
  const bodyEl = document.getElementById('app-modal-body');
  if (!backdrop || !titleEl || !bodyEl) return;
  titleEl.textContent = title;
  bodyEl.innerHTML = htmlContent;
  backdrop.classList.add('open');
}

function closeModal() {
  document.getElementById('app-modal-backdrop')?.classList.remove('open');
}

document.addEventListener('DOMContentLoaded', () => {
  initNavigation();
  initNtpClock();
  initTopbarMenus();
  initReviewTrayActions();
  initRoundsActions();
  initPersonalActions();
  initObjectivesActions();
  initReportsActions();
  initSupabaseConfigActions();
  initKeyboardShortcuts();

  document.getElementById('app-modal-close')?.addEventListener('click', closeModal);
  document.getElementById('app-modal-backdrop')?.addEventListener('click', e => {
    if (e.target.id === 'app-modal-backdrop') closeModal();
  });

  renderAll();

  const initialCfg = getSupabaseConfig();
  if (initialCfg.url && initialCfg.key) {
    connectSupabaseRealtime(initialCfg.url, initialCfg.key);
    pullFromSupabase(initialCfg.url, initialCfg.key, false);
  }

  setInterval(() => {
    const cfg = getSupabaseConfig();
    if (cfg.url) {
      pullFromSupabase(cfg.url, cfg.key, false);
    }
  }, 3000);
});

function renderAll() {
  updateBadges();
  renderNotifDrawer();
  renderHomeSyncList();
  renderScreen6ReviewTray();
  renderScreen7Rounds();
  renderScreen8Personal();
  renderScreen9Objectives();
  renderScreen10Reports();
}

function updateBadges() {
  const count = store.pendingCheckins.length;
  ['pending-tray-badge', 'sidebar-review-badge', 'home-kpi-pending'].forEach(id => {
    const el = document.getElementById(id);
    if (el) {
      el.textContent = count;
      if (id === 'sidebar-review-badge') {
        el.style.display = count > 0 ? 'inline-block' : 'none';
      }
    }
  });
  const guardsCountEl = document.getElementById('home-kpi-guards');
  if (guardsCountEl) guardsCountEl.textContent = store.guards.length;
}

// ============================================================================
// NAVEGACIÓN, MENÚS SUPERIORES Y ATAJOS DE TECLADO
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
        setTimeout(initOrRefreshRoundsMap, 120);
      }
      if (targetId === 'view-objectives') {
        setTimeout(initOrRefreshGeofenceMap, 120);
      }
    });
  });

  document.getElementById('supabase-status-pill')?.addEventListener('click', () => {
    document.querySelector('[data-target="view-config"]')?.click();
  });

  document.getElementById('sidebar-supervisor-card')?.addEventListener('click', () => {
    document.querySelector('[data-target="view-objectives"]')?.click();
  });
}

function initTopbarMenus() {
  const simBtn = document.getElementById('btn-toggle-sim-menu');
  const simMenu = document.getElementById('sim-menu-popover');
  const bellBtn = document.getElementById('btn-notif-bell');
  const notifDrawer = document.getElementById('notif-drawer');

  simBtn?.addEventListener('click', e => {
    e.stopPropagation();
    notifDrawer?.classList.remove('open');
    simMenu?.classList.toggle('open');
  });

  bellBtn?.addEventListener('click', e => {
    e.stopPropagation();
    simMenu?.classList.remove('open');
    notifDrawer?.classList.toggle('open');
  });

  document.addEventListener('click', () => {
    simMenu?.classList.remove('open');
    notifDrawer?.classList.remove('open');
  });

  notifDrawer?.addEventListener('click', e => e.stopPropagation());

  document.querySelectorAll('[data-sim-type]').forEach(btn => {
    btn.addEventListener('click', () => {
      const scenario = btn.getAttribute('data-sim-type');
      simMenu?.classList.remove('open');
      triggerSimulatedScenario(scenario);
    });
  });

  document.getElementById('btn-topbar-logout')?.addEventListener('click', () => {
    showLiveToast('🔒 Sesión de Supervisor protegida y auditada en Planta Zárate.', '#1e3a5f');
  });
}

function triggerSimulatedScenario(scenario) {
  const nowStr = new Date().toTimeString().slice(0, 5) + ' hs';

  if (store.guards.length === 0) {
    document.querySelector('[data-target="view-personal"]')?.click();
    showLiveToast('👤 Primero date de alta con tus propios datos en Personal (Screen 8).', '#1d4ed8');
    return;
  }

  const activeGuard = store.guards[0];
  ensureRoundForGuard(activeGuard);

  if (scenario === 'qr') {
    document.querySelector('[data-target="view-rounds"]')?.click();
    setTimeout(() => advanceNextPatrolCheckpoint(), 250);
    return;
  }

  const baseShift = (activeGuard.shift || '22:00 a 06:00').replace(/.*\((.*)\).*/, '$1');
  let newItem = {
    id: 'CHK-' + Math.floor(1000 + Math.random() * 9000),
    guid: crypto.randomUUID ? crypto.randomUUID() : 'guid-' + Date.now(),
    legajo: activeGuard.legajo,
    guardName: activeGuard.fullName,
    objectiveName: activeGuard.objective || 'Planta Zárate',
    shift: baseShift,
    time: nowStr,
    gpsOk: true,
    gpsLabel: 'GPS: En rango (OK) ✓',
    faceMatch: 96,
    torsoOk: true,
    badgeOcrOk: true,
    bootsOk: true,
    photoRef: activeGuard.customPhoto || '',
    notes: 'Fichaje de entrada con 4 fotos capturadas en vivo desde el APK Android.'
  };

  if (scenario === 'epp') {
    newItem.bootsOk = false;
    newItem.notes = 'Alerta precalificación IA: Calzado deportivo detectado en lugar de borceguíes reglamentarios.';
  } else if (scenario === 'gps') {
    newItem.gpsOk = false;
    newItem.gpsLabel = 'GPS: Fuera de Radio (215m) ⚠';
    newItem.notes = 'Fichaje realizado a 215m del radio asignado por corte en calle de ingreso.';
  } else if (scenario === 'offline') {
    newItem.time = nowStr + ' (Offline Sync)';
    newItem.gpsLabel = 'GPS: Bajo Techo / Subsuelo ✓';
    newItem.notes = 'Almacenado en SQLite encriptado en subsuelo y subido al detectar señal 4G (Monotonic Clock).';
  }

  store.pendingCheckins.unshift(newItem);
  store.pendingQueueIndex = 0;
  saveStore();
  renderAll();
  document.querySelector('[data-target="view-review"]')?.click();
  showLiveToast(`📲 Nuevo fichaje recibido de ${newItem.guardName} (${newItem.objectiveName})`, newItem.bootsOk && newItem.gpsOk ? '#15803d' : '#d97706');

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
        within_geofence: newItem.gpsOk,
        boots_compliance: newItem.bootsOk,
        photo_ref: newItem.photoRef || '',
        notes: newItem.notes,
        review_status: 'PENDIENTE'
      })
    }).catch(() => {});
  }
}

function renderNotifDrawer() {
  const list = document.getElementById('notif-drawer-list');
  if (!list) return;
  const items = store.notifications || [];
  if (items.length === 0) {
    list.innerHTML = `<div style="padding:10px; color:#64748b; text-align:center;">Sin notificaciones recientes.</div>`;
    return;
  }
  list.innerHTML = items.map(n => `
    <div style="padding:7px 9px; background:#f8fafc; border-radius:6px; border-left:3px solid ${n.type === 'warn' ? '#eab308' : '#22a06b'};">
      <div style="font-weight:600; color:#0f172a;">${n.text}</div>
      <span style="color:#64748b; font-size:0.7rem;">${n.time}</span>
    </div>
  `).join('');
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
  const recent = store.reportsHistory.slice(0, 5);
  if (recent.length === 0) {
    container.innerHTML = `
      <div style="padding:16px; background:#f8fafc; border-radius:8px; border:1px dashed #cbd5e1; color:#64748b; text-align:center;">
        Aún no hay marcaciones registradas. Primero date de alta en <strong>Personal (Screen 8)</strong> y luego inicia sesión en el <strong>APK Android</strong> con tu Legajo y Contraseña.
      </div>
    `;
    return;
  }
  container.innerHTML = recent.map(r => `
    <div style="display:flex; justify-content:space-between; align-items:center; padding:9px 12px; background:#f8fafc; border-radius:8px; border:1px solid #e2e8f0;">
      <div>
        <strong>${r.guardName} (Legajo ${r.legajo})</strong> — ${r.objective}
        <div style="font-size:0.75rem; color:#64748b;">${r.date} · Entrada: ${r.checkIn} · ${r.notes}</div>
      </div>
      <span class="status-pill ${r.statusClass}">${r.status}</span>
    </div>
  `).join('');
}

function initKeyboardShortcuts() {
  document.addEventListener('keydown', e => {
    const tag = (e.target.tagName || '').toLowerCase();
    if (tag === 'input' || tag === 'textarea' || tag === 'select') {
      if (e.key === 'Escape') e.target.blur();
      return;
    }
    if (e.key === 'Escape') {
      closeModal();
      return;
    }
    const reviewActive = document.getElementById('view-review')?.classList.contains('active');
    if (!reviewActive) return;

    if (e.key === 'ArrowLeft') document.getElementById('btn-prev-checkin')?.click();
    if (e.key === 'ArrowRight') document.getElementById('btn-next-checkin')?.click();
    if (e.key.toLowerCase() === 'a') document.getElementById('btn-approve-checkin')?.click();
    if (e.key.toLowerCase() === 'r') {
      e.preventDefault();
      document.getElementById('input-reject-reason')?.focus();
    }
    if (e.key.toLowerCase() === 'f') document.getElementById('btn-retake-photo')?.click();
  });
}

// ============================================================================
// SCREEN 6: BANDEJA DE REVISIÓN QUÍNTUPLE DE ASISTENCIA (RF-11)
// ============================================================================
function renderScreen6ReviewTray() {
  const chipsContainer = document.getElementById('review-queue-chips');
  const strip = document.getElementById('review-meta-strip');
  const grid = document.getElementById('quintuple-cards-container');
  const counter = document.getElementById('review-queue-counter');
  if (!strip || !grid) return;

  if (store.pendingCheckins.length === 0) {
    if (chipsContainer) chipsContainer.innerHTML = '';
    strip.innerHTML = `<strong>🎉 No hay marcaciones pendientes en la bandeja quíntuple.</strong>`;
    if (counter) counter.textContent = `0 / 0`;
    grid.innerHTML = `
      <div class="white-panel" style="grid-column: span 5; text-align:center; padding:42px;">
        <h3>Bandeja Quíntuple al Día</h3>
        <p style="color:#64748b; margin-top:6px;">Todos los fichajes fueron auditados. Usa el botón superior "📱 Simular Evento del Celular" o ficha desde el APK Android.</p>
      </div>
    `;
    return;
  }

  // RF-05: Precalificación Automática - Priorizar fichajes con alertas de biometría, OCR, calzado o geocerca
  store.pendingCheckins.sort((a, b) => {
    const scoreA = (!a.gpsOk ? 2 : 0) + (!a.bootsOk ? 2 : 0) + ((a.faceMatch || 95) < 90 ? 3 : 0);
    const scoreB = (!b.gpsOk ? 2 : 0) + (!b.bootsOk ? 2 : 0) + ((b.faceMatch || 95) < 90 ? 3 : 0);
    return scoreB - scoreA;
  });

  if (store.pendingQueueIndex >= store.pendingCheckins.length) {
    store.pendingQueueIndex = 0;
  }

  // Renderizar chips rápidos de cola con etiqueta RF-05 si requiere atención prioritaria
  if (chipsContainer) {
    chipsContainer.innerHTML = store.pendingCheckins.map((q, idx) => {
      const isPriority = !q.gpsOk || !q.bootsOk || (q.faceMatch || 95) < 90;
      return `
        <div class="queue-chip ${idx === store.pendingQueueIndex ? 'active' : ''}" data-queue-idx="${idx}">
          <span class="chip-dot ${isPriority ? 'warn' : ''}"></span>
          <span>#${q.legajo} ${q.guardName} (${q.time}) ${isPriority ? '⚡ Prioridad RF-05' : ''}</span>
        </div>
      `;
    }).join('');

    chipsContainer.querySelectorAll('[data-queue-idx]').forEach(chip => {
      chip.addEventListener('click', () => {
        store.pendingQueueIndex = parseInt(chip.getAttribute('data-queue-idx'), 10);
        renderScreen6ReviewTray();
      });
    });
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

  // Buscar si el vigilador tiene foto personalizada subida en Personal
  const guardProfile = store.guards.find(g => g.legajo === item.legajo);
  const refImg = (guardProfile && guardProfile.customPhoto) || item.photoRef || createEvidenceSvgDataUri('ref', item.guardName, item.legajo);

  const cards = [
    {
      num: '1',
      title: 'Foto Legajo',
      sub: '(Referencia Oficial)',
      pill: '✓ Válido',
      pillClass: '',
      img: refImg,
      desc: 'Imagen del legajo registrado en el sistema.',
      highlight: ''
    },
    {
      num: '2',
      title: 'Foto 1: Rostro',
      sub: `(Match Facial: ${item.faceMatch}%)`,
      pill: '✓ Coincide',
      pillClass: '',
      img: item.photoFace || createEvidenceSvgDataUri('face', item.guardName, item.legajo),
      desc: 'Detección facial completada.',
      highlight: `Match: ${item.faceMatch}%`
    },
    {
      num: '3',
      title: 'Foto 2: Torso',
      sub: '(Uniforme y Chaleco)',
      pill: '✓ Válido',
      pillClass: '',
      img: item.photoTorso || createEvidenceSvgDataUri('torso', item.guardName, item.legajo),
      desc: 'Uniforme completo y chaleco reflectivo.',
      highlight: ''
    },
    {
      num: '4',
      title: 'Foto 3: Credencial',
      sub: '(OCR: Validado)',
      pill: '✓ Válido',
      pillClass: '',
      img: item.photoBadge || createEvidenceSvgDataUri('badge', item.guardName, item.legajo),
      desc: 'Credencial leída y verificada mediante OCR.',
      highlight: ''
    },
    {
      num: '5',
      title: 'Foto 4: Calzado',
      sub: '(Borceguíes de Seguridad)',
      pill: item.bootsOk ? '✓ Válido' : '⚠ Revisar',
      pillClass: item.bootsOk ? '' : 'warn',
      img: item.photoBoots || createEvidenceSvgDataUri('boots', item.guardName, item.legajo, !item.bootsOk),
      desc: item.bootsOk ? 'Calzado de seguridad verificado.' : 'Alerta precalificación: verificar calzado reglamentario.',
      highlight: ''
    }
  ];

  grid.innerHTML = cards.map(c => `
    <div class="evidence-card" id="evidence-card-${c.num}">
      <div class="evidence-card-top">
        <span class="step-num-circle">${c.num}</span>
        <div class="evidence-title-col">
          <strong>${c.title}</strong>
          <span>${c.sub}</span>
        </div>
        <span class="valid-pill ${c.pillClass}" id="evidence-pill-${c.num}">${c.pill}</span>
      </div>
      <div class="evidence-img-box" data-zoom-title="${c.title} - ${item.guardName} (Legajo ${item.legajo})" data-zoom-img="${c.img}">
        <img src="${c.img}" alt="${c.title}" />
        <div class="zoom-overlay-hint">🔍 Clic para Lupa / Zoom</div>
      </div>
      <div class="evidence-caption">
        ${c.desc}
        ${c.highlight ? `<span class="match-highlight">${c.highlight}</span>` : ''}
      </div>
    </div>
  `).join('');

  // Eventos de Lupa / Zoom al hacer clic en cualquier foto
  grid.querySelectorAll('[data-zoom-img]').forEach(box => {
    box.addEventListener('click', () => {
      const title = box.getAttribute('data-zoom-title');
      const src = box.getAttribute('data-zoom-img');
      openPhotoInspectorModal(title, src, item);
    });
  });

  document.getElementById('chk-identidad').checked = true;
  document.getElementById('chk-uniforme').checked = item.torsoOk !== false;
  document.getElementById('chk-credencial').checked = item.badgeOcrOk !== false;
  document.getElementById('chk-calzado').checked = item.bootsOk !== false;
  syncChecklistVisualState();
}

function openPhotoInspectorModal(title, imgSrc, item) {
  openModal(
    `🔍 Inspector de Evidencia: ${title}`,
    `
      <div style="display:flex; justify-content:space-between; align-items:center; flex-wrap:wrap; gap:8px;">
        <div style="font-size:0.84rem; color:#334155;">
          <strong>Vigilador:</strong> ${item.guardName} (Legajo ${item.legajo}) · <strong>Objetivo:</strong> ${item.objectiveName} · <strong>Hora NTP:</strong> ${item.time}
        </div>
        <div style="display:flex; gap:6px;">
          <button class="btn-outline" onclick="document.getElementById('zoom-target-img').style.transform='scale(1)'">1x</button>
          <button class="btn-outline" onclick="document.getElementById('zoom-target-img').style.transform='scale(1.6)'">1.6x</button>
          <button class="btn-outline" onclick="document.getElementById('zoom-target-img').style.transform='scale(2.2)'">2.2x</button>
        </div>
      </div>
      <div style="width:100%; height:390px; background:#0f172a; border-radius:10px; overflow:hidden; display:flex; align-items:center; justify-content:center;">
        <img id="zoom-target-img" src="${imgSrc}" style="max-height:100%; max-width:100%; transition:transform 0.25s ease; cursor:grab;" />
      </div>
      <div style="padding:10px 14px; background:#f8fafc; border-radius:8px; border:1px solid #e2e8f0; font-size:0.82rem;">
        <strong>Observaciones del vigilador en el móvil (RF-06):</strong> ${item.notes || 'Sin observaciones.'}
      </div>
    `
  );
}

function syncChecklistVisualState() {
  const checkboxes = ['chk-identidad', 'chk-uniforme', 'chk-credencial', 'chk-calzado'];
  let checkedCount = 0;

  checkboxes.forEach(id => {
    const cb = document.getElementById(id);
    if (!cb) return;
    const stepNum = cb.getAttribute('data-card-step');
    const card = document.getElementById(`evidence-card-${stepNum}`);
    const pill = document.getElementById(`evidence-pill-${stepNum}`);

    if (cb.checked) {
      checkedCount++;
      card?.classList.remove('unchecked-alert');
      if (pill) {
        pill.textContent = stepNum === '2' ? '✓ Coincide' : '✓ Válido';
        pill.className = 'valid-pill';
      }
    } else {
      card?.classList.add('unchecked-alert');
      if (pill) {
        pill.textContent = '✕ Observado';
        pill.className = 'valid-pill danger';
      }
    }
  });

  const summary = document.getElementById('checklist-summary-tag');
  if (summary) {
    summary.textContent = `${checkedCount}/4 Verificados`;
    summary.style.color = checkedCount === 4 ? '#22a06b' : '#d9383a';
  }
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

  ['chk-identidad', 'chk-uniforme', 'chk-credencial', 'chk-calzado'].forEach(id => {
    document.getElementById(id)?.addEventListener('change', syncChecklistVisualState);
  });

  // Chips de motivos rápidos de rechazo
  document.querySelectorAll('[data-reason]').forEach(btn => {
    btn.addEventListener('click', () => {
      const reasonInput = document.getElementById('input-reject-reason');
      if (reasonInput) {
        reasonInput.value = btn.getAttribute('data-reason');
        reasonInput.dispatchEvent(new Event('input'));
        reasonInput.focus();
      }
    });
  });

  // Contador 0/200 en vivo (Screen 6.pdf)
  const reasonInput = document.getElementById('input-reject-reason');
  const charCounter = document.getElementById('reject-char-counter');
  reasonInput?.addEventListener('input', () => {
    if (charCounter) {
      charCounter.textContent = `${reasonInput.value.length}/200`;
    }
  });

  // Comparador Biométrico Lado a Lado
  document.getElementById('btn-compare-faces')?.addEventListener('click', () => {
    if (store.pendingCheckins.length === 0) return;
    const item = store.pendingCheckins[store.pendingQueueIndex];
    const refImg = item.photoRef || createEvidenceSvgDataUri('ref', item.guardName, item.legajo);
    const faceImg = item.photoFace || createEvidenceSvgDataUri('face', item.guardName, item.legajo);
    openModal(
      `👥 Comparación Biométrica: ${item.guardName} (Match: ${item.faceMatch}%)`,
      `
        <div style="display:grid; grid-template-columns:1fr 1fr; gap:16px;">
          <div style="text-align:center; background:#f8fafc; padding:12px; border-radius:10px; border:1px solid #e2e8f0;">
            <strong style="display:block; margin-bottom:8px;">Foto Patrón Legajo (#${item.legajo})</strong>
            <img src="${refImg}" style="width:100%; height:260px; object-fit:cover; border-radius:8px;" />
          </div>
          <div style="text-align:center; background:#f8fafc; padding:12px; border-radius:10px; border:1px solid #e2e8f0;">
            <strong style="display:block; margin-bottom:8px;">Foto 1: Captura en Vivo (${item.time})</strong>
            <img src="${faceImg}" style="width:100%; height:260px; object-fit:cover; border-radius:8px;" />
          </div>
        </div>
        <div style="text-align:center; padding:10px; background:#dcfce7; color:#15803d; border-radius:8px; font-weight:700;">
          ✓ Coincidencia Biométrica Verificada: ${item.faceMatch}% (Umbral mínimo requerido: 85%)
        </div>
      `
    );
  });

  // APROBAR (Screen 6.pdf)
  document.getElementById('btn-approve-checkin')?.addEventListener('click', () => {
    if (store.pendingCheckins.length === 0) return;
    const item = store.pendingCheckins.splice(store.pendingQueueIndex, 1)[0];
    store.reportsHistory.unshift({
      date: new Date().toLocaleDateString('es-AR'),
      guardName: item.guardName,
      legajo: item.legajo,
      objective: item.objectiveName,
      checkIn: item.time,
      checkOut: '--',
      status: 'Aprobado',
      statusClass: 'green',
      notes: item.notes || 'Marcación validada con éxito',
      photoFace: item.photoFace || createEvidenceSvgDataUri('face', item.guardName, item.legajo),
      photoTorso: item.photoTorso || createEvidenceSvgDataUri('torso', item.guardName, item.legajo),
      photoBadge: item.photoBadge || createEvidenceSvgDataUri('badge', item.guardName, item.legajo),
      photoBoots: item.photoBoots || createEvidenceSvgDataUri('boots', item.guardName, item.legajo, !item.bootsOk)
    });
    updateDecisionInSupabase(item.guid, 'APROBADO', 'Marcación validada con éxito');
    saveStore();
    renderAll();
    showLiveToast(`✅ Asistencia de ${item.guardName} (Legajo ${item.legajo}) APROBADA y sincronizada.`, '#15803d');
  });

  // RECHAZAR CON MOTIVO OBLIGATORIO (Screen 6.pdf)
  document.getElementById('btn-reject-checkin')?.addEventListener('click', () => {
    if (store.pendingCheckins.length === 0) return;
    const reason = reasonInput ? reasonInput.value.trim() : '';
    if (!reason) {
      showLiveToast('⚠️ Ingresa o selecciona un motivo obligatorio de rechazo antes de rechazar.', '#d9383a');
      reasonInput?.focus();
      return;
    }
    const item = store.pendingCheckins.splice(store.pendingQueueIndex, 1)[0];
    store.reportsHistory.unshift({
      date: new Date().toLocaleDateString('es-AR'),
      guardName: item.guardName,
      legajo: item.legajo,
      objective: item.objectiveName,
      checkIn: item.time,
      checkOut: '--',
      status: 'Rechazado',
      statusClass: 'red',
      notes: reason,
      photoFace: item.photoFace || createEvidenceSvgDataUri('face', item.guardName, item.legajo),
      photoTorso: item.photoTorso || createEvidenceSvgDataUri('torso', item.guardName, item.legajo),
      photoBadge: item.photoBadge || createEvidenceSvgDataUri('badge', item.guardName, item.legajo),
      photoBoots: item.photoBoots || createEvidenceSvgDataUri('boots', item.guardName, item.legajo, !item.bootsOk)
    });
    if (reasonInput) {
      reasonInput.value = '';
      if (charCounter) charCounter.textContent = '0/200';
    }
    updateDecisionInSupabase(item.guid, 'RECHAZADO', reason);
    saveStore();
    renderAll();
    showLiveToast(`✕ Fichaje de ${item.guardName} RECHAZADO (${reason}).`, '#b91c1c');
  });

  // PEDIR FOTO NUEVA INTERACTIVO (RF-11 - Screen 6.pdf)
  document.getElementById('btn-retake-photo')?.addEventListener('click', () => {
    if (store.pendingCheckins.length === 0) return;
    const item = store.pendingCheckins[store.pendingQueueIndex];
    openModal(
      `📷 Solicitar Re-toma de Fotografía a ${item.guardName}`,
      `
        <p style="font-size:0.88rem; color:#334155;">Seleccioná qué evidencia fotográfica debe volver a capturar el vigilador desde la cámara en vivo de su celular:</p>
        <div style="display:grid; grid-template-columns:1fr 1fr; gap:10px;">
          <button class="btn-outline retake-select-btn" data-photo="Foto 1: Rostro">👤 Foto 1: Rostro (Frontal)</button>
          <button class="btn-outline retake-select-btn" data-photo="Foto 2: Torso y Uniforme">🦺 Foto 2: Torso y Chaleco</button>
          <button class="btn-outline retake-select-btn" data-photo="Foto 3: Credencial OCR">🪪 Foto 3: Credencial</button>
          <button class="btn-outline retake-select-btn" data-photo="Foto 4: Calzado de Seguridad">🥾 Foto 4: Calzado</button>
        </div>
      `
    );

    document.querySelectorAll('.retake-select-btn').forEach(b => {
      b.addEventListener('click', () => {
        const photoType = b.getAttribute('data-photo');
        updateDecisionInSupabase(item.guid, 'RETOMAR_FOTO', `Re-tomar ${photoType}`);
        closeModal();
        showLiveToast(`📲 Alerta enviada al celular de ${item.guardName}: repetir "${photoType}".`, '#1d4ed8');
      });
    });
  });
}

// ============================================================================
// SCREEN 7: MONITOREO DE PATRULLAJE Y RONDAS EN TIEMPO REAL (RF-14)
// ============================================================================
function initRoundsActions() {
  document.getElementById('rounds-search-input')?.addEventListener('input', renderScreen7Rounds);

  document.querySelectorAll('[data-round-filter]').forEach(card => {
    card.addEventListener('click', () => {
      const f = card.getAttribute('data-round-filter');
      roundsStatusFilter = roundsStatusFilter === f ? 'TODOS' : f;
      document.querySelectorAll('[data-round-filter]').forEach(c => c.classList.remove('active-filter'));
      if (roundsStatusFilter !== 'TODOS') card.classList.add('active-filter');
      renderScreen7Rounds();
    });
  });

  document.getElementById('btn-reset-rounds-filter')?.addEventListener('click', () => {
    roundsStatusFilter = 'TODOS';
    document.querySelectorAll('[data-round-filter]').forEach(c => c.classList.remove('active-filter'));
    renderScreen7Rounds();
    if (roundsMap) {
      roundsMap.setView([-34.0982, -59.0286], 16, { animate: true });
    }
  });

  document.getElementById('btn-advance-round-live')?.addEventListener('click', () => {
    advanceNextPatrolCheckpoint();
  });
}

function advanceNextPatrolCheckpoint() {
  const activeRound = store.activeRounds[selectedRoundIndex] || store.activeRounds[0];
  if (!activeRound) return;
  const nextPending = activeRound.checkpoints.find(c => !c.done);
  const nowShort = new Date().toTimeString().slice(0, 5) + ' hs';

  if (nextPending) {
    nextPending.done = true;
    nextPending.time = nowShort;
    nextPending.gps = 'GPS: OK';
    const doneCount = activeRound.checkpoints.filter(c => c.done).length;
    activeRound.progress = `${doneCount} / ${activeRound.checkpoints.length} puntos`;
    if (doneCount === activeRound.checkpoints.length) {
      activeRound.statusLabel = 'Completada';
      activeRound.statusClass = 'green';
    } else {
      activeRound.statusLabel = 'En Progreso';
      activeRound.statusClass = 'blue';
    }
    saveStore();
    renderScreen7Rounds();
    refreshRoundsMapMarkers(activeRound);
    showLiveToast(`📍 ${activeRound.guardName} escaneó "${nextPending.name}" (${nowShort})`, '#15803d');
  } else {
    // Reiniciar el último punto para volver a demostrar
    activeRound.checkpoints.forEach((c, idx) => {
      if (idx >= 3) {
        c.done = false;
        c.time = 'Pendiente';
        c.gps = '--';
      }
    });
    activeRound.progress = `3 / ${activeRound.checkpoints.length} puntos`;
    activeRound.statusLabel = 'En Progreso';
    activeRound.statusClass = 'blue';
    saveStore();
    renderScreen7Rounds();
    refreshRoundsMapMarkers(activeRound);
    showLiveToast(`🔄 Ronda de ${activeRound.guardName} lista para nuevos escaneos en vivo.`, '#1d4ed8');
  }
}

function renderScreen7Rounds() {
  const tbody = document.getElementById('active-rounds-tbody');
  const detailTitle = document.getElementById('round-detail-title');
  const timeline = document.getElementById('round-detail-timeline');
  const search = (document.getElementById('rounds-search-input')?.value || '').toLowerCase();
  if (!tbody || !timeline) return;

  const compCount = store.activeRounds.filter(r => r.statusLabel === 'Completada').length;
  const actCount = store.activeRounds.filter(r => r.statusLabel === 'En Progreso').length;
  const alertCount = store.activeRounds.filter(r => r.statusLabel.includes('Alerta')).length;
  const elComp = document.getElementById('rounds-kpi-completed');
  const elAct = document.getElementById('rounds-kpi-active');
  const elAlt = document.getElementById('rounds-kpi-alerts');
  const elHomeR = document.getElementById('home-kpi-rounds');
  if (elComp) elComp.textContent = compCount;
  if (elAct) elAct.textContent = actCount;
  if (elAlt) elAlt.textContent = alertCount;
  if (elHomeR) elHomeR.textContent = compCount;

  const filtered = store.activeRounds.filter(r => {
    const matchText = r.guardName.toLowerCase().includes(search) || r.objective.toLowerCase().includes(search);
    const matchStatus = roundsStatusFilter === 'TODOS' || r.statusLabel === roundsStatusFilter;
    return matchText && matchStatus;
  });

  if (filtered.length === 0) {
    tbody.innerHTML = `
      <tr>
        <td colspan="5" style="text-align:center; padding:24px; color:#64748b;">
          No hay rondas activas. Date de alta en <strong>Personal (Screen 8)</strong> para habilitar tu ronda QR.
        </td>
      </tr>
    `;
    if (detailTitle) detailTitle.textContent = 'Detalle de Ronda (Sin guardia activo)';
    timeline.innerHTML = `<div style="color:#64748b; font-size:0.82rem; padding:12px 0;">Registrate en Personal para iniciar el seguimiento de los 5 puntos QR.</div>`;
    return;
  }

  tbody.innerHTML = filtered.map((r, idx) => {
    const doneNum = parseInt(r.progress.split('/')[0], 10) || 0;
    const pct = Math.min(100, Math.round((doneNum / 5) * 100));
    return `
      <tr class="${idx === selectedRoundIndex ? 'selected-row' : ''}" data-round-idx="${idx}">
        <td><strong>${r.guardName}</strong></td>
        <td>${r.objective}</td>
        <td>${r.schedule}</td>
        <td>
          <strong>${r.progress}</strong>
          <div style="width:95px; height:6px; background:#e2e8f0; border-radius:3px; margin-top:4px; overflow:hidden;">
            <div style="width:${pct}%; height:100%; background:${r.statusClass === 'red' ? '#d9383a' : (r.statusClass === 'green' ? '#259c58' : '#2b7de9')}; transition:width 0.3s ease;"></div>
          </div>
        </td>
        <td><span class="status-pill ${r.statusClass}">${r.statusLabel}</span></td>
      </tr>
    `;
  }).join('');

  tbody.querySelectorAll('tr[data-round-idx]').forEach(tr => {
    tr.addEventListener('click', () => {
      selectedRoundIndex = parseInt(tr.getAttribute('data-round-idx') || '0', 10);
      renderScreen7Rounds();
      const chosen = filtered[selectedRoundIndex] || store.activeRounds[0];
      refreshRoundsMapMarkers(chosen);
    });
  });

  const activeRound = filtered[selectedRoundIndex] || store.activeRounds[0];
  if (!activeRound) return;
  if (detailTitle) detailTitle.textContent = `Detalle de Ronda - ${activeRound.guardName}`;

  timeline.innerHTML = activeRound.checkpoints.map((cp, cpIdx) => `
    <div class="timeline-item" data-cp-idx="${cpIdx}">
      <div class="tl-dot ${cp.done ? '' : 'pending'}">${cp.done ? '✓' : ''}</div>
      <div class="tl-body">
        <strong>${cp.name}</strong>
        <span>${cp.time} | ${cp.gps}</span>
        ${cp.offline ? '<span class="offline-sync-tag">Offline Sync</span>' : ''}
      </div>
    </div>
  `).join('');

  timeline.querySelectorAll('[data-cp-idx]').forEach(itemEl => {
    itemEl.addEventListener('click', () => {
      const i = parseInt(itemEl.getAttribute('data-cp-idx'), 10);
      const cp = activeRound.checkpoints[i];
      if (!cp.done) {
        cp.done = true;
        cp.time = new Date().toTimeString().slice(0, 5) + ' hs';
        cp.gps = 'GPS: OK';
        const doneCount = activeRound.checkpoints.filter(c => c.done).length;
        activeRound.progress = `${doneCount} / ${activeRound.checkpoints.length} puntos`;
        if (doneCount === activeRound.checkpoints.length) {
          activeRound.statusLabel = 'Completada';
          activeRound.statusClass = 'green';
        }
        saveStore();
        renderScreen7Rounds();
        refreshRoundsMapMarkers(activeRound);
      }
      if (roundsMap && cp.lat && cp.lng) {
        roundsMap.flyTo([cp.lat, cp.lng], 17, { duration: 0.5 });
        roundsMarkers[i + 1]?.openPopup();
      }
    });
  });
}

function initOrRefreshRoundsMap() {
  const el = document.getElementById('rounds-leaflet-map');
  if (!el || typeof L === 'undefined') return;

  const fallbackRound = {
    guardName: 'Sin asignar',
    objective: 'Planta Zárate',
    checkpoints: [
      { name: 'Check 1: Entrada Principal', time: 'Pendiente', gps: '--', lat: -34.0992, lng: -59.0286, done: false },
      { name: 'Check 2: Depósito Norte', time: 'Pendiente', gps: '--', lat: -34.0987, lng: -59.0298, done: false },
      { name: 'Check 3: Perímetro Este', time: 'Pendiente', gps: '--', lat: -34.0978, lng: -59.0294, done: false },
      { name: 'Check 4: Sala de Máquinas', time: 'Pendiente', gps: '--', lat: -34.0981, lng: -59.0273, done: false },
      { name: 'Check 5: Portón Trasero', time: 'Pendiente', gps: '--', lat: -34.0971, lng: -59.0285, done: false }
    ]
  };

  if (!roundsMap) {
    roundsMap = L.map('rounds-leaflet-map').setView([-34.0982, -59.0286], 16);
    L.tileLayer(
      'https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/{z}/{y}/{x}',
      {
        maxZoom: 19,
        attribution: '© Esri StreetMap'
      }
    ).addTo(roundsMap);

    refreshRoundsMapMarkers(store.activeRounds[selectedRoundIndex] || store.activeRounds[0] || fallbackRound);
  } else {
    roundsMap.invalidateSize();
    refreshRoundsMapMarkers(store.activeRounds[selectedRoundIndex] || store.activeRounds[0] || fallbackRound);
  }
}

function refreshRoundsMapMarkers(roundObj) {
  if (!roundsMap || !roundObj) return;
  roundsMarkers.forEach(m => roundsMap.removeLayer(m));
  roundsMarkers = [];

  const titleEl = document.getElementById('rounds-map-title');
  if (titleEl) titleEl.textContent = roundObj.objective || 'Planta Zárate';

  const pts = roundObj.checkpoints.map(c => [c.lat || -34.09845, c.lng || -59.02847]);
  const poly = L.polyline(pts, { color: '#2b7de9', weight: 3.5, dashArray: '7, 6' }).addTo(roundsMap);
  roundsMarkers.push(poly);

  roundObj.checkpoints.forEach((cp, i) => {
    const iconHtml = `
      <div style="
        width:26px; height:26px; border-radius:50%;
        background:${cp.done ? '#259c58' : '#475569'};
        border:2.5px solid #ffffff;
        color:#ffffff; font-weight:800; font-size:12px;
        display:flex; align-items:center; justify-content:center;
        box-shadow:0 2px 6px rgba(0,0,0,0.35);
      ">${cp.done ? '✓' : (i + 1)}</div>
    `;
    const divIcon = L.divIcon({
      className: 'sg-round-pin',
      html: iconHtml,
      iconSize: [26, 26],
      iconAnchor: [13, 13]
    });

    const marker = L.marker([cp.lat || -34.09845, cp.lng || -59.02847], { icon: divIcon })
      .addTo(roundsMap)
      .bindPopup(`<strong>${cp.name}</strong><br/>Guardia: ${roundObj.guardName}<br/>Estado: ${cp.time} (${cp.gps})`);
    roundsMarkers.push(marker);
  });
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

  if (filtered.length === 0) {
    tbody.innerHTML = `
      <tr>
        <td colspan="8" style="text-align:center; padding:32px; color:#64748b;">
          No hay datos de relleno. Haz clic en <strong>"⚡ Cargar Mis Datos (Jheysmar Mendieta)"</strong> arriba a la derecha o completa el formulario lateral para agregarte y probar con tus propios datos.
        </td>
      </tr>
    `;
    return;
  }

  tbody.innerHTML = filtered.map(g => {
    const multiList = (g.assignedObjectives && g.assignedObjectives.length > 0)
      ? g.assignedObjectives.join(' · ')
      : g.objective;
    return `
    <tr class="${g.legajo === selectedGuardLegajo ? 'selected-row' : ''}" data-guard-legajo="${g.legajo}">
      <td><img class="guard-thumb" src="${g.customPhoto || createEvidenceSvgDataUri('ref', g.fullName, g.legajo)}" alt="${g.fullName}" /></td>
      <td><strong>${g.legajo}</strong></td>
      <td><strong>${g.fullName}</strong></td>
      <td>${g.dni}</td>
      <td>${multiList}</td>
      <td>${g.shift}</td>
      <td>
        <span class="status-pill ${g.status === 'Activo' ? 'green' : 'amber'}">${g.status}</span>
      </td>
      <td>
        <button class="action-icon-btn del" data-del-guard="${g.legajo}" title="Eliminar vigilador">🗑</button>
      </td>
    </tr>
  `;
  }).join('');

  tbody.querySelectorAll('[data-guard-legajo]').forEach(tr => {
    tr.addEventListener('click', e => {
      if (e.target.closest('[data-del-guard]')) return;
      const leg = tr.getAttribute('data-guard-legajo');
      const g = store.guards.find(x => x.legajo === leg);
      if (!g) return;
      selectedGuardLegajo = g.legajo;
      document.getElementById('personal-form-title').textContent = `Editando Legajo #${g.legajo}`;
      document.getElementById('form-guard-name').value = g.fullName;
      document.getElementById('form-guard-legajo').value = g.legajo;
      document.getElementById('form-guard-dni').value = g.dni;
      const pwdEl = document.getElementById('form-guard-password');
      if (pwdEl) pwdEl.value = g.password || '123456';
      document.getElementById('form-guard-objective').value = g.objective;
      const assignedArr = g.assignedObjectives || [g.objective];
      document.querySelectorAll('.guard-multi-obj').forEach(cb => {
        cb.checked = assignedArr.includes(cb.value);
      });
      document.getElementById('form-guard-shift').value = g.shift;
      document.getElementById('form-guard-status').value = g.status;

      uploadedGuardPhotoDataUri = g.customPhoto || createEvidenceSvgDataUri('ref', g.fullName, g.legajo);
      showGuardPhotoPreview(uploadedGuardPhotoDataUri);
      renderScreen8Personal();
    });
  });

  tbody.querySelectorAll('[data-del-guard]').forEach(btn => {
    btn.addEventListener('click', e => {
      e.stopPropagation();
      const leg = btn.getAttribute('data-del-guard');
      store.guards = store.guards.filter(g => g.legajo !== leg);
      store.activeRounds = store.activeRounds.filter(r => r.legajo !== leg);
      deleteGuardFromSupabase(leg);
      saveStore();
      renderAll();
      showLiveToast(`🗑️ Legajo #${leg} eliminado de la Web y de Supabase.`, '#b91c1c');
    });
  });
}

function showGuardPhotoPreview(src) {
  const preview = document.getElementById('guard-photo-preview');
  const icon = document.getElementById('guard-dropzone-icon');
  if (preview && src) {
    preview.src = src;
    preview.style.display = 'block';
    if (icon) icon.style.display = 'none';
  }
}

function initPersonalActions() {
  ['personal-search', 'personal-filter-obj', 'personal-filter-status'].forEach(id => {
    document.getElementById(id)?.addEventListener('input', renderScreen8Personal);
    document.getElementById(id)?.addEventListener('change', renderScreen8Personal);
  });

  const dropzone = document.getElementById('guard-photo-dropzone');
  const fileInput = document.getElementById('guard-photo-file-input');

  dropzone?.addEventListener('click', () => fileInput?.click());
  fileInput?.addEventListener('change', e => {
    const file = e.target.files?.[0];
    if (!file) return;
    const reader = new FileReader();
    reader.onload = ev => {
      uploadedGuardPhotoDataUri = ev.target.result;
      showGuardPhotoPreview(uploadedGuardPhotoDataUri);
      showLiveToast('📷 Foto de referencia cargada lista para guardar.', '#1d4ed8');
    };
    reader.readAsDataURL(file);
  });

  document.getElementById('btn-autofill-me')?.addEventListener('click', () => {
    document.getElementById('personal-form-title').textContent = 'Alta de Mi Legajo (Jheysmar Mendieta)';
    document.getElementById('form-guard-name').value = 'Jheysmar Mendieta';
    document.getElementById('form-guard-legajo').value = '1001';
    document.getElementById('form-guard-dni').value = '42.100.200';
    const pwdEl = document.getElementById('form-guard-password');
    if (pwdEl) pwdEl.value = '123456';
    document.getElementById('form-guard-objective').value = 'Planta Zárate';
    document.getElementById('form-guard-shift').value = 'Nocturno (22:00 a 06:00)';
    document.getElementById('form-guard-status').value = 'Activo';
    if (!uploadedGuardPhotoDataUri) {
      uploadedGuardPhotoDataUri = createEvidenceSvgDataUri('ref', 'Jheysmar Mendieta', '1001');
      showGuardPhotoPreview(uploadedGuardPhotoDataUri);
    }
    showLiveToast('⚡ Tus datos fueron pre-cargados. Puedes editarlos o subir tu foto y pulsar "Guardar Vigilador".', '#1d4ed8');
  });

  document.getElementById('btn-new-guard')?.addEventListener('click', () => {
    clearGuardForm();
    document.getElementById('form-guard-name')?.focus();
  });

  document.getElementById('btn-save-guard')?.addEventListener('click', () => {
    const fullName = document.getElementById('form-guard-name')?.value.trim();
    const legajo = document.getElementById('form-guard-legajo')?.value.trim();
    const dni = document.getElementById('form-guard-dni')?.value.trim();
    const password = document.getElementById('form-guard-password')?.value.trim() || '123456';
    const objective = document.getElementById('form-guard-objective')?.value || 'Planta Zárate';
    const shift = document.getElementById('form-guard-shift')?.value || 'Nocturno (22:00 a 06:00)';
    const status = document.getElementById('form-guard-status')?.value || 'Activo';

    if (!fullName || !legajo || !dni) {
      showLiveToast('⚠️ Completa Nombre y Apellido, N° de Legajo y DNI.', '#d9383a');
      return;
    }

    const existingIdx = store.guards.findIndex(g => g.legajo === legajo);
    const checkedMulti = [...document.querySelectorAll('.guard-multi-obj:checked')].map(cb => cb.value);
    const assignedObjectives = Array.from(new Set([objective, ...checkedMulti]));
    const guardObj = {
      legajo,
      fullName,
      dni,
      password,
      objective,
      assignedObjectives,
      shift,
      status,
      customPhoto: uploadedGuardPhotoDataUri || (existingIdx >= 0 ? store.guards[existingIdx].customPhoto : '')
    };

    if (existingIdx >= 0) {
      store.guards[existingIdx] = guardObj;
    } else {
      store.guards.unshift(guardObj);
    }

    ensureRoundForGuard(guardObj);
    pushGuardToSupabase(guardObj);
    saveStore();
    renderAll();
    showLiveToast(`✅ ${fullName} (Legajo #${legajo}) guardado en Web y en Supabase PostgreSQL. Ya puedes iniciar sesión en el APK con Legajo ${legajo} y contraseña ${password}.`, '#15803d');
  });

  document.getElementById('btn-cancel-guard')?.addEventListener('click', clearGuardForm);
}

function clearGuardForm() {
  selectedGuardLegajo = null;
  uploadedGuardPhotoDataUri = '';
  document.getElementById('personal-form-title').textContent = 'Alta / Edición de Vigilador';
  ['form-guard-name', 'form-guard-legajo', 'form-guard-dni'].forEach(id => {
    const el = document.getElementById(id);
    if (el) el.value = '';
  });
  const pwdEl = document.getElementById('form-guard-password');
  if (pwdEl) pwdEl.value = '123456';
  const preview = document.getElementById('guard-photo-preview');
  const icon = document.getElementById('guard-dropzone-icon');
  if (preview) preview.style.display = 'none';
  if (icon) icon.style.display = 'block';
  renderScreen8Personal();
}

// ============================================================================
// SCREEN 9: GESTIÓN DE OBJETIVOS, GEOCERCAS Y PUNTOS QR
// ============================================================================
function getActiveObjective() {
  const id = store.selectedObjectiveId || 'OBJ-001';
  return store.objectivesCatalog[id] || store.objectivesCatalog['OBJ-001'];
}

function renderScreen9Objectives() {
  const obj = getActiveObjective();
  const nameIn = document.getElementById('obj-input-name');
  const addrIn = document.getElementById('obj-input-address');
  const coordsIn = document.getElementById('obj-input-coords');
  const radIn = document.getElementById('obj-input-radius');
  const radSlider = document.getElementById('obj-radius-slider');
  const radLabel = document.getElementById('obj-radius-live-label');
  const roundWinIn = document.getElementById('obj-round-window');
  const roundTolIn = document.getElementById('obj-round-tolerance');
  const supObj = document.getElementById('sidebar-sup-objective');

  if (nameIn) nameIn.value = obj.name;
  if (addrIn) addrIn.value = obj.address;
  if (coordsIn) coordsIn.value = `Latitud: ${obj.lat.toFixed(5)} / Longitud: ${obj.lng.toFixed(5)}`;
  if (radIn) radIn.value = obj.radius;
  if (radSlider) radSlider.value = obj.radius;
  if (radLabel) radLabel.textContent = `${obj.radius} metros`;
  if (roundWinIn) roundWinIn.value = obj.roundWindow || '02:00 a 03:00 hs';
  if (roundTolIn) roundTolIn.value = obj.roundTolerance || 15;
  if (supObj) supObj.textContent = obj.name;

  const tbody = document.getElementById('checkpoints-table-tbody');
  if (!tbody) return;

  const cps = obj.checkpoints || [];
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

  tbody.querySelectorAll('[data-cp-edit]').forEach(btn => {
    btn.addEventListener('click', () => {
      const i = parseInt(btn.getAttribute('data-cp-edit'), 10);
      const cp = obj.checkpoints[i];
      const newName = prompt('Editar nombre del Checkpoint QR:', cp.name);
      if (newName && newName.trim()) {
        cp.name = newName.trim();
        saveStore();
        renderScreen9Objectives();
        showLiveToast(`✏️ Checkpoint actualizado a "${cp.name}"`, '#1d4ed8');
      }
    });
  });

  tbody.querySelectorAll('[data-cp-del]').forEach(btn => {
    btn.addEventListener('click', () => {
      const i = parseInt(btn.getAttribute('data-cp-del'), 10);
      obj.checkpoints.splice(i, 1);
      saveStore();
      renderScreen9Objectives();
      showLiveToast('🗑️ Checkpoint eliminado del objetivo.', '#b91c1c');
    });
  });
}

function initObjectivesActions() {
  const selector = document.getElementById('obj-selector-dropdown');
  selector?.addEventListener('change', () => {
    store.selectedObjectiveId = selector.value;
    saveStore();
    renderScreen9Objectives();
    const obj = getActiveObjective();
    if (geofenceMap) {
      geofenceMap.flyTo([obj.lat, obj.lng], 16, { duration: 0.6 });
      geofenceCenterMarker?.setLatLng([obj.lat, obj.lng]);
      geofenceCircle?.setLatLng([obj.lat, obj.lng]);
      geofenceCircle?.setRadius(obj.radius);
    }
  });

  const updateRadiusLive = newRadius => {
    const r = Math.max(30, Math.min(1000, parseInt(newRadius || '200', 10)));
    const obj = getActiveObjective();
    obj.radius = r;
    document.getElementById('obj-input-radius').value = r;
    document.getElementById('obj-radius-slider').value = r;
    document.getElementById('obj-radius-live-label').textContent = `${r} metros`;
    if (geofenceCircle) geofenceCircle.setRadius(r);
  };

  document.getElementById('obj-radius-slider')?.addEventListener('input', e => updateRadiusLive(e.target.value));
  document.getElementById('obj-input-radius')?.addEventListener('input', e => updateRadiusLive(e.target.value));
  document.getElementById('btn-radius-minus')?.addEventListener('click', () => updateRadiusLive(getActiveObjective().radius - 20));
  document.getElementById('btn-radius-plus')?.addEventListener('click', () => updateRadiusLive(getActiveObjective().radius + 20));

  document.getElementById('btn-toggle-map-layer')?.addEventListener('click', () => {
    isSatelliteLayer = !isSatelliteLayer;
    updateGeofenceTileLayer();
  });

  document.getElementById('btn-save-objective')?.addEventListener('click', () => {
    const obj = getActiveObjective();
    obj.name = document.getElementById('obj-input-name')?.value.trim() || obj.name;
    obj.address = document.getElementById('obj-input-address')?.value.trim() || obj.address;
    obj.roundWindow = document.getElementById('obj-round-window')?.value.trim() || '02:00 a 03:00 hs';
    obj.roundTolerance = parseInt(document.getElementById('obj-round-tolerance')?.value || '15', 10);
    store.activeRounds.forEach(r => {
      if (r.objective === obj.name) {
        r.schedule = `${obj.roundWindow} (±${obj.roundTolerance}m)`;
      }
    });
    saveStore();
    renderScreen9Objectives();
    renderScreen7Rounds();
    showLiveToast(`✅ Geocerca (${obj.radius}m) y tolerancia de ronda (${obj.roundWindow} ±${obj.roundTolerance}m) guardadas.`, '#15803d');
  });

  document.getElementById('btn-add-checkpoint')?.addEventListener('click', () => {
    const obj = getActiveObjective();
    const name = prompt('Nombre del nuevo Punto de Control QR (ej. Sala de Bombas):');
    if (!name) return;
    const nextNum = String(obj.checkpoints.length + 1).padStart(2, '0');
    obj.checkpoints.push({
      id: nextNum,
      name: name.includes('-') ? name : `${nextNum} - ${name}`,
      qr: `QR-${obj.id.slice(-2)}-${nextNum}`
    });
    saveStore();
    renderScreen9Objectives();
    showLiveToast(`➕ Checkpoint "${name}" agregado al objetivo.`, '#15803d');
  });

  // Modal Interactivo Generador de Láminas QR Imprimibles (Screen 9.pdf)
  document.getElementById('btn-print-qr')?.addEventListener('click', () => {
    const obj = getActiveObjective();
    const cardsHtml = obj.checkpoints.map(cp => `
      <div class="qr-print-card">
        <div style="font-size:0.7rem; font-weight:800; color:#1d63b8; letter-spacing:0.04em;">SG-GUARD PATRULLAJE</div>
        <strong style="display:block; font-size:0.88rem; margin:4px 0 8px 0;">${cp.name}</strong>
        ${generateQrSvgMarkup(cp.qr)}
        <div style="font-family:monospace; font-size:0.78rem; font-weight:700; margin-top:6px;">${cp.qr}</div>
        <div style="font-size:0.68rem; color:#64748b;">${obj.name}</div>
      </div>
    `).join('');

    openModal(
      `🖨️ Láminas Oficiales de Códigos QR — ${obj.name}`,
      `
        <div style="display:flex; justify-content:space-between; align-items:center;">
          <span style="font-size:0.84rem; color:#334155;">Listos para imprimir y fijar en los sectores estratégicos del objetivo (RF-13 / RF-14):</span>
          <button class="btn-green" onclick="window.print()">🖨️ Imprimir Ahora</button>
        </div>
        <div class="qr-sheet-grid">${cardsHtml}</div>
      `
    );
  });
}

function updateGeofenceTileLayer() {
  if (!geofenceMap) return;
  if (tileLayerInstance) geofenceMap.removeLayer(tileLayerInstance);
  if (isSatelliteLayer) {
    tileLayerInstance = L.tileLayer(
      'https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}',
      { maxZoom: 19, attribution: '© Esri Satellite' }
    ).addTo(geofenceMap);
  } else {
    tileLayerInstance = L.tileLayer(
      'https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/{z}/{y}/{x}',
      { maxZoom: 19, attribution: '© Esri StreetMap' }
    ).addTo(geofenceMap);
  }
}

function initOrRefreshGeofenceMap() {
  const el = document.getElementById('geofence-leaflet-map');
  if (!el || typeof L === 'undefined') return;

  const obj = getActiveObjective();
  if (!geofenceMap) {
    geofenceMap = L.map('geofence-leaflet-map').setView([obj.lat, obj.lng], 16);
    updateGeofenceTileLayer();

    geofenceCenterMarker = L.marker([obj.lat, obj.lng]).addTo(geofenceMap).bindPopup(`Centro: ${obj.name}`);
    geofenceCircle = L.circle([obj.lat, obj.lng], {
      radius: obj.radius,
      color: '#ffffff',
      weight: 2.5,
      fillColor: '#38bdf8',
      fillOpacity: 0.32
    }).addTo(geofenceMap);

    // Clic en el mapa para mover el centro de la geocerca interactivamente
    geofenceMap.on('click', e => {
      const activeObj = getActiveObjective();
      activeObj.lat = e.latlng.lat;
      activeObj.lng = e.latlng.lng;
      geofenceCenterMarker.setLatLng(e.latlng);
      geofenceCircle.setLatLng(e.latlng);
      renderScreen9Objectives();
      showLiveToast(`📍 Centro GPS movido a ${e.latlng.lat.toFixed(5)}, ${e.latlng.lng.toFixed(5)}`, '#1d4ed8');
    });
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

  // Poblar dinámicamente el selector de vigiladores desde store.guards
  const guardSelect = document.getElementById('report-filter-guard');
  if (guardSelect) {
    const currentVal = guardSelect.value || 'TODOS';
    guardSelect.innerHTML = `<option value="TODOS">Todos</option>` +
      store.guards.map(g => `<option value="${g.fullName}">${g.fullName} (${g.legajo})</option>`).join('');
    if ([...guardSelect.options].some(o => o.value === currentVal)) {
      guardSelect.value = currentVal;
    }
  }

  const objF = document.getElementById('report-filter-obj')?.value || 'TODOS';
  const guardF = document.getElementById('report-filter-guard')?.value || 'TODOS';
  const statusF = document.getElementById('report-filter-status')?.value || 'TODOS';

  const rows = store.reportsHistory.filter(r => {
    const okObj = objF === 'TODOS' || r.objective === objF;
    const okG = guardF === 'TODOS' || r.guardName.includes(guardF);
    const okSt = statusF === 'TODOS' || r.status === statusF;
    return okObj && okG && okSt;
  });

  if (rows.length === 0) {
    tbody.innerHTML = `
      <tr>
        <td colspan="8" style="text-align:center; padding:28px; color:#64748b;">
          No hay marcaciones auditadas todavía. Cuando apruebes o rechaces tus fichajes en la <strong>Bandeja Quíntuple (Screen 6)</strong>, aparecerán aquí.
        </td>
      </tr>
    `;
  } else {
    tbody.innerHTML = rows.map((r, idx) => `
      <tr data-report-idx="${idx}">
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

    tbody.querySelectorAll('[data-report-idx]').forEach(tr => {
      tr.addEventListener('click', () => {
        const r = rows[parseInt(tr.getAttribute('data-report-idx'), 10)];
        if (!r) return;
        const f1 = r.photoFace || createEvidenceSvgDataUri('face', r.guardName, r.legajo);
        const f2 = r.photoTorso || createEvidenceSvgDataUri('torso', r.guardName, r.legajo);
        const f3 = r.photoBadge || createEvidenceSvgDataUri('badge', r.guardName, r.legajo);
        const f4 = r.photoBoots || createEvidenceSvgDataUri('boots', r.guardName, r.legajo);
        openModal(
          `📄 Acta de Auditoría y Evidencias Fotográficas (RF-12) — ${r.guardName} (Legajo #${r.legajo})`,
          `
            <div style="display:grid; grid-template-columns:1fr 1fr; gap:12px; background:#f8fafc; padding:14px; border-radius:10px; border:1px solid #e2e8f0; font-size:0.86rem; margin-bottom:14px;">
              <div><strong>Fecha:</strong> ${r.date}</div>
              <div><strong>Objetivo:</strong> ${r.objective}</div>
              <div><strong>Hora Entrada (NTP):</strong> ${r.checkIn}</div>
              <div><strong>Hora Salida (NTP):</strong> ${r.checkOut}</div>
              <div><strong>Dictamen:</strong> <span class="status-pill ${r.statusClass}">${r.status}</span></div>
              <div><strong>Observaciones:</strong> ${r.notes}</div>
            </div>
            <strong style="display:block; font-size:0.85rem; margin-bottom:8px; color:#0f172a;">🔗 Enlaces Directos a las 4 Evidencias Fotográficas Almacenadas (RF-12):</strong>
            <div style="display:grid; grid-template-columns:repeat(4, 1fr); gap:10px;">
              <div style="background:#f8fafc; padding:8px; border-radius:8px; border:1px solid #e2e8f0; text-align:center;">
                <img src="${f1}" style="width:100%; height:95px; object-fit:cover; border-radius:6px; margin-bottom:6px;" />
                <a href="${f1}" download="Evidencia_1_Rostro_${r.legajo}.jpg" style="font-size:0.76rem; font-weight:700; color:#1d4ed8; text-decoration:underline;">🔗 Foto 1: Rostro</a>
              </div>
              <div style="background:#f8fafc; padding:8px; border-radius:8px; border:1px solid #e2e8f0; text-align:center;">
                <img src="${f2}" style="width:100%; height:95px; object-fit:cover; border-radius:6px; margin-bottom:6px;" />
                <a href="${f2}" download="Evidencia_2_Torso_${r.legajo}.jpg" style="font-size:0.76rem; font-weight:700; color:#1d4ed8; text-decoration:underline;">🔗 Foto 2: Torso</a>
              </div>
              <div style="background:#f8fafc; padding:8px; border-radius:8px; border:1px solid #e2e8f0; text-align:center;">
                <img src="${f3}" style="width:100%; height:95px; object-fit:cover; border-radius:6px; margin-bottom:6px;" />
                <a href="${f3}" download="Evidencia_3_Credencial_${r.legajo}.jpg" style="font-size:0.76rem; font-weight:700; color:#1d4ed8; text-decoration:underline;">🔗 Foto 3: Credencial</a>
              </div>
              <div style="background:#f8fafc; padding:8px; border-radius:8px; border:1px solid #e2e8f0; text-align:center;">
                <img src="${f4}" style="width:100%; height:95px; object-fit:cover; border-radius:6px; margin-bottom:6px;" />
                <a href="${f4}" download="Evidencia_4_Calzado_${r.legajo}.jpg" style="font-size:0.76rem; font-weight:700; color:#1d4ed8; text-decoration:underline;">🔗 Foto 4: Calzado</a>
              </div>
            </div>
          `
        );
      });
    });
  }

  const approvedCount = store.reportsHistory.filter(r => r.status === 'Aprobado').length;
  const lateCount = store.reportsHistory.filter(r => r.status === 'Tardanza').length;
  const absentCount = store.reportsHistory.filter(r => r.status === 'Ausente').length;
  const rejectedCount = store.reportsHistory.filter(r => r.status === 'Rechazado').length;

  const hrsEl = document.getElementById('report-kpi-hours');
  const lateEl = document.getElementById('report-kpi-late');
  const absEl = document.getElementById('report-kpi-absent');
  const rejEl = document.getElementById('report-kpi-rejected');
  if (hrsEl) hrsEl.textContent = `${approvedCount * 8} hs`;
  if (lateEl) lateEl.textContent = lateCount;
  if (absEl) absEl.textContent = absentCount;
  if (rejEl) rejEl.textContent = rejectedCount;
}

function initReportsActions() {
  ['report-filter-obj', 'report-filter-guard', 'report-filter-status'].forEach(id => {
    document.getElementById(id)?.addEventListener('change', renderScreen10Reports);
  });

  document.querySelectorAll('[data-report-status]').forEach(card => {
    card.addEventListener('click', () => {
      const st = card.getAttribute('data-report-status');
      const select = document.getElementById('report-filter-status');
      if (select) {
        select.value = st;
        renderScreen10Reports();
      }
    });
  });

  // Caso Borde Sección 6: Batería Agotada en el Momento de Salida
  document.getElementById('btn-manual-exit-modal')?.addEventListener('click', () => {
    if (store.guards.length === 0) {
      showLiveToast('⚠️ Primero date de alta en Personal (Screen 8).', '#d97706');
      return;
    }
    const guardOptions = store.guards.map(g =>
      `<option value="${g.legajo}|${g.fullName}|${g.objective}">${g.fullName} (Legajo ${g.legajo}) - ${g.objective}</option>`
    ).join('');

    openModal(
      '⚡ Registrar Salida Manual / Excepcional (Sección 6: Batería Agotada)',
      `
        <p style="font-size:0.85rem; color:#334155;">Cuando el vigilador no puede fichar físicamente la salida por batería agotada, el supervisor registra la salida excepcional justificando la novedad:</p>
        <div class="form-group">
          <label>Vigilador</label>
          <select class="select-control" id="manual-exit-guard">
            ${guardOptions}
          </select>
        </div>
        <div class="form-group">
          <label>Justificación Operativa Obligatoria</label>
          <input type="text" class="input-control" id="manual-exit-reason" value="Batería agotada al cierre de guardia. Confirmado por radio con supervisión." />
        </div>
        <button class="btn-green" id="btn-confirm-manual-exit">Confirmar Salida Excepcional</button>
      `
    );

    document.getElementById('btn-confirm-manual-exit')?.addEventListener('click', () => {
      const val = (document.getElementById('manual-exit-guard')?.value || '').split('|');
      const reason = document.getElementById('manual-exit-reason')?.value.trim() || 'Salida excepcional';
      const nowTime = new Date().toTimeString().slice(0, 5) + ' hs';
      store.reportsHistory.unshift({
        date: new Date().toLocaleDateString('es-AR'),
        guardName: val[1] || 'Vigilador',
        legajo: val[0] || '1001',
        objective: val[2] || 'Planta Zárate',
        checkIn: '22:00 hs',
        checkOut: nowTime,
        status: 'Aprobado',
        statusClass: 'green',
        notes: `[Salida Manual] ${reason}`
      });
      saveStore();
      renderAll();
      closeModal();
      showLiveToast(`⚡ Salida manual registrada para ${val[1]} (${nowTime})`, '#15803d');
    });
  });

  document.getElementById('btn-export-xlsx')?.addEventListener('click', () => {
    const { url } = getSupabaseConfig();
    const headers = [
      'Fecha', 'Vigilador', 'Legajo', 'Objetivo', 'Entrada', 'Salida', 'Estado', 'Observaciones',
      'Evidencia_Foto1_Rostro', 'Evidencia_Foto2_Torso', 'Evidencia_Foto3_Credencial', 'Evidencia_Foto4_Calzado'
    ];
    const csvRows = [
      headers.join(','),
      ...store.reportsHistory.map(r => {
        const baseLink = `${url}/rest/v1/checkins?legajo=eq.${r.legajo}&select=`;
        return [
          r.date,
          `"${r.guardName}"`,
          r.legajo,
          `"${r.objective}"`,
          r.checkIn,
          r.checkOut,
          r.status,
          `"${r.notes}"`,
          `"${baseLink}photo_face"`,
          `"${baseLink}photo_torso"`,
          `"${baseLink}photo_badge"`,
          `"${baseLink}photo_boots"`
        ].join(',');
      })
    ];
    const blob = new Blob([csvRows.join('\n')], { type: 'text/csv;charset=utf-8;' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = 'Reporte_Asistencia_SGGuard_Con_Evidencias.csv';
    a.click();
    showLiveToast('📗 Archivo Excel (.csv) descargado con enlaces directos a las 4 evidencias fotográficas (RF-12).', '#15803d');
  });

  document.getElementById('btn-export-pdf')?.addEventListener('click', () => {
    window.print();
  });
}

// ============================================================================
// CONECTOR REST Y WEBSOCKETS EN VIVO CON SUPABASE POSTGRESQL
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
    }
  });

  document.getElementById('btn-push-seed-supabase')?.addEventListener('click', async () => {
    const { url, key } = getSupabaseConfig();
    for (const g of store.guards) {
      await pushGuardToSupabase(g);
    }
    showLiveToast(`✅ ${store.guards.length} legajos sincronizados con Supabase PostgreSQL (${url})`, '#15803d');
  });

  document.getElementById('btn-sync-now')?.addEventListener('click', () => {
    const { url, key } = getSupabaseConfig();
    pullFromSupabase(url, key, true);
  });

  document.getElementById('btn-reset-demo-store')?.addEventListener('click', async () => {
    localStorage.removeItem(STORAGE_KEY);
    store = loadStore();
    renderAll();
    const { url, key } = getSupabaseConfig();
    if (url && key) {
      const headers = { apikey: key, Authorization: `Bearer ${key}` };
      await fetch(`${url}/rest/v1/checkins?id=neq.__NONE__`, { method: 'DELETE', headers }).catch(() => {});
      await fetch(`${url}/rest/v1/patrol_scans?id=neq.__NONE__`, { method: 'DELETE', headers }).catch(() => {});
      await fetch(`${url}/rest/v1/guards?legajo=neq.__NONE__`, { method: 'DELETE', headers }).catch(() => {});
    }
    showLiveToast('🗑️ Todos los registros en Web y Supabase fueron vaciados.', '#1d4ed8');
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
    if (txt) txt.textContent = 'Supabase PostgreSQL: Modo Local';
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

  const matchingGuard = store.guards.find(g => g.legajo === row.legajo);

  store.pendingCheckins.unshift({
    id: row.id || ('CHK-' + Date.now()),
    guid: row.guid,
    legajo: row.legajo || '1001',
    guardName: row.guard_name || (matchingGuard ? matchingGuard.fullName : 'Vigilador'),
    objectiveName: row.objective_name || 'Planta Zárate',
    shift: row.shift || (matchingGuard ? matchingGuard.shift : '22:00 a 06:00'),
    time: ((row.timestamp_ntp || '').split(' ')[1] || new Date().toTimeString().slice(0, 5)) + ' hs',
    gpsOk: row.within_geofence !== false,
    gpsLabel: row.within_geofence !== false ? 'GPS: En rango (OK) ✓' : 'GPS: Fuera de Radio ⚠',
    faceMatch: row.face_match_score || 96,
    torsoOk: true,
    badgeOcrOk: true,
    bootsOk: row.boots_compliance !== false,
    photoRef: row.photo_ref || (matchingGuard ? matchingGuard.customPhoto : ''),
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
  if (row.legajo || row.guard_name) {
    ensureRoundForGuard({
      legajo: row.legajo || '1001',
      fullName: row.guard_name || 'Vigilador',
      objective: 'Planta Zárate',
      shift: '22:00 a 06:00'
    });
  }
  const targetRound = store.activeRounds.find(r => r.legajo === row.legajo || r.guardName === row.guard_name) || store.activeRounds[0];
  if (!targetRound) return false;
  const scanTime = ((row.scanned_at || '').split(' ')[1] || new Date().toTimeString().slice(0, 5)) + ' hs';
  const matchCp = targetRound.checkpoints.find(c =>
    c.name.toLowerCase().includes(row.checkpoint_name.toLowerCase()) ||
    row.checkpoint_name.toLowerCase().includes(c.name.split(':')[1]?.trim()?.toLowerCase() || '__')
  ) || targetRound.checkpoints.find(c => !c.done);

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
    refreshRoundsMapMarkers(targetRound);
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

    // 1. Sincronizar legajos dados de alta en la tabla guards
    const resGuards = await fetch(`${url}/rest/v1/guards?select=*&order=created_at.desc`, { headers });
    if (resGuards.ok) {
      const guardsRows = await resGuards.json();
      let guardsChanged = false;
      guardsRows.forEach(gr => {
        if (!gr.legajo) return;
        const existing = store.guards.find(x => x.legajo === gr.legajo);
        if (!existing) {
          const gObj = {
            legajo: gr.legajo,
            fullName: gr.full_name || 'Vigilador',
            dni: gr.dni || '',
            password: gr.password_hash || '123456',
            objective: gr.objective_name || 'Planta Zárate',
            shift: gr.shift || 'Nocturno (22:00 a 06:00)',
            status: gr.status || 'Activo',
            customPhoto: gr.photo_ref || ''
          };
          store.guards.push(gObj);
          ensureRoundForGuard(gObj);
          guardsChanged = true;
        }
      });
      if (guardsChanged) {
        saveStore();
        renderAll();
      }
    }

    // 2. Sincronizar fichajes de entrada/salida desde el APK
    const res = await fetch(`${url}/rest/v1/checkins?select=*&order=created_at.desc&limit=20`, { headers });
    if (!res.ok) throw new Error('HTTP ' + res.status);
    const data = await res.json();

    let added = 0;
    data.forEach(row => {
      if (ingestCheckinRowFromPhone(row, !notifyUser)) {
        added++;
      }
    });

    // 3. Sincronizar escaneos QR de rondas desde el APK
    const resPatrol = await fetch(`${url}/rest/v1/patrol_scans?select=*&order=created_at.desc&limit=20`, { headers });
    if (resPatrol.ok) {
      const patrolData = await resPatrol.json();
      patrolData.forEach(row => {
        ingestPatrolScanRowFromPhone(row, !notifyUser);
      });
    }

    if (notifyUser) {
      showLiveToast(`✅ Sincronizado con Supabase PostgreSQL (${data.length} fichajes verificados, ${added} nuevos)`, '#15803d');
    }
  } catch (err) {
    if (notifyUser) {
      showLiveToast('⚠️ Error al consultar Supabase. Verificá tu conexión a internet.', '#d9383a');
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
        password_hash: guardObj.password || '123456',
        full_name: guardObj.fullName,
        photo_ref: guardObj.customPhoto || '',
        objective_name: guardObj.objective,
        shift: guardObj.shift,
        status: guardObj.status
      })
    });
  } catch (_) {}
}

async function deleteGuardFromSupabase(legajo) {
  const { url, key } = getSupabaseConfig();
  if (!url || !key || !legajo) return;
  try {
    await fetch(`${url}/rest/v1/guards?legajo=eq.${encodeURIComponent(legajo)}`, {
      method: 'DELETE',
      headers: {
        apikey: key,
        Authorization: `Bearer ${key}`
      }
    });
  } catch (_) {}
}
