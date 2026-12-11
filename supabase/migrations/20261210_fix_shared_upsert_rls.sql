-- CartVR: Allow household members/adults to UPSERT shared rows created by another family member.
-- PostgreSQL evaluates INSERT policies before ON CONFLICT DO UPDATE; private rows (is_shared = false)
-- still strictly require owner_id = auth.uid(), and kid accounts remain blocked from adult-only tables.

-- 1. Household-member tables (is_household_member)
DROP POLICY IF EXISTS reusable_checklist_items_insert ON public.reusable_checklist_items;
CREATE POLICY reusable_checklist_items_insert ON public.reusable_checklist_items
    FOR INSERT WITH CHECK (
        public.is_household_member(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

DROP POLICY IF EXISTS reusable_checklists_insert ON public.reusable_checklists;
CREATE POLICY reusable_checklists_insert ON public.reusable_checklists
    FOR INSERT WITH CHECK (
        public.is_household_member(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

DROP POLICY IF EXISTS recipes_insert ON public.recipes;
CREATE POLICY recipes_insert ON public.recipes
    FOR INSERT WITH CHECK (
        public.is_household_member(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

DROP POLICY IF EXISTS recipe_ingredients_insert ON public.recipe_ingredients;
CREATE POLICY recipe_ingredients_insert ON public.recipe_ingredients
    FOR INSERT WITH CHECK (
        public.is_household_member(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

DROP POLICY IF EXISTS meal_plan_entries_insert ON public.meal_plan_entries;
CREATE POLICY meal_plan_entries_insert ON public.meal_plan_entries
    FOR INSERT WITH CHECK (
        public.is_household_member(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

DROP POLICY IF EXISTS pantry_items_insert ON public.pantry_items;
CREATE POLICY pantry_items_insert ON public.pantry_items
    FOR INSERT WITH CHECK (
        public.is_household_member(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

-- 2. Adult-only tables (is_household_adult)
DROP POLICY IF EXISTS grocery_trips_insert ON public.grocery_trips;
CREATE POLICY grocery_trips_insert ON public.grocery_trips
    FOR INSERT WITH CHECK (
        public.is_household_adult(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

DROP POLICY IF EXISTS loyalty_cards_insert ON public.loyalty_cards;
CREATE POLICY loyalty_cards_insert ON public.loyalty_cards
    FOR INSERT WITH CHECK (
        public.is_household_adult(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

DROP POLICY IF EXISTS logbook_entries_insert ON public.logbook_entries;
CREATE POLICY logbook_entries_insert ON public.logbook_entries
    FOR INSERT WITH CHECK (
        public.is_household_adult(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );

DROP POLICY IF EXISTS pinboard_notes_insert ON public.pinboard_notes;
CREATE POLICY pinboard_notes_insert ON public.pinboard_notes
    FOR INSERT WITH CHECK (
        public.is_household_adult(household_id)
        AND (is_shared = true OR owner_id = auth.uid())
    );
