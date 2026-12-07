-- Labor and parts lines other shops used on the same make/model (±3 years), for suggestions in the
-- Add a line sheet. Names and shop counts only: prices stay private to each mechanic.
CREATE OR REPLACE FUNCTION public.vehicle_common_lines(p_make TEXT, p_model TEXT, p_year INT)
RETURNS TABLE (kind TEXT, description TEXT, shop_count INT)
LANGUAGE sql STABLE SECURITY DEFINER SET search_path = public AS $$
  SELECT li.kind,
         min(trim(li.description)),
         count(DISTINCT li.mechanic_user_id)::int
    FROM mechanic_job_line_items li
    JOIN mechanic_jobs mj ON mj.id = li.mechanic_job_id
   WHERE EXISTS (SELECT 1 FROM mechanic_profiles me
                  WHERE me.user_id = auth.uid() AND me.verification_status = 'verified')
     AND li.kind IN ('labor', 'part')
     AND mj.status = 'completed'
     AND lower(mj.vehicle_make)  = lower(p_make)
     AND lower(mj.vehicle_model) = lower(p_model)
     AND mj.vehicle_year BETWEEN p_year - 3 AND p_year + 3
   GROUP BY li.kind, lower(trim(li.description))
  -- 2+ shops: a name one shop typed (maybe with a customer detail in it) never reaches another shop
  HAVING count(DISTINCT li.mechanic_user_id) >= 2
   ORDER BY 3 DESC, 2
   LIMIT 60;
$$;

REVOKE ALL ON FUNCTION public.vehicle_common_lines(TEXT, TEXT, INT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.vehicle_common_lines(TEXT, TEXT, INT) TO authenticated;
