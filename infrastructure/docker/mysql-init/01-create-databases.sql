-- Runs only on first start of an EMPTY mysql volume.
-- For an existing volume, run this file manually with the mysql client.
CREATE DATABASE IF NOT EXISTS course_db;
CREATE DATABASE IF NOT EXISTS user_db;
CREATE DATABASE IF NOT EXISTS cart_db;
CREATE DATABASE IF NOT EXISTS order_db;
CREATE DATABASE IF NOT EXISTS payment_db;
CREATE DATABASE IF NOT EXISTS enrollment_db;
CREATE DATABASE IF NOT EXISTS notification_db;

GRANT ALL PRIVILEGES ON course_db.*       TO 'edupay'@'%';
GRANT ALL PRIVILEGES ON user_db.*         TO 'edupay'@'%';
GRANT ALL PRIVILEGES ON cart_db.*         TO 'edupay'@'%';
GRANT ALL PRIVILEGES ON order_db.*        TO 'edupay'@'%';
GRANT ALL PRIVILEGES ON payment_db.*      TO 'edupay'@'%';
GRANT ALL PRIVILEGES ON enrollment_db.*   TO 'edupay'@'%';
GRANT ALL PRIVILEGES ON notification_db.* TO 'edupay'@'%';
FLUSH PRIVILEGES;
