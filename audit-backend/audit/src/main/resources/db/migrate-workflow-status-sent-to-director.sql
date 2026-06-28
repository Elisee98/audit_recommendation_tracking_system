-- Rename legacy workflow status values to match current Java enum names
UPDATE audit_recommendations
SET workflow_status = 'PROPOSED_TO_DIRECTOR'
WHERE workflow_status = 'SENT_TO_DIRECTOR';
