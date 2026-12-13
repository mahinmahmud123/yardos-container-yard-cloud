INSERT INTO driver_info (driver_code, name, phone, license_no, license_class, qualification_expiry, status, truck_plate, truck_type, max_loads, active_loads, rating, total_trips, home_depot, created_at, updated_at)
SELECT 'DRV-1001', 'Li Wei', '+86 138 0013 8001', '330101198805061234', 'A2', '2027-08-31', 'AVAILABLE', 'SH-A8821', 'Volvo FH16 6x4', 1, 0, 4.90, 412, 'Ningbo Beilun Yard', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM driver_info WHERE driver_code = 'DRV-1001');

INSERT INTO driver_info (driver_code, name, phone, license_no, license_class, qualification_expiry, status, truck_plate, truck_type, max_loads, active_loads, rating, total_trips, home_depot, created_at, updated_at)
SELECT 'DRV-1002', 'Wang Fang', '+86 138 0013 8002', '330102199007121234', 'A2', '2026-12-31', 'AVAILABLE', 'SH-B6632', 'Scania R500', 1, 0, 4.70, 286, 'Shanghai Yangshan Depot', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM driver_info WHERE driver_code = 'DRV-1002');

INSERT INTO driver_info (driver_code, name, phone, license_no, license_class, qualification_expiry, status, truck_plate, truck_type, max_loads, active_loads, rating, total_trips, home_depot, created_at, updated_at)
SELECT 'DRV-1003', 'Zhang Min', '+86 138 0013 8003', '330103198511031234', 'A2', '2025-11-30', 'AVAILABLE', 'SH-C1198', 'MAN TGX', 1, 0, 4.40, 198, 'Ningbo Beilun Yard', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM driver_info WHERE driver_code = 'DRV-1003');

INSERT INTO driver_info (driver_code, name, phone, license_no, license_class, qualification_expiry, status, truck_plate, truck_type, max_loads, active_loads, rating, total_trips, home_depot, created_at, updated_at)
SELECT 'DRV-1004', 'Chen Jie', '+86 138 0013 8004', '330104199203181234', 'A2', '2028-03-20', 'AVAILABLE', 'SH-D7720', 'Mercedes Actros', 2, 0, 4.80, 531, 'Shanghai Yangshan Depot', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM driver_info WHERE driver_code = 'DRV-1004');

INSERT INTO driver_info (driver_code, name, phone, license_no, license_class, qualification_expiry, status, truck_plate, truck_type, max_loads, active_loads, rating, total_trips, home_depot, created_at, updated_at)
SELECT 'DRV-1005', 'Liu Yang', '+86 138 0013 8005', '330105198709091234', 'A1', '2027-06-10', 'ON_TRIP', 'SH-E3406', 'Volvo FMX', 1, 1, 4.60, 377, 'Ningbo Beilun Yard', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM driver_info WHERE driver_code = 'DRV-1005');

INSERT INTO driver_info (driver_code, name, phone, license_no, license_class, qualification_expiry, status, truck_plate, truck_type, max_loads, active_loads, rating, total_trips, home_depot, created_at, updated_at)
SELECT 'DRV-1006', 'Sun Lei', '+86 138 0013 8006', '330106199411221234', 'A2', '2026-09-30', 'OFF_DUTY', 'SH-F5521', 'Isuzu Giga', 1, 0, 4.30, 142, 'Taicang Depot', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM driver_info WHERE driver_code = 'DRV-1006');

INSERT INTO driver_info (driver_code, name, phone, license_no, license_class, qualification_expiry, status, truck_plate, truck_type, max_loads, active_loads, rating, total_trips, home_depot, created_at, updated_at)
SELECT 'DRV-1007', 'Zhao Kun', '+86 138 0013 8007', '330107199101151234', 'A2', '2027-12-15', 'AVAILABLE', 'SH-G9987', 'DAF XF 480', 1, 0, 4.95, 623, 'Shanghai Yangshan Depot', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM driver_info WHERE driver_code = 'DRV-1007');

INSERT INTO driver_info (driver_code, name, phone, license_no, license_class, qualification_expiry, status, truck_plate, truck_type, max_loads, active_loads, rating, total_trips, home_depot, created_at, updated_at)
SELECT 'DRV-1008', 'Wu Hao', '+86 138 0013 8008', '330108198812301234', 'A2', '2026-10-20', 'SUSPENDED', 'SH-H2214', 'Sinotruk HOWO', 1, 0, 4.10, 96, 'Ningbo Beilun Yard', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM driver_info WHERE driver_code = 'DRV-1008');
