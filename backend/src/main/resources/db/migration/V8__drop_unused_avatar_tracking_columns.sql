ALTER TABLE speakit_user.t_users
    DROP COLUMN IF EXISTS avatar_change_count,
    DROP COLUMN IF EXISTS last_avatar_change_date;
