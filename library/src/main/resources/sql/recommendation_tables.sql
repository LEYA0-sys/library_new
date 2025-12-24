-- Recommendation and event tables
CREATE TABLE IF NOT EXISTS user_event (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NULL,
    book_id BIGINT NULL,
    event_type VARCHAR(50) NOT NULL,
    event_value TEXT NULL,
    duration_ms INT NULL,
    created_at VARCHAR(50) DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_user_id (user_id),
    INDEX idx_book_id (book_id),
    INDEX idx_event_type (event_type)
);

-- recommendation cache for returning pre-computed recommendations
CREATE TABLE IF NOT EXISTS recommendation_cache (
    user_id BIGINT NOT NULL,
    context VARCHAR(64) NOT NULL DEFAULT 'home',
    book_ids TEXT,
    updated_at VARCHAR(50) DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id, context)
);
