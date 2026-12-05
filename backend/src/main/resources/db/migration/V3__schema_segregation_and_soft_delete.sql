-- ============================================================================
-- SpeakIt V3: Domain Schema Segregation & Bitemporal Soft-Delete Enforcement
-- ============================================================================
-- 1. Creates domain-segregated PostgreSQL schemas:
--      speakit_user, speakit_tts, speakit_stt, speakit_acc, speakit_common
-- 2. Moves all 13 tables & 12 sequences from public into target schemas and
--    standardizes all table names with the t_ prefix.
-- 3. Adds bitemporal validity columns (effective_start_date, effective_end_date)
--    across all 13 tables without editing V1/V2.
-- ============================================================================

CREATE SCHEMA IF NOT EXISTS speakit_user;
CREATE SCHEMA IF NOT EXISTS speakit_tts;
CREATE SCHEMA IF NOT EXISTS speakit_stt;
CREATE SCHEMA IF NOT EXISTS speakit_acc;
CREATE SCHEMA IF NOT EXISTS speakit_common;

-- ─────────────────────────────────────────────────────────────────────────────
-- Move sequences into domain schemas (preserve identity & increment config)
-- ─────────────────────────────────────────────────────────────────────────────
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'public' AND c.relname = 'users_seq') THEN
        ALTER SEQUENCE public.users_seq SET SCHEMA speakit_user;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'public' AND c.relname = 'user_avatar_history_seq') THEN
        ALTER SEQUENCE public.user_avatar_history_seq SET SCHEMA speakit_user;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'public' AND c.relname = 'otp_verifications_seq') THEN
        ALTER SEQUENCE public.otp_verifications_seq SET SCHEMA speakit_user;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'public' AND c.relname = 'pending_registrations_seq') THEN
        ALTER SEQUENCE public.pending_registrations_seq SET SCHEMA speakit_user;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'public' AND c.relname = 'tts_history_seq') THEN
        ALTER SEQUENCE public.tts_history_seq SET SCHEMA speakit_tts;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'public' AND c.relname = 'stt_seq') THEN
        ALTER SEQUENCE public.stt_seq SET SCHEMA speakit_stt;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'public' AND c.relname = 'live_session_turn_seq') THEN
        ALTER SEQUENCE public.live_session_turn_seq SET SCHEMA speakit_stt;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'public' AND c.relname = 'subscriptions_seq') THEN
        ALTER SEQUENCE public.subscriptions_seq SET SCHEMA speakit_acc;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'public' AND c.relname = 'payments_seq') THEN
        ALTER SEQUENCE public.payments_seq SET SCHEMA speakit_acc;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'public' AND c.relname = 'webhook_events_seq') THEN
        ALTER SEQUENCE public.webhook_events_seq SET SCHEMA speakit_acc;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'public' AND c.relname = 'contact_seq') THEN
        ALTER SEQUENCE public.contact_seq SET SCHEMA speakit_common;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = 'public' AND c.relname = 'log_backup_audit_seq') THEN
        ALTER SEQUENCE public.log_backup_audit_seq SET SCHEMA speakit_common;
    END IF;
END $$;

-- ─────────────────────────────────────────────────────────────────────────────
-- Move tables into domain schemas and rename with t_ prefix
-- ─────────────────────────────────────────────────────────────────────────────
DO $$
BEGIN
    -- speakit_user
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'users') THEN
        ALTER TABLE public.users SET SCHEMA speakit_user;
        ALTER TABLE speakit_user.users RENAME TO t_users;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'user_avatar_history') THEN
        ALTER TABLE public.user_avatar_history SET SCHEMA speakit_user;
        ALTER TABLE speakit_user.user_avatar_history RENAME TO t_user_avatar_history;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'otp_verifications') THEN
        ALTER TABLE public.otp_verifications SET SCHEMA speakit_user;
        ALTER TABLE speakit_user.otp_verifications RENAME TO t_otp_verifications;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'pending_registrations') THEN
        ALTER TABLE public.pending_registrations SET SCHEMA speakit_user;
        ALTER TABLE speakit_user.pending_registrations RENAME TO t_pending_registrations;
    END IF;

    -- speakit_tts
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'tts_history') THEN
        ALTER TABLE public.tts_history SET SCHEMA speakit_tts;
        ALTER TABLE speakit_tts.tts_history RENAME TO t_tts_history;
    END IF;

    -- speakit_stt
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'speech_to_text_requests') THEN
        ALTER TABLE public.speech_to_text_requests SET SCHEMA speakit_stt;
        ALTER TABLE speakit_stt.speech_to_text_requests RENAME TO t_speech_to_text_requests;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'live_session_turns') THEN
        ALTER TABLE public.live_session_turns SET SCHEMA speakit_stt;
        ALTER TABLE speakit_stt.live_session_turns RENAME TO t_live_session_turns;
    END IF;

    -- speakit_acc
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'subscriptions') THEN
        ALTER TABLE public.subscriptions SET SCHEMA speakit_acc;
        ALTER TABLE speakit_acc.subscriptions RENAME TO t_subscriptions;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'payments') THEN
        ALTER TABLE public.payments SET SCHEMA speakit_acc;
        ALTER TABLE speakit_acc.payments RENAME TO t_payments;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'webhook_events') THEN
        ALTER TABLE public.webhook_events SET SCHEMA speakit_acc;
        ALTER TABLE speakit_acc.webhook_events RENAME TO t_webhook_events;
    END IF;

    -- speakit_common
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'system_parameters') THEN
        ALTER TABLE public.system_parameters SET SCHEMA speakit_common;
        ALTER TABLE speakit_common.system_parameters RENAME TO t_system_parameters;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'contact_submissions') THEN
        ALTER TABLE public.contact_submissions SET SCHEMA speakit_common;
        ALTER TABLE speakit_common.contact_submissions RENAME TO t_contact_submissions;
    END IF;
    IF EXISTS (SELECT 1 FROM information_schema.tables WHERE table_schema = 'public' AND table_name = 'log_backup_audits') THEN
        ALTER TABLE public.log_backup_audits SET SCHEMA speakit_common;
        ALTER TABLE speakit_common.log_backup_audits RENAME TO t_log_backup_audits;
    END IF;
