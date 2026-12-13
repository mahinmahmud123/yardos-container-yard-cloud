CREATE TABLE IF NOT EXISTS container_info (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    container_no VARCHAR(24) NOT NULL,
    size VARCHAR(12) NOT NULL,
    type VARCHAR(24),
    weight_kg INT,
    max_weight_kg INT,
    yard_bay VARCHAR(24),
    status VARCHAR(24) NOT NULL,
    owner VARCHAR(80),
    cargo_description VARCHAR(255),
    seal_no VARCHAR(40),
    booking_no VARCHAR(40),
    clearance_meters DECIMAL(6,2),
    arrival_time TIMESTAMP,
    departure_time TIMESTAMP,
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_container_no UNIQUE (container_no)
);

ALTER TABLE container_info ADD COLUMN IF NOT EXISTS version INT NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_container_status ON container_info(status);
CREATE INDEX IF NOT EXISTS idx_container_bay ON container_info(yard_bay);
