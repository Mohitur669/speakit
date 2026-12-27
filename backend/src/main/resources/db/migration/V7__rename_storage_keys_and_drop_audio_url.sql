DO $$
BEGIN
    -- 1. speakit_user.t_users: avatar_url / avatar_url_key -> avatar_storage_key
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'speakit_user' AND table_name = 't_users' AND column_name = 'avatar_url'
    ) THEN
        ALTER TABLE speakit_user.t_users RENAME COLUMN avatar_url TO avatar_storage_key;
    ELSIF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'speakit_user' AND table_name = 't_users' AND column_name = 'avatar_url_key'
    ) THEN
        ALTER TABLE speakit_user.t_users RENAME COLUMN avatar_url_key TO avatar_storage_key;
    END IF;

    -- 2. speakit_user.t_user_avatar_history: avatar_url / avatar_url_key -> avatar_storage_key, drop redundant storage_key
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'speakit_user' AND table_name = 't_user_avatar_history' AND column_name = 'avatar_url'
    ) THEN
        ALTER TABLE speakit_user.t_user_avatar_history RENAME COLUMN avatar_url TO avatar_storage_key;
    ELSIF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'speakit_user' AND table_name = 't_user_avatar_history' AND column_name = 'avatar_url_key'
    ) THEN
        ALTER TABLE speakit_user.t_user_avatar_history RENAME COLUMN avatar_url_key TO avatar_storage_key;
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'speakit_user' AND table_name = 't_user_avatar_history' AND column_name = 'storage_key'
    ) THEN
        UPDATE speakit_user.t_user_avatar_history
        SET avatar_storage_key = storage_key
        WHERE avatar_storage_key IS NULL AND storage_key IS NOT NULL;
        ALTER TABLE speakit_user.t_user_avatar_history DROP COLUMN storage_key;
    END IF;

    -- 3. speakit_tts.t_tts_history: backfill storage_key if needed, drop audio_url, rename storage_key -> audio_storage_key
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'speakit_tts' AND table_name = 't_tts_history' AND column_name = 'audio_url'
    ) THEN
        IF EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'speakit_tts' AND table_name = 't_tts_history' AND column_name = 'storage_key'
        ) THEN
            UPDATE speakit_tts.t_tts_history
            SET storage_key = audio_url
            WHERE storage_key IS NULL AND audio_url IS NOT NULL;
        END IF;
        ALTER TABLE speakit_tts.t_tts_history DROP COLUMN audio_url;
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'speakit_tts' AND table_name = 't_tts_history' AND column_name = 'storage_key'
    ) THEN
        ALTER TABLE speakit_tts.t_tts_history RENAME COLUMN storage_key TO audio_storage_key;
    END IF;

    -- 4. speakit_stt.t_speech_to_text_requests: backfill storage_key if needed, drop audio_url, rename storage_key -> audio_storage_key
    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'speakit_stt' AND table_name = 't_speech_to_text_requests' AND column_name = 'audio_url'
    ) THEN
        IF EXISTS (
            SELECT 1 FROM information_schema.columns
            WHERE table_schema = 'speakit_stt' AND table_name = 't_speech_to_text_requests' AND column_name = 'storage_key'
        ) THEN
            UPDATE speakit_stt.t_speech_to_text_requests
            SET storage_key = audio_url
            WHERE storage_key IS NULL AND audio_url IS NOT NULL;
        END IF;
        ALTER TABLE speakit_stt.t_speech_to_text_requests DROP COLUMN audio_url;
    END IF;

    IF EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'speakit_stt' AND table_name = 't_speech_to_text_requests' AND column_name = 'storage_key'
    ) THEN
        ALTER TABLE speakit_stt.t_speech_to_text_requests RENAME COLUMN storage_key TO audio_storage_key;
    END IF;
END $$;
