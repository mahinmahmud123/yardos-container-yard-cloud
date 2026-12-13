CREATE TABLE IF NOT EXISTS notification (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    message_code VARCHAR(96) NOT NULL,
    params_json VARCHAR(1000) NOT NULL,
    target_role VARCHAR(32) NOT NULL,
    entity_type VARCHAR(32),
    entity_id VARCHAR(64),
    actor VARCHAR(64),
    read_flag TINYINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_notification_role_read (target_role, read_flag, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
