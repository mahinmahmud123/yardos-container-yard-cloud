CREATE TABLE IF NOT EXISTS yard_user (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(64) NOT NULL,
    password_hash VARCHAR(120) NOT NULL,
    display_name VARCHAR(80),
    role VARCHAR(32) NOT NULL,
    depot VARCHAR(80),
    status VARCHAR(24) NOT NULL,
    last_login_at TIMESTAMP,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    CONSTRAINT uk_yard_username UNIQUE (username)
);
