-- Insert test evidence to verify director can see attachments
INSERT INTO evidence (
    audit_recommendation_id,
    file_name,
    file_path,
    file_type,
    file_size,
    uploaded_by,
    description,
    uploaded_at
) VALUES (
    1,  -- Change this to match your recommendation ID
    'test-document.pdf',
    'uploads/evidence/test-document.pdf',
    'application/pdf',
    102400,
    'admin@rra.gov.rw',
    'Test attachment for verification',
    CURRENT_TIMESTAMP
);

-- Check if it was inserted
SELECT * FROM evidence;
