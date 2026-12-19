-- Bryan's Nov 23 2026 ask: record damage the mechanic isn't touching, before the work, so a
-- customer can't later blame the shop for it. The mechanic marks panels on a car diagram (type,
-- note, photo); the customer signs off (typed name, in app or on the mechanic's phone) and the
-- record locks. Free for every verified mechanic. Shown on the invoice page.

-- 1. One check-in per job: "no damage found" and the customer's sign-off.
CREATE TABLE IF NOT EXISTS public.job_damage_checkins (
  mechanic_job_id UUID PRIMARY KEY REFERENCES public.mechanic_jobs(id) ON DELETE CASCADE,
  mechanic_user_id UUID NOT NULL DEFAULT auth.uid() REFERENCES auth.users(id) ON DELETE CASCADE,
  no_damage BOOLEAN NOT NULL DEFAULT false,
  signed_at TIMESTAMPTZ,
  signed_by UUID REFERENCES auth.users(id),
  signed_name TEXT CHECK (length(signed_name) <= 100),
  sign_method TEXT CHECK (sign_method IN ('in_person', 'phone', 'text', 'in_app')),
  mark_count INT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
ALTER TABLE public.job_damage_checkins ENABLE ROW LEVEL SECURITY;

CREATE OR REPLACE FUNCTION public.job_damage_signed(p_job_id UUID)
RETURNS BOOLEAN LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT EXISTS (SELECT 1 FROM job_damage_checkins WHERE mechanic_job_id = p_job_id AND signed_at IS NOT NULL);
$$;
REVOKE ALL ON FUNCTION public.job_damage_signed(UUID) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.job_damage_signed(UUID) TO authenticated;

CREATE POLICY "Mechanic reads own damage check-ins" ON public.job_damage_checkins
  FOR SELECT USING (mechanic_user_id = auth.uid());
CREATE POLICY "Owner reads damage check-ins for their vehicles" ON public.job_damage_checkins
  FOR SELECT USING (EXISTS (
    SELECT 1 FROM mechanic_jobs mj JOIN vehicles v ON v.id = mj.vehicle_id
     WHERE mj.id = job_damage_checkins.mechanic_job_id AND v.owner_id = auth.uid()));
CREATE POLICY "Mechanic starts check-in on own job" ON public.job_damage_checkins
  FOR INSERT WITH CHECK (mechanic_user_id = auth.uid() AND signed_at IS NULL
    AND EXISTS (SELECT 1 FROM mechanic_jobs mj WHERE mj.id = mechanic_job_id AND mj.mechanic_user_id = auth.uid()));
CREATE POLICY "Mechanic edits unsigned check-in" ON public.job_damage_checkins
  FOR UPDATE USING (mechanic_user_id = auth.uid() AND signed_at IS NULL)
  WITH CHECK (mechanic_user_id = auth.uid() AND signed_at IS NULL);
-- the sign-off columns are written only by sign_off_job_damage()
REVOKE INSERT, UPDATE, DELETE ON public.job_damage_checkins FROM authenticated, anon;
GRANT INSERT (mechanic_job_id, mechanic_user_id, no_damage) ON public.job_damage_checkins TO authenticated;
GRANT UPDATE (no_damage) ON public.job_damage_checkins TO authenticated;

-- 2. Marks on the diagram. Panel keys mirror CarPanel in DamageModels.kt and the invoice page.
ALTER TABLE public.mechanic_job_media DROP CONSTRAINT IF EXISTS mechanic_job_media_category_check;
ALTER TABLE public.mechanic_job_media ADD CONSTRAINT mechanic_job_media_category_check
  CHECK (category IN ('general', 'pre_existing', 'pre_scan', 'post_scan', 'inspection'));

CREATE TABLE IF NOT EXISTS public.job_damage_marks (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  mechanic_job_id UUID NOT NULL REFERENCES public.mechanic_jobs(id) ON DELETE CASCADE,
  mechanic_user_id UUID NOT NULL DEFAULT auth.uid() REFERENCES auth.users(id) ON DELETE CASCADE,
  panel TEXT NOT NULL CHECK (panel IN (
    'front_bumper', 'hood', 'windshield', 'roof', 'rear_window', 'trunk', 'rear_bumper',
    'left_front_fender', 'left_front_door', 'left_rear_door', 'left_rear_quarter',
    'right_front_fender', 'right_front_door', 'right_rear_door', 'right_rear_quarter',
    'left_front_wheel', 'right_front_wheel', 'left_rear_wheel', 'right_rear_wheel',
    'interior', 'other')),
  damage_type TEXT NOT NULL CHECK (damage_type IN ('scratch', 'dent', 'chip', 'crack', 'broken', 'missing', 'rust', 'other')),
  note TEXT CHECK (length(note) <= 500),
  -- NO ACTION (not SET NULL): a photo on the record can't be deleted out from under it.
  -- Deleting the whole job still works, since both rows go in the same statement.
  media_id UUID REFERENCES public.mechanic_job_media(id),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS job_damage_marks_job_idx ON public.job_damage_marks (mechanic_job_id, created_at);
CREATE INDEX IF NOT EXISTS job_damage_marks_media_idx ON public.job_damage_marks (media_id) WHERE media_id IS NOT NULL;
ALTER TABLE public.job_damage_marks ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Mechanic reads own damage marks" ON public.job_damage_marks
  FOR SELECT USING (mechanic_user_id = auth.uid());
CREATE POLICY "Owner reads damage marks for their vehicles" ON public.job_damage_marks
  FOR SELECT USING (EXISTS (
    SELECT 1 FROM mechanic_jobs mj JOIN vehicles v ON v.id = mj.vehicle_id
     WHERE mj.id = job_damage_marks.mechanic_job_id AND v.owner_id = auth.uid()));
-- writes only on the mechanic's own job, only before the customer signs, and the photo must be this job's
CREATE POLICY "Mechanic adds damage marks before sign-off" ON public.job_damage_marks
  FOR INSERT WITH CHECK (
    mechanic_user_id = auth.uid() AND NOT public.job_damage_signed(mechanic_job_id)
    AND EXISTS (SELECT 1 FROM mechanic_jobs mj WHERE mj.id = mechanic_job_id AND mj.mechanic_user_id = auth.uid())
    AND (media_id IS NULL OR EXISTS (SELECT 1 FROM mechanic_job_media m WHERE m.id = media_id AND m.mechanic_job_id = job_damage_marks.mechanic_job_id)));
CREATE POLICY "Mechanic edits damage marks before sign-off" ON public.job_damage_marks
  FOR UPDATE USING (mechanic_user_id = auth.uid() AND NOT public.job_damage_signed(mechanic_job_id))
  WITH CHECK (
    mechanic_user_id = auth.uid() AND NOT public.job_damage_signed(mechanic_job_id)
    AND (media_id IS NULL OR EXISTS (SELECT 1 FROM mechanic_job_media m WHERE m.id = media_id AND m.mechanic_job_id = job_damage_marks.mechanic_job_id)));
CREATE POLICY "Mechanic removes damage marks before sign-off" ON public.job_damage_marks
  FOR DELETE USING (mechanic_user_id = auth.uid() AND NOT public.job_damage_signed(mechanic_job_id));
REVOKE UPDATE ON public.job_damage_marks FROM authenticated, anon;
GRANT UPDATE (damage_type, note, media_id) ON public.job_damage_marks TO authenticated;

-- 3. A photo file on the record can't be deleted from storage either (the row is already
-- protected by the foreign key; the app deletes the row before the file).
DROP POLICY IF EXISTS "Mechanic can delete own job media" ON storage.objects;
CREATE POLICY "Mechanic can delete own job media" ON storage.objects
  FOR DELETE USING (
    bucket_id = 'mechanic-job-media'
    AND (storage.foldername(name))[1] = (auth.uid())::text
    AND NOT EXISTS (
      SELECT 1 FROM public.mechanic_job_media m JOIN public.job_damage_marks d ON d.media_id = m.id
       WHERE m.storage_path = storage.objects.name));
-- ...and the row can't be repointed at another file to get around that. The app never updates
-- media rows; caption stays editable in case it ever does.
REVOKE UPDATE ON public.mechanic_job_media FROM authenticated, anon;
GRANT UPDATE (caption) ON public.mechanic_job_media TO authenticated;

-- 4. Customer sign-off. The owner signs in the app (typed name required); the mechanic records
-- how the customer confirmed (typed name required in person, optional by phone or text).
CREATE OR REPLACE FUNCTION public.sign_off_job_damage(p_job_id UUID, p_method TEXT DEFAULT 'in_app', p_signed_name TEXT DEFAULT NULL)
RETURNS VOID LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE
  v_job mechanic_jobs%ROWTYPE;
  v_is_mechanic BOOLEAN;
  v_method TEXT;
  v_name TEXT := NULLIF(left(trim(coalesce(p_signed_name, '')), 100), '');
  v_count INT;
BEGIN
  SELECT * INTO v_job FROM mechanic_jobs WHERE id = p_job_id;
  IF NOT FOUND THEN RAISE EXCEPTION 'Job not found'; END IF;
  v_is_mechanic := v_job.mechanic_user_id = auth.uid();
  IF NOT v_is_mechanic AND NOT EXISTS (SELECT 1 FROM vehicles v WHERE v.id = v_job.vehicle_id AND v.owner_id = auth.uid()) THEN
    RAISE EXCEPTION 'Job not found';
  END IF;

  v_method := CASE WHEN v_is_mechanic THEN p_method ELSE 'in_app' END;
  IF v_method NOT IN ('in_person', 'phone', 'text', 'in_app') THEN RAISE EXCEPTION 'Unknown sign-off method'; END IF;
  IF v_method IN ('in_person', 'in_app') AND (v_name IS NULL OR length(v_name) < 2) THEN
    RAISE EXCEPTION 'Type the customer''s full name';
  END IF;

  SELECT count(*) INTO v_count FROM job_damage_marks WHERE mechanic_job_id = p_job_id;
  IF v_count = 0 AND NOT EXISTS (SELECT 1 FROM job_damage_checkins WHERE mechanic_job_id = p_job_id AND no_damage) THEN
    RAISE EXCEPTION 'Mark the damage on the diagram, or tap No damage found, first';
  END IF;

  INSERT INTO job_damage_checkins (mechanic_job_id, mechanic_user_id, no_damage, signed_at, signed_by, signed_name, sign_method, mark_count)
  VALUES (p_job_id, v_job.mechanic_user_id, v_count = 0, NOW(), auth.uid(), v_name, v_method, v_count)
  ON CONFLICT (mechanic_job_id) DO UPDATE
     SET no_damage = EXCLUDED.no_damage, signed_at = EXCLUDED.signed_at, signed_by = EXCLUDED.signed_by,
         signed_name = EXCLUDED.signed_name, sign_method = EXCLUDED.sign_method, mark_count = EXCLUDED.mark_count
   WHERE job_damage_checkins.signed_at IS NULL;
  IF NOT FOUND THEN RAISE EXCEPTION 'This damage record is already signed'; END IF;
END; $$;
REVOKE ALL ON FUNCTION public.sign_off_job_damage(UUID, TEXT, TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.sign_off_job_damage(UUID, TEXT, TEXT) TO authenticated;
