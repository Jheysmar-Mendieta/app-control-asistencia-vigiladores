-- ============================================================================
-- SG-GUARD | CONTROL Y SEGURIDAD - ESQUEMA OFICIAL POSTGRESQL PARA SUPABASE
-- Conecta en TIEMPO REAL la App Móvil Android (Kotlin) y el Backoffice Web
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- 1. FUNCIÓN DE TIMESTAMP SECURIZADO DEL SERVIDOR (RF-02: Previsión de Fraude Horario)
CREATE OR REPLACE FUNCTION public.get_server_ntp_time()
RETURNS TIMESTAMPTZ
LANGUAGE sql
STABLE
AS $$
  SELECT NOW();
$$;

-- 2. TABLA DE OBJETIVOS OPERATIVOS, GEOCERCAS Y CHECKPOINTS (RF-07, RF-10, Screen 9)
CREATE TABLE IF NOT EXISTS public.objectives (
  id TEXT PRIMARY KEY,
  code TEXT NOT NULL UNIQUE,
  name TEXT NOT NULL,
  address TEXT NOT NULL,
  lat DOUBLE PRECISION NOT NULL,
  lng DOUBLE PRECISION NOT NULL,
  geofence_radius INTEGER NOT NULL DEFAULT 200,
  checkpoints_json JSONB DEFAULT '[
    {"id":"01","name":"Portón Norte","qr":"QR-ZAR-01"},
    {"id":"02","name":"Depósito","qr":"QR-ZAR-02"},
    {"id":"03","name":"Subsuelo","qr":"QR-ZAR-03"},
    {"id":"04","name":"Perímetro Este","qr":"QR-ZAR-04"},
    {"id":"05","name":"Estacionamiento","qr":"QR-ZAR-05"}
  ]'::jsonb,
  created_at TIMESTAMPTZ DEFAULT NOW()
);

-- 3. TABLA DE VIGILADORES Y LEGAJOS (RF-01, RF-10, Screen 8)
CREATE TABLE IF NOT EXISTS public.guards (
  legajo TEXT PRIMARY KEY,
  dni TEXT NOT NULL,
  password_hash TEXT NOT NULL DEFAULT '123456',
  full_name TEXT NOT NULL,
  photo_ref TEXT,
  current_objective_id TEXT REFERENCES public.objectives(id) ON DELETE SET NULL,
  objective_name TEXT DEFAULT 'Planta Zárate',
  shift TEXT DEFAULT 'Nocturno (22:00 a 06:00)',
  status TEXT DEFAULT 'Activo',
  created_at TIMESTAMPTZ DEFAULT NOW()
);

-- 4. TABLA DE FICHAJES / BANDEJA QUÍNTUPLE CON GUID IDEMPOTENTE (RF-02..RF-11, Screen 6)
CREATE TABLE IF NOT EXISTS public.checkins (
  id TEXT PRIMARY KEY,
  guid UUID NOT NULL UNIQUE, -- Idempotencia en sincronización (Sección 6)
  legajo TEXT NOT NULL,
  guard_name TEXT NOT NULL,
  objective_id TEXT NOT NULL,
  objective_name TEXT NOT NULL,
  shift TEXT DEFAULT '22:00 a 06:00',
  type TEXT NOT NULL DEFAULT 'ENTRADA',
  timestamp_ntp TEXT NOT NULL,
  time_source TEXT DEFAULT 'NTP / Monotonic Clock',
  is_offline_sync BOOLEAN DEFAULT FALSE,
  is_unscheduled_coverage BOOLEAN DEFAULT FALSE,
  gps_lat DOUBLE PRECISION,
  gps_lng DOUBLE PRECISION,
  distance_to_center DOUBLE PRECISION DEFAULT 14.0,
  within_geofence BOOLEAN DEFAULT TRUE,
  geofence_status TEXT DEFAULT 'DENTRO_DE_RADIO',
  mock_location_detected BOOLEAN DEFAULT FALSE,
  -- Fotos reales tomadas desde la cámara del celular (Base64 / URL)
  photo_ref TEXT,
  photo_face TEXT,
  photo_torso TEXT,
  photo_badge TEXT,
  photo_boots TEXT,
  face_match_score NUMERIC(5,2) DEFAULT 94.0,
  notes TEXT,
  review_status TEXT DEFAULT 'PENDIENTE',
  review_notes TEXT,
  created_at TIMESTAMPTZ DEFAULT NOW()
);

