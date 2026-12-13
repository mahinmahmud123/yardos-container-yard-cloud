INSERT INTO audit_event (event_no, actor, action, entity_type, entity_id, result, detail, source, instance_port, created_at)
SELECT 'AE-SEED-0001', 'operator', 'DISPATCH_CREATED', 'ORDER', 'DO-SEED-0001', 'SUCCESS', 'container=MSKU1234567; driver=DRV-1007', 'yard-dispatch-service', 8088, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM audit_event WHERE event_no = 'AE-SEED-0001');

INSERT INTO audit_event (event_no, actor, action, entity_type, entity_id, result, detail, source, instance_port, created_at)
SELECT 'AE-SEED-0002', 'operator', 'BILLING_CHARGED', 'CHARGE', 'BC-SEED-0001', 'SUCCESS', 'order=DO-SEED-0001; total=458.00 CNY', 'yard-billing-service', 8088, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM audit_event WHERE event_no = 'AE-SEED-0002');

INSERT INTO audit_event (event_no, actor, action, entity_type, entity_id, result, detail, source, instance_port, created_at)
SELECT 'AE-SEED-0003', 'operator', 'AGENT_CHAT', 'PROPOSAL', 'AP-SEED-0002', 'SUCCESS', 'mode=rule-based; tool=propose_dispatch', 'yard-ai-agent-service', 8088, CURRENT_TIMESTAMP
WHERE NOT EXISTS (SELECT 1 FROM audit_event WHERE event_no = 'AE-SEED-0003');
