-- Check what users exist in your database
SELECT user_id, email, phone, role, department FROM users;

-- Check specifically for the user with that phone number
SELECT user_id, email, phone, role, department FROM users WHERE phone = '0783280947';