-- create_first_admin.sql
-- This script creates the first system administrator user
-- Run this script in your PostgreSQL database if no system administrators exist

-- Option 1: Update existing user to SYSTEM_ADMINISTRATOR
-- Use this if you already have a user (e.g., created by DataInitializer)
UPDATE users 
SET role = 'SYSTEM_ADMINISTRATOR',
    department = 'Internal audit and Integrity Department (IAID)'
WHERE email = 'admin@rra.gov.rw' 
   OR user_id = 'admin001';

-- Option 2: Create new admin user directly
-- Note: You need to hash the password using BCrypt first
-- Default password: admin123
-- You can generate a BCrypt hash online at: https://bcrypt-generator.com/
-- Or use Spring's PasswordEncoder in your application
-- 
-- For password "admin123", a sample BCrypt hash (strength 10) is:
-- $2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy
--
-- IMPORTANT: Change the password hash below to match your desired password!

INSERT INTO users (user_id, email, phone, password, role, department, created_at, updated_at)
SELECT 
    'admin001',
    'admin@rra.gov.rw',
    '0781234567',
    '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy', -- CHANGE THIS PASSWORD HASH!
    'SYSTEM_ADMINISTRATOR',
    'Internal audit and Integrity Department (IAID)',
    NOW(),
    NOW()
WHERE NOT EXISTS (
    SELECT 1 FROM users WHERE email = 'admin@rra.gov.rw' OR user_id = 'admin001'
);

-- Verify the admin user was created
SELECT id, user_id, email, role, department 
FROM users 
WHERE role = 'SYSTEM_ADMINISTRATOR';

-- Instructions:
-- 1. If you want to use a different password, generate a BCrypt hash first
-- 2. Replace the password hash in the INSERT statement above
-- 3. Run this script in your PostgreSQL database (pgAdmin, psql, etc.)
-- 4. After running, log in with:
--    Email: admin@rra.gov.rw
--    Password: admin123 (or your custom password)
-- 5. Once logged in, you can create additional admins via User Management page

