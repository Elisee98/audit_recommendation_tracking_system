-- Fix role column in users table
-- Run this script in your PostgreSQL database to fix the schema issue

-- Step 1: Drop the constraint if it exists (in case the column was partially created)
ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check;

-- Step 2: Add the role column if it doesn't exist, or alter it if it does
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM information_schema.columns 
                   WHERE table_name='users' AND column_name='role') THEN
        ALTER TABLE users ADD COLUMN role VARCHAR(255);
    END IF;
END $$;

-- Step 3: Update existing users to have a default role (DEPARTMENTAL_STAFF)
UPDATE users SET role = 'DEPARTMENTAL_STAFF' WHERE role IS NULL;

-- Step 4: Now add the NOT NULL constraint and check constraint
ALTER TABLE users ALTER COLUMN role SET NOT NULL;
ALTER TABLE users ADD CONSTRAINT users_role_check 
    CHECK (role IN ('INTERNAL_AUDITOR', 'DIRECTOR_IA', 'TEAM_LEADER_QMS', 'COMMISSIONER_IAID', 
                    'DEPARTMENTAL_FOCAL_PERSON', 'DEPARTMENTAL_STAFF', 'SYSTEM_ADMINISTRATOR'));

-- Verify the column exists and has data
SELECT id, user_id, email, role FROM users LIMIT 10;

