-- YARDOS databases for MySQL 8.4 (utf8mb4).
-- Run as a MySQL administrator: mysql -u root -p < sql\00-create-databases.sql
-- The application user below uses the placeholder CHANGE_ME; change it before a real deployment.

CREATE DATABASE IF NOT EXISTS `yard_auth` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS `yard_container` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS `yard_driver` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS `yard_dispatch` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS `yard_customs` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS `yard_billing` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS `yard_audit` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS `yard_agent` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS `yard_i18n` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE DATABASE IF NOT EXISTS `yard_notification` CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;

CREATE USER IF NOT EXISTS 'yard_app'@'%' IDENTIFIED BY 'CHANGE_ME';
ALTER USER 'yard_app'@'%' IDENTIFIED BY 'CHANGE_ME';
GRANT ALL PRIVILEGES ON `yard_auth`.* TO 'yard_app'@'%';
GRANT ALL PRIVILEGES ON `yard_container`.* TO 'yard_app'@'%';
GRANT ALL PRIVILEGES ON `yard_driver`.* TO 'yard_app'@'%';
GRANT ALL PRIVILEGES ON `yard_dispatch`.* TO 'yard_app'@'%';
GRANT ALL PRIVILEGES ON `yard_customs`.* TO 'yard_app'@'%';
GRANT ALL PRIVILEGES ON `yard_billing`.* TO 'yard_app'@'%';
GRANT ALL PRIVILEGES ON `yard_audit`.* TO 'yard_app'@'%';
GRANT ALL PRIVILEGES ON `yard_agent`.* TO 'yard_app'@'%';
GRANT ALL PRIVILEGES ON `yard_i18n`.* TO 'yard_app'@'%';
GRANT ALL PRIVILEGES ON `yard_notification`.* TO 'yard_app'@'%';
FLUSH PRIVILEGES;

