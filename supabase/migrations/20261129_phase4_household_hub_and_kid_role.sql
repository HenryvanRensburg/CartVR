-- CartVR Phase 4A: Household Hub (Reusable Checklists, Logbook + Photos, Pinboard) & Kid Role Support
-- Safe, idempotent migration for project dqbjxuuladymxlcedbvx

-- 1. Expand role constraints on household_members & family_invites to support 'kid'
ALTER TABLE public.household_members
    DROP CONSTRAINT IF EXISTS household_members_role_check;
ALTER TABLE public.household_members
    ADD CONSTRAINT household_members_role_check
    CHECK (role = ANY (ARRAY['admin'::text, 'member'::text, 'kid'::text]));

ALTER TABLE public.family_invites
    DROP CONSTRAINT IF EXISTS family_invites_role_check;
ALTER TABLE public.family_invites
    ADD CONSTRAINT family_invites_role_check
    CHECK (role = ANY (ARRAY['admin'::text, 'member'::text, 'kid'::text]));

-- 2. Helper function: is_household_adult(hid) checks role IN ('admin', 'member')
CREATE OR REPLACE FUNCTION public.is_household_adult(p_household_id uuid)
RETURNS boolean
LANGUAGE sql
STABLE
SECURITY DEFINER
SET search_path TO 'public'
AS $function$
    SELECT EXISTS (
        SELECT 1
        FROM public.household_members hm
        WHERE hm.household_id = p_household_id
          AND hm.user_id = auth.uid()
          AND hm.role IN ('admin', 'member')
    );
$function$;

