# Department Response Feature - Implementation Guide

## Overview
This feature allows department focal persons to respond to audit recommendations by submitting implementation details, evidence, and comments back to internal auditors for validation.

## Key Features

### 1. Department Response Submission
- **Who**: Departmental Focal Persons only
- **What**: Submit implementation activities, evidence, and comments
- **Where**: Through "Manage" button in Reports page

### 2. Required Information
- ✅ **Implementation Activities** (Required): Description of activities carried out
- ✅ **Person Who Carried Out** (Required): Name of person who implemented
- ✅ **Short Description** (Required): Brief summary of implementation
- ✅ **Evidence Attachment** (Required): PDF, DOC, DOCX, JPG, or PNG file
- ⭕ **Additional Comments** (Optional): Any extra notes or context
- ⭕ **Attachment Description** (Optional): Description of the evidence file

### 3. Workflow States

```
DRAFT → SUBMITTED_TO_AUDITOR → VALIDATED_BY_AUDITOR → SENT_TO_DIRECTOR → VALIDATED_BY_DIRECTOR
                                        ↓
                                RETURNED_TO_DEPARTMENT (if rejected)
```

### 4. User Roles and Permissions

| Role | Can View | Can Respond | Can Validate | Can Approve |
|------|----------|-------------|--------------|-------------|
| Departmental Focal Person | ✅ Own Dept | ✅ Yes | ❌ No | ❌ No |
| Departmental Staff | ✅ Own Dept | ❌ No | ❌ No | ❌ No |
| Internal Auditor | ✅ All | ❌ No | ✅ Yes | ❌ No |
| Director IA | ✅ All | ❌ No | ✅ Yes | ✅ Yes |
| System Administrator | ✅ All | ❌ No | ✅ Yes | ✅ Yes |

## Database Schema

### department_responses Table

```sql
CREATE TABLE department_responses (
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
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

## API Endpoints

### 1. Create/Update Response (Draft)
```
POST /api/department-responses/recommendation/{recommendationId}
Headers: X-User-Email: user@example.com
Body: {
  "implementationActivities": "string",
  "personCarriedOut": "string",
  "description": "string",
  "comment": "string (optional)"
}
```

### 2. Submit Response to Auditor
```
POST /api/department-responses/recommendation/{recommendationId}/submit
Headers: X-User-Email: user@example.com
```

### 3. Validate Response (Auditor)
```
POST /api/department-responses/{responseId}/validate
Headers: X-User-Email: user@example.com
Params: 
  - approved: boolean
  - comment: string (optional, required if rejected)
```

### 4. Get Response by Recommendation
```
GET /api/department-responses/recommendation/{recommendationId}
Headers: X-User-Email: user@example.com
```

### 5. Get Pending Responses (Auditor)
```
GET /api/department-responses/pending
Headers: X-User-Email: user@example.com
```

## Frontend Components

### DepartmentResponseModal.js
- Modal form for focal persons to submit responses
- Validates required fields
- Handles file upload for evidence
- Supports draft saving and final submission

### Reports.js Updates
- "View" button → "Manage" button for focal persons
- Opens DepartmentResponseModal when clicked
- Refreshes data after successful submission

## User Workflows

### For Departmental Focal Person

1. **View Assigned Recommendations**
   - Log in to system
   - Navigate to Reports page
   - See only your department's recommendations

2. **Respond to Recommendation**
   - Click "📋 Manage" button on a recommendation
   - Fill in required fields:
     - Implementation activities
     - Person who carried out
     - Short description
     - Upload evidence file
   - Optionally add comments
   - Click "Save Draft" to save progress
   - Click "Submit to Auditor" when ready

3. **Track Response Status**
   - View workflow status in reports
   - Receive notifications when auditor validates or returns

### For Internal Auditor

1. **Receive Department Response**
   - Get email notification
   - See in-app notification
   - View pending responses

2. **Validate Response**
   - Review implementation activities
   - Check evidence attachment
   - Approve or reject:
     - **Approve**: Sends to Director for final validation
     - **Reject**: Returns to department with comments

3. **Send to Director**
   - If approved, automatically sent to Director
   - Director receives notification

### For Director

1. **Review Validated Response**
   - Receive notification from auditor
   - Review all details and evidence
   - Provide final validation

2. **Final Approval**
   - Approve implementation
   - Update recommendation status
   - Close recommendation if fully implemented

## Notifications

### Email Notifications Sent:

1. **To Auditor**: When department submits response
2. **To Director**: When auditor validates response
3. **To Department**: When response is returned for revision

### In-App Notifications:

- Real-time updates in notification bell
- Status changes reflected immediately
- Click notification to view details

## File Upload

### Supported Formats:
- PDF (.pdf)
- Word Documents (.doc, .docx)
- Images (.jpg, .jpeg, .png)

### File Size Limit:
- Maximum: 10MB per file

### Storage:
- Files stored in: `audit-backend/audit/uploads/evidence/`
- Organized by recommendation ID

## Validation Rules

### Before Submission:
1. Implementation activities must not be empty
2. Person who carried out must not be empty
3. Description must not be empty
4. Evidence file must be attached (for first submission)

### Permission Checks:
1. User must be Departmental Focal Person
2. User's department must match recommendation's responsible department
3. Recommendation must be assigned to user's department

## Error Handling

### Common Errors:

1. **"Only focal persons can submit responses"**
   - Solution: Ensure user has DEPARTMENTAL_FOCAL_PERSON role

2. **"Evidence attachment is required"**
   - Solution: Upload a file before submitting

3. **"Implementation activities are required"**
   - Solution: Fill in all required fields

4. **"You can only respond to recommendations assigned to your department"**
   - Solution: Verify recommendation is for your department

## Testing Checklist

- [ ] Focal person can open response modal
- [ ] All required fields are validated
- [ ] File upload works correctly
- [ ] Draft saving works
- [ ] Submission sends to auditor
- [ ] Auditor receives notification
- [ ] Auditor can validate response
- [ ] Director receives notification after validation
- [ ] Response can be returned to department
- [ ] Department receives notification when returned
- [ ] Evidence files can be downloaded
- [ ] Workflow status updates correctly

## Deployment Steps

1. **Run Database Migration**
   ```bash
   psql -U username -d database_name -f create_department_responses_table.sql
   ```

2. **Build Backend**
   ```bash
   cd audit-backend/audit
   mvn clean package
   ```

3. **Build Frontend**
   ```bash
   cd audit-frontend
   npm install
   npm run build
   ```

4. **Deploy**
   - Stop application
   - Deploy new backend JAR
   - Deploy new frontend build
   - Start application

5. **Verify**
   - Test as focal person
   - Test as auditor
   - Test as director
   - Verify notifications
   - Verify file uploads

## Security Considerations

1. **Authentication**: All endpoints require X-User-Email header
2. **Authorization**: Role-based access control enforced
3. **File Upload**: Validated file types and size limits
4. **SQL Injection**: Prevented by JPA/Hibernate
5. **XSS**: React automatically escapes output

## Future Enhancements

1. **Multiple Evidence Files**: Allow uploading multiple files
2. **Response History**: Track all revisions and resubmissions
3. **Bulk Responses**: Submit responses for multiple recommendations
4. **Response Templates**: Pre-fill common responses
5. **Deadline Tracking**: Track response submission deadlines
6. **Reminder System**: Auto-remind focal persons of pending responses

## Support

For issues or questions:
- Check application logs
- Review database constraints
- Contact system administrator

---
**Version**: 1.2.0
**Last Updated**: 2024
**Status**: ✅ Complete
