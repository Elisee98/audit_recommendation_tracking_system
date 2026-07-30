-- Clean up existing users so the seeder creates a fresh admin (DIRECTOR_IA)
-- Delete in correct FK dependency order

BEGIN;

DELETE FROM recommendation_activities;
DELETE FROM audit_recommendation_change_logs;
DELETE FROM department_responses;
DELETE FROM audit_recommendations;
DELETE FROM administrative_change_logs;
DELETE FROM signup_requests;
DELETE FROM users;

COMMIT;

-- After running this, restart the backend.
-- Admin credentials: admin@rra.gov.rw / admin123
