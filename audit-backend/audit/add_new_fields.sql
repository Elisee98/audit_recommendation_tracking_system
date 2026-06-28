-- Add new fields to audit_recommendations table
-- Run this script to add the new columns for enhanced reporting

-- Add audit engagement title
ALTER TABLE audit_recommendations 
ADD COLUMN IF NOT EXISTS audit_engagement_title TEXT;

-- Add recommendation detail for short explanation
ALTER TABLE audit_recommendations 
ADD COLUMN IF NOT EXISTS recommendation_detail TEXT;

-- Add initial deadline to track original deadline before any changes
ALTER TABLE audit_recommendations 
ADD COLUMN IF NOT EXISTS initial_deadline DATE;

-- Add actual implementation date to track when implementation was completed
ALTER TABLE audit_recommendations 
ADD COLUMN IF NOT EXISTS actual_implementation_date DATE;

-- Update existing records to set initial_deadline from deadline if not already set
UPDATE audit_recommendations 
SET initial_deadline = deadline 
WHERE initial_deadline IS NULL AND deadline IS NOT NULL;

-- Add comments for documentation
COMMENT ON COLUMN audit_recommendations.audit_engagement_title IS 'Title of the audit engagement';
COMMENT ON COLUMN audit_recommendations.recommendation_detail IS 'Short explanation/detail of the recommendation';
COMMENT ON COLUMN audit_recommendations.initial_deadline IS 'Original deadline set when recommendation was sent to department (submission date)';
COMMENT ON COLUMN audit_recommendations.actual_implementation_date IS 'Date when the recommendation was actually implemented';

-- Create index for deadline queries (for red flag detection)
CREATE INDEX IF NOT EXISTS idx_audit_recommendations_deadline 
ON audit_recommendations(deadline) 
WHERE actual_implementation_date IS NULL;

-- Create index for submission date queries
CREATE INDEX IF NOT EXISTS idx_audit_recommendations_submitted_at 
ON audit_recommendations(submitted_at);
