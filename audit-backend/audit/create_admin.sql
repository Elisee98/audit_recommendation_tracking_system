-- Connect to your PostgreSQL database and run this:
-- psql -h localhost -p 5432 -U test -d auditdb
--
-- NOTE: The preferred way to create the first ADMIN account is to configure
--   app.admin.email / app.admin.password / app.admin.user-id
-- and let AdminBootstrapInitializer create it on startup (idempotent, safe,
-- and works with the JWT/role checks in this codebase). This manual SQL is
-- provided as an offline fallback only.
--
-- IMPORTANT: role must be a valid value of the Role enum. The old
-- 'SYSTEM_ADMINISTRATOR' value was invalid and caused
-- "No enum constant Role.SYSTEM_ADMINISTRATOR" on login.

-- Create admin user manually
INSERT INTO users (user_id, email, phone, password, role, department, created_at, updated_at)
VALUES (
    'admin001',
    'admin@rra.gov.rw',
    '0781234567',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',
    'ADMIN',
    NULL,
    NOW(),
    NOW()
) ON CONFLICT (email) DO NOTHING;

-- Verify admin was created
SELECT user_id, email, role FROM users WHERE email = 'admin@rra.gov.rw';
