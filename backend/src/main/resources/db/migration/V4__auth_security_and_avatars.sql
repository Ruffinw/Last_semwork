ALTER TABLE app_users ADD COLUMN token_version BIGINT NOT NULL DEFAULT 0;

CREATE TABLE user_avatars (
    user_id UUID PRIMARY KEY REFERENCES app_users(id) ON DELETE CASCADE,
    avatar_data TEXT NOT NULL
);

INSERT INTO user_avatars (user_id, avatar_data)
SELECT id, avatar_data FROM app_users WHERE avatar_data IS NOT NULL;

ALTER TABLE app_users DROP COLUMN avatar_data;