END $$;

-- ─────────────────────────────────────────────────────────────────────────────
-- Add bitemporal soft-delete columns (effective_start_date, effective_end_date)
-- ─────────────────────────────────────────────────────────────────────────────

-- 1. speakit_user.t_users
ALTER TABLE speakit_user.t_users
    ADD COLUMN IF NOT EXISTS effective_start_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS effective_end_date   TIMESTAMPTZ;
UPDATE speakit_user.t_users
    SET effective_start_date = COALESCE(created_at, CURRENT_TIMESTAMP)
    WHERE effective_start_date IS NULL;
ALTER TABLE speakit_user.t_users
    ALTER COLUMN effective_start_date SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN effective_start_date SET NOT NULL;

-- 2. speakit_user.t_user_avatar_history
ALTER TABLE speakit_user.t_user_avatar_history
    ADD COLUMN IF NOT EXISTS effective_start_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS effective_end_date   TIMESTAMPTZ;
UPDATE speakit_user.t_user_avatar_history
    SET effective_start_date = COALESCE(created_at, CURRENT_TIMESTAMP)
    WHERE effective_start_date IS NULL;
ALTER TABLE speakit_user.t_user_avatar_history
    ALTER COLUMN effective_start_date SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN effective_start_date SET NOT NULL;

-- 3. speakit_user.t_otp_verifications
ALTER TABLE speakit_user.t_otp_verifications
    ADD COLUMN IF NOT EXISTS effective_start_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS effective_end_date   TIMESTAMPTZ;
UPDATE speakit_user.t_otp_verifications
    SET effective_start_date = COALESCE(created_at, CURRENT_TIMESTAMP)
    WHERE effective_start_date IS NULL;
ALTER TABLE speakit_user.t_otp_verifications
    ALTER COLUMN effective_start_date SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN effective_start_date SET NOT NULL;

-- 4. speakit_user.t_pending_registrations
ALTER TABLE speakit_user.t_pending_registrations
    ADD COLUMN IF NOT EXISTS effective_start_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS effective_end_date   TIMESTAMPTZ;
UPDATE speakit_user.t_pending_registrations
    SET effective_start_date = COALESCE(created_at, CURRENT_TIMESTAMP)
    WHERE effective_start_date IS NULL;
ALTER TABLE speakit_user.t_pending_registrations
    ALTER COLUMN effective_start_date SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN effective_start_date SET NOT NULL;

-- 5. speakit_tts.t_tts_history
ALTER TABLE speakit_tts.t_tts_history
    ADD COLUMN IF NOT EXISTS effective_start_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS effective_end_date   TIMESTAMPTZ;
UPDATE speakit_tts.t_tts_history
    SET effective_start_date = COALESCE(created_at, CURRENT_TIMESTAMP)
    WHERE effective_start_date IS NULL;
ALTER TABLE speakit_tts.t_tts_history
    ALTER COLUMN effective_start_date SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN effective_start_date SET NOT NULL;

-- 6. speakit_stt.t_speech_to_text_requests
ALTER TABLE speakit_stt.t_speech_to_text_requests
    ADD COLUMN IF NOT EXISTS effective_start_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS effective_end_date   TIMESTAMPTZ;
UPDATE speakit_stt.t_speech_to_text_requests
    SET effective_start_date = COALESCE(created_at, CURRENT_TIMESTAMP)
    WHERE effective_start_date IS NULL;
ALTER TABLE speakit_stt.t_speech_to_text_requests
    ALTER COLUMN effective_start_date SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN effective_start_date SET NOT NULL;

-- 7. speakit_stt.t_live_session_turns
ALTER TABLE speakit_stt.t_live_session_turns
    ADD COLUMN IF NOT EXISTS effective_start_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS effective_end_date   TIMESTAMPTZ;
UPDATE speakit_stt.t_live_session_turns
    SET effective_start_date = COALESCE(created_at, CURRENT_TIMESTAMP)
    WHERE effective_start_date IS NULL;
