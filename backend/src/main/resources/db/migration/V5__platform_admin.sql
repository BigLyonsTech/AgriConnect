-- A platform admin settles orders whose buyer and seller do not agree.

ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check;
ALTER TABLE users ADD CONSTRAINT users_role_check
    CHECK (role IN ('OWNER', 'ADMIN', 'FARMER', 'BUYER', 'PLATFORM_ADMIN'));

ALTER TABLE orders ADD COLUMN resolved_at TIMESTAMP(6) WITH TIME ZONE;
ALTER TABLE orders ADD COLUMN resolved_by BIGINT;
ALTER TABLE orders ADD COLUMN resolution_note VARCHAR(1000);