-- 5. TABLA DE ESCANEOS DE RONDAS PERIMETRALES QR (RF-13, RF-14, Screen 5 & Screen 7)
CREATE TABLE IF NOT EXISTS public.patrol_scans (
  id TEXT PRIMARY KEY,
  guid UUID NOT NULL UNIQUE,
  round_id TEXT NOT NULL DEFAULT 'RND-ZAR-N1',
  checkpoint_id TEXT NOT NULL,
  checkpoint_name TEXT NOT NULL,
  qr_hash TEXT NOT NULL,
  legajo TEXT NOT NULL,
  guard_name TEXT NOT NULL,
  objective_id TEXT NOT NULL,
  scanned_at TEXT NOT NULL,
  gps_lat DOUBLE PRECISION,
  gps_lng DOUBLE PRECISION,
  gps_status TEXT DEFAULT 'OK',
  is_offline_sync BOOLEAN DEFAULT FALSE,
  incident_text TEXT,
  approval_status TEXT DEFAULT 'APROBADO',
  created_at TIMESTAMPTZ DEFAULT NOW()
);

-- 6. POLÍTICAS RLS ABIERTAS PARA SINCRONIZACIÓN ENTRE EL CELULAR Y LA WEB
ALTER TABLE public.objectives ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.guards ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.checkins ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.patrol_scans ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Public access objectives" ON public.objectives;
CREATE POLICY "Public access objectives" ON public.objectives FOR ALL USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "Public access guards" ON public.guards;
CREATE POLICY "Public access guards" ON public.guards FOR ALL USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "Public access checkins" ON public.checkins;
CREATE POLICY "Public access checkins" ON public.checkins FOR ALL USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "Public access patrol_scans" ON public.patrol_scans;
CREATE POLICY "Public access patrol_scans" ON public.patrol_scans FOR ALL USING (true) WITH CHECK (true);

-- 7. HABILITAR SUPABASE REALTIME (WEBSOCKETS EN VIVO PARA LA WEB Y EL CELULAR)
DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_publication_tables
    WHERE pubname = 'supabase_realtime' AND tablename = 'checkins'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.checkins;
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_publication_tables
    WHERE pubname = 'supabase_realtime' AND tablename = 'patrol_scans'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.patrol_scans;
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_publication_tables
    WHERE pubname = 'supabase_realtime' AND tablename = 'guards'
  ) THEN
    ALTER PUBLICATION supabase_realtime ADD TABLE public.guards;
  END IF;
END $$;

-- 8. DATOS INICIALES (SEED SEGÚN BOCETOS SCREEN 1..10)
INSERT INTO public.objectives (id, code, name, address, lat, lng, geofence_radius)
VALUES
  ('OBJ-001', 'ZAR-01', 'Planta Zárate', 'Ruta Nacional 9, Km 84, Zárate, Buenos Aires', -34.09845, -59.02847, 200),
  ('OBJ-002', 'OFC-02', 'Oficina central', 'Av. Leandro N. Alem 855, Retiro, CABA', -34.59620, -58.37120, 120),
  ('OBJ-003', 'CAM-03', 'Planta Campana', 'Ruta 6 Km 4.5, Campana, Buenos Aires', -34.16850, -58.95920, 180)
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.guards (legajo, dni, password_hash, full_name, current_objective_id, objective_name, shift, status)
VALUES
  ('4512', '38.291.048', '123456', 'Juan Pérez', 'OBJ-001', 'Planta Zárate', 'Nocturno (22:00 a 06:00)', 'Activo'),
  ('12345', '38.291.048', '123456', 'Juan Pérez', 'OBJ-001', 'Planta Zárate', 'Nocturno (22:00 a 06:00)', 'Activo'),
  ('3910', '35.109.842', '123456', 'Lucas Gómez', 'OBJ-001', 'Planta Zárate', 'Tarde (14:00 a 22:00)', 'Activo'),
  ('4892', '40.384.192', '123456', 'María Delgado', 'OBJ-003', 'Planta Campana', 'Mañana (06:00 a 14:00)', 'Licencia')
ON CONFLICT (legajo) DO NOTHING;