ALTER TABLE speakit_stt.t_live_session_turns
    ALTER COLUMN effective_start_date SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN effective_start_date SET NOT NULL;

-- 8. speakit_acc.t_subscriptions
ALTER TABLE speakit_acc.t_subscriptions
    ADD COLUMN IF NOT EXISTS effective_start_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS effective_end_date   TIMESTAMPTZ;
UPDATE speakit_acc.t_subscriptions
    SET effective_start_date = COALESCE(created_at, CURRENT_TIMESTAMP)
    WHERE effective_start_date IS NULL;
ALTER TABLE speakit_acc.t_subscriptions
    ALTER COLUMN effective_start_date SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN effective_start_date SET NOT NULL;

-- 9. speakit_acc.t_payments
ALTER TABLE speakit_acc.t_payments
    ADD COLUMN IF NOT EXISTS effective_start_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS effective_end_date   TIMESTAMPTZ;
UPDATE speakit_acc.t_payments
    SET effective_start_date = COALESCE(created_at, CURRENT_TIMESTAMP)
    WHERE effective_start_date IS NULL;
ALTER TABLE speakit_acc.t_payments
    ALTER COLUMN effective_start_date SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN effective_start_date SET NOT NULL;

-- 10. speakit_acc.t_webhook_events
ALTER TABLE speakit_acc.t_webhook_events
    ADD COLUMN IF NOT EXISTS effective_start_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS effective_end_date   TIMESTAMPTZ;
UPDATE speakit_acc.t_webhook_events
    SET effective_start_date = COALESCE(created_at, CURRENT_TIMESTAMP)
    WHERE effective_start_date IS NULL;
ALTER TABLE speakit_acc.t_webhook_events
    ALTER COLUMN effective_start_date SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN effective_start_date SET NOT NULL;

-- 11. speakit_common.t_system_parameters (uses updated_at since it has no created_at column)
ALTER TABLE speakit_common.t_system_parameters
    ADD COLUMN IF NOT EXISTS effective_start_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS effective_end_date   TIMESTAMPTZ;
UPDATE speakit_common.t_system_parameters
    SET effective_start_date = COALESCE(updated_at, CURRENT_TIMESTAMP)
    WHERE effective_start_date IS NULL;
ALTER TABLE speakit_common.t_system_parameters
    ALTER COLUMN effective_start_date SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN effective_start_date SET NOT NULL;

-- 12. speakit_common.t_contact_submissions
ALTER TABLE speakit_common.t_contact_submissions
    ADD COLUMN IF NOT EXISTS effective_start_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS effective_end_date   TIMESTAMPTZ;
UPDATE speakit_common.t_contact_submissions
    SET effective_start_date = COALESCE(created_at, CURRENT_TIMESTAMP)
    WHERE effective_start_date IS NULL;
ALTER TABLE speakit_common.t_contact_submissions
    ALTER COLUMN effective_start_date SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN effective_start_date SET NOT NULL;

-- 13. speakit_common.t_log_backup_audits
ALTER TABLE speakit_common.t_log_backup_audits
    ADD COLUMN IF NOT EXISTS effective_start_date TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS effective_end_date   TIMESTAMPTZ;
UPDATE speakit_common.t_log_backup_audits
    SET effective_start_date = COALESCE(created_at, CURRENT_TIMESTAMP)
    WHERE effective_start_date IS NULL;
ALTER TABLE speakit_common.t_log_backup_audits
    ALTER COLUMN effective_start_date SET DEFAULT CURRENT_TIMESTAMP,
    ALTER COLUMN effective_start_date SET NOT NULL;

-- ─────────────────────────────────────────────────────────────────────────────
-- Soft-delete aware indexes & active row partial indexes
-- ─────────────────────────────────────────────────────────────────────────────
DROP INDEX IF EXISTS speakit_stt.idx_stt_user_session_id;
CREATE UNIQUE INDEX IF NOT EXISTS idx_stt_user_session_id
    ON speakit_stt.t_speech_to_text_requests (user_id, session_id)
    WHERE session_id IS NOT NULL AND effective_end_date IS NULL;

CREATE INDEX IF NOT EXISTS idx_tts_history_active_user
    ON speakit_tts.t_tts_history (user_id, created_at DESC)
    WHERE effective_end_date IS NULL;

CREATE INDEX IF NOT EXISTS idx_stt_requests_active_user
    ON speakit_stt.t_speech_to_text_requests (user_id, created_at DESC)
    WHERE effective_end_date IS NULL;

CREATE INDEX IF NOT EXISTS idx_live_turns_active_request
    ON speakit_stt.t_live_session_turns (request_id, turn_index)
    WHERE effective_end_date IS NULL;

CREATE INDEX IF NOT EXISTS idx_otp_active_email_purpose
    ON speakit_user.t_otp_verifications (email, purpose, created_at DESC)
    WHERE effective_end_date IS NULL;

CREATE INDEX IF NOT EXISTS idx_pending_reg_active_status
    ON speakit_user.t_pending_registrations (status, updated_at)
    WHERE effective_end_date IS NULL;
