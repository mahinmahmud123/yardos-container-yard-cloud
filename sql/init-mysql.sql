-- YARDOS MySQL 8 bootstrap.
-- Run this once as root (or any user with CREATE privileges):
--   mysql -u root -p < scripts/init-mysql.sql
--
-- The application user and password are NOT stored here. Create the user
-- yourself and keep the password in the user environment variables:
--   CREATE USER 'yard_app'@'localhost' IDENTIFIED BY '<YARD_DB_PASSWORD>';
--   CREATE USER 'yard_app'@'127.0.0.1' IDENTIFIED BY '<YARD_DB_PASSWORD>';
-- then grant the same password holder rights on every schema below.
-- start-demo.ps1 reads YARD_DB_USER and YARD_DB_PASSWORD from the process,
-- user or machine environment.

CREATE DATABASE IF NOT EXISTS yard_auth CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS yard_container CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS yard_driver CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS yard_dispatch CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS yard_customs CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS yard_billing CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS yard_audit CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS yard_agent CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS yard_i18n CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS yard_notification CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

-- Example grants. Replace the placeholder user only after you have created it.
-- GRANT ALL PRIVILEGES ON yard_auth.* TO 'yard_app'@'127.0.0.1';
-- GRANT ALL PRIVILEGES ON yard_container.* TO 'yard_app'@'127.0.0.1';
-- GRANT ALL PRIVILEGES ON yard_driver.* TO 'yard_app'@'127.0.0.1';
-- GRANT ALL PRIVILEGES ON yard_dispatch.* TO 'yard_app'@'127.0.0.1';
-- GRANT ALL PRIVILEGES ON yard_customs.* TO 'yard_app'@'127.0.0.1';
-- GRANT ALL PRIVILEGES ON yard_billing.* TO 'yard_app'@'127.0.0.1';
-- GRANT ALL PRIVILEGES ON yard_audit.* TO 'yard_app'@'127.0.0.1';
-- GRANT ALL PRIVILEGES ON yard_agent.* TO 'yard_app'@'127.0.0.1';
-- GRANT ALL PRIVILEGES ON yard_i18n.* TO 'yard_app'@'127.0.0.1';
-- GRANT ALL PRIVILEGES ON yard_notification.* TO 'yard_app'@'127.0.0.1';
