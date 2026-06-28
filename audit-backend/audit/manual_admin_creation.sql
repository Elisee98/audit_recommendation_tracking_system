-- Manual Admin User Creation
-- Run this in your PostgreSQL database if login fails

-- First, check if any users exist
SELECT COUNT(*) as user_count FROM users;

-- Check if admin user exists
SELECT id, user_id, email, role FROM users WHERE email = 'admin@rra.gov.rw';

-- If no admin exists, create one manually
-- Password: admin123 (BCrypt encoded)
INSERT INTO users (user_id, email, phone, password, role, department, created_at, updated_at)
SELECT 
    'admin001',
    'admin@rra.gov.rw',
    '0781234567',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy',
    'SYSTEM_ADMINISTRATOR',
    'Internal audit and Integrity Department (IAID)',
    NOW(),
    NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM users WHERE email = 'admin@rra.gov.rw'
);

-- Verify the admin was created
SELECT id, user_id, email, role, department FROM users WHERE email = 'admin@rra.gov.rw';