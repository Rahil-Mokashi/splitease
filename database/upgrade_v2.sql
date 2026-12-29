-- SplitEase: upgrade an EXISTING database (made before UPI IDs were added).
-- Run it once as root. It only adds one empty column; no row is changed or removed.
-- A new database does not need it: schema.sql already has the column.
-- Do NOT rerun schema.sql on a database you want to keep: it drops all tables.
USE splitease;

SET @missing = (SELECT COUNT(*) = 0 FROM information_schema.columns
                WHERE table_schema = 'splitease' AND table_name = 'users' AND column_name = 'upi_id');
SET @ddl = IF(@missing, 'ALTER TABLE users ADD COLUMN upi_id VARCHAR(100) NULL AFTER phone', 'DO 0');
PREPARE upgrade FROM @ddl;
EXECUTE upgrade;
DEALLOCATE PREPARE upgrade;
