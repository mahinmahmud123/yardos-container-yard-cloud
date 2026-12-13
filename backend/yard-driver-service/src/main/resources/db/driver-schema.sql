CREATE TABLE IF NOT EXISTS driver_info (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    driver_code VARCHAR(24) NOT NULL,
    name VARCHAR(80) NOT NULL,
    phone VARCHAR(32),
    license_no VARCHAR(40),
    license_class VARCHAR(12),
    qualification_expiry DATE,
    status VARCHAR(24) NOT NULL,
    truck_plate VARCHAR(32),
    truck_type VARCHAR(80),
    max_loads INT DEFAULT 1,
    active_loads INT DEFAULT 0,
    rating DECIMAL(3,2) DEFAULT 5.00,
    total_trips INT DEFAULT 0,
    home_depot VARCHAR(80),
    created_at TIMESTAMP,
    updated_at TIMESTAMP,
    version INT NOT NULL DEFAULT 0,
    CONSTRAINT uk_driver_code UNIQUE (driver_code)
);

ALTER TABLE driver_info ADD COLUMN IF NOT EXISTS version INT NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_driver_status ON driver_info(status);
CREATE INDEX IF NOT EXISTS idx_driver_expiry ON driver_info(qualification_expiry);