-- 3. Tighten adult-only RLS on existing financial & loyalty tables
DROP POLICY IF EXISTS grocery_trips_select ON public.grocery_trips;
CREATE POLICY grocery_trips_select ON public.grocery_trips
    FOR SELECT USING (
        public.is_household_adult(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

DROP POLICY IF EXISTS grocery_trips_insert ON public.grocery_trips;
CREATE POLICY grocery_trips_insert ON public.grocery_trips
    FOR INSERT WITH CHECK (
        public.is_household_adult(household_id)
        AND owner_id = auth.uid()
    );

DROP POLICY IF EXISTS grocery_trips_update ON public.grocery_trips;
CREATE POLICY grocery_trips_update ON public.grocery_trips
    FOR UPDATE
    USING (
        public.is_household_adult(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    )
    WITH CHECK (
        public.is_household_adult(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

DROP POLICY IF EXISTS households_update_member ON public.households;
CREATE POLICY households_update_member ON public.households
    FOR UPDATE
    USING (public.is_household_adult(id))
    WITH CHECK (public.is_household_adult(id));

DROP POLICY IF EXISTS loyalty_cards_select ON public.loyalty_cards;
CREATE POLICY loyalty_cards_select ON public.loyalty_cards
    FOR SELECT USING (
        public.is_household_adult(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

DROP POLICY IF EXISTS loyalty_cards_insert ON public.loyalty_cards;
CREATE POLICY loyalty_cards_insert ON public.loyalty_cards
    FOR INSERT WITH CHECK (
        public.is_household_adult(household_id)
        AND owner_id = auth.uid()
    );

DROP POLICY IF EXISTS loyalty_cards_update ON public.loyalty_cards;
CREATE POLICY loyalty_cards_update ON public.loyalty_cards
    FOR UPDATE
    USING (
        public.is_household_adult(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    )
    WITH CHECK (
        public.is_household_adult(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

-- 4. Reusable Trip & Event Checklists
CREATE TABLE IF NOT EXISTS public.reusable_checklists (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    household_id uuid NOT NULL REFERENCES public.households(id),
    owner_id uuid NOT NULL REFERENCES auth.users(id),
    title text NOT NULL,
    category text NOT NULL DEFAULT 'Holiday & Travel',
    icon_key text NOT NULL DEFAULT 'luggage',
    notes text,
    is_shared boolean NOT NULL DEFAULT true,
    last_reset_at timestamptz,
    updated_by uuid REFERENCES auth.users(id),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz
);

CREATE INDEX IF NOT EXISTS idx_reusable_checklists_household_id
    ON public.reusable_checklists (household_id);

CREATE TABLE IF NOT EXISTS public.reusable_checklist_items (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    checklist_id uuid NOT NULL REFERENCES public.reusable_checklists(id),
    household_id uuid NOT NULL REFERENCES public.households(id),
    owner_id uuid NOT NULL REFERENCES auth.users(id),
    section_name text,
    title text NOT NULL,
    quantity text,
    is_checked boolean NOT NULL DEFAULT false,
    sort_order integer NOT NULL DEFAULT 0,
    is_shared boolean NOT NULL DEFAULT true,
    updated_by uuid REFERENCES auth.users(id),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz
);

CREATE INDEX IF NOT EXISTS idx_reusable_checklist_items_checklist_id
    ON public.reusable_checklist_items (checklist_id);

-- Cascade checklist is_shared changes to items
CREATE OR REPLACE FUNCTION public.cascade_checklist_privacy()
RETURNS trigger
LANGUAGE plpgsql
SECURITY DEFINER
SET search_path TO 'public'
AS $function$
BEGIN
    IF NEW.is_shared IS DISTINCT FROM OLD.is_shared THEN
        UPDATE public.reusable_checklist_items
        SET is_shared = NEW.is_shared,
            updated_at = now()
        WHERE checklist_id = NEW.id
          AND is_shared IS DISTINCT FROM NEW.is_shared;
    END IF;
    RETURN NEW;
END;
$function$;

DROP TRIGGER IF EXISTS trg_cascade_checklist_privacy ON public.reusable_checklists;
CREATE TRIGGER trg_cascade_checklist_privacy
    AFTER UPDATE OF is_shared ON public.reusable_checklists
    FOR EACH ROW
    EXECUTE FUNCTION public.cascade_checklist_privacy();

-- 5. Home, Car & Pet Logbook (Adult-only RLS)
CREATE TABLE IF NOT EXISTS public.logbook_entries (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    household_id uuid NOT NULL REFERENCES public.households(id),
    owner_id uuid NOT NULL REFERENCES auth.users(id),
    category text NOT NULL DEFAULT 'home',
    title text NOT NULL,
    subtitle text,
    reference_code text,
    contact_phone text,
    last_date date,
    next_due_date date,
    notes text,
    photo_path text,
    is_shared boolean NOT NULL DEFAULT true,
    updated_by uuid REFERENCES auth.users(id),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz
);

CREATE INDEX IF NOT EXISTS idx_logbook_entries_household_id
    ON public.logbook_entries (household_id);

-- 6. Shared Family Pinboard (Adult-only RLS)
CREATE TABLE IF NOT EXISTS public.pinboard_notes (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    household_id uuid NOT NULL REFERENCES public.households(id),
    owner_id uuid NOT NULL REFERENCES auth.users(id),
    category text NOT NULL DEFAULT 'General',
    title text NOT NULL,
    body text NOT NULL DEFAULT '',
    copy_value text,
    is_pinned boolean NOT NULL DEFAULT false,
    color_hex text NOT NULL DEFAULT '#0D9488',
    is_shared boolean NOT NULL DEFAULT true,
    updated_by uuid REFERENCES auth.users(id),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz
);

CREATE INDEX IF NOT EXISTS idx_pinboard_notes_household_id
    ON public.pinboard_notes (household_id);

-- 7. Enable RLS + Policies on new tables
ALTER TABLE public.reusable_checklists ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.reusable_checklist_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.logbook_entries ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.pinboard_notes ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS reusable_checklists_select ON public.reusable_checklists;
CREATE POLICY reusable_checklists_select ON public.reusable_checklists
    FOR SELECT USING (
        public.is_household_member(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );
DROP POLICY IF EXISTS reusable_checklists_insert ON public.reusable_checklists;
CREATE POLICY reusable_checklists_insert ON public.reusable_checklists
    FOR INSERT WITH CHECK (
        public.is_household_member(household_id)
        AND owner_id = auth.uid()
    );
DROP POLICY IF EXISTS reusable_checklists_update ON public.reusable_checklists;
CREATE POLICY reusable_checklists_update ON public.reusable_checklists
    FOR UPDATE
    USING (
        public.is_household_member(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    )
    WITH CHECK (
        public.is_household_member(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

DROP POLICY IF EXISTS reusable_checklist_items_select ON public.reusable_checklist_items;
CREATE POLICY reusable_checklist_items_select ON public.reusable_checklist_items
    FOR SELECT USING (
        public.is_household_member(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );
DROP POLICY IF EXISTS reusable_checklist_items_insert ON public.reusable_checklist_items;
CREATE POLICY reusable_checklist_items_insert ON public.reusable_checklist_items
    FOR INSERT WITH CHECK (
        public.is_household_member(household_id)
        AND owner_id = auth.uid()
    );
DROP POLICY IF EXISTS reusable_checklist_items_update ON public.reusable_checklist_items;
CREATE POLICY reusable_checklist_items_update ON public.reusable_checklist_items
    FOR UPDATE
    USING (
        public.is_household_member(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    )
    WITH CHECK (
        public.is_household_member(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

DROP POLICY IF EXISTS logbook_entries_select ON public.logbook_entries;
CREATE POLICY logbook_entries_select ON public.logbook_entries
    FOR SELECT USING (
        public.is_household_adult(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );
DROP POLICY IF EXISTS logbook_entries_insert ON public.logbook_entries;
CREATE POLICY logbook_entries_insert ON public.logbook_entries
    FOR INSERT WITH CHECK (
        public.is_household_adult(household_id)
        AND owner_id = auth.uid()
    );
DROP POLICY IF EXISTS logbook_entries_update ON public.logbook_entries;
CREATE POLICY logbook_entries_update ON public.logbook_entries
    FOR UPDATE
    USING (
        public.is_household_adult(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    )
    WITH CHECK (
        public.is_household_adult(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

DROP POLICY IF EXISTS pinboard_notes_select ON public.pinboard_notes;
CREATE POLICY pinboard_notes_select ON public.pinboard_notes
    FOR SELECT USING (
        public.is_household_adult(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );
DROP POLICY IF EXISTS pinboard_notes_insert ON public.pinboard_notes;
CREATE POLICY pinboard_notes_insert ON public.pinboard_notes
    FOR INSERT WITH CHECK (
        public.is_household_adult(household_id)
        AND owner_id = auth.uid()
    );
DROP POLICY IF EXISTS pinboard_notes_update ON public.pinboard_notes;
CREATE POLICY pinboard_notes_update ON public.pinboard_notes
    FOR UPDATE
    USING (
        public.is_household_adult(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    )
    WITH CHECK (
        public.is_household_adult(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

-- 8. Realtime publication for new tables
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_publication_tables WHERE pubname = 'supabase_realtime' AND tablename = 'reusable_checklists') THEN
        ALTER PUBLICATION supabase_realtime ADD TABLE public.reusable_checklists;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_publication_tables WHERE pubname = 'supabase_realtime' AND tablename = 'reusable_checklist_items') THEN
        ALTER PUBLICATION supabase_realtime ADD TABLE public.reusable_checklist_items;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_publication_tables WHERE pubname = 'supabase_realtime' AND tablename = 'logbook_entries') THEN
        ALTER PUBLICATION supabase_realtime ADD TABLE public.logbook_entries;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_publication_tables WHERE pubname = 'supabase_realtime' AND tablename = 'pinboard_notes') THEN
        ALTER PUBLICATION supabase_realtime ADD TABLE public.pinboard_notes;
    END IF;
END $$;

-- 9. Partial unique index on calendar_events (prepares Phase 4B Google Calendar Sync)
CREATE UNIQUE INDEX IF NOT EXISTS idx_calendar_events_external_unique
    ON public.calendar_events (owner_id, external_provider, external_calendar_id, external_event_id)
    WHERE external_event_id IS NOT NULL AND deleted_at IS NULL;

-- 10. Private Storage bucket & RLS for logbook-photos
INSERT INTO storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
VALUES ('logbook-photos', 'logbook-photos', false, 5242880, ARRAY['image/jpeg', 'image/png', 'image/webp'])
ON CONFLICT (id) DO NOTHING;

DROP POLICY IF EXISTS logbook_photos_select ON storage.objects;
CREATE POLICY logbook_photos_select ON storage.objects
    FOR SELECT USING (
        bucket_id = 'logbook-photos'
        AND public.is_household_adult((storage.foldername(name))[1]::uuid)
        AND (
            (storage.foldername(name))[2] = auth.uid()::text
            OR EXISTS (
                SELECT 1
                FROM public.logbook_entries le
                WHERE le.photo_path = name
                  AND le.is_shared = true
                  AND le.deleted_at IS NULL
                  AND public.is_household_adult(le.household_id)
            )
        )
    );

DROP POLICY IF EXISTS logbook_photos_insert ON storage.objects;
CREATE POLICY logbook_photos_insert ON storage.objects
    FOR INSERT WITH CHECK (
        bucket_id = 'logbook-photos'
        AND public.is_household_adult((storage.foldername(name))[1]::uuid)
        AND (
            (storage.foldername(name))[2] = auth.uid()::text
            OR EXISTS (
                SELECT 1
                FROM public.logbook_entries le
                WHERE le.photo_path = name
                  AND le.is_shared = true
                  AND le.deleted_at IS NULL
                  AND public.is_household_adult(le.household_id)
            )
        )
    );

DROP POLICY IF EXISTS logbook_photos_update ON storage.objects;
CREATE POLICY logbook_photos_update ON storage.objects
    FOR UPDATE
    USING (
        bucket_id = 'logbook-photos'
        AND public.is_household_adult((storage.foldername(name))[1]::uuid)
        AND (
            (storage.foldername(name))[2] = auth.uid()::text
            OR EXISTS (
                SELECT 1
                FROM public.logbook_entries le
                WHERE le.photo_path = name
                  AND le.is_shared = true
                  AND le.deleted_at IS NULL
                  AND public.is_household_adult(le.household_id)
            )
        )
    )
    WITH CHECK (
        bucket_id = 'logbook-photos'
        AND public.is_household_adult((storage.foldername(name))[1]::uuid)
    );

DROP POLICY IF EXISTS logbook_photos_delete ON storage.objects;
CREATE POLICY logbook_photos_delete ON storage.objects
    FOR DELETE USING (
        bucket_id = 'logbook-photos'
        AND public.is_household_adult((storage.foldername(name))[1]::uuid)
        AND (
            (storage.foldername(name))[2] = auth.uid()::text
            OR EXISTS (
                SELECT 1
                FROM public.logbook_entries le
                WHERE le.photo_path = name
                  AND le.is_shared = true
                  AND le.deleted_at IS NULL
                  AND public.is_household_adult(le.household_id)
            )
        )
    );
