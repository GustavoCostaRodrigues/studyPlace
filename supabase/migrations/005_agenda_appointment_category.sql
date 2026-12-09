-- =============================================================================
-- StudyPlace — Migration 005: Adiciona categoria APPOINTMENT (Consulta) na Agenda
-- Execute este script no SQL Editor do painel do Supabase.
-- =============================================================================

alter table public.agenda_events
    drop constraint if exists agenda_events_category_check;

alter table public.agenda_events
    add constraint agenda_events_category_check
    check (category in ('EXAM', 'MEETING', 'ASSIGNMENT', 'REVIEW', 'APPOINTMENT', 'OTHER'));
