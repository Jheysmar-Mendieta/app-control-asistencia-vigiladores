-- Migración: hash de contraseñas (pgcrypto), RPC de login y Supabase Storage para fotos

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 0. Asegurar columna de checkpoints QR en objectives y cargar objetivo de pruebas
ALTER TABLE public.objectives ADD COLUMN IF NOT EXISTS checkpoints_json JSONB DEFAULT '[]'::jsonb;

INSERT INTO public.objectives (id, code, name, address, lat, lng, geofence_radius, checkpoints_json)
VALUES (
  'OBJ-005', 'CAS-01', 'Casa de Pruebas', 'Manuel Láinez 2421, Boulogne, Buenos Aires',
  -34.5031051, -58.5792146, 60,
  '[
    {"id":"01","name":"01 - Puerta principal","qr":"QR-CASA-01"},
    {"id":"02","name":"02 - Living","qr":"QR-CASA-02"},
    {"id":"03","name":"03 - Cocina","qr":"QR-CASA-03"},
    {"id":"04","name":"04 - Patio","qr":"QR-CASA-04"},
    {"id":"05","name":"05 - Portón","qr":"QR-CASA-05"}
  ]'::jsonb
)
ON CONFLICT (id) DO UPDATE SET
  name = EXCLUDED.name,
  address = EXCLUDED.address,
  lat = EXCLUDED.lat,
  lng = EXCLUDED.lng,
  geofence_radius = EXCLUDED.geofence_radius,
  checkpoints_json = EXCLUDED.checkpoints_json;

-- 1. Hashear contraseñas existentes que todavía estén en texto plano
UPDATE public.guards
SET password_hash = crypt(password_hash, gen_salt('bf'))
WHERE password_hash IS NOT NULL
  AND password_hash <> ''
  AND password_hash NOT LIKE '$2a$%'
  AND password_hash NOT LIKE '$2b$%';

-- 2. Bloquear lectura pública de la columna password_hash (permisos por columna)
REVOKE SELECT ON public.guards FROM anon, authenticated;
GRANT SELECT (
  legajo, dni, full_name, photo_ref,
  current_objective_id, objective_name, shift, status, created_at
) ON public.guards TO anon, authenticated;

-- 3. RPC segura de login para la app Android (nunca devuelve password_hash)
CREATE OR REPLACE FUNCTION public.authenticate_guard(
  p_identifier TEXT,
  p_password TEXT
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
  v_clean TEXT := regexp_replace(trim(coalesce(p_identifier, '')), '\.', '', 'g');
  v_guard public.guards%ROWTYPE;
  v_valid BOOLEAN := FALSE;
BEGIN
  SELECT * INTO v_guard
  FROM public.guards
  WHERE lower(trim(legajo)) = lower(trim(p_identifier))
     OR (v_clean <> '' AND regexp_replace(trim(dni), '\.', '', 'g') = v_clean)
  LIMIT 1;

  IF NOT FOUND THEN
    RETURN jsonb_build_object('ok', false, 'error', 'Legajo o DNI no encontrado.');
  END IF;

  IF v_guard.password_hash LIKE '$2a$%' OR v_guard.password_hash LIKE '$2b$%' THEN
    v_valid := (v_guard.password_hash = crypt(trim(coalesce(p_password, '')), v_guard.password_hash));
  ELSE
    v_valid := (v_guard.password_hash = trim(coalesce(p_password, '')));
  END IF;

  IF NOT v_valid THEN
    RETURN jsonb_build_object('ok', false, 'error', 'Contraseña incorrecta.');
  END IF;

  RETURN jsonb_build_object(
    'ok', true,
    'guard', jsonb_build_object(
      'legajo', v_guard.legajo,
      'dni', v_guard.dni,
      'full_name', v_guard.full_name,
      'current_objective_id', v_guard.current_objective_id,
      'objective_name', v_guard.objective_name,
      'shift', v_guard.shift,
      'status', v_guard.status
    )
  );
END;
$$;

-- 4. RPC para crear o editar vigiladores hasheando la contraseña del lado del servidor
CREATE OR REPLACE FUNCTION public.upsert_guard_with_password(
  p_legajo TEXT,
  p_dni TEXT,
  p_password TEXT,
  p_full_name TEXT,
  p_photo_ref TEXT DEFAULT '',
  p_objective_id TEXT DEFAULT NULL,
  p_objective_name TEXT DEFAULT 'Casa de Pruebas',
  p_shift TEXT DEFAULT 'Tarde (14:00 a 22:00)',
  p_status TEXT DEFAULT 'Activo'
)
RETURNS JSONB
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path = public, extensions
AS $$
DECLARE
  v_existing_hash TEXT;
  v_final_hash TEXT;
BEGIN
  SELECT password_hash INTO v_existing_hash FROM public.guards WHERE legajo = p_legajo;

  IF p_password IS NOT NULL AND trim(p_password) <> '' THEN
    v_final_hash := crypt(trim(p_password), gen_salt('bf'));
  ELSIF v_existing_hash IS NOT NULL THEN
    v_final_hash := v_existing_hash;
  ELSE
    v_final_hash := crypt('123456', gen_salt('bf'));
  END IF;

  INSERT INTO public.guards (
    legajo, dni, password_hash, full_name, photo_ref,
    current_objective_id, objective_name, shift, status
  )
  VALUES (
    trim(p_legajo), trim(p_dni), v_final_hash, trim(p_full_name), coalesce(p_photo_ref, ''),
    p_objective_id, coalesce(p_objective_name, 'Casa de Pruebas'),
    coalesce(p_shift, 'Tarde (14:00 a 22:00)'), coalesce(p_status, 'Activo')
  )
  ON CONFLICT (legajo) DO UPDATE SET
    dni = EXCLUDED.dni,
    password_hash = EXCLUDED.password_hash,
    full_name = EXCLUDED.full_name,
    photo_ref = EXCLUDED.photo_ref,
    current_objective_id = EXCLUDED.current_objective_id,
    objective_name = EXCLUDED.objective_name,
    shift = EXCLUDED.shift,
    status = EXCLUDED.status;

  RETURN jsonb_build_object('ok', true, 'legajo', trim(p_legajo));
END;
$$;

GRANT EXECUTE ON FUNCTION public.authenticate_guard(TEXT, TEXT) TO anon, authenticated;
GRANT EXECUTE ON FUNCTION public.upsert_guard_with_password(TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, TEXT, TEXT) TO anon, authenticated;

-- 5. Bucket de Supabase Storage para evidencias fotográficas
INSERT INTO storage.buckets (id, name, public)
VALUES ('evidence-photos', 'evidence-photos', true)
ON CONFLICT (id) DO UPDATE SET public = true;

DROP POLICY IF EXISTS "Public read evidence photos" ON storage.objects;
CREATE POLICY "Public read evidence photos"
  ON storage.objects FOR SELECT
  USING (bucket_id = 'evidence-photos');

DROP POLICY IF EXISTS "Allow upload evidence photos" ON storage.objects;
CREATE POLICY "Allow upload evidence photos"
  ON storage.objects FOR INSERT
  WITH CHECK (bucket_id = 'evidence-photos');

DROP POLICY IF EXISTS "Allow update evidence photos" ON storage.objects;
CREATE POLICY "Allow update evidence photos"
  ON storage.objects FOR UPDATE
  USING (bucket_id = 'evidence-photos');
