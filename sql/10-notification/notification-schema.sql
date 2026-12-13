CREATE TABLE IF NOT EXISTS notification (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    message_code VARCHAR(96) NOT NULL,
    params_json VARCHAR(1000) NOT NULL,
    target_role VARCHAR(32) NOT NULL,
    entity_type VARCHAR(32),
    entity_id VARCHAR(64),
    actor VARCHAR(64),
    read_flag BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);
