INSERT INTO container_info (container_no, size, type, weight_kg, max_weight_kg, yard_bay, status, owner, cargo_description, seal_no, booking_no, clearance_meters, arrival_time, created_at, updated_at)
SELECT 'MSKU1234567', '40HC', 'DRY', 18500, 30480, 'A-04-02', 'IN_YARD', 'Maersk', 'Household appliances', 'SL-88213', 'BK-240401', 1.60, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM container_info WHERE container_no = 'MSKU1234567');

INSERT INTO container_info (container_no, size, type, weight_kg, max_weight_kg, yard_bay, status, owner, cargo_description, seal_no, booking_no, clearance_meters, arrival_time, created_at, updated_at)
SELECT 'CMAU7654321', '20GP', 'DRY', 12000, 24000, 'B-01-05', 'IN_YARD', 'CMA CGM', 'Textile bales', 'SL-88214', 'BK-240402', 1.40, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM container_info WHERE container_no = 'CMAU7654321');

INSERT INTO container_info (container_no, size, type, weight_kg, max_weight_kg, yard_bay, status, owner, cargo_description, seal_no, booking_no, clearance_meters, arrival_time, created_at, updated_at)
SELECT 'TGHU8899001', '40HC', 'REEFER', 26000, 34000, 'C-03-01', 'IN_YARD', 'Triton', 'Frozen seafood -18C', 'SL-88215', 'BK-240403', 1.90, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM container_info WHERE container_no = 'TGHU8899001');

INSERT INTO container_info (container_no, size, type, weight_kg, max_weight_kg, yard_bay, status, owner, cargo_description, seal_no, booking_no, clearance_meters, arrival_time, created_at, updated_at)
SELECT 'OOLU4455667', '45HC', 'DRY', 21000, 32500, 'D-02-04', 'IN_YARD', 'OOCL', 'Auto parts', 'SL-88216', 'BK-240404', 1.70, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM container_info WHERE container_no = 'OOLU4455667');

INSERT INTO container_info (container_no, size, type, weight_kg, max_weight_kg, yard_bay, status, owner, cargo_description, seal_no, booking_no, clearance_meters, arrival_time, created_at, updated_at)
SELECT 'HLXU3322110', '20GP', 'DRY', 9500, 24000, 'A-02-01', 'RESERVED', 'Hapag-Lloyd', 'Chemical additives', 'SL-88217', 'BK-240405', 1.30, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM container_info WHERE container_no = 'HLXU3322110');

INSERT INTO container_info (container_no, size, type, weight_kg, max_weight_kg, yard_bay, status, owner, cargo_description, seal_no, booking_no, clearance_meters, arrival_time, created_at, updated_at)
SELECT 'MSCU7788990', '40GP', 'DRY', 17000, 30480, 'B-04-03', 'IN_YARD', 'MSC', 'Packaged food', 'SL-88218', 'BK-240406', 1.50, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM container_info WHERE container_no = 'MSCU7788990');

INSERT INTO container_info (container_no, size, type, weight_kg, max_weight_kg, yard_bay, status, owner, cargo_description, seal_no, booking_no, clearance_meters, arrival_time, created_at, updated_at)
SELECT 'ONEU5566778', '40HC', 'DRY', 29000, 30480, 'C-01-02', 'IN_YARD', 'ONE', 'Machinery', 'SL-88219', 'BK-240407', 1.20, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM container_info WHERE container_no = 'ONEU5566778');

INSERT INTO container_info (container_no, size, type, weight_kg, max_weight_kg, yard_bay, status, owner, cargo_description, seal_no, booking_no, clearance_meters, arrival_time, created_at, updated_at)
SELECT 'EGHU1122334', '20GP', 'OPEN_TOP', 8000, 24000, 'D-01-01', 'MAINTENANCE', 'Evergreen', 'Damaged door lock', 'SL-88220', 'BK-240408', 1.10, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM container_info WHERE container_no = 'EGHU1122334');

INSERT INTO container_info (container_no, size, type, weight_kg, max_weight_kg, yard_bay, status, owner, cargo_description, seal_no, booking_no, clearance_meters, arrival_time, created_at, updated_at)
SELECT 'SUDU9988776', '40HC', 'REEFER', 24000, 34000, 'A-05-03', 'IN_YARD', 'Hamburg Sud', 'Pharmaceutical cold chain', 'SL-88221', 'BK-240409', 2.00, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM container_info WHERE container_no = 'SUDU9988776');

INSERT INTO container_info (container_no, size, type, weight_kg, max_weight_kg, yard_bay, status, owner, cargo_description, seal_no, booking_no, clearance_meters, arrival_time, created_at, updated_at)
SELECT 'MAEU2468101', '20GP', 'DRY', 24800, 24000, 'B-05-02', 'IN_YARD', 'Maersk', 'Steel coils - overloaded demo', 'SL-88222', 'BK-240410', 1.25, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM container_info WHERE container_no = 'MAEU2468101');

INSERT INTO container_info (container_no, size, type, weight_kg, max_weight_kg, yard_bay, status, owner, cargo_description, seal_no, booking_no, clearance_meters, arrival_time, created_at, updated_at)
SELECT 'FCIU3344556', '40GP', 'DRY', 16200, 30480, 'C-04-04', 'IN_YARD', 'Florens', 'Paper rolls - low clearance demo', 'SL-88223', 'BK-240411', 0.80, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM container_info WHERE container_no = 'FCIU3344556');
