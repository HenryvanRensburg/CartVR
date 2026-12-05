-- CartVR v3.2.0: Vehicle service invoice fields on Logbook
ALTER TABLE public.logbook_entries
  ADD COLUMN IF NOT EXISTS service_mileage_km integer,
  ADD COLUMN IF NOT EXISTS service_cost numeric(12,2),
  ADD COLUMN IF NOT EXISTS service_provider text,
  ADD COLUMN IF NOT EXISTS invoice_number text,
  ADD COLUMN IF NOT EXISTS next_service_km integer;

NOTIFY pgrst, 'reload schema';
