CREATE TABLE IF NOT EXISTS dispatch_order (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    order_no VARCHAR(48) NOT NULL,
    container_no VARCHAR(24) NOT NULL,
    driver_code VARCHAR(24) NOT NULL,
    truck_plate VARCHAR(32),
    destination VARCHAR(160) NOT NULL,
    consignee VARCHAR(120) NOT NULL,
    priority VARCHAR(16) NOT NULL,
    status VARCHAR(24) NOT NULL,
    distance_km DECIMAL(10,2),
    fee DECIMAL(12,2),
    base_fee DECIMAL(12,2),
    distance_fee DECIMAL(12,2),
    priority_surcharge DECIMAL(12,2),
    created_by VARCHAR(80),
    remarks VARCHAR(500),
    container_service_port INT,
    driver_service_port INT,
    created_at TIMESTAMP,
    confirmed_at TIMESTAMP,
    completed_at TIMESTAMP,
    cancelled_at TIMESTAMP,
    updated_at TIMESTAMP,
    cancel_reason VARCHAR(255),
    CONSTRAINT uk_dispatch_order_no UNIQUE (order_no)
);

CREATE INDEX IF NOT EXISTS idx_dispatch_status ON dispatch_order(status);
CREATE INDEX IF NOT EXISTS idx_dispatch_container ON dispatch_order(container_no);
CREATE INDEX IF NOT EXISTS idx_dispatch_driver ON dispatch_order(driver_code);
CREATE INDEX IF NOT EXISTS idx_dispatch_created ON dispatch_order(created_at);
