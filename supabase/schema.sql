-- Esquema de base de datos PostgreSQL para Supabase (SG-Guard)

CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Hora del servidor para registrar fichajes sin depender del reloj del celular
CREATE OR REPLACE FUNCTION public.get_server_ntp_time()
RETURNS TIMESTAMPTZ
LANGUAGE sql
STABLE
AS $$
  SELECT NOW();
$$;

-- Objetivos, geocercas y puntos QR
CREATE TABLE IF NOT EXISTS public.objectives (
  id TEXT PRIMARY KEY,
  code TEXT NOT NULL UNIQUE,
  name TEXT NOT NULL,
  address TEXT NOT NULL,
  lat DOUBLE PRECISION NOT NULL,
  lng DOUBLE PRECISION NOT NULL,
  geofence_radius INTEGER NOT NULL DEFAULT 100,
  checkpoints_json JSONB DEFAULT '[
    {"id":"01","name":"Puerta principal","qr":"QR-CASA-01"},
    {"id":"02","name":"Living","qr":"QR-CASA-02"},
    {"id":"03","name":"Cocina","qr":"QR-CASA-03"},
    {"id":"04","name":"Patio","qr":"QR-CASA-04"},
    {"id":"05","name":"Portón","qr":"QR-CASA-05"}
  ]'::jsonb,
  created_at TIMESTAMPTZ DEFAULT NOW()
);

-- Vigiladores y legajos
CREATE TABLE IF NOT EXISTS public.guards (
  legajo TEXT PRIMARY KEY,
  dni TEXT NOT NULL,
  password_hash TEXT NOT NULL DEFAULT '123456',
  full_name TEXT NOT NULL,
  photo_ref TEXT,
  current_objective_id TEXT REFERENCES public.objectives(id) ON DELETE SET NULL,
  objective_name TEXT DEFAULT 'Casa de Pruebas',
  shift TEXT DEFAULT 'Tarde (14:00 a 22:00)',
  status TEXT DEFAULT 'Activo',
  created_at TIMESTAMPTZ DEFAULT NOW()
);

-- Fichajes de entrada y salida
CREATE TABLE IF NOT EXISTS public.checkins (
  id TEXT PRIMARY KEY,
  guid UUID NOT NULL UNIQUE,
  legajo TEXT NOT NULL,
  guard_name TEXT NOT NULL,
  objective_id TEXT NOT NULL,
  objective_name TEXT NOT NULL,
  shift TEXT DEFAULT '14:00 a 22:00',
  type TEXT NOT NULL DEFAULT 'ENTRADA',
  timestamp_ntp TEXT NOT NULL,
  time_source TEXT DEFAULT 'NTP / Monotonic Clock',
  is_offline_sync BOOLEAN DEFAULT FALSE,
  is_unscheduled_coverage BOOLEAN DEFAULT FALSE,
  gps_lat DOUBLE PRECISION,
  gps_lng DOUBLE PRECISION,
  distance_to_center DOUBLE PRECISION DEFAULT 0.0,
  within_geofence BOOLEAN DEFAULT TRUE,
  geofence_status TEXT DEFAULT 'DENTRO_DE_RADIO',
  mock_location_detected BOOLEAN DEFAULT FALSE,
  photo_ref TEXT,
  photo_face TEXT,
  photo_torso TEXT,
  photo_badge TEXT,
  photo_boots TEXT,
  face_match_score NUMERIC(5,2),
  notes TEXT,
  review_status TEXT DEFAULT 'PENDIENTE',
  review_notes TEXT,
  created_at TIMESTAMPTZ DEFAULT NOW()
);

-- Escaneos de puntos QR en rondas
CREATE TABLE IF NOT EXISTS public.patrol_scans (
  id TEXT PRIMARY KEY,
  guid UUID NOT NULL UNIQUE,
  round_id TEXT NOT NULL DEFAULT 'RND-01',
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

-- Políticas RLS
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

-- Realtime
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

-- Objetivos iniciales
INSERT INTO public.objectives (id, code, name, address, lat, lng, geofence_radius)
VALUES
  ('OBJ-005', 'CAS-01', 'Casa de Pruebas', 'Manuel Láinez 2421, Boulogne, Buenos Aires', -34.5031051, -58.5792146, 60),
  ('OBJ-001', 'ZAR-01', 'Planta Zárate', 'Ruta Nacional 9, Km 84, Zárate, Buenos Aires', -34.09845, -59.02847, 200),
  ('OBJ-002', 'OFC-02', 'Oficina central', 'Av. Leandro N. Alem 855, Retiro, CABA', -34.59620, -58.37120, 120),
  ('OBJ-003', 'CAM-03', 'Planta Campana', 'Ruta 6 Km 4.5, Campana, Buenos Aires', -34.16850, -58.95920, 180)
ON CONFLICT (id) DO NOTHING;
