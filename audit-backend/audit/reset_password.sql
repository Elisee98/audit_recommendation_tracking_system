-- Reset admin password to "admin123"
UPDATE users 
SET password = '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy' 
WHERE email = 'admin@rra.gov.rw';

-- Also reset the other admin
UPDATE users 
SET password = '$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy' 
WHERE email = 'kayitesihenriette17@gmail.com';

-- Verify the update
SELECT email, role FROM users WHERE role = 'SYSTEM_ADMINISTRATOR';