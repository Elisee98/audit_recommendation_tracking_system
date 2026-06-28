-- Run this SQL in your PostgreSQL database to create admin user
-- Connect: psql -h localhost -p 5432 -U test -d auditdb

DELETE FROM users WHERE email = 'admin@rra.gov.rw';

INSERT INTO users (user_id, email, phone, password, role, department, created_at, updated_at)
VALUES (
    'admin001',
    'admin@rra.gov.rw',
    '0783280947',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',
    'SYSTEM_ADMINISTRATOR',
    'Internal audit and Integrity Department (IAID)',
    NOW(),
    NOW()
);

-- Verify admin was created
SELECT user_id, email, phone, role FROM users WHERE email = 'admin@rra.gov.rw';