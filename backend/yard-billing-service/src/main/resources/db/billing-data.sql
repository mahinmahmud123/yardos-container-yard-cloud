-- Billing is transactional. The ledger starts empty and is filled by dispatch.
-- This file is intentionally a no-op so that `schema.sql` + `data.sql` run idempotently.
SELECT 1;
