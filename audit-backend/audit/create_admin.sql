-- Connect to your PostgreSQL database and run this:
-- psql -h localhost -p 5432 -U test -d auditdb

-- Create admin user manually
INSERT INTO users (user_id, email, phone, password, role, department, created_at, updated_at)
VALUES (
    'admin001',
    'admin@rra.gov.rw',
    '0781234567',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',
    'SYSTEM_ADMINISTRATOR',
    'Internal audit and Integrity Department (IAID)',
    NOW(),
    NOW()
) ON CONFLICT (email) DO NOTHING;

-- Verify admin was created
SELECT user_id, email, role FROM users WHERE email = 'admin@rra.gov.rw';