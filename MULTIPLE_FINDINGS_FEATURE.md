# Multiple Findings & Recommendations Feature

## Overview
Added the ability to create multiple findings and recommendations in a single audit entry session. This feature allows auditors to efficiently document multiple findings from the same audit report without having to create separate entries.

## Backend Changes

### 1. New DTOs
- **BulkAuditRecommendationRequest.java**: Accepts a list of audit recommendation requests
- **BulkAuditRecommendationResponse.java**: Returns the count of created recommendations, list of created items, and any errors

### 2. Service Layer
**AuditRecommendationService.java**
- Added `createBulkRecommendations()` method that:
  - Validates user permissions
  - Iterates through each recommendation request
  - Creates recommendations individually
  - Collects errors for failed creations
  - Returns a summary response with successes and failures

### 3. Controller Layer
**AuditRecommendationController.java**
- Added `/api/audit-recommendations/bulk` POST endpoint
- Accepts bulk recommendation requests
- Returns bulk response with creation summary

## Frontend Changes

### 1. Component Updates
**AuditEntry.js**
- Added `findings` state array to manage multiple findings
- Each finding contains:
  - findingTitle
  - description
  - recommendation
  - correctiveActions
  - deadline
  - responsibleDepartment
  - responsibleStaff

- New functions:
  - `handleFindingChange()`: Updates individual finding fields
  - `addFinding()`: Adds a new finding to the list
  - `removeFinding()`: Removes a finding from the list

- Updated `validateRequiredFields()`: Validates each finding individually
- Updated `handleSubmit()`: 
  - Creates separate recommendations for each finding
  - Uses bulk endpoint when multiple findings exist
  - Uses single endpoint for single finding
  - Handles partial success scenarios

### 2. UI Changes
- Replaced single finding form with dynamic finding cards
- Each finding card includes:
  - Finding number indicator
  - Remove button (when multiple findings exist)
  - All required fields for that specific finding
  - Individual validation

- Added "Add Another Finding" button
- Common fields (audit team, report title, etc.) apply to all findings
- Per-finding fields can override common defaults

### 3. API Service
**api.js**
- Added `createBulkRecommendations()` method to call the bulk endpoint

### 4. Styling
**AuditEntry.css**
- Added `.finding-card` styles for visual separation
- Hover effects for better UX
- Responsive design maintained

## Usage

### Creating Multiple Findings

1. Navigate to Audit Entry page
2. Fill in common information (audit team, report title, etc.)
3. Fill in the first finding details
4. Click "+ Add Another Finding" to add more findings
5. Fill in details for each additional finding
6. Each finding can have its own:
   - Title
   - Description
   - Recommendation
   - Corrective actions
   - Deadline
   - Responsible department
   - Responsible staff
7. Click "Submit" to create all findings at once

### Features

- **Validation**: Each finding is validated individually
- **Error Handling**: Partial success is supported - if some findings fail, successful ones are still created
- **Feedback**: Toast notifications show how many recommendations were created
- **Flexibility**: Can override common fields per finding
- **Edit Mode**: Edit mode still works with single findings (existing behavior preserved)

## API Endpoints

### Create Bulk Recommendations
```
POST /api/audit-recommendations/bulk
```

**Request Body:**
```json
{
  "recommendations": [
    {
      "auditTeam": "Internal Audit Team",
      "auditType": "Financial Audit",
      "reportTitle": "Q4 2024 Audit Report",
      "findingTitle": "Finding 1",
      "description": "Description of finding 1",
      "recommendation": "Recommendation for finding 1",
      "responsibleDepartment": "Finance Department",
      "recommendationType": "IA"
    },
    {
      "auditTeam": "Internal Audit Team",
      "auditType": "Financial Audit",
      "reportTitle": "Q4 2024 Audit Report",
      "findingTitle": "Finding 2",
      "description": "Description of finding 2",
      "recommendation": "Recommendation for finding 2",
      "responsibleDepartment": "IT Department",
      "recommendationType": "IA"
    }
  ]
}
```

**Response:**
```json
{
  "totalCreated": 2,
  "createdRecommendations": [
    {
      "id": 1,
      "recommendationNumber": "AR-1234567890",
      "findingTitle": "Finding 1",
      ...
    },
    {
      "id": 2,
      "recommendationNumber": "AR-1234567891",
      "findingTitle": "Finding 2",
      ...
    }
  ],
  "errors": []
}
```

## Benefits

1. **Efficiency**: Create multiple findings from the same audit in one session
2. **Consistency**: Common fields are shared across all findings
3. **Flexibility**: Per-finding customization is still possible
4. **User-Friendly**: Intuitive UI with add/remove functionality
5. **Robust**: Handles partial failures gracefully
6. **Backward Compatible**: Single finding creation still works as before

## Testing Recommendations

1. Test creating single finding (existing behavior)
2. Test creating multiple findings (2-5 findings)
3. Test validation with missing required fields
4. Test removing findings
5. Test with different departments per finding
6. Test partial failure scenarios
7. Test with file attachments
8. Test in edit mode (should still work with single finding)
