INSERT INTO agent_proposal (proposal_no, container_no, driver_code, driver_name, destination, consignee, distance_km, priority, required_clearance, estimated_charge, currency, status, mode, order_no, created_at, decided_at)
SELECT 'AP-SEED-0001', 'MSKU1234567', 'DRV-1007', 'Zhao Kun', 'Ningbo Port Terminal 2', 'YardOS demo consignee', 25.00, 'NORMAL', 1.20, 458.00, 'CNY', 'CONFIRMED', 'rule-based', 'DO-SEED-0001', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM agent_proposal WHERE proposal_no = 'AP-SEED-0001');

INSERT INTO agent_proposal (proposal_no, container_no, driver_code, driver_name, destination, consignee, distance_km, priority, required_clearance, estimated_charge, currency, status, mode, order_no, created_at, decided_at)
SELECT 'AP-SEED-0002', 'CMAU7654321', 'DRV-1004', 'Chen Jie', 'Shanghai Yangshan Depot', 'YardOS demo consignee', 40.00, 'HIGH', 1.20, 560.00, 'CNY', 'PROPOSED', 'llm', NULL, CURRENT_TIMESTAMP, NULL
WHERE NOT EXISTS (SELECT 1 FROM agent_proposal WHERE proposal_no = 'AP-SEED-0002');
