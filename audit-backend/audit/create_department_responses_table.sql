-- Create department_responses table for tracking department submissions
-- Run this script to add the department response functionality

CREATE TABLE IF NOT EXISTS department_responses (
    id BIGSERIAL PRIMARY KEY,
    recommendation_id BIGINT NOT NULL,
    implementation_activities TEXT,
    person_carried_out VARCHAR(255),
    description TEXT,
    comment TEXT,
    submitted_by_user_id BIGINT,
    submitted_at TIMESTAMP,
    status VARCHAR(50) NOT NULL DEFAULT 'DRAFT',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    
    CONSTRAINT fk_department_response_recommendation 
        FOREIGN KEY (recommendation_id) 
        REFERENCES audit_recommendations(id) 
        ON DELETE CASCADE,
    
    CONSTRAINT fk_department_response_user 
        FOREIGN KEY (submitted_by_user_id) 
        REFERENCES users(id) 
        ON DELETE SET NULL,
    
    CONSTRAINT department_response_status_check 
        CHECK (status IN ('DRAFT', 'SUBMITTED_TO_AUDITOR', 'VALIDATED_BY_AUDITOR', 
                         'SENT_TO_DIRECTOR', 'VALIDATED_BY_DIRECTOR', 'RETURNED_TO_DEPARTMENT'))
);

-- Create indexes for better query performance
CREATE INDEX IF NOT EXISTS idx_department_responses_recommendation_id 
    ON department_responses(recommendation_id);

CREATE INDEX IF NOT EXISTS idx_department_responses_status 
    ON department_responses(status);

CREATE INDEX IF NOT EXISTS idx_department_responses_submitted_by 
    ON department_responses(submitted_by_user_id);

CREATE INDEX IF NOT EXISTS idx_department_responses_submitted_at 
    ON department_responses(submitted_at);

-- Add comments for documentation
COMMENT ON TABLE department_responses IS 'Stores department responses to audit recommendations';
COMMENT ON COLUMN department_responses.implementation_activities IS 'Activities carried out to implement the recommendation';
COMMENT ON COLUMN department_responses.person_carried_out IS 'Person who carried out the implementation';
COMMENT ON COLUMN department_responses.description IS 'Short description of the implementation';
COMMENT ON COLUMN department_responses.comment IS 'Additional comments from department or auditor';
COMMENT ON COLUMN department_responses.status IS 'Current status of the response in the workflow';
