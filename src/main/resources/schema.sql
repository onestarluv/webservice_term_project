CREATE TABLE IF NOT EXISTS board_users (
    username VARCHAR(30) PRIMARY KEY,
    password_hash VARCHAR(100) NOT NULL
);

CREATE TABLE IF NOT EXISTS event_posts (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    author VARCHAR(30) NOT NULL REFERENCES board_users(username),
    title VARCHAR(100) NOT NULL,
    content VARCHAR(3000) NOT NULL,
    state VARCHAR(16) NOT NULL CHECK (state IN ('DRAFT', 'PENDING', 'PUBLISHED', 'REJECTED')),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS event_posts_state ON event_posts(state, id);
CREATE INDEX IF NOT EXISTS event_posts_author ON event_posts(author, id);
