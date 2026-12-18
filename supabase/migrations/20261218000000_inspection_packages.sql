-- Bryan's Dec 18 2026 ask: sellable inspection packages (Mechanic Pro). A mechanic defines packages
-- (name, price, checklist); running one on a job copies the checklist into rows marked
-- green/yellow/red, with a note and photo on yellow/red. The customer sees it on the invoice page.

CREATE OR REPLACE FUNCTION public.is_mechanic_pro(p_user UUID)
RETURNS BOOLEAN LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT coalesce((SELECT is_mechanic_pro FROM profiles WHERE user_id = p_user), false);
$$;
REVOKE ALL ON FUNCTION public.is_mechanic_pro(UUID) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.is_mechanic_pro(UUID) TO authenticated;

-- 1. Packages. checklist = [{"section": "Brakes", "label": "Front pads"}, ...]
CREATE TABLE IF NOT EXISTS public.inspection_packages (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  mechanic_user_id UUID NOT NULL DEFAULT auth.uid() REFERENCES auth.users(id) ON DELETE CASCADE,
  name TEXT NOT NULL CHECK (length(trim(name)) BETWEEN 1 AND 80),
  price NUMERIC(10, 2) NOT NULL CHECK (price >= 0 AND price < 100000),
  checklist JSONB NOT NULL DEFAULT '[]'::jsonb
    CHECK (jsonb_typeof(checklist) = 'array' AND jsonb_array_length(checklist) BETWEEN 1 AND 300),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS inspection_packages_mechanic_idx ON public.inspection_packages (mechanic_user_id);
ALTER TABLE public.inspection_packages ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Mechanic reads own packages" ON public.inspection_packages
  FOR SELECT USING (mechanic_user_id = auth.uid());
CREATE POLICY "Pro mechanic adds packages" ON public.inspection_packages
  FOR INSERT WITH CHECK (mechanic_user_id = auth.uid() AND public.is_mechanic_pro(auth.uid()));
CREATE POLICY "Pro mechanic edits own packages" ON public.inspection_packages
  FOR UPDATE USING (mechanic_user_id = auth.uid())
  WITH CHECK (mechanic_user_id = auth.uid() AND public.is_mechanic_pro(auth.uid()));
CREATE POLICY "Mechanic deletes own packages" ON public.inspection_packages
  FOR DELETE USING (mechanic_user_id = auth.uid());

-- 2. One inspection per job. Name and price are copied so editing the package later
-- doesn't rewrite a report the customer already has.
CREATE TABLE IF NOT EXISTS public.job_inspections (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  mechanic_job_id UUID NOT NULL UNIQUE REFERENCES public.mechanic_jobs(id) ON DELETE CASCADE,
  mechanic_user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
  package_name TEXT NOT NULL,
  price NUMERIC(10, 2) NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  completed_at TIMESTAMPTZ
);
ALTER TABLE public.job_inspections ENABLE ROW LEVEL SECURITY;
-- Inserts go through start_job_inspection() so the fee line and the items come with it.
CREATE POLICY "Mechanic reads own inspections" ON public.job_inspections
  FOR SELECT USING (mechanic_user_id = auth.uid());
CREATE POLICY "Mechanic completes own inspections" ON public.job_inspections
  FOR UPDATE USING (mechanic_user_id = auth.uid()) WITH CHECK (mechanic_user_id = auth.uid());
CREATE POLICY "Mechanic removes own inspections" ON public.job_inspections
  FOR DELETE USING (mechanic_user_id = auth.uid());
CREATE POLICY "Owner reads inspections for their vehicles" ON public.job_inspections
  FOR SELECT USING (EXISTS (
    SELECT 1 FROM mechanic_jobs mj JOIN vehicles v ON v.id = mj.vehicle_id
     WHERE mj.id = job_inspections.mechanic_job_id AND v.owner_id = auth.uid()));
-- only completed_at changes after the start
REVOKE UPDATE ON public.job_inspections FROM authenticated, anon;
GRANT UPDATE (completed_at) ON public.job_inspections TO authenticated;

-- 3. Checklist rows.
ALTER TABLE public.mechanic_job_media DROP CONSTRAINT IF EXISTS mechanic_job_media_category_check;
ALTER TABLE public.mechanic_job_media ADD CONSTRAINT mechanic_job_media_category_check
  CHECK (category IN ('general', 'pre_existing', 'pre_scan', 'post_scan', 'inspection'));

CREATE TABLE IF NOT EXISTS public.job_inspection_items (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  inspection_id UUID NOT NULL REFERENCES public.job_inspections(id) ON DELETE CASCADE,
  position INT NOT NULL,
  section TEXT NOT NULL DEFAULT '',
  label TEXT NOT NULL,
  status TEXT CHECK (status IN ('green', 'yellow', 'red')),
  note TEXT CHECK (length(note) <= 1000),
  media_id UUID REFERENCES public.mechanic_job_media(id) ON DELETE SET NULL,
  -- notes and photos are for things that need attention
  CHECK (status IN ('yellow', 'red') OR (note IS NULL AND media_id IS NULL))
);
CREATE INDEX IF NOT EXISTS job_inspection_items_inspection_idx ON public.job_inspection_items (inspection_id, position);
ALTER TABLE public.job_inspection_items ENABLE ROW LEVEL SECURITY;

CREATE POLICY "Mechanic reads own inspection items" ON public.job_inspection_items
  FOR SELECT USING (EXISTS (
    SELECT 1 FROM job_inspections i WHERE i.id = inspection_id AND i.mechanic_user_id = auth.uid()));
-- the photo must be one of this job's own files, so another customer's photo can't land here
CREATE POLICY "Pro mechanic marks own inspection items" ON public.job_inspection_items
  FOR UPDATE USING (EXISTS (
    SELECT 1 FROM job_inspections i WHERE i.id = inspection_id AND i.mechanic_user_id = auth.uid()))
  WITH CHECK (public.is_mechanic_pro(auth.uid()) AND EXISTS (
    SELECT 1 FROM job_inspections i WHERE i.id = inspection_id AND i.mechanic_user_id = auth.uid()
       AND (media_id IS NULL OR EXISTS (
         SELECT 1 FROM mechanic_job_media m WHERE m.id = media_id AND m.mechanic_job_id = i.mechanic_job_id))));
CREATE POLICY "Owner reads inspection items for their vehicles" ON public.job_inspection_items
  FOR SELECT USING (EXISTS (
    SELECT 1 FROM job_inspections i JOIN mechanic_jobs mj ON mj.id = i.mechanic_job_id
      JOIN vehicles v ON v.id = mj.vehicle_id
     WHERE i.id = job_inspection_items.inspection_id AND v.owner_id = auth.uid()));
REVOKE UPDATE ON public.job_inspection_items FROM authenticated, anon;
GRANT UPDATE (status, note, media_id) ON public.job_inspection_items TO authenticated;

-- 4. Start: inspection + its checklist + a fee line on the invoice, all or nothing.
CREATE OR REPLACE FUNCTION public.start_job_inspection(p_job_id UUID, p_package_id UUID)
RETURNS UUID LANGUAGE plpgsql SECURITY DEFINER SET search_path = public AS $$
DECLARE
  v_pkg inspection_packages%ROWTYPE;
  v_id UUID;
BEGIN
  IF NOT is_mechanic_pro(auth.uid()) THEN RAISE EXCEPTION 'Inspections are part of Mechanic Pro'; END IF;
  IF NOT EXISTS (SELECT 1 FROM mechanic_jobs WHERE id = p_job_id AND mechanic_user_id = auth.uid()) THEN
    RAISE EXCEPTION 'Job not found';
  END IF;
  SELECT * INTO v_pkg FROM inspection_packages WHERE id = p_package_id AND mechanic_user_id = auth.uid();
  IF NOT FOUND THEN RAISE EXCEPTION 'Package not found'; END IF;
  IF EXISTS (SELECT 1 FROM job_inspections WHERE mechanic_job_id = p_job_id) THEN
    RAISE EXCEPTION 'This job already has an inspection';
  END IF;

  INSERT INTO job_inspections (mechanic_job_id, mechanic_user_id, package_name, price)
  VALUES (p_job_id, auth.uid(), v_pkg.name, v_pkg.price)
  RETURNING id INTO v_id;

  INSERT INTO job_inspection_items (inspection_id, position, section, label)
  SELECT v_id, e.ord, left(coalesce(trim(e.item->>'section'), ''), 80), left(trim(e.item->>'label'), 200)
    FROM jsonb_array_elements(v_pkg.checklist) WITH ORDINALITY AS e(item, ord)
   WHERE length(trim(coalesce(e.item->>'label', ''))) > 0;

  INSERT INTO mechanic_job_line_items (mechanic_job_id, mechanic_user_id, kind, description, quantity, unit_price)
  VALUES (p_job_id, auth.uid(), 'fee', v_pkg.name, 1, v_pkg.price);
  RETURN v_id;
END; $$;
REVOKE ALL ON FUNCTION public.start_job_inspection(UUID, UUID) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.start_job_inspection(UUID, UUID) TO authenticated;
