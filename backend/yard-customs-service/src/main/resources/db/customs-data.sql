-- One customs declaration per seeded container. The file is idempotent so it
-- can run on every start and on both H2 and MySQL.
INSERT INTO customs_declaration (container_no, status, declaration_no, customs_office, remarks, checked_at, created_at, updated_at)
SELECT 'MSKU1234567', 'CLEARED', 'CD-2026-0001', 'Ningbo Beihai', 'Documents verified', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM customs_declaration WHERE container_no = 'MSKU1234567');

INSERT INTO customs_declaration (container_no, status, declaration_no, customs_office, remarks, checked_at, created_at, updated_at)
SELECT 'CMAU7654321', 'CLEARED', 'CD-2026-0002', 'Ningbo Beihai', 'Documents verified', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM customs_declaration WHERE container_no = 'CMAU7654321');

INSERT INTO customs_declaration (container_no, status, declaration_no, customs_office, remarks, checked_at, created_at, updated_at)
SELECT 'TGHU8899001', 'CLEARED', 'CD-2026-0003', 'Ningbo Beihai', 'Cold-chain papers verified', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM customs_declaration WHERE container_no = 'TGHU8899001');

INSERT INTO customs_declaration (container_no, status, declaration_no, customs_office, remarks, checked_at, created_at, updated_at)
SELECT 'OOLU4455667', 'CLEARED', 'CD-2026-0004', 'Ningbo Beihai', 'Documents verified', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM customs_declaration WHERE container_no = 'OOLU4455667');

INSERT INTO customs_declaration (container_no, status, declaration_no, customs_office, remarks, checked_at, created_at, updated_at)
SELECT 'HLXU3322110', 'CLEARED', 'CD-2026-0005', 'Ningbo Beihai', 'Reserved for booking BK-240405', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM customs_declaration WHERE container_no = 'HLXU3322110');

INSERT INTO customs_declaration (container_no, status, declaration_no, customs_office, remarks, checked_at, created_at, updated_at)
SELECT 'MSCU7788990', 'CLEARED', 'CD-2026-0006', 'Ningbo Beihai', 'Documents verified', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM customs_declaration WHERE container_no = 'MSCU7788990');

INSERT INTO customs_declaration (container_no, status, declaration_no, customs_office, remarks, checked_at, created_at, updated_at)
SELECT 'ONEU5566778', 'HOLD', 'CD-2026-0007', 'Ningbo Beihai', 'Additional invoice check required', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM customs_declaration WHERE container_no = 'ONEU5566778');

INSERT INTO customs_declaration (container_no, status, declaration_no, customs_office, remarks, checked_at, created_at, updated_at)
SELECT 'EGHU1122334', 'INSPECTION', 'CD-2026-0008', 'Ningbo Beihai', 'Physical inspection queued', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM customs_declaration WHERE container_no = 'EGHU1122334');

INSERT INTO customs_declaration (container_no, status, declaration_no, customs_office, remarks, checked_at, created_at, updated_at)
SELECT 'SUDU9988776', 'CLEARED', 'CD-2026-0009', 'Ningbo Beihai', 'Cold-chain papers verified', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM customs_declaration WHERE container_no = 'SUDU9988776');

INSERT INTO customs_declaration (container_no, status, declaration_no, customs_office, remarks, checked_at, created_at, updated_at)
SELECT 'MAEU2468101', 'CLEARED', 'CD-2026-0010', 'Ningbo Beihai', 'Documents verified', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM customs_declaration WHERE container_no = 'MAEU2468101');

INSERT INTO customs_declaration (container_no, status, declaration_no, customs_office, remarks, checked_at, created_at, updated_at)
SELECT 'FCIU3344556', 'CLEARED', 'CD-2026-0011', 'Ningbo Beihai', 'Documents verified', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM customs_declaration WHERE container_no = 'FCIU3344556');
