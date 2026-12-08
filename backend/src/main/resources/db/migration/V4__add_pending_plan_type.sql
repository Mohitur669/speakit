ALTER TABLE speakit_user.t_users
    ADD COLUMN IF NOT EXISTS pending_plan_type VARCHAR(20);
