CREATE TABLE IF NOT EXISTS customs_declaration (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    container_no VARCHAR(24) NOT NULL,
    status VARCHAR(16) NOT NULL,
    declaration_no VARCHAR(64),
    customs_office VARCHAR(80),
    remarks VARCHAR(255),
    checked_at TIMESTAMP NULL,
    created_at TIMESTAMP NULL,
    updated_at TIMESTAMP NULL,
    CONSTRAINT uk_customs_container UNIQUE (container_no)
);
